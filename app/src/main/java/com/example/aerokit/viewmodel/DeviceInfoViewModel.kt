package com.example.aerokit.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.device.DeviceInfoRepository
import com.example.aerokit.device.DeviceInfoSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface DeviceInfoUiState {
    data object Loading : DeviceInfoUiState
    data class Ready(val snapshot: DeviceInfoSnapshot) : DeviceInfoUiState
    data class Error(val message: String) : DeviceInfoUiState
}

class DeviceInfoViewModel : ViewModel() {

    private val _uiState = MutableStateFlow<DeviceInfoUiState>(DeviceInfoUiState.Loading)
    val uiState: StateFlow<DeviceInfoUiState> = _uiState.asStateFlow()

    fun load(context: Context, forceRefresh: Boolean = false) {
        if (!forceRefresh && _uiState.value is DeviceInfoUiState.Ready) return
        val appContext = context.applicationContext
        viewModelScope.launch {
            if (forceRefresh) {
                _uiState.value = DeviceInfoUiState.Loading
            }
            val result = withContext(Dispatchers.Default) {
                try {
                    Result.success(DeviceInfoRepository.collectDeviceInfo(appContext))
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            _uiState.value = result.fold(
                onSuccess = { DeviceInfoUiState.Ready(it) },
                onFailure = { DeviceInfoUiState.Error(it.message ?: "Unable to read device information.") }
            )
        }
    }
}
