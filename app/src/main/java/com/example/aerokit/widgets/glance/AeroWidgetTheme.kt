package com.example.aerokit.widgets.glance

import androidx.compose.ui.graphics.Color
import androidx.glance.color.ColorProvider

/**
 * Nothing OS-inspired monochrome theme tokens for AeroKit Glance widgets.
 * Automatically adapts between Light and Dark appearances using Glance ColorProvider.
 */
object AeroWidgetTheme {
    // Backgrounds
    val Background = ColorProvider(
        day = Color(0xFFF4F4F2),
        night = Color(0xFF101012)
    )

    val Surface = ColorProvider(
        day = Color(0xFFEBEBE8),
        night = Color(0xFF19191C)
    )

    val SurfaceElevated = ColorProvider(
        day = Color(0xFFFFFFFF),
        night = Color(0xFF222226)
    )

    // Borders & Dividers
    val Border = ColorProvider(
        day = Color(0xFFD6D6D2),
        night = Color(0xFF2C2C32)
    )

    val Divider = ColorProvider(
        day = Color(0xFFE0E0DC),
        night = Color(0xFF26262B)
    )

    // Typography & Content
    val TextPrimary = ColorProvider(
        day = Color(0xFF121214),
        night = Color(0xFFFFFFFF)
    )

    val TextSecondary = ColorProvider(
        day = Color(0xFF707074),
        night = Color(0xFF8E8E95)
    )

    val TextTertiary = ColorProvider(
        day = Color(0xFF9E9EA2),
        night = Color(0xFF5E5E65)
    )

    // Accent: Nothing OS signature red accent used sparingly
    val AccentRed = ColorProvider(
        day = Color(0xFFD32F2F),
        night = Color(0xFFFF453A)
    )

    val AccentRedSubtle = ColorProvider(
        day = Color(0xFFFFEBEE),
        night = Color(0xFF2E1517)
    )

    // Status: Pure White/Black indicators
    val StatusActive = ColorProvider(
        day = Color(0xFF111111),
        night = Color(0xFFFFFFFF)
    )

    val StatusInactive = ColorProvider(
        day = Color(0xFFA0A0A5),
        night = Color(0xFF55555C)
    )
}
