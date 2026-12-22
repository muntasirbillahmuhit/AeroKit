package com.example.aerokit.ui.screens.settings

import android.os.Build
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.ThemeMode
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroThemeController

@Composable
fun SettingsAppearanceScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val controller = LocalAeroThemeController.current
    val prefs = controller.preferences
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    var showThemeDialog by remember { mutableStateOf(false) }

    val themeIcon = when (prefs.themeMode) {
        ThemeMode.SYSTEM -> AeroVectors.ThemeAuto
        ThemeMode.LIGHT -> AeroVectors.ThemeSun
        ThemeMode.DARK -> AeroVectors.ThemeMoon
    }

    if (showThemeDialog) {
        AeroDialog(onDismissRequest = { showThemeDialog = false }) {
            Text(
                text = "Theme",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Column(modifier = Modifier.fillMaxWidth()) {
                ThemeMode.entries.forEach { mode ->
                    val selected = prefs.themeMode == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clickable {
                                AeroHaptics.tick(context)
                                controller.onSetThemeMode(mode)
                                showThemeDialog = false
                            }
                            .testTag("settings_theme_option_${mode.storageKey}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = selected,
                            onClick = {
                                AeroHaptics.tick(context)
                                controller.onSetThemeMode(mode)
                                showThemeDialog = false
                            },
                            colors = RadioButtonDefaults.colors(
                                selectedColor = palette.accent,
                                unselectedColor = palette.textSecondary
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.bodyLarge,
                            color = palette.textPrimary
                        )
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            AeroSecondaryButton(
                onClick = { showThemeDialog = false },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Cancel")
            }
        }
    }

    SettingsCategoryScaffold(
        title = "Appearance",
        onBackClick = onBackClick
    ) {
        item(key = "appearance_theme") {
            SettingsNavRow(
                title = "Theme",
                icon = themeIcon,
                value = prefs.themeMode.label,
                testTag = "settings_theme_picker",
                onClick = { showThemeDialog = true }
            )
            SettingsListDivider()
        }

        item(key = "appearance_follow_system") {
            SettingsSwitchRow(
                title = "Follow System Theme",
                icon = AeroVectors.ThemeAuto,
                checked = prefs.themeMode == ThemeMode.SYSTEM,
                testTag = "settings_follow_system_switch",
                onCheckedChange = controller.onSetFollowSystem
            )
            SettingsListDivider()
        }

        item(key = "appearance_dark_mode") {
            SettingsSwitchRow(
                title = "Dark Mode",
                icon = AeroVectors.ThemeMoon,
                checked = controller.isDarkTheme,
                testTag = "settings_dark_mode_switch",
                onCheckedChange = controller.onSetDarkModeEnabled
            )
            SettingsListDivider()
        }

        item(key = "appearance_dynamic_color") {
            SettingsSwitchRow(
                title = "Dynamic Color",
                icon = AeroVectors.ColorPicker,
                description = if (supportsDynamic) null else "Requires Android 12 or newer",
                checked = prefs.dynamicColor && supportsDynamic,
                enabled = supportsDynamic,
                testTag = "settings_dynamic_color_switch",
                onCheckedChange = controller.onSetDynamicColor
            )
            SettingsListDivider(fullWidth = true)
        }
    }
}
