package com.example.aerokit.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.aerokit.data.AeroReportExporter
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.SpeedTestRecord
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroReportExportDialog
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import kotlin.math.max

@Composable
fun SpeedTestHistoryPanel(
    records: List<SpeedTestRecord>,
    onDeleteRecord: (String) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier,
    onRunTestClick: (() -> Unit)? = null,
    contentPadding: PaddingValues = PaddingValues(top = 8.dp, bottom = 36.dp)
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var selectedFilter by remember { mutableStateOf("All") }
    var showClearDialog by remember { mutableStateOf(false) }
    var showExportDialog by remember { mutableStateOf(false) }
    var shareError by remember { mutableStateOf<String?>(null) }

    val availableFilters = remember(records) {
        val types = records.map { it.networkType.ifBlank { "Network" } }.distinct()
        listOf("All") + types
    }

    LaunchedEffect(availableFilters) {
        if (selectedFilter !in availableFilters) {
            selectedFilter = "All"
        }
    }

    val filteredRecords = remember(records, selectedFilter) {
        if (selectedFilter == "All") records
        else records.filter { it.networkType.equals(selectedFilter, ignoreCase = true) }
    }

    val summary = remember(filteredRecords) {
        SpeedTestHistoryRepository.computeSummary(filteredRecords)
    }

    fun shareRecord(record: SpeedTestRecord) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, "AeroKit Internet Speed Test Results")
                putExtra(Intent.EXTRA_TEXT, SpeedTestHistoryRepository.formatShareText(record))
            }
            val chooser = Intent.createChooser(sendIntent, "Share Speed Test Results")
            context.startActivity(chooser)
            shareError = null
        } catch (_: Exception) {
            shareError = "No compatible app found to share speed test results."
        }
    }

    if (showExportDialog && filteredRecords.isNotEmpty()) {
        AeroReportExportDialog(
            title = if (selectedFilter == "All") {
                "Speed Test History (${filteredRecords.size})"
            } else {
                "Speed Test · $selectedFilter (${filteredRecords.size})"
            },
            onDismissRequest = { showExportDialog = false },
            generatePayload = { format ->
                AeroReportExporter.generateSpeedTestExport(filteredRecords, format)
            }
        )
    }

    if (showClearDialog) {
        AeroDialog(onDismissRequest = { showClearDialog = false }) {
            Text(
                text = "Clear speed test history?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This permanently removes all ${records.size} saved speed test measurements from this device.",
                style = MaterialTheme.typography.bodySmall,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear All")
                }
            }
        }
    }

    if (records.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentAlignment = Alignment.Center
        ) {
            AeroEmptyState(
                icon = AeroVectors.SpeedTest,
                title = "No saved speed tests yet",
                message = "Completed LibreSpeed runs are automatically saved locally so you can track throughput and latency.",
                actionLabel = if (onRunTestClick != null) "Run Speed Test" else null,
                onAction = onRunTestClick,
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .testTag("history_run_speed_test_btn")
            )
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        shareError?.let { msg ->
            item {
                AeroInfoNoticeCard(
                    text = msg,
                    isError = true,
                    modifier = Modifier.testTag("speed_history_share_error")
                )
            }
        }
        item {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "PERFORMANCE OVERVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    letterSpacing = 1.sp
                                ),
                                color = palette.accent
                            )
                            Text(
                                text = "${summary.totalTests} saved ${if (summary.totalTests == 1) "test" else "tests"}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(
                                onClick = {
                                    AeroHaptics.click(context)
                                    showExportDialog = true
                                },
                                enabled = filteredRecords.isNotEmpty(),
                                modifier = Modifier.testTag("export_speed_history_button")
                            ) {
                                Text(
                                    text = "Export",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.textPrimary
                                )
                            }
                            TextButton(
                                onClick = {
                                    AeroHaptics.click(context)
                                    showClearDialog = true
                                },
                                colors = ButtonDefaults.textButtonColors(contentColor = palette.accent),
                                modifier = Modifier.testTag("clear_speed_history_button")
                            ) {
                                Text("Clear All")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroStatBox(
                            label = "Avg Down",
                            value = "${SpeedTestHistoryRepository.formatSpeed(summary.avgDownloadMbps)} Mbps",
                            highlightAccent = true,
                            modifier = Modifier.weight(1f)
                        )
                        AeroStatBox(
                            label = "Peak Down",
                            value = "${SpeedTestHistoryRepository.formatSpeed(summary.maxDownloadMbps)} Mbps",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AeroStatBox(
                            label = "Avg Up",
                            value = "${SpeedTestHistoryRepository.formatSpeed(summary.avgUploadMbps)} Mbps",
                            modifier = Modifier.weight(1f)
                        )
                        AeroStatBox(
                            label = "Avg Ping",
                            value = "${SpeedTestHistoryRepository.formatLatency(summary.avgPingMs)} ms",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (availableFilters.size > 2) {
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableFilters) { filter ->
                        AeroChip(
                            label = filter,
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter }
                        )
                    }
                }
            }
        }

        item {
            SpeedTrendChartCard(records = filteredRecords)
        }

        item {
            Text(
                text = "SAVED RUNS [${filteredRecords.size}]",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = AeroMonoFontFamily,
                    letterSpacing = 1.sp
                ),
                color = palette.textSecondary,
                modifier = Modifier.padding(top = 2.dp, start = 2.dp)
            )
        }

        items(filteredRecords, key = { it.id }) { record ->
            SpeedTestHistoryRecordCard(
                record = record,
                onShare = { shareRecord(record) },
                onDelete = { onDeleteRecord(record.id) }
            )
        }
    }
}

@Composable
private fun SpeedTrendChartCard(records: List<SpeedTestRecord>) {
    val palette = AeroThemeTokens.palette
    val chronological = remember(records) {
        records.take(20).reversed()
    }
    val maxSpeed = remember(chronological) {
        val peak = chronological.maxOfOrNull { max(it.downloadMbps, it.uploadMbps) } ?: 10.0
        max(5.0, peak * 1.15)
    }

    val dlColor = palette.accent
    val ulColor = palette.textPrimary

    AeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 18.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SPEED OVER TIME",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        letterSpacing = 1.sp
                    ),
                    color = palette.textSecondary
                )
                Text(
                    text = "Last ${chronological.size} ${if (chronological.size == 1) "run" else "runs"}",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textSecondary
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                LegendDot(color = dlColor, label = "Download")
                LegendDot(color = ulColor, label = "Upload")
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Max ${SpeedTestHistoryRepository.formatSpeed(maxSpeed)} Mbps",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textSecondary
                )
            }

            val gridLineColor = palette.divider

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp)
            ) {
                val w = size.width
                val h = size.height
                val padX = 12f
                val padTop = 14f
                val padBottom = 14f
                val plotW = (w - padX * 2f).coerceAtLeast(1f)
                val plotH = (h - padTop - padBottom).coerceAtLeast(1f)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                for (step in 0..2) {
                    val y = padTop + (plotH * step / 2f)
                    drawLine(
                        color = gridLineColor,
                        start = Offset(padX, y),
                        end = Offset(w - padX, y),
                        strokeWidth = 1.5f,
                        pathEffect = if (step < 2) dashEffect else null
                    )
                }

                if (chronological.isEmpty()) return@Canvas

                fun pointFor(index: Int, mbps: Double): Offset {
                    val x = if (chronological.size == 1) {
                        padX + plotW / 2f
                    } else {
                        padX + (index.toFloat() / (chronological.size - 1)) * plotW
                    }
                    val normalized = (mbps / maxSpeed).coerceIn(0.0, 1.0).toFloat()
                    val y = padTop + plotH * (1f - normalized)
                    return Offset(x, y)
                }

                val dlPoints = chronological.mapIndexed { idx, rec -> pointFor(idx, rec.downloadMbps) }
                val ulPoints = chronological.mapIndexed { idx, rec -> pointFor(idx, rec.uploadMbps) }

                if (chronological.size >= 2) {
                    val dlFillPath = Path().apply {
                        moveTo(dlPoints.first().x, padTop + plotH)
                        dlPoints.forEach { lineTo(it.x, it.y) }
                        lineTo(dlPoints.last().x, padTop + plotH)
                        close()
                    }
                    drawPath(
                        path = dlFillPath,
                        brush = Brush.verticalGradient(
                            colors = listOf(dlColor.copy(alpha = 0.20f), Color.Transparent),
                            startY = padTop,
                            endY = padTop + plotH
                        )
                    )

                    val dlStroke = Path().apply {
                        moveTo(dlPoints.first().x, dlPoints.first().y)
                        for (i in 1 until dlPoints.size) lineTo(dlPoints[i].x, dlPoints[i].y)
                    }
                    drawPath(
                        path = dlStroke,
                        color = dlColor,
                        style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val ulStroke = Path().apply {
                        moveTo(ulPoints.first().x, ulPoints.first().y)
                        for (i in 1 until ulPoints.size) lineTo(ulPoints[i].x, ulPoints[i].y)
                    }
                    drawPath(
                        path = ulStroke,
                        color = ulColor,
                        style = Stroke(width = 3.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                dlPoints.forEach { pt ->
                    drawCircle(color = dlColor, radius = 6f, center = pt)
                    drawCircle(color = Color.White, radius = 2.5f, center = pt)
                }
                ulPoints.forEach { pt ->
                    drawCircle(color = ulColor, radius = 5f, center = pt)
                    drawCircle(color = palette.surface, radius = 2f, center = pt)
                }
            }

            if (chronological.size < 2) {
                Text(
                    text = "Run another speed test to draw multi-point performance trends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    val palette = AeroThemeTokens.palette
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
            color = palette.textSecondary
        )
    }
}

@Composable
private fun SpeedTestHistoryRecordCard(
    record: SpeedTestRecord,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(palette.surfaceSecondary)
                                .border(1.dp, palette.divider, RoundedCornerShape(6.dp))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = record.networkType.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.accent
                            )
                        }
                        Text(
                            text = SpeedTestHistoryRepository.formatTimestamp(record.timestampMillis),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                            color = palette.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (record.serverSponsor.isNotBlank()) {
                            "${record.serverName} · ${record.serverSponsor}"
                        } else {
                            record.serverName
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = palette.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AeroActionIcon(
                        vector = AeroVectors.Share,
                        contentDescription = "Share result",
                        tint = palette.textPrimary,
                        onClick = onShare
                    )
                    AeroActionIcon(
                        vector = AeroVectors.Delete,
                        contentDescription = "Delete result",
                        tint = palette.accent,
                        onClick = onDelete
                    )
                }
            }

            AeroDivider()

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCell(
                    label = "DOWN",
                    value = "${SpeedTestHistoryRepository.formatSpeed(record.downloadMbps)} Mbps",
                    highlight = true,
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "UP",
                    value = "${SpeedTestHistoryRepository.formatSpeed(record.uploadMbps)} Mbps",
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "PING",
                    value = "${SpeedTestHistoryRepository.formatLatency(record.pingMs)} ms",
                    modifier = Modifier.weight(0.85f)
                )
                MetricCell(
                    label = "JITTER",
                    value = "${SpeedTestHistoryRepository.formatLatency(record.jitterMs)} ms",
                    modifier = Modifier.weight(0.85f)
                )
            }

            record.stabilityPercent?.let { stab ->
                Text(
                    text = "Stability: $stab%",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                    color = palette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val palette = AeroThemeTokens.palette
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = AeroMonoFontFamily,
                fontSize = 10.sp
            ),
            color = if (highlight) palette.accent else palette.textSecondary
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontFamily = AeroMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
