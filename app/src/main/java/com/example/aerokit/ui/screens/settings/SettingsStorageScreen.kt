package com.example.aerokit.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun SettingsStorageScreen(
    onBackClick: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val context = LocalContext.current

    var cacheSizeLabel by remember { mutableStateOf<String?>(null) }
    var appStorageLabel by remember { mutableStateOf<String?>(null) }
    var showClearFavoritesDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }
    var showResetPreferencesDialog by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
        RecentToolsRepository.ensureLoaded(context)
        SpeedTestHistoryRepository.ensureLoaded(context)
        val snapshot = withContext(Dispatchers.IO) {
            StorageRepository.loadAppStorageSnapshot(context.applicationContext)
        }
        cacheSizeLabel = StorageRepository.formatBytes(snapshot.cacheBytes)
        appStorageLabel = StorageRepository.formatBytes(snapshot.appInternalBytes)
    }

    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val recentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()
    val speedRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()

    if (showClearFavoritesDialog) {
        SettingsConfirmationDialog(
            title = "Clear Pinned Favorites?",
            message = "This removes all ${favoriteIds.size} pinned favorite tools from local preferences.",
            confirmLabel = "Clear",
            onDismiss = { showClearFavoritesDialog = false },
            onConfirm = {
                showClearFavoritesDialog = false
                FavoritesRepository.clearAll(context)
            }
        )
    }

    if (showClearHistoryDialog) {
        SettingsConfirmationDialog(
            title = "Clear Activity History?",
            message = "This clears ${recentEntries.size} recent tool logs and ${speedRecords.size} speed test records.",
            confirmLabel = "Clear",
            onDismiss = { showClearHistoryDialog = false },
            onConfirm = {
                showClearHistoryDialog = false
                RecentToolsRepository.clearHistory(context)
                SpeedTestHistoryRepository.clearHistory(context)
            }
        )
    }

    if (showResetPreferencesDialog) {
        SettingsConfirmationDialog(
            title = "Reset Preferences?",
            message = "Resets theme, dynamic color, and haptic feedback to defaults. Saved favorites and tool data will be kept.",
            confirmLabel = "Reset",
            onDismiss = { showResetPreferencesDialog = false },
            onConfirm = {
                showResetPreferencesDialog = false
                ThemePreferencesRepository.resetToDefaults(context)
            }
        )
    }

    SettingsCategoryScaffold(
        title = "Storage & Data",
        onBackClick = onBackClick
    ) {
        item(key = "storage_section") {
            SettingsSectionLabel(title = "Storage")
        }

        item(key = "storage_clear_cache") {
            SettingsNavRow(
                title = "Clear Cache",
                icon = AeroVectors.ClearCache,
                value = cacheSizeLabel,
                testTag = "settings_clear_cache_row",
                onClick = { onOpenRoute(Screen.ClearCache.route) }
            )
            SettingsListDivider()
        }

        item(key = "storage_information") {
            SettingsNavRow(
                title = "Storage Information",
                icon = AeroVectors.StorageAnalyzer,
                value = appStorageLabel,
                testTag = "settings_storage_info_row",
                onClick = { onOpenRoute(Screen.StorageAnalyzer.route) }
            )
            SettingsListDivider(fullWidth = true)
        }

        item(key = "data_section") {
            SettingsSectionLabel(title = "Data")
        }

        item(key = "storage_activity_history") {
            SettingsNavRow(
                title = "Activity History",
                icon = AeroVectors.History,
                value = (recentEntries.size + speedRecords.size).toString(),
                testTag = "settings_open_history",
                onClick = onOpenHistory
            )
            SettingsListDivider()
        }

        item(key = "storage_clear_favorites") {
            SettingsNavRow(
                title = "Clear Pinned Favorites",
                icon = AeroVectors.FavoritesOutlined,
                value = favoriteIds.size.toString(),
                showChevron = false,
                enabled = favoriteIds.isNotEmpty(),
                testTag = "settings_clear_favorites_button",
                onClick = { showClearFavoritesDialog = true }
            )
            SettingsListDivider()
        }

        item(key = "storage_clear_history") {
            SettingsNavRow(
                title = "Clear History Data",
                icon = AeroVectors.Delete,
                value = "${recentEntries.size} · ${speedRecords.size}",
                showChevron = false,
                enabled = recentEntries.isNotEmpty() || speedRecords.isNotEmpty(),
                testTag = "settings_clear_history_button",
                onClick = { showClearHistoryDialog = true }
            )
            SettingsListDivider(fullWidth = true)
        }

        item(key = "preferences_section") {
            SettingsSectionLabel(title = "Preferences")
        }

        item(key = "storage_reset_preferences") {
            SettingsNavRow(
                title = "Reset Preferences",
                icon = AeroVectors.Refresh,
                showChevron = false,
                destructive = true,
                testTag = "settings_reset_preferences_button",
                onClick = { showResetPreferencesDialog = true }
            )
            SettingsListDivider(fullWidth = true)
        }
    }
}
