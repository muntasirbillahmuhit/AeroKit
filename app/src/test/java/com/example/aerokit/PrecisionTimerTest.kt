package com.example.aerokit

import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.StopwatchLap
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.data.computeLapStatistics
import com.example.aerokit.data.computeRemainingMs
import com.example.aerokit.data.formatCountdownTime
import com.example.aerokit.data.formatStopwatchTime
import org.junit.Assert.*
import org.junit.Test

class PrecisionTimerTest {

    @Test
    fun testStopwatchFormattingAndHoursRollover() {
        assertEquals("00:00.00", formatStopwatchTime(0L))
        assertEquals("01:05.42", formatStopwatchTime(65_420L))
        assertEquals("1:01:01.05", formatStopwatchTime(3_661_050L))
        assertEquals("00:00.00", formatStopwatchTime(-500L))
    }

    @Test
    fun testCountdownFormattingAndRemainingMath() {
        assertEquals("00:00", formatCountdownTime(0L))
        assertEquals("00:01", formatCountdownTime(250L))
        assertEquals("05:00", formatCountdownTime(300_000L))
        assertEquals("01:02:03", formatCountdownTime(3_723_000L))

        assertEquals(4_500L, computeRemainingMs(10_000L, 5_500L))
        assertEquals(0L, computeRemainingMs(10_000L, 12_000L))
    }

    @Test
    fun testLapStatisticsAndEngineRecording() {
        val laps = listOf(
            StopwatchLap(lapNumber = 3, lapDurationMs = 12_000L, totalElapsedMs = 36_000L),
            StopwatchLap(lapNumber = 2, lapDurationMs = 9_500L, totalElapsedMs = 24_000L),
            StopwatchLap(lapNumber = 1, lapDurationMs = 14_500L, totalElapsedMs = 14_500L)
        )
        val stats = computeLapStatistics(laps)
        assertNotNull(stats)
        assertEquals(2, stats!!.fastestLapNumber)
        assertEquals(1, stats.slowestLapNumber)
        assertEquals(9_500L, stats.fastestMs)
        assertEquals(14_500L, stats.slowestMs)
        assertEquals(12_000L, stats.averageMs)

        assertNull(computeLapStatistics(emptyList()))

        PrecisionTimerEngine.resetStopwatch()
        PrecisionTimerEngine.toggleStopwatch(nowRealtimeMs = 1_000L)
        PrecisionTimerEngine.recordLap(nowRealtimeMs = 11_000L) // Lap 1 = 10s
        PrecisionTimerEngine.recordLap(nowRealtimeMs = 26_000L) // Lap 2 = 15s
        PrecisionTimerEngine.toggleStopwatch(nowRealtimeMs = 30_000L) // Pause at 29s

        val state = PrecisionTimerEngine.stopwatchState.value
        assertFalse(state.isRunning)
        assertEquals(29_000L, state.accumulatedMs)
        assertEquals(2, state.laps.size)
        assertEquals(2, state.laps.first().lapNumber)
        assertEquals(15_000L, state.laps.first().lapDurationMs)
        assertEquals(25_000L, state.laps.first().totalElapsedMs)

        PrecisionTimerEngine.resetStopwatch()
    }

    @Test
    fun testStopwatchAndTimerRegistryEntriesExist() {
        assertNotNull(ToolRegistry.toolById("stopwatch"))
        assertNotNull(ToolRegistry.toolById("countdown_timer"))
    }
}
