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
import com.example.aerokit.ui.components.AeroSlider
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.util.Locale
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.log2
import kotlin.math.roundToInt
import kotlin.math.sin

data class IlluminanceClassification(
    val label: String,
    val recommendation: String,
    val color: Color
)

private val LUX_NIGHT = Color(0xFF4F46E5)
private val LUX_DIM = Color(0xFF2563EB)
private val LUX_COZY = Color(0xFF0E7490)
private val LUX_OFFICE = Color(0xFF15803D)
private val LUX_BRIGHT = Color(0xFFD97706)
private val LUX_DAYLIGHT = Color(0xFFE53935)

fun luxToFootCandles(lux: Float): Float = (lux * 0.092903f).coerceAtLeast(0f)

fun luxToEv100(lux: Float): Float {
    if (lux <= 0f) return -4f
    return log2((lux / 2.5f).coerceAtLeast(0.0625f))
}

fun luxGaugeFraction(lux: Float): Float {
    if (lux <= 0f) return 0f
    return (log10(lux.coerceAtLeast(1f)) / 5f).coerceIn(0f, 1f)
}

fun formatLuxValue(lux: Float): String {
    val safe = lux.coerceAtLeast(0f)
    return when {
        safe < 10f -> String.format(Locale.US, "%.1f", safe)
        safe < 1000f -> String.format(Locale.US, "%.0f", safe)
        else -> String.format(Locale.US, "%,d", safe.roundToInt())
    }
}

fun classifyIlluminance(lux: Float): IlluminanceClassification = when {
    lux < 10f -> IlluminanceClassification("Dark / Night", "Nighttime or dim hallway", LUX_NIGHT)
    lux < 50f -> IlluminanceClassification("Dim Lighting", "Mood lighting or corridor", LUX_DIM)
    lux < 200f -> IlluminanceClassification("Living Space", "Comfortable indoor ambient light", LUX_COZY)
    lux < 500f -> IlluminanceClassification("Office / Reading", "Recommended desk & reading light", LUX_OFFICE)
    lux < 2_000f -> IlluminanceClassification("Bright Studio", "Detailed work or bright overcast window", LUX_BRIGHT)
    else -> IlluminanceClassification("Daylight / Sun", "Outdoor daylight or direct sun", LUX_DAYLIGHT)
}

@Composable
fun LightMeterScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val palette = AeroThemeTokens.palette

    var sensorAvailable by remember { mutableStateOf(true) }
    var sensorName by remember { mutableStateOf("Ambient Light Sensor") }
    var sensorMaxRange by remember { mutableFloatStateOf(0f) }

    var isHeld by rememberSaveable { mutableStateOf(false) }
    var calibrationFactor by rememberSaveable { mutableFloatStateOf(1.0f) }

    var rawLux by remember { mutableFloatStateOf(0f) }
    var hasReading by remember { mutableStateOf(false) }
    var rawMinLux by remember { mutableStateOf<Float?>(null) }
    var rawMaxLux by remember { mutableStateOf<Float?>(null) }
    var rawSumLux by remember { mutableDoubleStateOf(0.0) }
    var sampleCount by remember { mutableIntStateOf(0) }
    var rawHistory by remember { mutableStateOf<List<Float>>(emptyList()) }

    val latestHeld by rememberUpdatedState(isHeld)

    DisposableEffect(context, lifecycleOwner) {
        val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        val lightSensor = sensorManager?.getDefaultSensor(Sensor.TYPE_LIGHT)

        if (sensorManager == null || lightSensor == null) {
            sensorAvailable = false
            return@DisposableEffect onDispose {}
        }

        sensorAvailable = true
        sensorName = lightSensor.name.ifBlank { "Ambient Light Sensor" }
        sensorMaxRange = lightSensor.maximumRange

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                if (latestHeld) return
                val reading = event.values.firstOrNull()?.coerceAtLeast(0f) ?: return
                rawLux = reading
                hasReading = true
                rawMinLux = minOf(rawMinLux ?: reading, reading)
                rawMaxLux = maxOf(rawMaxLux ?: reading, reading)
                rawSumLux += reading.toDouble()
                sampleCount += 1
                rawHistory = (rawHistory + reading).takeLast(60)
            }

            override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
        }

        fun register() {
            sensorManager.registerListener(listener, lightSensor, SensorManager.SENSOR_DELAY_UI)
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

    val currentLux = (rawLux * calibrationFactor).coerceAtLeast(0f)
    val minLux = rawMinLux?.let { it * calibrationFactor }
    val maxLux = rawMaxLux?.let { it * calibrationFactor }
    val avgLux = if (sampleCount > 0) ((rawSumLux / sampleCount).toFloat() * calibrationFactor) else null

    val classification = classifyIlluminance(currentLux)
    val isHighSunlight = currentLux >= 2_000f
    val animatedFraction by animateFloatAsState(
        targetValue = if (hasReading) luxGaugeFraction(currentLux) else 0f,
        animationSpec = tween(durationMillis = 160),
        label = "lux_gauge"
    )

    fun resetSessionStats() {
        rawMinLux = if (hasReading) rawLux else null
        rawMaxLux = if (hasReading) rawLux else null
        rawSumLux = if (hasReading) rawLux.toDouble() else 0.0
        sampleCount = if (hasReading) 1 else 0
        rawHistory = if (hasReading) listOf(rawLux) else emptyList()
    }

    ToolScreenScaffold(
        title = "Light Meter",
        subtitle = "Real-time ambient illuminance in lux",
        tool = AeroTool.LIGHT_METER,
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
                            text = "Light Sensor Unavailable",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = palette.accent
                        )
                        Text(
                            text = "This device does not expose an Android hardware ambient light sensor (Sensor.TYPE_LIGHT).",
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
                    borderColor = if (isHighSunlight) palette.accent else palette.divider,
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
                                text = "ILLUMINANCE",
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
                                    .border(1.dp, if (isHeld) palette.accent else palette.divider, RoundedCornerShape(8.dp))
                                    .padding(horizontal = 10.dp, vertical = 4.dp)
                            ) {
                                Text(
                                    text = if (isHeld) "HELD" else classification.label.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isHeld || isHighSunlight) palette.accent else palette.textPrimary
                                )
                            }
                        }

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(210.dp)
                        ) {
                            LuxLogArcGauge(
                                fraction = animatedFraction,
                                highlightAccent = isHighSunlight,
                                modifier = Modifier.size(210.dp)
                            )
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    text = if (hasReading) formatLuxValue(currentLux) else "—",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontFamily = AeroMonoFontFamily,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isHighSunlight) palette.accent else palette.textPrimary,
                                    modifier = Modifier.testTag("light_meter_lux_readout")
                                )
                                Text(
                                    text = "lx (lumens/m²)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
                            }
                        }

                        Text(
                            text = if (hasReading) classification.recommendation else "Waiting for light sensor update...",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.textSecondary
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AeroPrimaryButton(
                                onClick = { isHeld = !isHeld },
                                useAccent = isHeld,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("light_meter_hold_button")
                            ) {
                                Text(if (isHeld) "Resume" else "Hold Reading")
                            }
                            AeroSecondaryButton(
                                onClick = { resetSessionStats() },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("light_meter_reset_button")
                            ) {
                                Text("Reset Stats")
                            }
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
                        label = "Foot-Candles",
                        value = if (hasReading) String.format(Locale.US, "%.1f fc", luxToFootCandles(currentLux)) else "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "EV (ISO 100)",
                        value = if (hasReading) String.format(Locale.US, "%.1f EV", luxToEv100(currentLux)) else "—",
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
                        label = "Min",
                        value = minLux?.let { "${formatLuxValue(it)} lx" } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Avg",
                        value = avgLux?.let { "${formatLuxValue(it)} lx" } ?: "—",
                        modifier = Modifier.weight(1f)
                    )
                    AeroStatBox(
                        label = "Peak",
                        value = maxLux?.let { "${formatLuxValue(it)} lx" } ?: "—",
                        highlightAccent = (maxLux ?: 0f) >= 2_000f,
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            item {
                val scaledHistory = remember(rawHistory, calibrationFactor) {
                    rawHistory.map { luxGaugeFraction(it * calibrationFactor) }
                }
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
                                text = "ILLUMINANCE TREND (LOG)",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.textSecondary
                            )
                            Text(
                                text = if (sensorMaxRange > 0f) "MAX ${formatLuxValue(sensorMaxRange)} lx" else sensorName,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        LuxTrendChart(
                            normalizedSamples = scaledHistory,
                            lineColor = if (isHighSunlight) palette.accent else palette.textPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(104.dp)
                        )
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
                            text = "SENSOR CALIBRATION",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            ),
                            color = palette.textSecondary
                        )
                        Text(
                            text = String.format(Locale.US, "%.2fx", calibrationFactor),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = palette.textPrimary
                        )
                    }
                    AeroSlider(
                        value = calibrationFactor,
                        onValueChange = { raw ->
                            calibrationFactor = (raw * 20f).roundToInt() / 20f
                        },
                        valueRange = 0.5f..2.0f,
                        useAccent = calibrationFactor != 1.0f,
                        modifier = Modifier.testTag("light_meter_calibration_slider")
                    )
                    if (calibrationFactor != 1.0f) {
                        TextButton(
                            onClick = { calibrationFactor = 1.0f },
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Reset 1.00x", color = palette.accent)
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
                        text = "LUX REFERENCE GUIDE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    LuxGuideRow("10 – 50 lx", "Evening room / hallway", isHighlight = false)
                    AeroDivider()
                    LuxGuideRow("150 – 250 lx", "Home living & kitchen", isHighlight = false)
                    AeroDivider()
                    LuxGuideRow("300 – 500 lx", "Office desk & reading", isHighlight = false)
                    AeroDivider()
                    LuxGuideRow("1,000 lx", "Overcast outdoor / studio", isHighlight = false)
                    AeroDivider()
                    LuxGuideRow("10,000+ lx", "Direct sunlight", isHighlight = true)
                }
            }
        }
    }
}

@Composable
private fun LuxGuideRow(range: String, label: String, isHighlight: Boolean) {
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
            color = if (isHighlight) palette.accent else palette.textPrimary
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = palette.textSecondary
        )
    }
}

@Composable
private fun LuxLogArcGauge(
    fraction: Float,
    highlightAccent: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val trackColor = palette.divider
    val tickColor = palette.textSecondary.copy(alpha = 0.65f)
    val sweepColor = if (highlightAccent) palette.accent else palette.textPrimary
    val tipDotColor = palette.accent
    val surfaceColor = palette.surface

    Canvas(modifier = modifier) {
        val strokeWidth = 14.dp.toPx()
        val inset = strokeWidth / 2f + 10.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)
        val center = Offset(size.width / 2f, size.height / 2f)

        val startAngle = 140f
        val maxSweep = 260f

        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = maxSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        if (fraction > 0.005f) {
            drawArc(
                color = sweepColor,
                startAngle = startAngle,
                sweepAngle = maxSweep * fraction.coerceIn(0f, 1f),
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
        }

        val outerR = arcSize.width / 2f - strokeWidth * 0.85f
        val innerR = outerR - 8.dp.toPx()
        for (decade in 0..5) {
            val angleDeg = startAngle + (decade / 5f) * maxSweep
            val rad = Math.toRadians(angleDeg.toDouble())
            drawLine(
                color = if (decade == 5) tipDotColor else tickColor,
                start = Offset(center.x + (innerR * cos(rad)).toFloat(), center.y + (innerR * sin(rad)).toFloat()),
                end = Offset(center.x + (outerR * cos(rad)).toFloat(), center.y + (outerR * sin(rad)).toFloat()),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Butt
            )
        }

        val tipRad = Math.toRadians((startAngle + maxSweep * fraction.coerceIn(0f, 1f)).toDouble())
        val tipR = arcSize.width / 2f
        val tip = Offset(center.x + (tipR * cos(tipRad)).toFloat(), center.y + (tipR * sin(tipRad)).toFloat())
        drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = tip)
        drawCircle(color = tipDotColor, radius = 3.5.dp.toPx(), center = tip)
    }
}

@Composable
private fun LuxTrendChart(
    normalizedSamples: List<Float>,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val gridColor = palette.divider
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        drawLine(gridColor, Offset(0f, h * 0.5f), Offset(w, h * 0.5f), strokeWidth = 1.dp.toPx())
        if (normalizedSamples.size < 2) return@Canvas

        val linePath = Path()
        val stepX = w / (normalizedSamples.size - 1).coerceAtLeast(1)

        normalizedSamples.forEachIndexed { idx, frac ->
            val x = idx * stepX
            val y = h * (1f - frac.coerceIn(0f, 1f))
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
        )
    }
}
