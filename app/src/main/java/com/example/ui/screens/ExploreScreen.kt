package com.example.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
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

    var query by rememberSaveable { mutableStateOf("") }
    var selectedCat by rememberSaveable { mutableStateOf<String?>(null) }

    val listState = rememberLazyListState()
    val chipRowState = rememberLazyListState()

    val isGrouped = query.isBlank() && selectedCat == null
    val filtered = remember(query, selectedCat) { ToolRegistry.exploreTools(query, selectedCat) }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = toolGridColumns(maxWidth)
        val horizontalPad = if (isWide) 28.dp else 16.dp
        val filteredRows = remember(filtered, cols) { filtered.chunked(cols) }

        LazyColumn(
            state = listState,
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
                LazyRow(
                    state = chipRowState,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item(key = "all") {
                        AeroChip("All", selectedCat == null, { selectedCat = null })
                    }
                    items(items = ToolRegistry.CATEGORIES, key = { it.id }) { cat ->
                        AeroChip(
                            label = cat.name,
                            selected = false,
                            onClick = { vm.openCategory(cat.id) },
                        )
                    }
                }
            }

            if (isGrouped) {
                items(items = ToolRegistry.CATEGORIES, key = { "cat_${it.id}" }) { cat ->
                    val catTools = ToolRegistry.toolsForCategory(cat.id)
                    val preview = remember(cat.id) { catTools.take(6) }
                    val previewRows = remember(preview, cols) { preview.chunked(cols) }
                    Column(
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(bottom = 6.dp),
                    ) {
                        AeroSectionHeader(
                            title = cat.name,
                            leadingIcon = categoryIcon(cat.id),
                            highlightCount = cat.id == ToolRegistry.CATEGORY_SENSORS,
                            modifier = Modifier.clickable { vm.openCategory(cat.id) },
                            trailing = {
                                Text(
                                    text = "See All",
                                    color = c.accent,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier
                                        .clickable { vm.openCategory(cat.id) }
                                        .padding(4.dp),
                                )
                            },
                        )
                        previewRows.forEach { row ->
                            key(row.joinToString("_") { it.id }) {
                                ToolCardGridRow(
                                    tools = row,
                                    columns = cols,
                                    onToolClick = { vm.openTool(it.id) },
                                    onToolLongClick = { vm.toggleFavorite(it.id) },
                                )
                            }
                        }
                    }
                }
            } else {
                item(key = "filtered_header") {
                    AeroSectionHeader(
                        title = selectedCat?.let { ToolRegistry.categoryById(it)?.name } ?: "Matching Tools",
                        leadingIcon = selectedCat?.let { categoryIcon(it) },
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
                        ToolCardGridRow(
                            tools = row,
                            columns = cols,
                            onToolClick = { vm.openTool(it.id) },
                            onToolLongClick = { vm.toggleFavorite(it.id) },
                        )
                    }
                }
            }
            item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }
}
