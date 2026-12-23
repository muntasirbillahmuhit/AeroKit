package com.example.aerokit.ui.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.features.cache.ui.ClearCacheScreen
import com.example.aerokit.ui.components.AeroPermissionNavigator
import com.example.aerokit.ui.screens.*
import com.example.aerokit.ui.screens.settings.*

/**
 * Main navigation graph housing all AeroKit top-level tabs, category views, and 55+ utility routes.
 * Permission-dependent tool entries are routed through [permissionNavigator].
 */
@Composable
fun AeroNavHost(
    navController: NavHostController,
    reducedMotion: Boolean,
    bottomBarRoutes: Set<String>,
    onNavigateBottomTab: (String) -> Unit,
    permissionNavigator: AeroPermissionNavigator,
    modifier: Modifier = Modifier
) {
    val popBack: () -> Unit = { navController.popBackStack() }
    val openTool: (String) -> Unit = { route -> permissionNavigator.openRoute(route) }

    NavHost(
        navController = navController,
        startDestination = Screen.Home.route,
        modifier = modifier.fillMaxSize(),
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
                        onNavigateBottomTab(route)
                    } else {
                        openTool(route)
                    }
                }
            )
        }
        composable(Screen.Explore.route) {
            ExploreScreen(
                onToolClick = { tool -> openTool(tool.route) }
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
                    onToolClick = { tool -> openTool(tool.route) },
                    onBackClick = popBack
                )
            } else {
                CategoryToolsScreen(
                    categoryId = categoryId,
                    onToolClick = { tool -> openTool(tool.route) },
                    onBackClick = popBack
                )
            }
        }

        // Legacy / Widget category aliases routed consistently through CategoryToolsScreen
        composable(Screen.Network.route) {
            CategoryToolsScreen(
                categoryId = ToolRegistry.CATEGORY_NETWORK,
                onToolClick = { tool -> openTool(tool.route) },
                onBackClick = popBack
            )
        }
        composable(Screen.Image.route) {
            CategoryToolsScreen(
                categoryId = ToolRegistry.CATEGORY_IMAGE,
                onToolClick = { tool -> openTool(tool.route) },
                onBackClick = popBack
            )
        }
        composable(Screen.Pdf.route) {
            CategoryToolsScreen(
                categoryId = ToolRegistry.CATEGORY_PDF,
                onToolClick = { tool -> openTool(tool.route) },
                onBackClick = popBack
            )
        }
        composable(Screen.Productivity.route) {
            CategoryToolsScreen(
                categoryId = ToolRegistry.CATEGORY_PRODUCTIVITY,
                onToolClick = { tool -> openTool(tool.route) },
                onBackClick = popBack
            )
        }
        composable(Screen.Developer.route) {
            CategoryToolsScreen(
                categoryId = ToolRegistry.CATEGORY_DEVELOPER,
                onToolClick = { tool -> openTool(tool.route) },
                onBackClick = popBack
            )
        }
        composable(Screen.DeviceSystem.route) {
            DeviceSystemScreen(
                onToolClick = { tool -> openTool(tool.route) },
                onBackClick = popBack
            )
        }

        // Calculators
        composable(Screen.Calculator.route) { CalculatorScreen(onBackClick = popBack) }
        composable(Screen.BasicCalculator.route) { BasicCalculatorScreen(onBackClick = popBack) }
        composable(Screen.PercentageCalculator.route) { PercentageCalculatorScreen(onBackClick = popBack) }
        composable(Screen.AgeCalculator.route) { AgeCalculatorScreen(onBackClick = popBack) }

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
            ConverterScreen(initialTab = tab, onBackClick = popBack)
        }
        composable(Screen.Converter.route) { ConverterScreen(onBackClick = popBack) }

        // Text Tools
        composable(Screen.WordCounter.route) { WordCounterScreen(onBackClick = popBack) }
        composable(Screen.CaseConverter.route) { CaseConverterScreen(onBackClick = popBack) }
        composable(Screen.TextCleaner.route) { TextCleanerScreen(onBackClick = popBack) }
        composable(Screen.QuickNotes.route) { QuickNotesScreen(onBackClick = popBack) }

        // Image Tools
        composable(Screen.ImageCompressor.route) { ImageCompressorScreen(onBackClick = popBack) }
        composable(Screen.ImageResizer.route) { ImageResizerScreen(onBackClick = popBack) }
        composable(Screen.ImageCropper.route) { ImageCropperScreen(onBackClick = popBack) }
        composable(Screen.ColorPicker.route) { ColorPickerScreen(onBackClick = popBack) }

        // PDF Tools
        composable(Screen.MergePdf.route) { MergePdfScreen(onBackClick = popBack) }
        composable(Screen.SplitPdf.route) { SplitPdfScreen(onBackClick = popBack) }
        composable(Screen.ImagesToPdf.route) { ImagesToPdfScreen(onBackClick = popBack) }
        composable(Screen.RotatePdf.route) { RotatePdfScreen(onBackClick = popBack) }

        // Network Tools
        composable(Screen.NetworkDashboard.route) {
            NetworkDashboardScreen(
                onBackClick = popBack,
                onNavigateToRoute = openTool
            )
        }
        composable(Screen.WifiAnalyzer.route) { WifiAnalyzerScreen(onBackClick = popBack) }
        composable(Screen.SpeedTest.route) { SpeedTestScreen(onBackClick = popBack) }
        composable(Screen.PingTest.route) { PingTestScreen(onBackClick = popBack) }
        composable(Screen.DnsLookup.route) { DnsLookupScreen(onBackClick = popBack) }
        composable(Screen.Weather.route) { WeatherScreen(onBackClick = popBack) }
        composable(Screen.IpInfo.route) { IpInfoScreen(onBackClick = popBack) }
        composable(Screen.ConnectionMonitor.route) { ConnectionMonitorScreen(onBackClick = popBack) }
        composable(Screen.NetworkReport.route) { NetworkReportScreen(onBackClick = popBack) }

        // Productivity Tools
        composable(Screen.Clock.route) { ClockScreen(onBackClick = popBack) }
        composable(Screen.Stopwatch.route) { StopwatchScreen(onBackClick = popBack) }
        composable(Screen.CountdownTimer.route) { CountdownTimerScreen(onBackClick = popBack) }
        composable(Screen.PomodoroTimer.route) { PomodoroTimerScreen(onBackClick = popBack) }
        composable(Screen.Calendar.route) { CalendarScreen(onBackClick = popBack) }
        composable(Screen.DailyTasks.route) { DailyTasksScreen(onBackClick = popBack) }

        // Sensor & Hardware Tools
        composable(Screen.Compass.route) { CompassScreen(onBackClick = popBack) }
        composable(Screen.BubbleLevel.route) { BubbleLevelScreen(onBackClick = popBack) }
        composable(Screen.SoundMeter.route) { SoundMeterScreen(onBackClick = popBack) }
        composable(Screen.LightMeter.route) { LightMeterScreen(onBackClick = popBack) }
        composable(Screen.Magnetometer.route) { MagnetometerScreen(onBackClick = popBack) }
        composable(Screen.Altimeter.route) { AltimeterScreen(onBackClick = popBack) }
        composable(Screen.Flashlight.route) { FlashlightScreen(onBackClick = popBack) }

        // Developer Tools
        composable(Screen.JsonFormatter.route) { JsonFormatterScreen(onBackClick = popBack) }
        composable(Screen.QrGenerator.route) { QrGeneratorScreen(onBackClick = popBack) }
        composable(Screen.QrScanner.route) { QrScannerScreen(onBackClick = popBack) }
        composable(Screen.PasswordGenerator.route) { PasswordGeneratorScreen(onBackClick = popBack) }
        composable(Screen.UuidGenerator.route) { UuidGeneratorScreen(onBackClick = popBack) }
        composable(Screen.TimestampConverter.route) { TimestampConverterScreen(onBackClick = popBack) }
        composable(Screen.Base64Encoder.route) { Base64EncoderScreen(onBackClick = popBack) }

        // Device & System Tools
        composable(Screen.BatteryInfo.route) { BatteryMonitorScreen(onBackClick = popBack) }
        composable(Screen.DeviceInfo.route) { DeviceInfoScreen(onBackClick = popBack) }
        composable(Screen.HapticTester.route) { HapticTesterScreen(onBackClick = popBack) }
        composable(Screen.BatteryMonitor.route) { BatteryMonitorScreen(onBackClick = popBack) }
        composable(Screen.StorageAnalyzer.route) { StorageAnalyzerScreen(onBackClick = popBack) }
        composable(Screen.ClearCache.route) { ClearCacheScreen(onBackClick = popBack) }
        composable(Screen.SensorTester.route) { SensorTesterScreen(onBackClick = popBack) }

        // Bottom Tabs & Secondary Flows
        composable(Screen.Favorites.route) {
            FavoritesScreen(
                onToolClick = { tool -> openTool(tool.route) },
                onExploreClick = { onNavigateBottomTab(Screen.Explore.route) }
            )
        }
        composable(Screen.History.route) {
            HistoryScreen(
                onToolClick = { tool -> openTool(tool.route) },
                onExploreClick = { onNavigateBottomTab(Screen.Explore.route) },
                onBackClick = popBack
            )
        }
        composable(Screen.Settings.route) {
            SettingsScreen(
                onOpenCategory = { route ->
                    navController.navigate(route) {
                        launchSingleTop = true
                    }
                }
            )
        }
        composable(Screen.SettingsAppearance.route) {
            SettingsAppearanceScreen(onBackClick = popBack)
        }
        composable(Screen.SettingsGeneral.route) {
            SettingsGeneralScreen(onBackClick = popBack)
        }
        composable(Screen.SettingsTools.route) {
            SettingsToolsScreen(
                onBackClick = popBack,
                onOpenRoute = { route ->
                    if (route in bottomBarRoutes) {
                        onNavigateBottomTab(route)
                    } else {
                        openTool(route)
                    }
                }
            )
        }
        composable(Screen.SettingsStorage.route) {
            SettingsStorageScreen(
                onBackClick = popBack,
                onOpenHistory = {
                    navController.navigate(Screen.History.route) {
                        launchSingleTop = true
                    }
                },
                onOpenRoute = openTool
            )
        }
        composable(Screen.SettingsAbout.route) {
            SettingsAboutScreen(onBackClick = popBack)
        }
    }
}
