package com.example.aerokit.ui.screens

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.data.DnsLookupResult
import com.example.aerokit.data.NetworkProbesEngine
import com.example.aerokit.data.PingTestResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PingTestViewModel : ViewModel() {

    private val _hostInput = MutableStateFlow("1.1.1.1")
    val hostInput: StateFlow<String> = _hostInput.asStateFlow()

    private val _packetCount = MutableStateFlow(4)
    val packetCount: StateFlow<Int> = _packetCount.asStateFlow()

    private val _timeoutMs = MutableStateFlow(2000)
    val timeoutMs: StateFlow<Int> = _timeoutMs.asStateFlow()

    private val _result = MutableStateFlow<PingTestResult?>(null)
    val result: StateFlow<PingTestResult?> = _result.asStateFlow()

    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private var activeJob: Job? = null

    fun setHostInput(raw: String) {
        _hostInput.value = raw
    }

    fun selectPresetHost(host: String) {
        _hostInput.value = host
        startPing()
    }

    fun setPacketCount(count: Int) {
        _packetCount.value = count.coerceIn(1, 20)
    }

    fun setTimeoutMs(timeout: Int) {
        _timeoutMs.value = timeout.coerceIn(500, 10000)
    }

    fun startPing() {
        val target = NetworkProbesEngine.normalizeHostOrDomain(_hostInput.value)
        if (target != _hostInput.value.trim()) {
            _hostInput.value = target
        }
        activeJob?.cancel()
        _isRunning.value = true
        activeJob = viewModelScope.launch {
            try {
                NetworkProbesEngine.runPingSession(
                    rawHost = target,
                    packetCount = _packetCount.value,
                    timeoutMs = _timeoutMs.value
                ).collect { update ->
                    _result.value = update
                    _isRunning.value = update.isRunning
                }
            } catch (_: CancellationException) {
                val current = _result.value
                if (current != null && current.isRunning) {
                    _result.value = current.copy(
                        isRunning = false,
                        errorMessage = "Ping cancelled by user."
                    )
                }
                _isRunning.value = false
            }
        }
    }

    fun stopPing() {
        activeJob?.cancel()
        activeJob = null
        val current = _result.value
        if (current != null && current.isRunning) {
            _result.value = current.copy(
                isRunning = false,
                errorMessage = "Ping stopped by user."
            )
        }
        _isRunning.value = false
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
    }
}

class DnsLookupViewModel : ViewModel() {

    private val _domainInput = MutableStateFlow("cloudflare.com")
    val domainInput: StateFlow<String> = _domainInput.asStateFlow()

    private val _result = MutableStateFlow<DnsLookupResult?>(null)
    val result: StateFlow<DnsLookupResult?> = _result.asStateFlow()

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading.asStateFlow()

    private var activeJob: Job? = null

    fun setDomainInput(raw: String) {
        _domainInput.value = raw
    }

    fun selectPresetDomain(domain: String) {
        _domainInput.value = domain
        runLookup()
    }

    fun runLookup() {
        val cleaned = NetworkProbesEngine.normalizeHostOrDomain(_domainInput.value)
        if (cleaned.isNotEmpty() && cleaned != _domainInput.value.trim()) {
            _domainInput.value = cleaned
        }
        activeJob?.cancel()
        _isLoading.value = true
        activeJob = viewModelScope.launch {
            try {
                val res = NetworkProbesEngine.lookupDns(cleaned)
                _result.value = res
            } finally {
                _isLoading.value = false
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        activeJob?.cancel()
    }
}
