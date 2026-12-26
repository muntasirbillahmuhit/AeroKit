package com.example.aerokit.features.cache.ui

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.features.cache.data.*
import com.example.aerokit.features.cache.data.db.AeroCacheDatabase
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*

enum class CleanStage { OVERVIEW, GUIDE, RESULT, HISTORY }

data class GuidedCleanState(
    val stage: CleanStage = CleanStage.OVERVIEW,
    val loading: Boolean = true,
    val hasUsageAccess: Boolean = false,
    val apps: List<AppCacheItem> = emptyList(),
    val queue: List<AppCacheItem> = emptyList(),
    val index: Int = 0,
    val outcomes: List<CleaningAppOutcome> = emptyList(),
    val busy: Boolean = false,
    val unchanged: Boolean = false,
    val error: String? = null
) {
    val selected get() = apps.filter { it.isSelected }
    val totalBytes get() = apps.sumOf { it.cacheBytes ?: 0L }
    val selectedBytes get() = selected.sumOf { it.cacheBytes ?: 0L }
    val freedBytes get() = outcomes.sumOf { it.estimatedFreedBytes }
    val current get() = queue.getOrNull(index)
}

class GuidedCleanViewModel(application: Application) : AndroidViewModel(application) {
    private val history by lazy {
        CacheHistoryRepository(AeroCacheDatabase.getInstance(application).cacheHistoryDao())
    }
    val sessions by lazy {
        history.sessionsWithResults
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    }
    private val _state = MutableStateFlow(GuidedCleanState())
    val state = _state.asStateFlow()

    private var loadJob: Job? = null
    private var awaitingReturn = false
    private var beforeBytes: Long? = null
    private var startedAt = 0L

    fun load(context: Context) {
        if (_state.value.stage != CleanStage.OVERVIEW) return
        val app = context.applicationContext
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.update { it.copy(loading = true) }
            val snap = withContext(Dispatchers.IO) {
                CacheAnalysisRepository.analyzeInstalledApps(app)
            }
            _state.update { s ->
                val old = s.apps.associate { it.packageName to it.isSelected }
                s.copy(
                    loading = false,
                    hasUsageAccess = snap.hasUsageAccess,
                    error = snap.errorMessage,
                    // Select top 5 largest cached apps by default
                    apps = snap.apps.filter { it.hasMeasurableCache }
                        .mapIndexed { i, a -> a.copy(isSelected = old[a.packageName] ?: (i < 5)) }
                )
            }
        }
    }

    fun toggle(pkg: String) = _state.update { s ->
        s.copy(apps = s.apps.map {
            if (it.packageName == pkg) it.copy(isSelected = !it.isSelected) else it
        })
    }

    fun start() {
        val queue = _state.value.selected
        if (queue.isEmpty()) return
        loadJob?.cancel()
        startedAt = System.currentTimeMillis()
        _state.update {
            it.copy(
                stage = CleanStage.GUIDE,
                queue = queue,
                index = 0,
                outcomes = emptyList(),
                busy = false,
                unchanged = false,
                loading = false,
                error = null
            )
        }
    }

    fun openCurrent(context: Context) {
        val item = _state.value.current ?: return
        if (_state.value.busy) return
        _state.update { it.copy(busy = true, unchanged = false, error = null) }
        viewModelScope.launch {
            if (item.isSelfApp) {
                val before = item.cacheBytes
                val freed = withContext(Dispatchers.IO) {
                    CacheAnalysisRepository.clearSelfCache(context.applicationContext)
                }
                record(item, before, freed, CleaningOutcomeStatus.CLEARED)
                return@launch
            }
            beforeBytes = withContext(Dispatchers.IO) {
                CacheAnalysisRepository.readSingleAppCacheBytes(context, item.packageName)
            }
            try {
                context.startActivity(CacheAnalysisRepository.buildAppInfoIntent(item.packageName))
                awaitingReturn = true
                _state.update { it.copy(busy = false) }
            } catch (_: Exception) {
                _state.update { it.copy(busy = false, error = "Unable to open App Info.") }
            }
        }
    }

    fun onReturn(context: Context) {
        if (!awaitingReturn) return
        awaitingReturn = false
        val item = _state.value.current ?: return
        _state.update { it.copy(busy = true) }
        viewModelScope.launch {
            delay(600) // Allow storage stats to update after returning from Settings
            val after = withContext(Dispatchers.IO) {
                CacheAnalysisRepository.readSingleAppCacheBytes(context.applicationContext, item.packageName)
            }
            val before = beforeBytes
            val freed = if (before != null && after != null) before - after else 0L
            if (freed > 0L) {
                record(item, before, freed, CleaningOutcomeStatus.CLEARED)
            } else {
                _state.update { it.copy(busy = false, unchanged = true) }
            }
        }
    }

    fun skip() {
        val item = _state.value.current ?: return
        if (_state.value.busy) return
        awaitingReturn = false
        record(item, item.cacheBytes, 0L, CleaningOutcomeStatus.SKIPPED)
    }

    fun stop() {
        if (_state.value.busy) return
        awaitingReturn = false
        finish(cancelled = true)
    }

    private fun record(
        item: AppCacheItem,
        before: Long?,
        freed: Long,
        status: CleaningOutcomeStatus
    ) {
        val outcome = CleaningAppOutcome(
            item.packageName,
            item.appName,
            before,
            freed,
            status,
            status.label,
            System.currentTimeMillis()
        )
        _state.update {
            it.copy(
                outcomes = it.outcomes + outcome,
                index = it.index + 1,
                busy = false,
                unchanged = false,
                error = null
            )
        }
        if (_state.value.current == null) finish(cancelled = false)
    }

    private fun finish(cancelled: Boolean) {
        val s = _state.value
        _state.update { it.copy(stage = CleanStage.RESULT) }
        val progress = CleaningProgressState(
            isFinished = true,
            cancelled = cancelled,
            processedCount = s.outcomes.size,
            totalCount = s.queue.size,
            succeededCount = s.outcomes.count { it.status == CleaningOutcomeStatus.CLEARED },
            skippedCount = s.outcomes.count { it.status == CleaningOutcomeStatus.SKIPPED },
            estimatedRecoveredBytes = s.freedBytes,
            outcomes = s.outcomes,
            startTimeMillis = startedAt,
            endTimeMillis = System.currentTimeMillis(),
            mode = CleaningMode.MANUAL_GUIDED
        )
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { history.recordSession(progress) }
        }
    }

    fun show(stage: CleanStage) = _state.update { it.copy(stage = stage) }

    fun clearHistory() {
        viewModelScope.launch(Dispatchers.IO) { history.clearAllHistory() }
    }
}
