package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.buildSosSequence
import com.example.aerokit.ui.screens.strobeHalfPeriodMs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FlashlightTest {

    @Test
    fun flashlightIsRegisteredSearchableAndRoutable() {
        val tool = ToolRegistry.toolById("flashlight")
        assertNotNull(tool)
        assertEquals("Flashlight", tool?.name)
        assertEquals(ToolRegistry.CATEGORY_PRODUCTIVITY, tool?.categoryId)
        assertEquals(AeroTool.FLASHLIGHT, tool?.icon)
        assertEquals(Screen.Flashlight.route, tool?.route)
        assertEquals(Screen.Flashlight.route, MainActivity.resolveSafeNavigationRoute(Screen.Flashlight.route))
        assertEquals(AeroTool.FLASHLIGHT, AeroTool.resolveForName("Flashlight", ToolRegistry.CATEGORY_PRODUCTIVITY))
        assertEquals(AeroTool.FLASHLIGHT, AeroTool.resolveForName("Torch", ToolRegistry.CATEGORY_PRODUCTIVITY))

        assertTrue(ToolRegistry.searchTools("flashlight").any { it.id == "flashlight" })
        assertTrue(ToolRegistry.searchTools("strobe").any { it.id == "flashlight" })
        assertTrue(ToolRegistry.searchTools("sos").any { it.id == "flashlight" })
    }

    @Test
    fun strobeHalfPeriodConvertsAndClampsCorrectly() {
        assertEquals(500L, strobeHalfPeriodMs(1f))
        assertEquals(100L, strobeHalfPeriodMs(5f))
        assertEquals(50L, strobeHalfPeriodMs(10f))
        assertEquals(500L, strobeHalfPeriodMs(0f))
        assertEquals(42L, strobeHalfPeriodMs(100f))
        assertEquals(100L, strobeHalfPeriodMs(Float.NaN))
    }

    @Test
    fun sosSequenceMatchesStandardMorseRatios() {
        val unit = 200L
        val seq = buildSosSequence(unit)
        val onPulses = seq.filter { it.isOn }
        assertEquals(9, onPulses.size)
        // S (3 dots), O (3 dashes), S (3 dots)
        assertEquals(
            listOf(unit, unit, unit, unit * 3L, unit * 3L, unit * 3L, unit, unit, unit),
            onPulses.map { it.durationMs }
        )
        assertEquals(listOf(0, 0, 0, 1, 1, 1, 2, 2, 2), onPulses.map { it.letterIndex })
        assertFalse(seq.last().isOn)
        assertEquals(unit * 7L, seq.last().durationMs)
    }
}
