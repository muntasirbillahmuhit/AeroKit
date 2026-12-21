package com.example.aerokit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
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
import com.example.aerokit.ui.components.AeroCatalogToolCard
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroGroupedToolRowItem
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.CATALOG_GRID_COLUMNS
import com.example.aerokit.ui.components.CATALOG_SECTION_PREVIEW_LIMIT
import com.example.aerokit.ui.components.DashboardSpotlightSection
import com.example.aerokit.ui.components.rememberActiveToolIds
import com.example.aerokit.ui.components.resolveToolBadge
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
    val activeToolIds = rememberActiveToolIds()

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
    val spotlightQrScanner = remember { ToolRegistry.toolById("qr_scanner") }
    val spotlightConverter = remember { ToolRegistry.toolById("length_converter") }
    val spotlightCompass = remember { ToolRegistry.toolById("compass") }
    val quickTools = remember(persistedRecentEntries) {
        RecentToolsRepository.resolveQuickAccessTools(
            persistedRecentEntries,
            maxCount = CATALOG_SECTION_PREVIEW_LIMIT
        )
    }
    val openCountByToolId = remember(persistedRecentEntries) {
        persistedRecentEntries.associate { it.toolId to it.openCount }
    }
    val hasPersonalizedQuickAccess = persistedRecentEntries.isNotEmpty()
    val totalToolCount = remember { ToolRegistry.tools.size }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        val quickColumns = CATALOG_GRID_COLUMNS

        val quickToolRows = remember(quickTools, quickColumns) {
            quickTools.chunked(quickColumns)
        }

        val isGroupedSearch = searchQuery.isNotBlank() && searchResults.isNotEmpty()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 6.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(if (isGroupedSearch) 0.dp else 12.dp)
        ) {
            // A. Compact Top Header (52-60dp)
            item(key = "home_top_bar") {
                Box(modifier = Modifier.padding(bottom = if (isGroupedSearch) 12.dp else 0.dp)) {
                    CompactHomeTopBar(
                        toolCount = totalToolCount,
                        onSettingsClick = { onNavigate(Screen.Settings.route) }
                    )
                }
            }

            // B. Compact Search Field
            item(key = "home_search_bar") {
                Box(modifier = Modifier.padding(bottom = if (isGroupedSearch) 12.dp else 0.dp)) {
                    AeroSearchBar(
                        query = searchQuery,
                        onQueryChange = { searchQuery = it },
                        placeholder = "Search tools...",
                        inputTestTag = "home_search_input"
                    )
                }
            }

            if (searchQuery.isNotBlank()) {
                item(key = "home_search_header") {
                    AeroSectionHeader(
                        title = "Matching Tools",
                        count = "${searchResults.size}",
                        showAccentDot = searchResults.isNotEmpty(),
                        modifier = Modifier.padding(bottom = if (isGroupedSearch) 12.dp else 0.dp)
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
                    itemsIndexed(
                        items = searchResults,
                        key = { _, tool -> "search_${tool.id}" }
                    ) { index, tool ->
                        val catName = categoryNamesById[tool.categoryId].orEmpty()
                        val isFav = persistedFavoriteIds.contains(tool.id)
                        AeroGroupedToolRowItem(
                            tool = tool,
                            isFirst = index == 0,
                            isLast = index == searchResults.lastIndex,
                            subtitle = if (catName.isNotBlank()) "$catName · ${tool.shortSubtitle}" else tool.shortSubtitle,
                            isFavorite = isFav,
                            onToggleFavorite = {
                                FavoritesRepository.toggleFavorite(context, tool.id)
                            },
                            onClick = { onNavigate(tool.route) },
                            rowModifier = Modifier.testTag("home_tool_${tool.id}")
                        )
                    }
                }
            } else {
                // C. Material 3 Essential Tools Spotlight (QR Scanner, Unit Converter, Compass)
                item(key = "home_spotlight_header") {
                    AeroSectionHeader(
                        title = "Essential Tools",
                        count = "3",
                        showAccentDot = true,
                        highlightCount = true
                    )
                }

                item(key = "home_spotlight_bento") {
                    DashboardSpotlightSection(
                        primaryTool = spotlightQrScanner,
                        secondaryLeftTool = spotlightConverter,
                        secondaryRightTool = spotlightCompass,
                        activeToolIds = activeToolIds,
                        favoriteIds = remember(persistedFavoriteIds) { persistedFavoriteIds.toSet() },
                        onToolClick = { tool -> onNavigate(tool.route) }
                    )
                }

                // D. Favorites Strip (shown ONLY when real persisted favorites exist)
                if (resolvedFavorites.isNotEmpty()) {
                    item(key = "home_favorites_header") {
                        AeroSectionHeader(
                            title = "Favorites",
                            count = "${resolvedFavorites.size}",
                            showAccentDot = true,
                            modifier = Modifier.padding(top = 6.dp),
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
                                    isActive = tool.id in activeToolIds,
                                    testTag = "home_favorite_${tool.id}",
                                    onClick = { onNavigate(tool.route) }
                                )
                            }
                        }
                    }
                }

                // D. Quick Access Tools (strict 2x3 catalog grid with uniform card heights & badges)
                item(key = "home_quick_access_header") {
                    AeroSectionHeader(
                        title = "Quick Access",
                        count = if (hasPersonalizedQuickAccess) "MOST USED" else "2×3",
                        showAccentDot = true,
                        highlightCount = hasPersonalizedQuickAccess,
                        modifier = Modifier.padding(top = 6.dp),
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
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowTools.forEach { tool ->
                            val isFav = persistedFavoriteIds.contains(tool.id)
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
                                onClick = { onNavigate(tool.route) },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("featured_${tool.id}")
                            )
                        }
                        repeat(quickColumns - rowTools.size) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }

                // E. Recent Tools Strip (shown ONLY when real opened tool history exists)
                if (resolvedRecents.isNotEmpty()) {
                    item(key = "home_recent_header") {
                        AeroSectionHeader(
                            title = "Recent",
                            count = "${resolvedRecents.size}",
                            modifier = Modifier.padding(top = 6.dp),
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
                                    isActive = tool.id in activeToolIds,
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
private fun CompactToolChipCard(
    tool: AeroToolItem,
    testTag: String,
    isActive: Boolean = false,
    onClick: () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(12.dp)

    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(shape)
            .background(palette.surface)
            .border(
                width = 1.dp,
                color = if (isActive) palette.accent.copy(alpha = 0.55f) else palette.divider,
                shape = shape
            )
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
            cornerRadius = 8.dp,
            selected = isActive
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
        if (isActive) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }
    }
}
