package com.example.aerokit.ui.screens

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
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
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Locale
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

const val STANDARD_SEA_LEVEL_HPA = 1013.25f
const val ALTIMETER_PRESSURE_MIN_HPA = 950f
const val ALTIMETER_PRESSURE_MAX_HPA = 1050f

/**
 * International Standard Atmosphere (ICAO) barometric altitude formula in meters.
 * Matches Android's SensorManager.getAltitude(seaLevelPressureHpa, pressureHpa).
 */
fun calculateAltitudeMeters(
    pressureHpa: Float,
    seaLevelPressureHpa: Float = STANDARD_SEA_LEVEL_HPA
): Float {
    if (!pressureHpa.isFinite() || !seaLevelPressureHpa.isFinite() ||
        pressureHpa <= 0f || seaLevelPressureHpa <= 0f
    ) {
        return 0f
    }
    val ratio = (pressureHpa / seaLevelPressureHpa).toDouble()
    return (44330.0 * (1.0 - ratio.pow(1.0 / 5.255))).toFloat()
}

fun calculateSeaLevelPressureFromKnownAltitude(
    pressureHpa: Float,
    knownAltitudeMeters: Float
): Float {
    if (!pressureHpa.isFinite() || !knownAltitudeMeters.isFinite() || pressureHpa <= 0f) {
        return STANDARD_SEA_LEVEL_HPA
    }
    val factor = (1.0 - knownAltitudeMeters.toDouble() / 44330.0).coerceAtLeast(0.1)
    return (pressureHpa.toDouble() / factor.pow(5.255)).toFloat().coerceIn(900f, 1100f)
}

fun metersToFeet(meters: Float): Float =
    if (meters.isFinite()) meters * 3.2808399f else 0f

fun hpaToInHg(hpa: Float): Float =
    if (hpa.isFinite()) hpa * 0.029529983f else 0f

fun hpaToMmHg(hpa: Float): Float =
    if (hpa.isFinite()) hpa * 0.75006156f else 0f

fun pressureGaugeFraction(
    pressureHpa: Float,
    minHpa: Float = ALTIMETER_PRESSURE_MIN_HPA,
    maxHpa: Float = ALTIMETER_PRESSURE_MAX_HPA
): Float {
    if (!pressureHpa.isFinite() || maxHpa <= minHpa) return 0f
    return ((pressureHpa - minHpa) / (maxHpa - minHpa)).coerceIn(0f, 1f)
}

fun classifyPressureTrend(samplesHpa: List<Float>): String {
    if (samplesHpa.size < 6) return "Collecting"
    val split = (samplesHpa.size / 3).coerceAtLeast(2)
    val startAvg = samplesHpa.take(split).average()
    val endAvg = samplesHpa.takeLast(split).average()
    val delta = endAvg - startAvg
    return when {
        delta >= 0.08 -> "Rising"
        delta <= -0.08 -> "Falling"
        else -> "Steady"
    }
}

fun classifyBarometricCondition(pressureHpa: Float): Pair<String, String> = when {
    !pressureHpa.isFinite() || pressureHpa <= 0f -> "Unavailable" to "Waiting for barometer telemetry"
    pressureHpa < 1000f -> "Low Pressure" to "Often associated with clouds, wind, or unsettled weather"
    pressureHpa <= 1020f -> "Normal Range" to "Typical sea-level atmospheric pressure band"
    else -> "High Pressure" to "Usually linked with calm, clearer weather conditions"
}

@Composable
fun AltimeterScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    var sensorAvailable by remember { mutableStateOf(true) }
    var sensorName by remember { mutableStateOf("Barometer Sensor") }
    var sensorMaxRange by remember { mutableFloatStateOf(0f) }
    var sensorResolution by remember { mutableFloatStateOf(0f) }

    var useImperial by rememberSaveable { mutableStateOf(false) }
    var isHeld by rememberSaveable { mutableStateOf(false) }
    var seaLevelHpa by rememberSaveable { mutableFloatStateOf(STANDARD_SEA_LEVEL_HPA) }
    var isZeroed by rememberSaveable { mutableStateOf(false) }
    var zeroBaselineAltitudeMeters by rememberSaveable { mutableFloatStateOf(0f) }

    var currentPressureHpa by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var minPressureHpa by remember { mutableStateOf<Float?>(null) }
    var maxPressureHpa by remember { mutableStateOf<Float?>(null) }
    var sumPressureHpa by remember { mutableDoubleStateOf(0.0) }
    var sampleCount by remember { mutableIntStateOf(0) }
    var pressureHistory by remember { mutableStateOf<List<Float>>(emptyList()) }

    val latestHeld by rememberUpdatedState(isHeld)

    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val pressureSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_PRESSURE)

        if (sensorManager == null || pressureSensor == null) {
            sensorAvailable = false
            return@DisposableEffect onDispose {}
        }

        sensorAvailable = true
        sensorName = pressureSensor.name.ifBlank { "Barometer Sensor" }
        sensorMaxRange = pressureSensor.maximumRange
        sensorResolution = pressureSensor.resolution

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (latestHeld) return
                val pressure = event.values.firstOrNull() ?: return
                if (!pressure.isFinite() || pressure <= 0f) return

                currentPressureHpa = pressure
                hasReading = true
                minPressureHpa = minOf(minPressureHpa ?: pressure, pressure)
                maxPressureHpa = maxOf(maxPressureHpa ?: pressure, pressure)
                sumPressureHpa += pressure.toDouble()
                sampleCount += 1
                pressureHistory = (pressureHistory + pressure).takeLast(60)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
        }

        fun register() {
            sensorManager.registerListener(listener, pressureSensor, SensorManager.SENSOR_DELAY_UI)
        }

        fun unregister() {
            sensorManager.unregisterListener(listener)
        }

        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> register()
                Lifecycle.Event.ON_PAUSE -> unregister()
                else -> {}
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            register()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            unregister()
        }
    }

    val absoluteAltitudeM = if (hasReading) calculateAltitudeMeters(currentPressureHpa, seaLevelHpa) else 0f
    val displayedAltitudeM = if (isZeroed && hasReading) {
        absoluteAltitudeM - zeroBaselineAltitudeMeters
    } else {
        absoluteAltitudeM
    }
    val altitudeUnit = if (useImperial) "ft" else "m"
    val displayedAltitude = if (useImperial) metersToFeet(displayedAltitudeM) else displayedAltitudeM
    val minDisplayedAlt = maxPressureHpa?.let {
        val alt = calculateAltitudeMeters(it, seaLevelHpa)
        val adj = if (isZeroed) alt - zeroBaselineAltitudeMeters else alt
        if (useImperial) metersToFeet(adj) else adj
    }
    val maxDisplayedAlt = minPressureHpa?.let {
        val alt = calculateAltitudeMeters(it, seaLevelHpa)
        val adj = if (isZeroed) alt - zeroBaselineAltitudeMeters else alt
        if (useImperial) metersToFeet(adj) else adj
    }
    val avgDisplayedAlt = if (sampleCount > 0) {
        val avgPressure = (sumPressureHpa / sampleCount).toFloat()
        val alt = calculateAltitudeMeters(avgPressure, seaLevelHpa)
        val adj = if (isZeroed) alt - zeroBaselineAltitudeMeters else alt
        if (useImperial) metersToFeet(adj) else adj
    } else {
        null
    }

    val (conditionTitle, conditionNote) = classifyBarometricCondition(currentPressureHpa)
    val trendLabel = classifyPressureTrend(pressureHistory)
    val isLowPressureAlert = hasReading && currentPressureHpa < 1000f
    val animatedFraction by animateFloatAsState(
        targetValue = if (hasReading) pressureGaugeFraction(currentPressureHpa) else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "altimeter_pressure_gauge"
    )

    fun resetSessionStats() {
        val p = if (hasReading) currentPressureHpa else null
        minPressureHpa = p
        maxPressureHpa = p
        sumPressureHpa = p?.toDouble() ?: 0.0
        sampleCount = if (p != null) 1 else 0
        pressureHistory = if (p != null) listOf(p) else emptyList()
    }

    fun formatAlt(value: Float): String {
        val prefix = if (isZeroed && value > 0.05f) "+" else ""
        return String.format(Locale.US, "%s%.1f %s", prefix, value, altitudeUnit)
    }

    ToolScreenScaffold(
        title = "Altimeter",
        subtitle = "Barometric altitude & atmospheric pressure",
        tool = AeroTool.ALTIMETER,
        toolId = "altimeter",
        onBackClick = onBackClick
    ) {
        if (!sensorAvailable) {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = palette.accent,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Barometer Sensor Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = "This device does not expose a hardware barometric pressure sensor (Sensor.TYPE_PRESSURE), which is required to measure pressure-based altitude.",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AeroChip(
                        label = "Metric (m · hPa)",
                        selected = !useImperial,
                        onClick = { useImperial = false },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("altimeter_unit_metric")
                    )
                    AeroChip(
                        label = "Imperial (ft · inHg)",
                        selected = useImperial,
                        onClick = { useImperial = true },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("altimeter_unit_imperial")
                    )
                }
            }

            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = if (isLowPressureAlert) palette.accent else palette.divider,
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
                                text = if (isZeroed) "RELATIVE HEIGHT (Δ)" else "BAROMETRIC ALTITUDE",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = if (isZeroed) palette.accent else palette.textSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceSecondary)
                                    .border(
                                        1.dp,
                                        if (isHeld || isLowPressureAlert) palette.accent else palette.divider,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = when {
                                        isHeld -> "HELD"
                                        !hasReading -> "WAITING"
                                        else -> conditionTitle.uppercase(Locale.US)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isHeld || isLowPressureAlert) palette.accent else palette.textPrimary
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        ) {
                            PressureArcGauge(
                                fraction = animatedFraction,
                                highlightAccent = isLowPressureAlert || isZeroed,
                                modifier = Modifier.size(210.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (hasReading) {
                                        val prefix = if (isZeroed && displayedAltitude > 0.05f) "+" else ""
                                        String.format(Locale.US, "%s%.1f", prefix, displayedAltitude)
                                    } else {
                                        "—"
                                    },
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = AeroDotMatrixFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isZeroed) palette.accent else palette.textPrimary,
                                    modifier = Modifier.testTag("altimeter_altitude_readout")
                                )
                                Text(
                                    text = if (hasReading) {
                                        val pLabel = if (useImperial) {
                                            String.format(Locale.US, "%.2f inHg", hpaToInHg(currentPressureHpa))
                                        } else {
                                            String.format(Locale.US, "%.2f hPa", currentPressureHpa)
                                        }
                                        "$altitudeUnit  ·  $pLabel"
                                    } else {
                                        "$altitudeUnit (altitude)"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary,
                                    modifier = Modifier.testTag("altimeter_pressure_readout")
                                )
                            }
                        }

                        Text(
                            text = if (hasReading) {
                                if (isZeroed) {
                                    val absAlt = if (useImperial) metersToFeet(absoluteAltitudeM) else absoluteAltitudeM
                                    "Measuring elevation change from zero point (abs ${String.format(Locale.US, "%.1f %s", absAlt, altitudeUnit)})."
                                } else {
                                    conditionNote
                                }
                            } else {
                                "Waiting for barometer sensor reading..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = { isHeld = !isHeld },
                                useAccent = isHeld,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("altimeter_hold_button")
                            ) {
                                Text(if (isHeld) "Resume" else "Hold")
                            }
                            AeroSecondaryButton(
                                onClick = {
                                    if (isZeroed) {
                                        isZeroed = false
                                    } else if (hasReading) {
                                        zeroBaselineAltitudeMeters = absoluteAltitudeM
                                        isZeroed = true
                                    }
                                },
                                enabled = hasReading || isZeroed,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("altimeter_zero_button")
                            ) {
                                Text(if (isZeroed) "Clear Zero" else "Zero Height")
                            }
                        }

                        AeroSecondaryButton(
                            onClick = { resetSessionStats() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("altimeter_reset_button")
                        ) {
                            Text("Reset Session Stats")
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroStatBox(
                        label = "Pressure",
                        value = if (hasReading) {
                            if (useImperial) {
                                String.format(Locale.US, "%.2f inHg", hpaToInHg(currentPressureHpa))
                            } else {
                                String.format(Locale.US, "%.2f hPa", currentPressureHpa)
                            }
                        } else {
                            "—"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = if (useImperial) "Millibars" else "mmHg",
                        value = if (hasReading) {
                            if (useImperial) {
                                String.format(Locale.US, "%.1f hPa", currentPressureHpa)
                            } else {
                                String.format(Locale.US, "%.1f mmHg", hpaToMmHg(currentPressureHpa))
                            }
                        } else {
                            "—"
                        },
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Trend",
                        value = trendLabel,
                        highlightAccent = trendLabel == "Falling",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AeroStatBox(
                        label = "Min Alt",
                        value = minDisplayedAlt?.let(::formatAlt) ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Avg Alt",
                        value = avgDisplayedAlt?.let(::formatAlt) ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Max Alt",
                        value = maxDisplayedAlt?.let(::formatAlt) ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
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
                                text = "PRESSURE TREND (950–1050 hPa)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = if (sensorMaxRange > 0f) {
                                    "MAX ${String.format(Locale.US, "%.0f hPa", sensorMaxRange)}"
                                } else {
                                    sensorName
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        PressureTrendChart(
                            samplesHpa = pressureHistory,
                            lineColor = if (isLowPressureAlert) palette.accent else palette.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = sensorName,
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary
                            )
                            if (sensorResolution > 0f) {
                                Text(
                                    text = "RES ${String.format(Locale.US, "%.4f hPa", sensorResolution)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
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
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SEA-LEVEL PRESSURE (QNH)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = if (useImperial) {
                                    String.format(Locale.US, "%.2f inHg", hpaToInHg(seaLevelHpa))
                                } else {
                                    String.format(Locale.US, "%.2f hPa", seaLevelHpa)
                                },
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = palette.textPrimary
                            )
                        }
                        AeroSlider(
                            value = seaLevelHpa,
                            onValueChange = { raw ->
                                seaLevelHpa = (raw * 4f).roundToInt() / 4f
                            },
                            valueRange = ALTIMETER_PRESSURE_MIN_HPA..ALTIMETER_PRESSURE_MAX_HPA,
                            useAccent = seaLevelHpa != STANDARD_SEA_LEVEL_HPA,
                            modifier = Modifier.testTag("altimeter_qnh_slider")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Match local airport QNH for true altitude.",
                                style = MaterialTheme.typography.labelSmall,
                                color = palette.textSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            if (seaLevelHpa != STANDARD_SEA_LEVEL_HPA) {
                                TextButton(onClick = { seaLevelHpa = STANDARD_SEA_LEVEL_HPA }) {
                                    Text("Reset 1013.25", color = palette.accent)
                                }
                            }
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "BAROMETRIC REFERENCE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    AltimeterGuideRow("< 1000 hPa", "Low pressure / unsettled weather", true)
                    AeroDivider()
                    AltimeterGuideRow("1013.25 hPa", "Standard sea-level (ISA / QNH)", false)
                    AeroDivider()
                    AltimeterGuideRow("> 1020 hPa", "High pressure / calm & clear", false)
                    AeroDivider()
                    Text(
                        text = "Tip: Changes in local weather shift barometric altitude (~8.4 m per 1 hPa). Use Zero Height for relative stair or hill climbs.",
                        style = MaterialTheme.typography.labelSmall,
                        color = palette.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun AltimeterGuideRow(range: String, label: String, highlight: Boolean) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = range,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = AeroMonoFontFamily
            ),
            color = if (highlight) palette.accent else palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun PressureArcGauge(
    fraction: Float,
    highlightAccent: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val trackColor = palette.divider
    val tickColor = palette.textSecondary.copy(alpha = 0.65f)
    val sweepColor = if (highlightAccent) palette.accent else palette.textPrimary
    val accentColor = palette.accent
    val surfaceColor = palette.surface

    Canvas(modifier = modifier) {
        val strokeWidth = 14.dp.toPx()
        val inset = strokeWidth / 2f + 10.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val center = Offset(size.width / 2f, size.height / 2f)

        val startAngle = 140f
        val maxSweep = 260f
        val clamped = fraction.coerceIn(0f, 1f)

        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = maxSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        if (clamped > 0.005f) {
            drawArc(
                color = sweepColor,
                startAngle = startAngle,
                sweepAngle = maxSweep * clamped,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
        }

        val outerR = arcSize.width / 2f - strokeWidth * 0.85f
        val innerR = outerR - 8.dp.toPx()
        for (step in 0..4) {
            val angleDeg = startAngle + (step / 4f) * maxSweep
            val rad = Math.toRadians(angleDeg.toDouble())
            drawLine(
                color = if (step == 0) accentColor else tickColor,
                start = Offset(
                    center.x + (innerR * cos(rad)).toFloat(),
                    center.y + (innerR * sin(rad)).toFloat()
                ),
                end = Offset(
                    center.x + (outerR * cos(rad)).toFloat(),
                    center.y + (outerR * sin(rad)).toFloat()
                ),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Butt
            )
        }

        // Standard sea-level 1013.25 hPa marker
        val stdFrac = pressureGaugeFraction(STANDARD_SEA_LEVEL_HPA)
        val stdRad = Math.toRadians((startAngle + maxSweep * stdFrac).toDouble())
        val stdR = arcSize.width / 2f
        drawCircle(
            color = surfaceColor,
            radius = 4.dp.toPx(),
            center = Offset(
                center.x + (stdR * cos(stdRad)).toFloat(),
                center.y + (stdR * sin(stdRad)).toFloat()
            )
        )

        val tipRad = Math.toRadians((startAngle + maxSweep * clamped).toDouble())
        val tipR = arcSize.width / 2f
        val tip = Offset(
            center.x + (tipR * cos(tipRad)).toFloat(),
            center.y + (tipR * sin(tipRad)).toFloat()
        )
        drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = tip)
        drawCircle(color = accentColor, radius = 3.5.dp.toPx(), center = tip)
    }
}

@Composable
private fun PressureTrendChart(
    samplesHpa: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val gridColor = palette.divider
    val refColor = palette.textSecondary.copy(alpha = 0.55f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val stdY = h * (1f - pressureGaugeFraction(STANDARD_SEA_LEVEL_HPA))
        drawLine(
            color = refColor,
            start = Offset(0f, stdY),
            end = Offset(w, stdY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
        drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())

        if (samplesHpa.size < 2) return@Canvas

        val linePath = Path()
        val stepX = w / (samplesHpa.size - 1).coerceAtLeast(1)
        samplesHpa.forEachIndexed { idx, hpa ->
            val x = idx * stepX
            val y = h * (1f - pressureGaugeFraction(hpa))
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
        )
    }
}
