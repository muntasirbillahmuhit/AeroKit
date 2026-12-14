package com.example.aerokit.ui.screens

import android.content.Intent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.SpeedTestRecord
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.example.aerokit.ui.theme.LiquidGlassDialog
import kotlin.math.max

@Composable
fun SpeedTestHistoryPanel(
    records: List<SpeedTestRecord>,
    onDeleteRecord: (String) -> Unit,
    onClearHistory: () -> Unit,
    onRunTestClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(top = 6.dp, bottom = 36.dp)
) {
    val context = LocalContext.current
    var selectedFilter by remember { mutableStateOf("All") }
    var showClearDialog by remember { mutableStateOf(false) }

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
        } catch (_: Exception) {}
    }

    if (showClearDialog) {
        LiquidGlassDialog(onDismissRequest = { showClearDialog = false }) {
            Text(
                text = "Clear speed test history?",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This permanently removes all ${records.size} saved speed test measurements from this device.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = { showClearDialog = false },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Text("Cancel")
                }
                Button(
                    onClick = {
                        showClearDialog = false
                        onClearHistory()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(14.dp)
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
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 520.dp),
                cornerRadius = 26.dp,
                elevated = true,
                contentPadding = PaddingValues(28.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AeroToolIcon(
                        tool = AeroTool.SPEED_TEST,
                        size = 56.dp,
                        cornerRadius = 18.dp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = "No saved speed tests yet",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Completed LibreSpeed runs are automatically saved locally so you can track download, upload, and latency over time.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (onRunTestClick != null) {
                        Spacer(modifier = Modifier.height(18.dp))
                        Button(
                            onClick = onRunTestClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_run_speed_test_btn"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Run Speed Test")
                        }
                    }
                }
            }
        }
        return
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Overview Metrics Card
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 24.dp,
                elevated = true,
                contentPadding = PaddingValues(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "PERFORMANCE OVERVIEW",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "${summary.totalTests} saved ${if (summary.totalTests == 1) "test" else "tests"}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        TextButton(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.testTag("clear_speed_history_button")
                        ) {
                            Text("Clear All", color = MaterialTheme.colorScheme.error)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewStatBox(
                            label = "Avg Down",
                            value = "${SpeedTestHistoryRepository.formatSpeed(summary.avgDownloadMbps)} Mbps",
                            accent = Color(0xFF38BDF8),
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatBox(
                            label = "Peak Down",
                            value = "${SpeedTestHistoryRepository.formatSpeed(summary.maxDownloadMbps)} Mbps",
                            accent = Color(0xFF34D399),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewStatBox(
                            label = "Avg Up",
                            value = "${SpeedTestHistoryRepository.formatSpeed(summary.avgUploadMbps)} Mbps",
                            accent = Color(0xFFA78BFA),
                            modifier = Modifier.weight(1f)
                        )
                        OverviewStatBox(
                            label = "Avg Ping",
                            value = "${SpeedTestHistoryRepository.formatLatency(summary.avgPingMs)} ms",
                            accent = Color(0xFF2DD4BF),
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Network filter chips when more than 1 transport exists
        if (availableFilters.size > 2) {
            item {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(availableFilters) { filter ->
                        LiquidGlassChip(
                            label = filter,
                            selected = selectedFilter == filter,
                            onClick = { selectedFilter = filter }
                        )
                    }
                }
            }
        }

        // Performance Over Time Trend Chart
        item {
            SpeedTrendChartCard(records = filteredRecords)
        }

        item {
            Text(
                text = "Saved Runs (${filteredRecords.size})",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 2.dp, start = 4.dp)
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
private fun OverviewStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.11f),
        border = androidx.compose.foundation.BorderStroke(1.dp, accent.copy(alpha = 0.28f))
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun SpeedTrendChartCard(records: List<SpeedTestRecord>) {
    val chronological = remember(records) {
        records.take(20).reversed()
    }
    val maxSpeed = remember(chronological) {
        val peak = chronological.maxOfOrNull { max(it.downloadMbps, it.uploadMbps) } ?: 10.0
        max(5.0, peak * 1.15)
    }

    val dlColor = Color(0xFF38BDF8)
    val ulColor = Color(0xFFA78BFA)

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 24.dp,
        elevated = true,
        contentPadding = PaddingValues(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "SPEED OVER TIME",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Last ${chronological.size} ${if (chronological.size == 1) "run" else "runs"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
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
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val gridLineColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.12f)

            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
            ) {
                val w = size.width
                val h = size.height
                val padX = 12f
                val padTop = 14f
                val padBottom = 14f
                val plotW = (w - padX * 2f).coerceAtLeast(1f)
                val plotH = (h - padTop - padBottom).coerceAtLeast(1f)

                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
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
                            colors = listOf(dlColor.copy(alpha = 0.28f), Color.Transparent),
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
                        style = Stroke(width = 5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )

                    val ulStroke = Path().apply {
                        moveTo(ulPoints.first().x, ulPoints.first().y)
                        for (i in 1 until ulPoints.size) lineTo(ulPoints[i].x, ulPoints[i].y)
                    }
                    drawPath(
                        path = ulStroke,
                        color = ulColor,
                        style = Stroke(width = 4.2f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                dlPoints.forEach { pt ->
                    drawCircle(color = dlColor, radius = 6.5f, center = pt)
                    drawCircle(color = Color.White, radius = 2.8f, center = pt)
                }
                ulPoints.forEach { pt ->
                    drawCircle(color = ulColor, radius = 5.5f, center = pt)
                    drawCircle(color = Color.White, radius = 2.2f, center = pt)
                }
            }

            if (chronological.size < 2) {
                Text(
                    text = "Run another speed test to draw multi-point performance trends.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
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
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SpeedTestHistoryRecordCard(
    record: SpeedTestRecord,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 22.dp,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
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
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = record.networkType,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Text(
                            text = SpeedTestHistoryRepository.formatTimestamp(record.timestampMillis),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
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
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    AeroActionIcon(
                        vector = AeroVectors.Share,
                        contentDescription = "Share result",
                        tint = MaterialTheme.colorScheme.primary,
                        onClick = onShare
                    )
                    AeroActionIcon(
                        vector = AeroVectors.Delete,
                        contentDescription = "Delete result",
                        tint = MaterialTheme.colorScheme.error,
                        onClick = onDelete
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                MetricCell(
                    label = "Download",
                    value = "${SpeedTestHistoryRepository.formatSpeed(record.downloadMbps)} Mbps",
                    accent = Color(0xFF38BDF8),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "Upload",
                    value = "${SpeedTestHistoryRepository.formatSpeed(record.uploadMbps)} Mbps",
                    accent = Color(0xFFA78BFA),
                    modifier = Modifier.weight(1f)
                )
                MetricCell(
                    label = "Ping",
                    value = "${SpeedTestHistoryRepository.formatLatency(record.pingMs)} ms",
                    accent = Color(0xFF2DD4BF),
                    modifier = Modifier.weight(0.85f)
                )
                MetricCell(
                    label = "Jitter",
                    value = "${SpeedTestHistoryRepository.formatLatency(record.jitterMs)} ms",
                    accent = Color(0xFF34D399),
                    modifier = Modifier.weight(0.85f)
                )
            }

            record.stabilityPercent?.let { stab ->
                Text(
                    text = "Stability: $stab%",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun MetricCell(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = accent
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
