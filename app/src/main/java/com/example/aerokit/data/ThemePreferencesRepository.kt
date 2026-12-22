package com.example.aerokit.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode(
    val storageKey: String,
    val label: String,
    val description: String
) {
    SYSTEM(
        storageKey = "system",
        label = "System",
        description = "Automatically match device light or dark theme"
    ),
    LIGHT(
        storageKey = "light",
        label = "Light",
        description = "Bright frosted Liquid Glass surfaces"
    ),
    DARK(
        storageKey = "dark",
        label = "Dark",
        description = "Deep nocturnal Liquid Glass surfaces"
    );

    companion object {
        fun fromStorageKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey.equals(key, ignoreCase = true) } ?: LIGHT
    }
}

data class ThemePreferences(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val dynamicColor: Boolean = false,
    val hapticFeedback: Boolean = true,
    val bannerModeIndex: Int = 0
)

object ThemePreferencesRepository {

    private const val PREFS_NAME = "aerokit_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_DYNAMIC_COLOR = "dynamic_color"
    private const val KEY_HAPTIC_FEEDBACK = "haptic_feedback"
    private const val KEY_BANNER_MODE = "banner_mode_index"

    private val lock = Any()
    @Volatile
    private var loaded = false

    private val _preferencesFlow = MutableStateFlow(ThemePreferences())
    val preferencesFlow: StateFlow<ThemePreferences> = _preferencesFlow.asStateFlow()

    fun ensureLoaded(context: Context): ThemePreferences {
        if (loaded) return _preferencesFlow.value
        synchronized(lock) {
            if (loaded) return _preferencesFlow.value
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val mode = ThemeMode.fromStorageKey(prefs.getString(KEY_THEME_MODE, ThemeMode.LIGHT.storageKey))
            val dynamicColor = prefs.getBoolean(KEY_DYNAMIC_COLOR, false)
            val haptic = prefs.getBoolean(KEY_HAPTIC_FEEDBACK, true)
            val bannerMode = prefs.getInt(KEY_BANNER_MODE, 0)
            val loadedPrefs = ThemePreferences(
                themeMode = mode,
                dynamicColor = dynamicColor,
                hapticFeedback = haptic,
                bannerModeIndex = bannerMode
            )
            _preferencesFlow.value = loadedPrefs
            loaded = true
            return loadedPrefs
        }
    }

    fun setThemeMode(context: Context, mode: ThemeMode) {
        ensureLoaded(context)
        val updated = _preferencesFlow.value.copy(themeMode = mode)
        persist(context, updated)
    }

    fun setDarkModeEnabled(context: Context, darkEnabled: Boolean) {
        setThemeMode(context, if (darkEnabled) ThemeMode.DARK else ThemeMode.LIGHT)
    }

    fun setFollowSystem(context: Context, followSystem: Boolean, currentIsDark: Boolean) {
        val nextMode = if (followSystem) {
            ThemeMode.SYSTEM
        } else if (currentIsDark) {
            ThemeMode.DARK
        } else {
            ThemeMode.LIGHT
        }
        setThemeMode(context, nextMode)
    }

    fun setDynamicColor(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        val updated = _preferencesFlow.value.copy(dynamicColor = enabled)
        persist(context, updated)
    }

    fun setHapticFeedbackEnabled(context: Context, enabled: Boolean) {
        ensureLoaded(context)
        val updated = _preferencesFlow.value.copy(hapticFeedback = enabled)
        persist(context, updated)
    }

    fun setBannerModeIndex(context: Context, index: Int) {
        ensureLoaded(context)
        val updated = _preferencesFlow.value.copy(bannerModeIndex = index)
        persist(context, updated)
    }

    fun resetToDefaults(context: Context) {
        persist(context, ThemePreferences())
    }

    fun resolveDarkTheme(mode: ThemeMode, systemInDarkTheme: Boolean): Boolean =
        when (mode) {
            ThemeMode.SYSTEM -> systemInDarkTheme
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
        }

    private fun persist(context: Context, prefsValue: ThemePreferences) {
        synchronized(lock) {
            loaded = true
            _preferencesFlow.value = prefsValue
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_THEME_MODE, prefsValue.themeMode.storageKey)
                .putBoolean(KEY_DYNAMIC_COLOR, prefsValue.dynamicColor)
                .putBoolean(KEY_HAPTIC_FEEDBACK, prefsValue.hapticFeedback)
                .putInt(KEY_BANNER_MODE, prefsValue.bannerModeIndex)
                .apply()
        }
    }

    internal fun resetForTest(context: Context? = null) {
        synchronized(lock) {
            loaded = false
            _preferencesFlow.value = ThemePreferences()
            context?.applicationContext
                ?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                ?.edit()
                ?.clear()
                ?.commit()
        }
    }
}
