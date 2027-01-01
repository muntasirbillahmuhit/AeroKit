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
import kotlinx.coroutines.flow.StateFlow

object CacheClearController {
    val session = CacheClearSessionController()
    val progress: StateFlow<CacheClearState> = session.state

    @Volatile
    var isServiceConnected: Boolean = false
        internal set

    @Volatile
    private var activeService: CacheClearAccessibilityService? = null

    internal fun attachService(service: CacheClearAccessibilityService) {
        activeService = service
        isServiceConnected = true
    }

    internal fun detachService(service: CacheClearAccessibilityService) {
        if (activeService === service) {
            service.cancelPendingOperations()
            activeService = null
            isServiceConnected = false
            val cur = session.state.value
            if (cur.status == CacheClearStatus.CLEANING) {
                session.fail(
                    expectedSessionId = cur.sessionId,
                    reason = "Accessibility service disconnected before finishing.",
                )
            }
        }
    }

    fun start(
        context: Context,
        targets: List<CacheQueueTarget>,
        beforeTotalBytes: Long,
    ): Boolean {
        val currentStatus = session.state.value.status
        if (currentStatus == CacheClearStatus.CLEANING || currentStatus == CacheClearStatus.SCANNING) {
            return false
        }
        val service = activeService
        if (service == null || !isServiceConnected) {
            session.fail(reason = "Cache Cleaner accessibility service is not connected.")
            return false
        }
        val sessionId = session.startCleaning(
            targets = targets,
            beforeTotalBytes = beforeTotalBytes,
            isEligible = { pkg -> CacheScanner.isPackageStillEligible(context, pkg) },
        ) ?: return false // Duplicate start rejected while active.

        val state = session.state.value
        if (state.status == CacheClearStatus.COMPLETED) {
            // Filtered eligible queue was empty; nothing to launch.
            service.cancelPendingOperations()
            return true
        }
        service.launchCurrentTarget(sessionId)
        return true
    }

    fun stop(context: Context? = null) {
        val cur = session.state.value
        activeService?.cancelPendingOperations()
        val cancelled = session.cancel(
            expectedSessionId = cur.sessionId,
            reason = "Cleaning cancelled by user.",
        )
        if (cancelled) {
            context?.let { returnToApp(it) }
        }
    }

    fun reset() {
        activeService?.cancelPendingOperations()
        session.resetToIdle()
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
    private var lastActionTimestampMs = 0L
    private var activeBeforeCacheBytes: Long? = null
    private var activeLaunchSessionId: Long = 0L
    private var activeLaunchPackage: String = ""

    override fun onServiceConnected() {
        super.onServiceConnected()
        CacheClearController.attachService(this)
    }

    override fun onUnbind(intent: Intent?): Boolean {
        cancelPendingOperations()
        CacheClearController.detachService(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        cancelPendingOperations()
        CacheClearController.detachService(this)
        super.onDestroy()
    }

    override fun onInterrupt() {
        cancelPendingOperations()
        val cur = CacheClearController.session.state.value
        if (cur.status == CacheClearStatus.CLEANING) {
            CacheClearController.session.fail(
                expectedSessionId = cur.sessionId,
                reason = "Accessibility service was interrupted.",
            )
        }
    }

    internal fun cancelPendingOperations() {
        mainHandler.removeCallbacksAndMessages(null)
        lastActionTimestampMs = 0L
        activeBeforeCacheBytes = null
        activeLaunchSessionId = 0L
        activeLaunchPackage = ""
    }

    internal fun launchCurrentTarget(sessionId: Long) {
        cancelPendingOperations()
        val session = CacheClearController.session
        if (!session.isActiveSession(sessionId)) return

        val target = session.currentTarget(sessionId) ?: run {
            CacheClearController.returnToApp(this)
            return
        }

        // Recheck user-installed eligibility immediately before launching Settings.
        if (!CacheScanner.isPackageStillEligible(this, target.packageName)) {
            completeItemAndContinue(
                sessionId = sessionId,
                packageName = target.packageName,
                outcome = CacheItemOutcome.SKIPPED,
                note = "Skipped ineligible package (${target.appName}).",
            )
            return
        }

        activeLaunchSessionId = sessionId
        activeLaunchPackage = target.packageName
        activeBeforeCacheBytes = CacheScanner.queryAppCacheBytes(this, target.packageName)
        lastActionTimestampMs = 0L

        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.parse("package:${target.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK or Intent.FLAG_ACTIVITY_NO_ANIMATION)
        }

        val launched = runCatching { startActivity(intent) }.isSuccess
        if (!launched) {
            completeItemAndContinue(
                sessionId = sessionId,
                packageName = target.packageName,
                outcome = CacheItemOutcome.FAILED,
                note = "Could not open App Info for ${target.appName}.",
            )
            return
        }

        // Strict per-app timeout bound to (sessionId, packageName).
        mainHandler.postDelayed({
            val active = CacheClearController.session.currentTarget(sessionId)
            if (active?.packageName == target.packageName) {
                val tappedClear = CacheClearController.session.hasTappedClearForCurrent(sessionId, target.packageName)
                val outcome = if (tappedClear) CacheItemOutcome.SKIPPED else CacheItemOutcome.FAILED
                val note = if (tappedClear) {
                    "Could not confirm cache cleared for ${target.appName}."
                } else {
                    "Timed out waiting for Settings on ${target.appName}."
                }
                completeItemAndContinue(sessionId, target.packageName, outcome, note)
            }
        }, PER_APP_TIMEOUT_MS)
    }

    private fun completeItemAndContinue(
        sessionId: Long,
        packageName: String,
        outcome: CacheItemOutcome,
        note: String = "",
        freedBytesDelta: Long = 0L,
    ) {
        if (!CacheClearController.session.isActiveSession(sessionId)) return
        val next = CacheClearController.session.recordItemOutcome(
            expectedSessionId = sessionId,
            packageName = packageName,
            outcome = outcome,
            note = note,
            freedBytesDelta = freedBytesDelta,
        )
        // Cancel all timers/callbacks for the finished item before moving on.
        mainHandler.removeCallbacksAndMessages(null)
        activeBeforeCacheBytes = null
        activeLaunchSessionId = 0L
        activeLaunchPackage = ""

        if (next != null) {
            mainHandler.postDelayed({
                if (CacheClearController.session.isActiveSession(sessionId)) {
                    launchCurrentTarget(sessionId)
                }
            }, BETWEEN_APPS_DELAY_MS)
        } else if (CacheClearController.session.state.value.status == CacheClearStatus.COMPLETED) {
            CacheClearController.returnToApp(this)
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        val eventType = event.eventType
        if (eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            eventType != AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED
        ) {
            return
        }

        val session = CacheClearController.session
        val sessionState = session.state.value
        if (sessionState.status != CacheClearStatus.CLEANING) return
        val sessionId = sessionState.sessionId
        val target = session.currentTarget(sessionId) ?: return

        // Ignore events that are not for the currently launched package/session.
        if (activeLaunchSessionId != sessionId || activeLaunchPackage != target.packageName) return

        val eventPkg = event.packageName?.toString()
        if (!CacheNodeMatcher.isSettingsPackage(eventPkg)) return

        val now = System.currentTimeMillis()
        if (now - lastActionTimestampMs < MIN_ACTION_INTERVAL_MS) return

        val root = rootInActiveWindow ?: return
        val rootPkg = root.packageName?.toString()
        if (!CacheNodeMatcher.isSettingsPackage(rootPkg)) return

        val snapshot = collectNodes(root)
        if (snapshot.isEmpty()) return

        val visibleLabels = buildList {
            for (node in snapshot) {
                node.text?.toString()?.takeIf { it.isNotBlank() }?.let { add(it) }
                node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let { add(it) }
            }
        }

        // Step 1: Strictly look for a safe "Clear cache" button (never Clear data/storage/uninstall/force stop).
        val clearCacheNode = snapshot.firstOrNull { node ->
            CacheNodeMatcher.isSafeClearCacheAction(
                text = node.text?.toString(),
                contentDescription = node.contentDescription?.toString(),
            )
        }

        if (clearCacheNode != null) {
            // Confirm this Settings screen is related to the current target OR we already navigated into its Storage screen.
            val navigatedIntoTarget = session.hasTappedStorageForCurrent(sessionId, target.packageName)
            val contextMatches = navigatedIntoTarget || CacheNodeMatcher.matchesAppInfoContext(visibleLabels, target.appName)
            if (!contextMatches) return

            val clickable = findClickableAncestor(clearCacheNode)
            if (clickable == null) {
                completeItemAndContinue(
                    sessionId,
                    target.packageName,
                    CacheItemOutcome.SKIPPED,
                    "Clear cache control is not clickable for ${target.appName}.",
                )
                return
            }

            if (!CacheScanner.isPackageStillEligible(this, target.packageName)) {
                completeItemAndContinue(
                    sessionId,
                    target.packageName,
                    CacheItemOutcome.SKIPPED,
                    "Skipped ineligible package (${target.appName}).",
                )
                return
            }

            if (!clickable.isEnabled) {
                val alreadyTapped = session.hasTappedClearForCurrent(sessionId, target.packageName)
                if (alreadyTapped) {
                    val beforeBytes = activeBeforeCacheBytes
                    val afterBytes = CacheScanner.queryAppCacheBytes(this, target.packageName)
                    val deltaBytes = if (beforeBytes != null && afterBytes != null && afterBytes < beforeBytes) {
                        beforeBytes - afterBytes
                    } else {
                        0L
                    }
                    completeItemAndContinue(
                        sessionId,
                        target.packageName,
                        CacheItemOutcome.SUCCEEDED,
                        "Cleared cache for ${target.appName}.",
                        freedBytesDelta = deltaBytes,
                    )
                } else {
                    completeItemAndContinue(
                        sessionId,
                        target.packageName,
                        CacheItemOutcome.SKIPPED,
                        "Cache already empty or unavailable for ${target.appName}.",
                    )
                }
                return
            }

            // Prevent repeated taps on the same Clear cache button.
            if (!session.tryMarkClearTapped(sessionId, target.packageName)) return

            lastActionTimestampMs = now
            val beforeBytes = activeBeforeCacheBytes
            val clicked = runCatching { clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
                .getOrDefault(false)

            if (!clicked) {
                completeItemAndContinue(
                    sessionId,
                    target.packageName,
                    CacheItemOutcome.FAILED,
                    "Failed to tap Clear cache for ${target.appName}.",
                )
                return
            }

            // Verify actual completion evidence before reporting SUCCEEDED.
            mainHandler.postDelayed({
                if (!session.isActiveSession(sessionId)) return@postDelayed
                val current = session.currentTarget(sessionId) ?: return@postDelayed
                if (current.packageName != target.packageName) return@postDelayed

                val afterBytes = CacheScanner.queryAppCacheBytes(this, target.packageName)
                val deltaBytes = if (beforeBytes != null && afterBytes != null && afterBytes < beforeBytes) {
                    beforeBytes - afterBytes
                } else {
                    0L
                }
                val bytesReduced = deltaBytes > 0L

                val buttonNowDisabled = isClearCacheButtonDisabledInActiveWindow(target.appName, navigatedIntoTarget = true)
                when {
                    bytesReduced || buttonNowDisabled -> {
                        completeItemAndContinue(
                            sessionId,
                            target.packageName,
                            CacheItemOutcome.SUCCEEDED,
                            "Cleared cache for ${target.appName}.",
                            freedBytesDelta = deltaBytes,
                        )
                    }
                    else -> {
                        completeItemAndContinue(
                            sessionId,
                            target.packageName,
                            CacheItemOutcome.SKIPPED,
                            "Could not verify cache was cleared for ${target.appName}.",
                        )
                    }
                }
            }, VERIFY_CLEAR_DELAY_MS)
            return
        }

        // Step 2: From the target app's App Info screen only, tap "Storage" / "Storage & cache".
        if (!session.hasTappedStorageForCurrent(sessionId, target.packageName)) {
            if (!CacheNodeMatcher.matchesAppInfoContext(visibleLabels, target.appName)) return

            val storageNode = snapshot.firstOrNull { node ->
                CacheNodeMatcher.isStorageSectionLabel(
                    text = node.text?.toString(),
                    contentDescription = node.contentDescription?.toString(),
                )
            } ?: return

            if (!CacheScanner.isPackageStillEligible(this, target.packageName)) {
                completeItemAndContinue(
                    sessionId,
                    target.packageName,
                    CacheItemOutcome.SKIPPED,
                    "Skipped ineligible package (${target.appName}).",
                )
                return
            }

            val clickable = findClickableAncestor(storageNode) ?: return
            if (!clickable.isEnabled) return
            if (!session.tryMarkStorageTapped(sessionId, target.packageName)) return

            lastActionTimestampMs = now
            val clicked = runCatching { clickable.performAction(AccessibilityNodeInfo.ACTION_CLICK) }
                .getOrDefault(false)
            if (!clicked) {
                completeItemAndContinue(
                    sessionId,
                    target.packageName,
                    CacheItemOutcome.FAILED,
                    "Could not open Storage section for ${target.appName}.",
                )
            }
        }
    }

    private fun isClearCacheButtonDisabledInActiveWindow(
        targetAppName: String,
        navigatedIntoTarget: Boolean,
    ): Boolean {
        val root = rootInActiveWindow ?: return false
        if (!CacheNodeMatcher.isSettingsPackage(root.packageName?.toString())) return false
        val nodes = collectNodes(root)
        val labels = nodes.mapNotNull { it.text?.toString() } + nodes.mapNotNull { it.contentDescription?.toString() }
        if (!navigatedIntoTarget && !CacheNodeMatcher.matchesAppInfoContext(labels, targetAppName)) return false
        val node = nodes.firstOrNull {
            CacheNodeMatcher.isSafeClearCacheAction(
                text = it.text?.toString(),
                contentDescription = it.contentDescription?.toString(),
            )
        } ?: return false
        val clickable = findClickableAncestor(node) ?: return false
        return !clickable.isEnabled
    }

    private fun collectNodes(root: AccessibilityNodeInfo): List<AccessibilityNodeInfo> {
        val result = ArrayList<AccessibilityNodeInfo>(64)
        val queue = ArrayDeque<AccessibilityNodeInfo>()
        queue.add(root)
        while (queue.isNotEmpty() && result.size < MAX_NODES_VISITED) {
            val node = queue.removeFirst()
            result.add(node)
            val count = node.childCount
            for (i in 0 until count) {
                node.getChild(i)?.let { queue.add(it) }
            }
        }
        return result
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
        private const val BETWEEN_APPS_DELAY_MS = 320L
        private const val VERIFY_CLEAR_DELAY_MS = 850L
        private const val MIN_ACTION_INTERVAL_MS = 350L
        private const val MAX_NODES_VISITED = 220
    }
}
