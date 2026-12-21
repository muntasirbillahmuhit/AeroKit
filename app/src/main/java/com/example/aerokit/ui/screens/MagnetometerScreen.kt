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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

const val MAGNETOMETER_GAUGE_MAX_UT = 200f
const val MAGNETOMETER_EARTH_REF_UT = 50f
const val MAGNETOMETER_INTERFERENCE_UT = 75f
const val MAGNETOMETER_STRONG_UT = 150f

fun microTeslaToMilliGauss(microTesla: Float): Float =
    if (microTesla.isFinite()) microTesla * 10f else 0f

fun magnetometerGaugeFraction(
    microTesla: Float,
    maxRefUt: Float = MAGNETOMETER_GAUGE_MAX_UT
): Float {
    if (!microTesla.isFinite() || maxRefUt <= 0f) return 0f
    return (abs(microTesla) / maxRefUt).coerceIn(0f, 1f)
}

fun computeRelativeMagneticDelta(
    x: Float,
    y: Float,
    z: Float,
    baselineX: Float,
    baselineY: Float,
    baselineZ: Float
): Float = computeMagneticFluxMicroTesla(x - baselineX, y - baselineY, z - baselineZ)

fun classifyMagnetometerReading(fluxMicroTesla: Float): Pair<String, String> = when {
    !fluxMicroTesla.isFinite() -> "Unavailable" to "Waiting for sensor telemetry"
    fluxMicroTesla < 20f -> "Weak Field" to "Shielded or low ambient magnetic field"
    fluxMicroTesla <= MAGNETOMETER_INTERFERENCE_UT ->
        "Normal Earth Field" to "Typical background geomagnetic range (25–65 µT)"
    fluxMicroTesla < MAGNETOMETER_STRONG_UT ->
        "Interference" to "Nearby electronics, speakers, or magnetic mount"
    else ->
        "Strong Source" to "Very strong magnet or ferrous metal in close range"
}

@Composable
fun MagnetometerScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    var sensorAvailable by remember { mutableStateOf(true) }
    var sensorName by remember { mutableStateOf("Magnetometer") }
    var sensorMaxRange by remember { mutableFloatStateOf(0f) }
    var sensorResolution by remember { mutableFloatStateOf(0f) }
    var accuracyStatus by remember { mutableIntStateOf(SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM) }

    var isHeld by rememberSaveable { mutableStateOf(false) }
    var isBaselineSet by rememberSaveable { mutableStateOf(false) }
    var baseX by rememberSaveable { mutableFloatStateOf(0f) }
    var baseY by rememberSaveable { mutableFloatStateOf(0f) }
    var baseZ by rememberSaveable { mutableFloatStateOf(0f) }

    var magX by remember { mutableFloatStateOf(0f) }
    var magY by remember { mutableFloatStateOf(0f) }
    var magZ by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var minUt by remember { mutableStateOf<Float?>(null) }
    var maxUt by remember { mutableStateOf<Float?>(null) }
    var sumUt by remember { mutableDoubleStateOf(0.0) }
    var sampleCount by remember { mutableIntStateOf(0) }
    var historyUt by remember { mutableStateOf<List<Float>>(emptyList()) }

    val latestHeld by rememberUpdatedState(isHeld)

    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val magSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_MAGNETIC_FIELD)

        if (sensorManager == null || magSensor == null) {
            sensorAvailable = false
            return@DisposableEffect onDispose {}
        }

        sensorAvailable = true
        sensorName = magSensor.name.ifBlank { "3-Axis Magnetometer" }
        sensorMaxRange = magSensor.maximumRange
        sensorResolution = magSensor.resolution

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (latestHeld || event.values.size < 3) return
                val x = event.values[0]
                val y = event.values[1]
                val z = event.values[2]
                if (!x.isFinite() || !y.isFinite() || !z.isFinite()) return

                val total = computeMagneticFluxMicroTesla(x, y, z)
                magX = x
                magY = y
                magZ = z
                hasReading = true
                minUt = minOf(minUt ?: total, total)
                maxUt = maxOf(maxUt ?: total, total)
                sumUt += total.toDouble()
                sampleCount += 1
                historyUt = (historyUt + total).takeLast(60)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {
                if (sensor.type == Sensor.TYPE_MAGNETIC_FIELD) {
                    accuracyStatus = accuracy
                }
            }
        }

        fun register() {
            sensorManager.registerListener(listener, magSensor, SensorManager.SENSOR_DELAY_UI)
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

    val totalUt = if (hasReading) computeMagneticFluxMicroTesla(magX, magY, magZ) else 0f
    val displayX = if (isBaselineSet) magX - baseX else magX
    val displayY = if (isBaselineSet) magY - baseY else magY
    val displayZ = if (isBaselineSet) magZ - baseZ else magZ
    val displayedMagnitude = if (isBaselineSet && hasReading) {
        computeRelativeMagneticDelta(magX, magY, magZ, baseX, baseY, baseZ)
    } else {
        totalUt
    }
    val avgUt = if (sampleCount > 0) (sumUt / sampleCount).toFloat() else null
    val (statusTitle, statusNote) = classifyMagnetometerReading(totalUt)
    val isInterference = hasReading && totalUt > MAGNETOMETER_INTERFERENCE_UT

    val animatedFraction by animateFloatAsState(
        targetValue = if (hasReading) magnetometerGaugeFraction(displayedMagnitude) else 0f,
        animationSpec = tween(durationMillis = 150),
        label = "magnetometer_gauge"
    )

    val (accuracyLabel, accuracyColor) = when (accuracyStatus) {
        SensorManager.SENSOR_STATUS_ACCURACY_HIGH -> "HIGH ACCURACY" to palette.instrumentOk
        SensorManager.SENSOR_STATUS_ACCURACY_MEDIUM -> "MEDIUM ACCURACY" to palette.instrumentWarn
        else -> "LOW — FIGURE-8" to palette.accent
    }

    fun resetSessionStats() {
        minUt = if (hasReading) totalUt else null
        maxUt = if (hasReading) totalUt else null
        sumUt = if (hasReading) totalUt.toDouble() else 0.0
        sampleCount = if (hasReading) 1 else 0
        historyUt = if (hasReading) listOf(totalUt) else emptyList()
    }

    ToolScreenScaffold(
        title = "Magnetometer",
        subtitle = "3-axis magnetic flux (µT) & interference detector",
        tool = AeroTool.MAGNETOMETER,
        toolId = "magnetometer",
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
                            text = "Magnetometer Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = "This device does not expose a hardware geomagnetic field sensor (Sensor.TYPE_MAGNETIC_FIELD).",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )
                    }
                }
            }
        } else {
            item {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 18.dp,
                    borderColor = if (isInterference) palette.accent else palette.divider,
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
                                text = if (isBaselineSet) "RELATIVE DELTA (Δ)" else "TOTAL FLUX",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = if (isBaselineSet) palette.accent else palette.textSecondary
                            )
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(palette.surfaceSecondary)
                                    .border(
                                        1.dp,
                                        if (isHeld || isInterference) palette.accent else palette.divider,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = when {
                                        isHeld -> "HELD"
                                        !hasReading -> "WAITING"
                                        else -> statusTitle.uppercase(Locale.US)
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isHeld || isInterference) palette.accent else palette.textPrimary
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        ) {
                            MagnetometerArcGauge(
                                fraction = animatedFraction,
                                highlightAccent = isInterference || isBaselineSet,
                                showEarthMarker = !isBaselineSet,
                                modifier = Modifier.size(210.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (hasReading) {
                                        String.format(Locale.US, "%.1f", displayedMagnitude)
                                    } else {
                                        "—"
                                    },
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontFamily = AeroDotMatrixFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isInterference) palette.accent else palette.textPrimary,
                                    modifier = Modifier.testTag("magnetometer_readout")
                                )
                                Text(
                                    text = if (hasReading) {
                                        "µT  ·  ${String.format(Locale.US, "%.0f", microTeslaToMilliGauss(displayedMagnitude))} mG"
                                    } else {
                                        "µT (microtesla)"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Text(
                            text = if (hasReading) {
                                if (isBaselineSet) {
                                    "Showing vector delta from zeroed baseline (ambient ${String.format(Locale.US, "%.1f", totalUt)} µT)."
                                } else {
                                    statusNote
                                }
                            } else {
                                "Waiting for magnetic field sensor update..."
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
                                    .testTag("magnetometer_hold_button")
                            ) {
                                Text(if (isHeld) "Resume" else "Hold")
                            }
                            AeroSecondaryButton(
                                onClick = {
                                    if (isBaselineSet) {
                                        isBaselineSet = false
                                    } else if (hasReading) {
                                        baseX = magX
                                        baseY = magY
                                        baseZ = magZ
                                        isBaselineSet = true
                                    }
                                },
                                enabled = hasReading || isBaselineSet,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("magnetometer_tare_button")
                            ) {
                                Text(if (isBaselineSet) "Clear Zero" else "Zero Baseline")
                            }
                        }

                        AeroSecondaryButton(
                            onClick = { resetSessionStats() },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("magnetometer_reset_button")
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
                        label = "Min",
                        value = minUt?.let { String.format(Locale.US, "%.1f µT", it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Avg",
                        value = avgUt?.let { String.format(Locale.US, "%.1f µT", it) } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Peak",
                        value = maxUt?.let { String.format(Locale.US, "%.1f µT", it) } ?: "—",
                        highlightAccent = (maxUt ?: 0f) > MAGNETOMETER_INTERFERENCE_UT,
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
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "3-AXIS COMPONENTS",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = accuracyLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = accuracyColor
                            )
                        }
                        AxisVectorBarRow(label = "X AXIS", valueUt = displayX, hasReading = hasReading)
                        AxisVectorBarRow(label = "Y AXIS", valueUt = displayY, hasReading = hasReading)
                        AxisVectorBarRow(label = "Z AXIS", valueUt = displayZ, hasReading = hasReading)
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
                                text = "FIELD TREND (0–200 µT)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = if (sensorMaxRange > 0f) {
                                    "MAX ${String.format(Locale.US, "%.0f µT", sensorMaxRange)}"
                                } else {
                                    sensorName
                                },
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        MagneticTrendChart(
                            samplesUt = historyUt,
                            lineColor = if (isInterference) palette.accent else palette.textPrimary,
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
                                    text = "RES ${String.format(Locale.US, "%.3f µT", sensorResolution)}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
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
                        text = "FIELD STRENGTH GUIDE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    MagGuideRow("< 20 µT", "Weak / magnetically shielded", false)
                    AeroDivider()
                    MagGuideRow("25 – 65 µT", "Normal Earth magnetic field", false)
                    AeroDivider()
                    MagGuideRow("75 – 150 µT", "Electronics or speaker interference", true)
                    AeroDivider()
                    MagGuideRow("150+ µT", "Strong magnet / ferrous metal", true)
                }
            }
        }
    }
}

@Composable
private fun AxisVectorBarRow(
    label: String,
    valueUt: Float,
    hasReading: Boolean
) {
    val palette = AeroThemeTokens.palette
    val normalized = if (hasReading) (valueUt / 150f).coerceIn(-1f, 1f) else 0f
    val isStrong = hasReading && abs(valueUt) > 75f

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = palette.textSecondary
            )
            Text(
                text = if (hasReading) String.format(Locale.US, "%+.1f µT", valueUt) else "— µT",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isStrong) palette.accent else palette.textPrimary
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(palette.surfaceSecondary)
                .border(1.dp, palette.divider, RoundedCornerShape(999.dp))
        ) {
            val fillColor = if (isStrong) palette.accent else palette.textPrimary
            Canvas(modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                val midX = size.width / 2f
                drawLine(
                    color = palette.divider,
                    start = Offset(midX, 0f),
                    end = Offset(midX, size.height),
                    strokeWidth = 1.dp.toPx()
                )
                if (abs(normalized) > 0.01f) {
                    val endX = midX + (midX * normalized)
                    drawRect(
                        color = fillColor,
                        topLeft = Offset(minOf(midX, endX), 0f),
                        size = Size(abs(endX - midX), size.height)
                    )
                }
            }
        }
    }
}

@Composable
private fun MagGuideRow(range: String, label: String, highlight: Boolean) {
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
private fun MagnetometerArcGauge(
    fraction: Float,
    highlightAccent: Boolean,
    showEarthMarker: Boolean,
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
                color = if (step >= 3) accentColor else tickColor,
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

        if (showEarthMarker) {
            val earthFrac = (MAGNETOMETER_EARTH_REF_UT / MAGNETOMETER_GAUGE_MAX_UT).coerceIn(0f, 1f)
            val earthRad = Math.toRadians((startAngle + maxSweep * earthFrac).toDouble())
            val earthR = arcSize.width / 2f
            drawCircle(
                color = surfaceColor,
                radius = 4.dp.toPx(),
                center = Offset(
                    center.x + (earthR * cos(earthRad)).toFloat(),
                    center.y + (earthR * sin(earthRad)).toFloat()
                )
            )
        }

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
private fun MagneticTrendChart(
    samplesUt: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val gridColor = palette.divider
    val refColor = palette.textSecondary.copy(alpha = 0.55f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        // Dashed Earth field reference line (~50 µT on 0–200 µT scale)
        val earthY = h * (1f - (MAGNETOMETER_EARTH_REF_UT / MAGNETOMETER_GAUGE_MAX_UT))
        drawLine(
            color = refColor,
            start = Offset(0f, earthY),
            end = Offset(w, earthY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )
        drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())

        if (samplesUt.size < 2) return@Canvas

        val linePath = Path()
        val stepX = w / (samplesUt.size - 1).coerceAtLeast(1)
        samplesUt.forEachIndexed { idx, ut ->
            val x = idx * stepX
            val frac = magnetometerGaugeFraction(ut)
            val y = h * (1f - frac)
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
        )
    }
}
