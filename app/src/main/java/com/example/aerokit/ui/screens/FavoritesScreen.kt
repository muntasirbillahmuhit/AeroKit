package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCatalogToolCard
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroTabHeader
import com.example.aerokit.ui.components.CATALOG_GRID_COLUMNS
import com.example.aerokit.ui.components.rememberActiveToolIds
import com.example.aerokit.ui.components.resolveToolBadge
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun FavoritesScreen(
    onToolClick: (AeroToolItem) -> Unit = {},
    onExploreClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var showClearConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
        RecentToolsRepository.ensureLoaded(context)
    }

    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val recentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()
    val activeToolIds = rememberActiveToolIds()
    val openCountByToolId = remember(recentEntries) {
        recentEntries.associate { it.toolId to it.openCount }
    }
    val favoriteTools = remember(favoriteIds) {
        favoriteIds.mapNotNull { ToolRegistry.toolById(it) }
    }
    val favoriteRows = remember(favoriteTools) {
        favoriteTools.chunked(CATALOG_GRID_COLUMNS)
    }

    if (showClearConfirm) {
        AeroDialog(onDismissRequest = { showClearConfirm = false }) {
            Text(
                text = "Clear All Favorites?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This removes all ${favoriteTools.size} pinned tools from your Favorites list. You can pin tools again anytime.",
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
                        FavoritesRepository.clearAll(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear All")
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "favorites_header") {
            AeroTabHeader(
                title = "Favorites",
                subtitle = if (favoriteTools.isEmpty()) {
                    "PINNED TOOLS"
                } else {
                    "${favoriteTools.size} PINNED ${if (favoriteTools.size == 1) "TOOL" else "TOOLS"}"
                },
                trailing = {
                    if (favoriteTools.isNotEmpty()) {
                        TextButton(
                            onClick = { showClearConfirm = true },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("favorites_clear_button")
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
        }

        if (favoriteTools.isEmpty()) {
            item(key = "favorites_empty") {
                AeroEmptyState(
                    icon = AeroVectors.FavoritesOutlined,
                    title = "No favorites yet",
                    message = "Pin any tool using the heart icon on tool headers or search rows for instant access.",
                    actionLabel = "Explore Tools",
                    onAction = onExploreClick,
                    modifier = Modifier.testTag("favorites_empty_state")
                )
            }
        } else {
            item(key = "favorites_section_header") {
                AeroSectionHeader(
                    title = "Pinned Tools",
                    count = "${favoriteTools.size}",
                    leadingIcon = AeroVectors.FavoritesFilled,
                    showAccentDot = true,
                    highlightCount = true
                )
            }
            items(
                items = favoriteRows,
                key = { row -> "fav_row_${row.joinToString("_") { it.id }}" }
            ) { rowTools ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowTools.forEach { tool ->
                        val isActive = tool.id in activeToolIds
                        val badge = resolveToolBadge(
                            tool = tool,
                            isFavorite = true,
                            openCount = openCountByToolId[tool.id] ?: 0,
                            isActive = isActive
                        )
                        AeroCatalogToolCard(
                            tool = tool,
                            isFavorite = true,
                            isActive = isActive,
                            onToggleFavorite = { FavoritesRepository.toggleFavorite(context, tool.id) },
                            badge = badge,
                            cardHeight = 138.dp,
                            onClick = { onToolClick(tool) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("favorite_item_${tool.id}")
                        )
                    }
                    repeat(CATALOG_GRID_COLUMNS - rowTools.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}
