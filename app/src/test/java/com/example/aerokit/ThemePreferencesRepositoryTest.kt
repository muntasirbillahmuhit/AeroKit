package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.ThemeMode
import com.example.aerokit.data.ThemePreferencesRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ThemePreferencesRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        ThemePreferencesRepository.resetForTest(context)
    }

    @Test
    fun defaultPreferences_defaultToLightWithDynamicColorOff() {
        val loaded = ThemePreferencesRepository.ensureLoaded(context)
        assertEquals(ThemeMode.LIGHT, loaded.themeMode)
        assertFalse(loaded.dynamicColor)
        assertEquals(loaded, ThemePreferencesRepository.preferencesFlow.value)
    }

    @Test
    fun resolveDarkTheme_handlesSystemLightAndDarkModes() {
        assertFalse(ThemePreferencesRepository.resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = false))
        assertTrue(ThemePreferencesRepository.resolveDarkTheme(ThemeMode.SYSTEM, systemInDarkTheme = true))

        assertFalse(ThemePreferencesRepository.resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = true))
        assertFalse(ThemePreferencesRepository.resolveDarkTheme(ThemeMode.LIGHT, systemInDarkTheme = false))

        assertTrue(ThemePreferencesRepository.resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = false))
        assertTrue(ThemePreferencesRepository.resolveDarkTheme(ThemeMode.DARK, systemInDarkTheme = true))
    }

    @Test
    fun themeModeAndDynamicColor_persistAcrossReload() {
        ThemePreferencesRepository.setThemeMode(context, ThemeMode.DARK)
        ThemePreferencesRepository.setDynamicColor(context, true)

        // Reset in-memory cache only, then reload from SharedPreferences
        ThemePreferencesRepository.resetForTest(null)
        val reloaded = ThemePreferencesRepository.ensureLoaded(context)
        assertEquals(ThemeMode.DARK, reloaded.themeMode)
        assertTrue(reloaded.dynamicColor)
    }

    @Test
    fun darkModeAndFollowSystemHelpers_updateModePredictably() {
        ThemePreferencesRepository.setDarkModeEnabled(context, true)
        assertEquals(ThemeMode.DARK, ThemePreferencesRepository.preferencesFlow.value.themeMode)

        ThemePreferencesRepository.setDarkModeEnabled(context, false)
        assertEquals(ThemeMode.LIGHT, ThemePreferencesRepository.preferencesFlow.value.themeMode)

        ThemePreferencesRepository.setFollowSystem(context, followSystem = true, currentIsDark = false)
        assertEquals(ThemeMode.SYSTEM, ThemePreferencesRepository.preferencesFlow.value.themeMode)

        ThemePreferencesRepository.setFollowSystem(context, followSystem = false, currentIsDark = true)
        assertEquals(ThemeMode.DARK, ThemePreferencesRepository.preferencesFlow.value.themeMode)
    }

    @Test
    fun themeModeFromStorageKey_fallsBackToLightOnUnknown() {
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey(null))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("invalid"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.fromStorageKey("LIGHT"))
        assertEquals(ThemeMode.DARK, ThemeMode.fromStorageKey("dark"))
        assertEquals(ThemeMode.SYSTEM, ThemeMode.fromStorageKey("system"))
    }

    @Test
    fun resetToDefaults_restoresDefaultsAndPersists() {
        ThemePreferencesRepository.setThemeMode(context, ThemeMode.DARK)
        ThemePreferencesRepository.setDynamicColor(context, true)
        ThemePreferencesRepository.setHapticFeedbackEnabled(context, false)

        ThemePreferencesRepository.resetToDefaults(context)

        // Reload from SharedPreferences to verify persistence
        ThemePreferencesRepository.resetForTest(null)
        val reloaded = ThemePreferencesRepository.ensureLoaded(context)
        assertEquals(ThemeMode.LIGHT, reloaded.themeMode)
        assertFalse(reloaded.dynamicColor)
        assertTrue(reloaded.hapticFeedback)
    }
}
