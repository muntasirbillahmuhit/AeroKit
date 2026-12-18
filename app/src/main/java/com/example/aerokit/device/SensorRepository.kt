package com.example.aerokit.device

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import kotlin.math.sqrt

enum class SupportedSensorType(
    val androidType: Int,
    val displayName: String,
    val unit: String,
    val axisLabels: List<String>,
    val isMultiAxis: Boolean
) {
    ACCELEROMETER(
        androidType = Sensor.TYPE_ACCELEROMETER,
        displayName = "Accelerometer",
        unit = "m/s²",
        axisLabels = listOf("X", "Y", "Z"),
        isMultiAxis = true
    ),
    GYROSCOPE(
        androidType = Sensor.TYPE_GYROSCOPE,
        displayName = "Gyroscope",
        unit = "rad/s",
        axisLabels = listOf("X", "Y", "Z"),
        isMultiAxis = true
    ),
    MAGNETOMETER(
        androidType = Sensor.TYPE_MAGNETIC_FIELD,
        displayName = "Magnetometer",
        unit = "µT",
        axisLabels = listOf("X", "Y", "Z"),
        isMultiAxis = true
    ),
    PROXIMITY(
        androidType = Sensor.TYPE_PROXIMITY,
        displayName = "Proximity",
        unit = "cm",
        axisLabels = listOf("Distance"),
        isMultiAxis = false
    ),
    LIGHT(
        androidType = Sensor.TYPE_LIGHT,
        displayName = "Light",
        unit = "lx",
        axisLabels = listOf("Illuminance"),
        isMultiAxis = false
    ),
    PRESSURE(
        androidType = Sensor.TYPE_PRESSURE,
        displayName = "Pressure",
        unit = "hPa",
        axisLabels = listOf("Pressure"),
        isMultiAxis = false
    ),
    GRAVITY(
        androidType = Sensor.TYPE_GRAVITY,
        displayName = "Gravity",
        unit = "m/s²",
        axisLabels = listOf("X", "Y", "Z"),
        isMultiAxis = true
    ),
    LINEAR_ACCELERATION(
        androidType = Sensor.TYPE_LINEAR_ACCELERATION,
        displayName = "Linear Acceleration",
        unit = "m/s²",
        axisLabels = listOf("X", "Y", "Z"),
        isMultiAxis = true
    ),
    ROTATION_VECTOR(
        androidType = Sensor.TYPE_ROTATION_VECTOR,
        displayName = "Rotation Vector",
        unit = "",
        axisLabels = listOf("X", "Y", "Z", "Scalar"),
        isMultiAxis = true
    )
}

data class HardwareSensorSpec(
    val type: SupportedSensorType,
    val name: String,
    val vendor: String,
    val version: Int,
    val maximumRange: Float,
    val resolution: Float,
    val powerMa: Float,
    val isWakeUpSensor: Boolean
)

data class LiveSensorReading(
    val sensorType: SupportedSensorType,
    val values: List<Float>,
    val magnitude: Float,
    val accuracy: Int,
    val timestampNanos: Long,
    val history: List<Float>
)

data class SensorSampleRecord(
    val index: Int,
    val timestampMillis: Long,
    val elapsedMs: Long,
    val sensorType: SupportedSensorType,
    val values: List<Float>,
    val magnitude: Float,
    val accuracy: Int
)

object SensorRepository {

    private const val MIN_UI_EMIT_INTERVAL_MS = 60L
    private const val HISTORY_CAPACITY = 48

    fun isSensorServiceAvailable(context: Context): Boolean {
        return try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager != null
        } catch (_: Exception) {
            false
        }
    }

    fun detectAvailableSensors(context: Context): List<HardwareSensorSpec> {
        val manager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Exception) {
            null
        } ?: return emptyList()

        return SupportedSensorType.entries.mapNotNull { type ->
            val sensor = try {
                manager.getDefaultSensor(type.androidType)
            } catch (_: Exception) {
                null
            } ?: return@mapNotNull null

            HardwareSensorSpec(
                type = type,
                name = sensor.name?.takeIf { it.isNotBlank() } ?: type.displayName,
                vendor = sensor.vendor?.takeIf { it.isNotBlank() } ?: "Not available on this device.",
                version = sensor.version,
                maximumRange = sensor.maximumRange,
                resolution = sensor.resolution,
                powerMa = sensor.power,
                isWakeUpSensor = sensor.isWakeUpSensor
            )
        }
    }

    fun startListening(
        context: Context,
        sensorType: SupportedSensorType,
        onReading: (LiveSensorReading) -> Unit,
        onUnavailable: (String) -> Unit
    ): () -> Unit {
        val manager = try {
            context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Exception) {
            null
        }

        if (manager == null) {
            onUnavailable("Hardware sensor service is unavailable on this device.")
            return {}
        }

        val sensor = try {
            manager.getDefaultSensor(sensorType.androidType)
        } catch (_: Exception) {
            null
        }

        if (sensor == null) {
            onUnavailable("${sensorType.displayName} sensor is not available on this device.")
            return {}
        }

        var lastEmitMs = 0L
        var history = emptyList<Float>()

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val nowMs = System.currentTimeMillis()
                // Always emit first event immediately, throttle subsequent UI updates
                if (lastEmitMs != 0L && (nowMs - lastEmitMs) < MIN_UI_EMIT_INTERVAL_MS) return
                lastEmitMs = nowMs

                val extracted = extractValuesForType(sensorType, event.values)
                val magnitude = computeMagnitude(sensorType, extracted)
                history = (history + magnitude).takeLast(HISTORY_CAPACITY)

                onReading(
                    LiveSensorReading(
                        sensorType = sensorType,
                        values = extracted,
                        magnitude = magnitude,
                        accuracy = event.accuracy,
                        timestampNanos = event.timestamp,
                        history = history
                    )
                )
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
        }

        val registered = try {
            manager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        } catch (_: Exception) {
            false
        }

        if (!registered) {
            onUnavailable("Unable to register listener for ${sensorType.displayName}.")
            return {}
        }

        return {
            try {
                manager.unregisterListener(listener)
            } catch (_: Exception) {
            }
        }
    }

    internal fun extractValuesForType(type: SupportedSensorType, rawValues: FloatArray): List<Float> {
        return when (type) {
            SupportedSensorType.PROXIMITY,
            SupportedSensorType.LIGHT,
            SupportedSensorType.PRESSURE -> listOf(rawValues.getOrNull(0) ?: 0f)
            SupportedSensorType.ROTATION_VECTOR -> listOf(
                rawValues.getOrNull(0) ?: 0f,
                rawValues.getOrNull(1) ?: 0f,
                rawValues.getOrNull(2) ?: 0f,
                rawValues.getOrNull(3) ?: 0f
            )
            else -> listOf(
                rawValues.getOrNull(0) ?: 0f,
                rawValues.getOrNull(1) ?: 0f,
                rawValues.getOrNull(2) ?: 0f
            )
        }
    }

    internal fun computeMagnitude(type: SupportedSensorType, values: List<Float>): Float {
        if (values.isEmpty()) return 0f
        if (!type.isMultiAxis) return values[0]
        val x = values.getOrElse(0) { 0f }
        val y = values.getOrElse(1) { 0f }
        val z = values.getOrElse(2) { 0f }
        return sqrt((x * x + y * y + z * z).toDouble()).toFloat()
    }
}
