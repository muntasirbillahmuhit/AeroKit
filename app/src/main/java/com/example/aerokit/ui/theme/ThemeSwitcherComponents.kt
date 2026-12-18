package com.example.aerokit.ui.theme

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.ThemeMode
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors

@Composable
fun QuickThemeSwitcherButton(
    modifier: Modifier = Modifier,
    tint: Color = AeroThemeTokens.palette.textPrimary,
    testTag: String = "quick_theme_switcher_button"
) {
    val context = LocalContext.current
    val controller = LocalAeroThemeController.current
    var showDialog by remember { mutableStateOf(false) }

    val icon = when (controller.preferences.themeMode) {
        ThemeMode.SYSTEM -> AeroVectors.ThemeAuto
        ThemeMode.LIGHT -> AeroVectors.ThemeSun
        ThemeMode.DARK -> AeroVectors.ThemeMoon
    }

    IconButton(
        onClick = {
            AeroHaptics.click(context)
            showDialog = true
        },
        modifier = modifier
            .minimumInteractiveComponentSize()
            .testTag(testTag)
    ) {
        Box(
            modifier = Modifier
                .size(36.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AeroThemeTokens.palette.surface)
                .border(1.dp, AeroThemeTokens.palette.divider, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Appearance & theme switcher",
                tint = tint,
                modifier = Modifier.size(18.dp)
            )
        }
    }

    if (showDialog) {
        QuickThemeSwitcherDialog(onDismissRequest = { showDialog = false })
    }
}

@Composable
fun QuickThemeSwitcherDialog(
    onDismissRequest: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val controller = LocalAeroThemeController.current
    val prefs = controller.preferences
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    AeroDialog(onDismissRequest = onDismissRequest) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = activeThemeSummary(prefs.themeMode, controller.isDarkTheme),
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                }
                AeroActionIcon(
                    vector = AeroVectors.Close,
                    contentDescription = "Close theme switcher",
                    tint = palette.textPrimary,
                    onClick = onDismissRequest
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ThemeMode.entries) { mode ->
                    AeroChip(
                        label = mode.label,
                        selected = prefs.themeMode == mode,
                        onClick = { controller.onSetThemeMode(mode) },
                        modifier = Modifier.testTag("quick_theme_mode_${mode.storageKey}")
                    )
                }
            }

            AeroDivider()

            ThemeToggleRow(
                title = "Dark Mode",
                subtitle = if (prefs.themeMode == ThemeMode.SYSTEM) {
                    "Currently ${if (controller.isDarkTheme) "Dark" else "Light"} via System"
                } else {
                    "High-contrast industrial dark surface"
                },
                checked = controller.isDarkTheme,
                testTag = "quick_dark_mode_switch",
                onCheckedChange = controller.onSetDarkModeEnabled
            )

            ThemeToggleRow(
                title = "Dynamic Color",
                subtitle = if (supportsDynamic) {
                    "Match Material You wallpaper accents"
                } else {
                    "Requires Android 12 or newer"
                },
                checked = prefs.dynamicColor && supportsDynamic,
                enabled = supportsDynamic,
                testTag = "quick_dynamic_color_switch",
                onCheckedChange = controller.onSetDynamicColor
            )

            AeroPrimaryButton(
                onClick = onDismissRequest,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Done")
            }
        }
    }
}

@Composable
fun AeroThemeSwitcherCard(
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val controller = LocalAeroThemeController.current
    val prefs = controller.preferences
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    AeroCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Appearance & Theme",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = prefs.themeMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                        .padding(horizontal = 10.dp, vertical = 5.dp)
                ) {
                    Text(
                        text = activeThemeSummary(prefs.themeMode, controller.isDarkTheme),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.accent,
                        modifier = Modifier.testTag("settings_theme_status_badge")
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ThemeMode.entries) { mode ->
                    AeroChip(
                        label = mode.label,
                        selected = prefs.themeMode == mode,
                        onClick = { controller.onSetThemeMode(mode) },
                        modifier = Modifier.testTag("theme_mode_${mode.storageKey}")
                    )
                }
            }

            AeroDivider()

            ThemeToggleRow(
                title = "Follow System Theme",
                subtitle = if (controller.isSystemDark) {
                    "System is currently Dark"
                } else {
                    "System is currently Light"
                },
                checked = prefs.themeMode == ThemeMode.SYSTEM,
                testTag = "settings_follow_system_switch",
                onCheckedChange = controller.onSetFollowSystem
            )

            ThemeToggleRow(
                title = "Dark Mode",
                subtitle = "Switch between light and dark monochrome surfaces",
                checked = controller.isDarkTheme,
                testTag = "settings_dark_mode_switch",
                onCheckedChange = controller.onSetDarkModeEnabled
            )

            ThemeToggleRow(
                title = "Material You Dynamic Color",
                subtitle = if (supportsDynamic) {
                    "Blend wallpaper accent colors while preserving contrast"
                } else {
                    "Requires Android 12 or newer"
                },
                checked = prefs.dynamicColor && supportsDynamic,
                enabled = supportsDynamic,
                testTag = "settings_dynamic_color_switch",
                onCheckedChange = controller.onSetDynamicColor
            )

            ThemeToggleRow(
                title = "Tactile Haptic Clicks",
                subtitle = "Subtle synchronized physical clicks on buttons, switches, and sliders",
                checked = prefs.hapticFeedback,
                testTag = "settings_haptic_feedback_switch",
                onCheckedChange = { next ->
                    controller.onSetHapticFeedbackEnabled(next)
                    if (next) {
                        AeroHaptics.click(context)
                    }
                }
            )
        }
    }
}

@Composable
private fun ThemeToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    testTag: String,
    enabled: Boolean = true,
    onCheckedChange: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                color = if (enabled) palette.textPrimary else palette.textSecondary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { next ->
                AeroHaptics.tick(context)
                onCheckedChange(next)
            },
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceSecondary,
                uncheckedBorderColor = palette.divider
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun activeThemeSummary(mode: ThemeMode, isDarkTheme: Boolean): String =
    when (mode) {
        ThemeMode.SYSTEM -> "SYS · ${if (isDarkTheme) "DARK" else "LIGHT"}"
        ThemeMode.LIGHT -> "LIGHT"
        ThemeMode.DARK -> "DARK"
    }
