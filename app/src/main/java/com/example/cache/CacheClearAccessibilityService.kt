package com.example.cache

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class CacheClearStatus {
    IDLE,
    RUNNING,
    COMPLETED,
    STOPPED,
    SERVICE_UNAVAILABLE,
}

data class CacheClearProgress(
    val status: CacheClearStatus = CacheClearStatus.IDLE,
    val currentAppName: String = "",
    val processedCount: Int = 0,
    val totalCount: Int = 0,
    val clearedCount: Int = 0,
    val skippedCount: Int = 0,
    val beforeTotalBytes: Long = 0L,
)

data class CacheQueueTarget(
    val packageName: String,
    val appName: String,
)

object CacheClearController {
    private val _progress = MutableStateFlow(CacheClearProgress())
    val progress: StateFlow<CacheClearProgress> = _progress.asStateFlow()

    @Volatile
    var isServiceConnected: Boolean = false
        internal set

    @Volatile
    internal var queue: List<CacheQueueTarget> = emptyList()

    @Volatile
    internal var currentIndex: Int = -1

    @Volatile
    internal var tappedStorageForCurrent: Boolean = false

    @Volatile
    internal var tappedClearForCurrent: Boolean = false

    @Volatile
    private var activeService: CacheClearAccessibilityService? = null

    internal fun attachService(service: CacheClearAccessibilityService) {
        activeService = service
        isServiceConnected = true
    }

    internal fun detachService(service: CacheClearAccessibilityService) {
        if (activeService === service) {
            activeService = null
            isServiceConnected = false
            if (_progress.value.status == CacheClearStatus.RUNNING) {
                _progress.update { it.copy(status = CacheClearStatus.SERVICE_UNAVAILABLE) }
            }
        }
    }

    fun start(
        context: Context,
        targets: List<CacheQueueTarget>,
        beforeTotalBytes: Long,
    ): Boolean {
        val service = activeService
        if (service == null || !isServiceConnected) {
            _progress.value = CacheClearProgress(
                status = CacheClearStatus.SERVICE_UNAVAILABLE,
                beforeTotalBytes = beforeTotalBytes,
            )
            return false
        }
        if (targets.isEmpty()) {
            _progress.value = CacheClearProgress(
                status = CacheClearStatus.COMPLETED,
                beforeTotalBytes = beforeTotalBytes,
            )
            return true
        }
        queue = targets
        currentIndex = 0
        tappedStorageForCurrent = false
        tappedClearForCurrent = false
        _progress.value = CacheClearProgress(
            status = CacheClearStatus.RUNNING,
            currentAppName = targets.first().appName,
            processedCount = 0,
            totalCount = targets.size,
            clearedCount = 0,
            skippedCount = 0,
            beforeTotalBytes = beforeTotalBytes,
        )
        service.launchCurrentTarget()
        return true
    }

    fun stop(context: Context? = null) {
        val wasRunning = _progress.value.status == CacheClearStatus.RUNNING
        queue = emptyList()
        currentIndex = -1
        tappedStorageForCurrent = false
        tappedClearForCurrent = false
        activeService?.cancelPendingTimers()
        if (wasRunning) {
            _progress.update { it.copy(status = CacheClearStatus.STOPPED, currentAppName = "") }
            context?.let { returnToApp(it) }
        }
    }

    fun reset() {
        if (_progress.value.status != CacheClearStatus.RUNNING) {
            _progress.value = CacheClearProgress()
        }
    }

    internal fun markStepResult(cleared: Boolean) {
        _progress.update { p ->
            p.copy(
                processedCount = p.processedCount + 1,
                clearedCount = p.clearedCount + if (cleared) 1 else 0,
                skippedCount = p.skippedCount + if (cleared) 0 else 1,
            )
        }
    }

    internal fun advanceToNextOrFinish(context: Context): Boolean {
        val next = currentIndex + 1
        if (next >= queue.size) {
            queue = emptyList()
            currentIndex = -1
            tappedStorageForCurrent = false
            tappedClearForCurrent = false
            _progress.update { it.copy(status = CacheClearStatus.COMPLETED, currentAppName = "") }
            returnToApp(context)
            return false
        }
        currentIndex = next
        tappedStorageForCurrent = false
        tappedClearForCurrent = false
        _progress.update { it.copy(currentAppName = queue[next].appName) }
        return true
    }

    internal fun returnToApp(context: Context) {
        val intent = Intent(context, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        runCatching { context.startActivity(intent) }
    }
}

class CacheClearAccessibilityService : AccessibilityService() {

    private val mainHandler = Handler(Looper.getMainLooper())
    private var appTimeoutRunnable: Runnable? = null
    private var settleRunnable: Runnable? = null
    private var lastActionTimestampMs = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        CacheClearController.attachService(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cancelPendingTimers()
        CacheClearController.detachService(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cancelPendingTimers()
        CacheClearController.detachService(this)
        super.onDestroy()
    }

    override fun onInterrupt() {
        cancelPendingTimers()
    }

    internal fun cancelPendingTimers() {
        appTimeoutRunnable?.let { mainHandler.removeCallbacks(it) }
        appTimeoutRunnable = null
        settleRunnable?.let { mainHandler.removeCallbacks(it) }
        settleRunnable = null
    }

    internal fun launchCurrentTarget() {
        cancelPendingTimers()
        val idx = CacheClearController.currentIndex
        val list = CacheClearController.queue
        if (CacheClearController.progress.value.status != CacheClearStatus.RUNNING || idx !in list.indices) {
            return
        }
        val target = list[idx]
        lastActionTimestampMs = 0L

        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${target.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }

        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) {
            finishCurrentAndProceed(cleared = false)
            return
        }

        // Strict per-app timeout so OEM layouts or unexpected dialogs never stall the queue.
        val timeout = Runnable {
            if (CacheClearController.progress.value.status == CacheClearStatus.RUNNING &&
                CacheClearController.currentIndex == idx
            ) {
                finishCurrentAndProceed(cleared = false)
            }
        }
        appTimeoutRunnable = timeout
        mainHandler.postDelayed(timeout, PER_APP_TIMEOUT_MS)
    }

    private fun finishCurrentAndProceed(cleared: Boolean) {
        cancelPendingTimers()
        if (CacheClearController.progress.value.status != CacheClearStatus.RUNNING) return
        CacheClearController.markStepResult(cleared)
        val hasMore = CacheClearController.advanceToNextOrFinish(this)
        if (hasMore) {
            val nextRun = Runnable { launchCurrentTarget() }
            settleRunnable = nextRun
            mainHandler.postDelayed(nextRun, BETWEEN_APPS_DELAY_MS)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (CacheClearController.progress.value.status != CacheClearStatus.RUNNING) return
        if (event == null) return

        val eventPkg = event.packageName?.toString()
        if (!CacheNodeMatcher.isSettingsPackage(eventPkg)) return

        val now = System.currentTimeMillis()
        if (now - lastActionTimestampMs < MIN_ACTION_INTERVAL_MS) return

        val root = rootInActiveWindow ?: return
        val rootPkg = root.packageName?.toString()
        if (!CacheNodeMatcher.isSettingsPackage(rootPkg)) return

        // Step 1: Look strictly for a safe "Clear cache" button (never data/storage).
        val clearCacheNode = findSafeNode(root) { node ->
            CacheNodeMatcher.isSafeClearCacheAction(
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
            )
        }

        if (clearCacheNode != null) {
            val clickable = findClickableAncestor(clearCacheNode)
            if (clickable != null && clickable.isEnabled) {
                lastActionTimestampMs = now
                CacheClearController.tappedClearForCurrent = true
                val clicked = clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                if (clicked) {
                    val doneRun = Runnable {
                        if (CacheClearController.progress.value.status == CacheClearStatus.RUNNING) {
                            finishCurrentAndProceed(cleared = true)
                        }
                    }
                    settleRunnable?.let { mainHandler.removeCallbacks(it) }
                    settleRunnable = doneRun
                    mainHandler.postDelayed(doneRun, AFTER_CLEAR_DELAY_MS)
                } else {
                    finishCurrentAndProceed(cleared = false)
                }
                return
            } else {
                // Button exists but is disabled (usually 0 B cache already) — skip safely.
                finishCurrentAndProceed(cleared = false)
                return
            }
        }

        // Step 2: If still on App Info page, tap "Storage" / "Storage & cache" to reveal Clear cache.
        if (!CacheClearController.tappedStorageForCurrent) {
            val storageNode = findSafeNode(root) { node ->
                CacheNodeMatcher.isStorageSectionLabel(
                    text = node.text?.toString(),
                    contentDescription = node.contentDescription?.toString(),
                )
            }
            if (storageNode != null) {
                val clickable = findClickableAncestor(storageNode)
                if (clickable != null && clickable.isEnabled) {
                    lastActionTimestampMs = now
                    CacheClearController.tappedStorageForCurrent = true
                    clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                }
            }
        }
    }

    private fun findSafeNode(
        root: AccessibilityNodeInfo?,
        predicate: (AccessibilityNodeInfo) -> Boolean,
    ): AccessibilityNodeInfo? {
        root ?: return null
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        var visited = 0
        while (queue.isNotEmpty() && visited < MAX_NODES_VISITED) {
            val node = queue.removeFirst()
            visited++
            if (predicate(node)) {
                return node
            }
            val count = node.childCount
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return null
    }

    private fun findClickableAncestor(node: AccessibilityNodeInfo): AccessibilityNodeInfo? {
        var cur: AccessibilityNodeInfo? = node
        var depth = 0
        while (cur != null && depth < 6) {
            if (cur.isClickable) return cur
            cur = cur.parent
            depth++
        }
        return null
    }

    companion object {
        private const val PER_APP_TIMEOUT_MS = 6_500L
        private const val BETWEEN_APPS_DELAY_MS = 280L
        private const val AFTER_CLEAR_DELAY_MS = 550L
        private const val MIN_ACTION_INTERVAL_MS = 320L
        private const val MAX_NODES_VISITED = 220
    }
}
