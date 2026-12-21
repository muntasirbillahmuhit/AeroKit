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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.SpeedTestHistoryRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroCatalogToolCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDialog
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroPrimaryButton
import com.example.aerokit.ui.components.AeroSecondaryButton
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroToolCard
import com.example.aerokit.ui.components.AeroToolRow
import com.example.aerokit.ui.components.AeroTopBar
import com.example.aerokit.ui.components.CATALOG_GRID_COLUMNS
import com.example.aerokit.ui.components.rememberActiveToolIds
import com.example.aerokit.ui.components.resolveToolBadge
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeSwitcherCard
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
            TopTabHeader(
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

private enum class HistoryFilter(val label: String) {
    RECENT_TOOLS("Recent Tools"),
    SPEED_TESTS("Speed Tests")
}

@Composable
fun HistoryScreen(
    onToolClick: (AeroToolItem) -> Unit = {},
    onExploreClick: () -> Unit = {},
    onBackClick: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var showClearConfirm by remember { mutableStateOf(false) }
    var selectedFilter by rememberSaveable { mutableStateOf(HistoryFilter.RECENT_TOOLS) }

    LaunchedEffect(context) {
        RecentToolsRepository.ensureLoaded(context)
        SpeedTestHistoryRepository.ensureLoaded(context)
    }

    val recentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()
    val speedRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()

    val resolvedRecentItems = remember(recentEntries) {
        recentEntries.mapNotNull { entry ->
            ToolRegistry.toolById(entry.toolId)?.let { tool -> entry to tool }
        }
    }
    val groupedRecents = remember(resolvedRecentItems) {
        val now = System.currentTimeMillis()
        resolvedRecentItems.groupBy { (entry, _) ->
            RecentToolsRepository.groupLabel(entry.timestampMillis, now)
        }
    }

    val activeFilter = if (selectedFilter == HistoryFilter.SPEED_TESTS && speedRecords.isEmpty() && resolvedRecentItems.isNotEmpty()) {
        HistoryFilter.RECENT_TOOLS
    } else if (selectedFilter == HistoryFilter.RECENT_TOOLS && resolvedRecentItems.isEmpty() && speedRecords.isNotEmpty()) {
        HistoryFilter.SPEED_TESTS
    } else {
        selectedFilter
    }

    val hasAnyActivity = resolvedRecentItems.isNotEmpty() || speedRecords.isNotEmpty()

    if (showClearConfirm) {
        AeroDialog(onDismissRequest = { showClearConfirm = false }) {
            Text(
                text = "Clear Activity History?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This clears your recently opened tool timeline and saved speed test measurements.",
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
                        RecentToolsRepository.clearHistory(context)
                        SpeedTestHistoryRepository.clearHistory(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear History")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .navigationBarsPadding()
    ) {
        AeroTopBar(
            title = "History",
            subtitle = if (!hasAnyActivity) {
                "ACTIVITY LOG"
            } else {
                "${resolvedRecentItems.size} TOOLS · ${speedRecords.size} SPEED RUNS"
            },
            tool = AeroTool.HISTORY,
            onBackClick = onBackClick,
            actions = {
                if (hasAnyActivity) {
                    TextButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("history_clear_button")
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

        if (resolvedRecentItems.isNotEmpty() && speedRecords.isNotEmpty()) {
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HistoryFilter.entries.forEach { filter ->
                    AeroChip(
                        label = filter.label,
                        selected = activeFilter == filter,
                        onClick = { selectedFilter = filter },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (!hasAnyActivity) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                AeroEmptyState(
                    icon = AeroVectors.History,
                    title = "No recent activity",
                    message = "Tools you open and completed speed tests will be logged here automatically.",
                    actionLabel = "Explore Tools",
                    onAction = onExploreClick,
                    modifier = Modifier.testTag("history_empty_state")
                )
            }
        } else if (activeFilter == HistoryFilter.SPEED_TESTS && speedRecords.isNotEmpty()) {
            SpeedTestHistoryPanel(
                records = speedRecords,
                onDeleteRecord = { SpeedTestHistoryRepository.deleteRecord(context, it) },
                onClearHistory = { SpeedTestHistoryRepository.clearHistory(context) },
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(top = 10.dp, bottom = 24.dp)
            )
        } else {
            val orderedGroups = listOf("TODAY", "YESTERDAY", "EARLIER").filter {
                groupedRecents[it]?.isNotEmpty() == true
            }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                orderedGroups.forEach { groupLabel ->
                    val itemsInGroup = groupedRecents[groupLabel].orEmpty()
                    item(key = "group_header_$groupLabel") {
                        AeroSectionHeader(
                            title = groupLabel,
                            count = "${itemsInGroup.size}",
                            showAccentDot = groupLabel == "TODAY"
                        )
                    }
                    item(key = "group_card_$groupLabel") {
                        AeroCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 16.dp,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Column {
                                itemsInGroup.forEachIndexed { idx, (entry, tool) ->
                                    val timeStr = RecentToolsRepository.formatMinimalTimestamp(entry.timestampMillis)
                                    AeroToolRow(
                                        tool = tool,
                                        subtitle = timeStr,
                                        onClick = { onToolClick(tool) },
                                        trailingAction = {
                                            AeroActionIcon(
                                                vector = AeroVectors.Close,
                                                contentDescription = "Remove ${tool.name} from history",
                                                tint = palette.textSecondary,
                                                onClick = {
                                                    RecentToolsRepository.removeEntry(context, tool.id)
                                                }
                                            )
                                        },
                                        modifier = Modifier.testTag("history_tool_${tool.id}")
                                    )
                                    if (idx < itemsInGroup.lastIndex) {
                                        AeroDivider()
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun SettingsScreen(
    onOpenHistory: () -> Unit = {}
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var showAboutDialog by remember { mutableStateOf(false) }
    var showClearFavoritesDialog by remember { mutableStateOf(false) }
    var showClearHistoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
        RecentToolsRepository.ensureLoaded(context)
        SpeedTestHistoryRepository.ensureLoaded(context)
    }

    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()
    val recentEntries by RecentToolsRepository.entriesFlow.collectAsStateWithLifecycle()
    val speedRecords by SpeedTestHistoryRepository.recordsFlow.collectAsStateWithLifecycle()

    if (showAboutDialog) {
        AeroDialog(onDismissRequest = { showAboutDialog = false }) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                AeroToolIcon(tool = AeroTool.TOOLBOX, size = 44.dp, cornerRadius = 12.dp)
                Column {
                    Text(
                        text = "AeroKit",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = AeroDotMatrixFontFamily,
                            fontWeight = FontWeight.Bold
                        ),
                        color = palette.textPrimary
                    )
                    Text(
                        text = "VERSION 1.0.0",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                        color = palette.textSecondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = "Includes ${ToolRegistry.tools.size} offline-ready utilities across ${ToolRegistry.categories.size} categories engineered in monochrome industrial style.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            AeroPrimaryButton(
                onClick = { showAboutDialog = false },
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close")
            }
        }
    }

    if (showClearFavoritesDialog) {
        AeroDialog(onDismissRequest = { showClearFavoritesDialog = false }) {
            Text(
                text = "Clear Pinned Favorites?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This removes all ${favoriteIds.size} pinned favorite tools from local preferences.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearFavoritesDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearFavoritesDialog = false
                        FavoritesRepository.clearAll(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear")
                }
            }
        }
    }

    if (showClearHistoryDialog) {
        AeroDialog(onDismissRequest = { showClearHistoryDialog = false }) {
            Text(
                text = "Clear Activity History?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "This clears ${recentEntries.size} recent tool logs and ${speedRecords.size} speed test records.",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textSecondary
            )
            Spacer(modifier = Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                AeroSecondaryButton(
                    onClick = { showClearHistoryDialog = false },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancel")
                }
                AeroPrimaryButton(
                    onClick = {
                        showClearHistoryDialog = false
                        RecentToolsRepository.clearHistory(context)
                        SpeedTestHistoryRepository.clearHistory(context)
                    },
                    useAccent = true,
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Clear")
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
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_header") {
            TopTabHeader(
                title = "Settings",
                subtitle = "SYSTEM & APPEARANCE"
            )
        }

        item(key = "settings_appearance_header") {
            AeroSectionHeader(title = "Appearance", showAccentDot = true)
        }

        item(key = "settings_theme_card") {
            AeroThemeSwitcherCard()
        }

        item(key = "settings_data_header") {
            AeroSectionHeader(title = "Data & History")
        }

        item(key = "settings_data_card") {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(onClick = onOpenHistory)
                            .padding(vertical = 4.dp)
                            .testTag("settings_open_history"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AeroToolIcon(tool = AeroTool.HISTORY, size = 38.dp, cornerRadius = 11.dp)
                            Column {
                                Text(
                                    text = "Activity History",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = if (recentEntries.isEmpty() && speedRecords.isEmpty()) {
                                        "View recent tools and speed runs"
                                    } else {
                                        "${recentEntries.size} recent · ${speedRecords.size} speed runs"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                    color = palette.textSecondary
                                )
                            }
                        }
                        Icon(
                            imageVector = AeroVectors.ChevronRight,
                            contentDescription = "Open History",
                            tint = palette.textSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    AeroDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Pinned Favorites",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${favoriteIds.size} saved ${if (favoriteIds.size == 1) "tool" else "tools"}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        AeroSecondaryButton(
                            onClick = { showClearFavoritesDialog = true },
                            enabled = favoriteIds.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_clear_favorites_button")
                        ) {
                            Text("Clear")
                        }
                    }

                    AeroDivider()

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Clear History Data",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${recentEntries.size} recent · ${speedRecords.size} speed runs",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                        AeroSecondaryButton(
                            onClick = { showClearHistoryDialog = true },
                            enabled = recentEntries.isNotEmpty() || speedRecords.isNotEmpty(),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("settings_clear_history_button")
                        ) {
                            Text("Clear")
                        }
                    }
                }
            }
        }

        item(key = "settings_app_header") {
            AeroSectionHeader(title = "Application")
        }

        item(key = "settings_about_card") {
            AeroCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 18.dp,
                onClick = { showAboutDialog = true },
                contentPadding = PaddingValues(16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AeroToolIcon(tool = AeroTool.DEVICE_INFO, size = 40.dp, cornerRadius = 12.dp)
                        Column {
                            Text(
                                text = "About AeroKit",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = palette.textPrimary
                            )
                            Text(
                                text = "${ToolRegistry.tools.size} tools · ${ToolRegistry.categories.size} categories",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = AeroMonoFontFamily),
                                color = palette.textSecondary
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(palette.surfaceSecondary)
                            .border(1.dp, palette.divider, RoundedCornerShape(8.dp))
                    ) {
                        Text(
                            text = "v1.0.0",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = palette.textPrimary,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TopTabHeader(
    title: String,
    subtitle: String,
    trailing: (@Composable () -> Unit)? = null
) {
    val palette = AeroThemeTokens.palette
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall.copy(
                        fontFamily = AeroDotMatrixFontFamily,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.6.sp
                    ),
                    color = palette.textPrimary
                )
                Box(
                    modifier = Modifier
                        .size(6.dp)
                        .clip(CircleShape)
                        .background(palette.accent)
                )
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = AeroMonoFontFamily,
                    letterSpacing = 0.8.sp
                ),
                color = palette.textSecondary
            )
        }
        if (trailing != null) {
            trailing()
        }
    }
}
