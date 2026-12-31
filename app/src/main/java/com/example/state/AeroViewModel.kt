package com.example.state

import android.app.Application
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AeroStorage
import com.example.data.AppTab
import com.example.data.AppView
import com.example.data.NavDirection
import com.example.data.PomodoroPhase
import com.example.data.RecentToolEntry
import com.example.data.SettingsSection
import com.example.data.StopwatchLap
import com.example.data.ThemeMode
import com.example.data.ThemePreferences
import com.example.data.ToastMessage
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.ProductivityLogic
import com.example.data.recordToolOpenInList
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.ceil

data class StopwatchSnapshot(
    val isRunning: Boolean = false,
    val elapsedMs: Long = 0L,
    val laps: List<StopwatchLap> = emptyList(),
)

data class CountdownSnapshot(
    val isRunning: Boolean = false,
    val configuredMs: Long = 5 * 60_000L,
    val remainingMs: Long = 5 * 60_000L,
    val tag: String = "Countdown Timer",
    val finished: Boolean = false,
)

data class PomodoroSnapshot(
    val phase: PomodoroPhase = PomodoroPhase.FOCUS,
    val isRunning: Boolean = false,
    val remainingSec: Int = PomodoroPhase.FOCUS.durationSec,
    val sessions: Int = 0,
) {
    val hasStarted: Boolean get() = isRunning || remainingSec < phase.durationSec
}

class AeroViewModel(application: Application) : AndroidViewModel(application) {
    val storage = AeroStorage(application)

    private val _view = MutableStateFlow<AppView>(AppView.Tab(AppTab.HOME))
    val view: StateFlow<AppView> = _view.asStateFlow()

    private val _backStack = MutableStateFlow<List<AppView>>(emptyList())
    val backStack: StateFlow<List<AppView>> = _backStack.asStateFlow()

    private val _navDirection = MutableStateFlow(NavDirection.TAB)
    val navDirection: StateFlow<NavDirection> = _navDirection.asStateFlow()

    private val _themePrefs = MutableStateFlow(storage.loadThemePrefs())
    val themePrefs: StateFlow<ThemePreferences> = _themePrefs.asStateFlow()

    private val _favoriteIds = MutableStateFlow(storage.loadFavorites())
    val favoriteIds: StateFlow<List<String>> = _favoriteIds.asStateFlow()

    private val _recentEntries = MutableStateFlow(storage.loadRecents())
    val recentEntries: StateFlow<List<RecentToolEntry>> = _recentEntries.asStateFlow()

    private val _toast = MutableStateFlow<ToastMessage?>(null)
    val toast: StateFlow<ToastMessage?> = _toast.asStateFlow()
    private var toastJob: Job? = null

    // Stopwatch engine
    private val _stopwatch = MutableStateFlow(StopwatchSnapshot())
    val stopwatch: StateFlow<StopwatchSnapshot> = _stopwatch.asStateFlow()
    private var swBaseMs = 0L
    private var swStartRealtime = 0L
    private var swJob: Job? = null

    // Countdown engine
    private val _countdown = MutableStateFlow(CountdownSnapshot())
    val countdown: StateFlow<CountdownSnapshot> = _countdown.asStateFlow()
    private var cdEndRealtime = 0L
    private var cdJob: Job? = null

    // Pomodoro engine
    private val _pomodoro = MutableStateFlow(PomodoroSnapshot())
    val pomodoro: StateFlow<PomodoroSnapshot> = _pomodoro.asStateFlow()
    private var pmEndRealtime = 0L
    private var pmJob: Job? = null

    val activeToolIds: StateFlow<Set<String>> = combine(_stopwatch, _countdown, _pomodoro) { sw, cd, pm ->
        buildSet {
            if (sw.isRunning) add("stopwatch")
            if (cd.isRunning) add("countdown_timer")
            if (pm.isRunning) add("pomodoro_timer")
        }
    }
        .distinctUntilChanged()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptySet())

    // Navigation
    fun navigateTab(tab: AppTab) {
        val target = AppView.Tab(tab)
        if (_view.value == target && _backStack.value.isEmpty()) return
        _navDirection.value = NavDirection.TAB
        _backStack.value = emptyList()
        _view.value = target
    }

    fun openCategory(categoryId: String) {
        val target = AppView.Category(categoryId)
        if (_view.value == target) return
        _navDirection.value = NavDirection.PUSH
        _backStack.update { (it + _view.value).takeLast(MAX_BACK_STACK_SIZE) }
        _view.value = target
    }

    fun openSettingsSection(section: SettingsSection) {
        val target = AppView.SettingsSub(section)
        if (_view.value == target) return
        _navDirection.value = NavDirection.PUSH
        _backStack.update { (it + _view.value).takeLast(MAX_BACK_STACK_SIZE) }
        _view.value = target
    }

    fun openTool(toolId: String, initialTab: String? = null) {
        val tool = ToolRegistry.toolById(toolId) ?: return
        val target = AppView.Tool(toolId, initialTab ?: tool.initialTab)
        if (_view.value == target) return
        recordToolOpened(toolId)
        _navDirection.value = NavDirection.PUSH
        _backStack.update { (it + _view.value).takeLast(MAX_BACK_STACK_SIZE) }
        _view.value = target
    }

    fun goBack(): Boolean {
        val stack = _backStack.value
        if (stack.isEmpty()) return false
        _navDirection.value = NavDirection.POP
        _view.value = stack.last()
        _backStack.value = stack.dropLast(1)
        return true
    }

    // Toast & Haptics & Clipboard
    fun showToast(message: String, tone: ToastTone = ToastTone.DEFAULT) {
        toastJob?.cancel()
        _toast.value = ToastMessage(message, tone)
        toastJob = viewModelScope.launch {
            delay(2400L)
            _toast.value = null
        }
    }

    @Suppress("DEPRECATION")
    fun haptic(durationMs: Long = 14L) {
        if (!_themePrefs.value.hapticFeedback) return
        try {
            val ctx = getApplication<Application>()
            val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                (ctx.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
            } else {
                ctx.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vibrator?.vibrate(durationMs)
            }
        } catch (_: Exception) {
        }
    }

    fun copyText(text: String, label: String = "Copied to clipboard") {
        try {
            val ctx = getApplication<Application>()
            val cm = ctx.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("AeroKit", text))
            haptic(10L)
            showToast(label, ToastTone.OK)
        } catch (_: Exception) {
            showToast("Unable to copy text", ToastTone.ERROR)
        }
    }

    // Theme Preferences
    fun setThemeMode(mode: ThemeMode) {
        _themePrefs.update {
            it.copy(themeMode = mode).also(storage::saveThemePrefs)
        }
    }

    fun setHapticFeedback(enabled: Boolean) {
        _themePrefs.update {
            it.copy(hapticFeedback = enabled).also(storage::saveThemePrefs)
        }
    }

    fun setReducedMotion(enabled: Boolean) {
        _themePrefs.update {
            it.copy(reducedMotion = enabled).also(storage::saveThemePrefs)
        }
    }

    // Favorites
    fun toggleFavorite(toolId: String) {
        if (ToolRegistry.toolById(toolId) == null) return
        haptic(10L)
        _favoriteIds.update { prev ->
            val exists = toolId in prev
            val next = if (exists) prev.filterNot { it == toolId } else listOf(toolId) + prev
            storage.saveFavorites(next)
            showToast(if (exists) "Removed from favorites" else "Pinned to favorites")
            next
        }
    }

    fun clearFavorites() {
        storage.saveFavorites(emptyList())
        _favoriteIds.value = emptyList()
        showToast("Favorites cleared")
    }

    // Recents
    private fun recordToolOpened(toolId: String) {
        _recentEntries.update { prev ->
            recordToolOpenInList(prev, toolId, System.currentTimeMillis(), AeroStorage.MAX_RECENT_TOOLS)
                .also(storage::saveRecents)
        }
    }

    fun removeRecent(toolId: String) {
        _recentEntries.update { prev ->
            prev.filterNot { it.toolId == toolId }.also(storage::saveRecents)
        }
    }

    fun clearRecents() {
        storage.saveRecents(emptyList())
        _recentEntries.value = emptyList()
        showToast("History cleared")
    }

    fun refreshPersistedState() {
        _themePrefs.value = storage.loadThemePrefs()
        _favoriteIds.value = storage.loadFavorites()
        _recentEntries.value = storage.loadRecents()
    }

    // Stopwatch controls
    fun swStart() {
        if (_stopwatch.value.isRunning) return
        swStartRealtime = SystemClock.elapsedRealtime()
        _stopwatch.update { it.copy(isRunning = true) }
        haptic(14L)
        swJob?.cancel()
        swJob = viewModelScope.launch {
            while (true) {
                val elapsed = swBaseMs + (SystemClock.elapsedRealtime() - swStartRealtime)
                _stopwatch.update { it.copy(elapsedMs = elapsed) }
                delay(33L)
            }
        }
    }

    fun swPause() {
        if (!_stopwatch.value.isRunning) return
        swJob?.cancel()
        swBaseMs += (SystemClock.elapsedRealtime() - swStartRealtime)
        _stopwatch.update { it.copy(isRunning = false, elapsedMs = swBaseMs) }
        haptic(10L)
    }

    fun swReset() {
        swJob?.cancel()
        swBaseMs = 0L
        swStartRealtime = 0L
        _stopwatch.value = StopwatchSnapshot()
        haptic(12L)
    }

    fun swLap() {
        val total = if (_stopwatch.value.isRunning) {
            swBaseMs + (SystemClock.elapsedRealtime() - swStartRealtime)
        } else _stopwatch.value.elapsedMs
        if (total <= 0L) return
        _stopwatch.update { prev ->
            val lastTotal = prev.laps.firstOrNull()?.totalElapsedMs ?: 0L
            val newLap = StopwatchLap(prev.laps.size + 1, (total - lastTotal).coerceAtLeast(0L), total)
            prev.copy(laps = listOf(newLap) + prev.laps)
        }
        haptic(10L)
    }

    // Countdown controls
    fun cdSetDuration(ms: Long) {
        cdJob?.cancel()
        val safe = ms.coerceAtLeast(1000L)
        _countdown.update { it.copy(isRunning = false, finished = false, configuredMs = safe, remainingMs = safe) }
    }

    fun cdSetTag(tag: String) {
        _countdown.update { it.copy(tag = tag) }
    }

    fun cdStart() {
        val base = if (_countdown.value.remainingMs > 0L) _countdown.value.remainingMs else _countdown.value.configuredMs
        if (base <= 0L) return
        cdEndRealtime = SystemClock.elapsedRealtime() + base
        _countdown.update { it.copy(isRunning = true, finished = false, remainingMs = base) }
        haptic(14L)
        cdJob?.cancel()
        cdJob = viewModelScope.launch {
            while (true) {
                val rem = cdEndRealtime - SystemClock.elapsedRealtime()
                if (rem <= 0L) {
                    _countdown.update { it.copy(isRunning = false, remainingMs = 0L, finished = true) }
                    ProductivityLogic.playChime()
                    haptic(180L)
                    showToast("${_countdown.value.tag} finished", ToastTone.OK)
                    break
                } else {
                    _countdown.update { it.copy(remainingMs = rem) }
                }
                delay(100L)
            }
        }
    }

    fun cdPause() {
        if (!_countdown.value.isRunning) return
        cdJob?.cancel()
        val rem = (cdEndRealtime - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        _countdown.update { it.copy(isRunning = false, remainingMs = rem) }
        haptic(10L)
    }

    fun cdReset() {
        cdJob?.cancel()
        _countdown.update { it.copy(isRunning = false, finished = false, remainingMs = it.configuredMs) }
        haptic(12L)
    }

    fun cdDismissFinished() {
        _countdown.update { it.copy(finished = false, remainingMs = it.configuredMs) }
    }

    // Pomodoro controls
    fun pmToggle() {
        if (_pomodoro.value.isRunning) pmPause() else pmStart()
    }

    fun pmStart() {
        val baseSec = if (_pomodoro.value.remainingSec > 0) _pomodoro.value.remainingSec else _pomodoro.value.phase.durationSec
        pmEndRealtime = SystemClock.elapsedRealtime() + baseSec * 1000L
        _pomodoro.update { it.copy(isRunning = true, remainingSec = baseSec) }
        haptic(14L)
        pmJob?.cancel()
        pmJob = viewModelScope.launch {
            while (true) {
                val remSec = ceil((pmEndRealtime - SystemClock.elapsedRealtime()) / 1000.0).toInt().coerceAtLeast(0)
                if (remSec <= 0) {
                    val phase = _pomodoro.value.phase
                    _pomodoro.update {
                        it.copy(
                            isRunning = false,
                            remainingSec = 0,
                            sessions = if (phase == PomodoroPhase.FOCUS) it.sessions + 1 else it.sessions,
                        )
                    }
                    ProductivityLogic.playChime()
                    haptic(150L)
                    showToast(
                        if (phase == PomodoroPhase.FOCUS) "Focus session complete — take a break"
                        else "Break finished — ready to focus",
                        ToastTone.OK,
                    )
                    break
                } else {
                    _pomodoro.update { it.copy(remainingSec = remSec) }
                }
                delay(250L)
            }
        }
    }

    fun pmPause() {
        if (!_pomodoro.value.isRunning) return
        pmJob?.cancel()
        val remSec = ceil((pmEndRealtime - SystemClock.elapsedRealtime()) / 1000.0).toInt().coerceAtLeast(0)
        _pomodoro.update { it.copy(isRunning = false, remainingSec = remSec) }
        haptic(10L)
    }

    fun pmReset() {
        pmJob?.cancel()
        _pomodoro.update { it.copy(isRunning = false, remainingSec = it.phase.durationSec) }
        haptic(10L)
    }

    fun pmSwitchPhase(phase: PomodoroPhase) {
        pmJob?.cancel()
        _pomodoro.update { it.copy(phase = phase, isRunning = false, remainingSec = phase.durationSec) }
        haptic(8L)
    }

    companion object {
        private const val MAX_BACK_STACK_SIZE = 50
    }
}
