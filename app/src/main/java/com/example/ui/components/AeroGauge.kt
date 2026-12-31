package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin

object AeroGaugeDefaults {
    val MaxWidth: Dp = 336.dp
    val StrokeWidth: Dp = 18.dp
    val TrackHaloExtra: Dp = 10.dp
    val SegmentGapWidth: Dp = 6.dp
    val NeedlePivotOuter: Dp = 11.dp
    val NeedlePivotInner: Dp = 5.dp
    const val StartAngle: Float = 180f
    const val TotalSweep: Float = 180f
    const val SegmentCount: Int = 4
}

/**
 * Shared 180-degree segmented semicircular gauge for AeroKit sensor meters.
 * Strictly consumes existing [AeroTheme.colors] tokens and honors [AeroTheme.reducedMotion].
 */
@Composable
fun AeroSemicircularGauge(
    progress: Float,
    segmentColors: List<Color>,
    minLabel: String,
    maxLabel: String,
    modifier: Modifier = Modifier,
    isActive: Boolean = true,
    showNeedle: Boolean = false,
    showProgressArcWithNeedle: Boolean = false,
    accessibilityLabel: String = "Gauge",
    centerContent: (@Composable BoxScope.() -> Unit)? = null,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val clampedProgress = progress.coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = if (isActive) clampedProgress else 0f,
        animationSpec = if (reducedMotion) {
            tween(0)
        } else {
            spring(
                dampingRatio = 0.82f,
                stiffness = Spring.StiffnessLow,
            )
        },
        label = "aero_gauge_progress",
    )

    val resolvedSegments = if (segmentColors.size in 3..4) {
        segmentColors
    } else {
        listOf(c.muted, c.ok, c.warn, c.accent)
    }

    val inactiveAlpha = if (c.isDark) 0.24f else 0.18f
    val needleRefAlpha = if (c.isDark) 0.34f else 0.28f

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = AeroGaugeDefaults.MaxWidth)
            .semantics { contentDescription = accessibilityLabel },
    ) {
        Box(
            contentAlignment = Alignment.BottomCenter,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1.72f),
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val strokePx = AeroGaugeDefaults.StrokeWidth.toPx()
                val haloExtraPx = AeroGaugeDefaults.TrackHaloExtra.toPx()
                val gapPx = AeroGaugeDefaults.SegmentGapWidth.toPx()
                val pivotOuterPx = AeroGaugeDefaults.NeedlePivotOuter.toPx()
                val pivotInnerPx = AeroGaugeDefaults.NeedlePivotInner.toPx()

                val topPadding = (haloExtraPx / 2f) + (strokePx / 2f) + 6.dp.toPx()
                val bottomReserve = if (showNeedle) {
                    maxOf(pivotOuterPx + 6.dp.toPx(), (strokePx / 2f) + 6.dp.toPx())
                } else {
                    (strokePx / 2f) + 6.dp.toPx()
                }
                val sidePadding = (strokePx / 2f) + (haloExtraPx / 2f) + 8.dp.toPx()

                val radiusByWidth = (size.width / 2f) - sidePadding
                val radiusByHeight = size.height - topPadding - bottomReserve
                val radius = minOf(radiusByWidth, radiusByHeight).coerceAtLeast(48f)

                val cx = size.width / 2f
                val cy = size.height - bottomReserve
                val topLeft = Offset(cx - radius, cy - radius)
                val arcSize = Size(radius * 2f, radius * 2f)

                // Subtle recessed background track behind the gauge
                drawArc(
                    color = c.surface2,
                    startAngle = AeroGaugeDefaults.StartAngle,
                    sweepAngle = AeroGaugeDefaults.TotalSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = arcSize,
                    style = Stroke(width = strokePx + haloExtraPx, cap = StrokeCap.Round),
                )

                // Delicate inner reference arc and major ticks
                val innerRadius = radius - (strokePx * 0.92f)
                if (innerRadius > 28f) {
                    drawArc(
                        color = c.divider.copy(alpha = if (c.isDark) 0.7f else 0.9f),
                        startAngle = AeroGaugeDefaults.StartAngle,
                        sweepAngle = AeroGaugeDefaults.TotalSweep,
                        useCenter = false,
                        topLeft = Offset(cx - innerRadius, cy - innerRadius),
                        size = Size(innerRadius * 2f, innerRadius * 2f),
                        style = Stroke(width = 1.dp.toPx(), cap = StrokeCap.Round),
                    )
                    val tickInner = innerRadius - 5.dp.toPx()
                    val tickOuter = innerRadius + 2.dp.toPx()
                    val tickCount = resolvedSegments.size
                    for (i in 0..tickCount) {
                        val deg = AeroGaugeDefaults.StartAngle + (i * (AeroGaugeDefaults.TotalSweep / tickCount))
                        val rad = deg * (PI / 180.0)
                        val sx = cx + (tickInner * cos(rad)).toFloat()
                        val sy = cy + (tickInner * sin(rad)).toFloat()
                        val ex = cx + (tickOuter * cos(rad)).toFloat()
                        val ey = cy + (tickOuter * sin(rad)).toFloat()
                        drawLine(
                            color = c.divider,
                            start = Offset(sx, sy),
                            end = Offset(ex, ey),
                            strokeWidth = 1.5.dp.toPx(),
                            cap = StrokeCap.Round,
                        )
                    }
                }

                // Cap-compensated angles so rounded segment caps maintain crisp, equal gaps
                val halfCapDeg = Math.toDegrees(atan2((strokePx / 2f).toDouble(), radius.toDouble())).toFloat()
                val visualGapDeg = Math.toDegrees(atan2(gapPx.toDouble(), radius.toDouble())).toFloat()
                val segCount = resolvedSegments.size
                val nominalSpan = AeroGaugeDefaults.TotalSweep / segCount
                val insetPerInternalEdge = halfCapDeg + (visualGapDeg / 2f)

                val activeSegmentIdx = (animatedProgress * segCount)
                    .toInt()
                    .coerceIn(0, segCount - 1)
                val fillProgressSegments = !showNeedle || showProgressArcWithNeedle

                for (i in 0 until segCount) {
                    val segStartRaw = AeroGaugeDefaults.StartAngle + i * nominalSpan
                    val segEndRaw = segStartRaw + nominalSpan

                    val startInset = if (i == 0) 0f else insetPerInternalEdge
                    val endInset = if (i == segCount - 1) 0f else insetPerInternalEdge
                    val drawStart = segStartRaw + startInset
                    val drawSweep = (segEndRaw - endInset - drawStart).coerceAtLeast(1f)

                    val segColor = resolvedSegments[i]

                    // 1. Base segment rendering
                    val baseAlpha = when {
                        fillProgressSegments -> inactiveAlpha
                        showNeedle && isActive && i == activeSegmentIdx -> 1f
                        showNeedle && isActive -> needleRefAlpha
                        else -> inactiveAlpha
                    }
                    drawArc(
                        color = segColor.copy(alpha = baseAlpha),
                        startAngle = drawStart,
                        sweepAngle = drawSweep,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )

                    // 2. Dynamic progressive measurement arc illumination
                    if (fillProgressSegments && isActive) {
                        val segMinP = i.toFloat() / segCount
                        val segMaxP = (i + 1).toFloat() / segCount
                        val localFrac = ((animatedProgress - segMinP) / (segMaxP - segMinP)).coerceIn(0f, 1f)
                        if (localFrac > 0.005f) {
                            drawArc(
                                color = segColor,
                                startAngle = drawStart,
                                sweepAngle = (drawSweep * localFrac).coerceAtLeast(0.5f),
                                useCenter = false,
                                topLeft = topLeft,
                                size = arcSize,
                                style = Stroke(width = strokePx, cap = StrokeCap.Round),
                            )
                        }
                    }
                }

                // Indicator knob on arc (Sound Meter active state)
                if (!showNeedle && isActive && animatedProgress > 0.005f) {
                    val markerAngleDeg = AeroGaugeDefaults.StartAngle + animatedProgress * AeroGaugeDefaults.TotalSweep
                    val rad = markerAngleDeg * (PI / 180.0)
                    val mx = cx + (radius * cos(rad)).toFloat()
                    val my = cy + (radius * sin(rad)).toFloat()
                    val markerColor = resolvedSegments[activeSegmentIdx]
                    drawCircle(
                        color = c.surface,
                        radius = (strokePx / 2f) + 1.dp.toPx(),
                        center = Offset(mx, my),
                    )
                    drawCircle(
                        color = markerColor,
                        radius = (strokePx / 2f) - 2.dp.toPx(),
                        center = Offset(mx, my),
                    )
                    drawCircle(
                        color = c.surface,
                        radius = 3.dp.toPx(),
                        center = Offset(mx, my),
                    )
                }

                // Central tapered needle with circular pivot (Light Meter)
                if (showNeedle) {
                    val needleAngleDeg = (animatedProgress * AeroGaugeDefaults.TotalSweep) - 90f
                    val needleLength = (radius - strokePx * 0.85f).coerceAtLeast(36f)
                    val tailLength = 10.dp.toPx()
                    val halfBaseWidth = 4.2.dp.toPx()
                    val needleColor = if (isActive) c.ink else c.muted.copy(alpha = 0.65f)
                    val activeAccent = if (isActive) resolvedSegments[activeSegmentIdx] else c.muted

                    rotate(degrees = needleAngleDeg, pivot = Offset(cx, cy)) {
                        val needlePath = Path().apply {
                            moveTo(cx, cy - needleLength)
                            lineTo(cx + halfBaseWidth, cy)
                            lineTo(cx + halfBaseWidth * 0.55f, cy + tailLength)
                            lineTo(cx - halfBaseWidth * 0.55f, cy + tailLength)
                            lineTo(cx - halfBaseWidth, cy)
                            close()
                        }
                        drawPath(path = needlePath, color = needleColor)
                    }

                    // Circular pivot hub
                    drawCircle(
                        color = c.surface,
                        radius = pivotOuterPx + 2.dp.toPx(),
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = needleColor,
                        radius = pivotOuterPx,
                        center = Offset(cx, cy),
                    )
                    drawCircle(
                        color = activeAccent,
                        radius = pivotInnerPx,
                        center = Offset(cx, cy),
                    )
                }
            }

            if (centerContent != null) {
                Box(
                    contentAlignment = Alignment.BottomCenter,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 48.dp, vertical = 6.dp),
                    content = centerContent,
                )
            }
        }

        // Scale endpoints cleanly aligned under the arc ends
        Row(
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = minLabel,
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = maxLabel,
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

/**
 * Shared prominent numeric readout + unit label matching across Sound Meter and Light Meter.
 */
@Composable
fun AeroMeterReadout(
    valueText: String,
    unitText: String,
    valueColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier,
    ) {
        Text(
            text = valueText,
            color = valueColor,
            fontFamily = AeroDot,
            fontWeight = FontWeight.Bold,
            fontSize = 54.sp,
            lineHeight = 56.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
            style = androidx.compose.ui.text.TextStyle(fontFeatureSettings = "tnum"),
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = unitText,
            color = c.muted,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 12.sp,
            letterSpacing = 1.4.sp,
            maxLines = 1,
            textAlign = TextAlign.Center,
        )
    }
}

/**
 * Shared rounded status/condition pill displayed underneath the meter reading.
 */
@Composable
fun AeroMeterConditionBadge(
    label: String,
    dotColor: Color,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val animatedDot by animateColorAsState(
        targetValue = dotColor,
        animationSpec = if (reducedMotion) tween(0) else tween(220),
        label = "meter_badge_dot",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center,
        modifier = modifier
            .clip(RoundedCornerShape(50))
            .background(c.surface2)
            .border(1.dp, c.divider, RoundedCornerShape(50))
            .padding(horizontal = 14.dp, vertical = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(7.dp)
                .clip(CircleShape)
                .background(animatedDot),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = label.uppercase(),
            color = c.ink,
            fontFamily = AeroMono,
            fontWeight = FontWeight.SemiBold,
            fontSize = 10.5.sp,
            letterSpacing = 0.9.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/**
 * Single row inside a rounded meter reference card.
 */
@Composable
fun AeroReferenceRow(
    dotColor: Color,
    label: String,
    range: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion
    val bg by animateColorAsState(
        targetValue = if (highlighted) c.surface2 else Color.Transparent,
        animationSpec = if (reducedMotion) tween(0) else tween(200),
        label = "ref_row_bg",
    )
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 7.dp),
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(dotColor.copy(alpha = if (highlighted) 1f else 0.45f)),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = label,
            color = if (highlighted) c.ink else c.muted,
            fontFamily = AeroSans,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 13.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        Text(
            text = range,
            color = if (highlighted) c.ink else c.muted,
            fontFamily = AeroMono,
            fontWeight = if (highlighted) FontWeight.SemiBold else FontWeight.Normal,
            fontSize = 11.sp,
            maxLines = 1,
        )
    }
}

/**
 * Clean bullet instruction row used inside meter information cards.
 */
@Composable
fun AeroGuideRow(
    text: String,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Row(
        verticalAlignment = Alignment.Top,
        modifier = modifier.fillMaxWidth(),
    ) {
        Box(
            modifier = Modifier
                .padding(top = 6.dp)
                .size(5.dp)
                .clip(CircleShape)
                .background(c.muted),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = text,
            color = c.muted,
            fontFamily = AeroSans,
            fontSize = 12.5.sp,
            lineHeight = 17.5.sp,
            modifier = Modifier.weight(1f),
        )
    }
}
