package com.example.aerokit.ui.theme

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.HapticFeedbackConstants
import android.view.View
import com.example.aerokit.data.ThemePreferencesRepository
import kotlin.math.roundToInt

/**
 * Unified Nothing-style physical tactile feedback engine.
 * Generates subtle synchronized haptic microinteractions for buttons, switches,
 * sliders, and technical instruments, gated by ThemePreferences.hapticFeedback.
 */
object AeroHaptics {

    @Suppress("DEPRECATION")
    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    internal fun isEnabled(context: Context?): Boolean {
        return try {
            if (context != null) {
                ThemePreferencesRepository.ensureLoaded(context).hapticFeedback
            } else {
                ThemePreferencesRepository.preferencesFlow.value.hapticFeedback
            }
        } catch (_: Throwable) {
            true
        }
    }

    internal fun computeSliderDetentIndex(
        value: Float,
        valueRange: ClosedFloatingPointRange<Float>,
        steps: Int,
        defaultBuckets: Int = 20
    ): Int {
        val span = valueRange.endInclusive - valueRange.start
        if (span <= 0f || !value.isFinite()) return 0
        val normalized = ((value - valueRange.start) / span).coerceIn(0f, 1f)
        val buckets = if (steps > 0) steps + 1 else defaultBuckets.coerceAtLeast(1)
        return (normalized * buckets).roundToInt()
    }

    /**
     * Subtle tactile tick feedback (used on step changes, slider notches, toggle switches).
     */
    fun tick(context: Context?) {
        if (!isEnabled(context)) return
        val ctx = context ?: return
        try {
            val vibrator = resolveVibrator(ctx)
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(8L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(8L)
                }
            }
        } catch (_: Throwable) {}
    }

    /**
     * Subtle crisp click feedback (used on button taps, card selections, keypad numbers).
     */
    fun click(context: Context?) {
        if (!isEnabled(context)) return
        val ctx = context ?: return
        try {
            val vibrator = resolveVibrator(ctx)
            if (vibrator != null && vibrator.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    vibrator.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    vibrator.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    vibrator.vibrate(14L)
                }
            }
        } catch (_: Throwable) {}
    }

    /**
     * View-based feedback for immediate composable view clicks.
     */
    fun performClick(view: View) {
        if (!isEnabled(view.context)) return
        try {
            view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
        } catch (_: Throwable) {}
    }

    /**
     * View-based feedback for subtle slider/stepper ticks.
     */
    fun performTick(view: View) {
        if (!isEnabled(view.context)) return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
                view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)
            } else {
                view.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP)
            }
        } catch (_: Throwable) {}
    }
}
