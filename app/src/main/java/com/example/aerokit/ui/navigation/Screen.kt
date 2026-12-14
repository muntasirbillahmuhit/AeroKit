package com.example.aerokit.ui.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Explore : Screen("explore")
    object Calculator : Screen("calculator")
    object Converter : Screen("converter")
    object Network : Screen("network")
    object Image : Screen("image")
    object Pdf : Screen("pdf")
    object Productivity : Screen("productivity")
    object Developer : Screen("developer")
    object Favorites : Screen("favorites")
    object History : Screen("history")
    object Settings : Screen("settings")
}
