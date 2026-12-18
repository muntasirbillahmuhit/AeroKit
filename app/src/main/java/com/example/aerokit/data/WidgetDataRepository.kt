package com.example.aerokit.data

import android.app.ActivityManager
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.util.Log
import androidx.glance.appwidget.updateAll
import com.example.aerokit.widgets.glance.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class StorageData(
    val totalGb: Long,
    val usedGb: Long,
    val freeGb: Long,
    val usedPercentage: Int,
    val formattedTotal: String,
    val formattedUsed: String,
    val formattedFree: String
)

data class NetworkData(
    val isConnected: Boolean,
    val connectionType: String,
    val connectionStatus: String,
    val isMetered: Boolean,
    val ipAddress: String
)

data class TodoItem(
    val id: String,
    val text: String,
    val isDone: Boolean
)

data class NoteItem(
    val id: String,
    val title: String,
    val content: String,
    val updatedAt: Long = System.currentTimeMillis()
)

data class CachedWeatherData(
    val city: String,
    val tempC: Double,
    val condition: String,
    val humidity: Int,
    val windKmh: Double,
    val updatedAtMillis: Long
)

data class WidgetConfig(
    val theme: String = "system", // system, light, dark
    val accentColor: String = "red", // red, white, gray
    val selectedTool: String = "calculator",
    val title: String = "",
    val layoutMode: String = "auto", // auto, compact, expanded
    val showDate: Boolean = true,
    val showSeconds: Boolean = true,
    val use24Hour: Boolean = false
)

object WidgetDataRepository {
    private const val PREFS_NAME = "aerokit_widget_prefs"
    private const val KEY_TODOS = "widget_todos"
    private const val KEY_NOTES = "widget_notes"
    private const val KEY_CALC_EXPR = "widget_calc_expr"
    private const val KEY_CALC_RES = "widget_calc_res"
    private const val KEY_POMO_RUNNING = "widget_pomo_running"
    private const val KEY_POMO_TARGET_TIME = "widget_pomo_target_time"
    private const val KEY_POMO_REMAINING_SECS = "widget_pomo_remaining_secs"
    private const val KEY_POMO_IS_BREAK = "widget_pomo_is_break"

    private fun getPrefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    // --- TODOS ---
    fun getTodos(context: Context): List<TodoItem> {
        val jsonStr = getPrefs(context).getString(KEY_TODOS, null) ?: return defaultTodos()
        val list = mutableListOf<TodoItem>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    TodoItem(
                        id = obj.getString("id"),
                        text = obj.getString("text"),
                        isDone = obj.optBoolean("isDone", false)
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Corrupted todo list JSON; resetting view to defaults", e)
            return defaultTodos()
        }
        return list
    }

    private fun defaultTodos(): List<TodoItem> {
        return listOf(
            TodoItem("1", "Review weekly AeroKit tasks", false),
            TodoItem("2", "Test native Android widgets", true),
            TodoItem("3", "Check device battery & storage", false),
            TodoItem("4", "Generate secure developer keys", false)
        )
    }

    fun saveTodos(context: Context, todos: List<TodoItem>) {
        val arr = JSONArray()
        todos.forEach {
            val obj = JSONObject()
            obj.put("id", it.id)
            obj.put("text", it.text)
            obj.put("isDone", it.isDone)
            arr.put(obj)
        }
        getPrefs(context).edit().putString(KEY_TODOS, arr.toString()).apply()
        notifyWidgetsChanged(context)
    }

    fun toggleTodo(context: Context, id: String) {
        val current = getTodos(context)
        val updated = current.map {
            if (it.id == id) it.copy(isDone = !it.isDone) else it
        }
        saveTodos(context, updated)
    }

    fun addTodo(context: Context, text: String) {
        if (text.isBlank()) return
        val current = getTodos(context).toMutableList()
        current.add(0, TodoItem(System.currentTimeMillis().toString(), text.trim(), false))
        saveTodos(context, current)
    }

    fun removeTodo(context: Context, id: String) {
        val current = getTodos(context).filterNot { it.id == id }
        saveTodos(context, current)
    }

    // --- NOTES ---
    fun getNotes(context: Context): List<NoteItem> {
        val jsonStr = getPrefs(context).getString(KEY_NOTES, null) ?: return defaultNotes()
        val list = mutableListOf<NoteItem>()
        try {
            val arr = JSONArray(jsonStr)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                list.add(
                    NoteItem(
                        id = obj.getString("id"),
                        title = obj.getString("title"),
                        content = obj.getString("content"),
                        updatedAt = obj.optLong("updatedAt", System.currentTimeMillis())
                    )
                )
            }
        } catch (e: Exception) {
            Log.w(TAG, "Corrupted notes JSON; resetting view to defaults", e)
            return defaultNotes()
        }
        return list
    }

    private fun defaultNotes(): List<NoteItem> {
        return listOf(
            NoteItem(
                id = "1",
                title = "AeroKit Widgets",
                content = "Native Android launcher widgets enabled! Real-time syncing with home screen.",
                updatedAt = System.currentTimeMillis()
            ),
            NoteItem(
                id = "2",
                title = "Ideas & Snippets",
                content = "Offline utility platform with full scientific calculator and converter.",
                updatedAt = System.currentTimeMillis() - 3600000
            )
        )
    }

    fun saveNotes(context: Context, notes: List<NoteItem>) {
        val arr = JSONArray()
        notes.forEach {
            val obj = JSONObject()
            obj.put("id", it.id)
            obj.put("title", it.title)
            obj.put("content", it.content)
            obj.put("updatedAt", it.updatedAt)
            arr.put(obj)
        }
        getPrefs(context).edit().putString(KEY_NOTES, arr.toString()).apply()
        notifyWidgetsChanged(context)
    }

    fun addNote(context: Context, title: String, content: String) {
        val current = getNotes(context).toMutableList()
        current.add(0, NoteItem(System.currentTimeMillis().toString(), title.trim(), content.trim()))
        saveNotes(context, current)
    }

    // --- CALCULATOR STATE ---
    fun getCalcExpression(context: Context): String =
        getPrefs(context).getString(KEY_CALC_EXPR, "0") ?: "0"

    fun getCalcResult(context: Context): String =
        getPrefs(context).getString(KEY_CALC_RES, "0") ?: "0"

    fun updateCalc(context: Context, expr: String, res: String) {
        getPrefs(context).edit()
            .putString(KEY_CALC_EXPR, expr)
            .putString(KEY_CALC_RES, res)
            .apply()
        notifyWidgetsChanged(context)
    }

    fun appendCalcInput(context: Context, char: String) {
        val current = getCalcExpression(context)
        when (char) {
            "C" -> updateCalc(context, "0", "0")
            "=" -> {
                val evaluated = evaluateSimpleMath(current)
                updateCalc(context, current, evaluated)
            }
            "⌫" -> {
                val next = if (current.length <= 1) "0" else current.dropLast(1)
                updateCalc(context, next, evaluateSimpleMath(next))
            }
            "+", "-", "×", "÷" -> {
                val next = if (current == "0") "0$char" else "$current $char "
                updateCalc(context, next, getCalcResult(context))
            }
            else -> {
                val next = if (current == "0") char else current + char
                updateCalc(context, next, evaluateSimpleMath(next))
            }
        }
    }

    private fun evaluateSimpleMath(expr: String): String {
        return try {
            val cleaned = expr.replace("×", "*").replace("÷", "/")
            val tokens = cleaned.split(" ").filter { it.isNotBlank() }
            if (tokens.isEmpty()) return "0"
            var current = tokens[0].toDoubleOrNull() ?: return "0"
            var i = 1
            while (i < tokens.size - 1) {
                val op = tokens[i]
                val nextVal = tokens[i + 1].toDoubleOrNull() ?: break
                when (op) {
                    "+" -> current += nextVal
                    "-" -> current -= nextVal
                    "*" -> current *= nextVal
                    "/" -> if (nextVal != 0.0) current /= nextVal
                }
                i += 2
            }
            if (current == current.toLong().toDouble()) {
                current.toLong().toString()
            } else {
                String.format(java.util.Locale.US, "%.4f", current).trimEnd('0').trimEnd('.')
            }
        } catch (_: Exception) {
            "0"
        }
    }

    // --- POMODORO TIMER ---
    fun getPomodoroRemaining(context: Context): Int {
        val isRunning = getPrefs(context).getBoolean(KEY_POMO_RUNNING, false)
        if (!isRunning) {
            return getPrefs(context).getInt(KEY_POMO_REMAINING_SECS, 25 * 60)
        }
        val target = getPrefs(context).getLong(KEY_POMO_TARGET_TIME, 0L)
        val now = System.currentTimeMillis()
        val remaining = ((target - now) / 1000).toInt().coerceAtLeast(0)
        if (remaining == 0) {
            getPrefs(context).edit().putBoolean(KEY_POMO_RUNNING, false).putInt(KEY_POMO_REMAINING_SECS, 0).apply()
        }
        return remaining
    }

    fun isPomodoroRunning(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_POMO_RUNNING, false)

    fun isPomodoroBreak(context: Context): Boolean =
        getPrefs(context).getBoolean(KEY_POMO_IS_BREAK, false)

    fun togglePomodoro(context: Context) {
        val isRunning = isPomodoroRunning(context)
        val prefs = getPrefs(context)
        if (isRunning) {
            // Pause
            val remaining = getPomodoroRemaining(context)
            prefs.edit()
                .putBoolean(KEY_POMO_RUNNING, false)
                .putInt(KEY_POMO_REMAINING_SECS, remaining)
                .apply()
        } else {
            // Start
            val remaining = getPomodoroRemaining(context).let { if (it <= 0) 25 * 60 else it }
            val target = System.currentTimeMillis() + (remaining * 1000L)
            prefs.edit()
                .putBoolean(KEY_POMO_RUNNING, true)
                .putLong(KEY_POMO_TARGET_TIME, target)
                .apply()
        }
        notifyWidgetsChanged(context)
    }

    fun resetPomodoro(context: Context) {
        getPrefs(context).edit()
            .putBoolean(KEY_POMO_RUNNING, false)
            .putInt(KEY_POMO_REMAINING_SECS, 25 * 60)
            .putBoolean(KEY_POMO_IS_BREAK, false)
            .apply()
        notifyWidgetsChanged(context)
    }

    fun setCountdownDuration(context: Context, seconds: Int) {
        val s = seconds.coerceIn(10, 3600 * 24)
        getPrefs(context).edit()
            .putBoolean(KEY_POMO_RUNNING, false)
            .putInt(KEY_POMO_REMAINING_SECS, s)
            .putLong(KEY_POMO_TARGET_TIME, 0L)
            .apply()
        notifyWidgetsChanged(context)
    }

    // --- DEVICE STATS SNAPSHOT ---
    fun getBatteryLevel(context: Context): Int {
        return try {
            val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, ifilter)
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) {
                ((level.toFloat() / scale.toFloat()) * 100).toInt().coerceIn(0, 100)
            } else {
                -1
            }
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read battery level", e)
            -1
        }
    }

    fun isCharging(context: Context): Boolean {
        return try {
            val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, ifilter)
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read charging state", e)
            false
        }
    }

    fun getStorageInfo(): Pair<String, String> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val bytesAvailable = stat.availableBlocksLong * stat.blockSizeLong
            val bytesTotal = stat.blockCountLong * stat.blockSizeLong
            if (bytesTotal <= 0L) return "Unavailable" to "—"
            val gb = 1024L * 1024L * 1024L
            val availGb = bytesAvailable / gb
            val totalGb = (bytesTotal / gb).coerceAtLeast(1L)
            val usedGb = (totalGb - availGb).coerceAtLeast(0L)
            val pct = (((bytesTotal - bytesAvailable).coerceAtLeast(0L).toDouble() / bytesTotal.toDouble()) * 100)
                .toInt().coerceIn(0, 100)
            "$usedGb GB / $totalGb GB" to "$pct%"
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read storage stats", e)
            "Unavailable" to "—"
        }
    }

    fun getMemoryInfo(context: Context): String {
        return try {
            val mi = ActivityManager.MemoryInfo()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return "Unavailable"
            am.getMemoryInfo(mi)
            if (mi.totalMem <= 0L) return "Unavailable"
            val availGb = mi.availMem / (1024 * 1024 * 1024.0)
            val totalGb = mi.totalMem / (1024 * 1024 * 1024.0)
            String.format(java.util.Locale.US, "%.1f / %.1f GB", (totalGb - availGb).coerceAtLeast(0.0), totalGb)
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read memory info", e)
            "Unavailable"
        }
    }

    fun getDetailedStorageInfo(): StorageData {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val bytesTotal = stat.blockCountLong * stat.blockSizeLong
            if (bytesTotal <= 0L) {
                return StorageData(0L, 0L, 0L, 0, "Unavailable", "Unavailable", "Unavailable")
            }
            val bytesAvailable = stat.availableBlocksLong * stat.blockSizeLong
            val bytesUsed = (bytesTotal - bytesAvailable).coerceAtLeast(0L)
            val gb = 1024L * 1024L * 1024L
            val totalGb = (bytesTotal / gb).coerceAtLeast(1L)
            val usedGb = bytesUsed / gb
            val freeGb = bytesAvailable / gb
            val percent = ((bytesUsed.toDouble() / bytesTotal.toDouble()) * 100).toInt().coerceIn(0, 100)
            StorageData(
                totalGb = totalGb,
                usedGb = usedGb,
                freeGb = freeGb,
                usedPercentage = percent,
                formattedTotal = "$totalGb GB",
                formattedUsed = "$usedGb GB",
                formattedFree = "$freeGb GB"
            )
        } catch (e: Exception) {
            Log.w(TAG, "Unable to read detailed storage info", e)
            StorageData(0L, 0L, 0L, 0, "Unavailable", "Unavailable", "Unavailable")
        }
    }

    fun getNetworkInfo(context: Context): NetworkData {
        return try {
            val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
                ?: return NetworkData(false, "Offline", "No Service", false, "—")
            val network = cm.activeNetwork ?: return NetworkData(false, "Offline", "Disconnected", false, "—")
            val caps = cm.getNetworkCapabilities(network) ?: return NetworkData(false, "Offline", "Disconnected", false, "—")

            val hasInternet = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            val isValidated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

            val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val isCellular = caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
            val isEthernet = caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            val isVpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)

            val type = when {
                isWifi -> "Wi-Fi"
                isCellular -> "Cellular"
                isEthernet -> "Ethernet"
                isVpn -> "VPN"
                else -> "Connected"
            }

            val isMetered = !caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)

            val status = when {
                isValidated -> if (isMetered) "Online · Metered" else "Online · Unmetered"
                hasInternet -> "Connected · Validating"
                else -> "Limited Access"
            }

            val ip = getLocalIpAddress()

            NetworkData(
                isConnected = hasInternet,
                connectionType = type,
                connectionStatus = status,
                isMetered = isMetered,
                ipAddress = ip
            )
        } catch (_: Exception) {
            NetworkData(false, "Offline", "Unavailable", false, "—")
        }
    }

    private fun getLocalIpAddress(): String {
        return try {
            val interfaces = java.net.NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is java.net.Inet4Address) {
                        return addr.hostAddress ?: "—"
                    }
                }
            }
            "—"
        } catch (_: Exception) {
            "—"
        }
    }

    // --- CACHED WEATHER (FROM LIVE OPEN-METEO FETCH) ---
    fun saveCachedWeather(
        context: Context,
        city: String,
        tempC: Double,
        condition: String,
        humidity: Int,
        windKmh: Double
    ) {
        getPrefs(context).edit()
            .putString("weather_city", city)
            .putFloat("weather_temp_c", tempC.toFloat())
            .putString("weather_condition", condition)
            .putInt("weather_humidity", humidity)
            .putFloat("weather_wind_kmh", windKmh.toFloat())
            .putLong("weather_updated_at", System.currentTimeMillis())
            .apply()
        notifyWidgetsChanged(context)
    }

    fun getCachedWeather(context: Context): CachedWeatherData? {
        val prefs = getPrefs(context)
        val city = prefs.getString("weather_city", null) ?: return null
        val condition = prefs.getString("weather_condition", null) ?: return null
        val updatedAt = prefs.getLong("weather_updated_at", 0L)
        if (updatedAt <= 0L) return null
        return CachedWeatherData(
            city = city,
            tempC = prefs.getFloat("weather_temp_c", 0f).toDouble(),
            condition = condition,
            humidity = prefs.getInt("weather_humidity", 0),
            windKmh = prefs.getFloat("weather_wind_kmh", 0f).toDouble(),
            updatedAtMillis = updatedAt
        )
    }

    // --- WIDGET CONFIGURATION PER WIDGET ID ---
    fun saveWidgetConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        getPrefs(context).edit()
            .putString("cfg_${appWidgetId}_theme", config.theme)
            .putString("cfg_${appWidgetId}_accent", config.accentColor)
            .putString("cfg_${appWidgetId}_tool", config.selectedTool)
            .putString("cfg_${appWidgetId}_title", config.title)
            .putString("cfg_${appWidgetId}_layout", config.layoutMode)
            .putBoolean("cfg_${appWidgetId}_show_date", config.showDate)
            .putBoolean("cfg_${appWidgetId}_show_seconds", config.showSeconds)
            .putBoolean("cfg_${appWidgetId}_use_24h", config.use24Hour)
            .apply()
        notifyWidgetsChanged(context)
    }

    fun getWidgetConfig(context: Context, appWidgetId: Int): WidgetConfig {
        val prefs = getPrefs(context)
        return WidgetConfig(
            theme = prefs.getString("cfg_${appWidgetId}_theme", "system") ?: "system",
            accentColor = prefs.getString("cfg_${appWidgetId}_accent", "red") ?: "red",
            selectedTool = prefs.getString("cfg_${appWidgetId}_tool", "calculator") ?: "calculator",
            title = prefs.getString("cfg_${appWidgetId}_title", "") ?: "",
            layoutMode = prefs.getString("cfg_${appWidgetId}_layout", "auto") ?: "auto",
            showDate = prefs.getBoolean("cfg_${appWidgetId}_show_date", true),
            showSeconds = prefs.getBoolean("cfg_${appWidgetId}_show_seconds", true),
            use24Hour = prefs.getBoolean("cfg_${appWidgetId}_use_24h", false)
        )
    }

    fun removeWidgetConfig(context: Context, appWidgetId: Int) {
        getPrefs(context).edit()
            .remove("cfg_${appWidgetId}_theme")
            .remove("cfg_${appWidgetId}_accent")
            .remove("cfg_${appWidgetId}_tool")
            .remove("cfg_${appWidgetId}_title")
            .remove("cfg_${appWidgetId}_layout")
            .remove("cfg_${appWidgetId}_show_date")
            .remove("cfg_${appWidgetId}_show_seconds")
            .remove("cfg_${appWidgetId}_use_24h")
            .apply()
    }

    // --- BROADCAST / SYNC UPDATE ---
    suspend fun refreshAllWidgetsSuspend(context: Context) {
        try {
            CalculatorGlanceWidget().updateAll(context)
            TodoListGlanceWidget().updateAll(context)
            NotesGlanceWidget().updateAll(context)
            PomodoroGlanceWidget().updateAll(context)
            CountdownTimerGlanceWidget().updateAll(context)
            BatteryGlanceWidget().updateAll(context)
            StorageGlanceWidget().updateAll(context)
            NetworkGlanceWidget().updateAll(context)
            DevToolsGlanceWidget().updateAll(context)
            ConverterGlanceWidget().updateAll(context)
            WeatherGlanceWidget().updateAll(context)
            QuickShortcutsGlanceWidget().updateAll(context)
            UniversalConfigurableGlanceWidget().updateAll(context)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to update Glance widgets", e)
        }

        try {
            val mgr = AppWidgetManager.getInstance(context)
            val providers = listOf(
                com.example.aerokit.widgets.providers.DigitalClockAppWidgetProvider::class.java,
                com.example.aerokit.widgets.providers.AnalogClockAppWidgetProvider::class.java,
                com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider::class.java
            )
            for (providerClass in providers) {
                val cn = android.content.ComponentName(context, providerClass)
                val ids = mgr.getAppWidgetIds(cn)
                if (ids.isNotEmpty()) {
                    val intent = Intent(context, providerClass).apply {
                        action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
                        putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
                    }
                    context.sendBroadcast(intent)
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to broadcast AppWidget updates", e)
        }
    }

    private const val TAG = "WidgetDataRepository"
    private val widgetRefreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshLock = Any()
    private var pendingRefreshJob: Job? = null

    fun notifyWidgetsChanged(context: Context) {
        val appContext = context.applicationContext ?: context
        synchronized(refreshLock) {
            pendingRefreshJob?.cancel()
            pendingRefreshJob = widgetRefreshScope.launch {
                delay(120L)
                refreshAllWidgetsSuspend(appContext)
            }
        }
    }
}
