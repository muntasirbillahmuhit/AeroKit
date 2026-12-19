package com.example.aerokit.data

import android.content.Context
import android.util.Log
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

data class CurrencyInfo(
    val code: String,
    val name: String,
    val symbol: String
)

enum class RateSource(val label: String) {
    LIVE("Live Market Rates"),
    CACHED("Cached Rates"),
    OFFLINE_BASELINE("Offline Reference Rates")
}

data class CurrencyRatesSnapshot(
    val baseCode: String,
    val rates: Map<String, Double>,
    val updatedAtMillis: Long,
    val source: RateSource
)

data class OpenErApiResponse(
    val result: String?,
    @SerializedName("base_code") val baseCode: String?,
    @SerializedName("time_last_update_unix") val timeLastUpdateUnix: Long?,
    val rates: Map<String, Double>?
)

data class FrankfurterResponse(
    val amount: Double?,
    val base: String?,
    val date: String?,
    val rates: Map<String, Double>?
)

interface OpenErApiService {
    @GET("v6/latest/{base}")
    suspend fun getLatestRates(@Path("base") base: String): OpenErApiResponse
}

interface FrankfurterApiService {
    @GET("latest")
    suspend fun getLatestRates(@Query("from") base: String): FrankfurterResponse
}

object CurrencyRepository {
    private const val PREFS_NAME = "aerokit_currency_cache"
    private const val KEY_RATES_PREFIX = "rates_"
    private const val KEY_TIME_PREFIX = "updated_"

    val supportedCurrencies = listOf(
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
        CurrencyInfo("NOK", "Norwegian Krone", "kr")
    )

    // Baseline rates relative to 1 USD for zero-network first-run fallback
    private val usdBaselineRates = mapOf(
        "USD" to 1.0,
        "EUR" to 0.92,
        "GBP" to 0.79,
        "BDT" to 119.50,
        "INR" to 84.80,
        "JPY" to 153.20,
        "CAD" to 1.42,
        "AUD" to 1.57,
        "CHF" to 0.89,
        "CNY" to 7.27,
        "SAR" to 3.75,
        "AED" to 3.67,
        "SGD" to 1.35,
        "KRW" to 1432.0,
        "MYR" to 4.44,
        "THB" to 34.10,
        "IDR" to 15950.0,
        "TRY" to 34.90,
        "PKR" to 278.0,
        "BRL" to 6.03,
        "MXN" to 20.15,
        "ZAR" to 17.85,
        "NZD" to 1.73,
        "SEK" to 10.95,
        "NOK" to 11.15
    )

    private val openErService: OpenErApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://open.er-api.com/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(OpenErApiService::class.java)
    }

    private val frankfurterService: FrankfurterApiService by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.frankfurter.app/")
            .addConverterFactory(GsonConverterFactory.create())
            .build()
            .create(FrankfurterApiService::class.java)
    }

    fun getCachedOrBaseline(context: Context, baseCode: String): CurrencyRatesSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_RATES_PREFIX + baseCode, null)
        val updated = prefs.getLong(KEY_TIME_PREFIX + baseCode, 0L)
        if (!raw.isNullOrBlank()) {
            try {
                val json = JSONObject(raw)
                val map = mutableMapOf<String, Double>()
                json.keys().forEach { key ->
                    map[key] = json.getDouble(key)
                }
                if (map.isNotEmpty()) {
                    return CurrencyRatesSnapshot(
                        baseCode = baseCode,
                        rates = map,
                        updatedAtMillis = updated,
                        source = RateSource.CACHED
                    )
                }
            } catch (e: Exception) {
                Log.w("CurrencyRepository", "Unable to parse cached currency rates for $baseCode", e)
            }
        }
        return CurrencyRatesSnapshot(
            baseCode = baseCode,
            rates = computeRelativeBaseline(baseCode),
            updatedAtMillis = 0L,
            source = RateSource.OFFLINE_BASELINE
        )
    }

    suspend fun fetchLiveRates(context: Context, baseCode: String): Result<CurrencyRatesSnapshot> =
        withContext(Dispatchers.IO) {
            var primaryError: String?
            try {
                val response = openErService.getLatestRates(baseCode)
                if (response.result == "success" && !response.rates.isNullOrEmpty()) {
                    val now = System.currentTimeMillis()
                    saveCache(context, baseCode, response.rates, now)
                    return@withContext Result.success(
                        CurrencyRatesSnapshot(
                            baseCode = baseCode,
                            rates = response.rates,
                            updatedAtMillis = now,
                            source = RateSource.LIVE
                        )
                    )
                }
                primaryError = "Primary provider returned empty data"
            } catch (e: Exception) {
                primaryError = e.message?.takeIf { it.isNotBlank() } ?: "Connection error"
                Log.w("CurrencyRepository", "Primary exchange rate provider failed for $baseCode", e)
            }

            try {
                val frankResp = frankfurterService.getLatestRates(baseCode)
                if (!frankResp.rates.isNullOrEmpty()) {
                    val merged = frankResp.rates.toMutableMap()
                    merged[baseCode] = 1.0
                    val now = System.currentTimeMillis()
                    saveCache(context, baseCode, merged, now)
                    return@withContext Result.success(
                        CurrencyRatesSnapshot(
                            baseCode = baseCode,
                            rates = merged,
                            updatedAtMillis = now,
                            source = RateSource.LIVE
                        )
                    )
                }
            } catch (e: Exception) {
                Log.w("CurrencyRepository", "Secondary exchange rate provider failed for $baseCode", e)
                val detail = e.message?.takeIf { it.isNotBlank() } ?: primaryError ?: "Network error"
                return@withContext Result.failure(
                    IllegalStateException("Unable to fetch live exchange rates: $detail")
                )
            }

            val reason = primaryError?.let { " ($it)" }.orEmpty()
            Result.failure(IllegalStateException("Unable to fetch live exchange rates$reason. Using cached or baseline rates."))
        }

    fun convertCurrency(
        amount: Double,
        fromCode: String,
        toCode: String,
        snapshot: CurrencyRatesSnapshot
    ): Double {
        if (fromCode == toCode) return amount
        if (snapshot.baseCode == fromCode) {
            val rate = snapshot.rates[toCode] ?: fallbackCrossRate(fromCode, toCode)
            return amount * rate
        }
        val fromPerBase = snapshot.rates[fromCode]
        val toPerBase = snapshot.rates[toCode]
        return if (fromPerBase != null && fromPerBase > 0.0 && toPerBase != null) {
            (amount / fromPerBase) * toPerBase
        } else {
            amount * fallbackCrossRate(fromCode, toCode)
        }
    }

    fun getExchangeRate(
        fromCode: String,
        toCode: String,
        snapshot: CurrencyRatesSnapshot
    ): Double {
        return convertCurrency(1.0, fromCode, toCode, snapshot)
    }

    private fun fallbackCrossRate(fromCode: String, toCode: String): Double {
        val fromUsd = usdBaselineRates[fromCode] ?: 1.0
        val toUsd = usdBaselineRates[toCode] ?: 1.0
        return toUsd / fromUsd
    }

    private fun computeRelativeBaseline(baseCode: String): Map<String, Double> {
        val baseInUsd = usdBaselineRates[baseCode] ?: 1.0
        return usdBaselineRates.mapValues { (_, usdRate) -> usdRate / baseInUsd }
    }

    private fun saveCache(
        context: Context,
        baseCode: String,
        rates: Map<String, Double>,
        timestamp: Long
    ) {
        val json = JSONObject()
        rates.forEach { (k, v) -> json.put(k, v) }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_RATES_PREFIX + baseCode, json.toString())
            .putLong(KEY_TIME_PREFIX + baseCode, timestamp)
            .apply()
    }
}
