package com.example.aerokit.ui.navigation

sealed class Screen(val route: String) {
    object Home : Screen("home")
    object Explore : Screen("explore")
    object CategoryTools : Screen("category/{categoryId}") {
        fun createRoute(categoryId: String): String = "category/$categoryId"
    }

    // Legacy / widget compatibility aliases & direct routes
    object Calculator : Screen("calculator")
    object Converter : Screen("converter")
    object Network : Screen("network")
    object Image : Screen("image")
    object Pdf : Screen("pdf")
    object Productivity : Screen("productivity")
    object Developer : Screen("developer")

    // Individual Tool Routes
    object BasicCalculator : Screen("tool/basic_calculator")
    object PercentageCalculator : Screen("tool/percentage_calculator")
    object AgeCalculator : Screen("tool/age_calculator")

    object WordCounter : Screen("tool/word_counter")
    object CaseConverter : Screen("tool/case_converter")
    object TextCleaner : Screen("tool/text_cleaner")
    object QuickNotes : Screen("tool/quick_notes")

    object ImageCompressor : Screen("tool/image_compressor")
    object ImageResizer : Screen("tool/image_resizer")
    object ImageCropper : Screen("tool/image_cropper")
    object ColorPicker : Screen("tool/color_picker")

    object MergePdf : Screen("tool/merge_pdf")
    object SplitPdf : Screen("tool/split_pdf")
    object ImagesToPdf : Screen("tool/images_to_pdf")
    object RotatePdf : Screen("tool/rotate_pdf")

    object NetworkDashboard : Screen("tool/network_dashboard")
    object WifiAnalyzer : Screen("tool/wifi_analyzer")
    object SpeedTest : Screen("tool/speed_test")
    object PingTest : Screen("tool/ping_test")
    object DnsLookup : Screen("tool/dns_lookup")
    object Weather : Screen("tool/weather")
    object IpInfo : Screen("tool/ip_info")
    object ConnectionMonitor : Screen("tool/connection_monitor")
    object NetworkReport : Screen("tool/network_report")

    object Clock : Screen("tool/clock")
    object Stopwatch : Screen("tool/stopwatch")
    object CountdownTimer : Screen("tool/countdown_timer")
    object PomodoroTimer : Screen("tool/pomodoro_timer")
    object Calendar : Screen("tool/calendar")
    object DailyTasks : Screen("tool/daily_tasks")
    object Compass : Screen("tool/compass")
    object BubbleLevel : Screen("tool/bubble_level")
    object SoundMeter : Screen("tool/sound_meter")
    object LightMeter : Screen("tool/light_meter")
    object Magnetometer : Screen("tool/magnetometer")
    object Altimeter : Screen("tool/altimeter")
    object Flashlight : Screen("tool/flashlight")

    object JsonFormatter : Screen("tool/json_formatter")
    object QrGenerator : Screen("tool/qr_generator")
    object QrScanner : Screen("tool/qr_scanner")
    object PasswordGenerator : Screen("tool/password_generator")
    object UuidGenerator : Screen("tool/uuid_generator")
    object TimestampConverter : Screen("tool/timestamp_converter")
    object Base64Encoder : Screen("tool/base64_encoder")
    object BatteryInfo : Screen("tool/battery_info")
    object DeviceInfo : Screen("tool/device_info")
    object HapticTester : Screen("tool/haptic_tester")

    // Device & System Category & Tools
    object DeviceSystem : Screen("device_system")
    object BatteryMonitor : Screen("tool/battery_monitor")
    object StorageAnalyzer : Screen("tool/storage_analyzer")
    object ClearCache : Screen("tool/clear_cache")
    object SensorTester : Screen("tool/sensor_tester")

    object Favorites : Screen("favorites")
    object History : Screen("history")
    object Settings : Screen("settings")
    object SettingsAppearance : Screen("settings/appearance")
    object SettingsGeneral : Screen("settings/general")
    object SettingsTools : Screen("settings/tools")
    object SettingsStorage : Screen("settings/storage")
    object SettingsAbout : Screen("settings/about")
}
