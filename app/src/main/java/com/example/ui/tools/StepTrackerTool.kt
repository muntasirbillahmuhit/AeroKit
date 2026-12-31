package com.example.ui.tools

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.DirectionsWalk
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.ProductivityLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StepTrackerTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val ctx = LocalContext.current
    val reducedMotion = AeroTheme.reducedMotion
    val tool = remember { ToolRegistry.toolById("step_tracker")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    val sensorManager = remember { ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager }
    val stepCounter = remember { sensorManager.getDefaultSensor(Sensor.TYPE_STEP_COUNTER) }
    val stepDetector = remember { sensorManager.getDefaultSensor(Sensor.TYPE_STEP_DETECTOR) }
    val hasHardwareSensor = stepCounter != null || stepDetector != null

    var state by remember {
        val loaded = vm.storage.loadStepTracker()
        val normalized = ProductivityLogic.normalizeStepStateForDay(loaded, ProductivityLogic.currentDayIso())
        vm.storage.saveStepTracker(normalized)
        mutableStateOf(normalized)
    }

    var permissionGranted by remember {
        mutableStateOf(
            Build.VERSION.SDK_INT < Build.VERSION_CODES.Q ||
                ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACTIVITY_RECOGNITION) == PackageManager.PERMISSION_GRANTED,
        )
    }
    var permissionDenied by remember { mutableStateOf(false) }

    val updateState: ((com.example.data.StepTrackerState) -> com.example.data.StepTrackerState) -> Unit = { transform ->
        val next = transform(state)
        state = next
        vm.storage.saveStepTracker(next)
    }

    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        permissionGranted = granted
        permissionDenied = !granted
        if (granted) {
            val today = ProductivityLogic.currentDayIso()
            updateState { ProductivityLogic.normalizeStepStateForDay(it, today).copy(isTracking = true, baselineCounter = null) }
            vm.haptic(12L)
        } else {
            vm.showToast("Activity recognition permission is required to count steps", ToastTone.ERROR)
        }
    }

    // Check for midnight rollover while the screen remains open.
    LaunchedEffect(Unit) {
        while (true) {
            val today = ProductivityLogic.currentDayIso()
            if (state.dateIso != today) {
                updateState { ProductivityLogic.normalizeStepStateForDay(it, today) }
            }
            delay(30_000L)
        }
    }

    DisposableEffect(state.isTracking, permissionGranted, stepCounter, stepDetector) {
        if (!state.isTracking || !permissionGranted || !hasHardwareSensor) {
            onDispose {}
        } else {
            val activeSensor = stepCounter ?: stepDetector!!
            val listener = object : SensorEventListener {
                override fun onSensorChanged(event: SensorEvent?) {
                    event ?: return
                    val today = ProductivityLogic.currentDayIso()
                    if (event.sensor.type == Sensor.TYPE_STEP_COUNTER) {
                        val raw = event.values.firstOrNull() ?: return
                        updateState { ProductivityLogic.applyStepCounterReading(it, raw, today) }
                    } else if (event.sensor.type == Sensor.TYPE_STEP_DETECTOR) {
                        updateState { current ->
                            val norm = ProductivityLogic.normalizeStepStateForDay(current, today)
                            norm.copy(steps = norm.steps + 1)
                        }
                    }
                }

                override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
            }
            sensorManager.registerListener(listener, activeSensor, SensorManager.SENSOR_DELAY_UI)
            onDispose {
                sensorManager.unregisterListener(listener)
            }
        }
    }

    val targetProgress = (state.steps.toFloat() / state.dailyGoal.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(if (reducedMotion) 0 else 420),
        label = "step_ring_progress",
    )
    val distanceKm = remember(state.steps) { ProductivityLogic.estimateDistanceKm(state.steps) }
    val calories = remember(state.steps) { ProductivityLogic.estimateCalories(state.steps) }

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 2.dp,
        )

        AeroCard(contentPadding = PaddingValues(vertical = 26.dp, horizontal = 16.dp)) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(224.dp),
            ) {
                Canvas(modifier = Modifier.size(210.dp)) {
                    val strokePx = 14.dp.toPx()
                    drawArc(
                        color = c.divider,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                    if (animatedProgress > 0f) {
                        drawArc(
                            color = c.accent,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedProgress,
                            useCenter = false,
                            style = Stroke(width = strokePx, cap = StrokeCap.Round),
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.DirectionsWalk,
                        contentDescription = "Steps",
                        tint = if (state.isTracking) c.accent else c.muted,
                        modifier = Modifier.size(28.dp),
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "${state.steps}",
                        color = c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 44.sp,
                        modifier = Modifier.testTag("step_count_readout"),
                    )
                    Text(
                        text = "/ ${state.dailyGoal} steps",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 12.sp,
                    )
                }
            }
        }

        AeroButton(
            text = if (state.isTracking) "Stop Tracking" else "Start Tracking",
            icon = if (state.isTracking) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
            variant = if (state.isTracking) AeroButtonVariant.SECONDARY else AeroButtonVariant.ACCENT,
            onClick = {
                if (state.isTracking) {
                    updateState { it.copy(isTracking = false, baselineCounter = null) }
                    vm.haptic(10L)
                } else {
                    if (!hasHardwareSensor) {
                        vm.showToast("No step sensor detected on this device", ToastTone.ERROR)
                        return@AeroButton
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && !permissionGranted) {
                        permLauncher.launch(Manifest.permission.ACTIVITY_RECOGNITION)
                    } else {
                        val today = ProductivityLogic.currentDayIso()
                        updateState { ProductivityLogic.normalizeStepStateForDay(it, today).copy(isTracking = true, baselineCounter = null) }
                        vm.haptic(14L)
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("step_track_toggle_button"),
        )

        if (!hasHardwareSensor || permissionDenied) {
            AeroCard(contentPadding = PaddingValues(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = null,
                        tint = c.warn,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = if (!hasHardwareSensor) {
                            "This device does not expose a hardware step counter or detector sensor."
                        } else {
                            "Activity Recognition permission is denied. Enable it in Android Settings to count steps."
                        },
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.5.sp,
                    )
                }
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            StepMetricCard(
                icon = Icons.Outlined.Route,
                value = String.format(Locale.US, "%.2f km", distanceKm),
                label = "Distance",
                modifier = Modifier
                    .weight(1f)
                    .testTag("step_distance_card"),
            )
            StepMetricCard(
                icon = Icons.Outlined.LocalFireDepartment,
                value = "$calories cal",
                label = "Calories",
                modifier = Modifier
                    .weight(1f)
                    .testTag("step_calories_card"),
            )
        }

        AeroCard {
            AeroSectionHeader("Daily Goal")
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ProductivityLogic.STEP_GOALS.forEach { goal ->
                    val label = ProductivityLogic.formatStepGoalLabel(goal)
                    AeroChip(
                        label = label,
                        selected = state.dailyGoal == goal,
                        onClick = {
                            updateState { it.copy(dailyGoal = goal) }
                            vm.haptic(8L)
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("step_goal_$label"),
                    )
                }
            }
        }

        Text(
            text = "Steps persist daily. Resets at midnight.",
            color = c.muted,
            fontFamily = AeroSans,
            fontSize = 12.5.sp,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 4.dp),
        )
    }
}

@Composable
private fun StepMetricCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    AeroCard(
        modifier = modifier,
        contentPadding = PaddingValues(16.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(c.surface2)
                .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = c.accent,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = value,
            color = c.ink,
            fontFamily = AeroDot,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp,
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 11.sp,
        )
    }
}
