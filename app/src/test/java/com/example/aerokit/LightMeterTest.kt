package com.example.aerokit

import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.classifyIlluminance
import com.example.aerokit.ui.screens.formatLuxValue
import com.example.aerokit.ui.screens.luxGaugeFraction
import com.example.aerokit.ui.screens.luxToEv100
import com.example.aerokit.ui.screens.luxToFootCandles
import org.junit.Assert.*
import org.junit.Test

class LightMeterTest {

    @Test
    fun testLuxUnitConversionsAndLogGauge() {
        assertEquals(92.903f, luxToFootCandles(1000f), 0.05f)
        assertEquals(0f, luxToFootCandles(0f), 0.001f)

        // EV100 = log2(lux / 2.5): 250 lux -> log2(100) ~= 6.6438
        assertEquals(6.6438f, luxToEv100(250f), 0.01f)
        assertEquals(0f, luxToEv100(2.5f), 0.01f)

        // Log gauge spans 1..100,000 lx across [0.0..1.0]
        assertEquals(0f, luxGaugeFraction(1f), 0.001f)
        assertEquals(0.4f, luxGaugeFraction(100f), 0.001f)
        assertEquals(0.8f, luxGaugeFraction(10_000f), 0.001f)
        assertEquals(1.0f, luxGaugeFraction(100_000f), 0.001f)
    }

    @Test
    fun testIlluminanceClassificationAndFormatting() {
        assertEquals("Dark / Night", classifyIlluminance(4f).label)
        assertEquals("Dim Lighting", classifyIlluminance(25f).label)
        assertEquals("Living Space", classifyIlluminance(120f).label)
        assertEquals("Office / Reading", classifyIlluminance(350f).label)
        assertEquals("Bright Studio", classifyIlluminance(1200f).label)
        assertEquals("Daylight / Sun", classifyIlluminance(18_000f).label)

        assertEquals("4.5", formatLuxValue(4.5f))
        assertEquals("350", formatLuxValue(350f))
        assertEquals("12,500", formatLuxValue(12_500f))
    }

    @Test
    fun testLightMeterRegisteredAndNoWidgetToolsInAppRegistry() {
        val tool = ToolRegistry.toolById("light_meter")
        assertNotNull(tool)
        assertEquals(Screen.LightMeter.route, tool!!.route)
        assertEquals(AeroTool.LIGHT_METER, AeroTool.resolveForName(tool.name, tool.categoryId))

        // Ensure widget terminology is completely hidden from in-app tool catalog
        ToolRegistry.tools.forEach { item ->
            assertFalse("Tool ${item.id} should not mention widget in name", item.name.contains("widget", ignoreCase = true))
            assertFalse("Tool ${item.id} should not mention widget in description", item.description.contains("widget", ignoreCase = true))
            assertFalse("Tool ${item.id} should not mention widget in subtitle", item.shortSubtitle.contains("widget", ignoreCase = true))
        }
    }
}
