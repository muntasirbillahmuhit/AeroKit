package com.example.sensor

import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlin.math.sqrt

enum class MagneticVibrationZone {
    NONE,
    GENTLE,
    MODERATE,
    STRONG,
    MAXIMUM,
}

data class MagneticVibrationParams(
    val zone: MagneticVibrationZone,
    val smoothedMagnitudeUt: Float,
    val baselineUt: Float,
    val deviationUt: Float,
    /** Normalized [0f, 1f] strength across the active vibration range. */
    val normalizedIntensity: Float,
    /** Android VibrationEffect amplitude in [0, 255]; 0 means stop / no vibration. */
    val amplitude: Int,
    /** Duration of a single dynamic vibration pulse in milliseconds. */
    val pulseDurationMs: Long,
    /** Total cycle interval from pulse start to next pulse start in milliseconds. */
    val pulseIntervalMs: Long,
) {
    val isActive: Boolean
        get() = zone != MagneticVibrationZone.NONE && amplitude > 0 && pulseDurationMs > 0L

    /** Instantaneous pulse frequency in Hz (0f when idle). */
    val pulseFrequencyHz: Float
        get() = if (isActive && pulseIntervalMs > 0L) 1000f / pulseIntervalMs.toFloat() else 0f

    companion object {
        val OFF = MagneticVibrationParams(
            zone = MagneticVibrationZone.NONE,
            smoothedMagnitudeUt = 0f,
            baselineUt = 0f,
            deviationUt = 0f,
            normalizedIntensity = 0f,
            amplitude = 0,
            pulseDurationMs = 0L,
            pulseIntervalMs = 0L,
        )
    }
}

enum class PulseDecision {
    /** Vibration should stop completely (at or near baseline). */
    STOP,
    /** Wait until the scheduled next pulse time to avoid overlap/restart jitter. */
    WAIT,
    /** Trigger a new dynamic one-shot pulse using the latest computed parameters. */
    PULSE_NOW,
}

/**
 * Pure Kotlin signal processor converting live [android.hardware.Sensor.TYPE_MAGNETIC_FIELD]
 * readings into smooth, baseline-relative dynamic vibration parameters.
 */
class MagneticFieldVibrationProcessor(
    private val calibrationSamples: Int = DEFAULT_CALIBRATION_SAMPLES,
    private val smoothingAlpha: Float = DEFAULT_SMOOTHING_ALPHA,
    private val activationDeviationUt: Float = DEFAULT_ACTIVATION_DEVIATION_UT,
    private val stopDeviationUt: Float = DEFAULT_STOP_DEVIATION_UT,
    private val maxDeviationUt: Float = DEFAULT_MAX_DEVIATION_UT,
) {
    private var calibrationCount = 0
    private var calibrationSum = 0.0
    private var baselineUt: Float? = null
    private var smoothedMagnitudeUt: Float? = null
    private var lastParams: MagneticVibrationParams = MagneticVibrationParams.OFF
    private var nextPulseDueMs: Long = 0L
    private var lastPulseAmplitude: Int = 0
    private var lastPulseIntervalMs: Long = 0L

    val isCalibrated: Boolean
        get() = baselineUt != null

    val currentBaselineUt: Float?
        get() = baselineUt

    val currentParams: MagneticVibrationParams
        get() = lastParams

    fun reset() {
        calibrationCount = 0
        calibrationSum = 0.0
        baselineUt = null
        smoothedMagnitudeUt = null
        lastParams = MagneticVibrationParams.OFF
        nextPulseDueMs = 0L
        lastPulseAmplitude = 0
        lastPulseIntervalMs = 0L
    }

    /** Optionally seeds a known calibrated baseline in microtesla (µT). */
    fun setBaseline(valueUt: Float) {
        if (!valueUt.isFinite() || valueUt < 0f) return
        baselineUt = valueUt
        calibrationCount = calibrationSamples
        calibrationSum = valueUt.toDouble() * calibrationSamples
        if (smoothedMagnitudeUt == null) {
            smoothedMagnitudeUt = valueUt
        }
        nextPulseDueMs = 0L
    }

    fun onReading(x: Float, y: Float, z: Float): MagneticVibrationParams {
        if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return lastParams
        val rawMagnitude = sqrt((x * x) + (y * y) + (z * z))
        if (!rawMagnitude.isFinite()) return lastParams
        return onMagnitudeReading(rawMagnitude)
    }

    fun onMagnitudeReading(rawMagnitudeUt: Float): MagneticVibrationParams {
        if (!rawMagnitudeUt.isFinite() || rawMagnitudeUt < 0f) return lastParams

        // Step 1: Smooth raw magnetic magnitude to filter sensor noise before baseline & deviation math.
        val prevSmooth = smoothedMagnitudeUt
        val smoothed = if (prevSmooth == null) {
            rawMagnitudeUt
        } else {
            prevSmooth + (smoothingAlpha * (rawMagnitudeUt - prevSmooth))
        }
        smoothedMagnitudeUt = smoothed

        // Step 2: Establish calibrated baseline from the initial ambient sensor samples.
        val currentBaseline = baselineUt
        if (currentBaseline == null) {
            calibrationSum += rawMagnitudeUt.toDouble()
            calibrationCount++
            if (calibrationCount >= calibrationSamples) {
                baselineUt = (calibrationSum / calibrationCount.toDouble()).toFloat()
            }
            lastParams = MagneticVibrationParams.OFF.copy(
                smoothedMagnitudeUt = smoothed,
                baselineUt = baselineUt ?: smoothed,
            )
            return lastParams
        }

        val deviation = abs(smoothed - currentBaseline)
        val wasActive = lastParams.isActive

        // Step 3: Hysteresis keeps near-baseline readings completely silent without chatter.
        val isActive = if (wasActive) {
            deviation >= stopDeviationUt
        } else {
            deviation >= activationDeviationUt
        }

        if (!isActive) {
            lastParams = MagneticVibrationParams(
                zone = MagneticVibrationZone.NONE,
                smoothedMagnitudeUt = smoothed,
                baselineUt = currentBaseline,
                deviationUt = deviation,
                normalizedIntensity = 0f,
                amplitude = 0,
                pulseDurationMs = 0L,
                pulseIntervalMs = 0L,
            )
            return lastParams
        }

        // Step 4: Continuous monotonic mapping across [stopDeviationUt .. maxDeviationUt].
        val activeSpan = (maxDeviationUt - stopDeviationUt).coerceAtLeast(1f)
        val normalized = ((deviation - stopDeviationUt) / activeSpan).coerceIn(0f, 1f)

        val zone = when {
            deviation < SMALL_MAX_UT -> MagneticVibrationZone.GENTLE
            deviation < MEDIUM_MAX_UT -> MagneticVibrationZone.MODERATE
            deviation < HIGH_MAX_UT -> MagneticVibrationZone.STRONG
            else -> MagneticVibrationZone.MAXIMUM
        }

        val amplitude = lerpInt(MIN_AMPLITUDE, MAX_AMPLITUDE, normalized).coerceIn(MIN_AMPLITUDE, MAX_AMPLITUDE)
        val pulseDurationMs = lerpLong(MIN_PULSE_MS, MAX_PULSE_MS, normalized)
        val pulseIntervalMs = lerpLong(MAX_INTERVAL_MS, MIN_INTERVAL_MS, normalized)
            .coerceAtLeast(pulseDurationMs + MIN_GAP_MS)

        lastParams = MagneticVibrationParams(
            zone = zone,
            smoothedMagnitudeUt = smoothed,
            baselineUt = currentBaseline,
            deviationUt = deviation,
            normalizedIntensity = normalized,
            amplitude = amplitude,
            pulseDurationMs = pulseDurationMs,
            pulseIntervalMs = pulseIntervalMs,
        )
        return lastParams
    }

    /**
     * Decides whether to stop, wait, or emit a fresh dynamic pulse without overlapping
     * requests or causing unnecessary motor restarts.
     */
    fun evaluatePulse(nowMs: Long, params: MagneticVibrationParams = lastParams): PulseDecision {
        if (!params.isActive) {
            nextPulseDueMs = 0L
            lastPulseAmplitude = 0
            lastPulseIntervalMs = 0L
            return PulseDecision.STOP
        }

        if (nextPulseDueMs == 0L || nowMs >= nextPulseDueMs) {
            return PulseDecision.PULSE_NOW
        }

        // Only pre-empt an existing wait window on a significant upward surge in intensity or frequency.
        val intensitySurged = params.amplitude - lastPulseAmplitude >= PREEMPT_AMPLITUDE_DELTA
        val frequencySurged = lastPulseIntervalMs > 0L &&
            (lastPulseIntervalMs - params.pulseIntervalMs) >= PREEMPT_INTERVAL_DELTA_MS
        val minElapsed = (nowMs - (nextPulseDueMs - lastPulseIntervalMs)) >= params.pulseDurationMs.coerceAtLeast(40L)

        return if ((intensitySurged || frequencySurged) && minElapsed) {
            PulseDecision.PULSE_NOW
        } else {
            PulseDecision.WAIT
        }
    }

    fun recordPulseDispatched(nowMs: Long, params: MagneticVibrationParams) {
        lastPulseAmplitude = params.amplitude
        lastPulseIntervalMs = params.pulseIntervalMs
        nextPulseDueMs = nowMs + params.pulseIntervalMs
    }

    fun delayUntilNextPulseMs(nowMs: Long): Long {
        if (!lastParams.isActive || nextPulseDueMs <= nowMs) return 0L
        return (nextPulseDueMs - nowMs).coerceAtLeast(1L)
    }

    /**
     * Computes an intensity-scaled pulse duration for devices without hardware amplitude control,
     * preserving perceptible weak-to-strong feedback via duty cycle and frequency.
     */
    fun durationWithoutAmplitudeControl(params: MagneticVibrationParams): Long {
        if (!params.isActive) return 0L
        val scaled = lerpLong(NO_AMP_MIN_PULSE_MS, NO_AMP_MAX_PULSE_MS, params.normalizedIntensity)
        val maxSafe = (params.pulseIntervalMs - MIN_GAP_MS).coerceAtLeast(NO_AMP_MIN_PULSE_MS)
        return scaled.coerceAtMost(maxSafe)
    }

    private fun lerpInt(start: Int, end: Int, t: Float): Int =
        (start + (end - start) * t).roundToInt()

    private fun lerpLong(start: Long, end: Long, t: Float): Long =
        (start + (end - start) * t).roundToLong()

    companion object {
        const val DEFAULT_CALIBRATION_SAMPLES = 8
        const val DEFAULT_SMOOTHING_ALPHA = 0.25f

        const val DEFAULT_ACTIVATION_DEVIATION_UT = 8f
        const val DEFAULT_STOP_DEVIATION_UT = 6f
        const val SMALL_MAX_UT = 22f
        const val MEDIUM_MAX_UT = 50f
        const val HIGH_MAX_UT = 95f
        const val DEFAULT_MAX_DEVIATION_UT = 140f

        const val MIN_AMPLITUDE = 42
        const val MAX_AMPLITUDE = 255
        const val MIN_PULSE_MS = 38L
        const val MAX_PULSE_MS = 78L
        const val MAX_INTERVAL_MS = 560L
        const val MIN_INTERVAL_MS = 96L
        const val MIN_GAP_MS = 18L

        const val NO_AMP_MIN_PULSE_MS = 22L
        const val NO_AMP_MAX_PULSE_MS = 78L

        private const val PREEMPT_AMPLITUDE_DELTA = 45
        private const val PREEMPT_INTERVAL_DELTA_MS = 120L
    }
}
