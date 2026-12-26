package com.example.aerokit.ui.screens

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.data.ConverterCategory
import com.example.aerokit.data.CurrencyInfo
import com.example.aerokit.data.CurrencyRatesSnapshot
import com.example.aerokit.data.CurrencyRepository
import com.example.aerokit.data.RateSource
import com.example.aerokit.data.UnitConverterEngine
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ConverterUiState(
    val category: ConverterCategory = ConverterCategory.LENGTH,
    val inputAmount: String = "1",
    val fromCode: String = "km",
    val toCode: String = "m",
    val resultText: String = "1000",
    val unitRateSummary: String = "1 km = 1000 m",
    val currencySnapshot: CurrencyRatesSnapshot? = null,
    val isLoadingRates: Boolean = false,
    val rateError: String? = null
)

class ConverterViewModel(application: Application) : AndroidViewModel(application) {

    private val _uiState = MutableStateFlow(ConverterUiState())
    val uiState: StateFlow<ConverterUiState> = _uiState.asStateFlow()
    private var currencyFetchJob: Job? = null

    init {
        val cached = CurrencyRepository.getCachedOrBaseline(application, "USD")
        _uiState.update { it.copy(currencySnapshot = cached) }
        recalculate()
        refreshCurrencyRates(silent = true)
    }

    fun selectCategory(category: ConverterCategory) {
        val (defaultFrom, defaultTo) = when (category) {
            ConverterCategory.LENGTH -> "km" to "m"
            ConverterCategory.WEIGHT -> "kg" to "lb"
            ConverterCategory.TEMPERATURE -> "C" to "F"
            ConverterCategory.CURRENCY -> "USD" to "EUR"
        }
        _uiState.update {
            it.copy(
                category = category,
                fromCode = defaultFrom,
                toCode = defaultTo,
                rateError = null
            )
        }
        recalculate()
        if (category == ConverterCategory.CURRENCY) {
            val current = _uiState.value.currencySnapshot
            if (current == null || current.source != RateSource.LIVE) {
                refreshCurrencyRates(silent = true)
            }
        }
    }

    fun updateInput(newValue: String) {
        // Allow digits, one decimal point, and leading minus (useful for temperature)
        val sanitized = buildString {
            var hasDot = false
            newValue.forEachIndexed { index, ch ->
                when {
                    ch.isDigit() -> append(ch)
                    ch == '.' && !hasDot -> {
                        hasDot = true
                        append(ch)
                    }
                    ch == '-' && index == 0 -> append(ch)
                }
            }
        }
        _uiState.update { it.copy(inputAmount = sanitized) }
        recalculate()
    }

    fun selectFromCode(code: String) {
        _uiState.update { it.copy(fromCode = code) }
        recalculate()
        if (_uiState.value.category == ConverterCategory.CURRENCY && _uiState.value.currencySnapshot?.baseCode != code) {
            refreshCurrencyRates(baseCode = code, silent = true)
        }
    }

    fun selectToCode(code: String) {
        _uiState.update { it.copy(toCode = code) }
        recalculate()
    }

    fun swapUnits() {
        _uiState.update { state ->
            state.copy(
                fromCode = state.toCode,
                toCode = state.fromCode
            )
        }
        recalculate()
    }

    fun refreshCurrencyRates(baseCode: String = _uiState.value.fromCode, silent: Boolean = false) {
        val targetBase = if (_uiState.value.category == ConverterCategory.CURRENCY) baseCode else "USD"
        currencyFetchJob?.cancel()
        currencyFetchJob = viewModelScope.launch {
            if (!silent) {
                _uiState.update { it.copy(isLoadingRates = true, rateError = null) }
            } else {
                _uiState.update { it.copy(isLoadingRates = true) }
            }

            val cached = CurrencyRepository.getCachedOrBaseline(getApplication(), targetBase)
            val result = CurrencyRepository.fetchLiveRates(getApplication(), targetBase)
            result.fold(
                onSuccess = { liveSnapshot ->
                    _uiState.update {
                        it.copy(
                            currencySnapshot = liveSnapshot,
                            isLoadingRates = false,
                            rateError = null
                        )
                    }
                    recalculate()
                },
                onFailure = {
                    _uiState.update {
                        it.copy(
                            currencySnapshot = it.currencySnapshot ?: cached,
                            isLoadingRates = false,
                            rateError = if (silent) null else "Offline mode: showing cached/reference rates"
                        )
                    }
                    recalculate()
                }
            )
        }
    }

    private fun recalculate() {
        _uiState.update { state ->
            val numericInput = state.inputAmount.toDoubleOrNull() ?: 0.0
            when (state.category) {
                ConverterCategory.LENGTH, ConverterCategory.WEIGHT, ConverterCategory.TEMPERATURE -> {
                    val result = UnitConverterEngine.convert(
                        category = state.category,
                        value = numericInput,
                        fromCode = state.fromCode,
                        toCode = state.toCode
                    )
                    val unitRate = UnitConverterEngine.convert(
                        category = state.category,
                        value = 1.0,
                        fromCode = state.fromCode,
                        toCode = state.toCode
                    )
                    val formatted = UnitConverterEngine.formatValue(result)
                    val unitRateFormatted = UnitConverterEngine.formatValue(unitRate, 4)
                    state.copy(
                        resultText = formatted,
                        unitRateSummary = "1 ${state.fromCode} = $unitRateFormatted ${state.toCode}"
                    )
                }
                ConverterCategory.CURRENCY -> {
                    val snapshot = state.currencySnapshot
                        ?: CurrencyRepository.getCachedOrBaseline(getApplication(), state.fromCode)
                    val result = CurrencyRepository.convertCurrency(
                        amount = numericInput,
                        fromCode = state.fromCode,
                        toCode = state.toCode,
                        snapshot = snapshot
                    )
                    val singleRate = CurrencyRepository.getExchangeRate(
                        fromCode = state.fromCode,
                        toCode = state.toCode,
                        snapshot = snapshot
                    )
                    val formatted = UnitConverterEngine.formatValue(result, 2)
                    val rateFormatted = UnitConverterEngine.formatValue(singleRate, 4)
                    state.copy(
                        currencySnapshot = snapshot,
                        resultText = formatted,
                        unitRateSummary = "1 ${state.fromCode} = $rateFormatted ${state.toCode}"
                    )
                }
            }
        }
    }

    fun getSupportedCurrencies(): List<CurrencyInfo> = CurrencyRepository.supportedCurrencies
}
