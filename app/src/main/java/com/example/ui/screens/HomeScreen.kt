package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppTab
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@Composable
fun HomeScreen(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val favorites by vm.favoriteIds.collectAsState()
    val recents by vm.recentEntries.collectAsState()
    val sw by vm.stopwatch.collectAsState()
    val cd by vm.countdown.collectAsState()
    val pm by vm.pomodoro.collectAsState()

    var query by remember { mutableStateOf("") }
    var searchCatId by remember { mutableStateOf<String?>(null) }

    val activeIds = remember(sw.isRunning, cd.isRunning, pm.isRunning) {
        buildSet {
            if (sw.isRunning) add("stopwatch")
            if (cd.isRunning) add("countdown_timer")
            if (pm.isRunning) add("pomodoro_timer")
        }
    }
    val favoriteSet = remember(favorites) { favorites.toSet() }
    val favoriteTools = remember(favorites) { favorites.mapNotNull { ToolRegistry.toolById(it) } }
    val recentTools = remember(recents) { recents.take(8).mapNotNull { ToolRegistry.toolById(it.toolId) } }
    val openCounts = remember(recents) { recents.associate { it.toolId to it.openCount } }
    val quickTools = remember(recents) { vm.storage.resolveQuickAccessTools(recents, 6) }
    val hasPersonalized = recents.isNotEmpty()

    val allMatches = remember(query) { if (query.isNotBlank()) ToolRegistry.searchTools(query) else emptyList() }
    val matchingCats = remember(allMatches) {
        val counts = allMatches.groupingBy { it.categoryId }.eachCount()
        ToolRegistry.CATEGORIES.filter { counts.containsKey(it.id) }.map { it to counts[it.id]!! }
    }
    val effectiveCat = if (searchCatId != null && matchingCats.any { it.first.id == searchCatId }) searchCatId else null
    val searchResults = remember(allMatches, effectiveCat) {
        if (effectiveCat != null) allMatches.filter { it.categoryId == effectiveCat } else allMatches
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = if (isWide) 3 else 2

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = if (isWide) 28.dp else 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Compact Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!isWide) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(c.surface)
                                .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
                        ) {
                            Icon(Icons.Outlined.Build, contentDescription = null, tint = c.ink, modifier = Modifier.size(20.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "AeroKit",
                                color = c.ink,
                                fontFamily = AeroDot,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isWide) 28.sp else 24.sp,
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(modifier = Modifier.size(8.dp).clip(CircleShape).background(c.accent))
                        }
                        Text(
                            text = "${ToolRegistry.TOOLS.size} UTILITIES · ${ToolRegistry.CATEGORIES.size} CATEGORIES READY",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.8.sp,
                        )
                    }
                }
                if (!isWide) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface)
                            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                            .clickable { vm.navigateTab(AppTab.SETTINGS) }
                            .testTag("home_settings_button"),
                    ) {
                        Icon(Icons.Outlined.Settings, contentDescription = "Open Settings", tint = c.ink, modifier = Modifier.size(20.dp))
                    }
                }
            }

            // Search Bar
            AeroSearchBar(
                query = query,
                onQueryChange = {
                    query = it
                    if (it.isBlank()) searchCatId = null
                },
                placeholder = "Search tools, converters, sensors, DNS, PDF…",
            )

            if (query.isNotBlank()) {
                if (matchingCats.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        AeroChip("All (${allMatches.size})", effectiveCat == null, { searchCatId = null })
                        matchingCats.forEach { (cat, cnt) ->
                            AeroChip("${cat.name} ($cnt)", effectiveCat == cat.id, {
                                searchCatId = if (effectiveCat == cat.id) null else cat.id
                            })
                        }
                    }
                }

                AeroSectionHeader("Matching Tools", count = "${searchResults.size}", showAccentDot = searchResults.isNotEmpty())

                if (searchResults.isEmpty()) {
                    AeroEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No tools match \"$query\"",
                        message = "Try another keyword such as calculator, PDF, QR, DNS, weather, or compass.",
                        actionLabel = "Clear Search",
                        onAction = {
                            query = ""
                            searchCatId = null
                        },
                    )
                } else {
                    AeroCard(contentPadding = PaddingValues(0.dp)) {
                        searchResults.forEachIndexed { idx, tool ->
                            val catName = ToolRegistry.categoryById(tool.categoryId)?.name.orEmpty()
                            AeroToolRow(
                                tool = tool,
                                subtitle = if (catName.isNotEmpty()) "$catName · ${tool.shortSubtitle}" else tool.shortSubtitle,
                                isFavorite = tool.id in favoriteSet,
                                onToggleFavorite = { vm.toggleFavorite(tool.id) },
                                onClick = { vm.openTool(tool.id) },
                            )
                            if (idx < searchResults.lastIndex) HorizontalDivider(color = c.divider)
                        }
                    }
                }
            } else {
                // Favorites strip
                if (favoriteTools.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AeroSectionHeader(
                            title = "Favorites",
                            count = "${favoriteTools.size}",
                            showAccentDot = true,
                            trailing = {
                                Text(
                                    text = "See All",
                                    color = c.accent,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.clickable { vm.navigateTab(AppTab.FAVORITES) }.padding(4.dp),
                                )
                            },
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            favoriteTools.forEach { tool ->
                                val isAct = tool.id in activeIds
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.surface)
                                        .border(1.dp, if (isAct) c.accent.copy(alpha = 0.6f) else c.divider, RoundedCornerShape(12.dp))
                                        .clickable { vm.openTool(tool.id) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(tool.name, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 13.sp)
                                    if (isAct) {
                                        Spacer(Modifier.width(8.dp))
                                        Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(c.accent))
                                    }
                                }
                            }
                        }
                    }
                }

                // Quick Access Grid
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AeroSectionHeader(
                        title = "Quick Access",
                        count = if (hasPersonalized) "Most Used" else "2×3",
                        showAccentDot = true,
                        highlightCount = hasPersonalized,
                        trailing = {
                            Text(
                                text = "See All",
                                color = c.accent,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                modifier = Modifier.clickable { vm.navigateTab(AppTab.EXPLORE) }.padding(4.dp),
                            )
                        },
                    )
                    quickTools.chunked(cols).forEach { row ->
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
                }

                // Recent Strip
                if (recentTools.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AeroSectionHeader(
                            title = "Recent",
                            count = "${recentTools.size}",
                            trailing = {
                                Text(
                                    text = "History",
                                    color = c.muted,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier.clickable { vm.navigateTab(AppTab.HISTORY) }.padding(4.dp),
                                )
                            },
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            recentTools.forEach { tool ->
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .heightIn(min = 44.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(c.surface)
                                        .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                                        .clickable { vm.openTool(tool.id) }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                ) {
                                    Text(tool.name, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.Medium, fontSize = 12.5.sp)
                                }
                            }
                        }
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
