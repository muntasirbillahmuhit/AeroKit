package com.example.aerokit.data

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import java.util.Locale
import kotlin.math.sqrt

enum class VibrationMeterMode(val label: String) {
    SENSOR_METER("Sensor Meter"),
    MOTOR_TESTER("Motor Tester")
}

enum class VibrationZone(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

data class AccelerometerHardwareInfo(
    val isAvailable: Boolean,
    val name: String = "Not available on this device.",
    val vendor: String = "Not available on this device.",
    val maximumRangeMs2: Float = 0f,
    val resolutionMs2: Float = 0f,
    val minDelayUs: Int = 0
)

data class ProcessedVibrationSample(
    val rawX: Float,
    val rawY: Float,
    val rawZ: Float,
    val displayX: Float,
    val displayY: Float,
    val displayZ: Float,
    val currentAccelMs2: Float,
    val minAccelMs2: Float,
    val peakAccelMs2: Float,
    val averageAccelMs2: Float,
    val sampleCount: Long,
    val normalizedLevel: Float,
    val peakNormalizedLevel: Float,
    val zone: VibrationZone
)

/**
 * Pure signal processor converting raw 3-axis accelerometer samples into
 * gravity-compensated relative acceleration, smoothed gauge values, min/peak hold, and running average.
 */
class AccelerometerSignalProcessor {
    private var gravityInitialized = false
    private var gravityX = 0f
    private var gravityY = 0f
    private var gravityZ = 0f

    private var smoothedMagnitude = 0f
    private var minAccelMs2 = Float.MAX_VALUE
    private var peakAccelMs2 = 0f
    private var sumAccelMs2 = 0.0
    private var sampleCount = 0L

    fun reset() {
        gravityInitialized = false
        gravityX = 0f
        gravityY = 0f
        gravityZ = 0f
        smoothedMagnitude = 0f
        minAccelMs2 = Float.MAX_VALUE
        peakAccelMs2 = 0f
        sumAccelMs2 = 0.0
        sampleCount = 0L
    }

    fun processSample(
        rawX: Float,
        rawY: Float,
        rawZ: Float,
        gravityCompensation: Boolean = true,
        smoothingAlpha: Float = DEFAULT_SMOOTHING_ALPHA,
        scaleMaxMs2: Float = DEFAULT_SCALE_MAX_MS2
    ): ProcessedVibrationSample {
        val displayX: Float
        val displayY: Float
        val displayZ: Float

        if (gravityCompensation) {
            if (!gravityInitialized) {
                gravityX = rawX
                gravityY = rawY
                gravityZ = rawZ
                gravityInitialized = true
            } else {
                val gAlpha = GRAVITY_LOW_PASS_ALPHA
                gravityX = gAlpha * gravityX + (1f - gAlpha) * rawX
                gravityY = gAlpha * gravityY + (1f - gAlpha) * rawY
                gravityZ = gAlpha * gravityZ + (1f - gAlpha) * rawZ
            }
            displayX = rawX - gravityX
            displayY = rawY - gravityY
            displayZ = rawZ - gravityZ
        } else {
            gravityInitialized = false
            displayX = rawX
            displayY = rawY
            displayZ = rawZ
        }

        val instantMagnitude = sqrt(
            (displayX * displayX + displayY * displayY + displayZ * displayZ).toDouble()
        ).toFloat()

        val safeAlpha = smoothingAlpha.coerceIn(0f, 0.9f)
        smoothedMagnitude = if (sampleCount == 0L) {
            instantMagnitude
        } else {
            safeAlpha * smoothedMagnitude + (1f - safeAlpha) * instantMagnitude
        }

        sampleCount += 1L
        sumAccelMs2 += smoothedMagnitude.toDouble()
        if (smoothedMagnitude < minAccelMs2) {
            minAccelMs2 = smoothedMagnitude
        }
        if (smoothedMagnitude > peakAccelMs2) {
            peakAccelMs2 = smoothedMagnitude
        }
        val average = (sumAccelMs2 / sampleCount.toDouble()).toFloat()

        val normalized = mapAccelToGaugeFraction(smoothedMagnitude, scaleMaxMs2)
        val peakNormalized = mapAccelToGaugeFraction(peakAccelMs2, scaleMaxMs2)

        return ProcessedVibrationSample(
            rawX = rawX,
            rawY = rawY,
            rawZ = rawZ,
            displayX = displayX,
            displayY = displayY,
            displayZ = displayZ,
            currentAccelMs2 = smoothedMagnitude,
            minAccelMs2 = minAccelMs2,
            peakAccelMs2 = peakAccelMs2,
            averageAccelMs2 = average,
            sampleCount = sampleCount,
            normalizedLevel = normalized,
            peakNormalizedLevel = peakNormalized,
            zone = classifyVibrationZone(normalized)
        )
    }

    companion object {
        const val GRAVITY_LOW_PASS_ALPHA = 0.80f
        const val DEFAULT_SMOOTHING_ALPHA = 0.45f
        const val DEFAULT_SCALE_MAX_MS2 = 12f
        val SCALE_OPTIONS_MS2 = listOf(6f, 12f, 24f)

        fun mapAccelToGaugeFraction(accelMs2: Float, scaleMaxMs2: Float): Float {
            val safeMax = scaleMaxMs2.coerceAtLeast(0.1f)
            return (accelMs2.coerceAtLeast(0f) / safeMax).coerceIn(0f, 1f)
        }

        fun classifyVibrationZone(normalizedFraction: Float): VibrationZone {
            val clamped = normalizedFraction.coerceIn(0f, 1f)
            return when {
                clamped < 0.33f -> VibrationZone.LOW
                clamped < 0.67f -> VibrationZone.MEDIUM
                else -> VibrationZone.HIGH
            }
        }

        fun formatDurationMs(elapsedMs: Long): String {
            val safeMs = elapsedMs.coerceAtLeast(0L)
            val totalTenths = safeMs / 100L
            val tenths = (totalTenths % 10L).toInt()
            val totalSeconds = totalTenths / 10L
            val seconds = (totalSeconds % 60L).toInt()
            val minutes = (totalSeconds / 60L).toInt()
            return String.format(Locale.US, "%02d:%02d.%d", minutes, seconds, tenths)
        }
    }
}

object VibrationSensorController {

    private const val MIN_UI_EMIT_INTERVAL_MS = 40L

    fun detectAccelerometer(context: Context): AccelerometerHardwareInfo {
        val manager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Exception) {
            null
        } ?: return AccelerometerHardwareInfo(isAvailable = false)

        val sensor = try {
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } catch (_: Exception) {
            null
        } ?: return AccelerometerHardwareInfo(isAvailable = false)

        return AccelerometerHardwareInfo(
            isAvailable = true,
            name = sensor.name?.takeIf { it.isNotBlank() } ?: "Accelerometer",
            vendor = sensor.vendor?.takeIf { it.isNotBlank() } ?: "Not available on this device.",
            maximumRangeMs2 = sensor.maximumRange,
            resolutionMs2 = sensor.resolution,
            minDelayUs = sensor.minDelay
        )
    }

    fun registerAccelerometerListener(
        context: Context,
        onValues: (x: Float, y: Float, z: Float) -> Unit,
        onUnavailable: (String) -> Unit
    ): () -> Unit {
        val manager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Exception) {
            null
        }
        if (manager == null) {
            onUnavailable("Sensor service is unavailable on this device.")
            return {}
        }

        val sensor = try {
            manager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } catch (_: Exception) {
            null
        }
        if (sensor == null) {
            onUnavailable("Accelerometer sensor is not available on this device.")
            return {}
        }

        var lastEmitMs = 0L
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nowMs = System.currentTimeMillis()
                if (lastEmitMs != 0L && (nowMs - lastEmitMs) < MIN_UI_EMIT_INTERVAL_MS) return
                lastEmitMs = nowMs

                val x = event.values.getOrNull(0) ?: 0f
                val y = event.values.getOrNull(1) ?: 0f
                val z = event.values.getOrNull(2) ?: 0f
                onValues(x, y, z)
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val registered = try {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_GAME)
        } catch (_: Exception) {
            false
        }

        if (!registered) {
            onUnavailable("Unable to start accelerometer listener on this device.")
            return {}
        }

        return {
            try {
                manager.unregisterListener(listener)
            } catch (_: Exception) {
            }
        }
    }
}
