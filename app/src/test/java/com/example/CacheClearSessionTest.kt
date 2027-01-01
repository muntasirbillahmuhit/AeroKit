package com.example

import com.example.cache.CacheAppEligibility
import com.example.cache.CacheClearSessionController
import com.example.cache.CacheClearStatus
import com.example.cache.CacheItemOutcome
import com.example.cache.CacheQueueTarget
import com.example.cache.CacheSelectionHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CacheClearSessionTest {

    private val selfPkg = "com.tools.aerokit"

    @Test
    fun systemApplicationsAreExcluded() {
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = CacheAppEligibility.FLAG_SYSTEM_MASK,
                uid = 10123,
                packageName = "com.android.systemui",
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = 0,
                uid = 1000,
                packageName = "com.vendor.service",
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = 0,
                uid = 10123,
                packageName = "android",
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = 0,
                uid = 10123,
                packageName = selfPkg,
                selfPackageName = selfPkg,
            ),
        )
    }

    @Test
    fun updatedSystemApplicationsAreExcluded() {
        val updatedOnly = CacheAppEligibility.FLAG_UPDATED_SYSTEM_APP_MASK
        val bothFlags = CacheAppEligibility.FLAG_SYSTEM_MASK or CacheAppEligibility.FLAG_UPDATED_SYSTEM_APP_MASK
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = updatedOnly,
                uid = 10200,
                packageName = "com.google.android.gm",
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = bothFlags,
                uid = 10200,
                packageName = "com.google.android.youtube",
                selfPackageName = selfPkg,
            ),
        )
    }

    @Test
    fun userInstalledApplicationsRemainEligible() {
        assertTrue(
            CacheAppEligibility.isUserInstalledApp(
                flags = 0,
                uid = 10234,
                packageName = "org.example.notes",
                selfPackageName = selfPkg,
            ),
        )
    }

    @Test
    fun eachPackageIsProcessedOnlyOnce() {
        val controller = CacheClearSessionController()
        val sessionId = controller.startCleaning(
            targets = listOf(
                CacheQueueTarget("com.user.one", "One"),
                CacheQueueTarget("com.user.one", "One Duplicate"),
                CacheQueueTarget("com.user.two", "Two"),
            ),
            beforeTotalBytes = 1024L,
        )
        assertNotNull(sessionId)
        assertEquals(2, controller.state.value.totalEligible)

        val next = controller.recordItemOutcome(sessionId!!, "com.user.one", CacheItemOutcome.SUCCEEDED)
        assertEquals("com.user.two", next?.packageName)
        // Replaying outcome for already-processed package must be ignored.
        assertNull(controller.recordItemOutcome(sessionId, "com.user.one", CacheItemOutcome.SUCCEEDED))
        assertEquals(1, controller.state.value.processedCount)

        val afterLast = controller.recordItemOutcome(sessionId, "com.user.two", CacheItemOutcome.SKIPPED)
        assertNull(afterLast)
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)
        assertEquals(2, controller.state.value.processedCount)
        assertEquals(1, controller.state.value.succeededCount)
        assertEquals(1, controller.state.value.skippedCount)
    }

    @Test
    fun emptyQueueProducesCompleted() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(emptyList(), beforeTotalBytes = 0L)
        assertNotNull(id)
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)
        assertEquals(0, controller.state.value.totalEligible)
        assertNull(controller.currentTarget(id!!))
    }

    @Test
    fun completionNeverTriggersAutomaticRestart() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(
            targets = listOf(CacheQueueTarget("com.user.only", "Only")),
            beforeTotalBytes = 500L,
        )!!
        controller.recordItemOutcome(id, "com.user.only", CacheItemOutcome.SUCCEEDED)
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)

        // Late / duplicate callbacks after completion cannot reopen CLEANING or increment counters.
        assertNull(controller.recordItemOutcome(id, "com.user.only", CacheItemOutcome.SUCCEEDED))
        assertFalse(controller.tryMarkStorageTapped(id, "com.user.only"))
        assertFalse(controller.tryMarkClearTapped(id, "com.user.only"))
        assertFalse(controller.isActiveSession(id))
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)
        assertEquals(1, controller.state.value.processedCount)
    }

    @Test
    fun duplicateAccessibilityEventsDoNotRepeatOperations() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(
            targets = listOf(CacheQueueTarget("com.user.app", "App")),
            beforeTotalBytes = 2000L,
        )!!

        // Storage tap allowed only once per (sessionId, packageName).
        assertTrue(controller.tryMarkStorageTapped(id, "com.user.app"))
        assertFalse(controller.tryMarkStorageTapped(id, "com.user.app"))

        // Clear cache tap allowed only once per (sessionId, packageName).
        assertTrue(controller.tryMarkClearTapped(id, "com.user.app"))
        assertFalse(controller.tryMarkClearTapped(id, "com.user.app"))

        // Wrong session or wrong package is rejected.
        assertFalse(controller.tryMarkClearTapped(id + 99, "com.user.app"))
        assertFalse(controller.tryMarkStorageTapped(id, "com.other.app"))
    }

    @Test
    fun manualRestartCreatesNewSessionAndRejectsDuplicateStartWhileActive() {
        val controller = CacheClearSessionController()
        val firstId = controller.startCleaning(
            targets = listOf(CacheQueueTarget("com.user.app", "App")),
            beforeTotalBytes = 1000L,
        )!!

        // Duplicate start while CLEANING is rejected.
        assertNull(
            controller.startCleaning(
                targets = listOf(CacheQueueTarget("com.user.other", "Other")),
                beforeTotalBytes = 1000L,
            ),
        )

        // Finish first session.
        controller.recordItemOutcome(firstId, "com.user.app", CacheItemOutcome.SUCCEEDED)
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)

        // Manual restart starts a brand-new session with clean counters.
        val secondId = controller.startCleaning(
            targets = listOf(CacheQueueTarget("com.user.app", "App")),
            beforeTotalBytes = 800L,
        )!!
        assertNotEquals(firstId, secondId)
        assertEquals(CacheClearStatus.CLEANING, controller.state.value.status)
        assertEquals(0, controller.state.value.processedCount)
        assertEquals(0, controller.state.value.succeededCount)
        // Old session callbacks cannot mutate new session.
        assertNull(controller.recordItemOutcome(firstId, "com.user.app", CacheItemOutcome.FAILED))
        assertEquals(0, controller.state.value.failedCount)
    }

    @Test
    fun cancellationStopsPendingOperations() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(
            targets = listOf(
                CacheQueueTarget("com.user.one", "One"),
                CacheQueueTarget("com.user.two", "Two"),
            ),
            beforeTotalBytes = 3000L,
        )!!

        assertTrue(controller.cancel(id))
        assertEquals(CacheClearStatus.CANCELLED, controller.state.value.status)
        assertFalse(controller.isActiveSession(id))
        assertNull(controller.currentTarget(id))
        assertNull(controller.recordItemOutcome(id, "com.user.one", CacheItemOutcome.SUCCEEDED))
        assertFalse(controller.tryMarkClearTapped(id, "com.user.one"))
        assertEquals(0, controller.state.value.processedCount)
    }

    @Test
    fun failedOperationsAreNotCountedAsSuccessful() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(
            targets = listOf(
                CacheQueueTarget("com.user.fail", "FailApp"),
                CacheQueueTarget("com.user.skip", "SkipApp"),
                CacheQueueTarget("com.user.ok", "OkApp"),
            ),
            beforeTotalBytes = 4000L,
        )!!

        controller.recordItemOutcome(id, "com.user.fail", CacheItemOutcome.FAILED)
        controller.recordItemOutcome(id, "com.user.skip", CacheItemOutcome.SKIPPED)
        controller.recordItemOutcome(id, "com.user.ok", CacheItemOutcome.SUCCEEDED)

        val st = controller.state.value
        assertEquals(CacheClearStatus.COMPLETED, st.status)
        assertEquals(3, st.processedCount)
        assertEquals(1, st.succeededCount)
        assertEquals(1, st.skippedCount)
        assertEquals(1, st.failedCount)
        assertTrue(st.statusMessage.contains("1 cleared"))
        assertTrue(st.statusMessage.contains("1 skipped"))
        assertTrue(st.statusMessage.contains("1 failed"))
    }

    @Test
    fun negativeUidIsExcluded() {
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = 0,
                uid = -1,
                packageName = "com.invalid.uid",
                selfPackageName = selfPkg,
            ),
        )
        assertFalse(
            CacheAppEligibility.isUserInstalledApp(
                flags = 0,
                uid = -10001,
                packageName = "com.negative.uid",
                selfPackageName = selfPkg,
            ),
        )
    }

    @Test
    fun startCleaningRejectedWhileScanning() {
        val controller = CacheClearSessionController()
        val scanId = controller.beginScan()
        assertNotNull(scanId)
        assertEquals(CacheClearStatus.SCANNING, controller.state.value.status)

        // Starting cleaning while SCANNING must be rejected.
        assertNull(
            controller.startCleaning(
                targets = listOf(CacheQueueTarget("com.user.app", "App")),
                beforeTotalBytes = 1000L,
            ),
        )
        assertEquals(CacheClearStatus.SCANNING, controller.state.value.status)

        assertTrue(controller.finishScan(scanId!!, eligibleCount = 1, totalCacheBytes = 1000L))
        assertEquals(CacheClearStatus.IDLE, controller.state.value.status)

        // Now starting cleaning succeeds.
        assertNotNull(
            controller.startCleaning(
                targets = listOf(CacheQueueTarget("com.user.app", "App")),
                beforeTotalBytes = 1000L,
            ),
        )
        // Starting another scan while CLEANING must be rejected.
        assertNull(controller.beginScan())
    }

    @Test
    fun progressFractionNeverExceedsOneAndIsZeroForEmptyQueue() {
        val controller = CacheClearSessionController()
        // Empty queue completed -> progressFraction must remain 0f (not 1f).
        controller.startCleaning(emptyList(), beforeTotalBytes = 0L)
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)
        assertEquals(0f, controller.state.value.progressFraction, 0.0001f)

        // Normal multi-item queue monotonically progresses from 0f -> 0.5f -> 1f.
        val id = controller.startCleaning(
            targets = listOf(
                CacheQueueTarget("com.user.one", "One"),
                CacheQueueTarget("com.user.two", "Two"),
            ),
            beforeTotalBytes = 2000L,
        )!!
        assertEquals(0f, controller.state.value.progressFraction, 0.0001f)

        controller.recordItemOutcome(id, "com.user.one", CacheItemOutcome.SUCCEEDED, freedBytesDelta = 500L)
        assertEquals(0.5f, controller.state.value.progressFraction, 0.0001f)

        // Duplicate callback cannot push progress backward or beyond 1f.
        assertNull(controller.recordItemOutcome(id, "com.user.one", CacheItemOutcome.SUCCEEDED, freedBytesDelta = 500L))
        assertEquals(0.5f, controller.state.value.progressFraction, 0.0001f)

        controller.recordItemOutcome(id, "com.user.two", CacheItemOutcome.SKIPPED)
        assertEquals(CacheClearStatus.COMPLETED, controller.state.value.status)
        assertEquals(1f, controller.state.value.progressFraction, 0.0001f)
    }

    @Test
    fun measuredFreedBytesOnlyCountSucceededItems() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(
            targets = listOf(
                CacheQueueTarget("com.user.ok", "OkApp"),
                CacheQueueTarget("com.user.skip", "SkipApp"),
                CacheQueueTarget("com.user.fail", "FailApp"),
            ),
            beforeTotalBytes = 5000L,
        )!!

        controller.recordItemOutcome(id, "com.user.ok", CacheItemOutcome.SUCCEEDED, freedBytesDelta = 1200L)
        controller.recordItemOutcome(id, "com.user.skip", CacheItemOutcome.SKIPPED, freedBytesDelta = 900L)
        controller.recordItemOutcome(id, "com.user.fail", CacheItemOutcome.FAILED, freedBytesDelta = 800L)

        val st = controller.state.value
        assertEquals(CacheClearStatus.COMPLETED, st.status)
        assertEquals(1200L, st.measuredFreedBytes)
        assertEquals(1200L, st.freedBytes)

        // Post-clean scan preserves exact per-app measured delta instead of global diff.
        assertTrue(controller.recordPostCleanScan(id, afterTotalBytes = 1000L))
        assertEquals(1200L, controller.state.value.freedBytes)
    }

    @Test
    fun postCleanScanDoesNotFakeFreedBytesWhenZeroSucceeded() {
        val controller = CacheClearSessionController()
        val id = controller.startCleaning(
            targets = listOf(
                CacheQueueTarget("com.user.skip", "SkipApp"),
                CacheQueueTarget("com.user.fail", "FailApp"),
            ),
            beforeTotalBytes = 4000L,
        )!!

        controller.recordItemOutcome(id, "com.user.skip", CacheItemOutcome.SKIPPED)
        controller.recordItemOutcome(id, "com.user.fail", CacheItemOutcome.FAILED)
        assertEquals(0, controller.state.value.succeededCount)
        assertNull(controller.state.value.freedBytes)

        // Even if background cache shrank by 1500L, freedBytes must stay null when 0 apps succeeded.
        assertTrue(controller.recordPostCleanScan(id, afterTotalBytes = 2500L))
        assertNull(controller.state.value.freedBytes)
        // Duplicate post-clean scan for same session is rejected.
        assertFalse(controller.recordPostCleanScan(id, afterTotalBytes = 1000L))
    }

    @Test
    fun selectionHelper_selectAllDeselectAllToggleAndDeduplicate() {
        val available = listOf("com.a", "com.b", "com.a", "  com.c  ", "")
        val all = CacheSelectionHelper.selectAll(available)
        assertEquals(setOf("com.a", "com.b", "com.c"), all)

        val toggledOff = CacheSelectionHelper.toggle(all, "com.b", all)
        assertEquals(setOf("com.a", "com.c"), toggledOff)

        // Toggling unknown package has no effect.
        assertEquals(toggledOff, CacheSelectionHelper.toggle(toggledOff, "com.unknown", all))

        val toggledOn = CacheSelectionHelper.toggle(toggledOff, "com.b", all)
        assertEquals(setOf("com.a", "com.b", "com.c"), toggledOn)

        val normalized = CacheSelectionHelper.normalize(available, setOf("com.b", "com.removed", "com.b"))
        assertEquals(setOf("com.b"), normalized)

        assertTrue(CacheSelectionHelper.deselectAll().isEmpty())
    }

    @Test
    fun selectionHelper_reconcilePreservesDeselectionsAndAutoSelectsNewApps() {
        val initial = CacheSelectionHelper.reconcileAfterRescan(
            previousAvailable = emptySet(),
            previousSelected = emptySet(),
            newAvailable = listOf("com.a", "com.b"),
            hasInitializedSelection = false,
        )
        assertEquals(setOf("com.a", "com.b"), initial)

        // User deselects com.b; com.c appears on rescan; com.a remains selected.
        val afterRescan = CacheSelectionHelper.reconcileAfterRescan(
            previousAvailable = setOf("com.a", "com.b"),
            previousSelected = setOf("com.a"),
            newAvailable = listOf("com.a", "com.b", "com.c"),
            hasInitializedSelection = true,
        )
        assertEquals(setOf("com.a", "com.c"), afterRescan)

        // User deselects everything, rescan finds same apps -> stays empty.
        val keptEmpty = CacheSelectionHelper.reconcileAfterRescan(
            previousAvailable = setOf("com.a", "com.b", "com.c"),
            previousSelected = emptySet(),
            newAvailable = listOf("com.a", "com.b", "com.c"),
            hasInitializedSelection = true,
        )
        assertTrue(keptEmpty.isEmpty())
    }
}
