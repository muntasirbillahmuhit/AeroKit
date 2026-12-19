package com.example.aerokit

import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.notifications.TimerAlarmNotifier
import com.example.aerokit.notifications.TimerAlarmReceiver
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PrecisionTimerPersistenceTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        PrecisionTimerEngine.resetForTesting(context)
    }

    @Test
    fun testStopwatchAndLapsPersistAcrossProcessDeath() {
        val wall0 = 1_700_000_000_000L
        val rt0 = 10_000L

        PrecisionTimerEngine.ensureLoaded(context, nowRealtimeMs = rt0, nowWallClockMs = wall0)
        PrecisionTimerEngine.toggleStopwatch(nowRealtimeMs = rt0, context = context, nowWallClockMs = wall0)
        PrecisionTimerEngine.recordLap(nowRealtimeMs = rt0 + 12_000L, context = context)
        PrecisionTimerEngine.toggleStopwatch(nowRealtimeMs = rt0 + 25_000L, context = context, nowWallClockMs = wall0 + 25_000L)

        // Simulate cold process restart by clearing in-memory cache without clearing SharedPreferences
        PrecisionTimerEngine.resetForTesting(context = null)
        PrecisionTimerEngine.ensureLoaded(context, nowRealtimeMs = rt0 + 30_000L, nowWallClockMs = wall0 + 30_000L)

        val restored = PrecisionTimerEngine.stopwatchState.value
        assertFalse(restored.isRunning)
        assertEquals(25_000L, restored.accumulatedMs)
        assertEquals(1, restored.laps.size)
        assertEquals(12_000L, restored.laps.first().lapDurationMs)
        assertEquals(12_000L, restored.laps.first().totalElapsedMs)
    }

    @Test
    fun testRunningCountdownRecoversAndReschedulesAfterReboot() {
        val wallStart = 1_700_000_000_000L
        val rtBeforeReboot = 500_000L

        PrecisionTimerEngine.ensureLoaded(context, nowRealtimeMs = rtBeforeReboot, nowWallClockMs = wallStart)
        PrecisionTimerEngine.setCountdownDuration(context, 120_000L)
        PrecisionTimerEngine.updateCountdownLabel("Workout", context)
        PrecisionTimerEngine.toggleCountdown(context, nowRealtimeMs = rtBeforeReboot, nowWallClockMs = wallStart)

        assertTrue(PrecisionTimerEngine.countdownState.value.isRunning)

        // Simulate device reboot: elapsedRealtime resets near 0 while 45s of wall time passed
        val rtAfterReboot = 4_000L
        val wallAfterReboot = wallStart + 45_000L
        PrecisionTimerEngine.resetForTesting(context = null)
        PrecisionTimerEngine.restoreAfterBootOrPackageUpdate(
            context = context,
            isReboot = true,
            nowRealtimeMs = rtAfterReboot,
            nowWallClockMs = wallAfterReboot
        )

        val restored = PrecisionTimerEngine.countdownState.value
        assertTrue(restored.isRunning)
        assertEquals(75_000L, restored.remainingMs)
        assertEquals(rtAfterReboot + 75_000L, restored.endRealtimeMs)
        assertEquals("Workout", restored.label)

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val nextAlarm = shadowOf(alarmManager).peekNextScheduledAlarm()
        assertNotNull(nextAlarm)
        assertEquals(rtAfterReboot + 75_000L, nextAlarm!!.triggerAtMs)
    }

    @Test
    fun testExpiredCountdownAfterRebootMarksAlarmTriggered() {
        val wallStart = 1_700_000_000_000L
        val rtBeforeReboot = 300_000L

        PrecisionTimerEngine.ensureLoaded(context, nowRealtimeMs = rtBeforeReboot, nowWallClockMs = wallStart)
        PrecisionTimerEngine.setCountdownDuration(context, 30_000L)
        PrecisionTimerEngine.toggleCountdown(context, nowRealtimeMs = rtBeforeReboot, nowWallClockMs = wallStart)

        // Simulate device powered off longer than countdown duration (60s passed)
        PrecisionTimerEngine.resetForTesting(context = null)
        PrecisionTimerEngine.restoreAfterBootOrPackageUpdate(
            context = context,
            isReboot = true,
            nowRealtimeMs = 3_000L,
            nowWallClockMs = wallStart + 60_000L
        )

        val restored = PrecisionTimerEngine.countdownState.value
        assertFalse(restored.isRunning)
        assertEquals(0L, restored.remainingMs)
        assertTrue(restored.alarmTriggered)
    }

    @Test
    fun testTimerAlarmReceiverUpdatesPersistedStateOnFinishAndDismiss() {
        PrecisionTimerEngine.ensureLoaded(context)
        PrecisionTimerEngine.setCountdownDuration(context, 10_000L)
        PrecisionTimerEngine.toggleCountdown(context)

        val receiver = TimerAlarmReceiver()
        receiver.onReceive(
            context,
            Intent(TimerAlarmNotifier.ACTION_TIMER_FINISHED).apply {
                putExtra(TimerAlarmNotifier.EXTRA_LABEL, "Focus")
                putExtra(TimerAlarmNotifier.EXTRA_SOUND, false)
                putExtra(TimerAlarmNotifier.EXTRA_VIBRATE, false)
                putExtra(TimerAlarmNotifier.EXTRA_NOTIFY, false)
            }
        )

        assertFalse(PrecisionTimerEngine.countdownState.value.isRunning)
        assertEquals(0L, PrecisionTimerEngine.countdownState.value.remainingMs)
        assertTrue(PrecisionTimerEngine.countdownState.value.alarmTriggered)

        receiver.onReceive(context, Intent(TimerAlarmNotifier.ACTION_DISMISS_ALARM))
        assertFalse(PrecisionTimerEngine.countdownState.value.alarmTriggered)
    }
}
