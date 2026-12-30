package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

    val grouped = remember(recents) {
        val map = linkedMapOf("Today" to mutableListOf<RecentToolEntry>(), "Yesterday" to mutableListOf(), "Earlier" to mutableListOf())
        recents.forEach { e ->
            if (ToolRegistry.toolById(e.toolId) != null) map[groupLabel(e.timestampMillis)]?.add(e)
        }
        map.entries.filter { it.value.isNotEmpty() }.map { it.key to it.value.toList() }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(18.dp),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 18.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        item(key = "header") {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text("History", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 24.sp)
                    Text("${recents.size} RECENTLY USED", color = c.muted, fontFamily = AeroMono, fontSize = 10.5.sp, letterSpacing = 0.8.sp)
                }
                if (recents.isNotEmpty()) {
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
            items(items = grouped, key = { it.first }) { (label, entries) ->
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AeroSectionHeader(label, count = "${entries.size}", showAccentDot = label == "Today")
                    AeroCard(contentPadding = PaddingValues(0.dp)) {
                        entries.forEachIndexed { idx, entry ->
                            val tool = ToolRegistry.toolById(entry.toolId) ?: return@forEachIndexed
                            AeroToolRow(
                                tool = tool,
                                subtitle = "${formatMinimalTimestamp(entry.timestampMillis)} · ${entry.openCount}× opened",
                                onClick = { vm.openTool(tool.id) },
                                trailing = {
                                    IconButton(onClick = { vm.removeRecent(tool.id) }) {
                                        Icon(Icons.Outlined.DeleteOutline, contentDescription = "Remove ${tool.name}", tint = c.muted, modifier = Modifier.size(18.dp))
                                    }
                                },
                            )
                            if (idx < entries.lastIndex) HorizontalDivider(color = c.divider)
                        }
                    }
                }
            }
        }
    }
}
