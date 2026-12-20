package com.example.aerokit.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.json.JSONArray

object FavoritesRepository {
    private const val PREFS_NAME = "aerokit_favorites_prefs"
    private const val KEY_FAVORITE_IDS = "favorite_tool_ids"

    private val lock = Any()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    @Volatile
    private var loaded = false

    private val _favoriteIdsFlow = MutableStateFlow<List<String>>(emptyList())
    val favoriteIdsFlow: StateFlow<List<String>> = _favoriteIdsFlow.asStateFlow()

    fun ensureLoaded(context: Context): List<String> {
        if (loaded) return _favoriteIdsFlow.value
        synchronized(lock) {
            if (loaded) return _favoriteIdsFlow.value
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val raw = prefs.getString(KEY_FAVORITE_IDS, null)
            val parsed = parseIds(raw)
            _favoriteIdsFlow.value = parsed
            loaded = true
            return parsed
        }
    }

    fun isFavorite(context: Context, toolId: String): Boolean {
        return ensureLoaded(context).contains(toolId)
    }

    fun toggleFavorite(context: Context, toolId: String): Boolean {
        synchronized(lock) {
            val current = ensureLoaded(context).toMutableList()
            val added: Boolean
            if (current.contains(toolId)) {
                current.remove(toolId)
                added = false
            } else {
                current.add(0, toolId)
                added = true
            }
            persist(context, current)
            return added
        }
    }

    fun removeFavorite(context: Context, toolId: String) {
        synchronized(lock) {
            val current = ensureLoaded(context).filterNot { it == toolId }
            persist(context, current)
        }
    }

    fun clearAll(context: Context) {
        synchronized(lock) {
            persist(context, emptyList())
        }
    }

    fun resetForTest(context: Context? = null) {
        synchronized(lock) {
            loaded = false
            _favoriteIdsFlow.value = emptyList()
            if (context != null) {
                context.applicationContext
                    .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .clear()
                    .apply()
            }
        }
    }

    private fun persist(context: Context, ids: List<String>) {
        val validIds = ids.distinct().filter { ToolRegistry.toolById(it) != null }
        val array = JSONArray()
        validIds.forEach { array.put(it) }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_FAVORITE_IDS, array.toString())
            .apply()
        _favoriteIdsFlow.value = validIds
        loaded = true
        val appCtx = context.applicationContext
        ioScope.launch {
            com.example.aerokit.widgets.shortcuts.AeroShortcutManager.updateDynamicShortcuts(appCtx)
        }
    }

    private fun parseIds(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank() && ToolRegistry.toolById(id) != null && !contains(id)) {
                        add(id)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w("FavoritesRepository", "Failed to parse saved favorites JSON", e)
            emptyList()
        }
    }
}
