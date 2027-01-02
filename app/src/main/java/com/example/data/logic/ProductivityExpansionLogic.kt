package com.example.data.logic

import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

/**
 * Pure-Kotlin Unit Price Calculator supporting weight, volume, and item count.
 */
object UnitPriceLogic {

    enum class UnitCategory(val label: String, val baseUnitName: String) {
        WEIGHT("Weight", "kg"),
        VOLUME("Volume", "L"),
        COUNT("Count", "unit"),
    }

    enum class PriceUnit(val label: String, val category: UnitCategory, val toBaseFactor: Double) {
        GRAM("g", UnitCategory.WEIGHT, 0.001),
        KILOGRAM("kg", UnitCategory.WEIGHT, 1.0),
        OUNCE("oz", UnitCategory.WEIGHT, 0.0283495),
        POUND("lb", UnitCategory.WEIGHT, 0.453592),
        MILLILITER("mL", UnitCategory.VOLUME, 0.001),
        LITER("L", UnitCategory.VOLUME, 1.0),
        FL_OZ("fl oz", UnitCategory.VOLUME, 0.0295735),
        ITEM("pcs", UnitCategory.COUNT, 1.0),
        DOZEN("dz", UnitCategory.COUNT, 12.0),
    }

    data class ProductInput(
        val name: String,
        val price: Double,
        val quantity: Double,
        val unit: PriceUnit,
    )

    data class EvaluatedProduct(
        val name: String,
        val pricePerBaseUnit: Double,
        val baseUnitLabel: String,
        val isBestValue: Boolean,
        val percentMoreExpensive: Double,
    )

    fun compareProducts(items: List<ProductInput>): Result<List<EvaluatedProduct>> {
        if (items.size < 2) return Result.failure(IllegalArgumentException("Enter at least two products to compare."))
        val baseCategory = items.first().unit.category
        if (items.any { it.unit.category != baseCategory }) {
            return Result.failure(IllegalArgumentException("All products must use the same unit category (${baseCategory.label})."))
        }
        for (item in items) {
            if (!item.price.isFinite() || item.price < 0.0) {
                return Result.failure(IllegalArgumentException("Price for ${item.name} must be a non-negative number."))
            }
            if (!item.quantity.isFinite() || item.quantity <= 0.0) {
                return Result.failure(IllegalArgumentException("Quantity for ${item.name} must be greater than zero."))
            }
        }
        val normalized = items.map { item ->
            val baseQty = item.quantity * item.unit.toBaseFactor
            if (baseQty <= 0.0) return Result.failure(IllegalArgumentException("Quantity must be greater than zero."))
            item.name to (item.price / baseQty)
        }
        val best = normalized.minOf { it.second }
        val results = normalized.map { (name, unitPrice) ->
            val isBest = abs(unitPrice - best) <= 1e-9
            val morePct = if (best > 0.0) ((unitPrice - best) / best) * 100.0 else 0.0
            EvaluatedProduct(
                name = name,
                pricePerBaseUnit = unitPrice,
                baseUnitLabel = baseCategory.baseUnitName,
                isBestValue = isBest,
                percentMoreExpensive = morePct.coerceAtLeast(0.0),
            )
        }
        return Result.success(results)
    }
}

/**
 * Pure-Kotlin exact calendar Date Difference Calculator (API 24+ compatible, no java.time dependency).
 */
object DateDifferenceLogic {

    data class SimpleDate(val year: Int, val month: Int, val day: Int) : Comparable<SimpleDate> {
        init {
            require(month in 1..12) { "Month must be 1..12" }
            require(day in 1..daysInMonth(year, month)) { "Invalid day $day for $year-$month" }
        }

        override fun compareTo(other: SimpleDate): Int =
            compareValuesBy(this, other, SimpleDate::year, SimpleDate::month, SimpleDate::day)

        override fun toString(): String = "%04d-%02d-%02d".format(year, month, day)

        fun toEpochDay(): Long {
            val y = year.toLong() - if (month <= 2) 1L else 0L
            val era = (if (y >= 0L) y else y - 399L) / 400L
            val yoe = y - era * 400L
            val m = month.toLong()
            val doy = (153L * (m + if (m > 2L) -3L else 9L) + 2L) / 5L + day.toLong() - 1L
            val doe = yoe * 365L + yoe / 4L - yoe / 100L + doy
            return era * 146097L + doe - 719468L
        }

        fun plusDays(daysToAdd: Long): SimpleDate = fromEpochDay(toEpochDay() + daysToAdd)

        companion object {
            fun fromEpochDay(epochDay: Long): SimpleDate {
                val z = epochDay + 719468L
                val era = (if (z >= 0L) z else z - 146096L) / 146097L
                val doe = z - era * 146097L
                val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
                val y = yoe + era * 400L
                val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
                val mp = (5L * doy + 2L) / 153L
                val d = doy - (153L * mp + 2L) / 5L + 1L
                val m = mp + if (mp < 10L) 3L else -9L
                val year = y + if (m <= 2L) 1L else 0L
                return SimpleDate(year.toInt(), m.toInt(), d.toInt())
            }
        }
    }

    fun isLeapYear(year: Int): Boolean =
        (year % 4 == 0 && year % 100 != 0) || (year % 400 == 0)

    fun daysInMonth(year: Int, month: Int): Int = when (month) {
        1, 3, 5, 7, 8, 10, 12 -> 31
        4, 6, 9, 11 -> 30
        2 -> if (isLeapYear(year)) 29 else 28
        else -> throw IllegalArgumentException("Month must be 1..12")
    }

    private fun addMonthsClamped(date: SimpleDate, monthsToAdd: Int): SimpleDate {
        val totalMonths = date.year * 12 + (date.month - 1) + monthsToAdd
        val y = Math.floorDiv(totalMonths, 12)
        val m = Math.floorMod(totalMonths, 12) + 1
        val d = min(date.day, daysInMonth(y, m))
        return SimpleDate(y, m, d)
    }

    data class DateDiffResult(
        val startDate: SimpleDate,
        val endDate: SimpleDate,
        val isPast: Boolean,
        val years: Int,
        val months: Int,
        val days: Int,
        val totalDays: Long,
        val totalWeeks: Long,
        val remainingDaysAfterWeeks: Long,
        val totalMonthsApprox: Long,
        val includesLeapDay: Boolean,
    )

    fun calculate(start: SimpleDate, end: SimpleDate): DateDiffResult {
        val isPast = end < start
        val earlier = if (isPast) end else start
        val later = if (isPast) start else end

        val totalDays = later.toEpochDay() - earlier.toEpochDay()
        val totalWeeks = totalDays / 7L
        val remDays = totalDays % 7L

        var totalMonths = (later.year - earlier.year) * 12 + (later.month - earlier.month)
        if (later.day < earlier.day && totalMonths > 0) {
            totalMonths -= 1
        }
        val years = totalMonths / 12
        val months = totalMonths % 12
        val anchor = addMonthsClamped(earlier, totalMonths)
        val days = (later.toEpochDay() - anchor.toEpochDay()).toInt()

        var leapFound = false
        for (year in earlier.year..later.year) {
            if (isLeapYear(year)) {
                val feb29 = SimpleDate(year, 2, 29)
                if (feb29 >= earlier && feb29 <= later) {
                    leapFound = true
                    break
                }
            }
        }

        return DateDiffResult(
            startDate = start,
            endDate = end,
            isPast = isPast,
            years = years,
            months = months,
            days = days,
            totalDays = totalDays,
            totalWeeks = totalWeeks,
            remainingDaysAfterWeeks = remDays,
            totalMonthsApprox = totalMonths.toLong(),
            includesLeapDay = leapFound,
        )
    }
}

/**
 * Line-based LCS Text Diff engine.
 */
object TextDiffLogic {

    enum class DiffKind { UNCHANGED, ADDED, REMOVED }

    data class DiffLine(
        val kind: DiffKind,
        val text: String,
        val oldLineNumber: Int?,
        val newLineNumber: Int?,
    )

    data class DiffSummary(
        val lines: List<DiffLine>,
        val addedCount: Int,
        val removedCount: Int,
        val unchangedCount: Int,
    )

    fun diffLines(originalText: String, modifiedText: String): DiffSummary {
        val oldLines = if (originalText.isEmpty()) emptyList() else originalText.split('\n')
        val newLines = if (modifiedText.isEmpty()) emptyList() else modifiedText.split('\n')

        val m = oldLines.size
        val n = newLines.size

        // Guard memory on very large inputs by using bounded LCS table
        if (m * n > 250_000) {
            val out = mutableListOf<DiffLine>()
            val maxLen = max(m, n)
            var added = 0
            var removed = 0
            var unchanged = 0
            for (i in 0 until maxLen) {
                val a = oldLines.getOrNull(i)
                val b = newLines.getOrNull(i)
                when {
                    a == b && a != null -> {
                        out.add(DiffLine(DiffKind.UNCHANGED, a, i + 1, i + 1))
                        unchanged++
                    }
                    else -> {
                        if (a != null) {
                            out.add(DiffLine(DiffKind.REMOVED, a, i + 1, null))
                            removed++
                        }
                        if (b != null) {
                            out.add(DiffLine(DiffKind.ADDED, b, null, i + 1))
                            added++
                        }
                    }
                }
            }
            return DiffSummary(out, added, removed, unchanged)
        }

        val dp = Array(m + 1) { IntArray(n + 1) }
        for (i in m - 1 downTo 0) {
            for (j in n - 1 downTo 0) {
                dp[i][j] = if (oldLines[i] == newLines[j]) {
                    dp[i + 1][j + 1] + 1
                } else {
                    max(dp[i + 1][j], dp[i][j + 1])
                }
            }
        }

        val result = mutableListOf<DiffLine>()
        var i = 0
        var j = 0
        var added = 0
        var removed = 0
        var unchanged = 0
        while (i < m && j < n) {
            when {
                oldLines[i] == newLines[j] -> {
                    result.add(DiffLine(DiffKind.UNCHANGED, oldLines[i], i + 1, j + 1))
                    unchanged++
                    i++
                    j++
                }
                dp[i + 1][j] >= dp[i][j + 1] -> {
                    result.add(DiffLine(DiffKind.REMOVED, oldLines[i], i + 1, null))
                    removed++
                    i++
                }
                else -> {
                    result.add(DiffLine(DiffKind.ADDED, newLines[j], null, j + 1))
                    added++
                    j++
                }
            }
        }
        while (i < m) {
            result.add(DiffLine(DiffKind.REMOVED, oldLines[i], i + 1, null))
            removed++
            i++
        }
        while (j < n) {
            result.add(DiffLine(DiffKind.ADDED, newLines[j], null, j + 1))
            added++
            j++
        }

        return DiffSummary(result, added, removed, unchanged)
    }
}

/**
 * WCAG 2.1 Color Contrast Checker supporting HEX and RGB inputs.
 */
object ContrastCheckerLogic {

    data class RgbColor(val r: Int, val g: Int, val b: Int) {
        fun toHex(): String = "#%02X%02X%02X".format(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))
    }

    data class ContrastResult(
        val ratio: Double,
        val aaNormalPass: Boolean,   // >= 4.5:1
        val aaaNormalPass: Boolean,  // >= 7.0:1
        val aaLargePass: Boolean,    // >= 3.0:1
        val aaaLargePass: Boolean,   // >= 4.5:1
        val aaUiPass: Boolean,       // >= 3.0:1
    )

    fun parseHex(raw: String): RgbColor? {
        val clean = raw.trim().removePrefix("#")
        val expanded = when (clean.length) {
            3 -> clean.map { "$it$it" }.joinToString("")
            6 -> clean
            else -> return null
        }
        if (!expanded.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        return RgbColor(
            r = expanded.substring(0, 2).toInt(16),
            g = expanded.substring(2, 4).toInt(16),
            b = expanded.substring(4, 6).toInt(16),
        )
    }

    fun relativeLuminance(color: RgbColor): Double {
        fun linearize(channel: Int): Double {
            val s = channel.coerceIn(0, 255) / 255.0
            return if (s <= 0.03928) s / 12.92 else ((s + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * linearize(color.r) + 0.7152 * linearize(color.g) + 0.0722 * linearize(color.b)
    }

    fun contrastRatio(foreground: RgbColor, background: RgbColor): Double {
        val l1 = relativeLuminance(foreground)
        val l2 = relativeLuminance(background)
        val lighter = max(l1, l2)
        val darker = min(l1, l2)
        return (lighter + 0.05) / (darker + 0.05)
    }

    fun evaluate(foreground: RgbColor, background: RgbColor): ContrastResult {
        val ratio = contrastRatio(foreground, background)
        return ContrastResult(
            ratio = ratio,
            aaNormalPass = ratio >= 4.5,
            aaaNormalPass = ratio >= 7.0,
            aaLargePass = ratio >= 3.0,
            aaaLargePass = ratio >= 4.5,
            aaUiPass = ratio >= 3.0,
        )
    }
}
