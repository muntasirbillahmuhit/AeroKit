package com.example.aerokit.ui.screens

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.StopwatchLap
import com.example.aerokit.data.computeLapStatistics
import com.example.aerokit.data.formatCountdownTime
import com.example.aerokit.data.formatStopwatchTime
import com.example.aerokit.notifications.TimerAlarmNotifier
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

private val LAP_BEST_COLOR = Color(0xFF10B981)
private val LAP_SLOW_COLOR = Color(0xFFF59E0B)
private val ALARM_ALERT_COLOR = Color(0xFFEF4444)

@Composable
fun PrecisionTimerScreen(
    initialTab: Int = 0,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var activeTab by rememberSaveable { mutableIntStateOf(initialTab.coerceIn(0, 1)) }

    val stopwatchState by PrecisionTimerEngine.stopwatchState.collectAsStateWithLifecycle()
    val countdownState by PrecisionTimerEngine.countdownState.collectAsStateWithLifecycle()

    var nowRealtimeMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var hasNotificationPermission by remember {
        mutableStateOf(TimerAlarmNotifier.hasNotificationPermission(context))
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
    }

    LaunchedEffect(stopwatchState.isRunning) {
        while (stopwatchState.isRunning) {
            nowRealtimeMs = SystemClock.elapsedRealtime()
            delay(33L)
        }
        nowRealtimeMs = SystemClock.elapsedRealtime()
    }

    LaunchedEffect(countdownState.isRunning) {
        while (countdownState.isRunning) {
            val now = SystemClock.elapsedRealtime()
            nowRealtimeMs = now
            PrecisionTimerEngine.syncCountdownTick(context, now)
            delay(100L)
        }
        nowRealtimeMs = SystemClock.elapsedRealtime()
    }

    val activeTool = if (activeTab == 0) AeroTool.STOPWATCH else AeroTool.TIMER
    val screenTitle = if (activeTab == 0) "Precision Stopwatch" else "Countdown Timer"
    val screenSubtitle = if (activeTab == 0) {
        "Millisecond splits & lap analytics"
    } else {
        "Custom timer & notification alarms"
    }

    val lapStats = remember(stopwatchState.laps) { computeLapStatistics(stopwatchState.laps) }

    ToolScreenScaffold(
        title = screenTitle,
        subtitle = screenSubtitle,
        tool = activeTool,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidGlassChip(
                    label = "Stopwatch",
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_tab_stopwatch")
                )
                LiquidGlassChip(
                    label = "Countdown",
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("timer_tab_countdown")
                )
            }
        }

        if (activeTab == 0) {
            val totalElapsed = stopwatchState.currentElapsedMs(nowRealtimeMs)
            val currentLapElapsed = stopwatchState.currentLapElapsedMs(nowRealtimeMs)

            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    elevated = true,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(220.dp)
                        ) {
                            StopwatchDialCanvas(
                                elapsedMs = totalElapsed,
                                isRunning = stopwatchState.isRunning,
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formatStopwatchTime(totalElapsed),
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 32.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("stopwatch_elapsed_readout")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Lap ${stopwatchState.laps.size + 1}: ${formatStopwatchTime(currentLapElapsed)}",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = FontFamily.Monospace
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { PrecisionTimerEngine.toggleStopwatch() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stopwatch_start_pause"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (stopwatchState.isRunning) "Pause" else if (totalElapsed > 0L) "Resume" else "Start")
                            }
                            FilledTonalButton(
                                onClick = { PrecisionTimerEngine.recordLap() },
                                enabled = totalElapsed > 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stopwatch_lap_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Lap")
                            }
                            OutlinedButton(
                                onClick = { PrecisionTimerEngine.resetStopwatch() },
                                enabled = totalElapsed > 0L || stopwatchState.laps.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stopwatch_reset_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            if (lapStats != null) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "LAP ANALYTICS (${stopwatchState.laps.size})",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    TextButton(
                                        onClick = {
                                            val text = buildLapExportText(stopwatchState.laps)
                                            clipboard.setText(AnnotatedString(text))
                                        }
                                    ) {
                                        Text("Copy")
                                    }
                                    TextButton(
                                        onClick = {
                                            try {
                                                val intent = Intent(Intent.ACTION_SEND).apply {
                                                    type = "text/plain"
                                                    putExtra(Intent.EXTRA_TEXT, buildLapExportText(stopwatchState.laps))
                                                }
                                                context.startActivity(Intent.createChooser(intent, "Share Lap Splits"))
                                            } catch (_: Exception) {}
                                        }
                                    ) {
                                        Text("Share")
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                LapStatChip("Best", formatStopwatchTime(lapStats.fastestMs), LAP_BEST_COLOR, Modifier.weight(1f))
                                LapStatChip("Avg", formatStopwatchTime(lapStats.averageMs), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                                LapStatChip("Slowest", formatStopwatchTime(lapStats.slowestMs), LAP_SLOW_COLOR, Modifier.weight(1f))
                            }
                        }
                    }
                }

                items(stopwatchState.laps, key = { it.lapNumber }) { lap ->
                    val isBest = stopwatchState.laps.size >= 2 && lap.lapNumber == lapStats.fastestLapNumber
                    val isSlowest = stopwatchState.laps.size >= 2 && lap.lapNumber == lapStats.slowestLapNumber
                    LapRowCard(lap = lap, isBest = isBest, isSlowest = isSlowest)
                }
            }
        } else {
            // Countdown Tab
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        tintColor = MaterialTheme.colorScheme.primary,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Allow Timer Alarm Notifications",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Grant notification permission so AeroKit can alert you when your countdown reaches zero.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_notification_permission_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Enable Notifications")
                            }
                        }
                    }
                }
            }

            if (countdownState.alarmTriggered) {
                item {
                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 24.dp,
                        elevated = true,
                        tintColor = ALARM_ALERT_COLOR,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "${countdownState.label} Finished!",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = ALARM_ALERT_COLOR
                            )
                            Text(
                                text = "Countdown reached 00:00.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = { PrecisionTimerEngine.dismissAlarm(context) },
                                    colors = ButtonDefaults.buttonColors(containerColor = ALARM_ALERT_COLOR),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dismiss_alarm_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Dismiss Alarm")
                                }
                                OutlinedButton(
                                    onClick = {
                                        PrecisionTimerEngine.resetCountdown(context)
                                        PrecisionTimerEngine.toggleCountdown(context)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("restart_timer_button"),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Text("Restart")
                                }
                            }
                        }
                    }
                }
            }

            item {
                val presets = remember {
                    listOf(
                        "30s" to 30_000L,
                        "1m" to 60_000L,
                        "3m" to 3 * 60_000L,
                        "5m" to 5 * 60_000L,
                        "10m" to 10 * 60_000L,
                        "15m" to 15 * 60_000L,
                        "25m" to 25 * 60_000L,
                        "45m" to 45 * 60_000L,
                        "1h" to 60 * 60_000L
                    )
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { (label, durationMs) ->
                        LiquidGlassChip(
                            label = label,
                            selected = !countdownState.isRunning &&
                                countdownState.configuredDurationMs == durationMs &&
                                countdownState.remainingMs == durationMs,
                            onClick = { PrecisionTimerEngine.setCountdownDuration(context, durationMs) }
                        )
                    }
                }
            }

            item {
                val progress = if (countdownState.configuredDurationMs > 0L) {
                    (countdownState.remainingMs.toFloat() / countdownState.configuredDurationMs.toFloat()).coerceIn(0f, 1f)
                } else 0f
                val finishTimeLabel = remember(countdownState.isRunning, countdownState.remainingMs) {
                    if (countdownState.isRunning && countdownState.remainingMs > 0L) {
                        val finishEpoch = System.currentTimeMillis() + countdownState.remainingMs
                        "Ends at ${SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(finishEpoch))}"
                    } else {
                        "Set ${formatCountdownTime(countdownState.configuredDurationMs)}"
                    }
                }

                val dialColor by animateColorAsState(
                    targetValue = when {
                        countdownState.alarmTriggered -> ALARM_ALERT_COLOR
                        countdownState.isRunning -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.secondary
                    },
                    label = "countdown_dial_color"
                )

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 28.dp,
                    elevated = true,
                    tintColor = if (countdownState.alarmTriggered) ALARM_ALERT_COLOR else null,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(220.dp)
                        ) {
                            CountdownRingCanvas(
                                progress = progress,
                                ringColor = dialColor,
                                modifier = Modifier.fillMaxSize()
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = formatCountdownTime(countdownState.remainingMs),
                                    style = MaterialTheme.typography.displaySmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = 38.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("countdown_remaining_readout")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = finishTimeLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = { PrecisionTimerEngine.toggleCountdown(context) },
                                enabled = countdownState.remainingMs > 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("countdown_start_pause"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text(if (countdownState.isRunning) "Pause" else "Start")
                            }
                            FilledTonalButton(
                                onClick = { PrecisionTimerEngine.addCountdownTime(context, 60_000L) },
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("+1m")
                            }
                            OutlinedButton(
                                onClick = { PrecisionTimerEngine.resetCountdown(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("countdown_reset_button"),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            if (!countdownState.isRunning) {
                item {
                    val totalSecs = (countdownState.configuredDurationMs / 1000L).toInt()
                    val hrs = totalSecs / 3600
                    val mins = (totalSecs % 3600) / 60
                    val secs = totalSecs % 60

                    fun applyHms(h: Int, m: Int, s: Int) {
                        val clampedH = h.coerceIn(0, 23)
                        val clampedM = m.coerceIn(0, 59)
                        val clampedS = s.coerceIn(0, 59)
                        val total = (clampedH * 3600L + clampedM * 60L + clampedS) * 1000L
                        PrecisionTimerEngine.setCountdownDuration(context, total.coerceAtLeast(1_000L))
                    }

                    LiquidGlassCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 22.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "CUSTOM DURATION",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                DurationUnitStepper(
                                    label = "Hours",
                                    value = hrs,
                                    onIncrement = { applyHms((hrs + 1) % 24, mins, secs) },
                                    onDecrement = { applyHms(if (hrs == 0) 23 else hrs - 1, mins, secs) },
                                    modifier = Modifier.weight(1f)
                                )
                                DurationUnitStepper(
                                    label = "Minutes",
                                    value = mins,
                                    onIncrement = { applyHms(hrs, (mins + 1) % 60, secs) },
                                    onDecrement = { applyHms(hrs, if (mins == 0) 59 else mins - 1, secs) },
                                    modifier = Modifier.weight(1f)
                                )
                                DurationUnitStepper(
                                    label = "Seconds",
                                    value = secs,
                                    onIncrement = { applyHms(hrs, mins, (secs + 5) % 60) },
                                    onDecrement = { applyHms(hrs, mins, (secs + 55) % 60) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 22.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "NOTIFICATION & ALARM OPTIONS",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                        val countdownTags = remember {
                            listOf("Countdown Timer", "Focus", "Cooking", "Workout", "Break")
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            countdownTags.forEach { tag ->
                                LiquidGlassChip(
                                    label = tag,
                                    selected = countdownState.label == tag,
                                    onClick = { PrecisionTimerEngine.updateCountdownLabel(tag) }
                                )
                            }
                        }
                        AlarmOptionSwitchRow(
                            title = "Notification Alert",
                            subtitle = "High-priority completion alert in status bar",
                            checked = countdownState.showNotification,
                            onCheckedChange = { PrecisionTimerEngine.updateAlarmPreferences(showNotification = it) }
                        )
                        AlarmOptionSwitchRow(
                            title = "Alarm Sound",
                            subtitle = "Play system alarm ringtone on completion",
                            checked = countdownState.playSound,
                            onCheckedChange = { PrecisionTimerEngine.updateAlarmPreferences(playSound = it) }
                        )
                        AlarmOptionSwitchRow(
                            title = "Vibration",
                            subtitle = "Haptic alert pulse when timer finishes",
                            checked = countdownState.vibrate,
                            onCheckedChange = { PrecisionTimerEngine.updateAlarmPreferences(vibrate = it) }
                        )
                    }
                }
            }
        }
    }
}

private fun buildLapExportText(laps: List<StopwatchLap>): String {
    val header = "AeroKit Precision Stopwatch Laps\n"
    val body = laps.reversed().joinToString("\n") { lap ->
        "Lap ${lap.lapNumber}: +${formatStopwatchTime(lap.lapDurationMs)}  (Total ${formatStopwatchTime(lap.totalElapsedMs)})"
    }
    return header + body
}

@Composable
private fun StopwatchDialCanvas(
    elapsedMs: Long,
    isRunning: Boolean,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    val tickColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)

    Canvas(modifier = modifier) {
        val stroke = 10.dp.toPx()
        val inset = stroke / 2f + 6.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = track,
            radius = arcSize.width / 2f,
            center = center,
            style = Stroke(width = stroke)
        )

        val secFraction = ((elapsedMs % 60_000L) / 60_000f).coerceIn(0f, 1f)
        if (elapsedMs > 0L) {
            drawArc(
                color = primary,
                startAngle = -90f,
                sweepAngle = 360f * secFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        val rOuter = arcSize.width / 2f - stroke * 0.9f
        val rInner = rOuter - 6.dp.toPx()
        for (i in 0 until 60 step 5) {
            val rad = Math.toRadians((i * 6.0) - 90.0)
            drawLine(
                color = if (i % 15 == 0) primary.copy(alpha = 0.7f) else tickColor,
                start = Offset(center.x + (rInner * cos(rad)).toFloat(), center.y + (rInner * sin(rad)).toFloat()),
                end = Offset(center.x + (rOuter * cos(rad)).toFloat(), center.y + (rOuter * sin(rad)).toFloat()),
                strokeWidth = if (i % 15 == 0) 2.5.dp.toPx() else 1.5.dp.toPx(),
                cap = StrokeCap.Round
            )
        }

        if (elapsedMs > 0L || isRunning) {
            val rad = Math.toRadians((secFraction * 360.0) - 90.0)
            val tip = Offset(
                center.x + ((arcSize.width / 2f) * cos(rad)).toFloat(),
                center.y + ((arcSize.width / 2f) * sin(rad)).toFloat()
            )
            drawCircle(color = Color.White, radius = 5.dp.toPx(), center = tip)
            drawCircle(color = primary, radius = 3.dp.toPx(), center = tip)
        }
    }
}

@Composable
private fun CountdownRingCanvas(
    progress: Float,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    val track = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
    Canvas(modifier = modifier) {
        val stroke = 12.dp.toPx()
        val inset = stroke / 2f + 6.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val center = Offset(size.width / 2f, size.height / 2f)

        drawCircle(
            color = track,
            radius = arcSize.width / 2f,
            center = center,
            style = Stroke(width = stroke)
        )
        if (progress > 0f) {
            drawArc(
                color = ringColor,
                startAngle = -90f,
                sweepAngle = 360f * progress.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }
    }
}

@Composable
private fun LapStatChip(
    label: String,
    value: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = color.copy(alpha = 0.12f)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = color)
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun LapRowCard(
    lap: StopwatchLap,
    isBest: Boolean,
    isSlowest: Boolean
) {
    val badgeColor = when {
        isBest -> LAP_BEST_COLOR
        isSlowest -> LAP_SLOW_COLOR
        else -> null
    }
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        tintColor = badgeColor,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "#${lap.lapNumber}",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                if (isBest || isSlowest) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = (badgeColor ?: Color.Gray).copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isBest) "BEST" else "SLOWEST",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = badgeColor ?: Color.Gray,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${formatStopwatchTime(lap.lapDurationMs)}",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    ),
                    color = badgeColor ?: MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Total ${formatStopwatchTime(lap.totalElapsedMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = FontFamily.Monospace),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun DurationUnitStepper(
    label: String,
    value: Int,
    onIncrement: () -> Unit,
    onDecrement: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(vertical = 8.dp, horizontal = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FilledTonalButton(
                onClick = onIncrement,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("+", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            Text(
                text = String.format(Locale.US, "%02d", value),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            )
            OutlinedButton(
                onClick = onDecrement,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("-", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
        }
    }
}

@Composable
private fun AlarmOptionSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold))
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(modifier = Modifier.width(12.dp))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
