package com.example.aerokit.ui.icons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.theme.AeroHaptics
import com.example.aerokit.ui.theme.AeroThemeTokens
import com.example.aerokit.ui.theme.LocalAeroDarkTheme
import com.example.aerokit.ui.theme.LocalAeroReducedMotion

/**
 * Exhaustive category registry for AeroKit tools.
 * Visual rendering follows monochrome industrial minimalism across all categories.
 */
enum class AeroCategory(
    val id: String,
    val title: String,
    val lightStart: Color,
    val lightEnd: Color,
    val darkStart: Color,
    val darkEnd: Color,
    val lightTint: Color,
    val darkTint: Color,
    val vector: ImageVector
) {
    CALCULATOR(
        id = "calculator",
        title = "Calculators",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.Calculator
    ),
    CONVERTER(
        id = "converter",
        title = "Converters",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.UnitConverter
    ),
    PRODUCTIVITY(
        id = "productivity",
        title = "Productivity",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.Stopwatch
    ),
    SENSORS(
        id = "sensors",
        title = "Sensors",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.SensorTester
    ),
    TEXT(
        id = "text",
        title = "Text Tools",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.TextTools
    ),
    IMAGE(
        id = "image",
        title = "Image Tools",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.ImageTools
    ),
    PDF(
        id = "pdf",
        title = "PDF Tools",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.PdfTools
    ),
    NETWORK(
        id = "network",
        title = "Network",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.NetworkTools
    ),
    DEVELOPER(
        id = "developer",
        title = "Developer Tools",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.DeveloperTools
    ),
    SYSTEM(
        id = "system",
        title = "Device & System",
        lightStart = Color(0xFFEBEBEB),
        lightEnd = Color(0xFFEBEBEB),
        darkStart = Color(0xFF242424),
        darkEnd = Color(0xFF242424),
        lightTint = Color(0xFF111111),
        darkTint = Color(0xFFFFFFFF),
        vector = AeroVectors.DeviceInfo
    );

    companion object {
        fun fromId(id: String): AeroCategory =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: DEVELOPER
    }
}

/**
 * Exhaustive registry of every AeroKit tool icon.
 */
enum class AeroTool(
    val id: String,
    val label: String,
    val category: AeroCategory,
    val vector: ImageVector
) {
    CALCULATOR("calculator", "Calculator", AeroCategory.CALCULATOR, AeroVectors.Calculator),
    SCIENTIFIC_CALCULATOR("scientific_calculator", "Scientific Calculator", AeroCategory.CALCULATOR, AeroVectors.ScientificCalculator),
    PERCENTAGE("percentage", "Percentage Calculator", AeroCategory.CALCULATOR, AeroVectors.Percentage),
    AGE_CALCULATOR("age_calculator", "Age Calculator", AeroCategory.CALCULATOR, AeroVectors.AgeCalculator),

    CLOCK("clock", "Clock", AeroCategory.PRODUCTIVITY, AeroVectors.Clock),
    STOPWATCH("stopwatch", "Stopwatch", AeroCategory.PRODUCTIVITY, AeroVectors.Stopwatch),
    TIMER("timer", "Countdown Timer", AeroCategory.PRODUCTIVITY, AeroVectors.Timer),
    POMODORO("pomodoro", "Pomodoro Timer", AeroCategory.PRODUCTIVITY, AeroVectors.Timer),
    CALENDAR("calendar", "Calendar", AeroCategory.PRODUCTIVITY, AeroVectors.Calendar),
    TASKS("tasks", "Daily Tasks", AeroCategory.PRODUCTIVITY, AeroVectors.Tasks),
    NOTES("notes", "Quick Notes", AeroCategory.TEXT, AeroVectors.Notes),

    UNIT_CONVERTER("unit_converter", "Unit Converter", AeroCategory.CONVERTER, AeroVectors.UnitConverter),
    TEMPERATURE_CONVERTER("temperature_converter", "Temperature Converter", AeroCategory.CONVERTER, AeroVectors.Temperature),
    CURRENCY_CONVERTER("currency_converter", "Currency Converter", AeroCategory.CONVERTER, AeroVectors.CurrencyConverter),

    QR_GENERATOR("qr_generator", "QR Generator", AeroCategory.DEVELOPER, AeroVectors.QrGenerator),
    QR_SCANNER("qr_scanner", "QR Scanner & Studio", AeroCategory.DEVELOPER, AeroVectors.QrScanner),
    COMPASS("compass", "Digital Compass", AeroCategory.SENSORS, AeroVectors.Compass),
    BUBBLE_LEVEL("bubble_level", "Bubble Level", AeroCategory.SENSORS, AeroVectors.BubbleLevel),
    SOUND_METER("sound_meter", "Sound Meter", AeroCategory.SENSORS, AeroVectors.SoundMeter),
    LIGHT_METER("light_meter", "Light Meter", AeroCategory.SENSORS, AeroVectors.LightMeter),
    MAGNETOMETER("magnetometer", "Magnetometer", AeroCategory.SENSORS, AeroVectors.Magnetometer),
    ALTIMETER("altimeter", "Altimeter", AeroCategory.SENSORS, AeroVectors.Altimeter),
    FLASHLIGHT("flashlight", "Flashlight", AeroCategory.SENSORS, AeroVectors.Flashlight),
    HAPTIC_TESTER("haptic_tester", "Haptic & Vibration Tester", AeroCategory.DEVELOPER, AeroVectors.HapticTester),
    PASSWORD_GENERATOR("password_generator", "Password Generator", AeroCategory.DEVELOPER, AeroVectors.PasswordGenerator),
    JSON_FORMATTER("json_formatter", "JSON Formatter", AeroCategory.DEVELOPER, AeroVectors.JsonFormatter),
    DEVELOPER_TOOLS("developer_tools", "Developer Tools", AeroCategory.DEVELOPER, AeroVectors.DeveloperTools),
    UUID_GENERATOR("uuid_generator", "UUID Generator", AeroCategory.DEVELOPER, AeroVectors.Uuid),
    TIMESTAMP_CONVERTER("timestamp_converter", "Timestamp Converter", AeroCategory.DEVELOPER, AeroVectors.Clock),
    BASE64("base64", "Base64 Encoder", AeroCategory.DEVELOPER, AeroVectors.DeveloperTools),

    BATTERY_INFO("battery_info", "Battery Monitor", AeroCategory.SYSTEM, AeroVectors.BatteryInfo),
    DEVICE_INFO("device_info", "Device Information", AeroCategory.SYSTEM, AeroVectors.DeviceInfo),
    STORAGE_ANALYZER("storage_analyzer", "Storage Analyzer", AeroCategory.SYSTEM, AeroVectors.StorageAnalyzer),
    CLEAR_CACHE("clear_cache", "Clear Cache", AeroCategory.SYSTEM, AeroVectors.ClearCache),
    SENSOR_TESTER("sensor_tester", "Sensor Tester", AeroCategory.SYSTEM, AeroVectors.SensorTester),
    SETTINGS("settings", "Settings", AeroCategory.SYSTEM, AeroVectors.SettingsOutlined),
    WIDGETS("widgets", "Home Screen Widgets", AeroCategory.CALCULATOR, AeroVectors.Widgets),
    TOOLBOX("toolbox", "AeroKit Toolbox", AeroCategory.CALCULATOR, AeroVectors.Toolbox),

    WEATHER("weather", "Weather", AeroCategory.PRODUCTIVITY, AeroVectors.Weather),
    NETWORK_TOOLS("network_tools", "Network Tools", AeroCategory.NETWORK, AeroVectors.NetworkTools),
    SPEED_TEST("speed_test", "Internet Speed Test", AeroCategory.NETWORK, AeroVectors.SpeedTest),
    WIFI_ANALYZER("wifi_analyzer", "Wi-Fi Analyzer", AeroCategory.NETWORK, AeroVectors.WifiAnalyzer),
    PING_TEST("ping_test", "Ping Test", AeroCategory.NETWORK, AeroVectors.PingTest),
    DNS_LOOKUP("dns_lookup", "DNS Lookup", AeroCategory.NETWORK, AeroVectors.DnsLookup),
    CONNECTION_MONITOR("connection_monitor", "Connection Monitor", AeroCategory.NETWORK, AeroVectors.ConnectionMonitor),
    NETWORK_REPORT("network_report", "Network Report", AeroCategory.NETWORK, AeroVectors.NetworkReport),

    TEXT_TOOLS("text_tools", "Text Tools", AeroCategory.TEXT, AeroVectors.TextTools),
    IMAGE_TOOLS("image_tools", "Image Tools", AeroCategory.IMAGE, AeroVectors.ImageTools),
    COLOR_PICKER("color_picker", "Color Picker", AeroCategory.IMAGE, AeroVectors.ColorPicker),
    PDF_TOOLS("pdf_tools", "PDF Tools", AeroCategory.PDF, AeroVectors.PdfTools),

    FAVORITES("favorites", "Favorites", AeroCategory.IMAGE, AeroVectors.FavoritesOutlined),
    HISTORY("history", "History", AeroCategory.TEXT, AeroVectors.History);

    companion object {
        fun resolveForName(name: String, categoryId: String): AeroTool {
            val lower = name.lowercase()
            return when {
                "scientific" in lower -> SCIENTIFIC_CALCULATOR
                "percentage" in lower -> PERCENTAGE
                "age" in lower -> AGE_CALCULATOR
                "calc" in lower -> CALCULATOR
                "currency" in lower -> CURRENCY_CONVERTER
                "temperature" in lower -> TEMPERATURE_CONVERTER
                "unit" in lower || "length" in lower || "weight" in lower -> UNIT_CONVERTER
                "stopwatch" in lower -> STOPWATCH
                "pomodoro" in lower || "timer" in lower || "countdown" in lower -> TIMER
                "clock" in lower -> CLOCK
                "calendar" in lower -> CALENDAR
                "task" in lower || "to-do" in lower || "todo" in lower -> TASKS
                "note" in lower -> NOTES
                "qr" in lower && "scan" in lower -> QR_SCANNER
                "qr" in lower -> QR_GENERATOR
                "compass" in lower || "heading" in lower -> COMPASS
                "bubble" in lower || "level" in lower || "tilt" in lower -> BUBBLE_LEVEL
                "decibel" in lower || "sound" in lower || "noise" in lower -> SOUND_METER
                "flashlight" in lower || "torch" in lower || "strobe" in lower || "sos" in lower -> FLASHLIGHT
                "light" in lower || "lux" in lower || "illuminance" in lower -> LIGHT_METER
                "magnet" in lower || "gauss" in lower || "tesla" in lower || "emf" in lower -> MAGNETOMETER
                "altim" in lower || "altitude" in lower || "elevat" in lower || "barom" in lower -> ALTIMETER
                "haptic" in lower || "vibrat" in lower || "motor" in lower -> HAPTIC_TESTER
                "password" in lower -> PASSWORD_GENERATOR
                "json" in lower -> JSON_FORMATTER
                "uuid" in lower -> UUID_GENERATOR
                "timestamp" in lower -> TIMESTAMP_CONVERTER
                "base64" in lower || "jwt" in lower -> BASE64
                "battery" in lower -> BATTERY_INFO
                "cache" in lower -> CLEAR_CACHE
                "storage" in lower || "disk" in lower -> STORAGE_ANALYZER
                "sensor" in lower || "gyro" in lower || "accel" in lower || "pressure" in lower || "proximity" in lower -> SENSOR_TESTER
                "device" in lower -> DEVICE_INFO
                "weather" in lower -> WEATHER
                "speed" in lower -> SPEED_TEST
                "wi-fi" in lower || "wifi" in lower -> WIFI_ANALYZER
                "ping" in lower -> PING_TEST
                "dns" in lower -> DNS_LOOKUP
                "monitor" in lower -> CONNECTION_MONITOR
                "report" in lower && categoryId.equals("network", ignoreCase = true) -> NETWORK_REPORT
                "ip" in lower || "network" in lower -> NETWORK_TOOLS
                "color" in lower -> COLOR_PICKER
                "image" in lower -> IMAGE_TOOLS
                "pdf" in lower -> PDF_TOOLS
                "word" in lower || "case" in lower || "text" in lower -> TEXT_TOOLS
                "widget" in lower -> WIDGETS
                "setting" in lower -> SETTINGS
                else -> when (categoryId.lowercase()) {
                    "calculator" -> CALCULATOR
                    "converter" -> UNIT_CONVERTER
                    "text" -> TEXT_TOOLS
                    "image" -> IMAGE_TOOLS
                    "pdf" -> PDF_TOOLS
                    "network" -> NETWORK_TOOLS
                    "productivity" -> STOPWATCH
                    "sensors" -> COMPASS
                    "system" -> DEVICE_INFO
                    else -> DEVELOPER_TOOLS
                }
            }
        }
    }
}

@Composable
fun AeroIconContainer(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    cornerRadius: Dp = 12.dp,
    backgroundColor: Color? = null,
    @Suppress("UNUSED_PARAMETER") gradientColors: List<Color>? = null,
    strokeWidth: Dp = 1.dp,
    strokeColor: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val palette = AeroThemeTokens.palette
    val shape = RoundedCornerShape(cornerRadius)
    val targetBg = backgroundColor ?: if (selected) palette.accent.copy(alpha = 0.12f) else palette.surfaceSecondary
    val targetStroke = strokeColor ?: if (selected) palette.accent else palette.divider

    if (onClick == null && !selected) {
        Box(
            modifier = modifier
                .size(size)
                .clip(shape)
                .background(targetBg)
                .then(
                    if (strokeWidth > 0.dp) {
                        Modifier.border(width = strokeWidth, color = targetStroke, shape = shape)
                    } else {
                        Modifier
                    }
                ),
            contentAlignment = contentAlignment
        ) {
            content()
        }
        return
    }

    val reducedMotion = LocalAeroReducedMotion.current
    val resolvedBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 100),
        label = "icon_container_bg"
    )
    val resolvedStrokeColor by animateColorAsState(
        targetValue = targetStroke,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 100),
        label = "icon_container_stroke"
    )

    val interactiveModifier = if (onClick != null) {
        val interactionSource = remember { MutableInteractionSource() }
        val isPressed by interactionSource.collectIsPressedAsState()
        val scale by animateFloatAsState(
            targetValue = if (!reducedMotion && isPressed) 0.94f else 1f,
            animationSpec = if (reducedMotion) snap() else tween(durationMillis = 90),
            label = "icon_container_scale"
        )
        Modifier
            .scale(scale)
            .size(size)
            .clip(shape)
            .background(resolvedBg)
            .then(
                if (strokeWidth > 0.dp) {
                    Modifier.border(width = strokeWidth, color = resolvedStrokeColor, shape = shape)
                } else {
                    Modifier
                }
            )
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
    } else {
        Modifier
            .size(size)
            .clip(shape)
            .background(resolvedBg)
            .then(
                if (strokeWidth > 0.dp) {
                    Modifier.border(width = strokeWidth, color = resolvedStrokeColor, shape = shape)
                } else {
                    Modifier
                }
            )
    }

    Box(
        modifier = modifier.then(interactiveModifier),
        contentAlignment = contentAlignment
    ) {
        content()
    }
}

@Composable
fun AeroToolIcon(
    tool: AeroTool,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = (size.value * 0.48f).dp,
    cornerRadius: Dp = 12.dp,
    backgroundColor: Color? = null,
    gradientColors: List<Color>? = null,
    strokeWidth: Dp = 1.dp,
    contentAlignment: Alignment = Alignment.Center,
    selected: Boolean = false,
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = LocalAeroDarkTheme.current,
    tintOverride: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val palette = AeroThemeTokens.palette
    val targetTint = tintOverride ?: if (selected) palette.accent else palette.textPrimary
    val resolvedTint = if (onClick != null || tintOverride != null) {
        val reducedMotion = LocalAeroReducedMotion.current
        val animated by animateColorAsState(
            targetValue = targetTint,
            animationSpec = if (reducedMotion) snap() else tween(durationMillis = 100),
            label = "tool_icon_tint"
        )
        animated
    } else {
        targetTint
    }

    AeroIconContainer(
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        backgroundColor = backgroundColor,
        gradientColors = gradientColors,
        strokeWidth = strokeWidth,
        strokeColor = if (selected) palette.accent else palette.divider,
        contentAlignment = contentAlignment,
        selected = selected,
        onClick = onClick
    ) {
        Icon(
            imageVector = tool.vector,
            contentDescription = tool.label,
            tint = resolvedTint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun AeroCategoryIcon(
    category: AeroCategory,
    modifier: Modifier = Modifier,
    size: Dp = 42.dp,
    iconSize: Dp = (size.value * 0.48f).dp,
    cornerRadius: Dp = 12.dp,
    backgroundColor: Color? = null,
    gradientColors: List<Color>? = null,
    strokeWidth: Dp = 1.dp,
    contentAlignment: Alignment = Alignment.Center,
    selected: Boolean = false,
    @Suppress("UNUSED_PARAMETER") darkTheme: Boolean = LocalAeroDarkTheme.current,
    onClick: (() -> Unit)? = null
) {
    val palette = AeroThemeTokens.palette
    val tint = if (selected) palette.accent else palette.textPrimary

    AeroIconContainer(
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        backgroundColor = backgroundColor,
        gradientColors = gradientColors,
        strokeWidth = strokeWidth,
        strokeColor = if (selected) palette.accent else palette.divider,
        contentAlignment = contentAlignment,
        selected = selected,
        onClick = onClick
    ) {
        Icon(
            imageVector = category.vector,
            contentDescription = category.title,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
fun AeroNavigationIcon(
    selectedVector: ImageVector,
    unselectedVector: ImageVector,
    contentDescription: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    size: Dp = 22.dp
) {
    val palette = AeroThemeTokens.palette
    val reducedMotion = LocalAeroReducedMotion.current
    val tint by animateColorAsState(
        targetValue = if (selected) palette.textPrimary else palette.textSecondary,
        animationSpec = if (reducedMotion) snap() else tween(durationMillis = 100),
        label = "nav_icon_tint"
    )

    Icon(
        imageVector = if (selected) selectedVector else unselectedVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier.size(size)
    )
}

@Composable
fun AeroActionIcon(
    vector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = AeroThemeTokens.palette.textPrimary,
    enableHaptics: Boolean = true,
    onClick: (() -> Unit)? = null
) {
    val context = LocalContext.current
    if (onClick != null) {
        IconButton(
            onClick = {
                if (enableHaptics) AeroHaptics.click(context)
                onClick()
            },
            modifier = modifier.minimumInteractiveComponentSize()
        ) {
            Icon(
                imageVector = vector,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(size)
            )
        }
    } else {
        Icon(
            imageVector = vector,
            contentDescription = contentDescription,
            tint = tint,
            modifier = modifier.size(size)
        )
    }
}
