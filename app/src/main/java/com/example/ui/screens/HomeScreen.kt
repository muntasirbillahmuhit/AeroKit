package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.R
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
    val reducedMotion = AeroTheme.reducedMotion
    val focusManager = LocalFocusManager.current

    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val recents by vm.recentEntries.collectAsStateWithLifecycle()
    val recentSearches by vm.recentSearches.collectAsStateWithLifecycle()

    var query by rememberSaveable { mutableStateOf("") }
    var searchCatId by rememberSaveable { mutableStateOf<String?>(null) }
    var isSearchFocused by remember { mutableStateOf(false) }

    val scrollState = rememberScrollState()
    val favListState = rememberLazyListState()
    val recentListState = rememberLazyListState()

    val uniqueRecents = remember(recents) {
        recents.sortedByDescending { it.timestampMillis }.distinctBy { it.toolId }
    }
    val favoriteTools = remember(favorites) { favorites.distinct().mapNotNull { ToolRegistry.toolById(it) } }
    val recentTools = remember(uniqueRecents) { uniqueRecents.take(8).mapNotNull { ToolRegistry.toolById(it.toolId) } }
    val quickTools = remember(uniqueRecents) { vm.storage.resolveQuickAccessTools(uniqueRecents, 6) }
    val hasPersonalized = uniqueRecents.isNotEmpty()

    val allMatches = remember(query) { if (query.isNotBlank()) ToolRegistry.searchTools(query) else emptyList() }
    val suggestions = remember(query) {
        if (query.isNotBlank()) ToolRegistry.suggestSearchTerms(query, limit = 6) else emptyList()
    }
    val matchingCats = remember(allMatches) {
        val catIds = allMatches.mapTo(mutableSetOf()) { it.categoryId }
        ToolRegistry.CATEGORIES.filter { it.id in catIds }
    }
    val effectiveCat = if (searchCatId != null && matchingCats.any { it.id == searchCatId }) searchCatId else null
    val searchResults = remember(allMatches, effectiveCat) {
        if (effectiveCat != null) allMatches.filter { it.categoryId == effectiveCat } else allMatches
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 680.dp
        val cols = toolGridColumns(maxWidth)
        val catCols = if (isWide) 3 else 2

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = if (isWide) 28.dp else 16.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            // Refined Brand Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Image(
                        painter = painterResource(R.drawable.aerokit_logo),
                        contentDescription = "AeroKit logo",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(if (isWide) 48.dp else 44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(1.dp, c.divider, RoundedCornerShape(12.dp)),
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "AeroKit",
                                color = c.ink,
                                fontFamily = AeroDot,
                                fontWeight = FontWeight.Bold,
                                fontSize = if (isWide) 26.sp else 23.sp,
                                lineHeight = if (isWide) 30.sp else 26.sp,
                            )
                            Spacer(Modifier.width(6.dp))
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(c.accent),
                            )
                        }
                        Text(
                            text = "Utility Toolbox · v${BuildConfig.VERSION_NAME}",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 10.5.sp,
                            letterSpacing = 0.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                Spacer(Modifier.width(10.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.accent.copy(alpha = 0.10f))
                        .border(1.dp, c.accent.copy(alpha = 0.22f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = "${ToolRegistry.TOOLS.size} TOOLS",
                        color = c.accent,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp,
                        letterSpacing = 0.7.sp,
                    )
                }
            }

            // Search Bar
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                AeroSearchBar(
                    query = query,
                    onQueryChange = {
                        query = it
                        if (it.isBlank()) searchCatId = null
                    },
                    onSearch = { submitted ->
                        if (submitted.isNotBlank()) {
                            vm.recordSearch(submitted)
                            focusManager.clearFocus()
                        }
                    },
                    onFocusChanged = { focused -> isSearchFocused = focused },
                    placeholder = "Search tools or categories…",
                )

                // Recent Searches when focused & empty
                AnimatedVisibility(
                    visible = query.isBlank() && isSearchFocused && recentSearches.isNotEmpty(),
                    enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(150)) + expandVertically(tween(180)),
                    exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(120)) + shrinkVertically(tween(150)),
                ) {
                    AeroCard(contentPadding = PaddingValues(14.dp)) {
                        AeroSectionHeader(
                            title = "Recent Searches",
                            leadingIcon = Icons.Outlined.History,
                            trailing = {
                                Text(
                                    text = "Clear",
                                    color = c.accent,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.sp,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { vm.clearRecentSearches() }
                                        .padding(horizontal = 6.dp, vertical = 4.dp),
                                )
                            },
                        )
                        Spacer(Modifier.height(10.dp))
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                        ) {
                            recentSearches.forEach { term ->
                                val chipShape = RoundedCornerShape(10.dp)
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clip(chipShape)
                                        .background(c.surface2)
                                        .border(1.dp, c.divider, chipShape)
                                        .clickable {
                                            query = term
                                            vm.recordSearch(term)
                                        }
                                        .padding(start = 12.dp, end = 4.dp)
                                        .testTag("recent_search_chip"),
                                ) {
                                    Text(
                                        text = term,
                                        color = c.ink,
                                        fontFamily = AeroSans,
                                        fontWeight = FontWeight.Medium,
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                    )
                                    IconButton(
                                        onClick = { vm.removeRecentSearch(term) },
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Close,
                                            contentDescription = "Remove $term",
                                            tint = c.muted,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Intelligent Search Suggestions when typing
                if (query.isNotBlank() && suggestions.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        suggestions.forEach { suggestion ->
                            val chipShape = RoundedCornerShape(10.dp)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .heightIn(min = 36.dp)
                                    .clip(chipShape)
                                    .background(c.accent.copy(alpha = 0.08f))
                                    .border(1.dp, c.accent.copy(alpha = 0.22f), chipShape)
                                    .clickable {
                                        query = suggestion
                                        searchCatId = null
                                        vm.recordSearch(suggestion)
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                                    .testTag("search_suggestion_chip"),
                            ) {
                                Text(
                                    text = suggestion,
                                    color = c.accent,
                                    fontFamily = AeroSans,
                                    fontWeight = FontWeight.Medium,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }

            if (query.isNotBlank()) {
                if (matchingCats.size > 1) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                    ) {
                        AeroChip("All", effectiveCat == null, { searchCatId = null })
                        matchingCats.forEach { cat ->
                            AeroChip(cat.name, effectiveCat == cat.id, {
                                searchCatId = if (effectiveCat == cat.id) null else cat.id
                            })
                        }
                    }
                }

                AeroSectionHeader("Matching Tools", count = "${searchResults.size}")

                if (searchResults.isEmpty()) {
                    AeroEmptyState(
                        icon = Icons.Outlined.Search,
                        title = "No tools match \"$query\"",
                        message = "Try searching by tool name or category.",
                        actionLabel = "Clear Search",
                        onAction = {
                            query = ""
                            searchCatId = null
                        },
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        searchResults.chunked(cols).forEach { row ->
                            key(row.joinToString("_") { it.id }) {
                                ToolCardGridRow(
                                    tools = row,
                                    columns = cols,
                                    onToolClick = {
                                        vm.recordSearch(query)
                                        vm.openTool(it.id)
                                    },
                                    onToolLongClick = { vm.toggleFavorite(it.id) },
                                )
                            }
                        }
                    }
                }
            } else {
                // 1. Quick Access (consistent 3-column grid on phones)
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AeroSectionHeader(
                        title = "Quick Access",
                        count = if (hasPersonalized) "Recent" else "${quickTools.size}",
                        highlightCount = hasPersonalized,
                        trailing = {
                            Text(
                                text = "See All",
                                color = c.accent,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { vm.navigateTab(AppTab.EXPLORE) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp)
                                    .testTag("home_quick_access_see_all"),
                            )
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        quickTools.chunked(cols).forEach { row ->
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

                // 2. Recently Used
                if (recentTools.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AeroSectionHeader(
                            title = "Recently Used",
                            count = "${recentTools.size}",
                            trailing = {
                                Text(
                                    text = "History",
                                    color = c.accent,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { vm.navigateTab(AppTab.HISTORY) }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                )
                            },
                        )
                        LazyRow(
                            state = recentListState,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(items = recentTools, key = { it.id }) { tool ->
                                ToolCard(
                                    tool = tool,
                                    onClick = { vm.openTool(tool.id) },
                                    onLongClick = { vm.toggleFavorite(tool.id) },
                                    testTag = "home_recent_tool_${tool.id}",
                                    modifier = Modifier.width(114.dp).height(124.dp),
                                )
                            }
                        }
                    }
                }

                // 3. Pinned Tools
                if (favoriteTools.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        AeroSectionHeader(
                            title = "Pinned Tools",
                            count = "${favoriteTools.size}",
                            trailing = {
                                Text(
                                    text = "See All",
                                    color = c.accent,
                                    fontFamily = AeroMono,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 11.5.sp,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clickable { vm.navigateTab(AppTab.FAVORITES) }
                                        .padding(horizontal = 4.dp, vertical = 4.dp),
                                )
                            },
                        )
                        LazyRow(
                            state = favListState,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            items(items = favoriteTools, key = { it.id }) { tool ->
                                ToolCard(
                                    tool = tool,
                                    onClick = { vm.openTool(tool.id) },
                                    onLongClick = { vm.toggleFavorite(tool.id) },
                                    testTag = "home_fav_tool_${tool.id}",
                                    modifier = Modifier.width(114.dp).height(124.dp),
                                )
                            }
                        }
                    }
                }

                // 4. Explore Categories
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AeroSectionHeader(
                        title = "Explore Categories",
                        count = "${ToolRegistry.CATEGORIES.size}",
                        trailing = {
                            Text(
                                text = "See All",
                                color = c.accent,
                                fontFamily = AeroMono,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 11.5.sp,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { vm.navigateTab(AppTab.EXPLORE) }
                                    .padding(horizontal = 4.dp, vertical = 4.dp),
                            )
                        },
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ToolRegistry.CATEGORIES.chunked(catCols).forEach { row ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
                            ) {
                                row.forEach { cat ->
                                    key(cat.id) {
                                        val count = ToolRegistry.toolCountForCategory(cat.id)
                                        val shape = RoundedCornerShape(16.dp)
                                        val interaction = remember { MutableInteractionSource() }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .heightIn(min = 64.dp)
                                                .pressScale(interaction, pressedScale = 0.96f)
                                                .clip(shape)
                                                .background(c.surface)
                                                .border(1.dp, c.divider, shape)
                                                .clickable(
                                                    interactionSource = interaction,
                                                    indication = ripple(),
                                                    onClick = { vm.openCategory(cat.id) },
                                                )
                                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                                .testTag("home_category_${cat.id}"),
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(c.accent.copy(alpha = 0.10f)),
                                            ) {
                                                Icon(
                                                    imageVector = categoryIcon(cat.id),
                                                    contentDescription = null,
                                                    tint = c.accent,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Spacer(Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = cat.name,
                                                    color = c.ink,
                                                    fontFamily = AeroSans,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 13.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                )
                                                Text(
                                                    text = "$count tools",
                                                    color = c.muted,
                                                    fontFamily = AeroMono,
                                                    fontSize = 10.5.sp,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                                repeat((catCols - row.size).coerceAtLeast(0)) {
                                    Spacer(Modifier.weight(1f))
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
