package com.example.aerokit.ui.screens

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.VibrationZone
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

val GaugeLowColor = Color(0xFF22C55E)
val GaugeMediumColor = Color(0xFFF59E0B)
val GaugeHighColor = Color(0xFFFF453A)

fun zoneAccentColor(zone: VibrationZone): Color = when (zone) {
    VibrationZone.LOW -> GaugeLowColor
    VibrationZone.MEDIUM -> GaugeMediumColor
    VibrationZone.HIGH -> GaugeHighColor
}

@Composable
fun VibrationInstrumentGauge(
    currentAccelMs2: Float,
    normalizedLevel: Float,
    peakNormalizedLevel: Float,
    scaleMaxMs2: Float,
    zone: VibrationZone,
    gravityCompensated: Boolean,
    isMeasuring: Boolean,
    modifier: Modifier = Modifier
) {
    val darkTheme = LocalAeroDarkTheme.current
    val reducedMotion = LocalAeroReducedMotion.current
    val textMeasurer = rememberTextMeasurer()

    val clampedTarget = normalizedLevel.coerceIn(0f, 1f)
    val animatedLevel by animateFloatAsState(
        targetValue = clampedTarget,
        animationSpec = if (reducedMotion) snap() else spring(
            dampingRatio = 0.75f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "gauge_needle_level"
    )
    val animatedPeak by animateFloatAsState(
        targetValue = peakNormalizedLevel.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 160),
        label = "gauge_peak_level"
    )

    val zoneColor by animateColorAsState(
        targetValue = zoneAccentColor(zone),
        animationSpec = if (reducedMotion) snap() else tween(220),
        label = "gauge_zone_color"
    )

    // Matte industrial monochrome instrument housing
    val dialSurfaceColor = if (darkTheme) Color(0xFF141414) else Color(0xFF181818)
    val bezelOuterColor = if (darkTheme) Color(0xFF333333) else Color(0xFF2B2B2B)
    val bezelInnerColor = if (darkTheme) Color(0xFF1F1F1F) else Color(0xFF1C1C1C)

    val scaleLabelStyle = remember {
        TextStyle(
            fontSize = 10.sp,
            fontFamily = AeroMonoFontFamily,
            fontWeight = FontWeight.SemiBold,
            color = Color(0xFF999999),
            fontFeatureSettings = "tnum"
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 330.dp)
            .aspectRatio(1.04f)
            .testTag("vibration_analog_gauge"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val diameter = min(size.width, size.height)
            val center = Offset(size.width / 2f, size.height * 0.52f)
            val outerRadius = diameter * 0.46f
            val dialRadius = outerRadius * 0.94f
            val arcRadius = dialRadius * 0.80f
            val arcStroke = dialRadius * 0.08f

            // Flat industrial outer ring
            drawCircle(
                color = bezelInnerColor,
                radius = outerRadius,
                center = center
            )
            drawCircle(
                color = bezelOuterColor,
                radius = outerRadius,
                center = center,
                style = Stroke(width = 2.dp.toPx())
            )

            // Matte dial face
            drawCircle(
                color = dialSurfaceColor,
                radius = dialRadius,
                center = center
            )

            // Precision hairline inner ring
            drawCircle(
                color = Color(0xFF333333),
                radius = dialRadius - 1.5f,
                center = center,
                style = Stroke(width = 1.dp.toPx())
            )

            val startAngle = 150f
            val totalSweep = 240f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)

            // Zone tracks (Green: 0-33%, Amber: 33-67%, Red: 67-100%)
            val zoneStops = listOf(
                Triple(0f, 0.33f, GaugeLowColor),
                Triple(0.33f, 0.67f, GaugeMediumColor),
                Triple(0.67f, 1.0f, GaugeHighColor)
            )

            zoneStops.forEach { (fromFrac, toFrac, color) ->
                val zStart = startAngle + totalSweep * fromFrac
                val zSweep = totalSweep * (toFrac - fromFrac)
                drawArc(
                    color = color.copy(alpha = 0.20f),
                    startAngle = zStart,
                    sweepAngle = zSweep,
                    useCenter = false,
                    topLeft = arcTopLeft,
                    size = arcSize,
                    style = Stroke(width = arcStroke, cap = StrokeCap.Butt)
                )

                val activeTo = animatedLevel.coerceIn(fromFrac, toFrac)
                if (activeTo > fromFrac) {
                    val activeSweep = totalSweep * (activeTo - fromFrac)
                    drawArc(
                        color = color.copy(alpha = 0.92f),
                        startAngle = zStart,
                        sweepAngle = activeSweep,
                        useCenter = false,
                        topLeft = arcTopLeft,
                        size = arcSize,
                        style = Stroke(width = arcStroke, cap = StrokeCap.Butt)
                    )
                }
            }

            // Major & minor graduation ticks
            val totalTicks = 48
            val majorStep = 8
            for (i in 0..totalTicks) {
                val frac = i / totalTicks.toFloat()
                val angleDeg = startAngle + totalSweep * frac
                val angleRad = angleDeg * (PI / 180.0)
                val isMajor = i % majorStep == 0

                val tickOuter = arcRadius - arcStroke * 0.65f
                val tickInner = if (isMajor) tickOuter - dialRadius * 0.085f else tickOuter - dialRadius * 0.045f
                val tickColor = when {
                    frac >= 0.67f -> GaugeHighColor.copy(alpha = if (isMajor) 0.9f else 0.45f)
                    frac >= 0.33f -> GaugeMediumColor.copy(alpha = if (isMajor) 0.9f else 0.45f)
                    else -> Color.White.copy(alpha = if (isMajor) 0.82f else 0.32f)
                }

                val p1 = Offset(
                    center.x + (tickInner * cos(angleRad)).toFloat(),
                    center.y + (tickInner * sin(angleRad)).toFloat()
                )
                val p2 = Offset(
                    center.x + (tickOuter * cos(angleRad)).toFloat(),
                    center.y + (tickOuter * sin(angleRad)).toFloat()
                )
                drawLine(
                    color = tickColor,
                    start = p1,
                    end = p2,
                    strokeWidth = if (isMajor) 2.2f else 1.2f,
                    cap = StrokeCap.Butt
                )

                if (isMajor) {
                    val scaleVal = scaleMaxMs2 * frac
                    val label = if (scaleVal % 1f < 0.05f) {
                        scaleVal.toInt().toString()
                    } else {
                        String.format(Locale.US, "%.1f", scaleVal)
                    }
                    val layout = textMeasurer.measure(label, style = scaleLabelStyle)
                    val labelRadius = tickInner - dialRadius * 0.11f
                    val lx = center.x + (labelRadius * cos(angleRad)).toFloat() - layout.size.width / 2f
                    val ly = center.y + (labelRadius * sin(angleRad)).toFloat() - layout.size.height / 2f
                    drawText(layout, topLeft = Offset(lx, ly))
                }
            }

            // Peak Hold triangular indicator
            if (animatedPeak > 0.004f) {
                val peakAngleDeg = startAngle + totalSweep * animatedPeak
                val peakRad = peakAngleDeg * (PI / 180.0)
                val tipR = arcRadius + arcStroke * 0.56f
                val baseR = arcRadius + arcStroke * 0.98f
                val sideAngle = 0.048

                val tip = Offset(
                    center.x + (tipR * cos(peakRad)).toFloat(),
                    center.y + (tipR * sin(peakRad)).toFloat()
                )
                val left = Offset(
                    center.x + (baseR * cos(peakRad - sideAngle)).toFloat(),
                    center.y + (baseR * sin(peakRad - sideAngle)).toFloat()
                )
                val right = Offset(
                    center.x + (baseR * cos(peakRad + sideAngle)).toFloat(),
                    center.y + (baseR * sin(peakRad + sideAngle)).toFloat()
                )
                val peakPath = Path().apply {
                    moveTo(tip.x, tip.y)
                    lineTo(left.x, left.y)
                    lineTo(right.x, right.y)
                    close()
                }
                val peakColor = when {
                    animatedPeak >= 0.67f -> GaugeHighColor
                    animatedPeak >= 0.33f -> GaugeMediumColor
                    else -> Color.White
                }
                drawPath(path = peakPath, color = peakColor)
            }

            // Industrial Instrument Needle
            val needleAngleDeg = startAngle + totalSweep * animatedLevel
            val needleRad = needleAngleDeg * (PI / 180.0)
            val perpRad = needleRad + PI / 2.0

            val needleLen = arcRadius - arcStroke * 0.55f
            val tailLen = dialRadius * 0.17f
            val baseHalfWidth = dialRadius * 0.025f

            val tip = Offset(
                center.x + (needleLen * cos(needleRad)).toFloat(),
                center.y + (needleLen * sin(needleRad)).toFloat()
            )
            val tail = Offset(
                center.x - (tailLen * cos(needleRad)).toFloat(),
                center.y - (tailLen * sin(needleRad)).toFloat()
            )
            val baseLeft = Offset(
                center.x + (baseHalfWidth * cos(perpRad)).toFloat(),
                center.y + (baseHalfWidth * sin(perpRad)).toFloat()
            )
            val baseRight = Offset(
                center.x - (baseHalfWidth * cos(perpRad)).toFloat(),
                center.y - (baseHalfWidth * sin(perpRad)).toFloat()
            )

            val needlePath = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(baseLeft.x, baseLeft.y)
                lineTo(tail.x, tail.y)
                lineTo(baseRight.x, baseRight.y)
                close()
            }
            drawPath(path = needlePath, color = zoneColor)

            // Center machined hub cap
            drawCircle(
                color = Color(0xFF101010),
                radius = dialRadius * 0.095f,
                center = center
            )
            drawCircle(
                color = Color(0xFF555555),
                radius = dialRadius * 0.095f,
                center = center,
                style = Stroke(width = 2f)
            )
            drawCircle(
                color = zoneColor,
                radius = dialRadius * 0.036f,
                center = center
            )
        }

        // Center-bottom digital readout
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = String.format(Locale.US, "%.2f", currentAccelMs2),
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 27.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White,
                modifier = Modifier.testTag("gauge_numeric_readout")
            )
            Text(
                text = if (gravityCompensated) "m/s² · REL. ACCEL" else "m/s² · RAW TOTAL",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 0.6.sp
                ),
                color = Color(0xFF999999)
            )
            Spacer(modifier = Modifier.height(2.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(zoneColor.copy(alpha = 0.16f))
                    .border(
                        width = 1.dp,
                        color = zoneColor.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(8.dp)
                    )
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(if (isMeasuring) zoneColor else Color(0xFF777777))
                    )
                    Text(
                        text = zone.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.5.sp
                        ),
                        color = zoneColor,
                        modifier = Modifier.testTag("gauge_zone_badge")
                    )
                }
            }
        }
    }
}

@Composable
fun MotorPatternTimelineCanvas(
    timings: LongArray,
    amplitudes: IntArray,
    isPlaying: Boolean,
    loopPattern: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    val totalMs = remember(timings) { timings.sum().coerceAtLeast(1L) }
    val playhead = remember { Animatable(0f) }

    LaunchedEffect(isPlaying, loopPattern, timings) {
        if (isPlaying) {
            playhead.snapTo(0f)
            if (loopPattern) {
                playhead.animateTo(
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = totalMs.toInt().coerceIn(120, 8000), easing = LinearEasing),
                        repeatMode = RepeatMode.Restart
                    )
                )
            } else {
                playhead.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = totalMs.toInt().coerceIn(80, 8000), easing = LinearEasing)
                )
            }
        } else {
            playhead.snapTo(0f)
        }
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Color(0xFF141414))
            .border(1.dp, Color(0xFF333333), RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
            .testTag("motor_pattern_timeline")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "PATTERN TIMELINE",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 10.sp
                ),
                color = Color(0xFF999999)
            )
            Text(
                text = "$totalMs ms total",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    fontSize = 10.sp,
                    fontFeatureSettings = "tnum"
                ),
                color = Color.White
            )
        }

        Spacer(modifier = Modifier.height(8.dp))

        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
        ) {
            val w = size.width
            val h = size.height
            val baseLineY = h - 4f

            for (step in 1..3) {
                val y = (h - 8f) * (step / 4f)
                drawLine(
                    color = Color.White.copy(alpha = 0.07f),
                    start = Offset(0f, y),
                    end = Offset(w, y),
                    strokeWidth = 1f
                )
            }
            for (q in 1..3) {
                val x = w * (q / 4f)
                drawLine(
                    color = Color.White.copy(alpha = 0.07f),
                    start = Offset(x, 0f),
                    end = Offset(x, baseLineY),
                    strokeWidth = 1f
                )
            }

            drawLine(
                color = Color(0xFF333333),
                start = Offset(0f, baseLineY),
                end = Offset(w, baseLineY),
                strokeWidth = 1.5f
            )

            val totalF = totalMs.toFloat()
            var cursorX = 0f
            timings.forEachIndexed { index, duration ->
                val segW = ((duration / totalF) * w).coerceAtLeast(2f)
                val amp = amplitudes.getOrElse(index) { if (index % 2 == 1) 200 else 0 }
                val frac = (amp / 255f).coerceIn(0f, 1f)
                if (frac > 0f && duration > 0L) {
                    val barH = ((h - 10f) * frac).coerceAtLeast(6f)
                    val barW = (segW - 2f).coerceAtLeast(2f)
                    val topY = baseLineY - barH
                    drawRoundRect(
                        color = accentColor.copy(alpha = 0.34f),
                        topLeft = Offset(cursorX, topY),
                        size = Size(barW, barH),
                        cornerRadius = CornerRadius(3f, 3f)
                    )
                    drawRoundRect(
                        color = accentColor,
                        topLeft = Offset(cursorX, topY),
                        size = Size(barW, 3.5f.coerceAtMost(barH)),
                        cornerRadius = CornerRadius(2f, 2f)
                    )
                }
                cursorX += segW
            }

            if (isPlaying) {
                val px = (playhead.value * w).coerceIn(0f, w)
                drawLine(
                    color = Color.White,
                    start = Offset(px, 0f),
                    end = Offset(px, baseLineY),
                    strokeWidth = 2.5f,
                    cap = StrokeCap.Round
                )
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "0 ms",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily, fontSize = 9.5.sp),
                color = Color(0xFF777777)
            )
            Text(
                text = "${totalMs / 2} ms",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily, fontSize = 9.5.sp),
                color = Color(0xFF777777)
            )
            Text(
                text = "$totalMs ms",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily, fontSize = 9.5.sp),
                color = Color(0xFF777777)
            )
        }
    }
}
