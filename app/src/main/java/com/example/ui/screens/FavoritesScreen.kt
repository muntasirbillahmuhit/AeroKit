package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val activeIds by vm.activeToolIds.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val favoriteTools = remember(favorites) { favorites.distinct().mapNotNull { ToolRegistry.toolById(it) } }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = if (isWide) 3 else 2
        val horizontalPad = if (isWide) 28.dp else 16.dp
        val rows = remember(favoriteTools, cols) { favoriteTools.chunked(cols) }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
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
            }

            if (favoriteTools.isEmpty()) {
                item(key = "empty") {
                    AeroEmptyState(
                        icon = Icons.Outlined.StarOutline,
                        title = "No pinned tools yet",
                        message = "Long-press any tool card to pin it here for quick access.",
                        actionLabel = "Explore Tools",
                        onAction = { vm.navigateTab(AppTab.EXPLORE) },
                    )
                }
            } else {
                item(key = "pinned_header") {
                    AeroSectionHeader("Pinned", count = "${favoriteTools.size}")
                }
                items(
                    items = rows,
                    key = { row -> "fav_${row.joinToString("_") { it.id }}" },
                ) { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        row.forEach { tool ->
                            key(tool.id) {
                                AeroCatalogToolCard(
                                    tool = tool,
                                    isFavorite = true,
                                    isActive = tool.id in activeIds,
                                    onClick = { vm.openTool(tool.id) },
                                    onLongClick = { vm.toggleFavorite(tool.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                        repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                    }
                }
            }
        }
    }
}
