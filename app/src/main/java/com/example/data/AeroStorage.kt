package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.ln
import kotlin.math.pow

object StorageKeys {
    const val PREFS_NAME = "aerokit_prefs"
    const val THEME = "aerokit_theme_prefs"
    const val FAVORITES = "aerokit_favorites_prefs"
    const val RECENTS = "aerokit_recent_tools_prefs"
    const val NOTES = "aerokit_notes"
    const val TODOS = "aerokit_todos"
    const val SPEED_HISTORY = "aerokit_speedtest_history"
    const val CURRENCY_CACHE = "aerokit_currency_cache"
    const val WEATHER_PREFS = "aerokit_weather_prefs"
    const val WEATHER_CACHE = "aerokit_weather_cache"
    const val BASIC_CALC_HISTORY = "aerokit_basic_calc_history"
    const val COLOR_SWATCHES = "aerokit_color_swatches"
    const val STEP_TRACKER = "aerokit_step_tracker"
    const val RECENT_SEARCHES = "aerokit_recent_searches"
}

data class StorageEntryInfo(
    val key: String,
    val label: String,
    val bytes: Long,
    val isCache: Boolean,
)

data class RestoreSummary(
    val notesCount: Int,
    val todosCount: Int,
    val favoritesCount: Int,
    val recentsCount: Int,
    val speedTestsCount: Int,
)

class AeroStorage(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(StorageKeys.PREFS_NAME, Context.MODE_PRIVATE)

    val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val backupJson = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    private inline fun <reified T> read(key: String, fallback: T): T {
        return try {
            val raw = prefs.getString(key, null) ?: return fallback
            json.decodeFromString<T>(raw)
        } catch (_: Exception) {
            fallback
        }
    }

    private inline fun <reified T> write(key: String, value: T) {
        try {
            prefs.edit { putString(key, json.encodeToString(value)) }
        } catch (_: Exception) {
        }
    }

    fun loadThemePrefs(): ThemePreferences = read(StorageKeys.THEME, ThemePreferences())
    fun saveThemePrefs(p: ThemePreferences) = write(StorageKeys.THEME, p)

    fun loadFavorites(): List<String> =
        normalizeFavoriteToolIds(read(StorageKeys.FAVORITES, emptyList<String>()))
    fun saveFavorites(ids: List<String>) =
        write(StorageKeys.FAVORITES, normalizeFavoriteToolIds(ids))

    fun loadRecents(): List<RecentToolEntry> =
        deduplicateRecentEntries(read(StorageKeys.RECENTS, emptyList<RecentToolEntry>()))
    fun saveRecents(entries: List<RecentToolEntry>) =
        write(StorageKeys.RECENTS, deduplicateRecentEntries(entries))

    fun loadRecentSearches(): List<String> =
        read(StorageKeys.RECENT_SEARCHES, emptyList<String>())
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }
            .take(MAX_RECENT_SEARCHES)
    fun saveRecentSearches(queries: List<String>) =
        write(
            StorageKeys.RECENT_SEARCHES,
            queries.map { it.trim() }.filter { it.isNotEmpty() }.distinctBy { it.lowercase() }.take(MAX_RECENT_SEARCHES),
        )

    fun loadNotes(): List<NoteItem> = read(StorageKeys.NOTES, emptyList())
    fun saveNotes(notes: List<NoteItem>) = write(StorageKeys.NOTES, notes)

    fun loadTodos(): List<TodoItem> = read(StorageKeys.TODOS, emptyList())
    fun saveTodos(todos: List<TodoItem>) = write(StorageKeys.TODOS, todos)

    fun loadSpeedHistory(): List<SpeedTestRecord> = read(StorageKeys.SPEED_HISTORY, emptyList())
    fun saveSpeedHistory(records: List<SpeedTestRecord>) = write(StorageKeys.SPEED_HISTORY, records.take(50))

    fun loadCalcHistory(): List<CalcHistoryEntry> = read(StorageKeys.BASIC_CALC_HISTORY, emptyList())
    fun saveCalcHistory(entries: List<CalcHistoryEntry>) = write(StorageKeys.BASIC_CALC_HISTORY, entries.take(25))

    fun loadColorSwatches(): List<String> = read(StorageKeys.COLOR_SWATCHES, emptyList())
    fun saveColorSwatches(swatches: List<String>) = write(StorageKeys.COLOR_SWATCHES, swatches.take(20))

    fun loadWeatherPrefs(): WeatherPrefs = read(StorageKeys.WEATHER_PREFS, WeatherPrefs())
    fun saveWeatherPrefs(p: WeatherPrefs) = write(StorageKeys.WEATHER_PREFS, p)

    fun loadStepTracker(): StepTrackerState = read(StorageKeys.STEP_TRACKER, StepTrackerState())
    fun saveStepTracker(state: StepTrackerState) = write(StorageKeys.STEP_TRACKER, state)

    fun loadCurrencyCacheRaw(): String? = prefs.getString(StorageKeys.CURRENCY_CACHE, null)
    fun saveCurrencyCacheRaw(raw: String) = prefs.edit { putString(StorageKeys.CURRENCY_CACHE, raw) }

    fun resolveQuickAccessTools(entries: List<RecentToolEntry>, maxCount: Int = 6): List<ToolRegistry.AeroToolItem> {
        val result = mutableListOf<ToolRegistry.AeroToolItem>()
        val seen = mutableSetOf<String>()
        val sorted = entries.sortedByDescending { it.timestampMillis }
        for (e in sorted) {
            if (result.size >= maxCount) return result
            val t = ToolRegistry.resolveToolTarget(e.toolId)?.first
            if (t != null && seen.add(t.id)) result.add(t)
        }
        for (f in ToolRegistry.FEATURED_TOOLS) {
            if (result.size >= maxCount) return result
            if (seen.add(f.id)) result.add(f)
        }
        return result
    }

    fun createBackupBundle(): AeroBackupBundle = AeroBackupBundle(
        app = "AeroKit",
        schemaVersion = 1,
        exportedAtMillis = System.currentTimeMillis(),
        favoriteToolIds = loadFavorites(),
        recentTools = loadRecents(),
        speedTestRecords = loadSpeedHistory(),
        notes = loadNotes(),
        todos = loadTodos(),
        themePreferences = loadThemePrefs(),
    )

    fun exportBackupJson(): String = backupJson.encodeToString(createBackupBundle())

    fun parseBackupBundle(raw: String): AeroBackupBundle {
        require(raw.isNotBlank()) { "Backup file is empty." }
        require(raw.length <= MAX_BACKUP_CHARS) { "Backup file is too large (max 10 MB)." }
        val parsed = json.decodeFromString<AeroBackupBundle>(raw)
        require(parsed.app.equals("aerokit", ignoreCase = true)) {
            "Unsupported backup source. Expected an AeroKit backup JSON file."
        }
        require(parsed.schemaVersion == 1) {
            "Unsupported backup schema version: ${parsed.schemaVersion}"
        }
        return parsed.copy(
            favoriteToolIds = normalizeFavoriteToolIds(parsed.favoriteToolIds),
            recentTools = deduplicateRecentEntries(parsed.recentTools),
            notes = parsed.notes.filter { it.id.isNotBlank() && (it.title.isNotBlank() || it.content.isNotBlank()) },
            todos = parsed.todos.filter { it.id.isNotBlank() && it.text.isNotBlank() },
        )
    }

    fun restoreBackupBundle(bundle: AeroBackupBundle, merge: Boolean): RestoreSummary {
        val favs = if (merge) (loadFavorites() + bundle.favoriteToolIds).distinct() else bundle.favoriteToolIds.distinct()
        saveFavorites(favs)

        val recents = if (merge) {
            deduplicateRecentEntries(loadRecents() + bundle.recentTools)
        } else {
            deduplicateRecentEntries(bundle.recentTools)
        }
        saveRecents(recents)

        val speeds = if (merge) {
            val map = linkedMapOf<String, SpeedTestRecord>()
            for (s in loadSpeedHistory() + bundle.speedTestRecords) map[s.id] = s
            map.values.sortedByDescending { it.timestampMillis }
        } else bundle.speedTestRecords
        saveSpeedHistory(speeds)

        val notes = if (merge) {
            val map = linkedMapOf<String, NoteItem>()
            for (n in loadNotes()) map[n.id] = n
            for (n in bundle.notes) {
                val ex = map[n.id]
                if (ex == null || n.updatedAt > ex.updatedAt) map[n.id] = n
            }
            map.values.sortedByDescending { it.updatedAt }
        } else bundle.notes
        saveNotes(notes)

        val todos = if (merge) {
            val map = linkedMapOf<String, TodoItem>()
            for (t in loadTodos()) map[t.id] = t
            for (t in bundle.todos) if (!map.containsKey(t.id)) map[t.id] = t
            map.values.toList()
        } else bundle.todos
        saveTodos(todos)

        if (!merge && bundle.themePreferences != null) {
            saveThemePrefs(bundle.themePreferences)
        }
        return RestoreSummary(notes.size, todos.size, favs.size, recents.size, speeds.size)
    }

    fun getBreakdown(): List<StorageEntryInfo> {
        val meta = mapOf(
            StorageKeys.THEME to ("Appearance & preferences" to false),
            StorageKeys.FAVORITES to ("Pinned favorite tools" to false),
            StorageKeys.RECENTS to ("Tool usage history" to false),
            StorageKeys.NOTES to ("Quick notes" to false),
            StorageKeys.TODOS to ("Daily tasks" to false),
            StorageKeys.SPEED_HISTORY to ("Speed test history" to true),
            StorageKeys.CURRENCY_CACHE to ("Cached exchange rates" to true),
            StorageKeys.WEATHER_PREFS to ("Saved weather cities" to false),
            StorageKeys.WEATHER_CACHE to ("Cached weather data" to true),
            StorageKeys.BASIC_CALC_HISTORY to ("Calculator tape" to true),
            StorageKeys.COLOR_SWATCHES to ("Saved color swatches" to false),
            StorageKeys.STEP_TRACKER to ("Daily step tracker" to false),
            StorageKeys.RECENT_SEARCHES to ("Recent searches" to false),
        )
        return prefs.all.map { (k, v) ->
            val bytes = (k.toByteArray().size + (v?.toString()?.toByteArray()?.size ?: 0)).toLong()
            val (label, isCache) = meta[k] ?: (k to false)
            StorageEntryInfo(k, label, bytes, isCache)
        }.sortedByDescending { it.bytes }
    }

    fun clearCachedEntries(): Pair<Int, Long> {
        val cacheEntries = getBreakdown().filter { it.isCache }
        val freed = cacheEntries.sumOf { it.bytes }
        prefs.edit {
            cacheEntries.forEach { remove(it.key) }
        }
        return cacheEntries.size to freed
    }

    fun resetAllData() {
        prefs.edit { clear() }
    }

    companion object {
        const val MAX_BACKUP_CHARS = 10 * 1024 * 1024
        const val MAX_RECENT_TOOLS = 40
        const val MAX_RECENT_SEARCHES = 8
    }
}

private val MULTI_WHITESPACE_REGEX = Regex("\\s+")

/**
 * Adds a search query to the front of recent searches, deduplicating case-insensitively.
 */
fun recordRecentSearchInList(
    existing: List<String>,
    query: String,
    maxCount: Int = AeroStorage.MAX_RECENT_SEARCHES,
): List<String> {
    val clean = query.trim().replace(MULTI_WHITESPACE_REGEX, " ")
    if (clean.length < 2) return existing.take(maxCount)
    val lower = clean.lowercase()
    return (listOf(clean) + existing.filter { it.trim().lowercase() != lower }).take(maxCount)
}

/**
 * Normalizes favorite tool IDs by redirecting merged IDs to their target ID,
 * dropping deleted/unknown IDs, and preserving first-seen order without duplicates.
 */
fun normalizeFavoriteToolIds(ids: Iterable<String>): List<String> =
    ids.mapNotNull { ToolRegistry.resolveToolTarget(it)?.first?.id }.distinct()

/**
 * Normalizes recent tool entries so every valid toolId appears at most once
 * (redirecting merged IDs and dropping deleted/unknown IDs), keeping the newest
 * timestamp, ordered most-recently-opened first.
 */
fun deduplicateRecentEntries(
    entries: Iterable<RecentToolEntry>,
    maxCount: Int = AeroStorage.MAX_RECENT_TOOLS,
): List<RecentToolEntry> {
    val merged = linkedMapOf<String, RecentToolEntry>()
    for (entry in entries) {
        if (entry.timestampMillis <= 0L) continue
        val resolvedId = ToolRegistry.resolveToolTarget(entry.toolId)?.first?.id ?: continue
        val existing = merged[resolvedId]
        merged[resolvedId] = if (existing == null) {
            RecentToolEntry(toolId = resolvedId, timestampMillis = entry.timestampMillis)
        } else {
            RecentToolEntry(
                toolId = resolvedId,
                timestampMillis = maxOf(existing.timestampMillis, entry.timestampMillis),
            )
        }
    }
    return merged.values
        .sortedByDescending { it.timestampMillis }
        .take(maxCount)
}

/**
 * Records opening [toolId] (redirecting merged IDs, ignoring deleted/unknown IDs)
 * without introducing duplicate entries: updates the existing entry's last-opened
 * timestamp and moves it to the top.
 */
fun recordToolOpenInList(
    entries: List<RecentToolEntry>,
    toolId: String,
    timestampMillis: Long = System.currentTimeMillis(),
    maxCount: Int = AeroStorage.MAX_RECENT_TOOLS,
): List<RecentToolEntry> {
    val resolvedId = ToolRegistry.resolveToolTarget(toolId)?.first?.id
        ?: return deduplicateRecentEntries(entries, maxCount)
    val normalized = deduplicateRecentEntries(entries, Int.MAX_VALUE)
    val updated = RecentToolEntry(
        toolId = resolvedId,
        timestampMillis = timestampMillis,
    )
    return (listOf(updated) + normalized.filterNot { it.toolId == resolvedId })
        .sortedByDescending { it.timestampMillis }
        .take(maxCount)
}

// Single-shot tool handoff broker & in-memory network session store
object AeroSession {
    private val pendingHandoffs = mutableMapOf<String, ToolHandoffPayload>()
    private val _networkSnapshot = MutableStateFlow(NetworkSessionSnapshot())
    val networkSnapshot: StateFlow<NetworkSessionSnapshot> = _networkSnapshot.asStateFlow()

    fun publishHandoff(payload: ToolHandoffPayload) {
        if (payload.targetToolId.isBlank() || payload.text.isBlank()) return
        pendingHandoffs[payload.targetToolId] = payload
    }

    fun consumeHandoff(targetToolId: String): ToolHandoffPayload? = pendingHandoffs.remove(targetToolId)

    fun looksLikeJson(text: String): Boolean {
        val t = text.trim()
        if (t.length < 2) return false
        return (t.startsWith("{") && t.endsWith("}")) || (t.startsWith("[") && t.endsWith("]"))
    }

    fun updateNetwork(transform: (NetworkSessionSnapshot) -> NetworkSessionSnapshot) {
        _networkSnapshot.value = transform(_networkSnapshot.value)
    }
}

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val idx = (ln(bytes.toDouble()) / ln(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(idx.toDouble())
    return if (value >= 100 || idx == 0) String.format(Locale.US, "%.0f %s", value, units[idx])
    else String.format(Locale.US, "%.1f %s", value, units[idx])
}

fun groupLabel(timestampMillis: Long, nowMillis: Long = System.currentTimeMillis()): String {
    val c1 = Calendar.getInstance().apply { timeInMillis = timestampMillis }
    val today = Calendar.getInstance().apply { timeInMillis = nowMillis }
    val yest = Calendar.getInstance().apply { timeInMillis = nowMillis - 86_400_000L }
    fun sameDay(a: Calendar, b: Calendar) =
        a.get(Calendar.YEAR) == b.get(Calendar.YEAR) && a.get(Calendar.DAY_OF_YEAR) == b.get(Calendar.DAY_OF_YEAR)
    return when {
        sameDay(c1, today) -> "Today"
        sameDay(c1, yest) -> "Yesterday"
        else -> "Earlier"
    }
}

fun formatMinimalTimestamp(timestampMillis: Long): String =
    SimpleDateFormat("HH:mm · MMM d", Locale.getDefault()).format(Date(timestampMillis))
