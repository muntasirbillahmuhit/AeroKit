package com.example.aerokit.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroActionIcon
import com.example.aerokit.ui.icons.AeroCategoryIcon
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.icons.AeroToolIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassSearchBar
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.ui.theme.QuickThemeSwitcherButton
import kotlinx.coroutines.delay

@Composable
fun CategoryToolsScreen(
    categoryId: String,
    onToolClick: (AeroToolItem) -> Unit,
    onBackClick: () -> Unit
) {
    val categoryInfo = remember(categoryId) { ToolRegistry.categoryById(categoryId) }
    val allCategoryTools = remember(categoryId) { ToolRegistry.toolsForCategory(categoryId) }
    var searchQuery by rememberSaveable(categoryId) { mutableStateOf("") }

    val filteredTools = remember(categoryId, searchQuery) {
        ToolRegistry.searchTools(searchQuery, categoryId)
    }

    val darkTheme = LocalAeroDarkTheme.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        // Floating Liquid Glass Top Header
        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            cornerRadius = 22.dp,
            elevated = true,
            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AeroActionIcon(
                    vector = AeroVectors.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("category_back_button"),
                    onClick = onBackClick
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = categoryInfo?.name ?: "Category Tools",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = "${allCategoryTools.size} ${if (allCategoryTools.size == 1) "tool" else "tools"}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .testTag("category_tool_count")
                    )
                }
                QuickThemeSwitcherButton(
                    testTag = "category_theme_switcher_button"
                )
            }
        }

        if (categoryInfo == null) {
            CategoryEmptyState(
                title = "Category not found",
                subtitle = "The requested tool category could not be located.",
                actionLabel = "Go back",
                onAction = onBackClick,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp)
            )
            return@Column
        }

        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = 152.dp),
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 40.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Frosted Category Hero Banner
            item(span = { GridItemSpan(maxLineSpan) }) {
                val cat = categoryInfo.category
                val accentTint = if (darkTheme) cat.darkTint else cat.lightTint

                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 24.dp,
                    elevated = true,
                    tintColor = accentTint,
                    contentPadding = PaddingValues(20.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        AeroCategoryIcon(
                            category = cat,
                            size = 56.dp,
                            cornerRadius = 17.dp
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = categoryInfo.name,
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("category_header_title")
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = categoryInfo.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "${allCategoryTools.size} ready-to-use tools",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = accentTint
                            )
                        }
                    }
                }
            }

            // Floating Glass Search Bar within Category
            item(span = { GridItemSpan(maxLineSpan) }) {
                LiquidGlassSearchBar(
                    query = searchQuery,
                    onQueryChange = { searchQuery = it },
                    placeholder = "Search in ${categoryInfo.name}...",
                    inputTestTag = "category_search_input"
                )
            }

            // Section Title + Filtered Count
            item(span = { GridItemSpan(maxLineSpan) }) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (searchQuery.isBlank()) "All ${categoryInfo.name}" else "Matching tools",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${filteredTools.size} of ${allCategoryTools.size}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Empty State or Staggered Liquid Glass Tool Grid
            if (filteredTools.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    CategoryEmptyState(
                        title = if (allCategoryTools.isEmpty()) {
                            "No tools in ${categoryInfo.name}"
                        } else {
                            "No matching tools"
                        },
                        subtitle = if (allCategoryTools.isEmpty()) {
                            "Tools assigned to this category will appear here."
                        } else {
                            "Try another keyword or clear your search filter."
                        },
                        actionLabel = if (searchQuery.isNotBlank()) "Clear search" else null,
                        onAction = { searchQuery = "" },
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 12.dp)
                    )
                }
            } else {
                itemsIndexed(
                    items = filteredTools,
                    key = { _, item -> item.id }
                ) { index, tool ->
                    CategoryToolGridCard(
                        tool = tool,
                        index = index,
                        onClick = { onToolClick(tool) }
                    )
                }
            }
        }
    }
}

@Composable
private fun CategoryToolGridCard(
    tool: AeroToolItem,
    index: Int,
    onClick: () -> Unit
) {
    var visible by remember(tool.id) { mutableStateOf(false) }

    LaunchedEffect(tool.id) {
        delay((index.coerceAtMost(8) * 35L))
        visible = true
    }

    val alpha by animateFloatAsState(
        targetValue = if (visible) 1f else 0f,
        animationSpec = tween(durationMillis = 220),
        label = "card_alpha_${tool.id}"
    )
    val scale by animateFloatAsState(
        targetValue = if (visible) 1f else 0.94f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "card_scale_${tool.id}"
    )
    val density = LocalDensity.current
    val hiddenOffsetPx = remember(density) { with(density) { 16.dp.toPx() } }
    val translationYPx by animateFloatAsState(
        targetValue = if (visible) 0f else hiddenOffsetPx,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "card_offset_${tool.id}"
    )

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 156.dp)
            .graphicsLayer {
                this.alpha = alpha
                scaleX = scale
                scaleY = scale
                translationY = translationYPx
            }
            .testTag("category_tool_card_${tool.id}"),
        cornerRadius = 22.dp,
        onClick = onClick,
        contentPadding = PaddingValues(16.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                AeroToolIcon(
                    tool = tool.icon,
                    size = 46.dp,
                    cornerRadius = 14.dp
                )
                AeroActionIcon(
                    vector = AeroVectors.ChevronRight,
                    contentDescription = "Open ${tool.name}",
                    size = 18.dp,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column {
                Text(
                    text = tool.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = tool.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CategoryEmptyState(
    title: String,
    subtitle: String,
    actionLabel: String?,
    onAction: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier,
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
                size = 54.dp,
                cornerRadius = 16.dp
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null) {
                Spacer(modifier = Modifier.height(16.dp))
                FilledTonalButton(
                    onClick = onAction,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}
