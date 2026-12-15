package com.example.aerokit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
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
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.components.AeroBottomBar
import com.example.aerokit.ui.components.AeroNavItem
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.*
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.AeroThemeController
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion

class MainActivity : ComponentActivity() {
    private val pendingRouteFlow = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)

    override fun onNewIntent(intent: android.content.Intent?) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent?.getStringExtra("route")?.let { route ->
            pendingRouteFlow.value = route
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemePreferencesRepository.ensureLoaded(this)
        FavoritesRepository.ensureLoaded(this)
        RecentToolsRepository.ensureLoaded(this)
        com.example.aerokit.widgets.shortcuts.AeroShortcutManager.updateDynamicShortcuts(this)
        com.example.aerokit.widgets.work.WidgetUpdateWorker.schedulePeriodic(this)
        intent?.getStringExtra("route")?.let { route ->
            pendingRouteFlow.value = route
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

                val pendingRoute by pendingRouteFlow.collectAsStateWithLifecycle()
                LaunchedEffect(pendingRoute) {
                    val target = pendingRoute
                    if (!target.isNullOrBlank() && target != Screen.Home.route) {
                        try {
                            navController.navigate(target) {
                                launchSingleTop = true
                            }
                        } catch (_: Exception) {}
                        pendingRouteFlow.value = null
                    }
                }

                // Track recently opened tools in local history
                LaunchedEffect(navBackStackEntry) {
                    val tool = resolveToolFromBackStack(navBackStackEntry)
                    if (tool != null) {
                        RecentToolsRepository.recordToolOpened(this@MainActivity, tool.id)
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

                val navItems = remember {
                    listOf(
                        AeroNavItem(Screen.Home.route, "Home", AeroVectors.HomeFilled, AeroVectors.HomeOutlined),
                        AeroNavItem(Screen.Explore.route, "Explore", AeroVectors.ExploreFilled, AeroVectors.ExploreOutlined),
                        AeroNavItem(Screen.Favorites.route, "Favorites", AeroVectors.FavoritesFilled, AeroVectors.FavoritesOutlined),
                        AeroNavItem(Screen.Settings.route, "Settings", AeroVectors.SettingsFilled, AeroVectors.SettingsOutlined)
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
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Home.route,
                        modifier = Modifier.fillMaxSize(),
                        enterTransition = {
                            if (reducedMotion) {
                                EnterTransition.None
                            } else {
                                fadeIn(tween(200)) +
                                    scaleIn(initialScale = 0.985f, animationSpec = tween(200)) +
                                    slideInHorizontally(animationSpec = tween(200)) { it / 18 }
                            }
                        },
                        exitTransition = {
                            if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                fadeOut(tween(160)) +
                                    slideOutHorizontally(animationSpec = tween(160)) { -it / 18 }
                            }
                        },
                        popEnterTransition = {
                            if (reducedMotion) {
                                EnterTransition.None
                            } else {
                                fadeIn(tween(200)) +
                                    scaleIn(initialScale = 0.985f, animationSpec = tween(200)) +
                                    slideInHorizontally(animationSpec = tween(200)) { -it / 18 }
                            }
                        },
                        popExitTransition = {
                            if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                fadeOut(tween(160)) +
                                    slideOutHorizontally(animationSpec = tween(160)) { it / 18 }
                            }
                        }
                    ) {
                        composable(Screen.Home.route) {
                            HomeScreen(
                                onNavigate = { route ->
                                    if (route in bottomBarRoutes) {
                                        navigateBottomTab(route)
                                    } else {
                                        navController.navigate(route)
                                    }
                                }
                            )
                        }
                        composable(Screen.Explore.route) {
                            ExploreScreen(
                                onToolClick = { tool ->
                                    navController.navigate(tool.route)
                                }
                            )
                        }

                        composable(
                            route = Screen.CategoryTools.route,
                            arguments = listOf(
                                navArgument("categoryId") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val categoryId = backStackEntry.arguments?.getString("categoryId").orEmpty()
                            if (categoryId.equals(ToolRegistry.CATEGORY_SYSTEM, ignoreCase = true)) {
                                DeviceSystemScreen(
                                    onToolClick = { tool -> navController.navigate(tool.route) },
                                    onBackClick = { navController.popBackStack() }
                                )
                            } else {
                                CategoryToolsScreen(
                                    categoryId = categoryId,
                                    onToolClick = { tool -> navController.navigate(tool.route) },
                                    onBackClick = { navController.popBackStack() }
                                )
                            }
                        }

                        // Legacy / Widget category aliases routed consistently through CategoryToolsScreen
                        composable(Screen.Network.route) {
                            CategoryToolsScreen(
                                categoryId = ToolRegistry.CATEGORY_NETWORK,
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.Image.route) {
                            CategoryToolsScreen(
                                categoryId = ToolRegistry.CATEGORY_IMAGE,
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.Pdf.route) {
                            CategoryToolsScreen(
                                categoryId = ToolRegistry.CATEGORY_PDF,
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.Productivity.route) {
                            CategoryToolsScreen(
                                categoryId = ToolRegistry.CATEGORY_PRODUCTIVITY,
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.Developer.route) {
                            CategoryToolsScreen(
                                categoryId = ToolRegistry.CATEGORY_DEVELOPER,
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.DeviceSystem.route) {
                            DeviceSystemScreen(
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }

                        // Calculators
                        composable(Screen.Calculator.route) {
                            CalculatorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.BasicCalculator.route) {
                            BasicCalculatorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.PercentageCalculator.route) {
                            PercentageCalculatorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.AgeCalculator.route) {
                            AgeCalculatorScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Converters
                        composable(
                            route = "converter?tab={tab}",
                            arguments = listOf(
                                navArgument("tab") {
                                    type = NavType.StringType
                                    defaultValue = "length"
                                    nullable = true
                                }
                            )
                        ) { backStackEntry ->
                            val tab = backStackEntry.arguments?.getString("tab")
                            ConverterScreen(
                                initialTab = tab,
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.Converter.route) {
                            ConverterScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Text Tools
                        composable(Screen.WordCounter.route) {
                            WordCounterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.CaseConverter.route) {
                            CaseConverterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.TextCleaner.route) {
                            TextCleanerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.QuickNotes.route) {
                            QuickNotesScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Image Tools
                        composable(Screen.ImageCompressor.route) {
                            ImageCompressorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.ImageResizer.route) {
                            ImageResizerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.ImageCropper.route) {
                            ImageCropperScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.ColorPicker.route) {
                            ColorPickerScreen(onBackClick = { navController.popBackStack() })
                        }

                        // PDF Tools
                        composable(Screen.MergePdf.route) {
                            MergePdfScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.SplitPdf.route) {
                            SplitPdfScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.ImagesToPdf.route) {
                            ImagesToPdfScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.RotatePdf.route) {
                            RotatePdfScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Network Tools
                        composable(Screen.SpeedTest.route) {
                            SpeedTestScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Weather.route) {
                            WeatherScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.IpInfo.route) {
                            IpInfoScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Productivity Tools
                        composable(Screen.Clock.route) {
                            ClockScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Stopwatch.route) {
                            StopwatchScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.CountdownTimer.route) {
                            CountdownTimerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.PomodoroTimer.route) {
                            PomodoroTimerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Calendar.route) {
                            CalendarScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.DailyTasks.route) {
                            DailyTasksScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Compass.route) {
                            CompassScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.BubbleLevel.route) {
                            BubbleLevelScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.SoundMeter.route) {
                            SoundMeterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.LightMeter.route) {
                            LightMeterScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Developer Tools
                        composable(Screen.JsonFormatter.route) {
                            JsonFormatterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.QrGenerator.route) {
                            QrGeneratorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.QrScanner.route) {
                            QrScannerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.PasswordGenerator.route) {
                            PasswordGeneratorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.UuidGenerator.route) {
                            UuidGeneratorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.TimestampConverter.route) {
                            TimestampConverterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Base64Encoder.route) {
                            Base64EncoderScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.BatteryInfo.route) {
                            BatteryMonitorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.DeviceInfo.route) {
                            DeviceInfoScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.HapticTester.route) {
                            HapticTesterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.BatteryMonitor.route) {
                            BatteryMonitorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.StorageAnalyzer.route) {
                            StorageAnalyzerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.SensorTester.route) {
                            SensorTesterScreen(onBackClick = { navController.popBackStack() })
                        }

                        // Bottom Tabs
                        composable(Screen.Favorites.route) {
                            FavoritesScreen(
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onExploreClick = { navigateBottomTab(Screen.Explore.route) }
                            )
                        }
                        composable(Screen.History.route) {
                            HistoryScreen(
                                onToolClick = { tool -> navController.navigate(tool.route) },
                                onExploreClick = { navigateBottomTab(Screen.Explore.route) },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(Screen.Settings.route) {
                            SettingsScreen(
                                darkTheme = darkTheme,
                                onThemeChanged = { enabled ->
                                    ThemePreferencesRepository.setDarkModeEnabled(this@MainActivity, enabled)
                                },
                                onOpenHistory = { navController.navigate(Screen.History.route) }
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = showBottomBar,
                        enter = if (reducedMotion) EnterTransition.None else fadeIn(tween(180)) + slideInVertically(tween(200)) { it / 2 },
                        exit = if (reducedMotion) ExitTransition.None else fadeOut(tween(140)) + slideOutVertically(tween(160)) { it / 2 },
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

    private fun resolveToolFromBackStack(entry: NavBackStackEntry?): AeroToolItem? {
        val route = entry?.destination?.route ?: return null
        if (route == "converter?tab={tab}") {
            val tab = entry.arguments?.getString("tab") ?: "length"
            return ToolRegistry.tools.firstOrNull { it.route == "converter?tab=$tab" }
        }
        if (route == Screen.Converter.route) {
            return ToolRegistry.toolById("length_converter")
        }
        if (route == Screen.BatteryInfo.route) {
            return ToolRegistry.toolById("battery_monitor")
        }
        return ToolRegistry.tools.firstOrNull { it.route == route }
    }
}
