package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroCard
import com.example.aerokit.ui.components.AeroChip
import com.example.aerokit.ui.components.AeroDivider
import com.example.aerokit.ui.components.AeroEmptyState
import com.example.aerokit.ui.components.AeroSearchBar
import com.example.aerokit.ui.components.AeroSectionHeader
import com.example.aerokit.ui.components.AeroToolRow
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.AeroDotMatrixFontFamily
import com.example.aerokit.ui.theme.AeroMonoFontFamily
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.QuickThemeSwitcherButton

@Composable
fun ExploreScreen(
    onToolClick: (AeroToolItem) -> Unit
) {
    val context = LocalContext.current
    val palette = AeroThemeTokens.palette
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable { mutableStateOf<String?>(null) }

    LaunchedEffect(context) {
        FavoritesRepository.ensureLoaded(context)
    }
    val favoriteIds by FavoritesRepository.favoriteIdsFlow.collectAsStateWithLifecycle()

    val categories = remember { ToolRegistry.categories }
    val totalToolCount = remember { ToolRegistry.tools.size }
    val filteredTools = remember(searchQuery, selectedCategoryId) {
        ToolRegistry.searchTools(searchQuery, selectedCategoryId)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "explore_header") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Explore",
                            style = MaterialTheme.typography.headlineSmall.copy(
                                fontFamily = AeroDotMatrixFontFamily,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.5.sp
                            ),
                            color = palette.textPrimary
                        )
                        Text(
                            text = "$totalToolCount TOOLS · ${categories.size} CATEGORIES",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = AeroMonoFontFamily,
                                letterSpacing = 0.8.sp
                            ),
                            color = palette.textSecondary
                        )
                    }
                    QuickThemeSwitcherButton(tint = palette.textPrimary)
                }

                AeroSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search tools or categories...",
                    inputTestTag = "explore_search_input"
                )
            }
        }

        item(key = "explore_filters") {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    AeroChip(
                        label = "All ($totalToolCount)",
                        selected = selectedCategoryId == null,
                        onClick = { selectedCategoryId = null }
                    )
                }
                items(categories, key = { it.id }) { cat ->
                    val count = remember(cat.id) { ToolRegistry.toolCountForCategory(cat.id) }
                    AeroChip(
                        label = "${cat.name} ($count)",
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            selectedCategoryId = if (selectedCategoryId == cat.id) null else cat.id
                        }
                    )
                }
            }
        }

        item(key = "explore_section_title") {
            val activeName = selectedCategoryId?.let { ToolRegistry.categoryById(it)?.name } ?: "All Tools"
            AeroSectionHeader(
                title = activeName,
                count = "${filteredTools.size}",
                showAccentDot = selectedCategoryId != null
            )
        }

        if (filteredTools.isEmpty()) {
            item(key = "explore_empty") {
                AeroEmptyState(
                    icon = AeroVectors.Search,
                    title = "No matching tools",
                    message = "Try a different keyword or reset your filters.",
                    actionLabel = "Reset filters",
                    onAction = {
                        searchQuery = ""
                        selectedCategoryId = null
                    }
                )
            }
        } else {
            item(key = "explore_list_container") {
                AeroCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 16.dp,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Column {
                        filteredTools.forEachIndexed { index, tool ->
                            val categoryTitle = remember(tool.categoryId) {
                                ToolRegistry.categoryById(tool.categoryId)?.name.orEmpty()
                            }
                            AeroToolRow(
                                tool = tool,
                                subtitle = "$categoryTitle · ${tool.shortSubtitle}",
                                isFavorite = favoriteIds.contains(tool.id),
                                onToggleFavorite = {
                                    FavoritesRepository.toggleFavorite(context, tool.id)
                                },
                                onClick = { onToolClick(tool) },
                                modifier = Modifier.testTag("explore_tool_${tool.id}")
                            )
                            if (index < filteredTools.lastIndex) {
                                AeroDivider()
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
            }
        }
    }
}
