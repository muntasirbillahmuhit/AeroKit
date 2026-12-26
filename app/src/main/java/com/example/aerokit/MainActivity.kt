package com.example.aerokit

import android.content.Intent
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.permissions.SmartPermissionManager
import com.example.aerokit.ui.components.AeroBottomBar
import com.example.aerokit.ui.components.AeroNavItem
import com.example.aerokit.ui.components.AeroPermissionHost
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.AeroNavHost
import com.example.aerokit.ui.navigation.AeroRouteResolver
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.AeroThemeController
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import com.example.aerokit.widgets.shortcuts.AeroShortcutManager
import com.example.aerokit.widgets.work.WidgetUpdateWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val pendingRouteFlow = MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra("route")?.let { route ->
            pendingRouteFlow.value = route
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemePreferencesRepository.ensureLoaded(this)
        intent?.getStringExtra("route")?.let { route ->
            pendingRouteFlow.value = route
        }

        // Defer non-critical disk/IPC/WorkManager startup off the critical first-frame UI path
        val appCtx = applicationContext
        SmartPermissionManager.ensureLoaded(appCtx)
        lifecycleScope.launch(Dispatchers.IO) {
            FavoritesRepository.ensureLoaded(appCtx)
            RecentToolsRepository.ensureLoaded(appCtx)
            PrecisionTimerEngine.ensureLoaded(appCtx)
            AeroShortcutManager.updateDynamicShortcuts(appCtx)
            WidgetUpdateWorker.schedulePeriodic(appCtx)
        }

        setContent {
            val themePrefs by ThemePreferencesRepository.preferencesFlow.collectAsStateWithLifecycle()
            val isSystemDark = isSystemInDarkTheme()
            val darkTheme = ThemePreferencesRepository.resolveDarkTheme(themePrefs.themeMode, isSystemDark)

            val themeController = remember(themePrefs, darkTheme, isSystemDark) {
                AeroThemeController(
                    preferences = themePrefs,
                    isDarkTheme = darkTheme,
                    isSystemDark = isSystemDark,
                    onSetThemeMode = { mode ->
                        ThemePreferencesRepository.setThemeMode(this@MainActivity, mode)
                    },
                    onSetDarkModeEnabled = { enabled ->
                        ThemePreferencesRepository.setDarkModeEnabled(this@MainActivity, enabled)
                    },
                    onSetFollowSystem = { follow ->
                        ThemePreferencesRepository.setFollowSystem(this@MainActivity, follow, darkTheme)
                    },
                    onSetDynamicColor = { enabled ->
                        ThemePreferencesRepository.setDynamicColor(this@MainActivity, enabled)
                    },
                    onSetHapticFeedbackEnabled = { enabled ->
                        ThemePreferencesRepository.setHapticFeedbackEnabled(this@MainActivity, enabled)
                    }
                )
            }

            AeroKitTheme(
                darkTheme = darkTheme,
                dynamicColor = themePrefs.dynamicColor,
                themeController = themeController
            ) {
                val palette = AeroThemeTokens.palette
                val reducedMotion = LocalAeroReducedMotion.current
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route

                AeroPermissionHost(
                    onNavigateDirect = { route ->
                        try {
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        } catch (e: Exception) {
                            Log.e("MainActivity", "Failed to navigate to route '$route'", e)
                            runCatching {
                                navController.navigate(Screen.Home.route) {
                                    launchSingleTop = true
                                }
                            }
                        }
                    }
                ) { permissionNavigator ->
                    val pendingRoute by pendingRouteFlow.collectAsStateWithLifecycle()
                    LaunchedEffect(pendingRoute) {
                        val rawTarget = pendingRoute
                        if (rawTarget != null) {
                            val resolvedTarget = resolveSafeNavigationRoute(rawTarget)
                            if (resolvedTarget != rawTarget.trim()) {
                                Log.w(
                                    "MainActivity",
                                    "Rejected unknown deep-link route '$rawTarget'; falling back to '$resolvedTarget'"
                                )
                            }
                            if (resolvedTarget != Screen.Home.route) {
                                permissionNavigator.openRoute(resolvedTarget)
                            }
                            pendingRouteFlow.value = null
                        }
                    }

                    // Track recently opened tools in local history off the main thread
                    LaunchedEffect(navBackStackEntry) {
                        val tool = AeroRouteResolver.resolveToolFromBackStack(navBackStackEntry)
                        if (tool != null) {
                            val appContext = this@MainActivity.applicationContext
                            withContext(Dispatchers.IO) {
                                RecentToolsRepository.recordToolOpened(appContext, tool.id)
                            }
                        }
                    }

                    fun navigateBottomTab(route: String) {
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }

                    val homeLabel = androidx.compose.ui.res.stringResource(R.string.nav_home)
                    val exploreLabel = androidx.compose.ui.res.stringResource(R.string.nav_explore)
                    val favoritesLabel = androidx.compose.ui.res.stringResource(R.string.nav_favorites)
                    val settingsLabel = androidx.compose.ui.res.stringResource(R.string.nav_settings)
                    val navItems = remember(homeLabel, exploreLabel, favoritesLabel, settingsLabel) {
                        listOf(
                            AeroNavItem(Screen.Home.route, homeLabel, AeroVectors.HomeFilled, AeroVectors.HomeOutlined),
                            AeroNavItem(Screen.Explore.route, exploreLabel, AeroVectors.ExploreFilled, AeroVectors.ExploreOutlined),
                            AeroNavItem(Screen.Favorites.route, favoritesLabel, AeroVectors.FavoritesFilled, AeroVectors.FavoritesOutlined),
                            AeroNavItem(Screen.Settings.route, settingsLabel, AeroVectors.SettingsFilled, AeroVectors.SettingsOutlined)
                        )
                    }

                    val bottomBarRoutes = remember {
                        setOf(
                            Screen.Home.route,
                            Screen.Explore.route,
                            Screen.Favorites.route,
                            Screen.Settings.route
                        )
                    }
                    val showBottomBar = currentRoute in bottomBarRoutes

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(palette.background)
                    ) {
                        AeroNavHost(
                            navController = navController,
                            reducedMotion = reducedMotion,
                            bottomBarRoutes = bottomBarRoutes,
                            onNavigateBottomTab = ::navigateBottomTab,
                            permissionNavigator = permissionNavigator
                        )

                        AnimatedVisibility(
                            visible = showBottomBar,
                            enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(100)) + slideInVertically(tween(110)) { it / 2 },
                            exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(80)) + slideOutVertically(tween(90)) { it / 2 },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            AeroBottomBar(
                                items = navItems,
                                currentRoute = currentRoute,
                                onNavigate = { route -> navigateBottomTab(route) }
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        internal fun resolveSafeNavigationRoute(rawRoute: String?): String =
            AeroRouteResolver.resolveSafeNavigationRoute(rawRoute)
    }
}
