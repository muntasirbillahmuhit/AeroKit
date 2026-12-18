package com.example.aerokit.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.data.AccelerometerSignalProcessor
import com.example.aerokit.data.VibrationMeterMode
import com.example.aerokit.data.VibrationZone
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.viewmodel.VibrationMeterViewModel
import java.util.Locale
import kotlin.math.abs

data class VibrationClassification(
    val label: String,
    val example: String
)

fun classifyVibrationLevel(accelMs2: Float, zone: VibrationZone): VibrationClassification = when {
    accelMs2 < 0.4f -> VibrationClassification("Still", "Surface at rest · Minimal micro-tremors")
    accelMs2 < 2.0f -> VibrationClassification("Light", "Gentle touch · Subtle desk vibration")
    zone == VibrationZone.MEDIUM -> VibrationClassification("Moderate", "Noticeable vibration · Motor / oscillation")
    accelMs2 < 8.0f -> VibrationClassification("Strong", "Heavy vibration · Machinery / shake")
    else -> VibrationClassification("Severe", "High impact · Peak acceleration shock")
}

@Composable
fun HapticTesterScreen(
    onBackClick: () -> Unit,
    viewModel: VibrationMeterViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    LaunchedEffect(Unit) {
        viewModel.initialize(context)
    }

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.onLifecycleResumed(context)
                Lifecycle.Event.ON_PAUSE -> viewModel.onLifecyclePaused()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.onLifecycleResumed(context)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.onLifecyclePaused()
        }
    }

    val classification = classifyVibrationLevel(uiState.currentAccelMs2, uiState.zone)
    val isHighVibration = uiState.zone == VibrationZone.HIGH
    val isPeakHigh = uiState.peakNormalizedLevel >= 0.67f
    val meterAccent = if (isHighVibration) palette.accent else palette.textPrimary
    val animatedGaugeFraction by animateFloatAsState(
        targetValue = if (uiState.hardwareInfo.isAvailable && uiState.sampleCount > 0) uiState.normalizedLevel else 0f,
        animationSpec = tween(durationMillis = 120),
        label = "vibration_gauge_sweep"
    )

    ToolScreenScaffold(
        title = "Vibration Meter",
        subtitle = if (uiState.mode == VibrationMeterMode.SENSOR_METER) {
            "Real-time accelerometer vibration monitor"
        } else {
            "Built-in vibration motor diagnostics"
        },
        tool = AeroTool.HAPTIC_TESTER,
        onBackClick = onBackClick,
        toolId = "haptic_tester"
    ) {
        item(key = "vibration_mode_selector") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VibrationMeterMode.entries.forEach { mode ->
                    AeroChip(
                        label = mode.label,
                        selected = uiState.mode == mode,
                        onClick = { viewModel.selectMode(context, mode) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vibration_mode_${mode.name.lowercase()}")
                    )
                }
            }
        }

        if (uiState.mode == VibrationMeterMode.MOTOR_TESTER) {
            item(key = "motor_tester_body") {
                MotorTesterContent()
            }
        } else if (!uiState.hardwareInfo.isAvailable) {
            item(key = "vibration_sensor_unavailable") {
                AeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("vibration_sensor_unavailable"),
                    cornerRadius = 18.dp,
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Accelerometer Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = uiState.errorMessage
                                ?: "This device does not expose a hardware accelerometer. Switch to Motor Tester to test the built-in vibration motor.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                        AeroPrimaryButton(
                            onClick = { viewModel.selectMode(context, VibrationMeterMode.MOTOR_TESTER) },
                            useAccent = true,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Open Motor Tester")
                        }
                    }
                }
            }
        } else {
            // 1. Hero Arc Gauge Card (matches SoundMeterScreen)
            item(key = "vibration_hero_gauge") {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = if (isHighVibration) palette.accent else palette.divider,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "VIBRATION LEVEL",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceSecondary)
                                    .border(
                                        1.dp,
                                        if (isHighVibration || uiState.errorMessage != null) palette.accent else palette.divider,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                                    .testTag("vibration_sensor_status_badge")
                            ) {
                                Text(
                                    text = when {
                                        uiState.errorMessage != null -> "UNAVAILABLE"
                                        uiState.isMeasuring -> classification.label.uppercase()
                                        else -> "PAUSED"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isHighVibration || uiState.errorMessage != null) palette.accent else palette.textPrimary,
                                    modifier = Modifier.testTag("gauge_zone_badge")
                                )
                            }
                        }

                        if (uiState.errorMessage != null) {
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.accent,
                                modifier = Modifier.padding(vertical = 10.dp)
                            )
                            AeroSecondaryButton(
                                onClick = { viewModel.startMeasurement(context) }
                            ) {
                                Text("Retry Sensor")
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .testTag("vibration_analog_gauge")
                            ) {
                                VibrationArcGauge(
                                    fraction = animatedGaugeFraction,
                                    isHighVibration = isHighVibration,
                                    modifier = Modifier.size(210.dp)
                                )
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = if (uiState.sampleCount > 0) {
                                            String.format(Locale.US, "%.2f", uiState.currentAccelMs2)
                                        } else {
                                            "--.--"
                                        },
                                        style = MaterialTheme.typography.displayMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontFamily = AeroMonoFontFamily,
                                            fontFeatureSettings = "tnum"
                                        ),
                                        color = meterAccent,
                                        modifier = Modifier.testTag("gauge_numeric_readout")
                                    )
                                    Text(
                                        text = if (uiState.gravityCompensationEnabled) "m/s² (rel. accel)" else "m/s² (raw total)",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                        color = palette.textSecondary
                                    )
                                }
                            }

                            Text(
                                text = classification.example,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = {
                                    if (uiState.isMeasuring) viewModel.stopMeasurement()
                                    else viewModel.startMeasurement(context)
                                },
                                useAccent = uiState.isMeasuring,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vibration_start_stop_button")
                            ) {
                                Text(if (uiState.isMeasuring) "Pause" else "Resume")
                            }
                            AeroSecondaryButton(
                                onClick = { viewModel.resetMeasurement() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("vibration_reset_button")
                            ) {
                                Text("Reset Stats")
                            }
                        }
                    }
                }
            }

            // 2. Min / Avg / Peak Stat Boxes (matches SoundMeterScreen)
            item(key = "vibration_stats_row") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroStatBox(
                        label = "Min",
                        value = uiState.minAccelMs2?.let { String.format(Locale.US, "%.2f m/s²", it) } ?: "—",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vibration_min_card")
                    )
                    AeroStatBox(
                        label = "Avg",
                        value = if (uiState.sampleCount > 0) {
                            String.format(Locale.US, "%.2f m/s²", uiState.averageAccelMs2)
                        } else {
                            "—"
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vibration_average_card")
                    )
                    AeroStatBox(
                        label = "Peak",
                        value = if (uiState.sampleCount > 0) {
                            String.format(Locale.US, "%.2f m/s²", uiState.peakAccelMs2)
                        } else {
                            "—"
                        },
                        highlightAccent = isPeakHigh,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vibration_peak_card")
                    )
                }
            }

            // 3. Live Timeline Chart (matches SoundMeterScreen)
            item(key = "vibration_live_timeline") {
                val dangerThresholdMs2 = uiState.scaleMaxMs2 * 0.67f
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
                                text = "LIVE TIMELINE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", dangerThresholdMs2)} m/s² HIGH THRESHOLD",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.accent
                            )
                        }
                        VibrationTimelineChart(
                            samples = uiState.historySamples,
                            scaleMaxMs2 = uiState.scaleMaxMs2,
                            lineColor = if (isHighVibration) palette.accent else palette.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(110.dp)
                        )
                    }
                }
            }

            // 4. 3-Axis Live Acceleration Breakdown
            item(key = "vibration_axis_components") {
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
                                text = "AXIS COMPONENTS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = if (uiState.gravityCompensationEnabled) "Gravity Compensated" else "Raw (Incl. Gravity)",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                        }

                        AxisReadingBarRow("X", uiState.axisX, uiState.scaleMaxMs2, palette.textPrimary)
                        AxisReadingBarRow("Y", uiState.axisY, uiState.scaleMaxMs2, palette.textPrimary)
                        AxisReadingBarRow("Z", uiState.axisZ, uiState.scaleMaxMs2, palette.accent)
                    }
                }
            }

            // 5. Calibration, Scale & Damping Card (matches SoundMeterScreen Calibration Offset card)
            item(key = "vibration_calibration_card") {
                val isModified = uiState.scaleMaxMs2 != AccelerometerSignalProcessor.DEFAULT_SCALE_MAX_MS2 ||
                    uiState.smoothingAlpha != AccelerometerSignalProcessor.DEFAULT_SMOOTHING_ALPHA ||
                    !uiState.gravityCompensationEnabled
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
                                text = "CALIBRATION & SCALE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = "${uiState.scaleMaxMs2.toInt()} m/s² · α ${String.format(Locale.US, "%.2f", uiState.smoothingAlpha)}",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AccelerometerSignalProcessor.SCALE_OPTIONS_MS2.forEach { option ->
                                AeroChip(
                                    label = "${option.toInt()} m/s²",
                                    selected = uiState.scaleMaxMs2 == option,
                                    onClick = { viewModel.setScaleMax(option) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("vibration_scale_${option.toInt()}")
                                )
                            }
                        }

                        AeroSlider(
                            value = uiState.smoothingAlpha,
                            onValueChange = { viewModel.setSmoothingAlpha(it) },
                            valueRange = 0f..0.85f,
                            useAccent = uiState.smoothingAlpha != AccelerometerSignalProcessor.DEFAULT_SMOOTHING_ALPHA
                        )

                        AeroDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 12.dp)
                            ) {
                                Text(
                                    text = "Gravity Compensation",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "Removes ~9.81 m/s² static gravity bias",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = uiState.gravityCompensationEnabled,
                                onCheckedChange = {
                                    AeroHaptics.tick(context)
                                    viewModel.setGravityCompensation(it)
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = palette.accent,
                                    uncheckedThumbColor = palette.textSecondary,
                                    uncheckedTrackColor = palette.surfaceSecondary,
                                    uncheckedBorderColor = palette.divider
                                ),
                                modifier = Modifier.testTag("vibration_gravity_switch")
                            )
                        }

                        if (isModified) {
                            TextButton(
                                onClick = {
                                    viewModel.setScaleMax(AccelerometerSignalProcessor.DEFAULT_SCALE_MAX_MS2)
                                    viewModel.setSmoothingAlpha(AccelerometerSignalProcessor.DEFAULT_SMOOTHING_ALPHA)
                                    viewModel.setGravityCompensation(true)
                                },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text("Reset Calibration", color = palette.accent)
                            }
                        }
                    }
                }
            }

            // 6. Vibration Reference Guide (matches SoundMeterScreen Reference Guide)
            item(key = "vibration_reference_guide") {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "VIBRATION REFERENCE GUIDE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        VibrationScaleRow("< 0.4 m/s²", "At rest, minimal micro-tremors", isDanger = false)
                        AeroDivider()
                        VibrationScaleRow("0.4 – 2.0 m/s²", "Light desk tap, subtle buzz", isDanger = false)
                        AeroDivider()
                        VibrationScaleRow("2.0 – 5.0 m/s²", "Noticeable shake, motor hum", isDanger = false)
                        AeroDivider()
                        VibrationScaleRow("5.0 – 8.0 m/s²", "Strong vibration, machinery", isDanger = false)
                        AeroDivider()
                        VibrationScaleRow("8.0+ m/s²", "Heavy impact, high motion", isDanger = true)
                    }
                }
            }

            // 7. Hardware Sensor Specifications
            item(key = "vibration_sensor_specs") {
                val info = uiState.hardwareInfo
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "SENSOR SPECIFICATIONS",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        SensorInfoLine("Session Duration", AccelerometerSignalProcessor.formatDurationMs(uiState.elapsedDurationMs))
                        AeroDivider()
                        SensorInfoLine("Hardware", info.name)
                        AeroDivider()
                        SensorInfoLine("Vendor", info.vendor)
                        AeroDivider()
                        SensorInfoLine("Max Range", String.format(Locale.US, "%.2f m/s²", info.maximumRangeMs2))
                        AeroDivider()
                        SensorInfoLine("Resolution", String.format(Locale.US, "%.5f m/s²", info.resolutionMs2))
                        AeroDivider()
                        SensorInfoLine(
                            "Min Delay",
                            if (info.minDelayUs > 0) "${info.minDelayUs} µs" else "On-change / unspecified"
                        )
                    }
                }
            }

            item(key = "vibration_notice") {
                AeroInfoNoticeCard(
                    text = "Measures relative device acceleration (m/s²) from the hardware accelerometer. Readings depend on sensor hardware, orientation, surface coupling, and sampling rate."
                )
            }
        }
    }
}

@Composable
private fun VibrationScaleRow(level: String, description: String, isDanger: Boolean) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = level,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = AeroMonoFontFamily
            ),
            color = if (isDanger) palette.accent else palette.textPrimary
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun AxisReadingBarRow(
    axisLabel: String,
    valueMs2: Float,
    scaleMaxMs2: Float,
    accentColor: Color
) {
    val palette = AeroThemeTokens.palette
    val fraction = (abs(valueMs2) / scaleMaxMs2.coerceAtLeast(1f)).coerceIn(0f, 1f)
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = axisLabel,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = accentColor,
            modifier = Modifier.width(16.dp)
        )
        Box(
            modifier = Modifier
                .weight(1f)
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.divider)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(fraction = fraction)
                    .clip(RoundedCornerShape(999.dp))
                    .background(accentColor)
            )
        }
        Text(
            text = String.format(Locale.US, "%+.2f m/s²", valueMs2),
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            modifier = Modifier.width(86.dp)
        )
    }
}

@Composable
private fun SensorInfoLine(label: String, value: String) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = AeroMonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(start = 12.dp)
        )
    }
}
