package com.example.data.logic

import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

data class RgbColor(
    val r: Int,
    val g: Int,
    val b: Int,
) {
    val clamped: RgbColor
        get() = RgbColor(r.coerceIn(0, 255), g.coerceIn(0, 255), b.coerceIn(0, 255))

    fun toHex(): String {
        val c = clamped
        return String.format(Locale.US, "#%02X%02X%02X", c.r, c.g, c.b)
    }

    fun toRgbString(): String {
        val c = clamped
        return "rgb(${c.r}, ${c.g}, ${c.b})"
    }

    fun toHslString(): String {
        val c = clamped
        val rf = c.r / 255.0
        val gf = c.g / 255.0
        val bf = c.b / 255.0
        val mx = max(rf, max(gf, bf))
        val mn = min(rf, min(gf, bf))
        val delta = mx - mn
        val l = (mx + mn) / 2.0
        val s = if (delta == 0.0) 0.0 else delta / (1.0 - abs(2.0 * l - 1.0))
        val h = when {
            delta == 0.0 -> 0.0
            mx == rf -> 60.0 * (((gf - bf) / delta) % 6.0)
            mx == gf -> 60.0 * (((bf - rf) / delta) + 2.0)
            else -> 60.0 * (((rf - gf) / delta) + 4.0)
        }.let { if (it < 0.0) it + 360.0 else it }
        return String.format(Locale.US, "hsl(%d°, %d%%, %d%%)", h.roundToInt(), (s * 100).roundToInt(), (l * 100).roundToInt())
    }

    fun toArgbInt(): Int {
        val c = clamped
        return (0xFF shl 24) or (c.r shl 16) or (c.g shl 8) or c.b
    }
}

object ColorBlenderLogic {
    private val HEX_6_REGEX = Regex("^[0-9A-Fa-f]{6}$")
    private val HEX_3_REGEX = Regex("^[0-9A-Fa-f]{3}$")

    val QUICK_ADD_SWATCHES: List<RgbColor> = listOf(
        RgbColor(255, 0, 0),     // Red
        RgbColor(255, 136, 0),   // Orange
        RgbColor(255, 214, 0),   // Yellow
        RgbColor(34, 197, 94),   // Green
        RgbColor(6, 182, 212),   // Cyan
        RgbColor(59, 130, 246),  // Blue
        RgbColor(139, 92, 246),  // Violet
        RgbColor(236, 72, 153),  // Pink
    )

    fun parseHex(raw: String): RgbColor? {
        val clean = raw.trim().removePrefix("#")
        val hex6 = when {
            HEX_6_REGEX.matches(clean) -> clean
            HEX_3_REGEX.matches(clean) -> clean.map { "$it$it" }.joinToString("")
            else -> return null
        }
        val r = hex6.substring(0, 2).toInt(16)
        val g = hex6.substring(2, 4).toInt(16)
        val b = hex6.substring(4, 6).toInt(16)
        return RgbColor(r, g, b)
    }

    fun parseRgbInputs(rText: String, gText: String, bText: String): RgbColor? {
        val r = rText.trim().toIntOrNull() ?: return null
        val g = gText.trim().toIntOrNull() ?: return null
        val b = bText.trim().toIntOrNull() ?: return null
        if (r !in 0..255 || g !in 0..255 || b !in 0..255) return null
        return RgbColor(r, g, b)
    }

    fun blendColors(colors: List<RgbColor>): RgbColor? {
        if (colors.isEmpty()) return null
        var sumR = 0.0
        var sumG = 0.0
        var sumB = 0.0
        for (color in colors) {
            val c = color.clamped
            sumR += c.r
            sumG += c.g
            sumB += c.b
        }
        val count = colors.size.toDouble()
        return RgbColor(
            r = (sumR / count).roundToInt().coerceIn(0, 255),
            g = (sumG / count).roundToInt().coerceIn(0, 255),
            b = (sumB / count).roundToInt().coerceIn(0, 255),
        )
    }
}
