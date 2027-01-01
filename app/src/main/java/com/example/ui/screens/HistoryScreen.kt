package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = toolGridColumns(maxWidth)
        val horizontalPad = if (isWide) 28.dp else 16.dp

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                ) {
                    Column {
                        Text("History", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = if (isWide) 28.sp else 24.sp)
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
                    val tools = entries.mapNotNull { ToolRegistry.toolById(it.toolId) }
                    val rows = tools.chunked(cols)
                    item(key = "section_$label") {
                        Box(modifier = Modifier.padding(top = if (groupIdx == 0) 0.dp else 8.dp)) {
                            AeroSectionHeader(label, count = "${tools.size}")
                        }
                    }
                    items(
                        items = rows,
                        key = { row -> "hist_${label}_${row.joinToString("_") { it.id }}" },
                    ) { row ->
                        ToolCardGridRow(
                            tools = row,
                            columns = cols,
                            onToolClick = { vm.openTool(it.id) },
                            onToolLongClick = { vm.toggleFavorite(it.id) },
                        )
                    }
                }
            }
        }
    }
}
