package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.DIAGNOSTIC_PATTERNS
import com.example.aerokit.ui.screens.buildCustomSequenceWaveform
import com.example.aerokit.ui.screens.formatWaveformSummary
import org.junit.Assert.*
import org.junit.Test

class HapticTesterTest {

    @Test
    fun testCustomSequenceWaveformGeneration() {
        val steps = listOf(true, false, true, true, false, false, true, false)
        val (timings, amplitudes) = buildCustomSequenceWaveform(
            steps = steps,
            stepDurationMs = 80L,
            amplitude = 200
        )

        assertEquals(steps.size + 1, timings.size)
        assertEquals(timings.size, amplitudes.size)
        assertEquals(0L, timings[0])
        assertEquals(0, amplitudes[0])

        assertEquals(80L, timings[1])
        assertEquals(200, amplitudes[1])
        assertEquals(0, amplitudes[2])
        assertEquals(200, amplitudes[3])
        assertEquals(200, amplitudes[4])
        assertEquals(0, amplitudes[5])

        // Empty sequence safety
        val (emptyT, emptyA) = buildCustomSequenceWaveform(emptyList(), 80L, 200)
        assertEquals(1, emptyT.size)
        assertEquals(0, emptyA[0])
    }

    @Test
    fun testDiagnosticPatternsValidAndFormatted() {
        assertTrue(DIAGNOSTIC_PATTERNS.size >= 4)
        DIAGNOSTIC_PATTERNS.forEach { preset ->
            assertEquals("Preset ${preset.id} timings and amplitudes must match", preset.timings.size, preset.amplitudes.size)
            assertTrue(preset.timings.sum() > 0L)
            assertTrue(preset.amplitudes.all { it in 0..255 })
            assertTrue(formatWaveformSummary(preset.timings).contains("ms"))
        }
    }

    @Test
    fun testHapticTesterRegisteredInRegistryAndIcons() {
        val tool = ToolRegistry.toolById("haptic_tester")
        assertNotNull(tool)
        assertEquals(Screen.HapticTester.route, tool!!.route)
        assertEquals(ToolRegistry.CATEGORY_DEVELOPER, tool.categoryId)
        assertEquals(AeroTool.HAPTIC_TESTER, AeroTool.resolveForName(tool.name, tool.categoryId))
    }
}
