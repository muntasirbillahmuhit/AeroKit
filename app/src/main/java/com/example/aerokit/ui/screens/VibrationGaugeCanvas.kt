package com.example.aerokit.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun VibrationArcGauge(
    fraction: Float,
    isHighVibration: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val trackColor = palette.divider
    val tickColor = palette.textSecondary.copy(alpha = 0.65f)
    val sweepColor = if (isHighVibration) palette.accent else palette.textPrimary
    val dangerColor = palette.accent
    val surfaceColor = palette.surface

    Canvas(modifier = modifier) {
        val strokeWidth = 14.dp.toPx()
        val inset = strokeWidth / 2f + 10.dp.toPx()
        val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
        val topLeft = Offset(inset, inset)

        val startAngle = 140f
        val maxSweep = 260f
        val clampedFraction = fraction.coerceIn(0f, 1f)

        drawArc(
            color = trackColor,
            startAngle = startAngle,
            sweepAngle = maxSweep,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )

        if (clampedFraction > 0.005f) {
            drawArc(
                color = sweepColor,
                startAngle = startAngle,
                sweepAngle = maxSweep * clampedFraction,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
            )
        }

        val center = Offset(size.width / 2f, size.height / 2f)
        val outerR = arcSize.width / 2f - strokeWidth * 0.85f
        val innerR = outerR - 8.dp.toPx()
        val totalTicks = 6
        for (i in 0..totalTicks) {
            val tickFrac = i / totalTicks.toFloat()
            val angleDeg = startAngle + tickFrac * maxSweep
            val rad = Math.toRadians(angleDeg.toDouble())
            drawLine(
                color = if (tickFrac >= 0.66f) dangerColor else tickColor,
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

        val tipRad = Math.toRadians((startAngle + maxSweep * clampedFraction).toDouble())
        val tipRadius = arcSize.width / 2f
        val tipCenter = Offset(
            center.x + (tipRadius * cos(tipRad)).toFloat(),
            center.y + (tipRadius * sin(tipRad)).toFloat()
        )
        drawCircle(color = surfaceColor, radius = 5.dp.toPx(), center = tipCenter)
        drawCircle(color = dangerColor, radius = 3.5.dp.toPx(), center = tipCenter)
    }
}

@Composable
fun VibrationTimelineChart(
    samples: List<Float>,
    scaleMaxMs2: Float,
    lineColor: Color,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val gridColor = palette.divider
    val dangerColor = palette.accent
    val safeScale = scaleMaxMs2.coerceAtLeast(1f)

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height

        val warnY = h * (1f - 0.67f)
        drawLine(
            color = dangerColor.copy(alpha = 0.7f),
            start = Offset(0f, warnY),
            end = Offset(w, warnY),
            strokeWidth = 1.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f)
        )

        val midY = h * (1f - 0.33f)
        drawLine(
            color = gridColor,
            start = Offset(0f, midY),
            end = Offset(w, midY),
            strokeWidth = 1.dp.toPx()
        )

        if (samples.size < 2) return@Canvas

        val linePath = Path()
        val stepX = w / (samples.size - 1).coerceAtLeast(1)

        samples.forEachIndexed { idx, accel ->
            val x = idx * stepX
            val y = h * (1f - (accel / safeScale).coerceIn(0f, 1f))
            if (idx == 0) linePath.moveTo(x, y) else linePath.lineTo(x, y)
        }

        drawPath(
            path = linePath,
            color = lineColor,
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Butt)
        )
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
