package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.ThemeMode

@Immutable
data class AeroExtraColors(
    val bg: Color,
    val surface: Color,
    val surface2: Color,
    val ink: Color,
    val muted: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val ok: Color,
    val warn: Color,
    val isDark: Boolean,
)

private val LightExtra = AeroExtraColors(
    bg = AeroLightBg,
    surface = AeroLightSurface,
    surface2 = AeroLightSurface2,
    ink = AeroLightInk,
    muted = AeroLightMuted,
    divider = AeroLightDivider,
    accent = AeroLightAccent,
    onAccent = AeroLightOnAccent,
    ok = AeroLightOk,
    warn = AeroLightWarn,
    isDark = false,
)

private val DarkExtra = AeroExtraColors(
    bg = AeroDarkBg,
    surface = AeroDarkSurface,
    surface2 = AeroDarkSurface2,
    ink = AeroDarkInk,
    muted = AeroDarkMuted,
    divider = AeroDarkDivider,
    accent = AeroDarkAccent,
    onAccent = AeroDarkOnAccent,
    ok = AeroDarkOk,
    warn = AeroDarkWarn,
    isDark = true,
)

val LocalAeroColors = staticCompositionLocalOf { LightExtra }
val LocalReducedMotion = staticCompositionLocalOf { false }

private val LightColorScheme = lightColorScheme(
    primary = AeroLightAccent,
    onPrimary = AeroLightOnAccent,
    secondary = AeroLightInk,
    onSecondary = AeroLightBg,
    background = AeroLightBg,
    onBackground = AeroLightInk,
    surface = AeroLightSurface,
    onSurface = AeroLightInk,
    surfaceVariant = AeroLightSurface2,
    onSurfaceVariant = AeroLightMuted,
    outline = AeroLightDivider,
    outlineVariant = AeroLightDivider,
    error = AeroLightAccent,
    onError = AeroLightOnAccent,
)

private val DarkColorScheme = darkColorScheme(
    primary = AeroDarkAccent,
    onPrimary = AeroDarkOnAccent,
    secondary = AeroDarkInk,
    onSecondary = AeroDarkBg,
    background = AeroDarkBg,
    onBackground = AeroDarkInk,
    surface = AeroDarkSurface,
    onSurface = AeroDarkInk,
    surfaceVariant = AeroDarkSurface2,
    onSurfaceVariant = AeroDarkMuted,
    outline = AeroDarkDivider,
    outlineVariant = AeroDarkDivider,
    error = AeroDarkAccent,
    onError = AeroDarkOnAccent,
)

private val AeroShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(12.dp),
    large = RoundedCornerShape(16.dp),
    extraLarge = RoundedCornerShape(20.dp),
)

object AeroTheme {
    val colors: AeroExtraColors
        @Composable get() = LocalAeroColors.current
    val reducedMotion: Boolean
        @Composable get() = LocalReducedMotion.current
}

@Composable
fun AeroKitTheme(
    themeMode: ThemeMode = ThemeMode.LIGHT,
    reducedMotion: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemDark
    }
    val extra = if (useDark) DarkExtra else LightExtra
    val scheme = if (useDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(
        LocalAeroColors provides extra,
        LocalReducedMotion provides reducedMotion,
    ) {
        MaterialTheme(
            colorScheme = scheme,
            typography = AeroTypography,
            shapes = AeroShapes,
            content = content,
        )
    }
}
