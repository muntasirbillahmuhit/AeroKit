package com.example.sensor

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/**
 * Lifecycle-safe Android vibration driver for the Metal Detector (Magnetometer) tool.
 *
 * Drives continuous dynamic one-shot pulses using real [android.hardware.Sensor.TYPE_MAGNETIC_FIELD]
 * readings, adapting both intensity (when amplitude control is supported) and pulse frequency
 * without fixed repeating patterns, overlapping calls, or unnecessary restarts.
 */
class MagneticVibrationController(context: Context) {
    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)
    private val hasHardwareVibrator: Boolean = runCatching { vibrator?.hasVibrator() == true }.getOrDefault(false)
    private val hasAmplitudeControl: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
        hasHardwareVibrator &&
        runCatching { vibrator?.hasAmplitudeControl() == true }.getOrDefault(false)

    private val handler = Handler(Looper.getMainLooper())
    private val processor = MagneticFieldVibrationProcessor()
    private var enabled: Boolean = true
    private var active: Boolean = false
    private var released: Boolean = false

    private val pulseRunnable = Runnable {
        if (!active || !enabled || released) return@Runnable
        dispatchIfDue(SystemClock.elapsedRealtime())
    }

    fun setEnabled(isEnabled: Boolean) {
        if (enabled == isEnabled) return
        enabled = isEnabled
        if (!enabled) {
            stopVibrationOnly()
        }
    }

    fun start() {
        if (released) return
        active = true
        processor.reset()
        handler.removeCallbacks(pulseRunnable)
    }

    fun onMagneticFieldReading(x: Float, y: Float, z: Float) {
        if (!active || released) return
        val params = processor.onReading(x, y, z)
        if (!enabled || !hasHardwareVibrator) {
            if (!params.isActive) {
                stopVibrationOnly()
            }
            return
        }
        val nowMs = SystemClock.elapsedRealtime()
        dispatchIfDue(nowMs, params)
    }

    private fun dispatchIfDue(
        nowMs: Long,
        params: MagneticVibrationParams = processor.currentParams,
    ) {
        when (processor.evaluatePulse(nowMs, params)) {
            PulseDecision.STOP -> {
                stopVibrationOnly()
            }
            PulseDecision.WAIT -> {
                scheduleNext(processor.delayUntilNextPulseMs(nowMs))
            }
            PulseDecision.PULSE_NOW -> {
                if (triggerPulse(params)) {
                    processor.recordPulseDispatched(nowMs, params)
                    scheduleNext(params.pulseIntervalMs)
                }
            }
        }
    }

    private fun triggerPulse(params: MagneticVibrationParams): Boolean {
        val v = vibrator ?: return false
        if (!hasHardwareVibrator || !enabled || !active || released) return false
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val durationMs = if (hasAmplitudeControl) {
                    params.pulseDurationMs
                } else {
                    processor.durationWithoutAmplitudeControl(params)
                }
                val amplitude = if (hasAmplitudeControl) {
                    params.amplitude.coerceIn(1, 255)
                } else {
                    VibrationEffect.DEFAULT_AMPLITUDE
                }
                v.vibrate(VibrationEffect.createOneShot(durationMs, amplitude))
            } else {
                val durationMs = processor.durationWithoutAmplitudeControl(params)
                @Suppress("DEPRECATION")
                v.vibrate(durationMs)
            }
            true
        }.getOrDefault(false)
    }

    private fun scheduleNext(delayMs: Long) {
        handler.removeCallbacks(pulseRunnable)
        if (!active || !enabled || released || delayMs <= 0L) return
        handler.postDelayed(pulseRunnable, delayMs)
    }

    private fun stopVibrationOnly() {
        handler.removeCallbacks(pulseRunnable)
        if (hasHardwareVibrator) {
            runCatching { vibrator?.cancel() }
        }
    }

    fun stop() {
        active = false
        stopVibrationOnly()
    }

    fun release() {
        released = true
        stop()
        processor.reset()
    }

    private fun resolveVibrator(context: Context): Vibrator? = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }.getOrNull()
}
