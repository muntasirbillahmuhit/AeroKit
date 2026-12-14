package com.example.aerokit.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

// Light Theme Tokens (Monochrome Industrial Minimalism)
val AeroLightBackground = Color(0xFFF5F5F3)
val AeroLightSurface = Color(0xFFFFFFFF)
val AeroLightSurfaceSecondary = Color(0xFFEBEBE8)
val AeroLightTextPrimary = Color(0xFF111111)
val AeroLightTextSecondary = Color(0xFF777777)
val AeroLightDivider = Color(0xFFDADADA)
val AeroLightAccent = Color(0xFFE53935)

// Dark Theme Tokens (Monochrome Industrial Minimalism)
val AeroDarkBackground = Color(0xFF101010)
val AeroDarkSurface = Color(0xFF191919)
val AeroDarkSurfaceSecondary = Color(0xFF242424)
val AeroDarkTextPrimary = Color(0xFFFFFFFF)
val AeroDarkTextSecondary = Color(0xFF999999)
val AeroDarkDivider = Color(0xFF333333)
val AeroDarkAccent = Color(0xFFFF453A)

// Functional instrument semantics (kept disciplined & high-contrast)
val AeroInstrumentGreenLight = Color(0xFF15803D)
val AeroInstrumentGreenDark = Color(0xFF22C55E)
val AeroInstrumentAmberLight = Color(0xFFB45309)
val AeroInstrumentAmberDark = Color(0xFFF59E0B)

// Legacy aliases retained solely for compatibility with existing AppWidget color references
val AeroCyan = AeroDarkAccent
val AeroBlue = AeroLightTextPrimary
val AeroIndigo = AeroLightTextSecondary

@Immutable
data class AeroPalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceSecondary: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val divider: Color,
    val accent: Color,
    val onAccent: Color,
    val instrumentOk: Color,
    val instrumentWarn: Color
)

val LightAeroPalette = AeroPalette(
    isDark = false,
    background = AeroLightBackground,
    surface = AeroLightSurface,
    surfaceSecondary = AeroLightSurfaceSecondary,
    textPrimary = AeroLightTextPrimary,
    textSecondary = AeroLightTextSecondary,
    divider = AeroLightDivider,
    accent = AeroLightAccent,
    onAccent = Color.White,
    instrumentOk = AeroInstrumentGreenLight,
    instrumentWarn = AeroInstrumentAmberLight
)

val DarkAeroPalette = AeroPalette(
    isDark = true,
    background = AeroDarkBackground,
    surface = AeroDarkSurface,
    surfaceSecondary = AeroDarkSurfaceSecondary,
    textPrimary = AeroDarkTextPrimary,
    textSecondary = AeroDarkTextSecondary,
    divider = AeroDarkDivider,
    accent = AeroDarkAccent,
    onAccent = Color.White,
    instrumentOk = AeroInstrumentGreenDark,
    instrumentWarn = AeroInstrumentAmberDark
)
