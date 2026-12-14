package com.example.aerokit.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.aerokit.device.HardwareSensorSpec
import com.example.aerokit.device.LiveSensorReading
import com.example.aerokit.device.SensorRepository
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
    val errorMessage: String? = null
) {
    val selectedSpec: HardwareSensorSpec?
        get() = availableSensors.firstOrNull { it.type == selectedSensorType }
}

class SensorViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(SensorUiState())
    val uiState: StateFlow<SensorUiState> = _uiState.asStateFlow()

    private var stopListeningHandle: (() -> Unit)? = null
    private var isLifecycleResumed: Boolean = false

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
        _uiState.update {
            it.copy(
                selectedSensorType = type,
                currentReading = null,
                errorMessage = null
            )
        }
        if (wasTesting && isLifecycleResumed) {
            registerSelectedSensor(context.applicationContext, type)
        }
    }

    fun startTesting(context: Context) {
        val type = _uiState.value.selectedSensorType ?: return
        _uiState.update { it.copy(isTesting = true, errorMessage = null) }
        if (isLifecycleResumed) {
            registerSelectedSensor(context.applicationContext, type)
        }
    }

    fun stopTesting() {
        stopActiveListenerOnly()
        _uiState.update { it.copy(isTesting = false) }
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
                _uiState.update { current ->
                    if (current.selectedSensorType == reading.sensorType) {
                        current.copy(currentReading = reading, errorMessage = null)
                    } else {
                        current
                    }
                }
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
