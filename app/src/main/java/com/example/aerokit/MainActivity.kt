package com.example.aerokit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.aerokit.data.ThemePreferencesRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.*
import com.example.aerokit.ui.theme.AeroKitTheme
import com.example.aerokit.ui.theme.AeroThemeController
import com.example.aerokit.ui.theme.LiquidGlassBackdrop
import com.example.aerokit.ui.theme.LiquidGlassBottomBar
import com.example.aerokit.ui.theme.LiquidNavItem

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        ThemePreferencesRepository.ensureLoaded(this)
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
                val navController = rememberNavController()
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route ?: Screen.Home.route

                val routeExtra = intent?.getStringExtra("route")
                LaunchedEffect(routeExtra) {
                    if (!routeExtra.isNullOrBlank() && routeExtra != Screen.Home.route) {
                        try {
                            navController.navigate(routeExtra)
                        } catch (_: Exception) {}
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
                        LiquidNavItem(Screen.Home.route, "Home", AeroVectors.HomeFilled, AeroVectors.HomeOutlined),
                        LiquidNavItem(Screen.Explore.route, "Explore", AeroVectors.ExploreFilled, AeroVectors.ExploreOutlined),
                        LiquidNavItem(Screen.Favorites.route, "Favorites", AeroVectors.FavoritesFilled, AeroVectors.FavoritesOutlined),
                        LiquidNavItem(Screen.Settings.route, "Settings", AeroVectors.SettingsFilled, AeroVectors.SettingsOutlined)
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

                LiquidGlassBackdrop(darkTheme = darkTheme) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        NavHost(
                            navController = navController,
                            startDestination = Screen.Home.route,
                            modifier = Modifier.fillMaxSize(),
                            enterTransition = {
                                fadeIn(tween(220)) +
                                    scaleIn(initialScale = 0.98f, animationSpec = tween(220)) +
                                    slideInHorizontally(animationSpec = tween(220)) { it / 16 }
                            },
                            exitTransition = {
                                fadeOut(tween(180)) +
                                    slideOutHorizontally(animationSpec = tween(180)) { -it / 16 }
                            },
                            popEnterTransition = {
                                fadeIn(tween(220)) +
                                    scaleIn(initialScale = 0.98f, animationSpec = tween(220)) +
                                    slideInHorizontally(animationSpec = tween(220)) { -it / 16 }
                            },
                            popExitTransition = {
                                fadeOut(tween(180)) +
                                    slideOutHorizontally(animationSpec = tween(180)) { it / 16 }
                            }
                        ) {
                            composable(Screen.Home.route) {
                                HomeScreen(
                                    onNavigate = { route ->
                                        if (route == Screen.Explore.route) {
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
                                CategoryToolsScreen(
                                    categoryId = categoryId,
                                    onToolClick = { tool -> navController.navigate(tool.route) },
                                    onBackClick = { navController.popBackStack() }
                                )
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

                            // Calculators
                            composable(Screen.Calculator.route) { CalculatorScreen() }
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
                                BatteryInfoScreen(onBackClick = { navController.popBackStack() })
                            }
                            composable(Screen.DeviceInfo.route) {
                                DeviceInfoScreen(onBackClick = { navController.popBackStack() })
                            }
                            composable(Screen.HapticTester.route) {
                                HapticTesterScreen(onBackClick = { navController.popBackStack() })
                            }

                            // Bottom Tabs
                            composable(Screen.Favorites.route) { FavoritesScreen() }
                            composable(Screen.History.route) { HistoryScreen() }
                            composable(Screen.Settings.route) {
                                SettingsScreen(
                                    darkTheme = darkTheme,
                                    onThemeChanged = { enabled ->
                                        ThemePreferencesRepository.setDarkModeEnabled(this@MainActivity, enabled)
                                    }
                                )
                            }
                        }

                        AnimatedVisibility(
                            visible = showBottomBar,
                            enter = fadeIn(tween(200)) + slideInVertically(tween(240)) { it / 2 },
                            exit = fadeOut(tween(160)) + slideOutVertically(tween(180)) { it / 2 },
                            modifier = Modifier.align(Alignment.BottomCenter)
                        ) {
                            LiquidGlassBottomBar(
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
}
