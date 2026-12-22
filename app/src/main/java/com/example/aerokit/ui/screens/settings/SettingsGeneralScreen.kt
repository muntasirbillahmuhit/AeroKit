package com.example.aerokit.ui.screens.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import com.example.aerokit.permissions.SmartPermissionManager
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import com.example.aerokit.ui.theme.LocalAeroThemeController

@Composable
fun SettingsGeneralScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val controller = LocalAeroThemeController.current
    val prefs = controller.preferences
    val reducedMotion = LocalAeroReducedMotion.current

    SettingsCategoryScaffold(
        title = "General",
        onBackClick = onBackClick
    ) {
        item(key = "general_haptics") {
            SettingsSwitchRow(
                title = "Haptic Feedback",
                icon = AeroVectors.HapticTester,
                checked = prefs.hapticFeedback,
                testTag = "settings_haptic_feedback_switch",
                onCheckedChange = { next ->
                    controller.onSetHapticFeedbackEnabled(next)
                    if (next) {
                        AeroHaptics.click(context)
                    }
                }
            )
            SettingsListDivider()
        }

        item(key = "general_reduced_motion") {
            SettingsNavRow(
                title = "Reduced Motion",
                icon = AeroVectors.Refresh,
                value = if (reducedMotion) "On" else "Off",
                description = "Follows Android animator settings",
                showChevron = false,
                testTag = "settings_reduced_motion_row"
            )
            SettingsListDivider()
        }

        item(key = "general_system_settings") {
            SettingsNavRow(
                title = "System App Settings",
                icon = AeroVectors.SettingsOutlined,
                testTag = "settings_system_app_info",
                onClick = { SmartPermissionManager.openAppSettings(context) }
            )
            SettingsListDivider(fullWidth = true)
        }
    }
}
