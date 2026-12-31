package com.example

import com.example.data.logic.CalculatorLogic
import com.example.data.logic.TimeZoneLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class BmiAndTimeZoneTest {

    @Test
    fun calculateBmi_matchesWhoAdultCategoriesAndRejectsInvalidInputs() {
        assertNull(CalculatorLogic.calculateBmi(0.0, 70.0))
        assertNull(CalculatorLogic.calculateBmi(170.0, -10.0))
        assertNull(CalculatorLogic.calculateBmi(Double.NaN, 70.0))

        val normal = CalculatorLogic.calculateBmi(175.0, 70.0)
        assertNotNull(normal)
        assertEquals(22.857, normal!!.bmi, 0.01)
        assertEquals(CalculatorLogic.BmiCategory.NORMAL, normal.category)

        assertEquals(CalculatorLogic.BmiCategory.UNDERWEIGHT, CalculatorLogic.calculateBmi(180.0, 55.0)!!.category)
        assertEquals(CalculatorLogic.BmiCategory.OVERWEIGHT, CalculatorLogic.calculateBmi(170.0, 80.0)!!.category)
        assertEquals(CalculatorLogic.BmiCategory.OBESE_CLASS_I, CalculatorLogic.calculateBmi(170.0, 92.0)!!.category)
        assertEquals(CalculatorLogic.BmiCategory.OBESE_CLASS_II, CalculatorLogic.calculateBmi(170.0, 108.0)!!.category)
        assertEquals(CalculatorLogic.BmiCategory.OBESE_CLASS_III, CalculatorLogic.calculateBmi(170.0, 125.0)!!.category)
    }

    @Test
    fun timeZoneConvert_handlesDstDifferencesAndDefaultDhaka() {
        assertEquals("Asia/Dhaka", TimeZoneLogic.DEFAULT_FROM.zoneId)
        assertEquals("Bangladesh", TimeZoneLogic.DEFAULT_FROM.country)

        // Winter (Jan 15): London is UTC+0, Dhaka is UTC+6 -> -6h diff
        val winter = TimeZoneLogic.convert(
            year = 2026,
            monthZeroBased = 0,
            dayOfMonth = 15,
            hourOfDay = 12,
            minute = 0,
            fromZoneId = "Asia/Dhaka",
            toZoneId = "Europe/London",
            locale = Locale.US,
        )
        assertEquals("UTC+6", winter.sourceOffsetLabel)
        assertEquals("UTC+0", winter.targetOffsetLabel)
        assertEquals("-6h", winter.diffLabel)
        assertEquals("06:00 AM", winter.formattedTime)

        // Summer (Jul 15): London is BST (UTC+1), Dhaka is UTC+6 -> -5h diff
        val summer = TimeZoneLogic.convert(
            year = 2026,
            monthZeroBased = 6,
            dayOfMonth = 15,
            hourOfDay = 12,
            minute = 0,
            fromZoneId = "Asia/Dhaka",
            toZoneId = "Europe/London",
            locale = Locale.US,
        )
        assertEquals("UTC+6", summer.sourceOffsetLabel)
        assertEquals("UTC+1", summer.targetOffsetLabel)
        assertEquals("-5h", summer.diffLabel)
        assertEquals("07:00 AM", summer.formattedTime)

        // Search filter
        assertTrue(TimeZoneLogic.filterCities("tokyo").any { it.zoneId == "Asia/Tokyo" })
        assertTrue(TimeZoneLogic.filterCities("bangladesh").any { it.zoneId == "Asia/Dhaka" })
    }
}
