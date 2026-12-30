package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppTab
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme

@Composable
fun FavoritesScreen(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val favorites by vm.favoriteIds.collectAsState()
    val recents by vm.recentEntries.collectAsState()
    val sw by vm.stopwatch.collectAsState()
    val cd by vm.countdown.collectAsState()
    val pm by vm.pomodoro.collectAsState()

    val favoriteTools = remember(favorites) { favorites.mapNotNull { ToolRegistry.toolById(it) } }
    val openCounts = remember(recents) { recents.associate { it.toolId to it.openCount } }
    val activeIds = remember(sw.isRunning, cd.isRunning, pm.isRunning) {
        buildSet {
            if (sw.isRunning) add("stopwatch")
            if (cd.isRunning) add("countdown_timer")
            if (pm.isRunning) add("pomodoro_timer")
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = if (isWide) 3 else 2

        Column(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isWide) 28.dp else 16.dp, vertical = 18.dp),
        ) {
            Row(
                verticalAlignment = Alignment.Bottom,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column {
                    Text("Favorites", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = if (isWide) 28.sp else 24.sp)
                    Text(
                        "${favoriteTools.size} PINNED ${if (favoriteTools.size == 1) "UTILITY" else "UTILITIES"}",
                        color = c.muted,
                        fontFamily = AeroMono,
                        fontSize = 10.5.sp,
                        letterSpacing = 0.8.sp,
                    )
                }
                if (favoriteTools.isNotEmpty()) {
                    AeroButton(text = "Clear All", onClick = { vm.clearFavorites() }, variant = AeroButtonVariant.SECONDARY, compact = true)
                }
            }

            if (favoriteTools.isEmpty()) {
                AeroEmptyState(
                    icon = Icons.Outlined.StarOutline,
                    title = "No pinned tools yet",
                    message = "Tap the star icon on any tool card or inside a tool header to pin it here for quick access.",
                    actionLabel = "Explore Tools",
                    onAction = { vm.navigateTab(AppTab.EXPLORE) },
                )
            } else {
                AeroSectionHeader("Pinned", count = "${favoriteTools.size}", showAccentDot = true)
                favoriteTools.chunked(cols).forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { tool ->
                            AeroCatalogToolCard(
                                tool = tool,
                                isFavorite = true,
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
            }
        }
    }
}
