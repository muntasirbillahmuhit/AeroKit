package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCatalogToolCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.CATALOG_GRID_COLUMNS
import com.example.aerokit.ui.components.CATALOG_SECTION_PREVIEW_LIMIT
import com.example.aerokit.ui.components.rememberActiveToolIds
import com.example.aerokit.ui.components.resolveToolBadge
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun ExploreScreen(
    onToolClick: (AeroToolItem) -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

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

    val categories = remember { ToolRegistry.categories }
    val totalToolCount = remember { ToolRegistry.tools.size }
    val isGroupedBrowse = searchQuery.isBlank() && selectedCategoryId == null

    val filteredTools = remember(searchQuery, selectedCategoryId) {
        ToolRegistry.exploreTools(searchQuery, selectedCategoryId)
    }
    val filteredRows = remember(filteredTools) {
        filteredTools.chunked(CATALOG_GRID_COLUMNS)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "explore_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Explore",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = AeroDotMatrixFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "$totalToolCount TOOLS · ${categories.size} CATEGORIES · 2×3 GRID",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 0.8.sp
                            ),
                            color = palette.textSecondary
                        )
                    }
                }

                AeroSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search tools or categories...",
                    inputTestTag = "explore_search_input"
                )
            }
        }

        item(key = "explore_filters") {
            LazyRow(
                modifier = Modifier.padding(top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    AeroChip(
                        label = "All ($totalToolCount)",
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    val count = remember(cat.id) { ToolRegistry.toolCountForCategory(cat.id) }
                    AeroChip(
                        label = "${cat.name} ($count)",
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                        }
                    )
                }
            }
        }

        if (isGroupedBrowse) {
            categories.forEach { category ->
                val catTools = ToolRegistry.toolsForCategory(category.id)
                if (catTools.isNotEmpty()) {
                    val previewTools = catTools.take(CATALOG_SECTION_PREVIEW_LIMIT)
                    val hasOverflow = catTools.size > CATALOG_SECTION_PREVIEW_LIMIT
                    val sectionRows = previewTools.chunked(CATALOG_GRID_COLUMNS)

                    item(key = "explore_cat_header_${category.id}") {
                        AeroSectionHeader(
                            title = category.name,
                            count = if (hasOverflow) {
                                "${previewTools.size}/${catTools.size}"
                            } else {
                                "${catTools.size}"
                            },
                            leadingIcon = category.category.vector,
                            showAccentDot = category.id == ToolRegistry.CATEGORY_SENSORS,
                            highlightCount = category.id == ToolRegistry.CATEGORY_SENSORS,
                            modifier = Modifier.padding(top = 10.dp),
                            trailing = if (hasOverflow) {
                                {
                                    TextButton(
                                        onClick = { selectedCategoryId = category.id },
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .testTag("explore_see_all_${category.id}")
                                    ) {
                                        Text(
                                            text = "All ${catTools.size}",
                                            style = MaterialTheme.typography.labelMedium.copy(
                                                fontFamily = AeroMonoFontFamily,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            color = palette.accent
                                        )
                                    }
                                }
                            } else {
                                null
                            }
                        )
                    }

                    items(
                        items = sectionRows,
                        key = { row -> "explore_cat_${category.id}_row_${row.first().id}" }
                    ) { rowTools ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            rowTools.forEach { tool ->
                                val isFav = favoriteIds.contains(tool.id)
                                val isActive = tool.id in activeToolIds
                                val opens = openCountByToolId[tool.id] ?: 0
                                AeroCatalogToolCard(
                                    tool = tool,
                                    isFavorite = isFav,
                                    isActive = isActive,
                                    onToggleFavorite = {
                                        FavoritesRepository.toggleFavorite(context, tool.id)
                                    },
                                    badge = resolveToolBadge(
                                        tool = tool,
                                        isFavorite = isFav,
                                        openCount = opens,
                                        isActive = isActive
                                    ),
                                    cardHeight = 138.dp,
                                    onClick = { onToolClick(tool) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("explore_tool_${tool.id}")
                                )
                            }
                            repeat(CATALOG_GRID_COLUMNS - rowTools.size) {
                                Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "explore_section_title") {
                val activeCategory = selectedCategoryId?.let { ToolRegistry.categoryById(it) }
                AeroSectionHeader(
                    title = activeCategory?.name ?: "Matching Tools",
                    count = "${filteredTools.size}",
                    leadingIcon = activeCategory?.category?.vector,
                    showAccentDot = selectedCategoryId != null,
                    highlightCount = selectedCategoryId != null,
                    modifier = Modifier.padding(top = 6.dp),
                    trailing = {
                        TextButton(
                            onClick = {
                                searchQuery = ""
                                selectedCategoryId = null
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Text(
                                text = "Clear",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontFamily = AeroMonoFontFamily,
                                    fontWeight = FontWeight.SemiBold
                                ),
                                color = palette.textSecondary
                            )
                        }
                    }
                )
            }

            if (filteredTools.isEmpty()) {
                item(key = "explore_empty") {
                    AeroEmptyState(
                        icon = AeroVectors.Search,
                        title = "No matching tools",
                        message = "Try a different keyword or reset your filters.",
                        actionLabel = "Reset filters",
                        onAction = {
                            searchQuery = ""
                            selectedCategoryId = null
                        }
                    )
                }
            } else {
                items(
                    items = filteredRows,
                    key = { row -> "explore_filtered_row_${row.first().id}" }
                ) { rowTools ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTools.forEach { tool ->
                            val isFav = favoriteIds.contains(tool.id)
                            val isActive = tool.id in activeToolIds
                            val opens = openCountByToolId[tool.id] ?: 0
                            AeroCatalogToolCard(
                                tool = tool,
                                isFavorite = isFav,
                                isActive = isActive,
                                onToggleFavorite = {
                                    FavoritesRepository.toggleFavorite(context, tool.id)
                                },
                                badge = resolveToolBadge(
                                    tool = tool,
                                    isFavorite = isFav,
                                    openCount = opens,
                                    isActive = isActive
                                ),
                                cardHeight = 138.dp,
                                onClick = { onToolClick(tool) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("explore_tool_${tool.id}")
                            )
                        }
                        repeat(CATALOG_GRID_COLUMNS - rowTools.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        item(key = "explore_list_footer") {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
