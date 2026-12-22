package com.example.aerokit.ui.navigation

import androidx.navigation.NavBackStackEntry
import com.example.aerokit.data.AeroToolItem
import com.example.aerokit.data.ToolRegistry
import java.util.Locale

/**
 * Centralized deep-link validation and back-stack tool resolution for AeroKit.
 */
object AeroRouteResolver {
    private val VALID_CONVERTER_TABS = setOf("length", "weight", "temperature", "currency")

    private val STATIC_VALID_ROUTES: Set<String> by lazy {
        setOf(
            Screen.Home.route,
            Screen.Explore.route,
            Screen.Favorites.route,
            Screen.History.route,
            Screen.Settings.route,
            Screen.SettingsAppearance.route,
            Screen.SettingsGeneral.route,
            Screen.SettingsTools.route,
            Screen.SettingsStorage.route,
            Screen.SettingsAbout.route,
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

    /**
     * Resolves an incoming deep-link route string to a known in-app route,
     * falling back to [Screen.Home.route] for empty or unrecognized targets.
     */
    fun resolveSafeNavigationRoute(rawRoute: String?): String {
        val trimmed = rawRoute?.trim().orEmpty()
        if (trimmed.isEmpty()) return Screen.Home.route
        if (trimmed in STATIC_VALID_ROUTES) return trimmed

        if (trimmed.startsWith("category/")) {
            val categoryId = trimmed.removePrefix("category/")
            val matched = ToolRegistry.categoryById(categoryId)
            if (matched != null) return Screen.CategoryTools.createRoute(matched.id)
        }

        if (trimmed.startsWith("converter?tab=")) {
            val tab = trimmed.removePrefix("converter?tab=").lowercase(Locale.ROOT)
            if (tab in VALID_CONVERTER_TABS) return "converter?tab=$tab"
        }

        return Screen.Home.route
    }

    /**
     * Maps the active [NavBackStackEntry] back to its corresponding [AeroToolItem], if any.
     */
    fun resolveToolFromBackStack(entry: NavBackStackEntry?): AeroToolItem? {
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
