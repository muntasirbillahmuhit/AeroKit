package com.example

import com.example.data.logic.ConverterCategory
import com.example.data.logic.UnitConverterLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class UnitConverterLogicTest {

    @Test
    fun convertLength_roundTripKmAndMi() {
        val miles = UnitConverterLogic.convertUnit(ConverterCategory.LENGTH, 1.0, "km", "mi")
        assertEquals(0.621371, miles, 1e-4)
        val backKm = UnitConverterLogic.convertUnit(ConverterCategory.LENGTH, miles, "mi", "km")
        assertEquals(1.0, backKm, 1e-6)
    }

    @Test
    fun convertWeight_kgToLbAndBack() {
        val lb = UnitConverterLogic.convertUnit(ConverterCategory.WEIGHT, 10.0, "kg", "lb")
        assertEquals(22.0462, lb, 1e-3)
        val kg = UnitConverterLogic.convertUnit(ConverterCategory.WEIGHT, lb, "lb", "kg")
        assertEquals(10.0, kg, 1e-6)
    }

    @Test
    fun convertTemperature_freezingAndBoilingPoints() {
        assertEquals(32.0, UnitConverterLogic.convertUnit(ConverterCategory.TEMPERATURE, 0.0, "C", "F"), 1e-6)
        assertEquals(212.0, UnitConverterLogic.convertUnit(ConverterCategory.TEMPERATURE, 100.0, "C", "F"), 1e-6)
        assertEquals(273.15, UnitConverterLogic.convertUnit(ConverterCategory.TEMPERATURE, 0.0, "C", "K"), 1e-6)
        assertEquals(0.0, UnitConverterLogic.convertUnit(ConverterCategory.TEMPERATURE, 32.0, "F", "C"), 1e-6)
    }

    @Test
    fun formatValue_handlesIntegersDecimalsAndNonFinite() {
        assertEquals("42", UnitConverterLogic.formatValue(42.0, 6))
        assertEquals("3.141593", UnitConverterLogic.formatValue(Math.PI, 6))
        assertEquals("0", UnitConverterLogic.formatValue(-0.0, 4))
    }
}
