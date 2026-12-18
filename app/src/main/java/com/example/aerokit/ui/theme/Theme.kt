package com.example.aerokit.ui.theme

import android.animation.ValueAnimator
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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.example.aerokit.data.ThemeMode
import com.example.aerokit.data.ThemePreferences
import com.example.aerokit.data.ThemePreferencesRepository

private val LightColorScheme = lightColorScheme(
    primary = AeroLightTextPrimary,
    onPrimary = Color.White,
    primaryContainer = AeroLightSurfaceSecondary,
    onPrimaryContainer = AeroLightTextPrimary,
    secondary = AeroLightAccent,
    onSecondary = Color.White,
    secondaryContainer = AeroLightSurfaceSecondary,
    onSecondaryContainer = AeroLightTextPrimary,
    tertiary = AeroLightTextSecondary,
    onTertiary = Color.White,
    tertiaryContainer = AeroLightSurfaceSecondary,
    onTertiaryContainer = AeroLightTextPrimary,
    background = AeroLightBackground,
    onBackground = AeroLightTextPrimary,
    surface = AeroLightSurface,
    onSurface = AeroLightTextPrimary,
    surfaceVariant = AeroLightSurfaceSecondary,
    onSurfaceVariant = AeroLightTextSecondary,
    outline = AeroLightDivider,
    outlineVariant = AeroLightDivider,
    error = AeroLightAccent,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = AeroDarkTextPrimary,
    onPrimary = Color(0xFF101010),
    primaryContainer = AeroDarkSurfaceSecondary,
    onPrimaryContainer = AeroDarkTextPrimary,
    secondary = AeroDarkAccent,
    onSecondary = Color.White,
    secondaryContainer = AeroDarkSurfaceSecondary,
    onSecondaryContainer = AeroDarkTextPrimary,
    tertiary = AeroDarkTextSecondary,
    onTertiary = Color(0xFF101010),
    tertiaryContainer = AeroDarkSurfaceSecondary,
    onTertiaryContainer = AeroDarkTextPrimary,
    background = AeroDarkBackground,
    onBackground = AeroDarkTextPrimary,
    surface = AeroDarkSurface,
    onSurface = AeroDarkTextPrimary,
    surfaceVariant = AeroDarkSurfaceSecondary,
    onSurfaceVariant = AeroDarkTextSecondary,
    outline = AeroDarkDivider,
    outlineVariant = AeroDarkDivider,
    error = AeroDarkAccent,
    onError = Color.White
)

@Immutable
data class AeroThemeController(
    val preferences: ThemePreferences = ThemePreferences(),
    val isDarkTheme: Boolean = false,
    val isSystemDark: Boolean = false,
    val onSetThemeMode: (ThemeMode) -> Unit = {},
    val onSetDarkModeEnabled: (Boolean) -> Unit = {},
    val onSetFollowSystem: (Boolean) -> Unit = {},
    val onSetDynamicColor: (Boolean) -> Unit = {},
    val onSetHapticFeedbackEnabled: (Boolean) -> Unit = {}
)

val LocalAeroDarkTheme = compositionLocalOf { false }
val LocalAeroDynamicColor = compositionLocalOf { false }
val LocalAeroPalette = compositionLocalOf { LightAeroPalette }
val LocalAeroReducedMotion = compositionLocalOf { false }
val LocalAeroThemeController = compositionLocalOf { AeroThemeController() }

object AeroThemeTokens {
    val palette: AeroPalette
        @Composable get() = LocalAeroPalette.current
}

@Composable
fun AeroKitTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    themeController: AeroThemeController? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    val palette = if (darkTheme) DarkAeroPalette else LightAeroPalette

    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val base = if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            base.copy(
                background = palette.background,
                surface = palette.surface,
                surfaceVariant = palette.surfaceSecondary,
                onBackground = palette.textPrimary,
                onSurface = palette.textPrimary,
                onSurfaceVariant = palette.textSecondary,
                outline = palette.divider,
                outlineVariant = palette.divider
            )
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val reducedMotion = remember {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                !ValueAnimator.areAnimatorsEnabled()
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    val resolvedController = themeController ?: remember(darkTheme, dynamicColor, systemDark) {
        AeroThemeController(
            preferences = ThemePreferences(
                themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
                dynamicColor = dynamicColor
            ),
            isDarkTheme = darkTheme,
            isSystemDark = systemDark
        )
    }

    CompositionLocalProvider(
        LocalAeroDarkTheme provides darkTheme,
        LocalAeroDynamicColor provides dynamicColor,
        LocalAeroPalette provides palette,
        LocalAeroReducedMotion provides reducedMotion,
        LocalAeroThemeController provides resolvedController
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AeroTypography,
            shapes = AeroShapes,
            content = content
        )
    }
}

@Composable
fun AeroTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    themeMode: ThemeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
    onThemeModeChange: (ThemeMode) -> Unit = {},
    onDynamicColorChange: (Boolean) -> Unit = {},
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedDark = ThemePreferencesRepository.resolveDarkTheme(themeMode, systemDark)
    val controller = remember(themeMode, resolvedDark, dynamicColor, systemDark, onThemeModeChange, onDynamicColorChange) {
        AeroThemeController(
            preferences = ThemePreferences(themeMode = themeMode, dynamicColor = dynamicColor),
            isDarkTheme = resolvedDark,
            isSystemDark = systemDark,
            onSetThemeMode = onThemeModeChange,
            onSetDarkModeEnabled = { enabled ->
                onThemeModeChange(if (enabled) ThemeMode.DARK else ThemeMode.LIGHT)
            },
            onSetFollowSystem = { follow ->
                onThemeModeChange(
                    when {
                        follow -> ThemeMode.SYSTEM
                        resolvedDark -> ThemeMode.DARK
                        else -> ThemeMode.LIGHT
                    }
                )
            },
            onSetDynamicColor = onDynamicColorChange
        )
    }
    AeroKitTheme(
        darkTheme = resolvedDark,
        dynamicColor = dynamicColor,
        themeController = controller,
        content = content
    )
}
