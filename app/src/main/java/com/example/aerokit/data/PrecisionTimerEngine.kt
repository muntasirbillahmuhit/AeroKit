package com.example.aerokit.data

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.example.aerokit.notifications.TimerAlarmNotifier
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import kotlin.math.abs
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
    val startedWallClockMs: Long = 0L,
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
    val endWallClockMs: Long = 0L,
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
    private const val TAG = "PrecisionTimerEngine"
    const val PREFS_NAME = "aerokit_timer_prefs"

    private const val KEY_SW_RUNNING = "sw_is_running"
    private const val KEY_SW_ACCUMULATED = "sw_accumulated_ms"
    private const val KEY_SW_STARTED_RT = "sw_started_realtime_ms"
    private const val KEY_SW_STARTED_WALL = "sw_started_wall_ms"
    private const val KEY_SW_LAPS = "sw_laps_json"

    private const val KEY_CD_CONFIGURED = "cd_configured_ms"
    private const val KEY_CD_REMAINING = "cd_remaining_ms"
    private const val KEY_CD_RUNNING = "cd_is_running"
    private const val KEY_CD_END_RT = "cd_end_realtime_ms"
    private const val KEY_CD_END_WALL = "cd_end_wall_ms"
    private const val KEY_CD_TRIGGERED = "cd_alarm_triggered"
    private const val KEY_CD_LABEL = "cd_label"
    private const val KEY_CD_SOUND = "cd_play_sound"
    private const val KEY_CD_VIBRATE = "cd_vibrate"
    private const val KEY_CD_NOTIFY = "cd_show_notification"

    private val _stopwatchState = MutableStateFlow(StopwatchState())
    val stopwatchState: StateFlow<StopwatchState> = _stopwatchState.asStateFlow()

    private val _countdownState = MutableStateFlow(CountdownState())
    val countdownState: StateFlow<CountdownState> = _countdownState.asStateFlow()

    @Volatile
    private var isLoaded = false

    @Volatile
    private var appContext: Context? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun ensureLoaded(
        context: Context,
        nowRealtimeMs: Long = SystemClock.elapsedRealtime(),
        nowWallClockMs: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext
        appContext = appCtx
        if (isLoaded) return
        synchronized(this) {
            if (isLoaded) return
            loadFromPrefsLocked(appCtx, isExplicitReboot = false, nowRealtimeMs = nowRealtimeMs, nowWallClockMs = nowWallClockMs)
            isLoaded = true
        }
    }

    fun restoreAfterBootOrPackageUpdate(
        context: Context,
        isReboot: Boolean,
        nowRealtimeMs: Long = SystemClock.elapsedRealtime(),
        nowWallClockMs: Long = System.currentTimeMillis()
    ) {
        val appCtx = context.applicationContext
        appContext = appCtx
        synchronized(this) {
            loadFromPrefsLocked(appCtx, isExplicitReboot = isReboot, nowRealtimeMs = nowRealtimeMs, nowWallClockMs = nowWallClockMs)
            isLoaded = true
        }
    }

    @VisibleForTesting
    fun resetForTesting(context: Context? = null) {
        synchronized(this) {
            isLoaded = false
            context?.applicationContext?.let {
                appContext = it
                prefs(it).edit().clear().commit()
            } ?: run {
                appContext = null
            }
            _stopwatchState.value = StopwatchState()
            _countdownState.value = CountdownState()
        }
    }

    private fun loadFromPrefsLocked(
        context: Context,
        isExplicitReboot: Boolean,
        nowRealtimeMs: Long,
        nowWallClockMs: Long
    ) {
        val p = prefs(context)

        // Restore Stopwatch
        val swRunning = p.getBoolean(KEY_SW_RUNNING, false)
        var swAccumulated = p.getLong(KEY_SW_ACCUMULATED, 0L).coerceAtLeast(0L)
        var swStartedRt = p.getLong(KEY_SW_STARTED_RT, 0L).coerceAtLeast(0L)
        var swStartedWall = p.getLong(KEY_SW_STARTED_WALL, 0L).coerceAtLeast(0L)
        val laps = deserializeLaps(p.getString(KEY_SW_LAPS, null))

        if (swRunning) {
            val rebootDetected = isExplicitReboot ||
                hasDeviceRebooted(swStartedRt, swStartedWall, nowRealtimeMs, nowWallClockMs)
            if (rebootDetected && swStartedWall > 0L) {
                val wallDelta = (nowWallClockMs - swStartedWall).coerceAtLeast(0L)
                swAccumulated += wallDelta
                swStartedRt = nowRealtimeMs
                swStartedWall = nowWallClockMs
            } else if (swStartedRt <= 0L) {
                swStartedRt = nowRealtimeMs
                swStartedWall = nowWallClockMs
            }
        }

        val restoredStopwatch = StopwatchState(
            isRunning = swRunning,
            accumulatedMs = swAccumulated,
            startedRealtimeMs = swStartedRt,
            startedWallClockMs = swStartedWall,
            laps = laps
        )
        _stopwatchState.value = restoredStopwatch
        if (swRunning) {
            persistStopwatch(context, restoredStopwatch)
        }

        // Restore Countdown
        val defaultMs = 5 * 60 * 1000L
        val cdConfigured = p.getLong(KEY_CD_CONFIGURED, defaultMs).coerceIn(1_000L, 99 * 3600 * 1000L)
        var cdRemaining = p.getLong(KEY_CD_REMAINING, cdConfigured).coerceAtLeast(0L)
        var cdRunning = p.getBoolean(KEY_CD_RUNNING, false)
        var cdEndRt = p.getLong(KEY_CD_END_RT, 0L).coerceAtLeast(0L)
        var cdEndWall = p.getLong(KEY_CD_END_WALL, 0L).coerceAtLeast(0L)
        var cdTriggered = p.getBoolean(KEY_CD_TRIGGERED, false)
        val cdLabel = p.getString(KEY_CD_LABEL, "Countdown Timer") ?: "Countdown Timer"
        val cdSound = p.getBoolean(KEY_CD_SOUND, true)
        val cdVibrate = p.getBoolean(KEY_CD_VIBRATE, true)
        val cdNotify = p.getBoolean(KEY_CD_NOTIFY, true)

        var shouldTriggerOnRestore = false
        var shouldRescheduleOnRestore = false

        if (cdRunning) {
            val rebootDetected = isExplicitReboot ||
                hasDeviceRebooted(cdEndRt, cdEndWall, nowRealtimeMs, nowWallClockMs)
            val remainingAfterRestore = if (rebootDetected && cdEndWall > 0L) {
                (cdEndWall - nowWallClockMs).coerceAtLeast(0L)
            } else if (cdEndRt > 0L) {
                computeRemainingMs(cdEndRt, nowRealtimeMs)
            } else {
                cdRemaining
            }

            if (remainingAfterRestore == 0L) {
                cdRunning = false
                cdRemaining = 0L
                cdEndRt = 0L
                cdEndWall = 0L
                cdTriggered = true
                shouldTriggerOnRestore = true
            } else {
                cdRemaining = remainingAfterRestore
                if (rebootDetected || cdEndRt <= 0L) {
                    cdEndRt = nowRealtimeMs + remainingAfterRestore
                    cdEndWall = nowWallClockMs + remainingAfterRestore
                }
                shouldRescheduleOnRestore = true
            }
        }

        val restoredCountdown = CountdownState(
            configuredDurationMs = cdConfigured,
            remainingMs = cdRemaining,
            isRunning = cdRunning,
            endRealtimeMs = cdEndRt,
            endWallClockMs = cdEndWall,
            alarmTriggered = cdTriggered,
            label = cdLabel,
            playSound = cdSound,
            vibrate = cdVibrate,
            showNotification = cdNotify
        )
        _countdownState.value = restoredCountdown
        persistCountdown(context, restoredCountdown)

        if (shouldRescheduleOnRestore) {
            TimerAlarmNotifier.scheduleBackupAlarm(
                context = context,
                triggerAtElapsedRealtimeMs = restoredCountdown.endRealtimeMs,
                label = restoredCountdown.label,
                playSound = restoredCountdown.playSound,
                vibrate = restoredCountdown.vibrate,
                showNotification = restoredCountdown.showNotification
            )
        } else if (shouldTriggerOnRestore) {
            TimerAlarmNotifier.cancelBackupAlarm(context)
            TimerAlarmNotifier.triggerAlarm(
                context = context,
                label = restoredCountdown.label,
                playSound = restoredCountdown.playSound,
                vibrate = restoredCountdown.vibrate,
                showNotification = restoredCountdown.showNotification
            )
        }
    }

    private fun hasDeviceRebooted(
        savedRealtimeMs: Long,
        savedWallClockMs: Long,
        nowRealtimeMs: Long,
        nowWallClockMs: Long
    ): Boolean {
        if (savedRealtimeMs <= 0L || savedWallClockMs <= 0L) return false
        val savedBootEpoch = savedWallClockMs - savedRealtimeMs
        val currentBootEpoch = nowWallClockMs - nowRealtimeMs
        // If boot epoch shifted by more than 10 seconds, a reboot likely happened
        return abs(currentBootEpoch - savedBootEpoch) > 10_000L
    }

    // --- Stopwatch Controls ---

    fun toggleStopwatch(
        nowRealtimeMs: Long = SystemClock.elapsedRealtime(),
        context: Context? = null,
        nowWallClockMs: Long = System.currentTimeMillis()
    ) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) ensureLoaded(ctx, nowRealtimeMs, nowWallClockMs)

        _stopwatchState.update { state ->
            val next = if (state.isRunning) {
                val elapsed = state.currentElapsedMs(nowRealtimeMs)
                state.copy(isRunning = false, accumulatedMs = elapsed, startedWallClockMs = 0L)
            } else {
                state.copy(
                    isRunning = true,
                    startedRealtimeMs = nowRealtimeMs,
                    startedWallClockMs = nowWallClockMs
                )
            }
            if (ctx != null) persistStopwatch(ctx, next)
            next
        }
    }

    fun recordLap(
        nowRealtimeMs: Long = SystemClock.elapsedRealtime(),
        context: Context? = null
    ) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) ensureLoaded(ctx, nowRealtimeMs)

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
            val next = state.copy(laps = listOf(nextLap) + state.laps)
            if (ctx != null) persistStopwatch(ctx, next)
            next
        }
    }

    fun resetStopwatch(context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) ensureLoaded(ctx)
        val next = StopwatchState()
        _stopwatchState.value = next
        if (ctx != null) persistStopwatch(ctx, next)
    }

    // --- Countdown Controls ---

    fun setCountdownDuration(context: Context, durationMs: Long) {
        ensureLoaded(context)
        val safeMs = durationMs.coerceIn(1_000L, 99 * 3600 * 1000L)
        TimerAlarmNotifier.cancelBackupAlarm(context)
        TimerAlarmNotifier.stopAlarm(context)
        _countdownState.update {
            val next = it.copy(
                configuredDurationMs = safeMs,
                remainingMs = safeMs,
                isRunning = false,
                endRealtimeMs = 0L,
                endWallClockMs = 0L,
                alarmTriggered = false
            )
            persistCountdown(context, next)
            next
        }
    }

    fun updateCountdownLabel(label: String, context: Context? = null) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) ensureLoaded(ctx)
        _countdownState.update {
            val next = it.copy(label = label)
            if (ctx != null) persistCountdown(ctx, next)
            next
        }
    }

    fun updateAlarmPreferences(
        playSound: Boolean? = null,
        vibrate: Boolean? = null,
        showNotification: Boolean? = null,
        context: Context? = null
    ) {
        val ctx = context?.applicationContext ?: appContext
        if (ctx != null) ensureLoaded(ctx)
        _countdownState.update {
            val next = it.copy(
                playSound = playSound ?: it.playSound,
                vibrate = vibrate ?: it.vibrate,
                showNotification = showNotification ?: it.showNotification
            )
            if (ctx != null) persistCountdown(ctx, next)
            next
        }
    }

    fun toggleCountdown(
        context: Context,
        nowRealtimeMs: Long = SystemClock.elapsedRealtime(),
        nowWallClockMs: Long = System.currentTimeMillis()
    ) {
        ensureLoaded(context, nowRealtimeMs, nowWallClockMs)
        val current = _countdownState.value
        if (current.isRunning) {
            val rem = computeRemainingMs(current.endRealtimeMs, nowRealtimeMs)
            TimerAlarmNotifier.cancelBackupAlarm(context)
            _countdownState.update {
                val next = it.copy(
                    isRunning = false,
                    remainingMs = rem,
                    endRealtimeMs = 0L,
                    endWallClockMs = 0L
                )
                persistCountdown(context, next)
                next
            }
        } else {
            if (current.remainingMs <= 0L) return
            TimerAlarmNotifier.stopAlarm(context)
            val endRealtime = nowRealtimeMs + current.remainingMs
            val endWallClock = nowWallClockMs + current.remainingMs
            TimerAlarmNotifier.scheduleBackupAlarm(
                context = context,
                triggerAtElapsedRealtimeMs = endRealtime,
                label = current.label,
                playSound = current.playSound,
                vibrate = current.vibrate,
                showNotification = current.showNotification
            )
            _countdownState.update {
                val next = it.copy(
                    isRunning = true,
                    endRealtimeMs = endRealtime,
                    endWallClockMs = endWallClock,
                    alarmTriggered = false
                )
                persistCountdown(context, next)
                next
            }
        }
    }

    fun addCountdownTime(
        context: Context,
        extraMs: Long,
        nowRealtimeMs: Long = SystemClock.elapsedRealtime(),
        nowWallClockMs: Long = System.currentTimeMillis()
    ) {
        ensureLoaded(context, nowRealtimeMs, nowWallClockMs)
        _countdownState.update { state ->
            val currentRem = if (state.isRunning) {
                computeRemainingMs(state.endRealtimeMs, nowRealtimeMs)
            } else {
                state.remainingMs
            }
            val nextRem = (currentRem + extraMs).coerceIn(1_000L, 99 * 3600 * 1000L)
            val nextConfig = maxOf(state.configuredDurationMs, nextRem)
            val nextEnd = if (state.isRunning) nowRealtimeMs + nextRem else 0L
            val nextEndWall = if (state.isRunning) nowWallClockMs + nextRem else 0L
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
            val next = state.copy(
                configuredDurationMs = nextConfig,
                remainingMs = nextRem,
                endRealtimeMs = nextEnd,
                endWallClockMs = nextEndWall,
                alarmTriggered = false
            )
            persistCountdown(context, next)
            next
        }
    }

    fun resetCountdown(context: Context) {
        ensureLoaded(context)
        TimerAlarmNotifier.cancelBackupAlarm(context)
        TimerAlarmNotifier.stopAlarm(context)
        _countdownState.update {
            val next = it.copy(
                remainingMs = it.configuredDurationMs,
                isRunning = false,
                endRealtimeMs = 0L,
                endWallClockMs = 0L,
                alarmTriggered = false
            )
            persistCountdown(context, next)
            next
        }
    }

    fun syncCountdownTick(context: Context, nowRealtimeMs: Long = SystemClock.elapsedRealtime()) {
        ensureLoaded(context, nowRealtimeMs)
        val state = _countdownState.value
        if (!state.isRunning) return
        val rem = computeRemainingMs(state.endRealtimeMs, nowRealtimeMs)
        if (rem == 0L) {
            TimerAlarmNotifier.cancelBackupAlarm(context)
            _countdownState.update {
                val next = it.copy(
                    remainingMs = 0L,
                    isRunning = false,
                    endRealtimeMs = 0L,
                    endWallClockMs = 0L,
                    alarmTriggered = true
                )
                persistCountdown(context, next)
                next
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

    fun markCountdownFinishedFromAlarm(context: Context) {
        ensureLoaded(context)
        _countdownState.update { state ->
            val next = state.copy(
                remainingMs = 0L,
                isRunning = false,
                endRealtimeMs = 0L,
                endWallClockMs = 0L,
                alarmTriggered = true
            )
            persistCountdown(context, next)
            next
        }
    }

    fun dismissAlarm(context: Context) {
        ensureLoaded(context)
        TimerAlarmNotifier.stopAlarm(context)
        _countdownState.update {
            val next = it.copy(alarmTriggered = false)
            persistCountdown(context, next)
            next
        }
    }

    // --- Persistence Helpers ---

    private fun persistStopwatch(context: Context, state: StopwatchState) {
        val arr = JSONArray()
        for (lap in state.laps) {
            arr.put(
                JSONObject().apply {
                    put("lapNumber", lap.lapNumber)
                    put("lapDurationMs", lap.lapDurationMs)
                    put("totalElapsedMs", lap.totalElapsedMs)
                }
            )
        }
        prefs(context).edit()
            .putBoolean(KEY_SW_RUNNING, state.isRunning)
            .putLong(KEY_SW_ACCUMULATED, state.accumulatedMs)
            .putLong(KEY_SW_STARTED_RT, state.startedRealtimeMs)
            .putLong(KEY_SW_STARTED_WALL, state.startedWallClockMs)
            .putString(KEY_SW_LAPS, arr.toString())
            .apply()
    }

    private fun deserializeLaps(raw: String?): List<StopwatchLap> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        StopwatchLap(
                            lapNumber = obj.getInt("lapNumber"),
                            lapDurationMs = obj.getLong("lapDurationMs"),
                            totalElapsedMs = obj.getLong("totalElapsedMs")
                        )
                    )
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse persisted stopwatch laps", e)
            emptyList()
        }
    }

    private fun persistCountdown(context: Context, state: CountdownState) {
        prefs(context).edit()
            .putLong(KEY_CD_CONFIGURED, state.configuredDurationMs)
            .putLong(KEY_CD_REMAINING, state.remainingMs)
            .putBoolean(KEY_CD_RUNNING, state.isRunning)
            .putLong(KEY_CD_END_RT, state.endRealtimeMs)
            .putLong(KEY_CD_END_WALL, state.endWallClockMs)
            .putBoolean(KEY_CD_TRIGGERED, state.alarmTriggered)
            .putString(KEY_CD_LABEL, state.label)
            .putBoolean(KEY_CD_SOUND, state.playSound)
            .putBoolean(KEY_CD_VIBRATE, state.vibrate)
            .putBoolean(KEY_CD_NOTIFY, state.showNotification)
            .apply()
    }
}
