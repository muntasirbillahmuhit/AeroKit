package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.classifyMagnetometerReading
import com.example.aerokit.ui.screens.computeRelativeMagneticDelta
import com.example.aerokit.ui.screens.magnetometerGaugeFraction
import com.example.aerokit.ui.screens.microTeslaToMilliGauss
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MagnetometerTest {

    @Test
    fun magnetometerIsRegisteredSearchableAndRoutable() {
        val tool = ToolRegistry.toolById("magnetometer")
        assertNotNull(tool)
        assertEquals("Magnetometer", tool?.name)
        assertEquals(ToolRegistry.CATEGORY_PRODUCTIVITY, tool?.categoryId)
        assertEquals(AeroTool.MAGNETOMETER, tool?.icon)
        assertEquals(Screen.Magnetometer.route, tool?.route)
        assertEquals(Screen.Magnetometer.route, MainActivity.resolveSafeNavigationRoute(Screen.Magnetometer.route))
        assertEquals(AeroTool.MAGNETOMETER, AeroTool.resolveForName("Magnetometer", ToolRegistry.CATEGORY_PRODUCTIVITY))

        assertTrue(ToolRegistry.searchTools("magnet").any { it.id == "magnetometer" })
        assertTrue(ToolRegistry.searchTools("emf").any { it.id == "magnetometer" })
    }

    @Test
    fun unitConversionAndGaugeFractionClampSafely() {
        assertEquals(0f, microTeslaToMilliGauss(0f), 0.001f)
        assertEquals(500f, microTeslaToMilliGauss(50f), 0.001f)
        assertEquals(0f, microTeslaToMilliGauss(Float.NaN), 0.001f)

        assertEquals(0f, magnetometerGaugeFraction(0f), 0.001f)
        assertEquals(0.25f, magnetometerGaugeFraction(50f, 200f), 0.001f)
        assertEquals(1f, magnetometerGaugeFraction(400f, 200f), 0.001f)
        assertEquals(0f, magnetometerGaugeFraction(Float.NaN), 0.001f)
        assertEquals(0f, magnetometerGaugeFraction(50f, 0f), 0.001f)
    }

    @Test
    fun relativeDeltaAndClassificationHandleAllRanges() {
        assertEquals(5f, computeRelativeMagneticDelta(13f, 14f, 10f, 10f, 10f, 10f), 0.001f)
        assertEquals("Weak Field", classifyMagnetometerReading(10f).first)
        assertEquals("Normal Earth Field", classifyMagnetometerReading(45f).first)
        assertEquals("Interference", classifyMagnetometerReading(100f).first)
        assertEquals("Strong Source", classifyMagnetometerReading(180f).first)
        assertEquals("Unavailable", classifyMagnetometerReading(Float.NaN).first)
    }
}
