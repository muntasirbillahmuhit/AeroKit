package com.example.aerokit.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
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
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.VibrationMeterMode
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.viewmodel.VibrationMeterUiState
import com.example.aerokit.viewmodel.VibrationMeterViewModel
import java.util.Locale
import kotlin.math.abs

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
        FavoritesRepository.ensureLoaded(context)
    }

    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val isFavorite = favoriteIds.contains("haptic_tester")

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

    val sensorStatusText = when {
        uiState.mode == VibrationMeterMode.MOTOR_TESTER -> "Motor"
        !uiState.hardwareInfo.isAvailable -> "No Sensor"
        uiState.isMeasuring -> "Live"
        else -> "Paused"
    }
    val sensorStatusColor by animateColorAsState(
        targetValue = when {
            uiState.mode == VibrationMeterMode.MOTOR_TESTER -> palette.textPrimary
            !uiState.hardwareInfo.isAvailable -> palette.accent
            uiState.isMeasuring -> GaugeLowColor
            else -> GaugeMediumColor
        },
        label = "vibration_header_status"
    )

    Column(
        modifier = Modifier.fillMaxSize()
    ) {
        AeroTopBar(
            title = "Vibration Meter",
            subtitle = if (uiState.mode == VibrationMeterMode.SENSOR_METER) {
                "Accelerometer instrument"
            } else {
                "Built-in vibration motor"
            },
            tool = AeroTool.HAPTIC_TESTER,
            onBackClick = onBackClick,
            isFavorite = isFavorite,
            onToggleFavorite = { FavoritesRepository.toggleFavorite(context, "haptic_tester") },
            actions = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(sensorStatusColor.copy(alpha = 0.14f))
                        .border(1.dp, sensorStatusColor.copy(alpha = 0.4f), RoundedCornerShape(8.dp))
                        .testTag("vibration_sensor_status_badge")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(sensorStatusColor)
                        )
                        Text(
                            text = sensorStatusText.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = sensorStatusColor,
                            maxLines = 1
                        )
                    }
                }
            }
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 36.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "vibration_mode_selector") {
                VibrationModeSelector(
                    selectedMode = uiState.mode,
                    onSelectMode = { mode -> viewModel.selectMode(context, mode) }
                )
            }

            if (uiState.mode == VibrationMeterMode.SENSOR_METER) {
                item(key = "sensor_meter_body") {
                    SensorMeterContent(
                        uiState = uiState,
                        onStart = { viewModel.startMeasurement(context) },
                        onStop = { viewModel.stopMeasurement() },
                        onReset = { viewModel.resetMeasurement() },
                        onGravityCompChanged = { viewModel.setGravityCompensation(it) },
                        onSmoothingChanged = { viewModel.setSmoothingAlpha(it) },
                        onScaleSelected = { viewModel.setScaleMax(it) }
                    )
                }
            } else {
                item(key = "motor_tester_body") {
                    MotorTesterContent()
                }
            }
        }
    }
}

@Composable
private fun VibrationModeSelector(
    selectedMode: VibrationMeterMode,
    onSelectMode: (VibrationMeterMode) -> Unit
) {
    val palette = AeroThemeTokens.palette
    val darkTheme = LocalAeroDarkTheme.current

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(palette.surface)
            .border(1.dp, palette.divider, RoundedCornerShape(14.dp))
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        VibrationMeterMode.entries.forEach { mode ->
            val selected = mode == selectedMode
            val pillColor = if (selected) palette.textPrimary else Color.Transparent
            val textColor = if (selected) {
                if (darkTheme) Color(0xFF101010) else Color.White
            } else {
                palette.textSecondary
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(10.dp))
                    .background(pillColor)
                    .clickable { onSelectMode(mode) }
                    .padding(horizontal = 10.dp, vertical = 10.dp)
                    .testTag("vibration_mode_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = mode.label,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    ),
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SensorMeterContent(
    uiState: VibrationMeterUiState,
    onStart: () -> Unit,
    onStop: () -> Unit,
    onReset: () -> Unit,
    onGravityCompChanged: (Boolean) -> Unit,
    onSmoothingChanged: (Float) -> Unit,
    onScaleSelected: (Float) -> Unit
) {
    val palette = AeroThemeTokens.palette
    var advancedExpanded by rememberSaveable { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        if (!uiState.hardwareInfo.isAvailable) {
            AeroCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("vibration_sensor_unavailable"),
                cornerRadius = 16.dp,
                borderColor = palette.accent,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Accelerometer Unavailable",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = palette.accent
                    )
                    Text(
                        text = uiState.errorMessage
                            ?: "This device does not expose a hardware accelerometer. Switch to Motor Tester to test the vibration motor.",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }
            }
        }

        // 1. Centerpiece Analog Instrument Gauge
        AeroCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 18.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VibrationInstrumentGauge(
                    currentAccelMs2 = uiState.currentAccelMs2,
                    normalizedLevel = uiState.normalizedLevel,
                    peakNormalizedLevel = uiState.peakNormalizedLevel,
                    scaleMaxMs2 = uiState.scaleMaxMs2,
                    zone = uiState.zone,
                    gravityCompensated = uiState.gravityCompensationEnabled,
                    isMeasuring = uiState.isMeasuring && uiState.hardwareInfo.isAvailable
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroPrimaryButton(
                        onClick = { if (uiState.isMeasuring) onStop() else onStart() },
                        enabled = uiState.hardwareInfo.isAvailable,
                        useAccent = uiState.isMeasuring,
                        modifier = Modifier
                            .weight(1.35f)
                            .testTag("vibration_start_stop_button")
                    ) {
                        Text(if (uiState.isMeasuring) "Stop" else "Start")
                    }

                    AeroSecondaryButton(
                        onClick = onReset,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("vibration_reset_button")
                    ) {
                        Text("Reset")
                    }
                }
            }
        }

        // 2. Peak, Average & Duration Readout Cards
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            AeroStatBox(
                label = "PEAK",
                value = "${String.format(Locale.US, "%.2f", uiState.peakAccelMs2)} m/s²",
                highlightAccent = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("vibration_peak_card")
            )
            AeroStatBox(
                label = "AVERAGE",
                value = "${String.format(Locale.US, "%.2f", uiState.averageAccelMs2)} m/s²",
                modifier = Modifier
                    .weight(1f)
                    .testTag("vibration_average_card")
            )
            AeroStatBox(
                label = "DURATION",
                value = AccelerometerSignalProcessor.formatDurationMs(uiState.elapsedDurationMs),
                modifier = Modifier
                    .weight(1f)
                    .testTag("vibration_duration_card")
            )
        }

        // 3. 3-Axis Live Acceleration Breakdown (X / Y / Z)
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

        // 4. Collapsible Advanced Settings & Hardware Metadata
        AeroCard(
            modifier = Modifier.fillMaxWidth(),
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Column {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { advancedExpanded = !advancedExpanded }
                        .minimumInteractiveComponentSize()
                        .padding(vertical = 4.dp)
                        .testTag("vibration_advanced_toggle"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Advanced Settings & Sensor Info",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Icon(
                        imageVector = AeroVectors.ChevronRight,
                        contentDescription = if (advancedExpanded) "Collapse settings" else "Expand settings",
                        tint = palette.textSecondary,
                        modifier = Modifier
                            .size(18.dp)
                            .rotate(if (advancedExpanded) 90f else 0f)
                    )
                }

                AnimatedVisibility(visible = advancedExpanded) {
                    Column(
                        modifier = Modifier.padding(top = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AeroDivider()

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                                Text(
                                    text = "Gravity Compensation",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = "High-pass filter removes ~9.81 m/s² static gravity",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary
                                )
                            }
                            Switch(
                                checked = uiState.gravityCompensationEnabled,
                                onCheckedChange = onGravityCompChanged,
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

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "Gauge Scale Max",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = palette.textPrimary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AccelerometerSignalProcessor.SCALE_OPTIONS_MS2.forEach { option ->
                                    AeroChip(
                                        label = "${option.toInt()} m/s²",
                                        selected = uiState.scaleMaxMs2 == option,
                                        onClick = { onScaleSelected(option) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("vibration_scale_${option.toInt()}")
                                    )
                                }
                            }
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Needle Damping / Smoothing",
                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = String.format(Locale.US, "%.2f", uiState.smoothingAlpha),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.textPrimary
                                )
                            }
                            AeroSlider(
                                value = uiState.smoothingAlpha,
                                onValueChange = onSmoothingChanged,
                                valueRange = 0f..0.85f
                            )
                        }

                        AeroDivider()

                        val info = uiState.hardwareInfo
                        SensorInfoLine("Sensor Status", if (info.isAvailable) "Available" else "Not available")
                        SensorInfoLine("Hardware", info.name)
                        SensorInfoLine("Vendor", info.vendor)
                        if (info.isAvailable) {
                            SensorInfoLine("Max Range", String.format(Locale.US, "%.2f m/s²", info.maximumRangeMs2))
                            SensorInfoLine("Resolution", String.format(Locale.US, "%.5f m/s²", info.resolutionMs2))
                            SensorInfoLine(
                                "Min Delay",
                                if (info.minDelayUs > 0) "${info.minDelayUs} µs" else "On-change / unspecified"
                            )
                        }
                    }
                }
            }
        }

        // 5. Honest Measurement Notice
        AeroInfoNoticeCard(
            text = "Note: Measures relative device acceleration (m/s²) from the hardware accelerometer. Readings depend on sensor hardware, orientation, surface coupling, and sampling rate, and are not calibrated industrial vibration measurements."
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
