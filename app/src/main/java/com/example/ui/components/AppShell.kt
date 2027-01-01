package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
    NavEntry(AppTab.EXPLORE, "Explore", Icons.Outlined.Explore, Icons.Filled.Explore),
    NavEntry(AppTab.FAVORITES, "Favorites", Icons.Outlined.StarOutline, Icons.Filled.Star),
    NavEntry(AppTab.HISTORY, "History", Icons.Outlined.Schedule),
    NavEntry(AppTab.SETTINGS, "Settings", Icons.Outlined.Settings, Icons.Filled.Settings),
)

@Composable
fun AppShell(
    vm: AeroViewModel,
    content: @Composable () -> Unit,
) {
    val c = AeroTheme.colors
    val view by vm.view.collectAsStateWithLifecycle()
    val favorites by vm.favoriteIds.collectAsStateWithLifecycle()
    val toast by vm.toast.collectAsStateWithLifecycle()
    val activeTab = when (val v = view) {
        is AppView.Tab -> v.tab
        is AppView.SettingsSub -> AppTab.SETTINGS
        else -> null
    }
    val activeCatId = (view as? AppView.Category)?.categoryId
    val isFullScreen = view is AppView.Tool || view is AppView.Category

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(c.bg),
    ) {
        val isWide = maxWidth >= 700.dp

        Row(modifier = Modifier.fillMaxSize()) {
            // Adaptive Tablet / Foldable Sidebar
            if (isWide && !isFullScreen) {
                Column(
                    modifier = Modifier
                        .width(248.dp)
                        .fillMaxHeight()
                        .background(c.surface)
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
                        val reducedMotion = AeroTheme.reducedMotion
                        val colorSpec = if (reducedMotion) tween<Color>(0) else tween(180)
                        NAV_ENTRIES.forEach { entry ->
                            val selected = activeTab == entry.tab
                            val rowBg by animateColorAsState(if (selected) c.accent.copy(alpha = 0.12f) else Color.Transparent, colorSpec, label = "side_bg")
                            val contentTint by animateColorAsState(if (selected) c.accent else c.muted, colorSpec, label = "side_tint")
                            val iconScale by animateFloatAsState(
                                targetValue = if (selected) 1.08f else 1f,
                                animationSpec = if (reducedMotion) tween(0) else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium),
                                label = "side_scale",
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(rowBg)
                                    .clickable { vm.navigateTab(entry.tab) }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                            ) {
                                Icon(
                                    imageVector = if (selected) entry.activeIcon else entry.icon,
                                    contentDescription = entry.label,
                                    tint = contentTint,
                                    modifier = Modifier
                                        .size(18.dp)
                                        .graphicsLayer {
                                            scaleX = iconScale
                                            scaleY = iconScale
                                        },
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(
                                    text = entry.label,
                                    color = contentTint,
                                    fontFamily = AeroSans,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    fontSize = 14.sp,
                                    modifier = Modifier.weight(1f),
                                )
                                if (entry.tab == AppTab.FAVORITES && favorites.isNotEmpty()) {
                                    Text("${favorites.size}", color = c.muted, fontFamily = AeroMono, fontSize = 11.sp)
                                }
                            }
                        }

                        Spacer(Modifier.height(12.dp))
                        HorizontalDivider(color = c.divider)
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = "CATEGORIES",
                            color = c.muted,
                            fontFamily = AeroMono,
                            fontSize = 10.sp,
                            letterSpacing = 1.sp,
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                        )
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
                            }
                        }
                    }
                }
                Box(modifier = Modifier.width(1.dp).fillMaxHeight().background(c.divider))
            }

            // Main Content Column
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .let { if (isWide || isFullScreen) it.windowInsetsPadding(WindowInsets.navigationBars) else it },
            ) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .windowInsetsPadding(WindowInsets.statusBars),
                ) {
                    content()
                }

                // Active Timer Bar docked above bottom nav
                ActiveTimerBar(vm = vm)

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
                            modifier = Modifier.fillMaxWidth().height(68.dp),
                        ) {
                            val reducedMotion = AeroTheme.reducedMotion
                            val colorSpec = if (reducedMotion) tween<Color>(0) else tween(200)
                            NAV_ENTRIES.filter { it.tab != AppTab.HISTORY }.forEach { entry ->
                                val selected = activeTab == entry.tab
                                val itemTint by animateColorAsState(if (selected) c.accent else c.muted, colorSpec, label = "nav_tint")
                                val pillColor by animateColorAsState(
                                    targetValue = if (selected) c.accent.copy(alpha = 0.14f) else Color.Transparent,
                                    animationSpec = colorSpec,
                                    label = "nav_pill",
                                )
                                val pillScale by animateFloatAsState(
                                    targetValue = if (selected) 1f else 0.72f,
                                    animationSpec = if (reducedMotion) tween(0) else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium),
                                    label = "nav_pill_scale",
                                )
                                val iconScale by animateFloatAsState(
                                    targetValue = if (selected) 1.06f else 1f,
                                    animationSpec = if (reducedMotion) tween(0) else spring(Spring.DampingRatioNoBouncy, Spring.StiffnessMedium),
                                    label = "nav_scale",
                                )
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier
                                        .weight(1f)
                                        .fillMaxHeight()
                                        .clickable { vm.navigateTab(entry.tab) }
                                        .testTag("nav_${entry.tab.name.lowercase()}"),
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.width(56.dp).height(30.dp),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .graphicsLayer {
                                                    scaleX = pillScale
                                                    scaleY = 1f
                                                }
                                                .clip(RoundedCornerShape(15.dp))
                                                .background(pillColor),
                                        )
                                        Icon(
                                            imageVector = if (selected) entry.activeIcon else entry.icon,
                                            contentDescription = entry.label,
                                            tint = itemTint,
                                            modifier = Modifier
                                                .size(20.dp)
                                                .graphicsLayer {
                                                    scaleX = iconScale
                                                    scaleY = iconScale
                                                },
                                        )
                                    }
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        text = entry.label,
                                        color = itemTint,
                                        fontFamily = AeroSans,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Toast Overlay
        val reducedMotion = AeroTheme.reducedMotion
        AnimatedVisibility(
            visible = toast != null,
            enter = if (reducedMotion) fadeIn(tween(0)) else fadeIn(tween(180)) + slideInVertically(tween(220)) { it / 2 },
            exit = if (reducedMotion) fadeOut(tween(0)) else fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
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
