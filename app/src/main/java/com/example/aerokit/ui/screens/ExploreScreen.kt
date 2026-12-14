package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import com.example.aerokit.ui.theme.LiquidGlassSearchBar

@Composable
fun ExploreScreen(
    onToolClick: (AeroToolItem) -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    val categories = remember { ToolRegistry.categories }
    val totalToolCount = remember { ToolRegistry.tools.size }
    val filteredTools = remember(searchQuery, selectedCategoryId) {
        ToolRegistry.searchTools(searchQuery, selectedCategoryId)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 20.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 124.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(
                text = "Explore tools",
                style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Everything you need, organized in one place.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(12.dp))
            LiquidGlassSearchBar(
                query = searchQuery,
                onQueryChange = { searchQuery = it },
                placeholder = "Search tools or categories...",
                inputTestTag = "explore_search_input"
            )
        }

        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    LiquidGlassChip(
                        label = "All ($totalToolCount)",
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    val count = remember(cat.id) { ToolRegistry.toolCountForCategory(cat.id) }
                    LiquidGlassChip(
                        label = "${cat.name} ($count)",
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                        }
                    )
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val activeName = selectedCategoryId?.let { ToolRegistry.categoryById(it)?.name } ?: "All tools"
                Text(
                    text = activeName,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "${filteredTools.size} tools",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (filteredTools.isEmpty()) {
            item {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true,
                    contentPadding = PaddingValues(28.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AeroToolIcon(
                            tool = AeroTool.TOOLBOX,
                            size = 52.dp,
                            cornerRadius = 16.dp
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No matching tools",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Try a different keyword or reset your filters.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        FilledTonalButton(
                            onClick = {
                                searchQuery = ""
                                selectedCategoryId = null
                            },
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Reset filters")
                        }
                    }
                }
            }
        } else {
            items(filteredTools, key = { it.id }) { tool ->
                val categoryTitle = remember(tool.categoryId) {
                    ToolRegistry.categoryById(tool.categoryId)?.name.orEmpty()
                }
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_tool_${tool.id}"),
                    cornerRadius = 20.dp,
                    onClick = { onToolClick(tool) },
                    contentPadding = PaddingValues(16.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        AeroToolIcon(
                            tool = tool.icon,
                            size = 44.dp,
                            cornerRadius = 14.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = tool.name,
                                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$categoryTitle · ${tool.description}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        AeroActionIcon(
                            vector = AeroVectors.ChevronRight,
                            contentDescription = "Open ${tool.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}
