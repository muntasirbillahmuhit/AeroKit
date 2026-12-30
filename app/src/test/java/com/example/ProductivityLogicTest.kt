package com.example

import com.example.data.StopwatchLap
import com.example.data.logic.ProductivityLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductivityLogicTest {

    @Test
    fun timeFormatters_formatExpectedStrings() {
        assertEquals("01:05.23", ProductivityLogic.formatStopwatchTime(65_230L))
        assertEquals("01:01:05.00", ProductivityLogic.formatStopwatchTime(3_665_000L))
        assertEquals("05:00", ProductivityLogic.formatCountdownTime(5 * 60_000L))
        assertEquals("01:01:05", ProductivityLogic.formatCountdownTime(3_665_000L))
        assertEquals("25:00", ProductivityLogic.formatPomodoroTime(25 * 60))
    }

    @Test
    fun buildLapExportText_containsHeadersAndRows() {
        val laps = listOf(StopwatchLap(1, 12_340L, 12_340L))
        val text = ProductivityLogic.buildLapExportText(laps)
        assertTrue(text.contains("Lap"))
        assertTrue(text.contains("00:12.34"))
    }

    @Test
    fun weatherCodeToLabel_mapsKnownAndFallbackCodes() {
        assertEquals("Clear sky", ProductivityLogic.weatherCodeToLabel(0))
        assertEquals("Thunderstorm", ProductivityLogic.weatherCodeToLabel(95))
    }

    @Test
    fun buildCalendarMonth_clampsSelectedDayAndProducesValidGrid() {
        val snap = ProductivityLogic.buildCalendarMonth(0, 99)
        assertTrue(snap.rows.isNotEmpty())
        assertTrue(snap.rows.all { it.size == 7 })
        assertTrue(snap.clampedSelectedDay in 1..31)
    }
}
