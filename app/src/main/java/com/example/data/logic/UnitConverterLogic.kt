package com.example.data.logic

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.math.abs

enum class ConverterCategory(val id: String, val label: String) {
    LENGTH("length", "Length"),
    WEIGHT("weight", "Weight"),
    TEMPERATURE("temperature", "Temperature"),
    CURRENCY("currency", "Currency");

    companion object {
        fun fromId(id: String?): ConverterCategory =
            entries.firstOrNull { it.id == id } ?: LENGTH
    }
}

data class UnitDef(val code: String, val name: String, val symbol: String, val toBaseFactor: Double)
data class CurrencyInfo(val code: String, val name: String, val symbol: String)

@Serializable
data class CurrencyRatesSnapshot(
    val baseCode: String,
    val rates: Map<String, Double>,
    val updatedAtMillis: Long,
    val source: String,
)

object UnitConverterLogic {
    val LENGTH_UNITS = listOf(
        UnitDef("km", "Kilometer", "km", 1000.0),
        UnitDef("m", "Meter", "m", 1.0),
        UnitDef("cm", "Centimeter", "cm", 0.01),
        UnitDef("mm", "Millimeter", "mm", 0.001),
        UnitDef("um", "Micrometer", "µm", 1e-6),
        UnitDef("mi", "Mile", "mi", 1609.344),
        UnitDef("yd", "Yard", "yd", 0.9144),
        UnitDef("ft", "Foot", "ft", 0.3048),
        UnitDef("in", "Inch", "in", 0.0254),
        UnitDef("nmi", "Nautical Mile", "nmi", 1852.0),
    )

    val WEIGHT_UNITS = listOf(
        UnitDef("kg", "Kilogram", "kg", 1.0),
        UnitDef("g", "Gram", "g", 0.001),
        UnitDef("mg", "Milligram", "mg", 1e-6),
        UnitDef("t", "Metric Ton", "t", 1000.0),
        UnitDef("lb", "Pound", "lb", 0.45359237),
        UnitDef("oz", "Ounce", "oz", 0.028349523125),
        UnitDef("st", "Stone", "st", 6.35029318),
    )

    val TEMPERATURE_UNITS = listOf(
        UnitDef("C", "Celsius", "°C", 1.0),
        UnitDef("F", "Fahrenheit", "°F", 1.0),
        UnitDef("K", "Kelvin", "K", 1.0),
    )

    val SUPPORTED_CURRENCIES = listOf(
        CurrencyInfo("USD", "US Dollar", "$"),
        CurrencyInfo("EUR", "Euro", "€"),
        CurrencyInfo("GBP", "British Pound", "£"),
        CurrencyInfo("BDT", "Bangladeshi Taka", "৳"),
        CurrencyInfo("INR", "Indian Rupee", "₹"),
        CurrencyInfo("JPY", "Japanese Yen", "¥"),
        CurrencyInfo("CAD", "Canadian Dollar", "C$"),
        CurrencyInfo("AUD", "Australian Dollar", "A$"),
        CurrencyInfo("CHF", "Swiss Franc", "CHF"),
        CurrencyInfo("CNY", "Chinese Yuan", "¥"),
        CurrencyInfo("SAR", "Saudi Riyal", "﷼"),
        CurrencyInfo("AED", "UAE Dirham", "د.إ"),
        CurrencyInfo("SGD", "Singapore Dollar", "S$"),
        CurrencyInfo("KRW", "South Korean Won", "₩"),
        CurrencyInfo("MYR", "Malaysian Ringgit", "RM"),
        CurrencyInfo("THB", "Thai Baht", "฿"),
        CurrencyInfo("IDR", "Indonesian Rupiah", "Rp"),
        CurrencyInfo("TRY", "Turkish Lira", "₺"),
        CurrencyInfo("PKR", "Pakistani Rupee", "₨"),
        CurrencyInfo("BRL", "Brazilian Real", "R$"),
        CurrencyInfo("MXN", "Mexican Peso", "MX$"),
        CurrencyInfo("ZAR", "South African Rand", "R"),
        CurrencyInfo("NZD", "New Zealand Dollar", "NZ$"),
        CurrencyInfo("SEK", "Swedish Krona", "kr"),
        CurrencyInfo("NOK", "Norwegian Krone", "kr"),
    )

    val USD_BASELINE_RATES: Map<String, Double> = mapOf(
        "USD" to 1.0, "EUR" to 0.92, "GBP" to 0.79, "BDT" to 119.5, "INR" to 84.8, "JPY" to 153.2,
        "CAD" to 1.42, "AUD" to 1.57, "CHF" to 0.89, "CNY" to 7.27, "SAR" to 3.75, "AED" to 3.67,
        "SGD" to 1.35, "KRW" to 1432.0, "MYR" to 4.44, "THB" to 34.1, "IDR" to 15950.0, "TRY" to 34.9,
        "PKR" to 278.0, "BRL" to 6.03, "MXN" to 20.15, "ZAR" to 17.85, "NZD" to 1.73, "SEK" to 10.95, "NOK" to 11.15,
    )

    fun unitsFor(cat: ConverterCategory): List<UnitDef> = when (cat) {
        ConverterCategory.LENGTH -> LENGTH_UNITS
        ConverterCategory.WEIGHT -> WEIGHT_UNITS
        ConverterCategory.TEMPERATURE -> TEMPERATURE_UNITS
        ConverterCategory.CURRENCY -> emptyList()
    }

    fun convertUnit(cat: ConverterCategory, value: Double, fromCode: String, toCode: String): Double {
        if (fromCode == toCode) return value
        if (cat == ConverterCategory.TEMPERATURE) return convertTemperature(value, fromCode, toCode)
        val units = unitsFor(cat)
        val from = units.find { it.code == fromCode } ?: return value
        val to = units.find { it.code == toCode } ?: return value
        return (value * from.toBaseFactor) / to.toBaseFactor
    }

    private fun convertTemperature(value: Double, fromCode: String, toCode: String): Double {
        val c = when (fromCode) {
            "F" -> ((value - 32.0) * 5.0) / 9.0
            "K" -> value - 273.15
            else -> value
        }
        return when (toCode) {
            "F" -> (c * 9.0) / 5.0 + 32.0
            "K" -> c + 273.15
            else -> c
        }
    }

    fun formatValue(value: Double, maxDecimals: Int = 6): String {
        if (!value.isFinite()) return "0"
        val clean = if (abs(value) < 1e-12) 0.0 else value
        if (clean != 0.0 && (abs(clean) >= 1e12 || abs(clean) < 1e-6)) {
            return String.format(Locale.US, "%.4e", clean)
        }
        val fixed = String.format(Locale.US, "%.${maxDecimals}f", clean)
        return if (fixed.contains('.')) fixed.trimEnd('0').trimEnd('.') else fixed
    }

    suspend fun fetchLiveRates(base: String = "USD"): Result<CurrencyRatesSnapshot> = withContext(Dispatchers.IO) {
        val encBase = URLEncoder.encode(base, "UTF-8")
        // Primary: open.er-api.com
        try {
            val conn = (URL("https://open.er-api.com/v6/latest/$encBase").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            if (code in 200..299) {
                val obj = JSONObject(body)
                if (obj.optString("result") == "success" && obj.has("rates")) {
                    val ratesObj = obj.getJSONObject("rates")
                    val map = mutableMapOf<String, Double>()
                    ratesObj.keys().forEach { k -> map[k] = ratesObj.getDouble(k) }
                    map[base] = 1.0
                    return@withContext Result.success(
                        CurrencyRatesSnapshot(base, map, System.currentTimeMillis(), "Live Market Rates"),
                    )
                }
            }
        } catch (_: Exception) {
        }

        // Secondary: api.frankfurter.app
        try {
            val conn = (URL("https://api.frankfurter.app/latest?from=$encBase").openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                requestMethod = "GET"
            }
            val code = conn.responseCode
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            conn.disconnect()
            if (code in 200..299) {
                val obj = JSONObject(body)
                if (obj.has("rates")) {
                    val ratesObj = obj.getJSONObject("rates")
                    val map = mutableMapOf<String, Double>()
                    ratesObj.keys().forEach { k -> map[k] = ratesObj.getDouble(k) }
                    map[base] = 1.0
                    return@withContext Result.success(
                        CurrencyRatesSnapshot(base, map, System.currentTimeMillis(), "Live Market Rates"),
                    )
                }
            }
        } catch (e: Exception) {
            return@withContext Result.failure(e)
        }
        Result.failure(IllegalStateException("Unable to reach exchange rate APIs"))
    }
}
