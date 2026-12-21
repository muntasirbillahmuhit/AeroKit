package com.example.aerokit.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class RecentToolEntry(
    val toolId: String,
    val timestampMillis: Long,
    val openCount: Int = 1
)

object RecentToolsRepository {
    private const val PREFS_NAME = "aerokit_recent_tools_prefs"
    private const val KEY_ENTRIES = "recent_tool_entries"
    private const val MAX_ENTRIES = 40

    private val lock = Any()
    @Volatile
    private var loaded = false

    private val _entriesFlow = MutableStateFlow<List<RecentToolEntry>>(emptyList())
    val entriesFlow: StateFlow<List<RecentToolEntry>> = _entriesFlow.asStateFlow()

    fun ensureLoaded(context: Context): List<RecentToolEntry> {
        if (loaded) return _entriesFlow.value
        synchronized(lock) {
            if (loaded) return _entriesFlow.value
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_ENTRIES, null)
            val parsed = parseEntries(raw)
            _entriesFlow.value = parsed
            loaded = true
            return parsed
        }
    }

    fun recordToolOpened(context: Context, toolId: String, timestampMillis: Long = System.currentTimeMillis()) {
        if (ToolRegistry.toolById(toolId) == null) return
        synchronized(lock) {
            val loadedEntries = ensureLoaded(context)
            val previousCount = loadedEntries.firstOrNull { it.toolId == toolId }?.openCount ?: 0
            val current = loadedEntries
                .filterNot { it.toolId == toolId }
                .toMutableList()
            current.add(
                0,
                RecentToolEntry(
                    toolId = toolId,
                    timestampMillis = timestampMillis,
                    openCount = (previousCount + 1).coerceAtLeast(1)
                )
            )
            val trimmed = current.take(MAX_ENTRIES)
            persist(context, trimmed)
        }
    }

    /**
     * Builds the Home Quick Access list by prioritizing the user's most-opened valid tools
     * (ties broken by most recent use) and filling remaining slots from [ToolRegistry.featuredTools].
     */
    fun resolveQuickAccessTools(
        entries: List<RecentToolEntry>,
        maxCount: Int = 6
    ): List<AeroToolItem> {
        if (maxCount <= 0) return emptyList()
        val result = ArrayList<AeroToolItem>(maxCount)
        val seenIds = HashSet<String>(maxCount * 2)

        entries
            .asSequence()
            .sortedWith(
                compareByDescending<RecentToolEntry> { it.openCount }
                    .thenByDescending { it.timestampMillis }
            )
            .forEach { entry ->
                if (result.size >= maxCount) return result
                val tool = ToolRegistry.toolById(entry.toolId) ?: return@forEach
                if (seenIds.add(tool.id)) {
                    result.add(tool)
                }
            }

        ToolRegistry.featuredTools.forEach { featured ->
            if (result.size >= maxCount) return result
            if (seenIds.add(featured.id)) {
                result.add(featured)
            }
        }

        return result
    }

    fun removeEntry(context: Context, toolId: String) {
        synchronized(lock) {
            val next = ensureLoaded(context).filterNot { it.toolId == toolId }
            persist(context, next)
        }
    }

    fun clearHistory(context: Context) {
        synchronized(lock) {
            persist(context, emptyList())
        }
    }

    fun resetForTest(context: Context? = null) {
        synchronized(lock) {
            loaded = false
            _entriesFlow.value = emptyList()
            if (context != null) {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            }
        }
    }

    fun groupLabel(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
        val target = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val yesterday = (today.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }

        fun isSameDay(a: Calendar, b: Calendar): Boolean =
            a.get(Calendar.YEAR) == b.get(Calendar.YEAR) &&
                a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)

        return when {
            isSameDay(target, today) -> "TODAY"
            isSameDay(target, yesterday) -> "YESTERDAY"
            else -> "EARLIER"
        }
    }

    fun formatMinimalTimestamp(timestampMillis: Long): String {
        return SimpleDateFormat("HH:mm · MMM d", Locale.getDefault()).format(Date(timestampMillis))
    }

    private fun persist(context: Context, entries: List<RecentToolEntry>) {
        val arr = JSONArray()
        entries.forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("toolId", entry.toolId)
                    put("timestampMillis", entry.timestampMillis)
                    put("openCount", entry.openCount.coerceAtLeast(1))
                }
            )
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENTRIES, arr.toString())
            .apply()
        _entriesFlow.value = entries
        loaded = true
    }

    private fun parseEntries(raw: String?): List<RecentToolEntry> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("toolId")
                    val ts = obj.optLong("timestampMillis", 0L)
                    val count = obj.optInt("openCount", 1).coerceAtLeast(1)
                    if (id.isNotBlank() && ts > 0L && ToolRegistry.toolById(id) != null) {
                        add(RecentToolEntry(toolId = id, timestampMillis = ts, openCount = count))
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("RecentToolsRepository", "Failed to parse saved recent tools JSON", e)
            emptyList()
        }
    }
}
