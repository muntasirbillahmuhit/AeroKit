package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.screens.classifyNoiseEnvironment
import com.example.aerokit.ui.screens.computeRmsAmplitude
import com.example.aerokit.ui.screens.rmsToDecibels
import com.example.aerokit.ui.screens.smoothDecibels
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class HardwareAndTelemetryFallbackTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("aerokit_widget_prefs", Context.MODE_PRIVATE).edit().clear().apply()
    }

    @Test
    fun widgetBatteryReturnsUnavailableSentinelInsteadOfFakePercentage() {
        // Without a sticky ACTION_BATTERY_CHANGED broadcast, battery must report -1 (unavailable), never fake 85
        val level = WidgetDataRepository.getBatteryLevel(context)
        assertEquals(-1, level)
        assertFalse(WidgetDataRepository.isCharging(context))
    }

    @Test
    fun widgetMemoryDoesNotReturnHardcodedFakeValuesWhenUnavailable() {
        val memory = WidgetDataRepository.getMemoryInfo(context)
        assertNotEquals("3.2 / 6.0 GB", memory)
    }

    @Test
    fun corruptedWidgetJsonRecoversToDefaultsCleanly() {
        context.getSharedPreferences("aerokit_widget_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("widget_todos", "{not_valid_json")
            .putString("widget_notes", "[broken")
            .apply()

        val todos = WidgetDataRepository.getTodos(context)
        val notes = WidgetDataRepository.getNotes(context)

        assertTrue(todos.isNotEmpty())
        assertTrue(notes.isNotEmpty())
    }

    @Test
    fun soundMeterMathClampsAndClassifiesSafely() {
        assertEquals(0.0, computeRmsAmplitude(shortArrayOf(), 0), 0.0001)
        val rms = computeRmsAmplitude(shortArrayOf(16384, -16384), 2)
        assertEquals(0.5, rms, 0.01)

        val quietDb = rmsToDecibels(0.0, calibrationOffsetDb = 0f)
        val clippedMaxDb = rmsToDecibels(10.0, calibrationOffsetDb = 30f)
        assertTrue(quietDb in 0f..120f)
        assertEquals(120f, clippedMaxDb, 0.001f)

        val smoothed = smoothDecibels(40f, 80f, alpha = 0.25f)
        assertEquals(50f, smoothed, 0.001f)

        assertEquals("Very Quiet", classifyNoiseEnvironment(20f).label)
        assertEquals("Very Loud", classifyNoiseEnvironment(95f).label)
    }
}
