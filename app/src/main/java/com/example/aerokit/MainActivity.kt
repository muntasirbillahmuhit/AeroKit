package com.example.aerokit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.lifecycle.lifecycleScope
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
import com.example.aerokit.features.cache.ui.ClearCacheScreen
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.*
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.AeroThemeController
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroReducedMotion
import kotlinx.coroutines.launch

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
        intent?.getStringExtra("route")?.let { route ->
            pendingRouteFlow.value = route
        }
        // Defer non-critical disk/IPC/WorkManager startup off the critical first-frame UI path
        val appCtx = applicationContext
        lifecycleScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            FavoritesRepository.ensureLoaded(appCtx)
            RecentToolsRepository.ensureLoaded(appCtx)
            com.example.aerokit.data.PrecisionTimerEngine.ensureLoaded(appCtx)
            com.example.aerokit.widgets.shortcuts.AeroShortcutManager.updateDynamicShortcuts(appCtx)
            com.example.aerokit.widgets.work.WidgetUpdateWorker.schedulePeriodic(appCtx)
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

                val pendingRoute by pendingRouteFlow.collectAsStateWithLifecycle()
                LaunchedEffect(pendingRoute) {
                    val rawTarget = pendingRoute
                    if (rawTarget != null) {
                        val resolvedTarget = resolveSafeNavigationRoute(rawTarget)
                        if (resolvedTarget != rawTarget.trim()) {
                            android.util.Log.w(
                                "MainActivity",
                                "Rejected unknown deep-link route '$rawTarget'; falling back to '$resolvedTarget'"
                            )
                        }
                        if (resolvedTarget != Screen.Home.route) {
                            try {
                                navController.navigate(resolvedTarget) {
                                    launchSingleTop = true
                                }
                            } catch (e: Exception) {
                                android.util.Log.e("MainActivity", "Failed to navigate to route '$resolvedTarget'", e)
                                runCatching {
                                    navController.navigate(Screen.Home.route) {
                                        launchSingleTop = true
                                    }
                                }
                            }
                        }
                        pendingRouteFlow.value = null
                    }
                }

                // Track recently opened tools in local history off the main thread
                LaunchedEffect(navBackStackEntry) {
                    val tool = resolveToolFromBackStack(navBackStackEntry)
                    if (tool != null) {
                        val appContext = this@MainActivity.applicationContext
                        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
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
                                fadeIn(tween(110, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(110, easing = FastOutSlowInEasing)) { it / 20 }
                            }
                        },
                        exitTransition = {
                            if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                fadeOut(tween(90, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(animationSpec = tween(90, easing = FastOutSlowInEasing)) { -it / 24 }
                            }
                        },
                        popEnterTransition = {
                            if (reducedMotion) {
                                EnterTransition.None
                            } else {
                                fadeIn(tween(110, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(animationSpec = tween(110, easing = FastOutSlowInEasing)) { -it / 20 }
                            }
                        },
                        popExitTransition = {
                            if (reducedMotion) {
                                ExitTransition.None
                            } else {
                                fadeOut(tween(90, easing = FastOutSlowInEasing)) +
                                    slideOutHorizontally(animationSpec = tween(90, easing = FastOutSlowInEasing)) { it / 24 }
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
                        composable(Screen.NetworkDashboard.route) {
                            NetworkDashboardScreen(
                                onBackClick = { navController.popBackStack() },
                                onNavigateToRoute = { route ->
                                    navController.navigate(route) { launchSingleTop = true }
                                }
                            )
                        }
                        composable(Screen.WifiAnalyzer.route) {
                            WifiAnalyzerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.SpeedTest.route) {
                            SpeedTestScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.PingTest.route) {
                            PingTestScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.DnsLookup.route) {
                            DnsLookupScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Weather.route) {
                            WeatherScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.IpInfo.route) {
                            IpInfoScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.ConnectionMonitor.route) {
                            ConnectionMonitorScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.NetworkReport.route) {
                            NetworkReportScreen(onBackClick = { navController.popBackStack() })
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
                        composable(Screen.Magnetometer.route) {
                            MagnetometerScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Altimeter.route) {
                            AltimeterScreen(onBackClick = { navController.popBackStack() })
                        }
                        composable(Screen.Flashlight.route) {
                            FlashlightScreen(onBackClick = { navController.popBackStack() })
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
                        composable(Screen.ClearCache.route) {
                            ClearCacheScreen(onBackClick = { navController.popBackStack() })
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
                                onOpenHistory = { navController.navigate(Screen.History.route) }
                            )
                        }
                    }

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

    companion object {
        private val STATIC_VALID_ROUTES: Set<String> by lazy {
            setOf(
                Screen.Home.route,
                Screen.Explore.route,
                Screen.Favorites.route,
                Screen.History.route,
                Screen.Settings.route,
                Screen.Calculator.route,
                Screen.Converter.route,
                Screen.Network.route,
                Screen.Image.route,
                Screen.Pdf.route,
                Screen.Productivity.route,
                Screen.Developer.route,
                Screen.DeviceSystem.route,
                Screen.BasicCalculator.route,
                Screen.PercentageCalculator.route,
                Screen.AgeCalculator.route,
                Screen.WordCounter.route,
                Screen.CaseConverter.route,
                Screen.TextCleaner.route,
                Screen.QuickNotes.route,
                Screen.ImageCompressor.route,
                Screen.ImageResizer.route,
                Screen.ImageCropper.route,
                Screen.ColorPicker.route,
                Screen.MergePdf.route,
                Screen.SplitPdf.route,
                Screen.ImagesToPdf.route,
                Screen.RotatePdf.route,
                Screen.NetworkDashboard.route,
                Screen.WifiAnalyzer.route,
                Screen.SpeedTest.route,
                Screen.PingTest.route,
                Screen.DnsLookup.route,
                Screen.Weather.route,
                Screen.IpInfo.route,
                Screen.ConnectionMonitor.route,
                Screen.NetworkReport.route,
                Screen.Clock.route,
                Screen.Stopwatch.route,
                Screen.CountdownTimer.route,
                Screen.PomodoroTimer.route,
                Screen.Calendar.route,
                Screen.DailyTasks.route,
                Screen.Compass.route,
                Screen.BubbleLevel.route,
                Screen.SoundMeter.route,
                Screen.LightMeter.route,
                Screen.Magnetometer.route,
                Screen.Altimeter.route,
                Screen.Flashlight.route,
                Screen.JsonFormatter.route,
                Screen.QrGenerator.route,
                Screen.QrScanner.route,
                Screen.PasswordGenerator.route,
                Screen.UuidGenerator.route,
                Screen.TimestampConverter.route,
                Screen.Base64Encoder.route,
                Screen.BatteryInfo.route,
                Screen.DeviceInfo.route,
                Screen.HapticTester.route,
                Screen.BatteryMonitor.route,
                Screen.StorageAnalyzer.route,
                Screen.ClearCache.route,
                Screen.SensorTester.route
            ) + ToolRegistry.tools.map { it.route }
        }

        private val VALID_CONVERTER_TABS = setOf("length", "weight", "temperature", "currency")

        internal fun resolveSafeNavigationRoute(rawRoute: String?): String {
            val trimmed = rawRoute?.trim().orEmpty()
            if (trimmed.isEmpty()) return Screen.Home.route
            if (trimmed in STATIC_VALID_ROUTES) return trimmed

            if (trimmed.startsWith("category/")) {
                val categoryId = trimmed.removePrefix("category/")
                val matched = ToolRegistry.categoryById(categoryId)
                if (matched != null) return Screen.CategoryTools.createRoute(matched.id)
            }

            if (trimmed.startsWith("converter?tab=")) {
                val tab = trimmed.removePrefix("converter?tab=").lowercase(java.util.Locale.ROOT)
                if (tab in VALID_CONVERTER_TABS) return "converter?tab=$tab"
            }

            return Screen.Home.route
        }
    }
}
