package com.example.aerokit.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import com.example.aerokit.device.BatteryRepository
import com.example.aerokit.device.BatterySnapshot
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class BatteryUiState(
    val isLoading: Boolean = true,
    val snapshot: BatterySnapshot? = null,
    val errorMessage: String? = null
)

class BatteryViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(BatteryUiState())
    val uiState: StateFlow<BatteryUiState> = _uiState.asStateFlow()

    private var unregisterReceiver: (() -> Unit)? = null

    fun startObserving(context: Context) {
        stopObserving()
        val appContext = context.applicationContext
        val initial = BatteryRepository.readCurrentSnapshot(appContext)
        if (initial != null) {
            _uiState.update {
                it.copy(isLoading = false, snapshot = initial, errorMessage = null)
            }
        }
        unregisterReceiver = BatteryRepository.registerBatteryListener(appContext) { snap ->
            _uiState.update {
                it.copy(isLoading = false, snapshot = snap, errorMessage = null)
            }
        }
        if (initial == null && _uiState.value.snapshot == null) {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    errorMessage = "Battery telemetry is unavailable on this device."
                )
            }
        }
    }

    fun stopObserving() {
        unregisterReceiver?.invoke()
        unregisterReceiver = null
    }

    override fun onCleared() {
        stopObserving()
        super.onCleared()
    }
}
