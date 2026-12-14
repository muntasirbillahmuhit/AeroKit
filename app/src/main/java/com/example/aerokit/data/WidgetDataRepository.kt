package com.example.aerokit.data

import android.app.ActivityManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.os.Environment
import android.os.StatFs
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.updateAll
import com.example.aerokit.widgets.glance.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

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

data class WidgetConfig(
    val theme: String = "system", // system, light, dark
    val accentColor: String = "blue", // blue, purple, green, orange
    val selectedTool: String = "calculator",
    val title: String = ""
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
        } catch (_: Exception) {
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
        } catch (_: Exception) {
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

    // --- DEVICE STATS SNAPSHOT ---
    fun getBatteryLevel(context: Context): Int {
        return try {
            val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, ifilter)
            val level = batteryStatus?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val scale = batteryStatus?.getIntExtra(BatteryManager.EXTRA_SCALE, -1) ?: -1
            if (level >= 0 && scale > 0) ((level.toFloat() / scale.toFloat()) * 100).toInt() else 85
        } catch (_: Exception) {
            85
        }
    }

    fun isCharging(context: Context): Boolean {
        return try {
            val ifilter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
            val batteryStatus = context.registerReceiver(null, ifilter)
            val status = batteryStatus?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        } catch (_: Exception) {
            false
        }
    }

    fun getStorageInfo(): Pair<String, String> {
        return try {
            val stat = StatFs(Environment.getDataDirectory().path)
            val bytesAvailable = stat.availableBlocksLong * stat.blockSizeLong
            val bytesTotal = stat.blockCountLong * stat.blockSizeLong
            val availGb = bytesAvailable / (1024 * 1024 * 1024)
            val totalGb = bytesTotal / (1024 * 1024 * 1024)
            val usedGb = totalGb - availGb
            "$usedGb GB / $totalGb GB" to "${((usedGb.toDouble() / totalGb.coerceAtLeast(1)) * 100).toInt()}%"
        } catch (_: Exception) {
            "28 GB / 64 GB" to "44%"
        }
    }

    fun getMemoryInfo(context: Context): String {
        return try {
            val mi = ActivityManager.MemoryInfo()
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            am?.getMemoryInfo(mi)
            val availGb = mi.availMem / (1024 * 1024 * 1024.0)
            val totalGb = mi.totalMem / (1024 * 1024 * 1024.0)
            String.format(java.util.Locale.US, "%.1f / %.1f GB", totalGb - availGb, totalGb)
        } catch (_: Exception) {
            "3.2 / 6.0 GB"
        }
    }

    // --- WIDGET CONFIGURATION PER WIDGET ID ---
    fun saveWidgetConfig(context: Context, appWidgetId: Int, config: WidgetConfig) {
        getPrefs(context).edit()
            .putString("cfg_${appWidgetId}_theme", config.theme)
            .putString("cfg_${appWidgetId}_accent", config.accentColor)
            .putString("cfg_${appWidgetId}_tool", config.selectedTool)
            .putString("cfg_${appWidgetId}_title", config.title)
            .apply()
        notifyWidgetsChanged(context)
    }

    fun getWidgetConfig(context: Context, appWidgetId: Int): WidgetConfig {
        val prefs = getPrefs(context)
        return WidgetConfig(
            theme = prefs.getString("cfg_${appWidgetId}_theme", "system") ?: "system",
            accentColor = prefs.getString("cfg_${appWidgetId}_accent", "blue") ?: "blue",
            selectedTool = prefs.getString("cfg_${appWidgetId}_tool", "calculator") ?: "calculator",
            title = prefs.getString("cfg_${appWidgetId}_title", "") ?: ""
        )
    }

    fun removeWidgetConfig(context: Context, appWidgetId: Int) {
        getPrefs(context).edit()
            .remove("cfg_${appWidgetId}_theme")
            .remove("cfg_${appWidgetId}_accent")
            .remove("cfg_${appWidgetId}_tool")
            .remove("cfg_${appWidgetId}_title")
            .apply()
    }

    // --- BROADCAST / SYNC UPDATE ---
    fun notifyWidgetsChanged(context: Context) {
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // Update Glance widgets
                CalculatorGlanceWidget().updateAll(context)
                TodoListGlanceWidget().updateAll(context)
                NotesGlanceWidget().updateAll(context)
                PomodoroGlanceWidget().updateAll(context)
                BatteryGlanceWidget().updateAll(context)
                DevToolsGlanceWidget().updateAll(context)
                ConverterGlanceWidget().updateAll(context)
                WeatherGlanceWidget().updateAll(context)
                QuickShortcutsGlanceWidget().updateAll(context)
                UniversalConfigurableGlanceWidget().updateAll(context)
            } catch (_: Exception) {}

            try {
                // Update AppWidgetProvider remoteviews widgets
                val mgr = AppWidgetManager.getInstance(context)
                val updateIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
                context.sendBroadcast(updateIntent)
            } catch (_: Exception) {}
        }
    }
}
