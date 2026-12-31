package com.example.data.logic

import android.media.AudioManager
import android.media.ToneGenerator
import com.example.data.CityCoord
import com.example.data.DailyForecastItem
import com.example.data.HourlyForecastItem
import com.example.data.StepTrackerState
import com.example.data.StopwatchLap
import com.example.data.WeatherReport
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.ceil
import kotlin.math.roundToInt

data class WorldZoneInfo(val city: String, val timeZoneId: String, val country: String)
data class CountdownPreset(val label: String, val ms: Long)

data class CalendarMonthSnapshot(
    val monthTitle: String,
    val rows: List<List<Int?>>,
    val daysInMonth: Int,
    val clampedSelectedDay: Int,
    val selectedDateFormatted: String,
    val weekOfYear: Int,
    val dayOfYear: Int,
    val isCurrentMonthDisplayed: Boolean,
    val todayDayOfMonth: Int,
)

object ProductivityLogic {
    const val MAX_TASK_LENGTH = 160

    val DEFAULT_WORLD_ZONES = listOf(
        WorldZoneInfo("UTC", "UTC", "Coordinated Universal Time"),
        WorldZoneInfo("New York", "America/New_York", "United States"),
        WorldZoneInfo("London", "Europe/London", "United Kingdom"),
        WorldZoneInfo("Dubai", "Asia/Dubai", "United Arab Emirates"),
        WorldZoneInfo("Dhaka", "Asia/Dhaka", "Bangladesh"),
        WorldZoneInfo("Tokyo", "Asia/Tokyo", "Japan"),
        WorldZoneInfo("Sydney", "Australia/Sydney", "Australia"),
    )

    val COUNTDOWN_PRESETS = listOf(
        CountdownPreset("30s", 30_000L),
        CountdownPreset("1m", 60_000L),
        CountdownPreset("3m", 3 * 60_000L),
        CountdownPreset("5m", 5 * 60_000L),
        CountdownPreset("10m", 10 * 60_000L),
        CountdownPreset("15m", 15 * 60_000L),
        CountdownPreset("25m", 25 * 60_000L),
        CountdownPreset("45m", 45 * 60_000L),
        CountdownPreset("1h", 60 * 60_000L),
    )

    val COUNTDOWN_TAGS = listOf("Countdown Timer", "Focus", "Cooking", "Workout", "Break")

    val DEFAULT_WEATHER_CITIES = listOf(
        CityCoord("Dhaka", 23.8103, 90.4125, "Dhaka Division", "Bangladesh"),
        CityCoord("London", 51.5072, -0.1276, "England", "United Kingdom"),
        CityCoord("New York", 40.7128, -74.006, "New York", "United States"),
        CityCoord("Tokyo", 35.6762, 139.6503, "Tokyo", "Japan"),
        CityCoord("Dubai", 25.2048, 55.2708, "Dubai", "United Arab Emirates"),
    )

    fun formatStopwatchTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hours = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val centis = (safe % 1000L) / 10L
        return if (hours > 0) String.format(Locale.US, "%02d:%02d:%02d.%02d", hours, mins, secs, centis)
        else String.format(Locale.US, "%02d:%02d.%02d", mins, secs, centis)
    }

    fun formatCountdownTime(ms: Long): String {
        val totalSecs = ceil(ms.coerceAtLeast(0L) / 1000.0).toLong()
        val h = totalSecs / 3600L
        val m = (totalSecs % 3600L) / 60L
        val s = totalSecs % 60L
        return if (h > 0) String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        else String.format(Locale.US, "%02d:%02d", m, s)
    }

    fun formatPomodoroTime(remainingSecs: Int): String {
        val safe = remainingSecs.coerceAtLeast(0)
        return String.format(Locale.US, "%02d:%02d", safe / 60, safe % 60)
    }

    fun buildLapExportText(laps: List<StopwatchLap>): String {
        val header = "AeroKit Precision Stopwatch Laps\n"
        val body = laps.reversed().joinToString("\n") {
            "Lap ${it.lapNumber}: +${formatStopwatchTime(it.lapDurationMs)}  (Total ${formatStopwatchTime(it.totalElapsedMs)})"
        }
        return header + body
    }

    fun weatherCodeToLabel(code: Int): String = when (code) {
        0 -> "Clear sky"
        1 -> "Mainly clear"
        2 -> "Partly cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Drizzle"
        56, 57 -> "Freezing drizzle"
        61, 63, 65 -> "Rain"
        66, 67 -> "Freezing rain"
        71, 73, 75, 77 -> "Snow"
        80, 81, 82 -> "Rain showers"
        85, 86 -> "Snow showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable conditions"
    }

    fun playChime() {
        var tg: ToneGenerator? = null
        try {
            tg = ToneGenerator(AudioManager.STREAM_NOTIFICATION, 70)
            tg.startTone(ToneGenerator.TONE_PROP_BEEP2, 350)
            val generator = tg
            Thread {
                try {
                    Thread.sleep(450)
                } catch (_: InterruptedException) {
                } finally {
                    runCatching { generator.release() }
                }
            }.apply { isDaemon = true }.start()
        } catch (_: Exception) {
            runCatching { tg?.release() }
        }
    }

    fun buildCalendarMonth(monthOffset: Int, selectedDay: Int): CalendarMonthSnapshot {
        val today = Calendar.getInstance()
        val display = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, monthOffset)
        }
        val monthTitle = SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(display.time)
        val daysInMonth = display.getActualMaximum(Calendar.DAY_OF_MONTH)
        val firstDow = display.get(Calendar.DAY_OF_WEEK) - 1 // 0=Sun
        val cells = MutableList<Int?>(firstDow) { null } + (1..daysInMonth).toList()
        val rows = cells.chunked(7).map { chunk ->
            if (chunk.size < 7) chunk + List(7 - chunk.size) { null } else chunk
        }
        val clampedDay = selectedDay.coerceIn(1, daysInMonth)
        val selectedCal = (display.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, clampedDay) }
        val selectedFmt = SimpleDateFormat("EEEE, MMMM d, yyyy", Locale.getDefault()).format(selectedCal.time)
        val isCurrent = display.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
            display.get(Calendar.MONTH) == today.get(Calendar.MONTH)
        return CalendarMonthSnapshot(
            monthTitle = monthTitle,
            rows = rows,
            daysInMonth = daysInMonth,
            clampedSelectedDay = clampedDay,
            selectedDateFormatted = selectedFmt,
            weekOfYear = selectedCal.get(Calendar.WEEK_OF_YEAR),
            dayOfYear = selectedCal.get(Calendar.DAY_OF_YEAR),
            isCurrentMonthDisplayed = isCurrent,
            todayDayOfMonth = today.get(Calendar.DAY_OF_MONTH),
        )
    }

    suspend fun searchWeatherCities(query: String): Result<List<CityCoord>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext Result.success(emptyList())
        try {
            val enc = URLEncoder.encode(trimmed, "UTF-8")
            val resp = HttpUtils.getText(
                urlStr = "https://geocoding-api.open-meteo.com/v1/search?name=$enc&count=6&language=en&format=json",
                connectTimeoutMs = 6000,
                readTimeoutMs = 6000,
            )
            if (resp.code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Geocoding returned HTTP ${resp.code}"))
            }
            val obj = JSONObject(resp.body)
            val arr = obj.optJSONArray("results") ?: return@withContext Result.success(emptyList())
            val out = mutableListOf<CityCoord>()
            for (i in 0 until arr.length()) {
                val r = arr.getJSONObject(i)
                out.add(
                    CityCoord(
                        name = r.getString("name"),
                        lat = r.getDouble("latitude"),
                        lon = r.getDouble("longitude"),
                        region = r.optString("admin1").takeIf { it.isNotBlank() },
                        country = r.optString("country").takeIf { it.isNotBlank() },
                        timezoneId = r.optString("timezone").takeIf { it.isNotBlank() },
                    ),
                )
            }
            Result.success(out)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun fetchWeather(city: CityCoord): Result<WeatherReport> = withContext(Dispatchers.IO) {
        try {
            val url = "https://api.open-meteo.com/v1/forecast?latitude=${city.lat}&longitude=${city.lon}" +
                "&current=temperature_2m,relative_humidity_2m,apparent_temperature,is_day,weather_code,wind_speed_10m" +
                "&hourly=temperature_2m,weather_code,precipitation_probability" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,precipitation_probability_max" +
                "&timezone=auto&forecast_days=7"
            val resp = HttpUtils.getText(urlStr = url, connectTimeoutMs = 7000, readTimeoutMs = 7000)
            if (resp.code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Weather API returned HTTP ${resp.code}"))
            }
            val root = JSONObject(resp.body)
            val current = root.getJSONObject("current")
            val wCode = current.optInt("weather_code", 0)
            val hourlyObj = root.optJSONObject("hourly")
            val hourly = mutableListOf<HourlyForecastItem>()
            if (hourlyObj != null) {
                val times = hourlyObj.optJSONArray("time")
                val temps = hourlyObj.optJSONArray("temperature_2m")
                val codes = hourlyObj.optJSONArray("weather_code")
                val probs = hourlyObj.optJSONArray("precipitation_probability")
                val currentTime = current.optString("time", "").take(13)
                var startIdx = 0
                if (times != null && currentTime.isNotEmpty()) {
                    for (i in 0 until times.length()) {
                        if (times.getString(i).startsWith(currentTime)) {
                            startIdx = i
                            break
                        }
                    }
                    val endIdx = minOf(times.length(), startIdx + 12)
                    for (i in startIdx until endIdx) {
                        val t = times.getString(i)
                        hourly.add(
                            HourlyForecastItem(
                                timeLabel = t.substringAfter('T').take(5),
                                tempC = temps?.optDouble(i) ?: 0.0,
                                weatherCode = codes?.optInt(i) ?: 0,
                                precipProb = if (probs != null && !probs.isNull(i)) probs.optInt(i) else null,
                            ),
                        )
                    }
                }
            }
            val dailyObj = root.optJSONObject("daily")
            val daily = mutableListOf<DailyForecastItem>()
            var todayHigh: Double? = null
            var todayLow: Double? = null
            var sunrise: String? = null
            var sunset: String? = null
            if (dailyObj != null) {
                val dates = dailyObj.optJSONArray("time")
                val highs = dailyObj.optJSONArray("temperature_2m_max")
                val lows = dailyObj.optJSONArray("temperature_2m_min")
                val codes = dailyObj.optJSONArray("weather_code")
                val probs = dailyObj.optJSONArray("precipitation_probability_max")
                val sr = dailyObj.optJSONArray("sunrise")
                val ss = dailyObj.optJSONArray("sunset")
                if (dates != null && dates.length() > 0) {
                    todayHigh = highs?.optDouble(0)
                    todayLow = lows?.optDouble(0)
                    sunrise = sr?.optString(0)?.substringAfter('T')?.take(5)
                    sunset = ss?.optString(0)?.substringAfter('T')?.take(5)
                    val parser = SimpleDateFormat("yyyy-MM-dd", Locale.US)
                    val dayFmt = SimpleDateFormat("EEE", Locale.getDefault())
                    for (i in 0 until dates.length()) {
                        val dIso = dates.getString(i)
                        val label = if (i == 0) "Today" else try {
                            parser.parse(dIso)?.let { dayFmt.format(it) } ?: dIso
                        } catch (_: Exception) { dIso }
                        daily.add(
                            DailyForecastItem(
                                dateIso = dIso,
                                dayLabel = label,
                                weatherCode = codes?.optInt(i) ?: 0,
                                highC = highs?.optDouble(i) ?: 0.0,
                                lowC = lows?.optDouble(i) ?: 0.0,
                                precipProb = if (probs != null && !probs.isNull(i)) probs.optInt(i) else null,
                            ),
                        )
                    }
                }
            }
            Result.success(
                WeatherReport(
                    city = city.name,
                    tempC = current.optDouble("temperature_2m", 0.0),
                    humidity = current.optInt("relative_humidity_2m", 0),
                    windKmh = current.optDouble("wind_speed_10m", 0.0),
                    condition = weatherCodeToLabel(wCode),
                    fetchedAtMillis = System.currentTimeMillis(),
                    feelsLikeC = current.optDouble("apparent_temperature").takeIf { it.isFinite() },
                    weatherCode = wCode,
                    isDay = current.optInt("is_day", 1) == 1,
                    timezoneId = root.optString("timezone", "UTC"),
                    todayHighC = todayHigh,
                    todayLowC = todayLow,
                    sunrise = sunrise,
                    sunset = sunset,
                    hourly = hourly,
                    daily = daily,
                ),
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    // Step Tracker helpers
    val STEP_GOALS = listOf(5_000, 8_000, 10_000, 15_000)
    const val DEFAULT_STEP_STRIDE_METERS = 0.762
    const val DEFAULT_KCAL_PER_STEP = 0.04

    fun currentDayIso(
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault(),
    ): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply {
            this.timeZone = timeZone
        }
        return fmt.format(Date(nowMillis))
    }

    fun normalizeStepStateForDay(
        state: StepTrackerState,
        todayIso: String,
    ): StepTrackerState {
        return if (state.dateIso != todayIso) {
            state.copy(
                dateIso = todayIso,
                steps = 0,
                baselineCounter = null,
            )
        } else {
            state
        }
    }

    fun applyStepCounterReading(
        state: StepTrackerState,
        rawCounter: Float,
        todayIso: String,
    ): StepTrackerState {
        val normalized = normalizeStepStateForDay(state, todayIso)
        if (!normalized.isTracking) return normalized
        val baseline = normalized.baselineCounter
        return if (baseline == null || rawCounter < baseline) {
            // Re-anchor baseline on start, day rollover, or device reboot (counter reset).
            normalized.copy(baselineCounter = rawCounter)
        } else {
            val delta = (rawCounter - baseline).toInt().coerceAtLeast(0)
            if (delta <= 0) {
                normalized
            } else {
                normalized.copy(
                    steps = (normalized.steps + delta).coerceAtLeast(0),
                    baselineCounter = baseline + delta,
                )
            }
        }
    }

    fun estimateDistanceKm(steps: Int, strideMeters: Double = DEFAULT_STEP_STRIDE_METERS): Double {
        return (steps.coerceAtLeast(0) * strideMeters) / 1000.0
    }

    fun estimateCalories(steps: Int, kcalPerStep: Double = DEFAULT_KCAL_PER_STEP): Int {
        return (steps.coerceAtLeast(0) * kcalPerStep).roundToInt()
    }

    fun formatStepGoalLabel(goal: Int): String = if (goal >= 1_000 && goal % 1_000 == 0) {
        "${goal / 1_000}K"
    } else {
        goal.toString()
    }
}
