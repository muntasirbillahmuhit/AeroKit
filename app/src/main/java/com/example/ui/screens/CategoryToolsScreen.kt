package com.example.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.AeroCatalogToolCard
import com.example.ui.components.ToolScreenHeader
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@Composable
fun CategoryToolsScreen(vm: AeroViewModel, categoryId: String) {
    val c = AeroTheme.colors
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val activeIds by vm.activeToolIds.collectAsStateWithLifecycle()

    val listState = rememberLazyListState()
    val category = remember(categoryId) { ToolRegistry.categoryById(categoryId) }
    val tools = remember(categoryId) { ToolRegistry.toolsForCategory(categoryId) }
    val favoriteSet = remember(favorites) { favorites.toSet() }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val cols = if (maxWidth >= 680.dp) 3 else 2
        val rows = remember(tools, cols) { tools.chunked(cols) }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(16.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                ToolScreenHeader(
                    title = category?.name ?: "Category",
                    subtitle = null,
                    onBack = { vm.goBack() },
                )
            }
            if (!category?.description.isNullOrBlank()) {
                item(key = "description") {
                    Column {
                        Text(category!!.description, color = c.muted, fontFamily = AeroSans, fontSize = 13.5.sp)
                        Spacer(Modifier.height(4.dp))
                    }
                }
            }
            items(
                items = rows,
                key = { row -> "catrow_${row.joinToString("_") { it.id }}" },
            ) { row ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    row.forEach { tool ->
                        key(tool.id) {
                            AeroCatalogToolCard(
                                tool = tool,
                                isFavorite = tool.id in favoriteSet,
                                isActive = tool.id in activeIds,
                                onClick = { vm.openTool(tool.id) },
                                onLongClick = { vm.toggleFavorite(tool.id) },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
            item(key = "bottom_spacer") { Spacer(Modifier.height(12.dp)) }
        }
    }
}
