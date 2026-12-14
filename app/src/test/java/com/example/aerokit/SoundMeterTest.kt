package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.classifyNoiseEnvironment
import com.example.aerokit.ui.screens.computeRmsAmplitude
import com.example.aerokit.ui.screens.rmsToDecibels
import com.example.aerokit.ui.screens.smoothDecibels
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class SoundMeterTest {

    @Test
    fun testComputeRmsAmplitudeSilenceAndSineWave() {
        val silence = ShortArray(256) { 0 }
        assertEquals(0.0, computeRmsAmplitude(silence, silence.size), 1e-9)

        // Constant full-scale half-amplitude square wave: +/- 16384 -> normalized +/- 0.5 -> RMS = 0.5
        val square = ShortArray(128) { idx -> if (idx % 2 == 0) 16384 else -16384 }
        assertEquals(0.5, computeRmsAmplitude(square, square.size), 1e-4)

        assertEquals(0.0, computeRmsAmplitude(square, 0), 1e-9)
    }

    @Test
    fun testRmsToDecibelsAndCalibration() {
        // 0.0 RMS floors cleanly near 0 dB
        val floorDb = rmsToDecibels(0.0)
        assertEquals(0f, floorDb, 0.01f)

        // 1.0 RMS (0 dBFS) equals referenceFullScaleDb (94 dB)
        val fullScaleDb = rmsToDecibels(1.0)
        assertEquals(94f, fullScaleDb, 0.01f)

        // 0.1 RMS (-20 dBFS) -> 74 dB
        assertEquals(74f, rmsToDecibels(0.1), 0.05f)

        // Calibration offset shifts result symmetrically and clamps to [0, 120]
        assertEquals(79f, rmsToDecibels(0.1, calibrationOffsetDb = 5f), 0.05f)
        assertEquals(69f, rmsToDecibels(0.1, calibrationOffsetDb = -5f), 0.05f)
        assertEquals(120f, rmsToDecibels(1.0, calibrationOffsetDb = 40f), 0.01f)
    }

    @Test
    fun testNoiseClassificationAndSmoothing() {
        assertEquals("Very Quiet", classifyNoiseEnvironment(22f).label)
        assertEquals("Quiet Room", classifyNoiseEnvironment(40f).label)
        assertEquals("Moderate", classifyNoiseEnvironment(62f).label)
        assertEquals("Loud", classifyNoiseEnvironment(78f).label)
        assertEquals("Very Loud", classifyNoiseEnvironment(95f).label)

        val smoothed = smoothDecibels(previousDb = 40f, targetDb = 80f, alpha = 0.25f)
        assertTrue(abs(smoothed - 50f) < 0.01f)
    }

    @Test
    fun testSoundMeterRegisteredInRegistryAndIcons() {
        val tool = ToolRegistry.toolById("sound_meter")
        assertNotNull(tool)
        assertEquals(Screen.SoundMeter.route, tool!!.route)
        assertEquals(ToolRegistry.CATEGORY_PRODUCTIVITY, tool.categoryId)
        assertEquals(AeroTool.SOUND_METER, AeroTool.resolveForName(tool.name, tool.categoryId))
    }
}
