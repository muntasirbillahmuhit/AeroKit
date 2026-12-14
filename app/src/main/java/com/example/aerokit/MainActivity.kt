package com.example.aerokit

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.aerokit.ui.icons.AeroNavigationIcon
import com.example.aerokit.ui.icons.AeroVectors
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.ui.screens.CalculatorScreen
import com.example.aerokit.ui.screens.ConverterScreen
import com.example.aerokit.ui.screens.DeveloperScreen
import com.example.aerokit.ui.screens.ExploreScreen
import com.example.aerokit.ui.screens.FavoritesScreen
import com.example.aerokit.ui.screens.HistoryScreen
import com.example.aerokit.ui.screens.HomeScreen
import com.example.aerokit.ui.screens.ImageScreen
import com.example.aerokit.ui.screens.NetworkScreen
import com.example.aerokit.ui.screens.PdfScreen
import com.example.aerokit.ui.screens.ProductivityScreen
import com.example.aerokit.ui.screens.SettingsScreen
import com.example.aerokit.ui.theme.AeroKitTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var darkTheme by remember { mutableStateOf(false) }

            AeroKitTheme(darkTheme = darkTheme) {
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

                Scaffold(
                    bottomBar = {
                        val showBottomBar = currentRoute in listOf(
                            Screen.Home.route,
                            Screen.Explore.route,
                            Screen.Favorites.route,
                            Screen.Settings.route
                        )
                        if (showBottomBar) {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = currentRoute == Screen.Home.route,
                                    onClick = { navController.navigate(Screen.Home.route) },
                                    icon = {
                                        AeroNavigationIcon(
                                            selectedVector = AeroVectors.HomeFilled,
                                            unselectedVector = AeroVectors.HomeOutlined,
                                            contentDescription = "Home",
                                            selected = currentRoute == Screen.Home.route
                                        )
                                    },
                                    label = { Text("Home") }
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Screen.Explore.route,
                                    onClick = { navController.navigate(Screen.Explore.route) },
                                    icon = {
                                        AeroNavigationIcon(
                                            selectedVector = AeroVectors.ExploreFilled,
                                            unselectedVector = AeroVectors.ExploreOutlined,
                                            contentDescription = "Explore",
                                            selected = currentRoute == Screen.Explore.route
                                        )
                                    },
                                    label = { Text("Explore") }
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Screen.Favorites.route,
                                    onClick = { navController.navigate(Screen.Favorites.route) },
                                    icon = {
                                        AeroNavigationIcon(
                                            selectedVector = AeroVectors.FavoritesFilled,
                                            unselectedVector = AeroVectors.FavoritesOutlined,
                                            contentDescription = "Favorites",
                                            selected = currentRoute == Screen.Favorites.route
                                        )
                                    },
                                    label = { Text("Favorites") }
                                )
                                NavigationBarItem(
                                    selected = currentRoute == Screen.Settings.route,
                                    onClick = { navController.navigate(Screen.Settings.route) },
                                    icon = {
                                        AeroNavigationIcon(
                                            selectedVector = AeroVectors.SettingsFilled,
                                            unselectedVector = AeroVectors.SettingsOutlined,
                                            contentDescription = "Settings",
                                            selected = currentRoute == Screen.Settings.route
                                        )
                                    },
                                    label = { Text("Settings") }
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = Screen.Home.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(Screen.Home.route) {
                            HomeScreen(
                                onNavigate = { route -> navController.navigate(route) }
                            )
                        }
                        composable(Screen.Explore.route) {
                            ExploreScreen(
                                onToolClick = { category, name ->
                                    if (category == "converter") {
                                        val tab = when {
                                            name.contains("Currency", ignoreCase = true) -> "currency"
                                            name.contains("Temperature", ignoreCase = true) -> "temperature"
                                            name.contains("Weight", ignoreCase = true) -> "weight"
                                            else -> "length"
                                        }
                                        navController.navigate("converter?tab=$tab")
                                    } else if (category == "text") {
                                        navController.navigate(Screen.Developer.route)
                                    } else {
                                        navController.navigate(category)
                                    }
                                }
                            )
                        }
                        composable(Screen.Calculator.route) { CalculatorScreen() }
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
                            ConverterScreen(initialTab = tab)
                        }
                        composable(Screen.Converter.route) { ConverterScreen() }
                        composable(Screen.Network.route) { NetworkScreen() }
                        composable(Screen.Image.route) { ImageScreen() }
                        composable(Screen.Pdf.route) { PdfScreen() }
                        composable(Screen.Productivity.route) { ProductivityScreen() }
                        composable(Screen.Developer.route) { DeveloperScreen() }
                        composable(Screen.Favorites.route) { FavoritesScreen() }
                        composable(Screen.History.route) { HistoryScreen() }
                        composable(Screen.Settings.route) {
                            SettingsScreen(
                                darkTheme = darkTheme,
                                onThemeChanged = { darkTheme = it }
                            )
                        }
                    }
                }
            }
        }
    }
}
