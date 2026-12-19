package com.example.aerokit.features.cache.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.device.StorageRepository
import com.example.aerokit.features.cache.data.CleaningOutcomeStatus
import com.example.aerokit.features.cache.data.CleaningProgressState
import com.example.aerokit.features.cache.data.db.CleaningSessionWithResults
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

internal fun LazyListScope.clearCacheProgressItems(
    progress: CleaningProgressState,
    onCancelClick: () -> Unit,
    onRetryFailedClick: () -> Unit,
    onOpenAppInfo: (String) -> Unit
) {
    item {
        val palette = AeroThemeTokens.palette
        AeroCard(
            modifier = Modifier
                .fillMaxWidth()
                .testTag("clear_cache_progress_card"),
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (progress.isRunning) "CLEANING IN PROGRESS" else "SESSION STATUS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = palette.textSecondary
                    )
                    Text(
                        text = progress.mode.label.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.accent
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Text(
                        text = "${progress.progressPercent}%",
                        style = MaterialTheme.typography.headlineLarge.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontSize = 36.sp,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "${progress.processedCount} / ${progress.totalCount} APPS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = palette.textSecondary,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(4.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.progressFraction)
                            .fillMaxHeight()
                            .background(if (progress.cancelled) palette.textSecondary else palette.accent)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (progress.currentAppName.isNotBlank()) progress.currentAppName else "Ready",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = palette.textPrimary
                    )
                    Text(
                        text = progress.currentOperation,
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ProgressMetricTile("CLEARED", "${progress.succeededCount}", false, Modifier.weight(1f))
                    ProgressMetricTile("FAILED", "${progress.failedCount}", progress.failedCount > 0, Modifier.weight(1f))
                    ProgressMetricTile(
                        "RECOVERED",
                        StorageRepository.formatBytes(progress.estimatedRecoveredBytes),
                        progress.estimatedRecoveredBytes > 0L,
                        Modifier.weight(1f)
                    )
                }

                if (progress.isRunning) {
                    AeroSecondaryButton(
                        onClick = onCancelClick,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_cache_cancel_button")
                    ) {
                        Text("Cancel Cleaning")
                    }
                } else if (progress.outcomes.any {
                        it.status == CleaningOutcomeStatus.FAILED || it.status == CleaningOutcomeStatus.MANUAL_REQUIRED
                    }
                ) {
                    AeroPrimaryButton(
                        onClick = onRetryFailedClick,
                        useAccent = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("clear_cache_retry_button")
                    ) {
                        Text("Retry Failed / Pending Apps")
                    }
                }
            }
        }
    }

    if (progress.manualFallbackApps.isNotEmpty()) {
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "MANUAL CLEANING STEPS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = AeroThemeTokens.palette.accent
                    )
                    Text(
                        text = "When Accessibility automation is disabled or an OEM Settings layout is unsupported, tap an app below to open App Info → Storage & cache → Clear cache (never Clear data).",
                        style = MaterialTheme.typography.bodySmall,
                        color = AeroThemeTokens.palette.textSecondary
                    )
                    progress.manualFallbackApps.forEachIndexed { idx, app ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = app.appName,
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = AeroThemeTokens.palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = app.packageName,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontSize = 9.5.sp
                                    ),
                                    color = AeroThemeTokens.palette.textSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            TextButton(
                                onClick = { onOpenAppInfo(app.packageName) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Text(
                                    text = "OPEN APP INFO",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = AeroThemeTokens.palette.accent
                                )
                            }
                        }
                        if (idx < progress.manualFallbackApps.lastIndex) {
                            AeroDivider()
                        }
                    }
                }
            }
        }
    }

    if (progress.outcomes.isNotEmpty()) {
        item {
            AeroSectionHeader(
                title = "Processed Apps",
                count = "${progress.outcomes.size}"
            )
        }
        itemsIndexed(progress.outcomes, key = { idx, it -> "${idx}_${it.packageName}" }) { _, outcome ->
            val palette = AeroThemeTokens.palette
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 12.dp,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = outcome.appName,
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = palette.textPrimary
                        )
                        Text(
                            text = outcome.message,
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.textSecondary
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = outcome.status.label.uppercase(Locale.US),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        ),
                        color = when (outcome.status) {
                            CleaningOutcomeStatus.CLEARED -> palette.instrumentOk
                            CleaningOutcomeStatus.FAILED -> palette.accent
                            else -> palette.textSecondary
                        }
                    )
                }
            }
        }
    } else if (!progress.isRunning) {
        item {
            AeroEmptyState(
                icon = AeroVectors.StorageAnalyzer,
                title = "No active cleaning session",
                message = "Select apps from Overview or Apps and tap Clean Selected or Auto Clean to start."
            )
        }
    }
}

internal fun LazyListScope.clearCacheHistoryItems(
    sessions: List<CleaningSessionWithResults>,
    expandedSessionId: Long?,
    onToggleExpand: (Long) -> Unit,
    onDeleteSession: (Long) -> Unit,
    onClearAllClick: () -> Unit
) {
    if (sessions.isNotEmpty()) {
        item {
            AeroSectionHeader(
                title = "Cleaning History",
                count = "${sessions.size}",
                trailing = {
                    TextButton(
                        onClick = onClearAllClick,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("clear_cache_clear_history_btn")
                    ) {
                        Text(
                            text = "CLEAR ALL",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = AeroThemeTokens.palette.accent
                        )
                    }
                }
            )
        }
        items(sessions, key = { it.session.id }) { item ->
            HistorySessionCard(
                data = item,
                expanded = expandedSessionId == item.session.id,
                onToggleExpand = { onToggleExpand(item.session.id) },
                onDelete = { onDeleteSession(item.session.id) }
            )
        }
    } else {
        item {
            AeroEmptyState(
                icon = AeroVectors.History,
                title = "No cleaning history yet",
                message = "Completed and cancelled cleaning sessions are stored locally on-device in Room."
            )
        }
    }
}

@Composable
private fun HistorySessionCard(
    data: CleaningSessionWithResults,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val s = data.session
    val dateLabel = remember(s.startTimeMillis) {
        SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(s.startTimeMillis))
    }
    val timeRange = remember(s.startTimeMillis, s.endTimeMillis) {
        val fmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
        "${fmt.format(Date(s.startTimeMillis))} → ${fmt.format(Date(s.endTimeMillis))}"
    }

    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("clear_cache_history_item"),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp),
        onClick = onToggleExpand
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "$dateLabel · ${if (s.cancelled) "CANCELLED" else s.mode}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 9.5.sp
                        ),
                        color = if (s.cancelled) palette.accent else palette.textSecondary
                    )
                    Text(
                        text = timeRange,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textPrimary
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = AeroVectors.Delete,
                        contentDescription = "Delete session",
                        modifier = Modifier.size(18.dp),
                        tint = palette.textSecondary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ProgressMetricTile("APPS", "${s.totalApps}", false, Modifier.weight(1f))
                ProgressMetricTile("OK / FAIL", "${s.succeededApps} / ${s.failedApps}", s.failedApps > 0, Modifier.weight(1f))
                ProgressMetricTile("FREED", StorageRepository.formatBytes(s.estimatedRecoveredBytes), s.estimatedRecoveredBytes > 0L, Modifier.weight(1f))
            }

            if (expanded && data.results.isNotEmpty()) {
                AeroDivider()
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    data.results.forEach { result ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.appName,
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = result.message,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.textSecondary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = result.status,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                color = if (result.status == "CLEARED") palette.instrumentOk else palette.textSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProgressMetricTile(
    label: String,
    value: String,
    accent: Boolean,
    modifier: Modifier = Modifier
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(10.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(palette.surfaceSecondary)
            .border(1.dp, palette.divider, shape)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontSize = 8.5.sp,
                letterSpacing = 0.6.sp
            ),
            color = palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.Bold,
                fontFeatureSettings = "tnum"
            ),
            color = if (accent) palette.accent else palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
