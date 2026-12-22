package com.example.aerokit.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen

@Composable
fun SettingsToolsScreen(
    onBackClick: () -> Unit,
    onOpenRoute: (String) -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(context) {
        PrecisionTimerEngine.ensureLoaded(context)
        FavoritesRepository.ensureLoaded(context)
    }

    val countdownState by PrecisionTimerEngine.countdownState.collectAsStateWithLifecycle()
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()

    SettingsCategoryScaffold(
        title = "Tools",
        onBackClick = onBackClick
    ) {
        item(key = "tools_timer_section") {
            SettingsSectionLabel(title = "Countdown Timer")
        }

        item(key = "tools_timer_sound") {
            SettingsSwitchRow(
                title = "Alarm Sound",
                icon = AeroVectors.SoundMeter,
                checked = countdownState.playSound,
                testTag = "settings_timer_sound_switch",
                onCheckedChange = {
                    PrecisionTimerEngine.updateAlarmPreferences(playSound = it, context = context)
                }
            )
            SettingsListDivider()
        }

        item(key = "tools_timer_vibration") {
            SettingsSwitchRow(
                title = "Alarm Vibration",
                icon = AeroVectors.HapticTester,
                checked = countdownState.vibrate,
                testTag = "settings_timer_vibration_switch",
                onCheckedChange = {
                    PrecisionTimerEngine.updateAlarmPreferences(vibrate = it, context = context)
                }
            )
            SettingsListDivider(fullWidth = true)
        }

        item(key = "tools_shortcuts_section") {
            SettingsSectionLabel(title = "Tool Shortcuts")
        }

        item(key = "tools_open_timer") {
            SettingsNavRow(
                title = "Countdown Timer",
                icon = AeroVectors.Timer,
                testTag = "settings_open_countdown_timer",
                onClick = { onOpenRoute(Screen.CountdownTimer.route) }
            )
            SettingsListDivider()
        }

        item(key = "tools_open_speed_test") {
            SettingsNavRow(
                title = "Speed Test",
                icon = AeroVectors.SpeedTest,
                testTag = "settings_open_speed_test",
                onClick = { onOpenRoute(Screen.SpeedTest.route) }
            )
            SettingsListDivider()
        }

        item(key = "tools_open_favorites") {
            SettingsNavRow(
                title = "Pinned Tools",
                icon = AeroVectors.FavoritesOutlined,
                value = favoriteIds.size.toString(),
                testTag = "settings_open_pinned_tools",
                onClick = { onOpenRoute(Screen.Favorites.route) }
            )
            SettingsListDivider(fullWidth = true)
        }
    }
}
