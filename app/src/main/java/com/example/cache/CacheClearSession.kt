package com.example.cache

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Explicit lifecycle states for a Clear Cache session.
 * Transitions follow: IDLE -> SCANNING -> IDLE/CLEANING -> COMPLETED (or CANCELLED / ERROR).
 */
enum class CacheClearStatus {
    IDLE,
    SCANNING,
    CLEANING,
    COMPLETED,
    CANCELLED,
    ERROR,
}

enum class CacheItemOutcome {
    SUCCEEDED,
    SKIPPED,
    FAILED,
}

data class CacheQueueTarget(
    val packageName: String,
    val appName: String,
)

data class CacheClearState(
    val sessionId: Long = 0L,
    val status: CacheClearStatus = CacheClearStatus.IDLE,
    val currentPackageName: String = "",
    val currentAppName: String = "",
    val totalEligible: Int = 0,
    val processedCount: Int = 0,
    val succeededCount: Int = 0,
    val skippedCount: Int = 0,
    val failedCount: Int = 0,
    val beforeTotalBytes: Long = 0L,
    val afterTotalBytes: Long? = null,
    val measuredFreedBytes: Long = 0L,
    val freedBytes: Long? = null,
    val targetPackageNames: Set<String> = emptySet(),
    val statusMessage: String = "",
    val lastRescannedSessionId: Long = 0L,
) {
    /** Clamped progress ratio in [0f, 1f], never moving backward or exceeding 100%. */
    val progressFraction: Float
        get() = when {
            totalEligible <= 0 -> 0f
            status == CacheClearStatus.COMPLETED -> 1f
            else -> (processedCount.toFloat() / totalEligible.toFloat()).coerceIn(0f, 1f)
        }
}

/**
 * Pure Kotlin selection helper guaranteeing deduplicated package sets, safe Select All / Deselect All,
 * and preservation of user selections across rescans.
 */
object CacheSelectionHelper {
    fun normalize(availablePackages: Iterable<String>, selected: Set<String>): Set<String> {
        val available = availablePackages.map { it.trim() }.filter { it.isNotEmpty() }.toSet()
        return selected.asSequence()
            .map { it.trim() }
            .filter { it in available }
            .toCollection(LinkedHashSet())
    }

    fun selectAll(availablePackages: Iterable<String>): Set<String> =
        availablePackages.asSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toCollection(LinkedHashSet())

    fun deselectAll(): Set<String> = emptySet()

    fun toggle(selected: Set<String>, packageName: String, availablePackages: Set<String>): Set<String> {
        val pkg = packageName.trim()
        if (pkg.isEmpty() || pkg !in availablePackages) return selected
        return if (pkg in selected) {
            selected - pkg
        } else {
            selected + pkg
        }
    }

    fun reconcileAfterRescan(
        previousAvailable: Set<String>,
        previousSelected: Set<String>,
        newAvailable: Iterable<String>,
        hasInitializedSelection: Boolean,
    ): Set<String> {
        val newSet = selectAll(newAvailable)
        if (!hasInitializedSelection) return newSet
        // Preserve explicit deselections for packages that existed before; auto-select only newly discovered apps.
        val kept = previousSelected.filter { it in newSet }
        val newlyDiscovered = newSet.filter { it !in previousAvailable }
        return (kept + newlyDiscovered).toCollection(LinkedHashSet())
    }
}

/**
 * Pure Kotlin eligibility rules shared by scanner, session controller, and accessibility service.
 * Flags match Android's ApplicationInfo.FLAG_SYSTEM (1) and FLAG_UPDATED_SYSTEM_APP (128).
 */
object CacheAppEligibility {
    const val FLAG_SYSTEM_MASK = 1
    const val FLAG_UPDATED_SYSTEM_APP_MASK = 128
    const val FIRST_APPLICATION_UID = 10000

    fun isUserInstalledApp(
        flags: Int,
        uid: Int,
        packageName: String,
        selfPackageName: String,
    ): Boolean {
        if (packageName.isBlank()) return false
        if (packageName == selfPackageName) return false
        if (packageName == "android") return false
        if (uid < FIRST_APPLICATION_UID) return false
        val isSystem = (flags and FLAG_SYSTEM_MASK) != 0
        val isUpdatedSystem = (flags and FLAG_UPDATED_SYSTEM_APP_MASK) != 0
        return !isSystem && !isUpdatedSystem
    }
}

/**
 * Thread-safe, pure Kotlin state machine controlling a single Clear Cache session.
 *
 * Guarantees:
 * - Only one session can be active at a time (duplicate starts are rejected).
 * - Every callback must present the active [sessionId] and current package name.
 * - Each eligible package is processed at most once per session.
 * - Reaching the end of the queue transitions to COMPLETED and never restarts automatically.
 */
class CacheClearSessionController {
    private val lock = Any()
    private val _state = MutableStateFlow(CacheClearState())
    val state: StateFlow<CacheClearState> = _state.asStateFlow()

    private var nextSessionId: Long = 1L
    private var activeSessionId: Long = 0L
    private var queue: List<CacheQueueTarget> = emptyList()
    private var currentIndex: Int = -1
    private val processedPackages = LinkedHashSet<String>()
    private var tappedStorageForCurrent: Boolean = false
    private var tappedClearForCurrent: Boolean = false

    fun currentTarget(expectedSessionId: Long = activeSessionId): CacheQueueTarget? = synchronized(lock) {
        if (expectedSessionId != activeSessionId) return@synchronized null
        if (_state.value.status != CacheClearStatus.CLEANING) return@synchronized null
        queue.getOrNull(currentIndex)
    }

    fun isActiveSession(sessionId: Long): Boolean = synchronized(lock) {
        sessionId != 0L && sessionId == activeSessionId && _state.value.status == CacheClearStatus.CLEANING
    }

    fun hasTappedStorageForCurrent(sessionId: Long, packageName: String): Boolean = synchronized(lock) {
        sessionId == activeSessionId &&
            _state.value.status == CacheClearStatus.CLEANING &&
            queue.getOrNull(currentIndex)?.packageName == packageName &&
            tappedStorageForCurrent
    }

    fun hasTappedClearForCurrent(sessionId: Long, packageName: String): Boolean = synchronized(lock) {
        sessionId == activeSessionId &&
            _state.value.status == CacheClearStatus.CLEANING &&
            queue.getOrNull(currentIndex)?.packageName == packageName &&
            tappedClearForCurrent
    }

    fun tryMarkStorageTapped(sessionId: Long, packageName: String): Boolean = synchronized(lock) {
        if (sessionId != activeSessionId) return@synchronized false
        if (_state.value.status != CacheClearStatus.CLEANING) return@synchronized false
        if (queue.getOrNull(currentIndex)?.packageName != packageName) return@synchronized false
        if (tappedStorageForCurrent) return@synchronized false
        tappedStorageForCurrent = true
        true
    }

    fun tryMarkClearTapped(sessionId: Long, packageName: String): Boolean = synchronized(lock) {
        if (sessionId != activeSessionId) return@synchronized false
        if (_state.value.status != CacheClearStatus.CLEANING) return@synchronized false
        if (queue.getOrNull(currentIndex)?.packageName != packageName) return@synchronized false
        if (tappedClearForCurrent) return@synchronized false
        tappedClearForCurrent = true
        true
    }

    fun beginScan(): Long? = synchronized(lock) {
        val current = _state.value.status
        if (current == CacheClearStatus.SCANNING || current == CacheClearStatus.CLEANING) {
            return@synchronized null
        }
        val id = nextSessionId++
        activeSessionId = id
        clearQueueLocked()
        _state.value = CacheClearState(
            sessionId = id,
            status = CacheClearStatus.SCANNING,
            statusMessage = "Scanning user-installed apps…",
        )
        id
    }

    fun finishScan(
        scanSessionId: Long,
        eligibleCount: Int,
        totalCacheBytes: Long,
        errorMessage: String? = null,
    ): Boolean = synchronized(lock) {
        if (scanSessionId != activeSessionId || _state.value.status != CacheClearStatus.SCANNING) {
            return@synchronized false
        }
        if (errorMessage != null) {
            _state.value = _state.value.copy(
                status = CacheClearStatus.ERROR,
                statusMessage = errorMessage,
            )
            return@synchronized true
        }
        _state.value = _state.value.copy(
            status = CacheClearStatus.IDLE,
            totalEligible = eligibleCount.coerceAtLeast(0),
            beforeTotalBytes = totalCacheBytes.coerceAtLeast(0L),
            statusMessage = "",
        )
        true
    }

    /**
     * Starts a fresh cleaning session with a new sessionId.
     * Returns the created sessionId (or null if rejected because another session is active).
     */
    fun startCleaning(
        targets: List<CacheQueueTarget>,
        beforeTotalBytes: Long,
        isEligible: (String) -> Boolean = { true },
    ): Long? = synchronized(lock) {
        val current = _state.value.status
        // Prevent concurrent cleaning or starting cleaning while a scan is still running.
        if (current == CacheClearStatus.CLEANING || current == CacheClearStatus.SCANNING) {
            return@synchronized null
        }

        val id = nextSessionId++
        activeSessionId = id
        clearQueueLocked()

        val filtered = LinkedHashMap<String, CacheQueueTarget>()
        for (target in targets) {
            val pkg = target.packageName.trim()
            if (pkg.isEmpty() || filtered.containsKey(pkg)) continue
            if (!isEligible(pkg)) continue
            filtered[pkg] = target.copy(packageName = pkg)
        }
        val cleanQueue = filtered.values.toList()
        val targetSet = cleanQueue.mapTo(LinkedHashSet()) { it.packageName }

        if (cleanQueue.isEmpty()) {
            _state.value = CacheClearState(
                sessionId = id,
                status = CacheClearStatus.COMPLETED,
                totalEligible = 0,
                processedCount = 0,
                succeededCount = 0,
                skippedCount = 0,
                failedCount = 0,
                beforeTotalBytes = 0L,
                afterTotalBytes = null,
                measuredFreedBytes = 0L,
                freedBytes = null,
                targetPackageNames = emptySet(),
                statusMessage = "No eligible selected user-installed apps with cache to clean.",
            )
            return@synchronized id
        }

        queue = cleanQueue
        currentIndex = 0
        val first = cleanQueue.first()
        _state.value = CacheClearState(
            sessionId = id,
            status = CacheClearStatus.CLEANING,
            currentPackageName = first.packageName,
            currentAppName = first.appName,
            totalEligible = cleanQueue.size,
            processedCount = 0,
            succeededCount = 0,
            skippedCount = 0,
            failedCount = 0,
            beforeTotalBytes = beforeTotalBytes.coerceAtLeast(0L),
            afterTotalBytes = null,
            measuredFreedBytes = 0L,
            freedBytes = null,
            targetPackageNames = targetSet,
            statusMessage = "Opening ${first.appName}…",
        )
        id
    }

    /**
     * Records the outcome for [packageName] in [expectedSessionId] exactly once, then advances
     * to the next unprocessed package or transitions to COMPLETED if the queue is exhausted.
     *
     * Returns the next target to launch, or null if completed / rejected / stale.
     */
    fun recordItemOutcome(
        expectedSessionId: Long,
        packageName: String,
        outcome: CacheItemOutcome,
        note: String = "",
        freedBytesDelta: Long = 0L,
    ): CacheQueueTarget? = synchronized(lock) {
        if (expectedSessionId != activeSessionId) return@synchronized null
        val cur = _state.value
        if (cur.status != CacheClearStatus.CLEANING) return@synchronized null
        val activeTarget = queue.getOrNull(currentIndex) ?: return@synchronized null
        if (activeTarget.packageName != packageName) return@synchronized null
        if (!processedPackages.add(packageName)) return@synchronized null

        val newProcessed = (cur.processedCount + 1).coerceIn(cur.processedCount, cur.totalEligible)
        val newSucceeded = cur.succeededCount + if (outcome == CacheItemOutcome.SUCCEEDED) 1 else 0
        val newSkipped = cur.skippedCount + if (outcome == CacheItemOutcome.SKIPPED) 1 else 0
        val newFailed = cur.failedCount + if (outcome == CacheItemOutcome.FAILED) 1 else 0
        val safeDelta = if (outcome == CacheItemOutcome.SUCCEEDED) freedBytesDelta.coerceAtLeast(0L) else 0L
        val newMeasuredFreed = cur.measuredFreedBytes + safeDelta

        // Find next unprocessed package (never loop backward).
        var nextIdx = currentIndex + 1
        while (nextIdx < queue.size && queue[nextIdx].packageName in processedPackages) {
            nextIdx++
        }

        tappedStorageForCurrent = false
        tappedClearForCurrent = false

        if (nextIdx >= queue.size) {
            queue = emptyList()
            currentIndex = -1
            val summary = buildCompletionMessage(newSucceeded, newSkipped, newFailed)
            _state.value = cur.copy(
                status = CacheClearStatus.COMPLETED,
                currentPackageName = "",
                currentAppName = "",
                processedCount = newProcessed,
                succeededCount = newSucceeded,
                skippedCount = newSkipped,
                failedCount = newFailed,
                measuredFreedBytes = newMeasuredFreed,
                freedBytes = if (newMeasuredFreed > 0L) newMeasuredFreed else cur.freedBytes,
                statusMessage = summary,
            )
            return@synchronized null
        }

        currentIndex = nextIdx
        val next = queue[nextIdx]
        _state.value = cur.copy(
            currentPackageName = next.packageName,
            currentAppName = next.appName,
            processedCount = newProcessed,
            succeededCount = newSucceeded,
            skippedCount = newSkipped,
            failedCount = newFailed,
            measuredFreedBytes = newMeasuredFreed,
            freedBytes = if (newMeasuredFreed > 0L) newMeasuredFreed else cur.freedBytes,
            statusMessage = note.ifBlank { "Opening ${next.appName}…" },
        )
        next
    }

    fun cancel(expectedSessionId: Long? = null, reason: String = "Cleaning cancelled."): Boolean = synchronized(lock) {
        if (expectedSessionId != null && expectedSessionId != activeSessionId) return@synchronized false
        val cur = _state.value
        if (cur.status != CacheClearStatus.CLEANING && cur.status != CacheClearStatus.SCANNING) {
            return@synchronized false
        }
        clearQueueLocked()
        _state.value = cur.copy(
            status = CacheClearStatus.CANCELLED,
            currentPackageName = "",
            currentAppName = "",
            statusMessage = reason,
        )
        true
    }

    fun fail(expectedSessionId: Long? = null, reason: String): Boolean = synchronized(lock) {
        if (expectedSessionId != null && expectedSessionId != activeSessionId) return@synchronized false
        val cur = _state.value
        clearQueueLocked()
        _state.value = cur.copy(
            status = CacheClearStatus.ERROR,
            currentPackageName = "",
            currentAppName = "",
            statusMessage = reason,
        )
        true
    }

    fun recordPostCleanScan(expectedSessionId: Long, afterTotalBytes: Long): Boolean = synchronized(lock) {
        if (expectedSessionId != activeSessionId) return@synchronized false
        val cur = _state.value
        if (cur.status != CacheClearStatus.COMPLETED && cur.status != CacheClearStatus.CANCELLED) {
            return@synchronized false
        }
        if (cur.lastRescannedSessionId == expectedSessionId) return@synchronized false
        val safeAfter = afterTotalBytes.coerceAtLeast(0L)
        // Prefer real per-app measured deltas; only report post-scan delta when at least one app succeeded.
        val computedFreed: Long? = when {
            cur.measuredFreedBytes > 0L -> cur.measuredFreedBytes
            cur.succeededCount > 0 && cur.beforeTotalBytes > safeAfter -> cur.beforeTotalBytes - safeAfter
            else -> null
        }
        _state.value = cur.copy(
            afterTotalBytes = safeAfter,
            freedBytes = computedFreed,
            lastRescannedSessionId = expectedSessionId,
        )
        true
    }

    fun resetToIdle() = synchronized(lock) {
        if (_state.value.status == CacheClearStatus.CLEANING || _state.value.status == CacheClearStatus.SCANNING) {
            return@synchronized
        }
        clearQueueLocked()
        activeSessionId = 0L
        _state.value = CacheClearState()
    }

    private fun clearQueueLocked() {
        queue = emptyList()
        currentIndex = -1
        processedPackages.clear()
        tappedStorageForCurrent = false
        tappedClearForCurrent = false
    }

    private fun buildCompletionMessage(succeeded: Int, skipped: Int, failed: Int): String = buildString {
        append("Finished. ")
        append("$succeeded cleared")
        if (skipped > 0) append(", $skipped skipped")
        if (failed > 0) append(", $failed failed")
        append('.')
        if (succeeded == 0 && (skipped > 0 || failed > 0)) {
            append(" Your Android version or device manufacturer may limit automated cache clearing.")
        }
    }
}
