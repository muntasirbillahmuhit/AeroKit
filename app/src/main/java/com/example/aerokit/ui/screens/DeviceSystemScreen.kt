package com.example.aerokit.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroCatalogToolCard
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.components.CATALOG_GRID_COLUMNS
import com.example.aerokit.ui.components.rememberActiveToolIds
import com.example.aerokit.ui.components.resolveToolBadge
import com.example.aerokit.ui.icons.AeroCategory
import com.example.aerokit.ui.icons.AeroCategoryIcon
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun DeviceSystemScreen(
    onToolClick: (AeroToolItem) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val categoryInfo = remember { ToolRegistry.categoryById(ToolRegistry.CATEGORY_SYSTEM) }
    val tools = remember { ToolRegistry.toolsForCategory(ToolRegistry.CATEGORY_SYSTEM) }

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

    Column(modifier = Modifier.fillMaxSize()) {
        AeroTopBar(
            title = categoryInfo?.name ?: "Device & System",
            subtitle = "${tools.size} HARDWARE DIAGNOSTICS",
            onBackClick = onBackClick,
            actions = {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(palette.surfaceSecondary)
                        .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = "${tools.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.accent,
                        modifier = Modifier.testTag("device_system_tool_count")
                    )
                }
            }
        )

        LazyVerticalGrid(
            columns = GridCells.Fixed(CATALOG_GRID_COLUMNS),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 32.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AeroCategoryIcon(
                            category = AeroCategory.SYSTEM,
                            size = 48.dp,
                            cornerRadius = 13.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(5.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(palette.accent)
                                )
                                Text(
                                    text = "SYS // HARDWARE & DIAGNOSTICS",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 1.sp
                                    ),
                                    color = palette.textSecondary
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = categoryInfo?.name ?: "Device & System",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                modifier = Modifier.testTag("device_system_header_title")
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = categoryInfo?.description
                                    ?: "Explore your device hardware, monitor battery performance, analyze storage and test hardware sensors.",
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                AeroSectionHeader(
                    title = "System Utilities",
                    count = "${tools.size}",
                    leadingIcon = AeroCategory.SYSTEM.vector,
                    showAccentDot = true
                )
            }

            items(
                items = tools,
                key = { it.id }
            ) { tool ->
                val isFav = favoriteIds.contains(tool.id)
                val isActive = tool.id in activeToolIds
                val opens = openCountByToolId[tool.id] ?: 0
                AeroCatalogToolCard(
                    tool = tool,
                    isFavorite = isFav,
                    isActive = isActive,
                    onToggleFavorite = { FavoritesRepository.toggleFavorite(context, tool.id) },
                    badge = resolveToolBadge(
                        tool = tool,
                        isFavorite = isFav,
                        openCount = opens,
                        isActive = isActive
                    ),
                    cardHeight = 138.dp,
                    onClick = { onToolClick(tool) },
                    modifier = Modifier.testTag("device_system_tool_${tool.id}")
                )
            }
        }
    }
}
