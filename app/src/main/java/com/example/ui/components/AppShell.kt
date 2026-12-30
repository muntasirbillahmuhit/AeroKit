package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.state.AeroViewModel
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

private data class NavEntry(
    val tab: AppTab,
    val label: String,
    val icon: ImageVector,
    val activeIcon: ImageVector = icon,
)

private val NAV_ENTRIES = listOf(
    NavEntry(AppTab.HOME, "Home", Icons.Outlined.Home, Icons.Filled.Home),
    NavEntry(AppTab.EXPLORE, "Explore", Icons.Outlined.Explore),
    NavEntry(AppTab.FAVORITES, "Favorites", Icons.Outlined.StarOutline, Icons.Filled.Star),
    NavEntry(AppTab.HISTORY, "History", Icons.Outlined.Schedule),
    NavEntry(AppTab.SETTINGS, "Settings", Icons.Outlined.Settings),
)

@Composable
fun AppShell(
    vm: AeroViewModel,
    content: @Composable () -> Unit,
) {
    val c = AeroTheme.colors
    val view by vm.view.collectAsState()
    val favorites by vm.favoriteIds.collectAsState()
    val toast by vm.toast.collectAsState()
    val activeTab = when (val v = view) {
        is AppView.Tab -> v.tab
        is AppView.SettingsSub -> AppTab.SETTINGS
        else -> null
    }
    val activeCatId = (view as? AppView.Category)?.categoryId
    val isFullScreen = view is AppView.Tool && (view as AppView.Tool).toolId in ToolRegistry.FULLSCREEN_TOOL_IDS

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        val isWide = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive Tablet / Foldable Sidebar
            if (isWide) {
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .fillMaxHeight()
                        .background(c.surface)
                        .border(width = 0.dp, color = c.divider)
                        .windowInsetsPadding(WindowInsets.statusBars.union(WindowInsets.navigationBars)),
                ) {
                    // Brand row
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { vm.navigateTab(AppTab.HOME) },
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(c.surface2)
                                    .border(1.dp, c.divider, RoundedCornerShape(9.dp)),
                            ) {
                                Icon(Icons.Outlined.Build, contentDescription = null, tint = c.ink, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(10.dp))
                            Text("AeroKit", color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.width(5.dp))
                            Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(c.accent))
                        }
                        IconButton(onClick = { vm.setThemeMode(if (c.isDark) ThemeMode.LIGHT else ThemeMode.DARK) }) {
                            Icon(
                                imageVector = if (c.isDark) Icons.Outlined.LightMode else Icons.Outlined.DarkMode,
                                contentDescription = if (c.isDark) "Switch to light theme" else "Switch to dark theme",
                                tint = c.muted,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                    HorizontalDivider(color = c.divider)

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 10.dp, vertical = 10.dp),
                    ) {
                        NAV_ENTRIES.forEach { entry ->
                            val selected = activeTab == entry.tab
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) c.surface2 else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { vm.navigateTab(entry.tab) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = if (selected) entry.activeIcon else entry.icon,
                                    contentDescription = entry.label,
                                    tint = if (selected) c.ink else c.muted,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = entry.label,
                                    color = if (selected) c.ink else c.muted,
                                    fontFamily = AeroSans,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                if (entry.tab == AppTab.FAVORITES && favorites.isNotEmpty()) {
                                    Text("${favorites.size}", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                                } else if (selected) {
                                    Box(modifier = Modifier.size(6.dp).clip(CircleShape).background(c.accent))
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = c.divider)
                        Spacer(Modifier.height(12.dp))
                        Row(
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        ) {
                            Text("CATEGORIES", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp, letterSpacing = 1.sp)
                            Text("${ToolRegistry.TOOLS.size}", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                        }
                        ToolRegistry.CATEGORIES.forEach { cat ->
                            val selected = activeCatId == cat.id
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 42.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) c.surface2 else androidx.compose.ui.graphics.Color.Transparent)
                                    .clickable { vm.openCategory(cat.id) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                            ) {
                                Icon(categoryIcon(cat.id), contentDescription = null, tint = if (selected) c.accent else c.muted, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = cat.name,
                                    color = if (selected) c.ink else c.muted,
                                    fontFamily = AeroSans,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Text("${ToolRegistry.toolsForCategory(cat.id).size}", color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                            }
                        }
                    }
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.divider))
            }

            // Main Content Column
            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            if (isFullScreen && isWide) WindowInsets.statusBars.union(WindowInsets.navigationBars)
                            else WindowInsets.statusBars,
                        ),
                ) {
                    content()
                }

                // Active Timer Bar docked above bottom nav
                ActiveTimerBar(
                    vm = vm,
                    modifier = if (isFullScreen || isWide) Modifier.windowInsetsPadding(WindowInsets.navigationBars) else Modifier,
                )

                // Mobile Bottom Navigation Bar
                if (!isWide && !isFullScreen) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(c.surface)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        HorizontalDivider(thickness = 1.dp, color = c.divider)
                        Row(
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth().height(64.dp),
                        ) {
                            NAV_ENTRIES.filter { it.tab != AppTab.HISTORY }.forEach { entry ->
                                val selected = activeTab == entry.tab
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { vm.navigateTab(entry.tab) }
                                        .testTag("nav_${entry.tab.name.lowercase()}"),
                                ) {
                                    Icon(
                                        imageVector = if (selected) entry.activeIcon else entry.icon,
                                        contentDescription = entry.label,
                                        tint = if (selected) c.ink else c.muted,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Text(
                                        text = entry.label,
                                        color = if (selected) c.ink else c.muted,
                                        fontFamily = AeroMono,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        fontSize = 10.sp,
                                        maxLines = 1,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    Box(
                                        modifier = Modifier
                                            .size(4.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) c.accent else androidx.compose.ui.graphics.Color.Transparent),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Toast Overlay
        AnimatedVisibility(
            visible = toast != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(bottom = if (!isWide && !isFullScreen) 80.dp else 20.dp, start = 16.dp, end = 16.dp),
        ) {
            toast?.let { t ->
                val bg = when (t.tone) {
                    ToastTone.ERROR -> c.accent
                    else -> c.surface
                }
                val fg = when (t.tone) {
                    ToastTone.ERROR -> c.onAccent
                    else -> c.ink
                }
                val border = when (t.tone) {
                    ToastTone.ERROR -> c.accent
                    ToastTone.OK -> c.ok.copy(alpha = 0.55f)
                    ToastTone.DEFAULT -> c.divider
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(bg)
                        .border(1.dp, border, RoundedCornerShape(12.dp))
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) {
                    Text(t.message, color = fg, fontFamily = AeroMono, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
    }
}
