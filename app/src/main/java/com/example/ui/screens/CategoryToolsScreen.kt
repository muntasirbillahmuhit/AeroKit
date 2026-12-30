package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.AeroCatalogToolCard
import com.example.ui.components.ToolScreenHeader
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@Composable
fun CategoryToolsScreen(vm: AeroViewModel, categoryId: String) {
    val c = AeroTheme.colors
    val favorites by vm.favoriteIds.collectAsState()
    val recents by vm.recentEntries.collectAsState()
    val sw by vm.stopwatch.collectAsState()
    val cd by vm.countdown.collectAsState()
    val pm by vm.pomodoro.collectAsState()

    val category = remember(categoryId) { ToolRegistry.categoryById(categoryId) }
    val tools = remember(categoryId) { ToolRegistry.toolsForCategory(categoryId) }
    val favoriteSet = remember(favorites) { favorites.toSet() }
    val openCounts = remember(recents) { recents.associate { it.toolId to it.openCount } }
    val activeIds = remember(sw.isRunning, cd.isRunning, pm.isRunning) {
        buildSet {
            if (sw.isRunning) add("stopwatch")
            if (cd.isRunning) add("countdown_timer")
            if (pm.isRunning) add("pomodoro_timer")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val cols = if (maxWidth >= 680.dp) 3 else 2

        Column(
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        ) {
            ToolScreenHeader(
                title = category?.name ?: "Category",
                subtitle = "${tools.size} Tools",
                onBack = { vm.goBack() },
            )
            if (!category?.description.isNullOrBlank()) {
                Text(category!!.description, color = c.muted, fontFamily = AeroSans, fontSize = 13.5.sp)
                Spacer(Modifier.height(4.dp))
            }
            tools.chunked(cols).forEach { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { tool ->
                        AeroCatalogToolCard(
                            tool = tool,
                            isFavorite = tool.id in favoriteSet,
                            isActive = tool.id in activeIds,
                            openCount = openCounts[tool.id] ?: 0,
                            onClick = { vm.openTool(tool.id) },
                            onToggleFavorite = { vm.toggleFavorite(tool.id) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
