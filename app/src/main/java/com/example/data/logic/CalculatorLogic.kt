package com.example.data.logic

import java.util.Calendar
import java.util.concurrent.TimeUnit
import kotlin.math.abs
import kotlin.math.floor

data class AgeBreakdown(
    val years: Int,
    val months: Int,
    val days: Int,
    val totalDays: Long,
    val daysUntilNextBirthday: Long,
)

data class PercentageOutcome(
    val answerLabel: String,
    val answerValue: String,
    val summary: String,
    val errorMessage: String? = null,
)

object CalculatorLogic {
    private val WHITESPACE_REGEX = Regex("\\s+")
    private val TRAILING_OPS = setOf('+', '-', '×', '÷')

    fun evaluateArithmeticExpression(raw: String): Double {
        val sanitized = raw
            .replace("×", "*")
            .replace("÷", "/")
            .replace("−", "-")
            .replace(WHITESPACE_REGEX, "")
        if (sanitized.isEmpty()) throw IllegalArgumentException("Empty expression")
        var index = 0

        fun parseNumber(): Double {
            val start = index
            if (index < sanitized.length && (sanitized[index] == '+' || sanitized[index] == '-')) index++
            var hasDigit = false
            while (index < sanitized.length && (sanitized[index] in '0'..'9' || sanitized[index] == '.')) {
                if (sanitized[index] in '0'..'9') hasDigit = true
                index++
            }
            if (hasDigit && index < sanitized.length && (sanitized[index] == 'e' || sanitized[index] == 'E')) {
                val expStart = index
                index++
                if (index < sanitized.length && (sanitized[index] == '+' || sanitized[index] == '-')) index++
                var expDigits = false
                while (index < sanitized.length && sanitized[index] in '0'..'9') {
                    expDigits = true
                    index++
                }
                if (!expDigits) index = expStart
            }
            if (!hasDigit) throw IllegalArgumentException("Expected number at index $start")
            var value = sanitized.substring(start, index).toDoubleOrNull()
                ?: throw IllegalArgumentException("Invalid number")
            if (!value.isFinite()) throw IllegalArgumentException("Invalid number")
            if (index < sanitized.length && sanitized[index] == '%') {
                value /= 100.0
                index++
            }
            return value
        }

        fun parseTerm(): Double {
            var value = parseNumber()
            while (index < sanitized.length) {
                val op = sanitized[index]
                if (op == '*' || op == '/') {
                    index++
                    val rhs = parseNumber()
                    value = if (op == '*') value * rhs else {
                        if (rhs == 0.0) throw ArithmeticException("Division by zero")
                        value / rhs
                    }
                    if (!value.isFinite()) throw ArithmeticException("Result overflow")
                } else break
            }
            return value
        }

        fun parseExpr(): Double {
            var value = parseTerm()
            while (index < sanitized.length) {
                val op = sanitized[index]
                if (op == '+' || op == '-') {
                    index++
                    val rhs = parseTerm()
                    value = if (op == '+') value + rhs else value - rhs
                    if (!value.isFinite()) throw ArithmeticException("Result overflow")
                } else break
            }
            return value
        }

        val out = parseExpr()
        if (index != sanitized.length) throw IllegalArgumentException("Unexpected trailing character")
        if (!out.isFinite()) throw ArithmeticException("Result overflow")
        return out
    }

    fun formatEvaluation(expr: String): String? {
        if (expr.isBlank()) return "0"
        return try {
            UnitConverterLogic.formatValue(evaluateArithmeticExpression(expr), 8)
        } catch (_: Exception) {
            null
        }
    }

    fun evaluateForLivePreview(expr: String): String? {
        if (expr.isBlank()) return "0"
        val trimmed = if (expr.last() in TRAILING_OPS) expr.dropLast(1) else expr
        if (trimmed.isBlank()) return "0"
        return formatEvaluation(trimmed)
    }

    fun calculatePercentage(mode: Int, rawA: String, rawB: String): PercentageOutcome {
        val label = when (mode) {
            0 -> "Result"
            1 -> "Percentage"
            else -> "Percentage Change"
        }
        val aParsed = if (rawA.isBlank()) 0.0 else rawA.trim().toDoubleOrNull()
        val bParsed = if (rawB.isBlank()) 0.0 else rawB.trim().toDoubleOrNull()
        if (aParsed == null || bParsed == null || !aParsed.isFinite() || !bParsed.isFinite()) {
            return PercentageOutcome(label, "—", "Enter valid numeric values.", "Enter valid numeric values.")
        }
        val aText = rawA.ifBlank { "0" }
        val bText = rawB.ifBlank { "0" }
        return when (mode) {
            0 -> {
                val res = (aParsed / 100.0) * bParsed
                if (!res.isFinite()) PercentageOutcome(label, "—", "Result exceeds range.", "Result exceeds numeric range.")
                else {
                    val fmt = UnitConverterLogic.formatValue(res, 4)
                    PercentageOutcome(label, fmt, "$aText% of $bText = $fmt")
                }
            }
            1 -> {
                if (bParsed == 0.0) PercentageOutcome(label, "—", "Whole value (Y) cannot be zero.", "Whole value (Y) cannot be zero.")
                else {
                    val res = (aParsed / bParsed) * 100.0
                    val fmt = UnitConverterLogic.formatValue(res, 4)
                    PercentageOutcome(label, "$fmt%", "$aText is $fmt% of $bText")
                }
            }
            else -> {
                if (aParsed == 0.0) PercentageOutcome(label, "—", "Initial value cannot be zero.", "Initial value cannot be zero.")
                else {
                    val res = ((bParsed - aParsed) / aParsed) * 100.0
                    val sign = if (res >= 0) "+" else ""
                    val fmt = UnitConverterLogic.formatValue(res, 4)
                    PercentageOutcome(label, "$sign$fmt%", "From $aText to $bText is $sign$fmt%")
                }
            }
        }
    }

    fun calculateAgeBreakdown(year: Int, monthOneBased: Int, day: Int): AgeBreakdown? {
        if (year < 1900 || monthOneBased !in 1..12 || day !in 1..31) return null
        val dob = Calendar.getInstance().apply {
            isLenient = false
            clear()
            set(year, monthOneBased - 1, day, 0, 0, 0)
        }
        try {
            dob.time
        } catch (_: Exception) {
            return null
        }
        val now = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        if (dob.after(now)) return null

        var years = now.get(Calendar.YEAR) - dob.get(Calendar.YEAR)
        var months = now.get(Calendar.MONTH) - dob.get(Calendar.MONTH)
        var days = now.get(Calendar.DAY_OF_MONTH) - dob.get(Calendar.DAY_OF_MONTH)
        if (days < 0) {
            months -= 1
            val prev = (now.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            days += prev.getActualMaximum(Calendar.DAY_OF_MONTH)
        }
        if (months < 0) {
            years -= 1
            months += 12
        }

        val totalDays = TimeUnit.MILLISECONDS.toDays(abs(now.timeInMillis - dob.timeInMillis))
        val nextBday = Calendar.getInstance().apply {
            clear()
            set(now.get(Calendar.YEAR), monthOneBased - 1, day, 0, 0, 0)
        }
        // Handle Feb 29 on non-leap years gracefully
        val maxDayThisYear = Calendar.getInstance().apply {
            clear()
            set(now.get(Calendar.YEAR), monthOneBased - 1, 1)
        }.getActualMaximum(Calendar.DAY_OF_MONTH)
        nextBday.set(Calendar.DAY_OF_MONTH, day.coerceAtMost(maxDayThisYear))
        if (nextBday.before(now)) {
            val nextYear = now.get(Calendar.YEAR) + 1
            val maxDayNextYear = Calendar.getInstance().apply {
                clear()
                set(nextYear, monthOneBased - 1, 1)
            }.getActualMaximum(Calendar.DAY_OF_MONTH)
            nextBday.set(nextYear, monthOneBased - 1, day.coerceAtMost(maxDayNextYear))
        }
        val daysUntil = floor((nextBday.timeInMillis - now.timeInMillis) / 86_400_000.0).toLong().coerceAtLeast(0L)
        return AgeBreakdown(years, months, days, totalDays, daysUntil)
    }

    enum class BmiCategory(val label: String, val rangeText: String) {
        UNDERWEIGHT("Underweight", "Below 18.5"),
        NORMAL("Normal weight", "18.5 – 24.9"),
        OVERWEIGHT("Overweight", "25.0 – 29.9"),
        OBESE_CLASS_I("Obesity (Class I)", "30.0 – 34.9"),
        OBESE_CLASS_II("Obesity (Class II)", "35.0 – 39.9"),
        OBESE_CLASS_III("Obesity (Class III)", "40.0 and above"),
    }

    data class BmiResult(
        val bmi: Double,
        val category: BmiCategory,
    )

    /**
     * Adult WHO BMI calculation: kg / m².
     * Gender does not change the result.
     */
    fun calculateBmi(heightCm: Double, weightKg: Double): BmiResult? {
        if (!heightCm.isFinite() || !weightKg.isFinite()) return null
        if (heightCm <= 0.0 || weightKg <= 0.0) return null
        val heightM = heightCm / 100.0
        val bmi = weightKg / (heightM * heightM)
        if (!bmi.isFinite() || bmi <= 0.0) return null
        val category = when {
            bmi < 18.5 -> BmiCategory.UNDERWEIGHT
            bmi < 25.0 -> BmiCategory.NORMAL
            bmi < 30.0 -> BmiCategory.OVERWEIGHT
            bmi < 35.0 -> BmiCategory.OBESE_CLASS_I
            bmi < 40.0 -> BmiCategory.OBESE_CLASS_II
            else -> BmiCategory.OBESE_CLASS_III
        }
        return BmiResult(bmi = bmi, category = category)
    }
}
