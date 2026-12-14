package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.hypot

@Composable
fun BubbleLevelScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current
    val palette = AeroThemeTokens.palette

    var isHeld by rememberSaveable { mutableStateOf(false) }
    var hapticSnapEnabled by rememberSaveable { mutableStateOf(true) }

    var levelAvailable by remember { mutableStateOf(true) }
    var sensorSourceName by remember { mutableStateOf("Initializing...") }

    var rawPitchDeg by remember { mutableFloatStateOf(0f) }
    var rawRollDeg by remember { mutableFloatStateOf(0f) }
    var pitchOffsetDeg by rememberSaveable { mutableFloatStateOf(0f) }
    var rollOffsetDeg by rememberSaveable { mutableFloatStateOf(0f) }

    val heldState by rememberUpdatedState(isHeld)

    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        if (sensorManager == null) {
            levelAvailable = false
            return@DisposableEffect onDispose {}
        }

        val gravitySensor = sensorManager.getDefaultSensor(Sensor.TYPE_GRAVITY)
        val accelSensor = sensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val levelSensor = gravitySensor ?: accelSensor
        levelAvailable = levelSensor != null
        sensorSourceName = when {
            gravitySensor != null -> "Gravity Sensor"
            accelSensor != null -> "Accelerometer (Low-Pass)"
            else -> "Unavailable"
        }

        val filteredGravity = FloatArray(3)
        var hasGravityInit = false

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (heldState || event.values.size < 3) return
                val surfaceRotation = resolveDisplayRotation(context)

                when (event.sensor.type) {
                    Sensor.TYPE_GRAVITY -> {
                        val (p, r) = computePitchRollDegrees(
                            event.values[0],
                            event.values[1],
                            event.values[2],
                            surfaceRotation
                        )
                        rawPitchDeg = rawPitchDeg * 0.65f + p * 0.35f
                        rawRollDeg = rawRollDeg * 0.65f + r * 0.35f
                    }

                    Sensor.TYPE_ACCELEROMETER -> {
                        if (gravitySensor == null) {
                            if (!hasGravityInit) {
                                System.arraycopy(event.values, 0, filteredGravity, 0, 3)
                                hasGravityInit = true
                            } else {
                                val alpha = 0.18f
                                filteredGravity[0] += alpha * (event.values[0] - filteredGravity[0])
                                filteredGravity[1] += alpha * (event.values[1] - filteredGravity[1])
                                filteredGravity[2] += alpha * (event.values[2] - filteredGravity[2])
                            }
                            val (p, r) = computePitchRollDegrees(
                                filteredGravity[0],
                                filteredGravity[1],
                                filteredGravity[2],
                                surfaceRotation
                            )
                            rawPitchDeg = p
                            rawRollDeg = r
                        }
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) = Unit
        }

        fun registerSensors() {
            if (levelSensor != null) {
                sensorManager.registerListener(listener, levelSensor, SensorManager.SENSOR_DELAY_UI)
            }
        }

        fun unregisterSensors() {
            sensorManager.unregisterListener(listener)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensors()
                Lifecycle.Event.ON_PAUSE -> unregisterSensors()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensors()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregisterSensors()
        }
    }

    val calPitch = (rawPitchDeg - pitchOffsetDeg).coerceIn(-90f, 90f)
    val calRoll = (rawRollDeg - rollOffsetDeg).coerceIn(-90f, 90f)
    val totalTilt = hypot(calPitch.toDouble(), calRoll.toDouble()).toFloat().coerceIn(0f, 90f)
    val isLevel = levelAvailable && abs(calPitch) <= 1.0f && abs(calRoll) <= 1.0f

    var wasLevel by remember { mutableStateOf(false) }
    LaunchedEffect(isLevel, hapticSnapEnabled, isHeld) {
        if (isLevel && !wasLevel && hapticSnapEnabled && !isHeld) {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
        wasLevel = isLevel
    }

    val levelAccent = if (isLevel) palette.instrumentOk else palette.accent
    val hasCustomCalibration = pitchOffsetDeg != 0f || rollOffsetDeg != 0f

    ToolScreenScaffold(
        title = "Bubble Level",
        subtitle = "Dual-axis surface pitch & spirit level",
        tool = AeroTool.BUBBLE_LEVEL,
        onBackClick = onBackClick
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AeroChip(
                    label = if (isHeld) "Resume Live" else "Hold Reading",
                    selected = isHeld,
                    onClick = { isHeld = !isHeld },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("level_hold_toggle")
                )
                AeroChip(
                    label = if (hapticSnapEnabled) "Level Snap: On" else "Level Snap: Off",
                    selected = hapticSnapEnabled,
                    onClick = { hapticSnapEnabled = !hapticSnapEnabled },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("level_haptic_toggle")
                )
            }
        }

        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                borderColor = if (isLevel) palette.instrumentOk else palette.divider,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isHeld) "SPIRIT LEVEL · HELD" else "2D SPIRIT LEVEL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = if (isLevel) palette.instrumentOk else palette.textSecondary
                        )
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, levelAccent, RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = if (isLevel) "LEVEL" else String.format(Locale.US, "%.1f° TILT", totalTilt),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = levelAccent,
                                modifier = Modifier.testTag("level_status_badge")
                            )
                        }
                    }

                    if (!levelAvailable) {
                        Text(
                            text = "Gravity / accelerometer sensor is unavailable on this device.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.accent,
                            modifier = Modifier.padding(vertical = 16.dp)
                        )
                    } else {
                        Text(
                            text = sensorSourceName.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary
                        )

                        BubbleLevelCanvas(
                            pitchDeg = calPitch,
                            rollDeg = calRoll,
                            isLevel = isLevel,
                            levelAccent = levelAccent,
                            modifier = Modifier.size(232.dp)
                        )

                        HorizontalSpiritTubeBar(
                            rollDeg = calRoll,
                            isAxisLevel = abs(calRoll) <= 1.0f,
                            levelAccent = if (abs(calRoll) <= 1.0f) palette.instrumentOk else palette.accent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(36.dp)
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LevelAxisTile(
                                label = "Pitch (Y)",
                                value = String.format(Locale.US, "%+.1f°", calPitch),
                                accent = if (abs(calPitch) <= 1.0f) palette.instrumentOk else palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                            LevelAxisTile(
                                label = "Roll (X)",
                                value = String.format(Locale.US, "%+.1f°", calRoll),
                                accent = if (abs(calRoll) <= 1.0f) palette.instrumentOk else palette.textPrimary,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = {
                                    pitchOffsetDeg = rawPitchDeg
                                    rollOffsetDeg = rawRollDeg
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("level_calibrate_button")
                            ) {
                                Text("Zero / Calibrate")
                            }
                            if (hasCustomCalibration) {
                                AeroSecondaryButton(
                                    onClick = {
                                        pitchOffsetDeg = 0f
                                        rollOffsetDeg = 0f
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("level_reset_button")
                                ) {
                                    Text("Reset Zero")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LevelAxisTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontSize = 10.sp
                ),
                color = palette.textSecondary,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AeroMonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HorizontalSpiritTubeBar(
    rollDeg: Float,
    isAxisLevel: Boolean,
    levelAccent: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val divider = palette.divider
    val tubeBg = palette.surfaceSecondary
    val primary = palette.textPrimary

    Canvas(modifier = modifier) {
        val h = size.height
        val w = size.width
        val corner = 10.dp.toPx()
        val bubbleR = h * 0.30f
        val travel = (w / 2f) - bubbleR - 10f
        val normX = (-rollDeg / 45f).coerceIn(-1f, 1f)
        val cx = (w / 2f) + normX * travel
        val cy = h / 2f

        drawRoundRect(
            color = tubeBg,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner)
        )
        drawRoundRect(
            color = if (isAxisLevel) levelAccent else divider,
            topLeft = Offset.Zero,
            size = Size(w, h),
            cornerRadius = CornerRadius(corner, corner),
            style = Stroke(width = 1.5.dp.toPx())
        )

        val bandOffset = bubbleR + 5f
        drawLine(
            color = primary.copy(alpha = 0.55f),
            start = Offset(w / 2f - bandOffset, 5f),
            end = Offset(w / 2f - bandOffset, h - 5f),
            strokeWidth = 1.5.dp.toPx()
        )
        drawLine(
            color = primary.copy(alpha = 0.55f),
            start = Offset(w / 2f + bandOffset, 5f),
            end = Offset(w / 2f + bandOffset, h - 5f),
            strokeWidth = 1.5.dp.toPx()
        )

        drawCircle(
            color = levelAccent,
            radius = bubbleR,
            center = Offset(cx, cy)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.7f),
            radius = bubbleR * 0.32f,
            center = Offset(cx - bubbleR * 0.2f, cy - bubbleR * 0.2f)
        )
    }
}

@Composable
private fun BubbleLevelCanvas(
    pitchDeg: Float,
    rollDeg: Float,
    isLevel: Boolean,
    levelAccent: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val divider = palette.divider
    val onVariant = palette.textSecondary
    val dialBg = palette.surfaceSecondary

    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        val vialRadius = minOf(size.width, size.height) * 0.45f
        val bubbleRadius = vialRadius * 0.17f
        val maxTravel = vialRadius - bubbleRadius - 6f

        drawCircle(
            color = dialBg,
            radius = vialRadius,
            center = center
        )
        drawCircle(
            color = divider,
            radius = vialRadius,
            center = center,
            style = Stroke(width = 2.dp.toPx())
        )
        drawCircle(
            color = divider.copy(alpha = 0.65f),
            radius = vialRadius * 0.62f,
            center = center,
            style = Stroke(width = 1.dp.toPx())
        )
        drawCircle(
            color = if (isLevel) levelAccent else divider,
            radius = bubbleRadius + 4.dp.toPx(),
            center = center,
            style = Stroke(width = if (isLevel) 2.dp.toPx() else 1.2.dp.toPx())
        )

        drawLine(
            color = onVariant.copy(alpha = 0.4f),
            start = Offset(center.x - vialRadius, center.y),
            end = Offset(center.x + vialRadius, center.y),
            strokeWidth = 1.dp.toPx()
        )
        drawLine(
            color = onVariant.copy(alpha = 0.4f),
            start = Offset(center.x, center.y - vialRadius),
            end = Offset(center.x, center.y + vialRadius),
            strokeWidth = 1.dp.toPx()
        )

        val normX = (-rollDeg / 45f).coerceIn(-1f, 1f)
        val normY = (pitchDeg / 45f).coerceIn(-1f, 1f)
        var dx = normX * maxTravel
        var dy = normY * maxTravel
        val dist = hypot(dx, dy)
        if (dist > maxTravel && dist > 0f) {
            dx = (dx / dist) * maxTravel
            dy = (dy / dist) * maxTravel
        }

        val bubbleCenter = Offset(center.x + dx, center.y + dy)
        drawCircle(
            color = levelAccent,
            radius = bubbleRadius,
            center = bubbleCenter
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.8f),
            radius = bubbleRadius * 0.28f,
            center = Offset(bubbleCenter.x - bubbleRadius * 0.22f, bubbleCenter.y - bubbleRadius * 0.22f)
        )
    }
}
