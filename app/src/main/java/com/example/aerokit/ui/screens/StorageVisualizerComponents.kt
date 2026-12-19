package com.example.aerokit.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.device.AnalyzedFileItem
import com.example.aerokit.device.AnalyzedFileType
import com.example.aerokit.device.StorageOverview
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

internal data class StorageCategoryBucket(
    val type: AnalyzedFileType,
    val count: Int,
    val bytes: Long,
    val share: Float
)

internal fun computeCategoryBuckets(files: List<AnalyzedFileItem>): List<StorageCategoryBucket> {
    val totalBytes = files.sumOf { it.sizeBytes }.coerceAtLeast(1L)
    val ordered = listOf(
        AnalyzedFileType.MEDIA,
        AnalyzedFileType.IMAGE,
        AnalyzedFileType.DOCUMENT,
        AnalyzedFileType.ARCHIVE,
        AnalyzedFileType.OTHER
    )
    return ordered.map { type ->
        val matching = files.filter { it.fileType == type }
        val bytes = matching.sumOf { it.sizeBytes }
        StorageCategoryBucket(
            type = type,
            count = matching.size,
            bytes = bytes,
            share = if (files.isEmpty()) 0f else (bytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
        )
    }
}

@Composable
internal fun categorySwatchColor(type: AnalyzedFileType): Color {
    val palette = AeroThemeTokens.palette
    return when (type) {
        AnalyzedFileType.MEDIA -> palette.accent
        AnalyzedFileType.IMAGE -> palette.textPrimary
        AnalyzedFileType.DOCUMENT -> palette.textPrimary.copy(alpha = 0.65f)
        AnalyzedFileType.ARCHIVE -> palette.textSecondary
        AnalyzedFileType.OTHER -> palette.textSecondary.copy(alpha = 0.45f)
        AnalyzedFileType.ALL -> palette.textPrimary
    }
}

/**
 * Nothing OS asymmetric capacity hero card with a 48-tick radial dot-matrix gauge,
 * live tabular telemetry column, and proportional segmented volume bar.
 */
@Composable
internal fun StorageCapacityHeroCard(
    overview: StorageOverview?,
    appAccessibleBytes: Long,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val reducedMotion = LocalAeroReducedMotion.current
    val targetFraction = overview?.usageFraction ?: 0f
    val animatedFraction by animateFloatAsState(
        targetValue = targetFraction.coerceIn(0f, 1f),
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 520),
        label = "storage_radial_progress"
    )

    val usagePercent = overview?.usagePercent ?: 0
    val isHighPressure = usagePercent >= 85
    val pressureLabel = when {
        overview == null -> if (isLoading) "SCANNING" else "UNAVAILABLE"
        usagePercent >= 92 -> "CRITICAL"
        usagePercent >= 85 -> "HIGH USAGE"
        usagePercent >= 65 -> "MODERATE"
        else -> "OPTIMAL"
    }
    val pressureColor = if (isHighPressure) palette.accent else palette.textPrimary

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_overview_card"),
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(if (isHighPressure) palette.accent else palette.textPrimary)
                    )
                    Text(
                        text = "INTERNAL VOLUME",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = palette.textSecondary
                    )
                }

                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (isHighPressure) palette.accent.copy(alpha = 0.12f)
                            else palette.surfaceSecondary
                        )
                        .border(
                            1.dp,
                            if (isHighPressure) palette.accent else palette.divider,
                            RoundedCornerShape(999.dp)
                        )
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = pressureLabel,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = pressureColor
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Radial 48-tick Nothing-style gauge
                Box(
                    modifier = Modifier.size(138.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val activeColor = if (isHighPressure) palette.accent else palette.textPrimary
                    val trackColor = palette.divider
                    Canvas(modifier = Modifier.size(138.dp)) {
                        val totalTicks = 48
                        val filledTicks = (animatedFraction * totalTicks).roundToInt().coerceIn(0, totalTicks)
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val outerR = size.minDimension / 2f - 4.dp.toPx()
                        val innerR = outerR - 11.dp.toPx()
                        val strokePx = 2.6.dp.toPx()

                        for (i in 0 until totalTicks) {
                            val angleDeg = -90f + (i * (360f / totalTicks))
                            val rad = Math.toRadians(angleDeg.toDouble())
                            val start = Offset(
                                center.x + (innerR * cos(rad)).toFloat(),
                                center.y + (innerR * sin(rad)).toFloat()
                            )
                            val end = Offset(
                                center.x + (outerR * cos(rad)).toFloat(),
                                center.y + (outerR * sin(rad)).toFloat()
                            )
                            val isMajor = i % 12 == 0
                            drawLine(
                                color = if (i < filledTicks) activeColor else trackColor,
                                start = start,
                                end = end,
                                strokeWidth = if (isMajor) strokePx * 1.25f else strokePx,
                                cap = StrokeCap.Round
                            )
                        }
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        if (isLoading && overview == null) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(26.dp),
                                strokeWidth = 2.5.dp,
                                color = palette.accent
                            )
                        } else {
                            Row(verticalAlignment = Alignment.Bottom) {
                                Text(
                                    text = overview?.usagePercent?.toString() ?: "--",
                                    style = MaterialTheme.typography.headlineLarge.copy(
                                        fontFamily = AeroDotMatrixFontFamily,
                                        fontSize = 36.sp,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = palette.textPrimary,
                                    modifier = Modifier.testTag("storage_usage_percent")
                                )
                                Text(
                                    text = "%",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = if (isHighPressure) palette.accent else palette.textSecondary,
                                    modifier = Modifier.padding(bottom = 5.dp, start = 2.dp)
                                )
                            }
                            Text(
                                text = "USED",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 1.4.sp
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }
                }

                // Vertical telemetry readout column
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VolumeStatLine(
                        label = "FREE SPACE",
                        value = overview?.let { StorageRepository.formatBytes(it.availableBytes) } ?: "--",
                        highlight = true
                    )
                    AeroDivider()
                    VolumeStatLine(
                        label = "USED SPACE",
                        value = overview?.let { StorageRepository.formatBytes(it.usedBytes) } ?: "--",
                        highlight = false
                    )
                    AeroDivider()
                    VolumeStatLine(
                        label = "TOTAL VOLUME",
                        value = overview?.let { StorageRepository.formatBytes(it.totalBytes) } ?: "--",
                        highlight = false
                    )
                }
            }

            // Segmented horizontal volume strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val appShare = if (overview != null && overview.totalBytes > 0L) {
                    (appAccessibleBytes.toFloat() / overview.totalBytes.toFloat()).coerceIn(0f, 0.08f)
                } else 0f
                val usedOtherShare = (animatedFraction - appShare).coerceAtLeast(0f)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(4.dp)),
                    horizontalArrangement = Arrangement.spacedBy(1.dp)
                ) {
                    if (usedOtherShare > 0.004f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(usedOtherShare)
                                .background(if (isHighPressure) palette.accent else palette.textPrimary)
                        )
                    }
                    if (appShare > 0.002f) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(appShare)
                                .background(palette.accent)
                        )
                    }
                    val remaining = (1f - usedOtherShare - appShare).coerceAtLeast(0.001f)
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .weight(remaining)
                            .background(Color.Transparent)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MicroLegendDot(
                            color = if (isHighPressure) palette.accent else palette.textPrimary,
                            label = "OS & Data"
                        )
                        MicroLegendDot(
                            color = palette.accent,
                            label = "AeroKit"
                        )
                        MicroLegendDot(
                            color = palette.divider,
                            label = "Free"
                        )
                    }

                    AeroSecondaryButton(
                        onClick = onRefresh,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("storage_refresh_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(13.dp),
                                strokeWidth = 1.8.dp,
                                color = palette.accent
                            )
                        } else {
                            Icon(
                                imageVector = AeroVectors.Refresh,
                                contentDescription = "Refresh storage",
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Scan",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun VolumeStatLine(
    label: String,
    value: String,
    highlight: Boolean
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontSize = 9.5.sp,
                letterSpacing = 0.6.sp
            ),
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (highlight) palette.accent else palette.textPrimary
        )
    }
}

@Composable
private fun MicroLegendDot(color: Color, label: String) {
    val palette = AeroThemeTokens.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(RoundedCornerShape(1.5.dp))
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontSize = 9.5.sp
            ),
            color = palette.textSecondary
        )
    }
}

/**
 * Real-data segmented distribution bar and interactive category legend derived strictly
 * from loaded accessible files (app directories + any SAF folder/documents).
 */
@Composable
internal fun StorageCategoryMapCard(
    allFiles: List<AnalyzedFileItem>,
    activeFilter: AnalyzedFileType,
    onSelectCategory: (AnalyzedFileType) -> Unit
) {
    val palette = AeroThemeTokens.palette
    val buckets = remember(allFiles) { computeCategoryBuckets(allFiles) }
    val nonEmpty = remember(buckets) { buckets.filter { it.bytes > 0L } }
    val totalScannedBytes = remember(allFiles) { allFiles.sumOf { it.sizeBytes } }

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("storage_category_map_card"),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "FILE COMPOSITION",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    ),
                    color = palette.textSecondary
                )
                Text(
                    text = "${allFiles.size} FILES · ${StorageRepository.formatBytes(totalScannedBytes)}",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontFeatureSettings = "tnum"
                    ),
                    color = palette.textPrimary
                )
            }

            // Segmented allocation bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(palette.surfaceSecondary)
                    .border(1.dp, palette.divider, RoundedCornerShape(4.dp)),
                horizontalArrangement = Arrangement.spacedBy(1.5.dp)
            ) {
                if (nonEmpty.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().fillMaxHeight())
                } else {
                    nonEmpty.forEach { bucket ->
                        val alpha = if (activeFilter == AnalyzedFileType.ALL || activeFilter == bucket.type) 1f else 0.25f
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .weight(bucket.share.coerceAtLeast(0.03f))
                                .background(categorySwatchColor(bucket.type).copy(alpha = alpha))
                        )
                    }
                }
            }

            // Interactive 2-column category tiles
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                buckets.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { bucket ->
                            val isSelected = activeFilter == bucket.type
                            val shape = RoundedCornerShape(10.dp)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .clip(shape)
                                    .background(
                                        if (isSelected) palette.surfaceSecondary
                                        else Color.Transparent
                                    )
                                    .border(
                                        1.dp,
                                        if (isSelected) palette.accent else palette.divider,
                                        shape
                                    )
                                    .clickable {
                                        onSelectCategory(
                                            if (isSelected) AnalyzedFileType.ALL else bucket.type
                                        )
                                    }
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(7.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                            .background(categorySwatchColor(bucket.type))
                                    )
                                    Column {
                                        Text(
                                            text = bucket.type.label,
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = palette.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${bucket.count} ${if (bucket.count == 1) "file" else "files"}",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = AeroMonoFontFamily,
                                                fontSize = 9.5.sp
                                            ),
                                            color = palette.textSecondary
                                        )
                                    }
                                }
                                Text(
                                    text = StorageRepository.formatBytes(bucket.bytes),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontFeatureSettings = "tnum"
                                    ),
                                    color = if (isSelected) palette.accent else palette.textPrimary
                                )
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
