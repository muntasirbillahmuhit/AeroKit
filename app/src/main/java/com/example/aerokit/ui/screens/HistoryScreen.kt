package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroToolRow
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

private enum class HistoryFilter(val label: String) {
    RECENT_TOOLS("Recent Tools"),
    SPEED_TESTS("Speed Tests")
}

@Composable
fun HistoryScreen(
    onToolClick: (AeroToolItem) -> Unit = {},
    onExploreClick: () -> Unit = {},
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var showClearConfirm by remember { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.RECENT_TOOLS) }

    LaunchedEffect(context) {
        RecentToolsRepository.ensureLoaded(context)
        SpeedTestHistoryRepository.ensureLoaded(context)
    }

    val recentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()
    val speedRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()

    val resolvedRecentItems = remember(recentEntries) {
        recentEntries.mapNotNull { entry ->
            ToolRegistry.toolById(entry.toolId)?.let { tool -> entry to tool }
        }
    }
    val groupedRecents = remember(resolvedRecentItems) {
        val now = System.currentTimeMillis()
        resolvedRecentItems.groupBy { (entry, _) ->
            RecentToolsRepository.groupLabel(entry.timestampMillis, now)
        }
    }

    val activeFilter = if (selectedFilter == HistoryFilter.SPEED_TESTS && speedRecords.isEmpty() && resolvedRecentItems.isNotEmpty()) {
        HistoryFilter.RECENT_TOOLS
    } else if (selectedFilter == HistoryFilter.RECENT_TOOLS && resolvedRecentItems.isEmpty() && speedRecords.isNotEmpty()) {
        HistoryFilter.SPEED_TESTS
    } else {
        selectedFilter
    }

    val hasAnyActivity = resolvedRecentItems.isNotEmpty() || speedRecords.isNotEmpty()

    if (showClearConfirm) {
        AeroDialog(onDismissRequest = { showClearConfirm = false }) {
            Text(
                text = "Clear Activity History?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This clears your recently opened tool timeline and saved speed test measurements.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearConfirm = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearConfirm = false
                        RecentToolsRepository.clearHistory(context)
                        SpeedTestHistoryRepository.clearHistory(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear History")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        AeroTopBar(
            title = "History",
            subtitle = if (!hasAnyActivity) {
                "ACTIVITY LOG"
            } else {
                "${resolvedRecentItems.size} TOOLS · ${speedRecords.size} SPEED RUNS"
            },
            tool = AeroTool.HISTORY,
            onBackClick = onBackClick,
            actions = {
                if (hasAnyActivity) {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_clear_button")
                    ) {
                        Text(
                            text = "Clear",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.accent
                        )
                    }
                }
            }
        )

        if (resolvedRecentItems.isNotEmpty() && speedRecords.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    AeroChip(
                        label = filter.label,
                        selected = activeFilter == filter,
                        onClick = { selectedFilter = filter },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!hasAnyActivity) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                AeroEmptyState(
                    icon = AeroVectors.History,
                    title = "No recent activity",
                    message = "Tools you open and completed speed tests will be logged here automatically.",
                    actionLabel = "Explore Tools",
                    onAction = onExploreClick,
                    modifier = Modifier.testTag("history_empty_state")
                )
            }
        } else if (activeFilter == HistoryFilter.SPEED_TESTS && speedRecords.isNotEmpty()) {
            SpeedTestHistoryPanel(
                records = speedRecords,
                onDeleteRecord = { SpeedTestHistoryRepository.deleteRecord(context, it) },
                onClearHistory = { SpeedTestHistoryRepository.clearHistory(context) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
            )
        } else {
            val orderedGroups = listOf("TODAY", "YESTERDAY", "EARLIER").filter {
                groupedRecents[it]?.isNotEmpty() == true
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                orderedGroups.forEach { groupLabel ->
                    val itemsInGroup = groupedRecents[groupLabel].orEmpty()
                    item(key = "group_header_$groupLabel") {
                        AeroSectionHeader(
                            title = groupLabel,
                            count = "${itemsInGroup.size}",
                            showAccentDot = groupLabel == "TODAY"
                        )
                    }
                    item(key = "group_card_$groupLabel") {
                        AeroCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Column {
                                itemsInGroup.forEachIndexed { idx, (entry, tool) ->
                                    val timeStr = RecentToolsRepository.formatMinimalTimestamp(entry.timestampMillis)
                                    AeroToolRow(
                                        tool = tool,
                                        subtitle = timeStr,
                                        onClick = { onToolClick(tool) },
                                        trailingAction = {
                                            AeroActionIcon(
                                                vector = AeroVectors.Close,
                                                contentDescription = "Remove ${tool.name} from history",
                                                tint = palette.textSecondary,
                                                onClick = {
                                                    RecentToolsRepository.removeEntry(context, tool.id)
                                                }
                                            )
                                        },
                                        modifier = Modifier.testTag("history_tool_${tool.id}")
                                    )
                                    if (idx < itemsInGroup.lastIndex) {
                                        AeroDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
