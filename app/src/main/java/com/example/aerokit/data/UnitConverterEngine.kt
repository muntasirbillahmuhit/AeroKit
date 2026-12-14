package com.example.aerokit.data

import java.util.Locale
import kotlin.math.abs

enum class ConverterCategory(val id: String, val label: String) {
    LENGTH("length", "Length"),
    WEIGHT("weight", "Weight"),
    TEMPERATURE("temperature", "Temp"),
    CURRENCY("currency", "Currency")
}

data class UnitDef(
    val code: String,
    val name: String,
    val symbol: String,
    val toBaseFactor: Double = 1.0
)

object UnitConverterEngine {

    val lengthUnits = listOf(
        UnitDef("km", "Kilometer", "km", 1000.0),
        UnitDef("m", "Meter", "m", 1.0),
        UnitDef("cm", "Centimeter", "cm", 0.01),
        UnitDef("mm", "Millimeter", "mm", 0.001),
        UnitDef("um", "Micrometer", "µm", 1e-6),
        UnitDef("mi", "Mile", "mi", 1609.344),
        UnitDef("yd", "Yard", "yd", 0.9144),
        UnitDef("ft", "Foot", "ft", 0.3048),
        UnitDef("in", "Inch", "in", 0.0254),
        UnitDef("nmi", "Nautical Mile", "nmi", 1852.0)
    )

    val weightUnits = listOf(
        UnitDef("kg", "Kilogram", "kg", 1.0),
        UnitDef("g", "Gram", "g", 0.001),
        UnitDef("mg", "Milligram", "mg", 1e-6),
        UnitDef("t", "Metric Ton", "t", 1000.0),
        UnitDef("lb", "Pound", "lb", 0.45359237),
        UnitDef("oz", "Ounce", "oz", 0.028349523125),
        UnitDef("st", "Stone", "st", 6.35029318)
    )

    val temperatureUnits = listOf(
        UnitDef("C", "Celsius", "°C"),
        UnitDef("F", "Fahrenheit", "°F"),
        UnitDef("K", "Kelvin", "K")
    )

    fun unitsFor(category: ConverterCategory): List<UnitDef> = when (category) {
        ConverterCategory.LENGTH -> lengthUnits
        ConverterCategory.WEIGHT -> weightUnits
        ConverterCategory.TEMPERATURE -> temperatureUnits
        ConverterCategory.CURRENCY -> emptyList()
    }

    fun convert(
        category: ConverterCategory,
        value: Double,
        fromCode: String,
        toCode: String
    ): Double {
        if (fromCode == toCode) return value
        return when (category) {
            ConverterCategory.LENGTH -> convertLinear(lengthUnits, value, fromCode, toCode)
            ConverterCategory.WEIGHT -> convertLinear(weightUnits, value, fromCode, toCode)
            ConverterCategory.TEMPERATURE -> convertTemperature(value, fromCode, toCode)
            ConverterCategory.CURRENCY -> value
        }
    }

    private fun convertLinear(
        units: List<UnitDef>,
        value: Double,
        fromCode: String,
        toCode: String
    ): Double {
        val from = units.firstOrNull { it.code == fromCode } ?: return value
        val to = units.firstOrNull { it.code == toCode } ?: return value
        val baseValue = value * from.toBaseFactor
        return baseValue / to.toBaseFactor
    }

    fun convertTemperature(value: Double, fromCode: String, toCode: String): Double {
        if (fromCode == toCode) return value
        val celsius = when (fromCode) {
            "C" -> value
            "F" -> (value - 32.0) * 5.0 / 9.0
            "K" -> value - 273.15
            else -> value
        }
        return when (toCode) {
            "C" -> celsius
            "F" -> (celsius * 9.0 / 5.0) + 32.0
            "K" -> celsius + 273.15
            else -> celsius
        }
    }

    fun formatValue(value: Double, maxDecimals: Int = 6): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        val clean = if (abs(value) < 1e-12) 0.0 else value
        if (clean != 0.0 && (abs(clean) >= 1e12 || abs(clean) < 1e-6)) {
            return String.format(Locale.US, "%.4e", clean)
        }
        val formatted = String.format(Locale.US, "%.${maxDecimals}f", clean)
        return if (formatted.contains('.')) {
            formatted.trimEnd('0').trimEnd('.')
        } else {
            formatted
        }
    }
}
