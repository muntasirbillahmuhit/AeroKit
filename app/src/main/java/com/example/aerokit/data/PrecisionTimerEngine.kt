package com.example.aerokit.data

import android.content.Context
import android.os.SystemClock
import com.example.aerokit.notifications.TimerAlarmNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import kotlin.math.ceil

data class StopwatchLap(
    val lapNumber: Int,
    val lapDurationMs: Long,
    val totalElapsedMs: Long
)

data class LapStatistics(
    val fastestLapNumber: Int,
    val slowestLapNumber: Int,
    val fastestMs: Long,
    val slowestMs: Long,
    val averageMs: Long
)

data class StopwatchState(
    val isRunning: Boolean = false,
    val accumulatedMs: Long = 0L,
    val startedRealtimeMs: Long = 0L,
    val laps: List<StopwatchLap> = emptyList()
) {
    fun currentElapsedMs(nowRealtimeMs: Long = SystemClock.elapsedRealtime()): Long {
        return if (isRunning) {
            accumulatedMs + (nowRealtimeMs - startedRealtimeMs).coerceAtLeast(0L)
        } else {
            accumulatedMs
        }
    }

    fun currentLapElapsedMs(nowRealtimeMs: Long = SystemClock.elapsedRealtime()): Long {
        val total = currentElapsedMs(nowRealtimeMs)
        val lastTotal = laps.firstOrNull()?.totalElapsedMs ?: 0L
        return (total - lastTotal).coerceAtLeast(0L)
    }
}

data class CountdownState(
    val configuredDurationMs: Long = 5 * 60 * 1000L,
    val remainingMs: Long = 5 * 60 * 1000L,
    val isRunning: Boolean = false,
    val endRealtimeMs: Long = 0L,
    val alarmTriggered: Boolean = false,
    val label: String = "Countdown Timer",
    val playSound: Boolean = true,
    val vibrate: Boolean = true,
    val showNotification: Boolean = true
)

fun formatStopwatchTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = safeMs / 1000L
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    val centis = (safeMs % 1000L) / 10L
    return if (hours > 0L) {
        String.format(Locale.US, "%d:%02d:%02d.%02d", hours, minutes, seconds, centis)
    } else {
        String.format(Locale.US, "%02d:%02d.%02d", minutes, seconds, centis)
    }
}

fun formatCountdownTime(ms: Long): String {
    val safeMs = ms.coerceAtLeast(0L)
    val totalSeconds = ceil(safeMs / 1000.0).toLong()
    val hours = totalSeconds / 3600L
    val minutes = (totalSeconds % 3600L) / 60L
    val seconds = totalSeconds % 60L
    return if (hours > 0L) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}

fun computeRemainingMs(endRealtimeMs: Long, nowRealtimeMs: Long): Long {
    return (endRealtimeMs - nowRealtimeMs).coerceAtLeast(0L)
}

fun computeLapStatistics(laps: List<StopwatchLap>): LapStatistics? {
    if (laps.isEmpty()) return null
    var fastest = laps.first()
    var slowest = laps.first()
    var sum = 0L
    for (lap in laps) {
        sum += lap.lapDurationMs
        if (lap.lapDurationMs < fastest.lapDurationMs) fastest = lap
        if (lap.lapDurationMs > slowest.lapDurationMs) slowest = lap
    }
    return LapStatistics(
        fastestLapNumber = fastest.lapNumber,
        slowestLapNumber = slowest.lapNumber,
        fastestMs = fastest.lapDurationMs,
        slowestMs = slowest.lapDurationMs,
        averageMs = sum / laps.size
    )
}

object PrecisionTimerEngine {

    private val _stopwatchState = MutableStateFlow(StopwatchState())
    val stopwatchState: StateFlow<StopwatchState> = _stopwatchState.asStateFlow()

    private val _countdownState = MutableStateFlow(CountdownState())
    val countdownState: StateFlow<CountdownState> = _countdownState.asStateFlow()

    // --- Stopwatch Controls ---

    fun toggleStopwatch(nowRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        _stopwatchState.update { state ->
            if (state.isRunning) {
                val elapsed = state.currentElapsedMs(nowRealtimeMs)
                state.copy(isRunning = false, accumulatedMs = elapsed)
            } else {
                state.copy(isRunning = true, startedRealtimeMs = nowRealtimeMs)
            }
        }
    }

    fun recordLap(nowRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        _stopwatchState.update { state ->
            val total = state.currentElapsedMs(nowRealtimeMs)
            if (total <= 0L) return@update state
            val prevTotal = state.laps.firstOrNull()?.totalElapsedMs ?: 0L
            val split = (total - prevTotal).coerceAtLeast(0L)
            val nextLap = StopwatchLap(
                lapNumber = state.laps.size + 1,
                lapDurationMs = split,
                totalElapsedMs = total
            )
            state.copy(laps = listOf(nextLap) + state.laps)
        }
    }

    fun resetStopwatch() {
        _stopwatchState.value = StopwatchState()
    }

    // --- Countdown Controls ---

    fun setCountdownDuration(context: Context, durationMs: Long) {
        val safeMs = durationMs.coerceIn(1_000L, 99 * 3600 * 1000L)
        TimerAlarmNotifier.cancelBackupAlarm(context)
        TimerAlarmNotifier.stopAlarm(context)
        _countdownState.update {
            it.copy(
                configuredDurationMs = safeMs,
                remainingMs = safeMs,
                isRunning = false,
                endRealtimeMs = 0L,
                alarmTriggered = false
            )
        }
    }

    fun updateCountdownLabel(label: String) {
        _countdownState.update { it.copy(label = label) }
    }

    fun updateAlarmPreferences(
        playSound: Boolean? = null,
        vibrate: Boolean? = null,
        showNotification: Boolean? = null
    ) {
        _countdownState.update {
            it.copy(
                playSound = playSound ?: it.playSound,
                vibrate = vibrate ?: it.vibrate,
                showNotification = showNotification ?: it.showNotification
            )
        }
    }

    fun toggleCountdown(context: Context, nowRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        val current = _countdownState.value
        if (current.isRunning) {
            val rem = computeRemainingMs(current.endRealtimeMs, nowRealtimeMs)
            TimerAlarmNotifier.cancelBackupAlarm(context)
            _countdownState.update {
                it.copy(isRunning = false, remainingMs = rem)
            }
        } else {
            if (current.remainingMs <= 0L) return
            TimerAlarmNotifier.stopAlarm(context)
            val endRealtime = nowRealtimeMs + current.remainingMs
            TimerAlarmNotifier.scheduleBackupAlarm(
                context = context,
                triggerAtElapsedRealtimeMs = endRealtime,
                label = current.label,
                playSound = current.playSound,
                vibrate = current.vibrate,
                showNotification = current.showNotification
            )
            _countdownState.update {
                it.copy(
                    isRunning = true,
                    endRealtimeMs = endRealtime,
                    alarmTriggered = false
                )
            }
        }
    }

    fun addCountdownTime(context: Context, extraMs: Long, nowRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        _countdownState.update { state ->
            val currentRem = if (state.isRunning) {
                computeRemainingMs(state.endRealtimeMs, nowRealtimeMs)
            } else {
                state.remainingMs
            }
            val nextRem = (currentRem + extraMs).coerceIn(1_000L, 99 * 3600 * 1000L)
            val nextConfig = maxOf(state.configuredDurationMs, nextRem)
            val nextEnd = if (state.isRunning) nowRealtimeMs + nextRem else 0L
            if (state.isRunning) {
                TimerAlarmNotifier.scheduleBackupAlarm(
                    context = context,
                    triggerAtElapsedRealtimeMs = nextEnd,
                    label = state.label,
                    playSound = state.playSound,
                    vibrate = state.vibrate,
                    showNotification = state.showNotification
                )
            }
            state.copy(
                configuredDurationMs = nextConfig,
                remainingMs = nextRem,
                endRealtimeMs = nextEnd,
                alarmTriggered = false
            )
        }
    }

    fun resetCountdown(context: Context) {
        TimerAlarmNotifier.cancelBackupAlarm(context)
        TimerAlarmNotifier.stopAlarm(context)
        _countdownState.update {
            it.copy(
                remainingMs = it.configuredDurationMs,
                isRunning = false,
                endRealtimeMs = 0L,
                alarmTriggered = false
            )
        }
    }

    fun syncCountdownTick(context: Context, nowRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        val state = _countdownState.value
        if (!state.isRunning) return
        val rem = computeRemainingMs(state.endRealtimeMs, nowRealtimeMs)
        if (rem == 0L) {
            TimerAlarmNotifier.cancelBackupAlarm(context)
            _countdownState.update {
                it.copy(
                    remainingMs = 0L,
                    isRunning = false,
                    alarmTriggered = true
                )
            }
            TimerAlarmNotifier.triggerAlarm(
                context = context,
                label = state.label,
                playSound = state.playSound,
                vibrate = state.vibrate,
                showNotification = state.showNotification
            )
        } else {
            _countdownState.update { it.copy(remainingMs = rem) }
        }
    }

    fun dismissAlarm(context: Context) {
        TimerAlarmNotifier.stopAlarm(context)
        _countdownState.update { it.copy(alarmTriggered = false) }
    }
}
