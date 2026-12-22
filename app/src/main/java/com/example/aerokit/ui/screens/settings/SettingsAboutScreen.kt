package com.example.aerokit.ui.screens.settings

import android.content.pm.PackageManager
import android.os.Build
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

private enum class AboutDialogType {
    WHATS_NEW,
    PRIVACY,
    LICENSES
}

private val OPEN_SOURCE_LIBRARIES = listOf(
    "Kotlin & kotlinx.serialization" to "Apache License 2.0",
    "AndroidX Compose & Material 3" to "Apache License 2.0",
    "AndroidX Navigation & Lifecycle" to "Apache License 2.0",
    "AndroidX Room, WorkManager & Glance" to "Apache License 2.0",
    "AndroidX CameraX" to "Apache License 2.0",
    "Retrofit & Gson" to "Apache License 2.0",
    "ZXing Core" to "Apache License 2.0",
    "Material Components for Android" to "Apache License 2.0"
)

@Composable
fun SettingsAboutScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var activeDialog by remember { mutableStateOf<AboutDialogType?>(null) }

    val appVersion = remember(context) {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    context.packageName,
                    PackageManager.PackageInfoFlags.of(0)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(context.packageName, 0)
            }
            info.versionName ?: "1.0.0"
        }.getOrDefault("1.0.0")
    }

    when (activeDialog) {
        AboutDialogType.WHATS_NEW -> {
            SettingsInfoDialog(
                title = "What's New",
                onDismiss = { activeDialog = null }
            ) {
                Text(
                    text = "Version $appVersion",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = palette.accent
                )
                Text(
                    text = "• Redesigned Settings into a compact, category-based layout.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "• Direct native Android permission requests on first tool use.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "• Improved WebView teardown and background file export reliability.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
            }
        }

        AboutDialogType.PRIVACY -> {
            SettingsInfoDialog(
                title = "Privacy Policy",
                onDismiss = { activeDialog = null }
            ) {
                Text(
                    text = "AeroKit is built offline-first. Your favorites, history, notes, timer state, and preferences are stored locally on your device.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textPrimary
                )
                Text(
                    text = "Permissions such as Camera, Microphone, and Location are requested only when you use a feature that requires them.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                Text(
                    text = "Network tools (Speed Test, Weather, IP Info, DNS Lookup, and Currency) connect only when invoked.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
            }
        }

        AboutDialogType.LICENSES -> {
            SettingsInfoDialog(
                title = "Open Source Licenses",
                onDismiss = { activeDialog = null }
            ) {
                OPEN_SOURCE_LIBRARIES.forEach { (name, license) ->
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = palette.textPrimary
                    )
                    Text(
                        text = license,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                }
            }
        }

        null -> Unit
    }

    SettingsCategoryScaffold(
        title = "About",
        onBackClick = onBackClick
    ) {
        item(key = "about_version") {
            SettingsNavRow(
                title = "App Version",
                icon = AeroVectors.DeviceInfo,
                value = appVersion,
                showChevron = false,
                testTag = "settings_about_version"
            )
            SettingsListDivider()
        }

        item(key = "about_whats_new") {
            SettingsNavRow(
                title = "What's New",
                icon = AeroVectors.Info,
                testTag = "settings_about_whats_new",
                onClick = { activeDialog = AboutDialogType.WHATS_NEW }
            )
            SettingsListDivider()
        }

        item(key = "about_privacy") {
            SettingsNavRow(
                title = "Privacy Policy",
                icon = AeroVectors.Shield,
                testTag = "settings_about_privacy",
                onClick = { activeDialog = AboutDialogType.PRIVACY }
            )
            SettingsListDivider()
        }

        item(key = "about_licenses") {
            SettingsNavRow(
                title = "Open Source Licenses",
                icon = AeroVectors.DeveloperTools,
                testTag = "settings_about_licenses",
                onClick = { activeDialog = AboutDialogType.LICENSES }
            )
            SettingsListDivider()
        }

        item(key = "about_utilities") {
            SettingsNavRow(
                title = "Utilities Included",
                icon = AeroVectors.Toolbox,
                value = "${ToolRegistry.tools.size} tools · ${ToolRegistry.categories.size} categories",
                showChevron = false,
                testTag = "settings_about_utilities"
            )
            SettingsListDivider(fullWidth = true)
        }
    }
}
