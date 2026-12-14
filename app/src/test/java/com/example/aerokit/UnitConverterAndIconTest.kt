package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.ConverterCategory
import com.example.aerokit.data.CurrencyRatesSnapshot
import com.example.aerokit.data.CurrencyRepository
import com.example.aerokit.data.RateSource
import com.example.aerokit.data.UnitConverterEngine
import com.example.aerokit.ui.icons.AeroCategory
import com.example.aerokit.ui.icons.AeroTool
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class UnitConverterAndIconTest {

    @Test
    fun testLengthConversions() {
        val meters = UnitConverterEngine.convert(ConverterCategory.LENGTH, 2.5, "km", "m")
        assertEquals(2500.0, meters, 0.0001)

        val feet = UnitConverterEngine.convert(ConverterCategory.LENGTH, 1.0, "mi", "ft")
        assertEquals(5280.0, feet, 0.01)

        val inches = UnitConverterEngine.convert(ConverterCategory.LENGTH, 25.4, "mm", "in")
        assertEquals(1.0, inches, 0.0001)
    }

    @Test
    fun testWeightConversions() {
        val pounds = UnitConverterEngine.convert(ConverterCategory.WEIGHT, 1.0, "kg", "lb")
        assertEquals(2.20462, pounds, 0.001)

        val grams = UnitConverterEngine.convert(ConverterCategory.WEIGHT, 2.5, "kg", "g")
        assertEquals(2500.0, grams, 0.0001)

        val ounces = UnitConverterEngine.convert(ConverterCategory.WEIGHT, 1.0, "lb", "oz")
        assertEquals(16.0, ounces, 0.001)
    }

    @Test
    fun testTemperatureConversions() {
        // Freezing & Boiling
        assertEquals(32.0, UnitConverterEngine.convert(ConverterCategory.TEMPERATURE, 0.0, "C", "F"), 0.0001)
        assertEquals(212.0, UnitConverterEngine.convert(ConverterCategory.TEMPERATURE, 100.0, "C", "F"), 0.0001)
        assertEquals(273.15, UnitConverterEngine.convert(ConverterCategory.TEMPERATURE, 0.0, "C", "K"), 0.0001)

        // -40 parity
        assertEquals(-40.0, UnitConverterEngine.convert(ConverterCategory.TEMPERATURE, -40.0, "F", "C"), 0.0001)

        // Kelvin to Fahrenheit
        assertEquals(68.0, UnitConverterEngine.convert(ConverterCategory.TEMPERATURE, 293.15, "K", "F"), 0.01)
    }

    @Test
    fun testCurrencyConversionCrossRatesAndBaseline() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val baseline = CurrencyRepository.getCachedOrBaseline(context, "USD")
        assertEquals("USD", baseline.baseCode)
        assertTrue(baseline.rates.containsKey("EUR"))
        assertTrue(baseline.rates.containsKey("BDT"))

        val customSnapshot = CurrencyRatesSnapshot(
            baseCode = "USD",
            rates = mapOf("USD" to 1.0, "EUR" to 0.90, "GBP" to 0.80),
            updatedAtMillis = 1000L,
            source = RateSource.LIVE
        )
        assertEquals(90.0, CurrencyRepository.convertCurrency(100.0, "USD", "EUR", customSnapshot), 0.001)
        // Cross conversion EUR -> GBP = (100 / 0.90) * 0.80 = 88.8888...
        assertEquals(88.8888, CurrencyRepository.convertCurrency(100.0, "EUR", "GBP", customSnapshot), 0.001)
    }

    @Test
    fun testAllToolIconsAndCategoriesValid() {
        AeroCategory.entries.forEach { category ->
            assertNotNull(category.vector)
            assertTrue(category.title.isNotBlank())
        }
        AeroTool.entries.forEach { tool ->
            assertNotNull(tool.vector)
            assertTrue(tool.label.isNotBlank())
        }

        // Verify resolution for key tools
        assertEquals(AeroTool.CURRENCY_CONVERTER, AeroTool.resolveForName("Currency Converter", "converter"))
        assertEquals(AeroTool.TEMPERATURE_CONVERTER, AeroTool.resolveForName("Temperature Converter", "converter"))
        assertEquals(AeroTool.QR_GENERATOR, AeroTool.resolveForName("QR Generator", "developer"))
        assertEquals(AeroTool.PASSWORD_GENERATOR, AeroTool.resolveForName("Password Generator", "developer"))
        assertEquals(AeroTool.JSON_FORMATTER, AeroTool.resolveForName("JSON Formatter", "developer"))
        assertEquals(AeroTool.SCIENTIFIC_CALCULATOR, AeroTool.resolveForName("Scientific Calculator", "calculator"))
        assertEquals(AeroTool.BATTERY_INFO, AeroTool.resolveForName("Battery Information", "developer"))
    }
}
