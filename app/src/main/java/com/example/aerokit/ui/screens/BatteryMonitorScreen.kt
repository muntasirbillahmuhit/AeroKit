package com.example.aerokit.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.aerokit.device.BatteryChargingState
import com.example.aerokit.device.BatteryHealthStatus
import com.example.aerokit.device.BatteryRepository
import com.example.aerokit.device.BatterySnapshot
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import com.example.aerokit.viewmodel.BatteryViewModel
import java.util.Locale
import kotlin.math.abs

@Composable
fun BatteryMonitorScreen(
    onBackClick: () -> Unit,
    viewModel: BatteryViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette

    DisposableEffect(context, lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> viewModel.startObserving(context)
                Lifecycle.Event.ON_PAUSE -> viewModel.stopObserving()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            viewModel.startObserving(context)
        }
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.stopObserving()
        }
    }

    ToolScreenScaffold(
        title = "Battery Monitor",
        subtitle = "Live charge level, thermal & power telemetry",
        tool = AeroTool.BATTERY_INFO,
        toolId = "battery_monitor",
        onBackClick = onBackClick
    ) {
        val snapshot = uiState.snapshot
        if (uiState.isLoading) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    contentPadding = PaddingValues(32.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = palette.accent)
                    }
                }
            }
        } else if (snapshot == null) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Battery Information Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = uiState.errorMessage ?: BatteryRepository.UNAVAILABLE_TEXT,
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                BatteryHeroGaugeCard(snapshot = snapshot)
            }

            // Cards 1 & 2: Battery Status + Charging Source
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BatteryMetricCard(
                        title = "Battery Status",
                        value = snapshot.chargingState.label,
                        subtitle = if (snapshot.isPresent) "Battery detected" else "No battery detected",
                        accentColor = stateAccentColor(snapshot),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("battery_card_status")
                    )
                    BatteryMetricCard(
                        title = "Charging Source",
                        value = snapshot.powerSource.label,
                        subtitle = if (snapshot.chargingState == BatteryChargingState.CHARGING ||
                            snapshot.chargingState == BatteryChargingState.FULL
                        ) {
                            "External power active"
                        } else {
                            "Running on internal cell"
                        },
                        accentColor = palette.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("battery_card_source")
                    )
                }
            }

            // Cards 3 & 4: Temperature + Voltage
            item {
                val tempText = snapshot.temperatureCelsius?.let {
                    String.format(Locale.US, "%.1f °C", it)
                } ?: BatteryRepository.UNAVAILABLE_TEXT
                val tempSub = snapshot.temperatureCelsius?.let { c ->
                    String.format(Locale.US, "%.1f °F", (c * 9f / 5f) + 32f)
                } ?: "Sensor not exposed"

                val voltageText = snapshot.voltageMv?.let { "${it} mV" }
                    ?: BatteryRepository.UNAVAILABLE_TEXT
                val voltageSub = snapshot.voltageMv?.let {
                    String.format(Locale.US, "%.2f V cell potential", it / 1000f)
                } ?: "Voltage not exposed"

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    BatteryMetricCard(
                        title = "Temperature",
                        value = tempText,
                        subtitle = tempSub,
                        accentColor = temperatureAccentColor(snapshot.temperatureCelsius),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("battery_card_temperature")
                    )
                    BatteryMetricCard(
                        title = "Voltage",
                        value = voltageText,
                        subtitle = voltageSub,
                        accentColor = palette.textPrimary,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("battery_card_voltage")
                    )
                }
            }

            // Card 5: Battery Health
            item {
                val healthAccent = when (snapshot.healthStatus) {
                    BatteryHealthStatus.GOOD -> palette.instrumentOk
                    BatteryHealthStatus.OVERHEAT,
                    BatteryHealthStatus.OVER_VOLTAGE,
                    BatteryHealthStatus.DEAD,
                    BatteryHealthStatus.UNSPECIFIED_FAILURE -> palette.accent
                    BatteryHealthStatus.COLD -> palette.instrumentWarn
                    BatteryHealthStatus.UNKNOWN -> palette.textSecondary
                }
                AeroCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("battery_card_health"),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "BATTERY HEALTH",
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
                                    .background(healthAccent.copy(alpha = 0.14f))
                                    .border(1.dp, healthAccent.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = snapshot.healthStatus.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = healthAccent,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                        Text(
                            text = snapshot.healthStatus.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textPrimary
                        )
                        Text(
                            text = "Note: Android reports general OS health status only. Exact battery health percentage and cycle count are not universally exposed by device firmware.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }

            // Additional Telemetry Card (Technology & BatteryManager Properties)
            item {
                val techValue = snapshot.technology ?: BatteryRepository.UNAVAILABLE_TEXT
                val capacityText = snapshot.chargeCounterUah?.let { uah ->
                    String.format(Locale.US, "%,d mAh", (uah / 1000L))
                } ?: BatteryRepository.UNAVAILABLE_TEXT
                val currentText = snapshot.currentNowUa?.let { ua ->
                    val ma = abs(ua / 1000.0)
                    String.format(Locale.US, "%.0f mA", ma)
                } ?: BatteryRepository.UNAVAILABLE_TEXT
                val energyText = snapshot.energyCounterNwh?.let { nwh ->
                    String.format(Locale.US, "%,d mWh", (nwh / 1_000_000L))
                } ?: BatteryRepository.UNAVAILABLE_TEXT

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroSectionHeader(title = "Hardware Telemetry")
                    AeroCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerRadius = 16.dp,
                        contentPadding = PaddingValues(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            TelemetryRow("Battery Technology", techValue)
                            AeroDivider()
                            TelemetryRow("Reported Charge Counter", capacityText)
                            AeroDivider()
                            TelemetryRow("Instantaneous Current", currentText)
                            AeroDivider()
                            TelemetryRow("Remaining Energy Counter", energyText)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BatteryHeroGaugeCard(snapshot: BatterySnapshot) {
    val palette = AeroThemeTokens.palette
    val reducedMotion = LocalAeroReducedMotion.current
    val targetFraction = (snapshot.levelPercent ?: 0) / 100f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 420),
        label = "battery_arc_fraction"
    )
    val targetColor = stateAccentColor(snapshot)
    val animatedColor by animateColorAsState(
        targetValue = targetColor,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 280),
        label = "battery_arc_color"
    )

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("battery_hero_gauge"),
        cornerRadius = 20.dp,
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
                    text = "LIVE BATTERY LEVEL",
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
                        .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = snapshot.chargingState.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = animatedColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(196.dp)
            ) {
                Canvas(modifier = Modifier.size(196.dp)) {
                    val strokeWidth = 14.dp.toPx()
                    val inset = strokeWidth / 2f + 8.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    drawArc(
                        color = palette.divider,
                        startAngle = -90f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                    )

                    if (animatedFraction > 0.005f) {
                        drawArc(
                            color = animatedColor,
                            startAngle = -90f,
                            sweepAngle = 360f * animatedFraction,
                            useCenter = false,
                            topLeft = topLeft,
                            size = arcSize,
                            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
                        )
                    }
                }

                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        text = snapshot.levelPercent?.let { "$it%" } ?: "—",
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = AeroMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary,
                        modifier = Modifier.testTag("battery_percentage_text")
                    )
                    Text(
                        text = "SOURCE: ${snapshot.powerSource.label.uppercase()}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily
                        ),
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun BatteryMetricCard(
    title: String,
    value: String,
    subtitle: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = modifier,
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = title.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.8.sp
                ),
                color = accentColor
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AeroMonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
        }
    }
}

@Composable
private fun TelemetryRow(label: String, value: String) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontFamily = AeroMonoFontFamily,
                fontFeatureSettings = "tnum"
            ),
            color = palette.textPrimary
        )
    }
}

@Composable
private fun stateAccentColor(snapshot: BatterySnapshot): Color {
    val palette = AeroThemeTokens.palette
    val pct = snapshot.levelPercent ?: 50
    return when {
        snapshot.chargingState == BatteryChargingState.CHARGING ||
            snapshot.chargingState == BatteryChargingState.FULL -> palette.instrumentOk
        pct <= 15 -> palette.accent
        pct <= 25 -> palette.instrumentWarn
        else -> palette.textPrimary
    }
}

@Composable
private fun temperatureAccentColor(celsius: Float?): Color {
    val palette = AeroThemeTokens.palette
    if (celsius == null) return palette.textSecondary
    return when {
        celsius >= 42f -> palette.accent
        celsius >= 36f -> palette.instrumentWarn
        else -> palette.instrumentOk
    }
}
