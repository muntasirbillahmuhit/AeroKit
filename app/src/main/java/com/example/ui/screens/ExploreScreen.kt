package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme

@Composable
fun ExploreScreen(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val recents by vm.recentEntries.collectAsStateWithLifecycle()
    val activeIds by vm.activeToolIds.collectAsStateWithLifecycle()

    var query by remember { mutableStateOf("") }
    var selectedCat by remember { mutableStateOf<String?>(null) }

    val favoriteSet = remember(favorites) { favorites.toSet() }
    val openCounts = remember(recents) { recents.associate { it.toolId to it.openCount } }

    val isGrouped = query.isBlank() && selectedCat == null
    val filtered = remember(query, selectedCat) { ToolRegistry.exploreTools(query, selectedCat) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = if (isWide) 3 else 2
        val horizontalPad = if (isWide) 28.dp else 16.dp
        val filteredRows = remember(filtered, cols) { filtered.chunked(cols) }

        LazyColumn(
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(horizontal = horizontalPad, vertical = 18.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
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
            }

            item(key = "search") {
                AeroSearchBar(
                    query = query,
                    onQueryChange = { query = it },
                    placeholder = "Filter catalog by name or keyword…",
                )
            }

            item(key = "chips") {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                ) {
                    AeroChip("All (${ToolRegistry.TOOLS.size})", selectedCat == null, { selectedCat = null })
                    ToolRegistry.CATEGORIES.forEach { cat ->
                        AeroChip(
                            label = "${cat.name} (${ToolRegistry.toolCountForCategory(cat.id)})",
                            selected = selectedCat == cat.id,
                            onClick = { selectedCat = if (selectedCat == cat.id) null else cat.id },
                        )
                    }
                }
            }

            if (isGrouped) {
                items(items = ToolRegistry.CATEGORIES, key = { "cat_${it.id}" }) { cat ->
                    val catTools = ToolRegistry.toolsForCategory(cat.id)
                    val preview = remember(cat.id) { catTools.take(6) }
                    val previewRows = remember(preview, cols) { preview.chunked(cols) }
                    val hasOverflow = catTools.size > 6
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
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
                        previewRows.forEach { row ->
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
            } else {
                item(key = "filtered_header") {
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
                }
                if (filtered.isEmpty()) {
                    item(key = "empty") {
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
                    }
                } else {
                    items(
                        items = filteredRows,
                        key = { row -> "row_${row.joinToString("_") { it.id }}" },
                    ) { row ->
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
            item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }
}
