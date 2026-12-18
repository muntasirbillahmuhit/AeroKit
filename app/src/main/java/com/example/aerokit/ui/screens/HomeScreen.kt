package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import com.example.aerokit.ui.components.AeroCategoryItem
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroToolRow
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens

@Composable
fun HomeScreen(
    onNavigate: (String) -> Unit,
    favoriteTools: List<AeroToolItem> = emptyList(),
    recentTools: List<AeroToolItem> = emptyList()
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var searchQuery by rememberSaveable { mutableStateOf("") }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
        RecentToolsRepository.ensureLoaded(context)
    }

    val persistedFavoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val persistedRecentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()

    val resolvedFavorites = remember(favoriteTools, persistedFavoriteIds) {
        if (favoriteTools.isNotEmpty()) {
            favoriteTools
        } else {
            persistedFavoriteIds.mapNotNull { ToolRegistry.toolById(it) }
        }
    }
    val resolvedRecents = remember(recentTools, persistedRecentEntries) {
        if (recentTools.isNotEmpty()) {
            recentTools
        } else {
            persistedRecentEntries.take(8).mapNotNull { ToolRegistry.toolById(it.toolId) }
        }
    }

    val categories = remember { ToolRegistry.categories }
    val quickTools = remember { ToolRegistry.featuredTools }
    val totalToolCount = remember { ToolRegistry.tools.size }
    val categoryToolCounts = remember(categories) {
        categories.associate { it.id to ToolRegistry.toolCountForCategory(it.id) }
    }
    val categoryNamesById = remember(categories) {
        categories.associate { it.id to it.name }
    }

    val searchResults = remember(searchQuery) {
        if (searchQuery.isBlank()) {
            emptyList()
        } else {
            ToolRegistry.searchTools(searchQuery)
        }
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val contentWidth = maxWidth - 32.dp
        val categoryColumns = 3
        val quickColumns = if (contentWidth < 308.dp) 1 else 2

        val categoryRows = remember(categories, categoryColumns) {
            categories.chunked(categoryColumns)
        }
        val quickToolRows = remember(quickTools, quickColumns) {
            quickTools.chunked(quickColumns)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // A. Compact Top Header (52-60dp)
            item(key = "home_top_bar") {
                CompactHomeTopBar(
                    toolCount = totalToolCount,
                    onSettingsClick = { onNavigate(Screen.Settings.route) }
                )
            }

            // B. Compact Search Field
            item(key = "home_search_bar") {
                AeroSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search tools...",
                    inputTestTag = "home_search_input"
                )
            }

            if (searchQuery.isNotBlank()) {
                item(key = "home_search_header") {
                    AeroSectionHeader(
                        title = "Matching Tools",
                        count = "${searchResults.size}",
                        showAccentDot = searchResults.isNotEmpty()
                    )
                }

                if (searchResults.isEmpty()) {
                    item(key = "home_search_empty") {
                        AeroEmptyState(
                            icon = AeroVectors.Search,
                            title = "No tools match \"$searchQuery\"",
                            message = "Try another tool name or category keyword.",
                            actionLabel = "Clear search",
                            onAction = { searchQuery = "" },
                            modifier = Modifier.testTag("home_search_reset")
                        )
                    }
                } else {
                    item(key = "home_search_results_card") {
                        AeroCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Column {
                                searchResults.forEachIndexed { index, tool ->
                                    val catName = categoryNamesById[tool.categoryId].orEmpty()
                                    val isFav = persistedFavoriteIds.contains(tool.id)
                                    AeroToolRow(
                                        tool = tool,
                                        subtitle = if (catName.isNotBlank()) "$catName · ${tool.shortSubtitle}" else tool.shortSubtitle,
                                        isFavorite = isFav,
                                        onToggleFavorite = {
                                            FavoritesRepository.toggleFavorite(context, tool.id)
                                        },
                                        onClick = { onNavigate(tool.route) },
                                        modifier = Modifier.testTag("home_tool_${tool.id}")
                                    )
                                    if (index < searchResults.lastIndex) {
                                        AeroDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // C. Favorites Strip (shown ONLY when real persisted favorites exist)
                if (resolvedFavorites.isNotEmpty()) {
                    item(key = "home_favorites_header") {
                        AeroSectionHeader(
                            title = "Favorites",
                            count = "${resolvedFavorites.size}",
                            showAccentDot = true,
                            trailing = {
                                TextButton(
                                    onClick = { onNavigate(Screen.Favorites.route) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("home_favorites_see_all")
                                ) {
                                    Text(
                                        text = "See all",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontFamily = AeroMonoFontFamily,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        color = palette.accent
                                    )
                                }
                            }
                        )
                    }

                    item(key = "home_favorites_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                items = resolvedFavorites,
                                key = { "fav_${it.id}" }
                            ) { tool ->
                                CompactToolChipCard(
                                    tool = tool,
                                    testTag = "home_favorite_${tool.id}",
                                    onClick = { onNavigate(tool.route) }
                                )
                            }
                        }
                    }
                }

                // D. Categories Grid (3x3 symmetrical layout)
                item(key = "home_categories_header") {
                    AeroSectionHeader(
                        title = "Categories",
                        count = "${categories.size}/${totalToolCount}",
                        showAccentDot = true,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                items(
                    items = categoryRows,
                    key = { row -> "cat_row_${row.first().id}" }
                ) { rowCategories ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowCategories.forEach { categoryInfo ->
                            AeroCategoryItem(
                                categoryInfo = categoryInfo,
                                toolCount = categoryToolCounts[categoryInfo.id] ?: 0,
                                onClick = { onNavigate(categoryInfo.route) },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .testTag("category_${categoryInfo.id}")
                            )
                        }
                        repeat(categoryColumns - rowCategories.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // E. Quick Access Tools (2-column compact industrial grid)
                item(key = "home_quick_access_header") {
                    AeroSectionHeader(
                        title = "Quick Access",
                        modifier = Modifier.padding(top = 4.dp),
                        trailing = {
                            TextButton(
                                onClick = { onNavigate(Screen.Explore.route) },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("home_see_all_explore")
                            ) {
                                Text(
                                    text = "See all",
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontFamily = AeroMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = palette.accent
                                )
                            }
                        }
                    )
                }

                items(
                    items = quickToolRows,
                    key = { row -> "quick_row_${row.first().id}" }
                ) { rowTools ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        rowTools.forEach { tool ->
                            CompactQuickToolCard(
                                tool = tool,
                                modifier = Modifier.weight(1f),
                                onClick = { onNavigate(tool.route) }
                            )
                        }
                        repeat(quickColumns - rowTools.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // F. Recent Tools Strip (shown ONLY when real opened tool history exists)
                if (resolvedRecents.isNotEmpty()) {
                    item(key = "home_recent_header") {
                        AeroSectionHeader(
                            title = "Recent",
                            count = "${resolvedRecents.size}",
                            modifier = Modifier.padding(top = 4.dp),
                            trailing = {
                                TextButton(
                                    onClick = { onNavigate(Screen.History.route) },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Text(
                                        text = "History",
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

                    item(key = "home_recent_row") {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(
                                items = resolvedRecents,
                                key = { "recent_${it.id}" }
                            ) { tool ->
                                CompactToolChipCard(
                                    tool = tool,
                                    testTag = "home_recent_${tool.id}",
                                    onClick = { onNavigate(tool.route) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactHomeTopBar(
    toolCount: Int,
    onSettingsClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp, max = 60.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            AeroToolIcon(
                tool = AeroTool.TOOLBOX,
                size = 34.dp,
                iconSize = 18.dp,
                cornerRadius = 10.dp
            )
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "AeroKit",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.6.sp
                        ),
                        color = palette.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                }
                Text(
                    text = "$toolCount UTILITIES // READY",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = AeroMonoFontFamily,
                        fontSize = 9.5.sp,
                        letterSpacing = 1.sp
                    ),
                    color = palette.textSecondary,
                    maxLines = 1
                )
            }
        }

        IconButton(
            onClick = onSettingsClick,
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("home_settings_shortcut")
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(palette.surface)
                    .border(1.dp, palette.divider, RoundedCornerShape(10.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = AeroVectors.SettingsOutlined,
                    contentDescription = "Settings",
                    tint = palette.textPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun CompactQuickToolCard(
    tool: AeroToolItem,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(14.dp)

    Row(
        modifier = modifier
            .heightIn(min = 58.dp)
            .clip(shape)
            .background(palette.surface)
            .border(width = 1.dp, color = palette.divider, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 10.dp)
            .testTag("featured_${tool.id}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        AeroToolIcon(
            tool = tool.icon,
            size = 36.dp,
            iconSize = 18.dp,
            cornerRadius = 10.dp
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tool.name,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold
                ),
                color = palette.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(3.5.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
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
            }
        }
    }
}

@Composable
private fun CompactToolChipCard(
    tool: AeroToolItem,
    testTag: String,
    onClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(palette.surface)
            .border(width = 1.dp, color = palette.divider, shape = shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 8.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        AeroToolIcon(
            tool = tool.icon,
            size = 28.dp,
            iconSize = 15.dp,
            cornerRadius = 8.dp
        )
        Text(
            text = tool.name,
            style = MaterialTheme.typography.labelLarge.copy(
                fontSize = 12.5.sp,
                fontWeight = FontWeight.Medium
            ),
            color = palette.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
