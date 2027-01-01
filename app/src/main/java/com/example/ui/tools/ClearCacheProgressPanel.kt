package com.example.ui.tools

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cancel
import androidx.compose.material.icons.outlined.CheckCircleOutline
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.cache.CacheClearState
import com.example.cache.CacheClearStatus
import com.example.data.formatBytes
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

// Scoped Clear Cache panel palette matching the requested dark panel + lavender bottom pill design.
private val PanelBackground = Color(0xFF16171A)
private val PanelBorder = Color(0xFF2B2D33)
private val PanelInk = Color(0xFFF4F5F7)
private val PanelMuted = Color(0xFFA0A4AD)
private val PanelTrack = Color(0x28FFFFFF)
private val LavenderPill = Color(0xFFDCD3F7)
private val LavenderPillInk = Color(0xFF1B1629)
private val LavenderAccent = Color(0xFFCBBBF7)
private val PanelStatSurface = Color(0xFF202227)

/**
 * Centered dark cleaning panel with top-edge animated progress bar, centered status &
 * lightning bolt icon, and rounded lavender bottom progress pill driven strictly by
 * real-time [CacheClearState] updates.
 */
@Composable
fun ClearCacheProgressPanel(
    progress: CacheClearState,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val reducedMotion = AeroTheme.reducedMotion

    val isCleaning = progress.status == CacheClearStatus.CLEANING
    val isCompleted = progress.status == CacheClearStatus.COMPLETED
    val isCancelled = progress.status == CacheClearStatus.CANCELLED
    val isError = progress.status == CacheClearStatus.ERROR

    val rawFraction = progress.progressFraction
    val animatedFraction by animateFloatAsState(
        targetValue = rawFraction,
        animationSpec = if (reducedMotion) snap() else tween(420, easing = FastOutSlowInEasing),
        label = "clear_cache_progress_fraction",
    )

    val barColor by animateColorAsState(
        targetValue = when {
            isCompleted && progress.totalEligible > 0 -> c.ok
            isCompleted -> PanelMuted
            isError -> c.accent
            isCancelled -> PanelMuted
            else -> LavenderAccent
        },
        animationSpec = if (reducedMotion) snap() else tween(260),
        label = "clear_cache_bar_color",
    )

    val statusTitle = when {
        isCleaning -> "Cleaning cache..."
        isCompleted -> "Cleaning complete"
        isCancelled -> "Cleaning stopped"
        else -> "Cleaning error"
    }

    val displayTotal = progress.totalEligible.coerceAtLeast(0)
    val currentIndex = if (displayTotal > 0) (progress.processedCount + 1).coerceIn(1, displayTotal) else 0
    val pillText = when {
        isCleaning -> {
            val appName = progress.currentAppName.ifBlank { "Preparing..." }
            "# $currentIndex/$displayTotal $appName"
        }
        isCompleted && displayTotal == 0 -> "# 0/0 · Nothing to clean"
        isCompleted -> "# ${progress.processedCount}/$displayTotal · ${progress.succeededCount} cleared"
        isCancelled -> "# ${progress.processedCount}/$displayTotal · Cancelled"
        else -> progress.statusMessage.ifBlank { "Unable to finish cleaning" }
    }

    val panelShape = RoundedCornerShape(28.dp)

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clip(panelShape)
                .background(PanelBackground)
                .border(1.dp, PanelBorder, panelShape)
                .testTag(if (isCleaning) "clear_cache_progress_panel" else "cache_session_status_banner"),
        ) {
            // Thin animated horizontal progress bar along the top edge of the panel
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .background(PanelTrack),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(animatedFraction)
                        .background(barColor),
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 32.dp),
            ) {
                AnimatedContent(
                    targetState = statusTitle,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                                (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 4 })
                        }
                    },
                    label = "clear_cache_status_title",
                ) { title ->
                    Text(
                        text = title,
                        color = PanelInk,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 20.sp,
                        textAlign = TextAlign.Center,
                    )
                }

                Spacer(Modifier.height(22.dp))

                // Centered icon with subtle pulse while actively cleaning
                val infinite = if (isCleaning && !reducedMotion) {
                    rememberInfiniteTransition(label = "bolt_pulse_transition")
                } else {
                    null
                }
                val iconPulse = infinite?.animateFloat(
                    initialValue = 0.92f,
                    targetValue = 1.08f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "bolt_scale",
                )?.value ?: 1f

                val iconAlpha = infinite?.animateFloat(
                    initialValue = 0.78f,
                    targetValue = 1f,
                    animationSpec = infiniteRepeatable(
                        animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "bolt_alpha",
                )?.value ?: 1f

                val (iconVec, iconTint) = when {
                    isCleaning -> Icons.Rounded.Bolt to LavenderAccent
                    isCompleted -> Icons.Outlined.CheckCircleOutline to c.ok
                    isCancelled -> Icons.Outlined.Cancel to PanelMuted
                    else -> Icons.Outlined.ErrorOutline to c.accent
                }

                Icon(
                    imageVector = iconVec,
                    contentDescription = statusTitle,
                    tint = iconTint,
                    modifier = Modifier
                        .size(54.dp)
                        .graphicsLayer {
                            scaleX = iconPulse
                            scaleY = iconPulse
                            alpha = iconAlpha
                        },
                )

                // Show accurate result summary counters on finished states
                if (!isCleaning) {
                    Spacer(Modifier.height(20.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        PanelMetricChip("CLEARED", progress.succeededCount, c.ok, Modifier.weight(1f))
                        PanelMetricChip("SKIPPED", progress.skippedCount, PanelMuted, Modifier.weight(1f))
                        PanelMetricChip("FAILED", progress.failedCount, c.accent, Modifier.weight(1f))
                    }
                    val measuredFreed = progress.freedBytes
                    if (measuredFreed != null && measuredFreed > 0L) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Space freed (measured): ${formatBytes(measuredFreed)}",
                            color = PanelMuted,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.5.sp,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.testTag("clear_cache_freed_bytes_text"),
                        )
                    } else if (isCompleted && progress.statusMessage.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = progress.statusMessage,
                            color = PanelMuted,
                            fontFamily = AeroSans,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center,
                            lineHeight = 16.sp,
                        )
                    }
                }
            }

            // Rounded lavender bottom progress information pill
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 12.dp, bottom = 12.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .background(LavenderPill)
                    .padding(horizontal = 18.dp, vertical = 15.dp),
            ) {
                AnimatedContent(
                    targetState = pillText,
                    transitionSpec = {
                        if (reducedMotion) {
                            fadeIn(snap()) togetherWith fadeOut(snap())
                        } else {
                            (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 2 }) togetherWith
                                (fadeOut(tween(140)) + slideOutVertically(tween(180)) { -it / 2 })
                        }
                    },
                    label = "clear_cache_pill_text",
                ) { text ->
                    Text(
                        text = text,
                        color = LavenderPillInk,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag("clear_cache_progress_pill"),
                    )
                }
            }
        }
    }
}

@Composable
private fun PanelMetricChip(
    label: String,
    value: Int,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(PanelStatSurface)
            .border(1.dp, PanelBorder, RoundedCornerShape(12.dp))
            .padding(vertical = 8.dp, horizontal = 4.dp),
    ) {
        Text(
            text = "$value",
            color = accent,
            fontFamily = AeroDot,
            fontWeight = FontWeight.Bold,
            fontSize = 17.sp,
        )
        Text(
            text = label,
            color = PanelMuted,
            fontFamily = AeroMono,
            fontSize = 9.sp,
            letterSpacing = 0.5.sp,
        )
    }
}
