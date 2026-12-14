package com.example.aerokit.ui.theme

import android.os.Build
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.ThemeMode
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors

@Composable
fun QuickThemeSwitcherButton(
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onBackground,
    testTag: String = "quick_theme_switcher_button"
) {
    val controller = LocalAeroThemeController.current
    var showDialog by remember { mutableStateOf(false) }

    val icon = when (controller.preferences.themeMode) {
        ThemeMode.SYSTEM -> AeroVectors.ThemeAuto
        ThemeMode.LIGHT -> AeroVectors.ThemeSun
        ThemeMode.DARK -> AeroVectors.ThemeMoon
    }

    AeroActionIcon(
        vector = icon,
        contentDescription = "Appearance & theme switcher",
        tint = tint,
        modifier = modifier.testTag(testTag),
        onClick = { showDialog = true }
    )

    if (showDialog) {
        QuickThemeSwitcherDialog(onDismissRequest = { showDialog = false })
    }
}

@Composable
fun QuickThemeSwitcherDialog(
    onDismissRequest: () -> Unit
) {
    val controller = LocalAeroThemeController.current
    val prefs = controller.preferences
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LiquidGlassDialog(onDismissRequest = onDismissRequest) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Appearance",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = activeThemeSummary(prefs.themeMode, controller.isDarkTheme),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                AeroActionIcon(
                    vector = AeroVectors.Close,
                    contentDescription = "Close theme switcher",
                    onClick = onDismissRequest
                )
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ThemeMode.entries) { mode ->
                    LiquidGlassChip(
                        label = mode.label,
                        selected = prefs.themeMode == mode,
                        onClick = { controller.onSetThemeMode(mode) },
                        modifier = Modifier.testTag("quick_theme_mode_${mode.storageKey}")
                    )
                }
            }

            ThemeToggleRow(
                title = "Dark Mode",
                subtitle = if (prefs.themeMode == ThemeMode.SYSTEM) {
                    "Currently ${if (controller.isDarkTheme) "dark" else "light"} via System"
                } else {
                    "Toggle dark glass directly"
                },
                checked = controller.isDarkTheme,
                testTag = "quick_dark_mode_switch",
                onCheckedChange = controller.onSetDarkModeEnabled
            )

            ThemeToggleRow(
                title = "Dynamic Color",
                subtitle = if (supportsDynamic) {
                    "Match Material You wallpaper palette"
                } else {
                    "Requires Android 12 or newer"
                },
                checked = prefs.dynamicColor && supportsDynamic,
                enabled = supportsDynamic,
                testTag = "quick_dynamic_color_switch",
                onCheckedChange = controller.onSetDynamicColor
            )

            Button(
                onClick = onDismissRequest,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp),
                shape = RoundedCornerShape(14.dp)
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
    val controller = LocalAeroThemeController.current
    val prefs = controller.preferences
    val supportsDynamic = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    LiquidGlassCard(
        modifier = modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(20.dp)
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
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = prefs.themeMode.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = activeThemeSummary(prefs.themeMode, controller.isDarkTheme),
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 10.dp, vertical = 5.dp)
                            .testTag("settings_theme_status_badge")
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(ThemeMode.entries) { mode ->
                    LiquidGlassChip(
                        label = mode.label,
                        selected = prefs.themeMode == mode,
                        onClick = { controller.onSetThemeMode(mode) },
                        modifier = Modifier.testTag("theme_mode_${mode.storageKey}")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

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
                subtitle = "Switch between light and dark glass",
                checked = controller.isDarkTheme,
                testTag = "settings_dark_mode_switch",
                onCheckedChange = controller.onSetDarkModeEnabled
            )

            ThemeToggleRow(
                title = "Material You Dynamic Color",
                subtitle = if (supportsDynamic) {
                    "Adapt accent and glass tint to your wallpaper"
                } else {
                    "Requires Android 12 or newer"
                },
                checked = prefs.dynamicColor && supportsDynamic,
                enabled = supportsDynamic,
                testTag = "settings_dynamic_color_switch",
                onCheckedChange = controller.onSetDynamicColor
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
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = enabled,
            modifier = Modifier.testTag(testTag)
        )
    }
}

private fun activeThemeSummary(mode: ThemeMode, isDarkTheme: Boolean): String =
    when (mode) {
        ThemeMode.SYSTEM -> "System · ${if (isDarkTheme) "Dark" else "Light"}"
        ThemeMode.LIGHT -> "Light"
        ThemeMode.DARK -> "Dark"
    }
