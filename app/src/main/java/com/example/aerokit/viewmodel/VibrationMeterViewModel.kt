package com.example.aerokit.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.data.AccelerometerHardwareInfo
import com.example.aerokit.data.AccelerometerSignalProcessor
import com.example.aerokit.data.VibrationMeterMode
import com.example.aerokit.data.VibrationSensorController
import com.example.aerokit.data.VibrationZone
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class VibrationMeterUiState(
    val mode: VibrationMeterMode = VibrationMeterMode.SENSOR_METER,
    val hardwareInfo: AccelerometerHardwareInfo = AccelerometerHardwareInfo(isAvailable = false),
    val isInitialized: Boolean = false,
    val isMeasuring: Boolean = false,
    val isResumed: Boolean = false,
    val gravityCompensationEnabled: Boolean = true,
    val smoothingAlpha: Float = AccelerometerSignalProcessor.DEFAULT_SMOOTHING_ALPHA,
    val scaleMaxMs2: Float = AccelerometerSignalProcessor.DEFAULT_SCALE_MAX_MS2,
    val axisX: Float = 0f,
    val axisY: Float = 0f,
    val axisZ: Float = 0f,
    val currentAccelMs2: Float = 0f,
    val minAccelMs2: Float? = null,
    val peakAccelMs2: Float = 0f,
    val averageAccelMs2: Float = 0f,
    val sampleCount: Long = 0L,
    val elapsedDurationMs: Long = 0L,
    val normalizedLevel: Float = 0f,
    val peakNormalizedLevel: Float = 0f,
    val historySamples: List<Float> = emptyList(),
    val zone: VibrationZone = VibrationZone.LOW,
    val errorMessage: String? = null
)

class VibrationMeterViewModel : ViewModel() {

    private val processor = AccelerometerSignalProcessor()
    private val _uiState = MutableStateFlow(VibrationMeterUiState())
    val uiState: StateFlow<VibrationMeterUiState> = _uiState.asStateFlow()

    private var unregisterSensor: (() -> Unit)? = null
    private var durationTickerJob: Job? = null
    private var accumulatedDurationMs: Long = 0L
    private var activeSegmentStartMs: Long? = null

    fun initialize(context: Context) {
        if (_uiState.value.isInitialized) return
        val info = VibrationSensorController.detectAccelerometer(context.applicationContext)
        _uiState.update {
            it.copy(
                hardwareInfo = info,
                isInitialized = true,
                isMeasuring = info.isAvailable,
                errorMessage = if (!info.isAvailable) {
                    "Accelerometer sensor is not available on this device."
                } else {
                    null
                }
            )
        }
    }

    fun selectMode(context: Context, newMode: VibrationMeterMode) {
        if (_uiState.value.mode == newMode) return
        _uiState.update { it.copy(mode = newMode) }
        syncListenerWithState(context)
    }

    fun startMeasurement(context: Context) {
        val current = _uiState.value
        if (!current.hardwareInfo.isAvailable) return
        _uiState.update { it.copy(isMeasuring = true, errorMessage = null) }
        syncListenerWithState(context)
    }

    fun stopMeasurement() {
        _uiState.update { it.copy(isMeasuring = false) }
        pauseDurationTracking()
        detachSensorListener()
    }

    fun resetMeasurement() {
        processor.reset()
        accumulatedDurationMs = 0L
        val now = System.currentTimeMillis()
        activeSegmentStartMs = if (_uiState.value.isMeasuring && _uiState.value.isResumed &&
            _uiState.value.mode == VibrationMeterMode.SENSOR_METER
        ) {
            now
        } else {
            null
        }

        _uiState.update {
            it.copy(
                axisX = 0f,
                axisY = 0f,
                axisZ = 0f,
                currentAccelMs2 = 0f,
                minAccelMs2 = null,
                peakAccelMs2 = 0f,
                averageAccelMs2 = 0f,
                sampleCount = 0L,
                elapsedDurationMs = 0L,
                normalizedLevel = 0f,
                peakNormalizedLevel = 0f,
                historySamples = emptyList(),
                zone = VibrationZone.LOW
            )
        }
    }

    fun setGravityCompensation(enabled: Boolean) {
        if (_uiState.value.gravityCompensationEnabled == enabled) return
        processor.reset()
        accumulatedDurationMs = 0L
        if (activeSegmentStartMs != null) {
            activeSegmentStartMs = System.currentTimeMillis()
        }
        _uiState.update {
            it.copy(
                gravityCompensationEnabled = enabled,
                axisX = 0f,
                axisY = 0f,
                axisZ = 0f,
                currentAccelMs2 = 0f,
                minAccelMs2 = null,
                peakAccelMs2 = 0f,
                averageAccelMs2 = 0f,
                sampleCount = 0L,
                elapsedDurationMs = 0L,
                normalizedLevel = 0f,
                peakNormalizedLevel = 0f,
                historySamples = emptyList(),
                zone = VibrationZone.LOW
            )
        }
    }

    fun setSmoothingAlpha(alpha: Float) {
        _uiState.update { it.copy(smoothingAlpha = alpha.coerceIn(0f, 0.9f)) }
    }

    fun setScaleMax(scaleMaxMs2: Float) {
        val safeMax = scaleMaxMs2.coerceIn(2f, 50f)
        _uiState.update { state ->
            val norm = AccelerometerSignalProcessor.mapAccelToGaugeFraction(state.currentAccelMs2, safeMax)
            val peakNorm = AccelerometerSignalProcessor.mapAccelToGaugeFraction(state.peakAccelMs2, safeMax)
            state.copy(
                scaleMaxMs2 = safeMax,
                normalizedLevel = norm,
                peakNormalizedLevel = peakNorm,
                zone = AccelerometerSignalProcessor.classifyVibrationZone(norm)
            )
        }
    }

    fun onLifecycleResumed(context: Context) {
        _uiState.update { it.copy(isResumed = true) }
        syncListenerWithState(context)
    }

    fun onLifecyclePaused() {
        _uiState.update { it.copy(isResumed = false) }
        pauseDurationTracking()
        detachSensorListener()
    }

    private fun syncListenerWithState(context: Context) {
        val state = _uiState.value
        val shouldListen = state.isResumed &&
            state.isMeasuring &&
            state.hardwareInfo.isAvailable &&
            state.mode == VibrationMeterMode.SENSOR_METER

        if (!shouldListen) {
            pauseDurationTracking()
            detachSensorListener()
            return
        }

        if (unregisterSensor != null) return

        startDurationTracking()
        unregisterSensor = VibrationSensorController.registerAccelerometerListener(
            context = context.applicationContext,
            onValues = { rawX, rawY, rawZ ->
                val current = _uiState.value
                val processed = processor.processSample(
                    rawX = rawX,
                    rawY = rawY,
                    rawZ = rawZ,
                    gravityCompensation = current.gravityCompensationEnabled,
                    smoothingAlpha = current.smoothingAlpha,
                    scaleMaxMs2 = current.scaleMaxMs2
                )
                val now = System.currentTimeMillis()
                val elapsed = accumulatedDurationMs + (activeSegmentStartMs?.let { (now - it).coerceAtLeast(0L) } ?: 0L)
                _uiState.update {
                    it.copy(
                        axisX = processed.displayX,
                        axisY = processed.displayY,
                        axisZ = processed.displayZ,
                        currentAccelMs2 = processed.currentAccelMs2,
                        minAccelMs2 = processed.minAccelMs2,
                        peakAccelMs2 = processed.peakAccelMs2,
                        averageAccelMs2 = processed.averageAccelMs2,
                        sampleCount = processed.sampleCount,
                        elapsedDurationMs = elapsed,
                        normalizedLevel = processed.normalizedLevel,
                        peakNormalizedLevel = processed.peakNormalizedLevel,
                        historySamples = (it.historySamples + processed.currentAccelMs2).takeLast(64),
                        zone = processed.zone,
                        errorMessage = null
                    )
                }
            },
            onUnavailable = { message ->
                pauseDurationTracking()
                detachSensorListener()
                _uiState.update {
                    it.copy(
                        isMeasuring = false,
                        errorMessage = message
                    )
                }
            }
        )
    }

    private fun startDurationTracking() {
        if (activeSegmentStartMs == null) {
            activeSegmentStartMs = System.currentTimeMillis()
        }
        if (durationTickerJob?.isActive == true) return
        durationTickerJob = viewModelScope.launch {
            while (true) {
                delay(100L)
                val start = activeSegmentStartMs ?: break
                val total = accumulatedDurationMs + (System.currentTimeMillis() - start).coerceAtLeast(0L)
                _uiState.update { it.copy(elapsedDurationMs = total) }
            }
        }
    }

    private fun pauseDurationTracking() {
        activeSegmentStartMs?.let { start ->
            accumulatedDurationMs += (System.currentTimeMillis() - start).coerceAtLeast(0L)
        }
        activeSegmentStartMs = null
        durationTickerJob?.cancel()
        durationTickerJob = null
        _uiState.update { it.copy(elapsedDurationMs = accumulatedDurationMs) }
    }

    private fun detachSensorListener() {
        unregisterSensor?.invoke()
        unregisterSensor = null
    }

    override fun onCleared() {
        pauseDurationTracking()
        detachSensorListener()
        super.onCleared()
    }
}
