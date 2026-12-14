package com.example.aerokit.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.aerokit.data.ThemeMode
import com.example.aerokit.data.ThemePreferences

data class AeroThemeController(
    val preferences: ThemePreferences = ThemePreferences(),
    val isDarkTheme: Boolean = false,
    val isSystemDark: Boolean = false,
    val onSetThemeMode: (ThemeMode) -> Unit = {},
    val onSetDarkModeEnabled: (Boolean) -> Unit = {},
    val onSetFollowSystem: (Boolean) -> Unit = {},
    val onSetDynamicColor: (Boolean) -> Unit = {}
)

val LocalAeroDarkTheme = compositionLocalOf { false }
val LocalAeroDynamicColor = compositionLocalOf { false }
val LocalAeroThemeController = compositionLocalOf { AeroThemeController() }

private val DarkColorScheme = darkColorScheme(
    primary = AzurePrimaryDark,
    onPrimary = Color(0xFF07152B),
    primaryContainer = Color(0xFF1A355B),
    onPrimaryContainer = Color(0xFFD6E6FF),
    secondary = IndigoAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFF1F2B47),
    onSecondaryContainer = Color(0xFFDCE5FA),
    tertiary = TealAccent,
    background = DarkBg,
    onBackground = TextLight,
    surface = DarkSurface,
    onSurface = TextLight,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = MutedLight,
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF2B374C)
)

private val LightColorScheme = lightColorScheme(
    primary = AzurePrimary,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEBFF),
    onPrimaryContainer = Color(0xFF0A2E6B),
    secondary = IndigoAccent,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE6ECFA),
    onSecondaryContainer = Color(0xFF1E2B4D),
    tertiary = TealAccent,
    background = LightBg,
    onBackground = TextDark,
    surface = LightSurface,
    onSurface = TextDark,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = MutedDark,
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFCBD5E1)
)

@Composable
fun AeroKitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    themeController: AeroThemeController = AeroThemeController(isDarkTheme = darkTheme),
    content: @Composable () -> Unit
) {
    val supportsDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        supportsDynamic -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.statusBarColor = Color.Transparent.toArgb()
            window.navigationBarColor = Color.Transparent.toArgb()
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !darkTheme
            controller.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(
        LocalAeroDarkTheme provides darkTheme,
        LocalAeroDynamicColor provides supportsDynamic,
        LocalAeroThemeController provides themeController
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
