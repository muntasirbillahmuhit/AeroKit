package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme

@Composable
fun ExploreScreen(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val favorites by vm.favoriteIds.collectAsState()
    val recents by vm.recentEntries.collectAsState()
    val sw by vm.stopwatch.collectAsState()
    val cd by vm.countdown.collectAsState()
    val pm by vm.pomodoro.collectAsState()

    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<String?>(null) }

    val favoriteSet = remember(favorites) { favorites.toSet() }
    val openCounts = remember(recents) { recents.associate { it.toolId to it.openCount } }
    val activeIds = remember(sw.isRunning, cd.isRunning, pm.isRunning) {
        buildSet {
            if (sw.isRunning) add("stopwatch")
            if (cd.isRunning) add("countdown_timer")
            if (pm.isRunning) add("pomodoro_timer")
        }
    }

    val isGrouped = query.isBlank() && selectedCat == null
    val filtered = remember(query, selectedCat) { ToolRegistry.exploreTools(query, selectedCat) }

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
            Column {
                Text("Explore", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = if (isWide) 28.sp else 24.sp)
                Text(
                    "${ToolRegistry.TOOLS.size} TOOLS ACROSS ${ToolRegistry.CATEGORIES.size} CATEGORIES",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 10.5.sp,
                    letterSpacing = 0.8.sp,
                )
            }

            AeroSearchBar(
                query = query,
                onQueryChange = { query = it },
                placeholder = "Filter catalog by name or keyword…",
            )

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                AeroChip("All (${ToolRegistry.TOOLS.size})", selectedCat == null, { selectedCat = null })
                ToolRegistry.CATEGORIES.forEach { cat ->
                    AeroChip(
                        label = "${cat.name} (${ToolRegistry.toolsForCategory(cat.id).size})",
                        selected = selectedCat == cat.id,
                        onClick = { selectedCat = if (selectedCat == cat.id) null else cat.id },
                    )
                }
            }

            if (isGrouped) {
                ToolRegistry.CATEGORIES.forEach { cat ->
                    val catTools = ToolRegistry.toolsForCategory(cat.id)
                    val preview = catTools.take(6)
                    val hasOverflow = catTools.size > 6
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AeroSectionHeader(
                            title = cat.name,
                            count = if (hasOverflow) "${preview.size}/${catTools.size}" else "${catTools.size}",
                            leadingIcon = categoryIcon(cat.id),
                            showAccentDot = cat.id == ToolRegistry.CATEGORY_SENSORS,
                            highlightCount = cat.id == ToolRegistry.CATEGORY_SENSORS,
                            trailing = if (hasOverflow) {
                                {
                                    Text(
                                        text = "All ${catTools.size}",
                                        color = c.accent,
                                        fontFamily = AeroMono,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 11.5.sp,
                                        modifier = Modifier.clickable { selectedCat = cat.id }.padding(4.dp),
                                    )
                                }
                            } else null,
                        )
                        preview.chunked(cols).forEach { row ->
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
                    Spacer(Modifier.height(6.dp))
                }
            } else {
                AeroSectionHeader(
                    title = selectedCat?.let { ToolRegistry.categoryById(it)?.name } ?: "Matching Tools",
                    count = "${filtered.size}",
                    leadingIcon = selectedCat?.let { categoryIcon(it) },
                    showAccentDot = selectedCat != null,
                    highlightCount = selectedCat != null,
                    trailing = {
                        Text(
                            text = "Clear",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            modifier = Modifier.clickable {
                                query = ""
                                selectedCat = null
                            }.padding(4.dp),
                        )
                    },
                )
                if (filtered.isEmpty()) {
                    AeroEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No matching tools",
                        message = "Reset filters or try searching with a broader term.",
                        actionLabel = "Reset Filters",
                        onAction = {
                            query = ""
                            selectedCat = null
                        },
                    )
                } else {
                    filtered.chunked(cols).forEach { row ->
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
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
