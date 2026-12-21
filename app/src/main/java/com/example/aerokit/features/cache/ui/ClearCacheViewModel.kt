package com.example.aerokit.features.cache.ui

import android.app.Application
import android.content.Context
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.features.cache.data.AppCacheItem
import com.example.aerokit.features.cache.data.CacheAnalysisRepository
import com.example.aerokit.features.cache.data.CacheHistoryRepository
import com.example.aerokit.features.cache.data.CachePermissionStatus
import com.example.aerokit.features.cache.data.CacheScreenTab
import com.example.aerokit.features.cache.data.CleaningAppOutcome
import com.example.aerokit.features.cache.data.CleaningMode
import com.example.aerokit.features.cache.data.CleaningOutcomeStatus
import com.example.aerokit.features.cache.data.CleaningProgressState
import com.example.aerokit.features.cache.data.db.AeroCacheDatabase
import com.example.aerokit.features.cache.data.db.CleaningSessionWithResults
import com.example.aerokit.features.cache.service.AutomationResult
import com.example.aerokit.features.cache.service.CacheCleanerAccessibilityService
import com.example.aerokit.features.cache.service.FloatingDockService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

data class ClearCacheUiState(
    val activeTab: CacheScreenTab = CacheScreenTab.OVERVIEW,
    val isAnalyzing: Boolean = false,
    val hasAnalyzedOnce: Boolean = false,
    val apps: List<AppCacheItem> = emptyList(),
    val filteredApps: List<AppCacheItem> = emptyList(),
    val searchQuery: String = "",
    val totalKnownCacheBytes: Long? = null,
    val measuredAppCount: Int = 0,
    val permissions: CachePermissionStatus = CachePermissionStatus(false, false, false),
    val floatingDockEnabled: Boolean = false,
    val progress: CleaningProgressState = CleaningProgressState(),
    val noticeMessage: String? = null,
    val noticeIsError: Boolean = false,
    val showAccessibilityDisclosure: Boolean = false
) {
    val selectedApps: List<AppCacheItem> get() = apps.filter { it.isSelected }
    val selectedCount: Int get() = apps.count { it.isSelected }
    val selectedKnownCacheBytes: Long
        get() = apps.filter { it.isSelected }.mapNotNull { it.cacheBytes }.sum()
    val hasAnySelectedMeasurable: Boolean
        get() = apps.any { it.isSelected && it.cacheBytes != null }
}

class ClearCacheViewModel(application: Application) : AndroidViewModel(application) {

    private val historyRepository: CacheHistoryRepository by lazy {
        val dao = AeroCacheDatabase.getInstance(application).cacheHistoryDao()
        CacheHistoryRepository(dao)
    }

    private val _uiState = MutableStateFlow(ClearCacheUiState())
    val uiState: StateFlow<ClearCacheUiState> = _uiState.asStateFlow()

    val historySessions: StateFlow<List<CleaningSessionWithResults>> =
        historyRepository.sessionsWithResults
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = emptyList()
            )

    private var analyzeJob: Job? = null
    private var cleaningJob: Job? = null
    private var activeSessionId: Long = 0L

    fun refreshPermissionsAndDock(context: Context) {
        val appCtx = context.applicationContext
        val previousUsageAccess = _uiState.value.permissions.hasUsageAccess
        val perms = CacheAnalysisRepository.checkPermissions(appCtx)
        val dockEnabled = FloatingDockService.isEnabledPref(appCtx) && perms.hasOverlayPermission
        if (FloatingDockService.isEnabledPref(appCtx) && !perms.hasOverlayPermission) {
            FloatingDockService.setEnabled(appCtx, false)
        }
        _uiState.update {
            it.copy(
                permissions = perms,
                floatingDockEnabled = dockEnabled
            )
        }
        if (!previousUsageAccess && perms.hasUsageAccess && !_uiState.value.progress.isRunning) {
            analyzeCache(appCtx)
        }
    }

    fun selectTab(tab: CacheScreenTab) {
        _uiState.update { it.copy(activeTab = tab) }
    }

    fun dismissNotice() {
        _uiState.update { it.copy(noticeMessage = null, noticeIsError = false) }
    }

    fun showErrorNotice(message: String) {
        _uiState.update { it.copy(noticeMessage = message, noticeIsError = true) }
    }

    fun setShowAccessibilityDisclosure(visible: Boolean) {
        _uiState.update { it.copy(showAccessibilityDisclosure = visible) }
    }

    fun analyzeCache(context: Context) {
        val appCtx = context.applicationContext
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isAnalyzing = true,
                    noticeMessage = null,
                    noticeIsError = false
                )
            }
            val snapshot = withContext(Dispatchers.IO) {
                CacheAnalysisRepository.analyzeInstalledApps(appCtx)
            }
            val perms = CacheAnalysisRepository.checkPermissions(appCtx)
            _uiState.update { current ->
                val filtered = applySearchFilter(snapshot.apps, current.searchQuery)
                current.copy(
                    isAnalyzing = false,
                    hasAnalyzedOnce = true,
                    apps = snapshot.apps,
                    filteredApps = filtered,
                    totalKnownCacheBytes = snapshot.totalKnownCacheBytes,
                    measuredAppCount = snapshot.measuredAppCount,
                    permissions = perms,
                    noticeMessage = snapshot.errorMessage ?: when {
                        !perms.hasUsageAccess -> "Grant Usage Access to read cache statistics for other installed apps. Showing AeroKit's own cache accurately."
                        snapshot.totalKnownCacheBytes != null -> "Analyzed ${snapshot.totalAppCount} apps (${StorageRepository.formatBytes(snapshot.totalKnownCacheBytes)} detected)."
                        else -> "Analyzed ${snapshot.totalAppCount} apps. Cache statistics unavailable on this Android build."
                    },
                    noticeIsError = snapshot.errorMessage != null
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _uiState.update { current ->
            current.copy(
                searchQuery = query,
                filteredApps = applySearchFilter(current.apps, query)
            )
        }
    }

    fun toggleAppSelection(packageName: String) {
        _uiState.update { current ->
            val updated = current.apps.map { item ->
                if (item.packageName == packageName) item.copy(isSelected = !item.isSelected) else item
            }
            current.copy(
                apps = updated,
                filteredApps = applySearchFilter(updated, current.searchQuery)
            )
        }
    }

    fun selectAllApps() {
        _uiState.update { current ->
            val updated = current.apps.map { it.copy(isSelected = true) }
            current.copy(
                apps = updated,
                filteredApps = applySearchFilter(updated, current.searchQuery)
            )
        }
    }

    fun deselectAllApps() {
        _uiState.update { current ->
            val updated = current.apps.map { it.copy(isSelected = false) }
            current.copy(
                apps = updated,
                filteredApps = applySearchFilter(updated, current.searchQuery)
            )
        }
    }

    fun toggleFloatingDock(context: Context, enable: Boolean) {
        val appCtx = context.applicationContext
        if (enable) {
            val perms = CacheAnalysisRepository.checkPermissions(appCtx)
            if (!perms.hasOverlayPermission) {
                val opened = runCatching {
                    val intent = CacheAnalysisRepository.buildOverlayPermissionIntent(appCtx).apply {
                        addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    appCtx.startActivity(intent)
                }.isSuccess
                if (!opened) {
                    showErrorNotice("Unable to open Overlay Permission settings on this device.")
                }
                return
            }
            val started = FloatingDockService.setEnabled(appCtx, true)
            _uiState.update {
                it.copy(
                    floatingDockEnabled = started,
                    noticeMessage = if (started) "Floating Dock enabled." else "Unable to start Floating Dock overlay.",
                    noticeIsError = !started
                )
            }
        } else {
            FloatingDockService.setEnabled(appCtx, false)
            _uiState.update {
                it.copy(
                    floatingDockEnabled = false,
                    noticeMessage = "Floating Dock disabled.",
                    noticeIsError = false
                )
            }
        }
    }

    fun startAutoClean(context: Context) {
        val candidates = _uiState.value.apps.filter { it.isSelfApp || (it.cacheBytes ?: 0L) > 0L }
            .ifEmpty { _uiState.value.selectedApps }
        if (candidates.isEmpty()) {
            showErrorNotice("Analyze apps first or select at least one app to clean.")
            return
        }
        startCleaningSession(context, candidates, preferAssisted = true)
    }

    fun startCleanSelected(context: Context) {
        val selected = _uiState.value.selectedApps
        if (selected.isEmpty()) {
            showErrorNotice("Select at least one app to clean.")
            return
        }
        startCleaningSession(context, selected, preferAssisted = _uiState.value.permissions.isAccessibilityEnabled)
    }

    fun retryFailedApps(context: Context) {
        val failedPkgs = _uiState.value.progress.outcomes
            .filter { it.status == CleaningOutcomeStatus.FAILED || it.status == CleaningOutcomeStatus.MANUAL_REQUIRED }
            .map { it.packageName }
            .toSet()
        val retryTargets = _uiState.value.apps.filter { it.packageName in failedPkgs }
        if (retryTargets.isEmpty()) {
            showErrorNotice("No failed or pending apps to retry.")
            return
        }
        startCleaningSession(context, retryTargets, preferAssisted = _uiState.value.permissions.isAccessibilityEnabled)
    }

    fun cancelCleaning() {
        CacheCleanerAccessibilityService.clearArm()
        cleaningJob?.cancel()
    }

    private fun startCleaningSession(
        context: Context,
        targets: List<AppCacheItem>,
        preferAssisted: Boolean
    ) {
        cleaningJob?.cancel()
        val sessionId = ++activeSessionId
        val appCtx = context.applicationContext
        val a11yReady = preferAssisted &&
            CacheAnalysisRepository.isAccessibilityServiceEnabled(appCtx) &&
            CacheCleanerAccessibilityService.isServiceActive()
        val onlySelf = targets.all { it.isSelfApp }
        val mode = when {
            onlySelf -> CleaningMode.DIRECT_SELF
            a11yReady && targets.any { it.isSelfApp } -> CleaningMode.MIXED
            a11yReady -> CleaningMode.ACCESSIBILITY_AUTO
            else -> CleaningMode.MANUAL_GUIDED
        }

        val startTime = System.currentTimeMillis()
        _uiState.update {
            it.copy(
                activeTab = CacheScreenTab.PROGRESS,
                noticeMessage = null,
                noticeIsError = false,
                progress = CleaningProgressState(
                    isRunning = true,
                    isFinished = false,
                    cancelled = false,
                    currentOperation = "Preparing cleaning queue...",
                    totalCount = targets.size,
                    startTimeMillis = startTime,
                    mode = mode
                )
            )
        }

        cleaningJob = viewModelScope.launch {
            val outcomes = mutableListOf<CleaningAppOutcome>()
            val manualFallback = mutableListOf<AppCacheItem>()
            var succeeded = 0
            var failed = 0
            var skipped = 0
            var recoveredBytes = 0L
            var wasCancelled = false

            try {
                for ((index, app) in targets.withIndex()) {
                    _uiState.update { st ->
                        st.copy(
                            progress = st.progress.copy(
                                currentAppName = app.appName,
                                currentPackageName = app.packageName,
                                currentOperation = if (app.isSelfApp) {
                                    "Clearing AeroKit cache directories..."
                                } else if (a11yReady) {
                                    "Opening App Info & locating Clear Cache..."
                                } else {
                                    "Queued for manual cleaning in System Settings"
                                },
                                processedCount = index
                            )
                        )
                    }

                    val outcome = if (app.isSelfApp) {
                        val before = withContext(Dispatchers.IO) {
                            CacheAnalysisRepository.measureSelfCacheBytes(appCtx)
                        }
                        val freed = withContext(Dispatchers.IO) {
                            CacheAnalysisRepository.clearSelfCache(appCtx)
                        }
                        succeeded++
                        recoveredBytes += freed
                        CleaningAppOutcome(
                            packageName = app.packageName,
                            appName = app.appName,
                            cacheBeforeBytes = before,
                            estimatedFreedBytes = freed,
                            status = CleaningOutcomeStatus.CLEARED,
                            message = if (freed > 0L) {
                                "Cleared ${StorageRepository.formatBytes(freed)} directly."
                            } else {
                                "AeroKit cache was already empty."
                            },
                            processedAtMillis = System.currentTimeMillis()
                        )
                    } else if (a11yReady) {
                        val before = withContext(Dispatchers.IO) {
                            CacheAnalysisRepository.readSingleAppCacheBytes(appCtx, app.packageName) ?: app.cacheBytes
                        }
                        val autoResult = runAssistedSettingsClean(appCtx, app.packageName)
                        when (autoResult) {
                            AutomationResult.CLEAR_CACHE_CLICKED -> {
                                delay(450L)
                                val after = withContext(Dispatchers.IO) {
                                    CacheAnalysisRepository.readSingleAppCacheBytes(appCtx, app.packageName)
                                }
                                val estimated = if (before != null && after != null) {
                                    (before - after).coerceAtLeast(0L)
                                } else {
                                    0L
                                }
                                succeeded++
                                recoveredBytes += estimated
                                if (index == targets.lastIndex) {
                                    CacheCleanerAccessibilityService.requestNavigateBack()
                                }
                                CleaningAppOutcome(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    cacheBeforeBytes = before,
                                    estimatedFreedBytes = estimated,
                                    status = CleaningOutcomeStatus.CLEARED,
                                    message = if (after != null && before != null) {
                                        "Verified cache reduced from ${StorageRepository.formatBytes(before)} to ${StorageRepository.formatBytes(after)}."
                                    } else {
                                        "Triggered Clear Cache in Settings."
                                    },
                                    processedAtMillis = System.currentTimeMillis()
                                )
                            }
                            AutomationResult.TIMEOUT, AutomationResult.UNSUPPORTED_INTERFACE -> {
                                failed++
                                manualFallback.add(app)
                                CleaningAppOutcome(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    cacheBeforeBytes = before,
                                    estimatedFreedBytes = 0L,
                                    status = CleaningOutcomeStatus.MANUAL_REQUIRED,
                                    message = "Settings layout timed out or unsupported. Use manual App Info shortcut.",
                                    processedAtMillis = System.currentTimeMillis()
                                )
                            }
                            AutomationResult.SERVICE_UNAVAILABLE -> {
                                failed++
                                manualFallback.add(app)
                                CleaningAppOutcome(
                                    packageName = app.packageName,
                                    appName = app.appName,
                                    cacheBeforeBytes = before,
                                    estimatedFreedBytes = 0L,
                                    status = CleaningOutcomeStatus.FAILED,
                                    message = "Accessibility service disconnected.",
                                    processedAtMillis = System.currentTimeMillis()
                                )
                            }
                            AutomationResult.CANCELLED -> {
                                throw CancellationException("Cancelled by user")
                            }
                        }
                    } else {
                        skipped++
                        manualFallback.add(app)
                        CleaningAppOutcome(
                            packageName = app.packageName,
                            appName = app.appName,
                            cacheBeforeBytes = app.cacheBytes,
                            estimatedFreedBytes = 0L,
                            status = CleaningOutcomeStatus.MANUAL_REQUIRED,
                            message = "Accessibility assistant is off. Tap Open App Info to clear cache safely.",
                            processedAtMillis = System.currentTimeMillis()
                        )
                    }

                    outcomes.add(outcome)
                    _uiState.update { st ->
                        st.copy(
                            progress = st.progress.copy(
                                processedCount = index + 1,
                                succeededCount = succeeded,
                                failedCount = failed,
                                skippedCount = skipped,
                                estimatedRecoveredBytes = recoveredBytes,
                                outcomes = outcomes.toList(),
                                manualFallbackApps = manualFallback.toList()
                            )
                        )
                    }
                }
            } catch (_: CancellationException) {
                wasCancelled = true
                CacheCleanerAccessibilityService.clearArm()
            } finally {
                val endTime = System.currentTimeMillis()
                val finalState = CleaningProgressState(
                    isRunning = false,
                    isFinished = true,
                    cancelled = wasCancelled,
                    currentAppName = "",
                    currentPackageName = "",
                    currentOperation = if (wasCancelled) {
                        "Session cancelled"
                    } else {
                        "Completed · $succeeded cleared"
                    },
                    processedCount = outcomes.size,
                    totalCount = targets.size,
                    succeededCount = succeeded,
                    failedCount = failed,
                    skippedCount = skipped,
                    estimatedRecoveredBytes = recoveredBytes,
                    outcomes = outcomes.toList(),
                    manualFallbackApps = manualFallback.toList(),
                    startTimeMillis = startTime,
                    endTimeMillis = endTime,
                    mode = mode
                )

                if (sessionId == activeSessionId) {
                    _uiState.update { st -> st.copy(progress = finalState) }
                }

                try {
                    withContext(NonCancellable + Dispatchers.IO) {
                        historyRepository.recordSession(finalState)
                    }
                } catch (e: Exception) {
                    Log.w(TAG, "Unable to save cleaning session to Room database", e)
                }

                // Refresh analysis counts silently after cleaning if still the active session
                if (!wasCancelled && sessionId == activeSessionId) {
                    val refreshed = withContext(Dispatchers.IO) {
                        CacheAnalysisRepository.analyzeInstalledApps(appCtx)
                    }
                    val perms = CacheAnalysisRepository.checkPermissions(appCtx)
                    if (sessionId == activeSessionId) {
                        _uiState.update { current ->
                            current.copy(
                                apps = refreshed.apps,
                                filteredApps = applySearchFilter(refreshed.apps, current.searchQuery),
                                totalKnownCacheBytes = refreshed.totalKnownCacheBytes,
                                measuredAppCount = refreshed.measuredAppCount,
                                permissions = perms
                            )
                        }
                    }
                }
            }
        }
    }

    private suspend fun runAssistedSettingsClean(
        context: Context,
        packageName: String
    ): AutomationResult {
        if (!CacheCleanerAccessibilityService.isServiceActive()) {
            return AutomationResult.SERVICE_UNAVAILABLE
        }
        return try {
            withTimeout(APP_AUTOMATION_TIMEOUT_MS) {
                suspendCancellableCoroutine { cont ->
                    CacheCleanerAccessibilityService.armTarget(packageName) { _, result ->
                        if (cont.isActive) {
                            cont.resume(result)
                        }
                    }
                    cont.invokeOnCancellation {
                        CacheCleanerAccessibilityService.clearArm()
                    }
                    try {
                        context.startActivity(CacheAnalysisRepository.buildAppInfoIntent(packageName))
                    } catch (e: Exception) {
                        Log.w(TAG, "Unable to launch App Info for $packageName", e)
                        CacheCleanerAccessibilityService.clearArm()
                        if (cont.isActive) {
                            cont.resume(AutomationResult.UNSUPPORTED_INTERFACE)
                        }
                    }
                }
            }
        } catch (_: TimeoutCancellationException) {
            CacheCleanerAccessibilityService.clearArm()
            AutomationResult.TIMEOUT
        }
    }

    fun deleteHistorySession(sessionId: Long) {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                historyRepository.deleteSession(sessionId)
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete session $sessionId", e)
            }
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch(Dispatchers.IO) {
            try {
                historyRepository.clearAllHistory()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear cleaning history", e)
            }
        }
    }

    private fun applySearchFilter(apps: List<AppCacheItem>, query: String): List<AppCacheItem> {
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            apps
        } else {
            apps.filter {
                it.appName.contains(trimmed, ignoreCase = true) ||
                    it.packageName.contains(trimmed, ignoreCase = true)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        CacheCleanerAccessibilityService.clearArm()
    }

    companion object {
        private const val TAG = "ClearCacheViewModel"
        private const val APP_AUTOMATION_TIMEOUT_MS = 9_000L
    }
}
