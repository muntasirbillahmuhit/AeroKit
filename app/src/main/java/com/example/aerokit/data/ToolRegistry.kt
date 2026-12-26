package com.example.aerokit.data

import androidx.compose.runtime.Immutable
import com.example.aerokit.ui.icons.AeroCategory
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.navigation.Screen
import java.util.Locale

/**
 * Single source of truth for AeroKit categories and tools.
 */
@Immutable
data class AeroCategoryInfo(
    val id: String,
    val category: AeroCategory,
    val name: String,
    val description: String
) {
    val route: String get() = Screen.CategoryTools.createRoute(id)
}

@Immutable
data class AeroToolItem(
    val id: String,
    val name: String,
    val description: String,
    val categoryId: String,
    val icon: AeroTool,
    val route: String,
    val shortSubtitle: String = description
)

object ToolRegistry {

    const val CATEGORY_CALCULATOR = "calculator"
    const val CATEGORY_CONVERTER = "converter"
    const val CATEGORY_TEXT = "text"
    const val CATEGORY_IMAGE = "image"
    const val CATEGORY_PDF = "pdf"
    const val CATEGORY_NETWORK = "network"
    const val CATEGORY_PRODUCTIVITY = "productivity"
    const val CATEGORY_SENSORS = "sensors"
    const val CATEGORY_DEVELOPER = "developer"
    const val CATEGORY_SYSTEM = "system"

    val categories: List<AeroCategoryInfo> = listOf(
        AeroCategoryInfo(
            id = CATEGORY_CALCULATOR,
            category = AeroCategory.CALCULATOR,
            name = "Calculators",
            description = "Everyday arithmetic, scientific math, percentages, and age calculation."
        ),
        AeroCategoryInfo(
            id = CATEGORY_CONVERTER,
            category = AeroCategory.CONVERTER,
            name = "Converters",
            description = "Convert length, weight, temperature, and live exchange rates."
        ),
        AeroCategoryInfo(
            id = CATEGORY_TEXT,
            category = AeroCategory.TEXT,
            name = "Text Tools",
            description = "Count words, transform letter case, clean text, and save quick notes."
        ),
        AeroCategoryInfo(
            id = CATEGORY_IMAGE,
            category = AeroCategory.IMAGE,
            name = "Image Tools",
            description = "Compress, resize, crop images, and extract color values."
        ),
        AeroCategoryInfo(
            id = CATEGORY_PDF,
            category = AeroCategory.PDF,
            name = "PDF Tools",
            description = "Merge, split, rotate, and convert photos into PDF documents."
        ),
        AeroCategoryInfo(
            id = CATEGORY_NETWORK,
            category = AeroCategory.NETWORK,
            name = "Network",
            description = "Network dashboard, Wi-Fi analyzer, speed test, ping, DNS lookup, IP info, monitor, and reports."
        ),
        AeroCategoryInfo(
            id = CATEGORY_PRODUCTIVITY,
            category = AeroCategory.PRODUCTIVITY,
            name = "Productivity",
            description = "World clock, live weather, stopwatch, timers, Pomodoro focus, calendar, and tasks."
        ),
        AeroCategoryInfo(
            id = CATEGORY_SENSORS,
            category = AeroCategory.SENSORS,
            name = "Sensors",
            description = "Compass, bubble level, sound meter, light meter, magnetometer, altimeter, and flashlight."
        ),
        AeroCategoryInfo(
            id = CATEGORY_DEVELOPER,
            category = AeroCategory.DEVELOPER,
            name = "Developer Tools",
            description = "JSON, QR codes, passwords, UUIDs, timestamps, Base64, and haptic diagnostics."
        ),
        AeroCategoryInfo(
            id = CATEGORY_SYSTEM,
            category = AeroCategory.SYSTEM,
            name = "Device & System",
            description = "Explore your device hardware, monitor battery performance, analyze storage, clear app cache and test hardware sensors."
        )
    )

    val tools: List<AeroToolItem> = listOf(
        // --- CALCULATORS ---
        AeroToolItem(
            id = "basic_calculator",
            name = "Basic Calculator",
            description = "Fast everyday arithmetic with clear expression display.",
            categoryId = CATEGORY_CALCULATOR,
            icon = AeroTool.CALCULATOR,
            route = Screen.BasicCalculator.route,
            shortSubtitle = "Everyday math"
        ),
        AeroToolItem(
            id = "scientific_calculator",
            name = "Scientific Calculator",
            description = "Advanced AeroSci scientific, matrix, vector, and trigonometric calculator.",
            categoryId = CATEGORY_CALCULATOR,
            icon = AeroTool.SCIENTIFIC_CALCULATOR,
            route = Screen.Calculator.route,
            shortSubtitle = "AeroSci engine"
        ),
        AeroToolItem(
            id = "percentage_calculator",
            name = "Percentage Calculator",
            description = "Compute percentages, percentage change, and discounts.",
            categoryId = CATEGORY_CALCULATOR,
            icon = AeroTool.PERCENTAGE,
            route = Screen.PercentageCalculator.route,
            shortSubtitle = "Ratios & discounts"
        ),
        AeroToolItem(
            id = "age_calculator",
            name = "Age Calculator",
            description = "Calculate exact age in years, months, days, and next birthday.",
            categoryId = CATEGORY_CALCULATOR,
            icon = AeroTool.AGE_CALCULATOR,
            route = Screen.AgeCalculator.route,
            shortSubtitle = "Date of birth"
        ),

        // --- CONVERTERS ---
        AeroToolItem(
            id = "length_converter",
            name = "Length Converter",
            description = "Convert meters, kilometers, miles, feet, inches, and more.",
            categoryId = CATEGORY_CONVERTER,
            icon = AeroTool.UNIT_CONVERTER,
            route = "converter?tab=length",
            shortSubtitle = "Metric & imperial"
        ),
        AeroToolItem(
            id = "weight_converter",
            name = "Weight Converter",
            description = "Convert kilograms, grams, pounds, ounces, and stones.",
            categoryId = CATEGORY_CONVERTER,
            icon = AeroTool.UNIT_CONVERTER,
            route = "converter?tab=weight",
            shortSubtitle = "Mass & weight"
        ),
        AeroToolItem(
            id = "temperature_converter",
            name = "Temperature Converter",
            description = "Convert Celsius, Fahrenheit, and Kelvin instantaneously.",
            categoryId = CATEGORY_CONVERTER,
            icon = AeroTool.TEMPERATURE_CONVERTER,
            route = "converter?tab=temperature",
            shortSubtitle = "°C, °F & K"
        ),
        AeroToolItem(
            id = "currency_converter",
            name = "Currency Converter",
            description = "Convert 25 global currencies using live market exchange rates.",
            categoryId = CATEGORY_CONVERTER,
            icon = AeroTool.CURRENCY_CONVERTER,
            route = "converter?tab=currency",
            shortSubtitle = "Live exchange"
        ),

        // --- TEXT TOOLS ---
        AeroToolItem(
            id = "word_counter",
            name = "Word Counter",
            description = "Count words, characters, sentences, lines, and reading time.",
            categoryId = CATEGORY_TEXT,
            icon = AeroTool.TEXT_TOOLS,
            route = Screen.WordCounter.route,
            shortSubtitle = "Words & chars"
        ),
        AeroToolItem(
            id = "case_converter",
            name = "Case Converter",
            description = "Switch between UPPER, lower, Title, camelCase, and snake_case.",
            categoryId = CATEGORY_TEXT,
            icon = AeroTool.TEXT_TOOLS,
            route = Screen.CaseConverter.route,
            shortSubtitle = "Letter case"
        ),
        AeroToolItem(
            id = "text_cleaner",
            name = "Text Cleaner",
            description = "Trim extra spaces, strip blank lines, deduplicate, and sort lines.",
            categoryId = CATEGORY_TEXT,
            icon = AeroTool.TEXT_TOOLS,
            route = Screen.TextCleaner.route,
            shortSubtitle = "Clean & sort"
        ),
        AeroToolItem(
            id = "quick_notes",
            name = "Quick Notes",
            description = "Write, organize, and save quick local notes.",
            categoryId = CATEGORY_TEXT,
            icon = AeroTool.NOTES,
            route = Screen.QuickNotes.route,
            shortSubtitle = "Saved notes"
        ),

        // --- IMAGE TOOLS ---
        AeroToolItem(
            id = "image_compressor",
            name = "Image Compressor",
            description = "Reduce JPEG or WebP image file size with adjustable quality.",
            categoryId = CATEGORY_IMAGE,
            icon = AeroTool.IMAGE_TOOLS,
            route = Screen.ImageCompressor.route,
            shortSubtitle = "Shrink file size"
        ),
        AeroToolItem(
            id = "image_resizer",
            name = "Image Resizer",
            description = "Resize images to exact pixel dimensions with aspect lock.",
            categoryId = CATEGORY_IMAGE,
            icon = AeroTool.IMAGE_TOOLS,
            route = Screen.ImageResizer.route,
            shortSubtitle = "Scale pixels"
        ),
        AeroToolItem(
            id = "image_cropper",
            name = "Image Cropper",
            description = "Crop photos to 1:1, 4:3, 16:9, or custom proportions and save.",
            categoryId = CATEGORY_IMAGE,
            icon = AeroTool.IMAGE_TOOLS,
            route = Screen.ImageCropper.route,
            shortSubtitle = "Crop photos"
        ),
        AeroToolItem(
            id = "color_picker",
            name = "Color Picker",
            description = "Tap any photo pixel or adjust sliders to inspect HEX and RGB.",
            categoryId = CATEGORY_IMAGE,
            icon = AeroTool.COLOR_PICKER,
            route = Screen.ColorPicker.route,
            shortSubtitle = "HEX & RGB"
        ),

        // --- PDF TOOLS ---
        AeroToolItem(
            id = "merge_pdf",
            name = "Merge PDF",
            description = "Combine two or more PDF documents into a single file.",
            categoryId = CATEGORY_PDF,
            icon = AeroTool.PDF_TOOLS,
            route = Screen.MergePdf.route,
            shortSubtitle = "Combine PDFs"
        ),
        AeroToolItem(
            id = "split_pdf",
            name = "Split PDF",
            description = "Extract a specific page range from a PDF into a new document.",
            categoryId = CATEGORY_PDF,
            icon = AeroTool.PDF_TOOLS,
            route = Screen.SplitPdf.route,
            shortSubtitle = "Extract pages"
        ),
        AeroToolItem(
            id = "images_to_pdf",
            name = "Images to PDF",
            description = "Turn selected gallery photos into a clean multi-page PDF.",
            categoryId = CATEGORY_PDF,
            icon = AeroTool.PDF_TOOLS,
            route = Screen.ImagesToPdf.route,
            shortSubtitle = "Photos to PDF"
        ),
        AeroToolItem(
            id = "rotate_pdf",
            name = "Rotate PDF",
            description = "Rotate PDF pages by 90°, 180°, or 270° and export.",
            categoryId = CATEGORY_PDF,
            icon = AeroTool.PDF_TOOLS,
            route = Screen.RotatePdf.route,
            shortSubtitle = "Fix orientation"
        ),

        // --- NETWORK ---
        AeroToolItem(
            id = "network_dashboard",
            name = "Network Dashboard",
            description = "Live connection status, transport type, local IP, interfaces, Wi-Fi & cellular telemetry.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.NETWORK_TOOLS,
            route = Screen.NetworkDashboard.route,
            shortSubtitle = "Live connectivity hub"
        ),
        AeroToolItem(
            id = "wifi_analyzer",
            name = "Wi-Fi Analyzer",
            description = "Inspect SSID, BSSID, frequency, channel, signal dBm, link speed, and nearby networks where permitted.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.WIFI_ANALYZER,
            route = Screen.WifiAnalyzer.route,
            shortSubtitle = "Channel & signal dBm"
        ),
        AeroToolItem(
            id = "speed_test",
            name = "Internet Speed Test",
            description = "Measure real download, upload, ping, jitter, and stability via LibreSpeed.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.SPEED_TEST,
            route = Screen.SpeedTest.route,
            shortSubtitle = "LibreSpeed test"
        ),
        AeroToolItem(
            id = "ping_test",
            name = "Ping Test",
            description = "Measure latency, jitter, and packet loss to any hostname or IP with ICMP & TCP probes.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.PING_TEST,
            route = Screen.PingTest.route,
            shortSubtitle = "RTT & packet loss"
        ),
        AeroToolItem(
            id = "dns_lookup",
            name = "DNS Lookup",
            description = "Resolve IPv4 (A) and IPv6 (AAAA) DNS records and lookup latency for any domain.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.DNS_LOOKUP,
            route = Screen.DnsLookup.route,
            shortSubtitle = "A & AAAA records"
        ),
        AeroToolItem(
            id = "ip_info",
            name = "IP Information",
            description = "Inspect active connection type, local IP, dual-stack public IPv4/IPv6, and geolocation.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.NETWORK_TOOLS,
            route = Screen.IpInfo.route,
            shortSubtitle = "Public & local IP"
        ),
        AeroToolItem(
            id = "connection_monitor",
            name = "Connection Monitor",
            description = "Track live connectivity changes and network switch history while active.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.CONNECTION_MONITOR,
            route = Screen.ConnectionMonitor.route,
            shortSubtitle = "Live transition log"
        ),
        AeroToolItem(
            id = "network_report",
            name = "Network Report",
            description = "Generate and share consolidated network diagnostics with explicit privacy controls.",
            categoryId = CATEGORY_NETWORK,
            icon = AeroTool.NETWORK_REPORT,
            route = Screen.NetworkReport.route,
            shortSubtitle = "Export diagnostics"
        ),

        // --- PRODUCTIVITY ---
        AeroToolItem(
            id = "clock",
            name = "World Clock",
            description = "View live local time alongside global city time zones.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.CLOCK,
            route = Screen.Clock.route,
            shortSubtitle = "World time"
        ),
        AeroToolItem(
            id = "weather",
            name = "Weather",
            description = "Check live temperature, wind speed, and humidity forecasts.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.WEATHER,
            route = Screen.Weather.route,
            shortSubtitle = "Live forecast"
        ),
        AeroToolItem(
            id = "stopwatch",
            name = "Precision Stopwatch",
            description = "Millisecond precision stopwatch with lap splits, best/worst analytics, and export.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.STOPWATCH,
            route = Screen.Stopwatch.route,
            shortSubtitle = "Lap splits & timing"
        ),
        AeroToolItem(
            id = "countdown_timer",
            name = "Countdown Timer",
            description = "Custom H:M:S countdown timer with progress dial, sound, vibration, and notification alarms.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.TIMER,
            route = Screen.CountdownTimer.route,
            shortSubtitle = "Alarms & presets"
        ),
        AeroToolItem(
            id = "pomodoro_timer",
            name = "Pomodoro Timer",
            description = "25-minute deep focus timer with session controls.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.POMODORO,
            route = Screen.PomodoroTimer.route,
            shortSubtitle = "Focus cycles"
        ),
        AeroToolItem(
            id = "calendar",
            name = "Calendar",
            description = "Browse months and inspect dates, weekdays, and week numbers.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.CALENDAR,
            route = Screen.Calendar.route,
            shortSubtitle = "Month view"
        ),
        AeroToolItem(
            id = "daily_tasks",
            name = "Daily Tasks",
            description = "Manage checklists and track completed daily tasks.",
            categoryId = CATEGORY_PRODUCTIVITY,
            icon = AeroTool.TASKS,
            route = Screen.DailyTasks.route,
            shortSubtitle = "Daily checklist"
        ),
        // --- SENSORS ---
        AeroToolItem(
            id = "compass",
            name = "Digital Compass",
            description = "Measure magnetic heading, target bearing lock, and field intensity via device orientation sensors.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.COMPASS,
            route = Screen.Compass.route,
            shortSubtitle = "Heading & bearing"
        ),
        AeroToolItem(
            id = "bubble_level",
            name = "Bubble Level",
            description = "Measure dual-axis pitch, roll, and surface tilt using gravity and accelerometer sensors.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.BUBBLE_LEVEL,
            route = Screen.BubbleLevel.route,
            shortSubtitle = "Pitch, roll & tilt"
        ),
        AeroToolItem(
            id = "sound_meter",
            name = "Sound Meter",
            description = "Measure real-time ambient noise levels in decibels (dB) via the device microphone.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.SOUND_METER,
            route = Screen.SoundMeter.route,
            shortSubtitle = "Decibel (dB) meter"
        ),
        AeroToolItem(
            id = "light_meter",
            name = "Light Meter",
            description = "Measure real-time ambient illuminance in lux using the device light sensor.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.LIGHT_METER,
            route = Screen.LightMeter.route,
            shortSubtitle = "Illuminance (lux)"
        ),
        AeroToolItem(
            id = "magnetometer",
            name = "Magnetometer",
            description = "Measure real-time 3-axis magnetic field strength in µT and mG, detect EMF and magnetic interference, and track peaks.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.MAGNETOMETER,
            route = Screen.Magnetometer.route,
            shortSubtitle = "3-axis µT & EMF"
        ),
        AeroToolItem(
            id = "altimeter",
            name = "Altimeter",
            description = "Measure real-time barometric pressure (hPa, inHg, mmHg) and altitude (m / ft) using the device barometer sensor.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.ALTIMETER,
            route = Screen.Altimeter.route,
            shortSubtitle = "Altitude & hPa"
        ),
        AeroToolItem(
            id = "flashlight",
            name = "Flashlight",
            description = "Camera LED torch utility with steady beam, adjustable strobe flashing, and SOS Morse distress mode.",
            categoryId = CATEGORY_SENSORS,
            icon = AeroTool.FLASHLIGHT,
            route = Screen.Flashlight.route,
            shortSubtitle = "Torch, strobe & SOS"
        ),

        // --- DEVELOPER TOOLS ---
        AeroToolItem(
            id = "json_formatter",
            name = "JSON Formatter",
            description = "Validate, pretty-print, and minify JSON payloads.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.JSON_FORMATTER,
            route = Screen.JsonFormatter.route,
            shortSubtitle = "Format & validate"
        ),
        AeroToolItem(
            id = "qr_generator",
            name = "QR Generator",
            description = "Generate scannable QR codes from text or URLs and export PNG.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.QR_GENERATOR,
            route = Screen.QrGenerator.route,
            shortSubtitle = "QR codes"
        ),
        AeroToolItem(
            id = "qr_scanner",
            name = "QR Scanner & Studio",
            description = "Scan QR codes and barcodes with CameraX or photos, and generate QR codes via ZXing.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.QR_SCANNER,
            route = Screen.QrScanner.route,
            shortSubtitle = "Scan & generate"
        ),
        AeroToolItem(
            id = "password_generator",
            name = "Password Generator",
            description = "Generate cryptographically strong passwords with custom rules.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.PASSWORD_GENERATOR,
            route = Screen.PasswordGenerator.route,
            shortSubtitle = "Secure random"
        ),
        AeroToolItem(
            id = "uuid_generator",
            name = "UUID Generator",
            description = "Generate batch RFC 4122 version-4 unique identifiers.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.UUID_GENERATOR,
            route = Screen.UuidGenerator.route,
            shortSubtitle = "UUID v4"
        ),
        AeroToolItem(
            id = "timestamp_converter",
            name = "Timestamp Converter",
            description = "Convert Unix epoch seconds/milliseconds to ISO & local dates.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.TIMESTAMP_CONVERTER,
            route = Screen.TimestampConverter.route,
            shortSubtitle = "Unix & ISO"
        ),
        AeroToolItem(
            id = "base64_encoder",
            name = "Base64 Encoder",
            description = "Encode and decode UTF-8 text and URL-safe Base64 strings.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.BASE64,
            route = Screen.Base64Encoder.route,
            shortSubtitle = "Encode & decode"
        ),
        AeroToolItem(
            id = "haptic_tester",
            name = "Vibration Meter",
            description = "Measure relative device acceleration and live vibration levels on an analog gauge.",
            categoryId = CATEGORY_DEVELOPER,
            icon = AeroTool.HAPTIC_TESTER,
            route = Screen.HapticTester.route,
            shortSubtitle = "Accelerometer gauge"
        ),

        // --- DEVICE & SYSTEM ---
        AeroToolItem(
            id = "device_info",
            name = "Device Information",
            description = "Inspect device hardware, Android OS details, memory, and display metrics.",
            categoryId = CATEGORY_SYSTEM,
            icon = AeroTool.DEVICE_INFO,
            route = Screen.DeviceInfo.route,
            shortSubtitle = "Hardware, OS & display"
        ),
        AeroToolItem(
            id = "battery_monitor",
            name = "Battery Monitor",
            description = "Monitor battery level, charging state, power source, temperature, and voltage.",
            categoryId = CATEGORY_SYSTEM,
            icon = AeroTool.BATTERY_INFO,
            route = Screen.BatteryMonitor.route,
            shortSubtitle = "Power, health & thermal"
        ),
        AeroToolItem(
            id = "storage_analyzer",
            name = "Storage Analyzer",
            description = "Analyze internal storage capacity and file composition breakdown.",
            categoryId = CATEGORY_SYSTEM,
            icon = AeroTool.STORAGE_ANALYZER,
            route = Screen.StorageAnalyzer.route,
            shortSubtitle = "Capacity & composition"
        ),
        AeroToolItem(
            id = "clear_cache",
            name = "Clear Cache",
            description = "Measure app cache sizes, clear AeroKit cache directly or via guided App Info steps, and review Room cleaning history.",
            categoryId = CATEGORY_SYSTEM,
            icon = AeroTool.CLEAR_CACHE,
            route = Screen.ClearCache.route,
            shortSubtitle = "App cache & history"
        ),
        AeroToolItem(
            id = "sensor_tester",
            name = "Sensor Tester",
            description = "Detect hardware sensors and visualize live motion, magnetic, light, and pressure readings.",
            categoryId = CATEGORY_SYSTEM,
            icon = AeroTool.SENSOR_TESTER,
            route = Screen.SensorTester.route,
            shortSubtitle = "Live hardware sensors"
        )
    )

    private val featuredIds = listOf(
        "scientific_calculator",
        "length_converter",
        "currency_converter",
        "pomodoro_timer",
        "speed_test",
        "json_formatter"
    )

    val featuredTools: List<AeroToolItem> by lazy {
        featuredIds.mapNotNull { id -> tools.firstOrNull { it.id == id } }
    }

    private val categoriesByIdMap: Map<String, AeroCategoryInfo> by lazy {
        categories.associateBy { it.id.lowercase(Locale.ROOT) }
    }

    private val toolsByIdMap: Map<String, AeroToolItem> by lazy {
        tools.associateBy { it.id.lowercase(Locale.ROOT) }
    }

    private val toolsByCategoryMap: Map<String, List<AeroToolItem>> by lazy {
        tools.groupBy { it.categoryId.lowercase(Locale.ROOT) }
    }

    private val sortedExploreTools: List<AeroToolItem> by lazy {
        tools.sortedBy { it.name.lowercase(Locale.ROOT) }
    }

    private val sortedExploreByCategoryMap: Map<String, List<AeroToolItem>> by lazy {
        toolsByCategoryMap.mapValues { (_, list) ->
            list.sortedBy { it.name.lowercase(Locale.ROOT) }
        }
    }

    fun categoryById(categoryId: String): AeroCategoryInfo? =
        categoriesByIdMap[categoryId.lowercase(Locale.ROOT)]

    fun toolsForCategory(categoryId: String): List<AeroToolItem> =
        toolsByCategoryMap[categoryId.lowercase(Locale.ROOT)].orEmpty()

    fun toolCountForCategory(categoryId: String): Int =
        toolsByCategoryMap[categoryId.lowercase(Locale.ROOT)]?.size ?: 0

    fun toolById(toolId: String): AeroToolItem? =
        toolsByIdMap[toolId.lowercase(Locale.ROOT)]

    fun searchTools(query: String, categoryId: String? = null): List<AeroToolItem> {
        val base = if (categoryId.isNullOrBlank()) tools else toolsForCategory(categoryId)
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return base
        return base.filter { tool ->
            val catName = categoryById(tool.categoryId)?.name.orEmpty()
            tool.name.contains(trimmed, ignoreCase = true) ||
                tool.description.contains(trimmed, ignoreCase = true) ||
                tool.categoryId.contains(trimmed, ignoreCase = true) ||
                catName.contains(trimmed, ignoreCase = true)
        }
    }

    fun exploreTools(query: String = "", categoryId: String? = null): List<AeroToolItem> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return if (categoryId.isNullOrBlank()) {
                sortedExploreTools
            } else {
                sortedExploreByCategoryMap[categoryId.lowercase(Locale.ROOT)].orEmpty()
            }
        }
        val base = if (categoryId.isNullOrBlank()) {
            sortedExploreTools
        } else {
            sortedExploreByCategoryMap[categoryId.lowercase(Locale.ROOT)].orEmpty()
        }
        return base.filter { tool ->
            val catName = categoryById(tool.categoryId)?.name.orEmpty()
            tool.name.contains(trimmed, ignoreCase = true) ||
                tool.description.contains(trimmed, ignoreCase = true) ||
                tool.categoryId.contains(trimmed, ignoreCase = true) ||
                catName.contains(trimmed, ignoreCase = true)
        }
    }
}
