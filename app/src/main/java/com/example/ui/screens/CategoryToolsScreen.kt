package com.example.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolRegistry
import com.example.state.AeroViewModel
import com.example.ui.components.ToolCardGridRow
import com.example.ui.components.pressScale
import com.example.ui.components.toolGridColumns
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroTheme

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CategoryToolsScreen(vm: AeroViewModel, categoryId: String) {
    val c = AeroTheme.colors
    val listState = rememberLazyListState()
    val category = remember(categoryId) { ToolRegistry.categoryById(categoryId) }
    val tools = remember(categoryId) { ToolRegistry.toolsForCategory(categoryId) }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        val cols = toolGridColumns(maxWidth)
        val rows = remember(tools, cols) { tools.chunked(cols) }

        LazyColumn(
            state = listState,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            item(key = "header") {
                val backInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 52.dp)
                        .padding(bottom = 6.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .pressScale(backInteraction, pressedScale = 0.92f)
                            .size(48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(c.surface)
                            .border(1.dp, c.divider, RoundedCornerShape(12.dp))
                            .combinedClickable(
                                interactionSource = backInteraction,
                                indication = ripple(),
                                onClick = { vm.goBack() },
                            )
                            .testTag("category_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                            contentDescription = "Go back",
                            tint = c.ink,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = category?.name ?: "Category",
                        color = c.ink,
                        fontFamily = AeroDot,
                        fontWeight = FontWeight.Bold,
                        fontSize = 21.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            items(
                items = rows,
                key = { row -> "catrow_${row.joinToString("_") { it.id }}" },
            ) { row ->
                ToolCardGridRow(
                    tools = row,
                    columns = cols,
                    onToolClick = { vm.openTool(it.id) },
                    onToolLongClick = { vm.toggleFavorite(it.id) },
                    testTagPrefix = "category_tool_",
                )
            }

            item(key = "bottom_spacer") { Spacer(Modifier.height(16.dp)) }
        }
    }
}
