package com.example.data.logic

import java.util.Locale
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.roundToInt

data class TonePreset(
    val label: String,
    val frequencyHz: Float,
)

object ToneGeneratorLogic {
    const val MIN_FREQUENCY_HZ = 1f
    const val MAX_FREQUENCY_HZ = 22_000f
    const val DEFAULT_FREQUENCY_HZ = 440f

    val PRESETS: List<TonePreset> = listOf(
        TonePreset("A4 440 Hz", 440f),
        TonePreset("C4 262 Hz", 262f),
        TonePreset("1kHz", 1_000f),
        TonePreset("5kHz", 5_000f),
        TonePreset("10k Hz", 10_000f),
    )

    private val lnMin = ln(MIN_FREQUENCY_HZ.toDouble())
    private val lnMax = ln(MAX_FREQUENCY_HZ.toDouble())

    fun clampFrequency(hz: Float): Float = hz.coerceIn(MIN_FREQUENCY_HZ, MAX_FREQUENCY_HZ)

    fun frequencyToSlider(hz: Float): Float {
        val clamped = clampFrequency(hz).toDouble()
        return ((ln(clamped) - lnMin) / (lnMax - lnMin)).toFloat().coerceIn(0f, 1f)
    }

    fun sliderToFrequency(fraction: Float): Float {
        val f = fraction.coerceIn(0f, 1f).toDouble()
        val raw = exp(lnMin + f * (lnMax - lnMin)).toFloat()
        return when {
            raw < 100f -> raw.roundToInt().toFloat()
            raw < 1_000f -> raw.roundToInt().toFloat()
            raw < 10_000f -> (raw / 10f).roundToInt() * 10f
            else -> (raw / 50f).roundToInt() * 50f
        }.coerceIn(MIN_FREQUENCY_HZ, MAX_FREQUENCY_HZ)
    }

    fun coarseStepFor(hz: Float): Float = when {
        hz < 100f -> 10f
        hz < 1_000f -> 50f
        hz < 5_000f -> 100f
        else -> 500f
    }

    fun formatFrequency(hz: Float): String {
        val clamped = clampFrequency(hz)
        return when {
            clamped >= 1_000f -> {
                val khz = clamped / 1_000f
                val num = if (khz % 1f == 0f || khz >= 10f) {
                    String.format(Locale.US, "%.0f", khz)
                } else {
                    String.format(Locale.US, "%.2f", khz).trimEnd('0').trimEnd('.')
                }
                "$num kHz"
            }
            else -> "${clamped.roundToInt()} Hz"
        }
    }

    fun frequencyBandLabel(hz: Float): String {
        val f = clampFrequency(hz)
        return when {
            f < 20f -> "Infrasound"
            f < 60f -> "Sub-bass"
            f < 250f -> "Bass"
            f < 500f -> "Low midrange"
            f < 2_000f -> "Midrange"
            f < 4_000f -> "Upper midrange"
            f < 6_000f -> "Presence"
            f < 20_000f -> "Brilliance"
            else -> "Ultrasonic edge"
        }
    }
}
