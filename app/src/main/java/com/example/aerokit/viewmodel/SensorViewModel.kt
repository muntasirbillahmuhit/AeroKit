package com.example.aerokit.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.aerokit.device.HardwareSensorSpec
import com.example.aerokit.device.LiveSensorReading
import com.example.aerokit.device.SensorRepository
import com.example.aerokit.device.SensorSampleRecord
import com.example.aerokit.device.SupportedSensorType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SensorUiState(
    val sensorServiceAvailable: Boolean = true,
    val availableSensors: List<HardwareSensorSpec> = emptyList(),
    val selectedSensorType: SupportedSensorType? = null,
    val isTesting: Boolean = false,
    val currentReading: LiveSensorReading? = null,
    val recordedSamples: List<SensorSampleRecord> = emptyList(),
    val errorMessage: String? = null
) {
    val selectedSpec: HardwareSensorSpec?
        get() = availableSensors.firstOrNull { it.type == selectedSensorType }
}

class SensorViewModel : ViewModel() {

    companion object {
        internal const val MAX_RECORDED_SAMPLES = 600
    }

    private val _uiState = MutableStateFlow(SensorUiState())
    val uiState: StateFlow<SensorUiState> = _uiState.asStateFlow()

    private var stopListeningHandle: (() -> Unit)? = null
    private var isLifecycleResumed: Boolean = false
    private var sessionStartMillis: Long = 0L
    private var sampleCounter: Int = 0

    fun initialize(context: Context) {
        val appContext = context.applicationContext
        val serviceOk = SensorRepository.isSensorServiceAvailable(appContext)
        val detected = if (serviceOk) SensorRepository.detectAvailableSensors(appContext) else emptyList()
        _uiState.update { current ->
            val selected = current.selectedSensorType
                ?.takeIf { sel -> detected.any { it.type == sel } }
                ?: detected.firstOrNull()?.type
            current.copy(
                sensorServiceAvailable = serviceOk,
                availableSensors = detected,
                selectedSensorType = selected,
                errorMessage = if (!serviceOk) "Hardware sensor service is unavailable on this device." else null
            )
        }
    }

    fun selectSensor(context: Context, type: SupportedSensorType) {
        val wasTesting = _uiState.value.isTesting
        stopActiveListenerOnly()
        sampleCounter = 0
        sessionStartMillis = if (wasTesting) System.currentTimeMillis() else 0L
        _uiState.update {
            it.copy(
                selectedSensorType = type,
                currentReading = null,
                recordedSamples = emptyList(),
                errorMessage = null
            )
        }
        if (wasTesting && isLifecycleResumed) {
            registerSelectedSensor(context.applicationContext, type)
        }
    }

    fun startTesting(context: Context) {
        val type = _uiState.value.selectedSensorType ?: return
        if (sessionStartMillis == 0L || _uiState.value.recordedSamples.isEmpty()) {
            sessionStartMillis = System.currentTimeMillis()
            sampleCounter = 0
        }
        _uiState.update { it.copy(isTesting = true, errorMessage = null) }
        if (isLifecycleResumed) {
            registerSelectedSensor(context.applicationContext, type)
        }
    }

    fun stopTesting() {
        stopActiveListenerOnly()
        _uiState.update { it.copy(isTesting = false) }
    }

    fun clearRecordedSamples() {
        sampleCounter = 0
        sessionStartMillis = if (_uiState.value.isTesting) System.currentTimeMillis() else 0L
        _uiState.update { it.copy(recordedSamples = emptyList()) }
    }

    internal fun appendReadingForSession(reading: LiveSensorReading, nowMillis: Long = System.currentTimeMillis()) {
        if (_uiState.value.selectedSensorType != reading.sensorType) return
        if (sessionStartMillis == 0L) sessionStartMillis = nowMillis
        val idx = ++sampleCounter
        val sample = SensorSampleRecord(
            index = idx,
            timestampMillis = nowMillis,
            elapsedMs = (nowMillis - sessionStartMillis).coerceAtLeast(0L),
            sensorType = reading.sensorType,
            values = reading.values,
            magnitude = reading.magnitude,
            accuracy = reading.accuracy
        )
        _uiState.update { current ->
            if (current.selectedSensorType == reading.sensorType) {
                val nextSamples = (current.recordedSamples + sample).takeLast(MAX_RECORDED_SAMPLES)
                current.copy(
                    currentReading = reading,
                    recordedSamples = nextSamples,
                    errorMessage = null
                )
            } else {
                current
            }
        }
    }

    fun onLifecycleResumed(context: Context) {
        isLifecycleResumed = true
        val state = _uiState.value
        val type = state.selectedSensorType
        if (state.isTesting && type != null && stopListeningHandle == null) {
            registerSelectedSensor(context.applicationContext, type)
        }
    }

    fun onLifecyclePaused() {
        isLifecycleResumed = false
        stopActiveListenerOnly()
    }

    private fun registerSelectedSensor(appContext: Context, type: SupportedSensorType) {
        stopActiveListenerOnly()
        stopListeningHandle = SensorRepository.startListening(
            context = appContext,
            sensorType = type,
            onReading = { reading ->
                appendReadingForSession(reading)
            },
            onUnavailable = { message ->
                _uiState.update {
                    it.copy(isTesting = false, errorMessage = message)
                }
            }
        )
    }

    private fun stopActiveListenerOnly() {
        stopListeningHandle?.invoke()
        stopListeningHandle = null
    }

    override fun onCleared() {
        stopActiveListenerOnly()
        super.onCleared()
    }
}
