package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.STANDARD_SEA_LEVEL_HPA
import com.example.aerokit.ui.screens.calculateAltitudeMeters
import com.example.aerokit.ui.screens.calculateSeaLevelPressureFromKnownAltitude
import com.example.aerokit.ui.screens.classifyBarometricCondition
import com.example.aerokit.ui.screens.classifyPressureTrend
import com.example.aerokit.ui.screens.hpaToInHg
import com.example.aerokit.ui.screens.hpaToMmHg
import com.example.aerokit.ui.screens.metersToFeet
import com.example.aerokit.ui.screens.pressureGaugeFraction
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AltimeterTest {

    @Test
    fun altimeterIsRegisteredSearchableAndRoutable() {
        val tool = ToolRegistry.toolById("altimeter")
        assertNotNull(tool)
        assertEquals("Altimeter", tool?.name)
        assertEquals(ToolRegistry.CATEGORY_PRODUCTIVITY, tool?.categoryId)
        assertEquals(AeroTool.ALTIMETER, tool?.icon)
        assertEquals(Screen.Altimeter.route, tool?.route)
        assertEquals(Screen.Altimeter.route, MainActivity.resolveSafeNavigationRoute(Screen.Altimeter.route))
        assertEquals(AeroTool.ALTIMETER, AeroTool.resolveForName("Altimeter", ToolRegistry.CATEGORY_PRODUCTIVITY))
        assertEquals(AeroTool.ALTIMETER, AeroTool.resolveForName("Barometer", ToolRegistry.CATEGORY_PRODUCTIVITY))

        assertTrue(ToolRegistry.searchTools("altimeter").any { it.id == "altimeter" })
        assertTrue(ToolRegistry.searchTools("barometer").any { it.id == "altimeter" })
        assertTrue(ToolRegistry.searchTools("altitude").any { it.id == "altimeter" })
    }

    @Test
    fun barometricAltitudeAndQnhCalibrationAreAccurate() {
        assertEquals(0f, calculateAltitudeMeters(STANDARD_SEA_LEVEL_HPA), 0.05f)
        val altAt900 = calculateAltitudeMeters(900f, STANDARD_SEA_LEVEL_HPA)
        assertTrue(altAt900 in 980f..1000f)
        assertTrue(calculateAltitudeMeters(1030f, STANDARD_SEA_LEVEL_HPA) < -100f)
        assertEquals(0f, calculateAltitudeMeters(0f), 0.001f)
        assertEquals(0f, calculateAltitudeMeters(Float.NaN), 0.001f)

        val calibratedQnh = calculateSeaLevelPressureFromKnownAltitude(900f, altAt900)
        assertEquals(STANDARD_SEA_LEVEL_HPA, calibratedQnh, 0.25f)
    }

    @Test
    fun unitConversionsGaugeAndTrendHandleEdges() {
        assertEquals(328.084f, metersToFeet(100f), 0.01f)
        assertEquals(29.921f, hpaToInHg(STANDARD_SEA_LEVEL_HPA), 0.01f)
        assertEquals(760.0f, hpaToMmHg(STANDARD_SEA_LEVEL_HPA), 0.1f)

        assertEquals(0f, pressureGaugeFraction(900f), 0.001f)
        assertEquals(0.5f, pressureGaugeFraction(1000f), 0.001f)
        assertEquals(1f, pressureGaugeFraction(1100f), 0.001f)
        assertEquals(0f, pressureGaugeFraction(Float.NaN), 0.001f)

        assertEquals("Collecting", classifyPressureTrend(listOf(1013f, 1013f)))
        assertEquals("Rising", classifyPressureTrend(listOf(1010.0f, 1010.1f, 1010.2f, 1010.4f, 1010.5f, 1010.6f)))
        assertEquals("Falling", classifyPressureTrend(listOf(1015.0f, 1014.9f, 1014.7f, 1014.4f, 1014.2f, 1014.0f)))
        assertEquals("Steady", classifyPressureTrend(listOf(1013.2f, 1013.21f, 1013.22f, 1013.2f, 1013.21f, 1013.22f)))

        assertEquals("Low Pressure", classifyBarometricCondition(992f).first)
        assertEquals("Normal Range", classifyBarometricCondition(1013.25f).first)
        assertEquals("High Pressure", classifyBarometricCondition(1028f).first)
    }
}
