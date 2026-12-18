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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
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
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.icons.AeroCategoryIcon
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun CategoryToolsScreen(
    categoryId: String,
    onToolClick: (AeroToolItem) -> Unit,
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    val categoryInfo = remember(categoryId) { ToolRegistry.categoryById(categoryId) }
    val allCategoryTools = remember(categoryId) { ToolRegistry.toolsForCategory(categoryId) }
    var searchQuery by rememberSaveable(categoryId) { mutableStateOf("") }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
    }
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()

    val filteredTools = remember(categoryId, searchQuery) {
        ToolRegistry.searchTools(searchQuery, categoryId)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        AeroTopBar(
            title = categoryInfo?.name ?: "Category Tools",
            subtitle = "${allCategoryTools.size} ${if (allCategoryTools.size == 1) "TOOL" else "TOOLS"}",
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
                        text = "${allCategoryTools.size}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = AeroMonoFontFamily,
                            fontWeight = FontWeight.SemiBold
                        ),
                        color = palette.accent,
                        modifier = Modifier.testTag("category_tool_count")
                    )
                }
            }
        )

        if (categoryInfo == null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                AeroEmptyState(
                    icon = AeroVectors.Toolbox,
                    title = "Category not found",
                    message = "The requested tool category could not be located.",
                    actionLabel = "Go back",
                    onAction = onBackClick
                )
            }
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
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
                            category = categoryInfo.category,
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
                                    text = "CAT // ${categoryInfo.id.uppercase()}",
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
                                text = categoryInfo.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = palette.textPrimary,
                                modifier = Modifier.testTag("category_header_title")
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = categoryInfo.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = palette.textSecondary
                            )
                        }
                    }
                }
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                AeroSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search in ${categoryInfo.name}...",
                    inputTestTag = "category_search_input"
                )
            }

            item(span = { GridItemSpan(maxLineSpan) }) {
                AeroSectionHeader(
                    title = if (searchQuery.isBlank()) "All ${categoryInfo.name}" else "Matching Tools",
                    count = "${filteredTools.size}/${allCategoryTools.size}",
                    showAccentDot = true
                )
            }

            if (filteredTools.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    AeroEmptyState(
                        icon = AeroVectors.Search,
                        title = if (allCategoryTools.isEmpty()) {
                            "No tools in ${categoryInfo.name}"
                        } else {
                            "No matching tools"
                        },
                        message = if (allCategoryTools.isEmpty()) {
                            "Tools assigned to this category will appear here."
                        } else {
                            "Try another keyword or clear your search filter."
                        },
                        actionLabel = if (searchQuery.isNotBlank()) "Clear search" else null,
                        onAction = { searchQuery = "" }
                    )
                }
            } else {
                items(
                    items = filteredTools,
                    key = { it.id }
                ) { tool ->
                    CategoryToolGridCard(
                        tool = tool,
                        isFavorite = favoriteIds.contains(tool.id),
                        onToggleFavorite = { FavoritesRepository.toggleFavorite(context, tool.id) },
                        onClick = { onToolClick(tool) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryToolGridCard(
    tool: AeroToolItem,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    AeroCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 148.dp)
            .testTag("category_tool_card_${tool.id}"),
        cornerRadius = 16.dp,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                AeroToolIcon(
                    tool = tool.icon,
                    size = 42.dp,
                    cornerRadius = 12.dp
                )
                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = if (isFavorite) AeroVectors.FavoritesFilled else AeroVectors.FavoritesOutlined,
                        contentDescription = if (isFavorite) "Remove ${tool.name} from favorites" else "Pin ${tool.name} to favorites",
                        tint = if (isFavorite) palette.accent else palette.textSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column {
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tool.shortSubtitle.uppercase(),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = palette.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = palette.textSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
