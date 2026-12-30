package com.example

import com.example.data.logic.CalculatorLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalculatorLogicTest {

    @Test
    fun evaluateArithmetic_respectsOperatorPrecedence() {
        assertEquals(14.0, CalculatorLogic.evaluateArithmeticExpression("2+3×4"), 1e-9)
        assertEquals(10.0, CalculatorLogic.evaluateArithmeticExpression("20÷2"), 1e-9)
        assertEquals(7.5, CalculatorLogic.evaluateArithmeticExpression("10−2.5"), 1e-9)
        assertEquals(-3.0, CalculatorLogic.evaluateArithmeticExpression("-5+2"), 1e-9)
    }

    @Test
    fun evaluateArithmetic_handlesPercentagesAndWhitespace() {
        assertEquals(0.5, CalculatorLogic.evaluateArithmeticExpression(" 50% "), 1e-9)
        assertEquals(1.5, CalculatorLogic.evaluateArithmeticExpression("1 + 50%"), 1e-9)
    }

    @Test(expected = ArithmeticException::class)
    fun evaluateArithmetic_divisionByZeroThrows() {
        CalculatorLogic.evaluateArithmeticExpression("10/0")
    }

    @Test(expected = IllegalArgumentException::class)
    fun evaluateArithmetic_emptyExpressionThrows() {
        CalculatorLogic.evaluateArithmeticExpression("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun evaluateArithmetic_trailingGarbageThrows() {
        CalculatorLogic.evaluateArithmeticExpression("2+2abc")
    }

    @Test
    fun evaluateForLivePreview_stripsTrailingOperator() {
        assertEquals("12", CalculatorLogic.evaluateForLivePreview("12+"))
        assertEquals("0", CalculatorLogic.evaluateForLivePreview(""))
    }

    @Test
    fun calculatePercentage_allModesAndEdgeCases() {
        val m0 = CalculatorLogic.calculatePercentage(0, "20", "250")
        assertNull(m0.errorMessage)
        assertEquals("50", m0.answerValue)

        val m1 = CalculatorLogic.calculatePercentage(1, "25", "200")
        assertNull(m1.errorMessage)
        assertEquals("12.5%", m1.answerValue)

        val m1Zero = CalculatorLogic.calculatePercentage(1, "10", "0")
        assertNotNull(m1Zero.errorMessage)

        val m2 = CalculatorLogic.calculatePercentage(2, "100", "125")
        assertNull(m2.errorMessage)
        assertEquals("+25%", m2.answerValue)

        val m2Zero = CalculatorLogic.calculatePercentage(2, "0", "100")
        assertNotNull(m2Zero.errorMessage)
    }

    @Test
    fun calculateAgeBreakdown_validatesDatesAndHandlesLeapDay() {
        val leap = CalculatorLogic.calculateAgeBreakdown(2000, 2, 29)
        assertNotNull(leap)
        assertTrue(leap!!.years >= 20)
        assertTrue(leap.daysUntilNextBirthday in 0L..366L)

        assertNull(CalculatorLogic.calculateAgeBreakdown(1899, 1, 1))
        assertNull(CalculatorLogic.calculateAgeBreakdown(2023, 2, 29))
        assertNull(CalculatorLogic.calculateAgeBreakdown(2099, 1, 1))
    }
}
