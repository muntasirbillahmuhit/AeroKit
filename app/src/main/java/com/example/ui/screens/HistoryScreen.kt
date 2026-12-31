package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme

@Composable
fun HistoryScreen(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val recents by vm.recentEntries.collectAsStateWithLifecycle()
    val listState = rememberLazyListState()

    val uniqueRecents = remember(recents) {
        recents
            .filter { ToolRegistry.toolById(it.toolId) != null }
            .sortedByDescending { it.timestampMillis }
            .distinctBy { it.toolId }
    }

    val grouped = remember(uniqueRecents) {
        val map = linkedMapOf("Today" to mutableListOf<RecentToolEntry>(), "Yesterday" to mutableListOf(), "Earlier" to mutableListOf())
        uniqueRecents.forEach { e ->
            map[groupLabel(e.timestampMillis)]?.add(e)
        }
        map.entries.filter { it.value.isNotEmpty() }.map { it.key to it.value.toList() }
    }

    LazyColumn(
        state = listState,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().padding(bottom = 18.dp),
            ) {
                Column {
                    Text("History", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Text("${uniqueRecents.size} RECENTLY USED", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.8.sp)
                }
                if (uniqueRecents.isNotEmpty()) {
                    AeroButton(text = "Clear History", onClick = { vm.clearRecents() }, variant = AeroButtonVariant.SECONDARY, compact = true)
                }
            }
        }

        if (grouped.isEmpty()) {
            item(key = "empty") {
                AeroEmptyState(
                    icon = Icons.Outlined.Schedule,
                    title = "No usage history yet",
                    message = "Tools you open will appear here grouped by day with quick relaunch.",
                    actionLabel = "Browse Tools",
                    onAction = { vm.navigateTab(AppTab.EXPLORE) },
                )
            }
        } else {
            grouped.forEachIndexed { groupIdx, (label, entries) ->
                item(key = "section_$label") {
                    Box(modifier = Modifier.padding(top = if (groupIdx == 0) 0.dp else 18.dp, bottom = 8.dp)) {
                        AeroSectionHeader(label, count = "${entries.size}")
                    }
                }
                itemsIndexed(
                    items = entries,
                    key = { _, entry -> entry.toolId },
                ) { idx, entry ->
                    val tool = ToolRegistry.toolById(entry.toolId) ?: return@itemsIndexed
                    val isFirst = idx == 0
                    val isLast = idx == entries.lastIndex
                    val shape = RoundedCornerShape(
                        topStart = if (isFirst) 16.dp else 0.dp,
                        topEnd = if (isFirst) 16.dp else 0.dp,
                        bottomStart = if (isLast) 16.dp else 0.dp,
                        bottomEnd = if (isLast) 16.dp else 0.dp,
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(shape)
                            .background(c.surface)
                            .border(1.dp, c.divider, shape),
                    ) {
                        AeroToolRow(
                            tool = tool,
                            subtitle = formatMinimalTimestamp(entry.timestampMillis),
                            onClick = { vm.openTool(tool.id) },
                        )
                        if (!isLast) HorizontalDivider(color = c.divider)
                    }
                }
            }
        }
    }
}
