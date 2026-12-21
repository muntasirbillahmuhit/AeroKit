package com.example.aerokit.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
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
import com.example.aerokit.data.AeroReportExporter
import com.example.aerokit.device.HardwareSensorSpec
import com.example.aerokit.device.LiveSensorReading
import com.example.aerokit.device.SupportedSensorType
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroReportExportDialog
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.viewmodel.SensorViewModel
import java.util.Locale
import kotlin.math.abs

@Composable
fun SensorTesterScreen(
    onBackClick: () -> Unit,
    viewModel: SensorViewModel = viewModel()
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val palette = AeroThemeTokens.palette
    var showExportDialog by remember { mutableStateOf(false) }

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
            viewModel.stopTesting()
        }
    }

    val activeSpecForExport = uiState.selectedSpec
    if (showExportDialog && activeSpecForExport != null && uiState.recordedSamples.isNotEmpty()) {
        val snapshotSamples = remember(showExportDialog) { uiState.recordedSamples }
        AeroReportExportDialog(
            title = "${activeSpecForExport.type.displayName} (${snapshotSamples.size} samples)",
            onDismissRequest = { showExportDialog = false },
            generatePayload = { format ->
                AeroReportExporter.generateSensorExport(
                    sensorName = activeSpecForExport.name,
                    sensorType = activeSpecForExport.type,
                    samples = snapshotSamples,
                    format = format
                )
            }
        )
    }

    ToolScreenScaffold(
        title = "Sensor Tester",
        subtitle = "Real-time hardware sensor diagnostics",
        tool = AeroTool.SENSOR_TESTER,
        toolId = "sensor_tester",
        keepScreenOn = true,
        onBackClick = onBackClick
    ) {
        if (!uiState.sensorServiceAvailable || uiState.availableSensors.isEmpty()) {
            item {
                AeroEmptyState(
                    icon = AeroVectors.SensorTester,
                    title = if (!uiState.sensorServiceAvailable) {
                        "Sensor Service Unavailable"
                    } else {
                        "No Supported Sensors Detected"
                    },
                    message = uiState.errorMessage
                        ?: "None of the supported hardware sensors (accelerometer, gyroscope, magnetometer, proximity, light, pressure, gravity, linear acceleration, or rotation vector) are exposed by this device.",
                    modifier = Modifier.testTag("sensor_unavailable_card")
                )
            }
            return@ToolScreenScaffold
        }

        // 1. Available Sensors Selector Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroSectionHeader(
                    title = "Detected Sensors",
                    showAccentDot = true,
                    trailing = {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                        ) {
                            Text(
                                text = "${uiState.availableSensors.size} / ${SupportedSensorType.entries.size} AVAILABLE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("sensor_detected_count")
                            )
                        }
                    }
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(uiState.availableSensors, key = { it.type.name }) { spec ->
                        AeroChip(
                            label = spec.type.displayName,
                            selected = uiState.selectedSensorType == spec.type,
                            onClick = { viewModel.selectSensor(context, spec.type) },
                            modifier = Modifier.testTag("sensor_chip_${spec.type.name.lowercase()}")
                        )
                    }
                }
            }
        }

        val selectedSpec = uiState.selectedSpec
        if (selectedSpec != null) {
            // 2. Start / Stop Live Testing Control Card
            item {
                val activeColor by animateColorAsState(
                    targetValue = if (uiState.isTesting) palette.accent else palette.textSecondary,
                    label = "sensor_active_color"
                )
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = if (uiState.isTesting) palette.accent else palette.divider,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = selectedSpec.type.displayName.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.sp
                                    ),
                                    color = activeColor
                                )
                                Text(
                                    text = selectedSpec.name,
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(activeColor.copy(alpha = 0.14f))
                                    .border(1.dp, activeColor.copy(alpha = 0.45f), RoundedCornerShape(8.dp))
                            ) {
                                Text(
                                    text = if (uiState.isTesting) "ACTIVE" else "STOPPED",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = activeColor,
                                    modifier = Modifier
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                        .testTag("sensor_testing_status")
                                )
                            }
                        }

                        if (uiState.errorMessage != null) {
                            Text(
                                text = uiState.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.accent
                            )
                        }

                        AeroPrimaryButton(
                            onClick = {
                                if (uiState.isTesting) {
                                    viewModel.stopTesting()
                                } else {
                                    viewModel.startTesting(context)
                                }
                            },
                            useAccent = uiState.isTesting,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sensor_start_stop_button")
                        ) {
                            Text(if (uiState.isTesting) "Stop Testing" else "Start Testing")
                        }

                        if (uiState.recordedSamples.isNotEmpty()) {
                            AeroDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "SESSION LOG · ${uiState.recordedSamples.size} SAMPLES",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.textSecondary,
                                    modifier = Modifier.testTag("sensor_sample_count")
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    AeroSecondaryButton(
                                        onClick = { viewModel.clearRecordedSamples() },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("sensor_clear_samples_button")
                                    ) {
                                        Text("Clear")
                                    }
                                    AeroSecondaryButton(
                                        onClick = { showExportDialog = true },
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                        modifier = Modifier.testTag("sensor_export_button")
                                    ) {
                                        Text("Export CSV/JSON")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 3. Real-Time Sensor Visualization & Live Values
            item {
                LiveSensorVisualizationCard(
                    spec = selectedSpec,
                    reading = uiState.currentReading,
                    isTesting = uiState.isTesting
                )
            }

            // 4. Hardware Sensor Specification Card
            item {
                SensorMetadataCard(spec = selectedSpec)
            }
        }
    }
}

@Composable
private fun LiveSensorVisualizationCard(
    spec: HardwareSensorSpec,
    reading: LiveSensorReading?,
    isTesting: Boolean
) {
    val palette = AeroThemeTokens.palette
    val chartAccent = if (isTesting) palette.accent else palette.textPrimary

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sensor_live_card"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "LIVE READINGS",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = palette.textSecondary
                )
                Text(
                    text = if (reading != null) "ACCURACY ${reading.accuracy}" else "WAITING",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textSecondary
                )
            }

            if (reading == null) {
                Text(
                    text = if (isTesting) {
                        "Listening for hardware events from ${spec.name}..."
                    } else {
                        "Tap Start Testing to stream live readings from ${spec.name}."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textSecondary
                )
                return@AeroCard
            }

            when (spec.type) {
                SupportedSensorType.PROXIMITY -> {
                    val distance = reading.values.firstOrNull() ?: 0f
                    val nearThreshold = spec.maximumRange.coerceAtMost(5f).coerceAtLeast(1f)
                    val isNear = distance < nearThreshold
                    val proximityAccent = if (isNear) palette.accent else palette.textPrimary

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = if (isNear) "NEAR" else "FAR",
                                style = MaterialTheme.typography.headlineMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = proximityAccent
                            )
                            Text(
                                text = String.format(Locale.US, "Distance: %.2f cm", distance),
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textSecondary
                            )
                        }
                        ProximityRingIndicator(
                            isNear = isNear,
                            accentColor = proximityAccent,
                            trackColor = palette.divider,
                            modifier = Modifier.size(72.dp)
                        )
                    }
                }

                SupportedSensorType.LIGHT -> {
                    val lux = reading.values.firstOrNull() ?: 0f
                    Text(
                        text = String.format(Locale.US, "%.1f lx", lux),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = AeroMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "Ambient illuminance",
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    SensorTrendChart(
                        samples = reading.history,
                        maxReference = spec.maximumRange.coerceAtLeast(1000f).coerceAtMost(10_000f),
                        accentColor = chartAccent,
                        gridColor = palette.divider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    )
                }

                SupportedSensorType.PRESSURE -> {
                    val hpa = reading.values.firstOrNull() ?: 0f
                    val delta = hpa - 1013.25f
                    Text(
                        text = String.format(Locale.US, "%.2f hPa", hpa),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontFamily = AeroMonoFontFamily,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = String.format(Locale.US, "%+.2f hPa vs standard sea-level (1013.25 hPa)", delta),
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                    SensorTrendChart(
                        samples = reading.history,
                        maxReference = 1100f,
                        accentColor = chartAccent,
                        gridColor = palette.divider,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(92.dp)
                    )
                }

                else -> {
                    val labels = spec.type.axisLabels
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        reading.values.take(3).forEachIndexed { idx, v ->
                            AxisValueTile(
                                axis = labels.getOrElse(idx) { "A$idx" },
                                value = v,
                                unit = spec.type.unit,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AxisVectorPad(
                            x = reading.values.getOrElse(0) { 0f },
                            y = reading.values.getOrElse(1) { 0f },
                            maxRange = spec.maximumRange.coerceAtLeast(1f).coerceAtMost(25f),
                            accentColor = chartAccent,
                            gridColor = palette.divider,
                            modifier = Modifier.size(96.dp)
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val strengthLabel = when (spec.type) {
                                SupportedSensorType.MAGNETOMETER -> "Field Strength"
                                SupportedSensorType.GYROSCOPE -> "Angular Speed"
                                else -> "Vector Magnitude"
                            }
                            Text(
                                text = strengthLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                            Text(
                                text = if (spec.type.unit.isNotEmpty()) {
                                    String.format(Locale.US, "%.2f %s", reading.magnitude, spec.type.unit)
                                } else {
                                    String.format(Locale.US, "%.3f", reading.magnitude)
                                },
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = AeroMonoFontFamily,
                                    fontFeatureSettings = "tnum"
                                ),
                                color = palette.textPrimary
                            )
                            SensorTrendChart(
                                samples = reading.history,
                                maxReference = spec.maximumRange.coerceAtLeast(10f).coerceAtMost(80f),
                                accentColor = chartAccent,
                                gridColor = palette.divider,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AxisValueTile(
    axis: String,
    value: Float,
    unit: String,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, RoundedCornerShape(12.dp))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = axis.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.textSecondary
            )
            Text(
                text = String.format(Locale.US, "%.2f", value),
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontFamily = AeroMonoFontFamily,
                    fontFeatureSettings = "tnum"
                ),
                color = palette.textPrimary,
                maxLines = 1
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun AxisVectorPad(
    x: Float,
    y: Float,
    maxRange: Float,
    accentColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (size.minDimension / 2f) - 6.dp.toPx()

        drawCircle(
            color = gridColor,
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.5.dp.toPx())
        )
        drawCircle(
            color = gridColor,
            radius = r * 0.5f,
            center = Offset(cx, cy),
            style = Stroke(width = 1.dp.toPx())
        )
        drawLine(gridColor, Offset(cx - r, cy), Offset(cx + r, cy), strokeWidth = 1.dp.toPx())
        drawLine(gridColor, Offset(cx, cy - r), Offset(cx, cy + r), strokeWidth = 1.dp.toPx())

        val normX = (x / maxRange).coerceIn(-1f, 1f)
        val normY = (y / maxRange).coerceIn(-1f, 1f)
        val dot = Offset(cx + normX * (r * 0.85f), cy - normY * (r * 0.85f))

        drawLine(
            color = accentColor.copy(alpha = 0.65f),
            start = Offset(cx, cy),
            end = dot,
            strokeWidth = 2.dp.toPx(),
            cap = StrokeCap.Round
        )
        drawCircle(color = accentColor, radius = 5.5.dp.toPx(), center = dot)
    }
}

@Composable
private fun ProximityRingIndicator(
    isNear: Boolean,
    accentColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val maxR = size.minDimension / 2f - 4.dp.toPx()
        drawCircle(color = trackColor, radius = maxR, center = c, style = Stroke(width = 2.5.dp.toPx()))
        drawCircle(
            color = accentColor.copy(alpha = if (isNear) 0.25f else 0.10f),
            radius = if (isNear) maxR * 0.82f else maxR * 0.45f,
            center = c
        )
        drawCircle(
            color = accentColor,
            radius = if (isNear) maxR * 0.45f else maxR * 0.25f,
            center = c
        )
    }
}

@Composable
private fun SensorTrendChart(
    samples: List<Float>,
    maxReference: Float,
    accentColor: Color,
    gridColor: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())
        if (samples.size < 2) return@Canvas

        val minVal = samples.minOrNull() ?: 0f
        val maxVal = (samples.maxOrNull() ?: maxReference).coerceAtLeast(minVal + 0.001f)
        val span = (maxVal - minVal).coerceAtLeast(abs(maxReference) * 0.05f).coerceAtLeast(0.01f)

        val linePath = Path()
        val fillPath = Path()
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        samples.forEachIndexed { idx, value ->
            val frac = ((value - minVal) / span).coerceIn(0f, 1f)
            val x = idx * stepX
            val y = h - (frac * (h * 0.85f) + h * 0.07f)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }
        fillPath.lineTo((samples.size - 1) * stepX, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(accentColor.copy(alpha = 0.22f), Color.Transparent)
            )
        )
        drawPath(
            path = linePath,
            color = accentColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun SensorMetadataCard(spec: HardwareSensorSpec) {
    val palette = AeroThemeTokens.palette
    val rows = listOf(
        "Sensor Name" to spec.name,
        "Vendor" to spec.vendor,
        "Version" to spec.version.toString(),
        "Maximum Range" to "${spec.maximumRange} ${spec.type.unit}".trim(),
        "Resolution" to "${spec.resolution} ${spec.type.unit}".trim(),
        "Power Consumption" to if (spec.powerMa > 0f) {
            String.format(Locale.US, "%.2f mA", spec.powerMa)
        } else {
            "Not available on this device."
        },
        "Availability" to "Available",
        "Wake-Up Sensor" to if (spec.isWakeUpSensor) "Yes" else "No"
    )

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AeroSectionHeader(title = "Sensor Specifications")
        AeroCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sensor_metadata_card"),
            cornerRadius = 16.dp,
            contentPadding = PaddingValues(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEachIndexed { idx, (label, value) ->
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
                        Spacer(modifier = Modifier.padding(horizontal = 6.dp))
                        Text(
                            text = value,
                            style = MaterialTheme.typography.bodyMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFamily = AeroMonoFontFamily,
                                fontFeatureSettings = "tnum"
                            ),
                            color = palette.textPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (idx < rows.lastIndex) {
                        AeroDivider()
                    }
                }
            }
        }
    }
}
