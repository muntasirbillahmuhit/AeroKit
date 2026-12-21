package com.example.aerokit.ui.screens

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroReportExporter
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.StopwatchLap
import com.example.aerokit.data.computeLapStatistics
import com.example.aerokit.data.formatCountdownTime
import com.example.aerokit.data.formatStopwatchTime
import com.example.aerokit.notifications.TimerAlarmNotifier
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.util.findHostActivity
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroReportExportDialog
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun PrecisionTimerScreen(
    initialTab: Int = 0,
    onBackClick: () -> Unit
) {
    if (initialTab == 0) {
        PrecisionStopwatchContent(onBackClick = onBackClick)
    } else {
        CountdownTimerContent(onBackClick = onBackClick)
    }
}

@Composable
private fun PrecisionStopwatchContent(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val palette = AeroThemeTokens.palette

    var showLapExportDialog by remember { mutableStateOf(false) }
    val stopwatchState by PrecisionTimerEngine.stopwatchState.collectAsStateWithLifecycle()
    var nowRealtimeMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }

    LaunchedEffect(context) {
        PrecisionTimerEngine.ensureLoaded(context)
    }

    LaunchedEffect(stopwatchState.isRunning) {
        while (stopwatchState.isRunning) {
            nowRealtimeMs = SystemClock.elapsedRealtime()
            delay(33L)
        }
        nowRealtimeMs = SystemClock.elapsedRealtime()
    }

    val lapStats = remember(stopwatchState.laps) { computeLapStatistics(stopwatchState.laps) }

    if (showLapExportDialog && stopwatchState.laps.isNotEmpty()) {
        val snapshotLaps = remember(showLapExportDialog) { stopwatchState.laps }
        val snapshotTotalMs = remember(showLapExportDialog) { stopwatchState.currentElapsedMs(nowRealtimeMs) }
        AeroReportExportDialog(
            title = "Stopwatch Laps (${snapshotLaps.size})",
            onDismissRequest = { showLapExportDialog = false },
            generatePayload = { format ->
                AeroReportExporter.generateStopwatchExport(
                    laps = snapshotLaps,
                    format = format,
                    totalElapsedMs = snapshotTotalMs
                )
            }
        )
    }

    ToolScreenScaffold(
        title = "Precision Stopwatch",
        subtitle = "Millisecond splits & lap analytics",
        tool = AeroTool.STOPWATCH,
        onBackClick = onBackClick
    ) {
        run {
            val totalElapsed = stopwatchState.currentElapsedMs(nowRealtimeMs)
            val currentLapElapsed = stopwatchState.currentLapElapsedMs(nowRealtimeMs)

            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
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
                                        fontFamily = AeroMonoFontFamily,
                                        fontSize = 32.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.textPrimary,
                                    modifier = Modifier.testTag("stopwatch_elapsed_readout")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "LAP ${stopwatchState.laps.size + 1}: ${formatStopwatchTime(currentLapElapsed)}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (stopwatchState.isRunning) palette.accent else palette.textSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = { PrecisionTimerEngine.toggleStopwatch(context = context) },
                                useAccent = stopwatchState.isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stopwatch_start_pause")
                            ) {
                                Text(if (stopwatchState.isRunning) "Pause" else if (totalElapsed > 0L) "Resume" else "Start")
                            }
                            AeroSecondaryButton(
                                onClick = { PrecisionTimerEngine.recordLap(context = context) },
                                enabled = totalElapsed > 0L,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stopwatch_lap_button")
                            ) {
                                Text("Lap")
                            }
                            AeroSecondaryButton(
                                onClick = { PrecisionTimerEngine.resetStopwatch(context = context) },
                                enabled = totalElapsed > 0L || stopwatchState.laps.isNotEmpty(),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("stopwatch_reset_button")
                            ) {
                                Text("Reset")
                            }
                        }
                    }
                }
            }

            if (lapStats != null) {
                item {
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = palette.textSecondary
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                                    TextButton(
                                        onClick = {
                                            AeroHaptics.click(context)
                                            clipboard.setText(AnnotatedString(buildLapExportText(stopwatchState.laps)))
                                        },
                                        modifier = Modifier.testTag("stopwatch_copy_laps_button")
                                    ) {
                                        Text("Copy", color = palette.textPrimary)
                                    }
                                    TextButton(
                                        onClick = {
                                            AeroHaptics.click(context)
                                            showLapExportDialog = true
                                        },
                                        modifier = Modifier.testTag("stopwatch_export_laps_button")
                                    ) {
                                        Text(
                                            text = "Export",
                                            color = palette.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AeroStatBox(
                                    label = "Best",
                                    value = formatStopwatchTime(lapStats.fastestMs),
                                    modifier = Modifier.weight(1f)
                                )
                                AeroStatBox(
                                    label = "Avg",
                                    value = formatStopwatchTime(lapStats.averageMs),
                                    modifier = Modifier.weight(1f)
                                )
                                AeroStatBox(
                                    label = "Slowest",
                                    value = formatStopwatchTime(lapStats.slowestMs),
                                    highlightAccent = true,
                                    modifier = Modifier.weight(1f)
                                )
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
        }
    }
}

@Composable
private fun CountdownTimerContent(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette

    val countdownState by PrecisionTimerEngine.countdownState.collectAsStateWithLifecycle()

    var nowRealtimeMs by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) }
    var hasNotificationPermission by remember {
        mutableStateOf(TimerAlarmNotifier.hasNotificationPermission(context))
    }
    var canScheduleExactAlarms by remember {
        mutableStateOf(TimerAlarmNotifier.canScheduleExactAlarms(context))
    }

    LaunchedEffect(context) {
        PrecisionTimerEngine.ensureLoaded(context)
        canScheduleExactAlarms = TimerAlarmNotifier.canScheduleExactAlarms(context)
        hasNotificationPermission = TimerAlarmNotifier.hasNotificationPermission(context)
    }

    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    val activity = remember(context) { context.findHostActivity() }
    var notifSnapshot by remember {
        mutableStateOf(
            com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                context = context,
                requirement = com.example.aerokit.permissions.SmartPermissionManager.notificationRequirement,
                activity = activity
            )
        )
    }

    androidx.compose.runtime.DisposableEffect(lifecycleOwner, context) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                notifSnapshot = com.example.aerokit.permissions.SmartPermissionManager.evaluateSnapshot(
                    context = context,
                    requirement = com.example.aerokit.permissions.SmartPermissionManager.notificationRequirement,
                    activity = activity
                )
                hasNotificationPermission = TimerAlarmNotifier.hasNotificationPermission(context)
                canScheduleExactAlarms = TimerAlarmNotifier.canScheduleExactAlarms(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifSnapshot = com.example.aerokit.permissions.SmartPermissionManager.recordPermissionResult(
            context = context,
            requirement = com.example.aerokit.permissions.SmartPermissionManager.notificationRequirement,
            results = mapOf(Manifest.permission.POST_NOTIFICATIONS to granted),
            activity = activity
        )
        hasNotificationPermission = granted
    }

    val exactAlarmSettingsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) {
        canScheduleExactAlarms = TimerAlarmNotifier.canScheduleExactAlarms(context)
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            com.example.aerokit.permissions.SmartPermissionManager.shouldAutoRequestOnFirstUse(
                context = context,
                requirement = com.example.aerokit.permissions.SmartPermissionManager.notificationRequirement,
                activity = activity
            )
        ) {
            if (com.example.aerokit.permissions.SmartPermissionManager.tryBeginRequest(
                    com.example.aerokit.permissions.SmartPermissionManager.KEY_NOTIFICATIONS
                )
            ) {
                runCatching {
                    notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }.onFailure {
                    com.example.aerokit.permissions.SmartPermissionManager.endRequest(
                        com.example.aerokit.permissions.SmartPermissionManager.KEY_NOTIFICATIONS
                    )
                }
            }
        }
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

    ToolScreenScaffold(
        title = "Countdown Timer",
        subtitle = "Custom timer & notification alarms",
        tool = AeroTool.TIMER,
        onBackClick = onBackClick
    ) {
        run {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotificationPermission) {
                item {
                    val openSettingsInstead = notifSnapshot.isPermanentlyDenied
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Allow Timer Alarm Notifications",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = if (openSettingsInstead) {
                                    "Notifications are disabled in Android Settings. Open Settings to receive alerts when your countdown reaches zero."
                                } else {
                                    "Grant notification permission so AeroKit can alert you when your countdown reaches zero."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            AeroPrimaryButton(
                                onClick = {
                                    if (openSettingsInstead) {
                                        com.example.aerokit.permissions.SmartPermissionManager.openAppSettings(context)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                useAccent = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_notification_permission_button")
                            ) {
                                Text(if (openSettingsInstead) "Open Settings" else "Enable Notifications")
                            }
                        }
                    }
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canScheduleExactAlarms) {
                item {
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Exact Background Alarms Disabled",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "Android may delay background timer alerts during Doze mode unless exact alarms are allowed.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            AeroSecondaryButton(
                                onClick = {
                                    try {
                                        val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                                            data = Uri.parse("package:${context.packageName}")
                                        }
                                        exactAlarmSettingsLauncher.launch(intent)
                                    } catch (_: Exception) {
                                        canScheduleExactAlarms = TimerAlarmNotifier.canScheduleExactAlarms(context)
                                    }
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("grant_exact_alarm_permission_button")
                            ) {
                                Text("Allow Exact Alarms")
                            }
                        }
                    }
                }
            }

            if (countdownState.alarmTriggered) {
                item {
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        borderColor = palette.accent,
                        contentPadding = PaddingValues(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "${countdownState.label} Finished!",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.accent
                            )
                            Text(
                                text = "Countdown reached 00:00.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AeroPrimaryButton(
                                    onClick = { PrecisionTimerEngine.dismissAlarm(context) },
                                    useAccent = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("dismiss_alarm_button")
                                ) {
                                    Text("Dismiss Alarm")
                                }
                                AeroSecondaryButton(
                                    onClick = {
                                        PrecisionTimerEngine.resetCountdown(context)
                                        PrecisionTimerEngine.toggleCountdown(context)
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("restart_timer_button")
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
                        AeroChip(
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
                        "ENDS AT ${SimpleDateFormat("h:mm:ss a", Locale.getDefault()).format(Date(finishEpoch))}"
                    } else {
                        "SET ${formatCountdownTime(countdownState.configuredDurationMs)}"
                    }
                }

                val dialColor = when {
                    countdownState.alarmTriggered -> palette.accent
                    countdownState.isRunning -> palette.accent
                    else -> palette.textPrimary
                }

                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = if (countdownState.alarmTriggered) palette.accent else palette.divider,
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
                                        fontFamily = AeroMonoFontFamily,
                                        fontSize = 36.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.textPrimary,
                                    modifier = Modifier.testTag("countdown_remaining_readout")
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = finishTimeLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = { PrecisionTimerEngine.toggleCountdown(context) },
                                enabled = countdownState.remainingMs > 0L,
                                useAccent = countdownState.isRunning,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("countdown_start_pause")
                            ) {
                                Text(if (countdownState.isRunning) "Pause" else "Start")
                            }
                            AeroSecondaryButton(
                                onClick = { PrecisionTimerEngine.addCountdownTime(context, 60_000L) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("+1m")
                            }
                            AeroSecondaryButton(
                                onClick = { PrecisionTimerEngine.resetCountdown(context) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("countdown_reset_button")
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

                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "CUSTOM DURATION",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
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
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "NOTIFICATION & ALARM OPTIONS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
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
                                AeroChip(
                                    label = tag,
                                    selected = countdownState.label == tag,
                                    onClick = { PrecisionTimerEngine.updateCountdownLabel(tag, context) }
                                )
                            }
                        }
                        AeroDivider()
                        AlarmOptionSwitchRow(
                            title = "Notification Alert",
                            subtitle = "High-priority completion alert in status bar",
                            checked = countdownState.showNotification,
                            onCheckedChange = { PrecisionTimerEngine.updateAlarmPreferences(showNotification = it, context = context) }
                        )
                        AeroDivider()
                        AlarmOptionSwitchRow(
                            title = "Alarm Sound",
                            subtitle = "Play system alarm ringtone on completion",
                            checked = countdownState.playSound,
                            onCheckedChange = { PrecisionTimerEngine.updateAlarmPreferences(playSound = it, context = context) }
                        )
                        AeroDivider()
                        AlarmOptionSwitchRow(
                            title = "Vibration",
                            subtitle = "Haptic alert pulse when timer finishes",
                            checked = countdownState.vibrate,
                            onCheckedChange = { PrecisionTimerEngine.updateAlarmPreferences(vibrate = it, context = context) }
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
    val palette = AeroThemeTokens.palette
    val track = palette.divider
    val tickColor = palette.textSecondary.copy(alpha = 0.55f)
    val accentColor = palette.accent
    val primaryColor = palette.textPrimary
    val surfaceColor = palette.surface

    Canvas(modifier = modifier) {
        val stroke = 8.dp.toPx()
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
                color = accentColor,
                startAngle = -90f,
                sweepAngle = 360f * secFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
            )
        }

        val rOuter = arcSize.width / 2f - stroke * 0.9f
        val rInner = rOuter - 7.dp.toPx()
        for (i in 0 until 60 step 5) {
            val rad = Math.toRadians((i * 6.0) - 90.0)
            drawLine(
                color = if (i % 15 == 0) primaryColor else tickColor,
                start = Offset(center.x + (rInner * cos(rad)).toFloat(), center.y + (rInner * sin(rad)).toFloat()),
                end = Offset(center.x + (rOuter * cos(rad)).toFloat(), center.y + (rOuter * sin(rad)).toFloat()),
                strokeWidth = if (i % 15 == 0) 2.5.dp.toPx() else 1.25.dp.toPx(),
                cap = StrokeCap.Butt
            )
        }

        if (elapsedMs > 0L || isRunning) {
            val rad = Math.toRadians((secFraction * 360.0) - 90.0)
            val tip = Offset(
                center.x + ((arcSize.width / 2f) * cos(rad)).toFloat(),
                center.y + ((arcSize.width / 2f) * sin(rad)).toFloat()
            )
            drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = tip)
            drawCircle(color = accentColor, radius = 3.5.dp.toPx(), center = tip)
        }
    }
}

@Composable
private fun CountdownRingCanvas(
    progress: Float,
    ringColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val track = palette.divider
    Canvas(modifier = modifier) {
        val stroke = 9.dp.toPx()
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
                style = Stroke(width = stroke, cap = StrokeCap.Butt)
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
    val palette = AeroThemeTokens.palette
    val badgeColor = when {
        isBest -> palette.instrumentOk
        isSlowest -> palette.accent
        else -> null
    }
    AeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 14.dp,
        borderColor = badgeColor ?: palette.divider,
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
                        fontFamily = AeroMonoFontFamily
                    ),
                    color = palette.textPrimary
                )
                if (isBest || isSlowest) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background((badgeColor ?: palette.textSecondary).copy(alpha = 0.14f))
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                    ) {
                        Text(
                            text = if (isBest) "BEST" else "SLOWEST",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = badgeColor ?: palette.textSecondary
                        )
                    }
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "+${formatStopwatchTime(lap.lapDurationMs)}",
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontFamily = AeroMonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = badgeColor ?: palette.textPrimary
                )
                Text(
                    text = "TOTAL ${formatStopwatchTime(lap.totalElapsedMs)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textSecondary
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
    val palette = AeroThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
            .padding(vertical = 8.dp, horizontal = 6.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                color = palette.textSecondary
            )
            AeroSecondaryButton(
                onClick = onIncrement,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text("+", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
            }
            Text(
                text = String.format(Locale.US, "%02d", value),
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AeroMonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            AeroSecondaryButton(
                onClick = onDecrement,
                contentPadding = PaddingValues(0.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .defaultMinSize(minHeight = 48.dp)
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
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = {
                AeroHaptics.tick(context)
                onCheckedChange(it)
            },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = palette.accent,
                uncheckedThumbColor = palette.textSecondary,
                uncheckedTrackColor = palette.surfaceSecondary
            )
        )
    }
}
