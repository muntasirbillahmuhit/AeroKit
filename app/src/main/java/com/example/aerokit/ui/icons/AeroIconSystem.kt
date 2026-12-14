package com.example.aerokit.ui.icons

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.aerokit.ui.theme.LocalAeroDarkTheme

/**
 * Coordinated accent palettes per category with balanced saturation and
 * full Light & Dark theme compatibility.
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
        lightStart = Color(0xFFEEF2FF),
        lightEnd = Color(0xFFE0E7FF),
        darkStart = Color(0xFF232B52),
        darkEnd = Color(0xFF1A203E),
        lightTint = Color(0xFF4338CA),
        darkTint = Color(0xFF818CF8),
        vector = AeroVectors.Calculator
    ),
    CONVERTER(
        id = "converter",
        title = "Converters",
        lightStart = Color(0xFFE6FCF5),
        lightEnd = Color(0xFFC3FAE8),
        darkStart = Color(0xFF123832),
        darkEnd = Color(0xFF0E2B26),
        lightTint = Color(0xFF099268),
        darkTint = Color(0xFF38D9A9),
        vector = AeroVectors.UnitConverter
    ),
    PRODUCTIVITY(
        id = "productivity",
        title = "Productivity",
        lightStart = Color(0xFFFFF4E6),
        lightEnd = Color(0xFFFFE8CC),
        darkStart = Color(0xFF3D2814),
        darkEnd = Color(0xFF2D1E10),
        lightTint = Color(0xFFD9480F),
        darkTint = Color(0xFFFFA94D),
        vector = AeroVectors.Stopwatch
    ),
    TEXT(
        id = "text",
        title = "Text Tools",
        lightStart = Color(0xFFE7F5FF),
        lightEnd = Color(0xFFD0EBFF),
        darkStart = Color(0xFF172F4B),
        darkEnd = Color(0xFF122339),
        lightTint = Color(0xFF1864AB),
        darkTint = Color(0xFF4DABF7),
        vector = AeroVectors.TextTools
    ),
    IMAGE(
        id = "image",
        title = "Image Tools",
        lightStart = Color(0xFFFFF0F6),
        lightEnd = Color(0xFFFFDEEB),
        darkStart = Color(0xFF421A2E),
        darkEnd = Color(0xFF311423),
        lightTint = Color(0xFFC2255C),
        darkTint = Color(0xFFF783AC),
        vector = AeroVectors.ImageTools
    ),
    PDF(
        id = "pdf",
        title = "PDF Tools",
        lightStart = Color(0xFFFFF5F5),
        lightEnd = Color(0xFFFFE3E3),
        darkStart = Color(0xFF44191D),
        darkEnd = Color(0xFF331317),
        lightTint = Color(0xFFC92A2A),
        darkTint = Color(0xFFFF8787),
        vector = AeroVectors.PdfTools
    ),
    NETWORK(
        id = "network",
        title = "Network",
        lightStart = Color(0xFFE3FAFC),
        lightEnd = Color(0xFFC5F6FA),
        darkStart = Color(0xFF12363F),
        darkEnd = Color(0xFF0E282F),
        lightTint = Color(0xFF0B7285),
        darkTint = Color(0xFF3BC9DB),
        vector = AeroVectors.NetworkTools
    ),
    DEVELOPER(
        id = "developer",
        title = "Developer Tools",
        lightStart = Color(0xFFF3F0FF),
        lightEnd = Color(0xFFE5DBFF),
        darkStart = Color(0xFF2B1F4D),
        darkEnd = Color(0xFF20173A),
        lightTint = Color(0xFF5F3DC4),
        darkTint = Color(0xFFB197FC),
        vector = AeroVectors.DeveloperTools
    ),
    SYSTEM(
        id = "system",
        title = "System & Device",
        lightStart = Color(0xFFEBFBEE),
        lightEnd = Color(0xFFD3F9D8),
        darkStart = Color(0xFF163820),
        darkEnd = Color(0xFF102A18),
        lightTint = Color(0xFF2B8A3E),
        darkTint = Color(0xFF69DB7C),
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
    COMPASS("compass", "Digital Compass", AeroCategory.PRODUCTIVITY, AeroVectors.Compass),
    BUBBLE_LEVEL("bubble_level", "Bubble Level", AeroCategory.PRODUCTIVITY, AeroVectors.BubbleLevel),
    SOUND_METER("sound_meter", "Sound Meter", AeroCategory.PRODUCTIVITY, AeroVectors.SoundMeter),
    LIGHT_METER("light_meter", "Light Meter", AeroCategory.PRODUCTIVITY, AeroVectors.LightMeter),
    HAPTIC_TESTER("haptic_tester", "Haptic & Vibration Tester", AeroCategory.DEVELOPER, AeroVectors.HapticTester),
    PASSWORD_GENERATOR("password_generator", "Password Generator", AeroCategory.DEVELOPER, AeroVectors.PasswordGenerator),
    JSON_FORMATTER("json_formatter", "JSON Formatter", AeroCategory.DEVELOPER, AeroVectors.JsonFormatter),
    DEVELOPER_TOOLS("developer_tools", "Developer Tools", AeroCategory.DEVELOPER, AeroVectors.DeveloperTools),
    UUID_GENERATOR("uuid_generator", "UUID Generator", AeroCategory.DEVELOPER, AeroVectors.Uuid),
    TIMESTAMP_CONVERTER("timestamp_converter", "Timestamp Converter", AeroCategory.DEVELOPER, AeroVectors.Clock),
    BASE64("base64", "Base64 Encoder", AeroCategory.DEVELOPER, AeroVectors.DeveloperTools),

    BATTERY_INFO("battery_info", "Battery Information", AeroCategory.SYSTEM, AeroVectors.BatteryInfo),
    DEVICE_INFO("device_info", "Device Information", AeroCategory.SYSTEM, AeroVectors.DeviceInfo),
    SETTINGS("settings", "Settings", AeroCategory.SYSTEM, AeroVectors.SettingsOutlined),
    WIDGETS("widgets", "Home Screen Widgets", AeroCategory.CALCULATOR, AeroVectors.Widgets),
    TOOLBOX("toolbox", "AeroKit Toolbox", AeroCategory.CALCULATOR, AeroVectors.Toolbox),

    WEATHER("weather", "Weather", AeroCategory.NETWORK, AeroVectors.Weather),
    NETWORK_TOOLS("network_tools", "Network Tools", AeroCategory.NETWORK, AeroVectors.NetworkTools),
    SPEED_TEST("speed_test", "Internet Speed Test", AeroCategory.NETWORK, AeroVectors.SpeedTest),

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
                "light" in lower || "lux" in lower || "illuminance" in lower -> LIGHT_METER
                "haptic" in lower || "vibrat" in lower || "motor" in lower -> HAPTIC_TESTER
                "password" in lower -> PASSWORD_GENERATOR
                "json" in lower -> JSON_FORMATTER
                "uuid" in lower -> UUID_GENERATOR
                "timestamp" in lower -> TIMESTAMP_CONVERTER
                "base64" in lower || "jwt" in lower -> BASE64
                "battery" in lower -> BATTERY_INFO
                "device" in lower -> DEVICE_INFO
                "weather" in lower -> WEATHER
                "speed" in lower -> SPEED_TEST
                "ip" in lower || "wi-fi" in lower || "wifi" in lower || "ping" in lower || "network" in lower -> NETWORK_TOOLS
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
    cornerRadius: Dp = 14.dp,
    backgroundColor: Color? = null,
    gradientColors: List<Color>? = null,
    strokeWidth: Dp = 1.dp,
    strokeColor: Color? = null,
    contentAlignment: Alignment = Alignment.Center,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val scale by animateFloatAsState(
        targetValue = when {
            isPressed -> 0.92f
            selected -> 1.05f
            else -> 1f
        },
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "icon_container_scale"
    )

    val resolvedStrokeColor by animateColorAsState(
        targetValue = strokeColor ?: if (selected) {
            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.32f)
        },
        label = "icon_container_stroke"
    )

    val darkTheme = LocalAeroDarkTheme.current
    val shape = RoundedCornerShape(cornerRadius)
    val bgModifier = when {
        gradientColors != null && gradientColors.size >= 2 -> Modifier.background(Brush.linearGradient(gradientColors))
        backgroundColor != null -> Modifier.background(backgroundColor)
        else -> Modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.72f))
    }
    val specularHighlight = Brush.verticalGradient(
        listOf(
            Color.White.copy(alpha = if (darkTheme) 0.16f else 0.55f),
            Color.Transparent
        )
    )
    val rimBorder = Brush.linearGradient(
        listOf(
            if (darkTheme) Color.White.copy(alpha = 0.28f) else Color.White.copy(alpha = 0.92f),
            resolvedStrokeColor
        )
    )

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            onClick = onClick
        )
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .scale(scale)
            .size(size)
            .clip(shape)
            .then(bgModifier)
            .background(specularHighlight)
            .then(
                if (strokeWidth > 0.dp) {
                    Modifier.border(width = strokeWidth, brush = rimBorder, shape = shape)
                } else {
                    Modifier
                }
            )
            .then(clickableModifier),
        contentAlignment = contentAlignment
    ) {
        content()
    }
}

@Composable
fun AeroToolIcon(
    tool: AeroTool,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    iconSize: Dp = (size.value * 0.5f).dp,
    cornerRadius: Dp = 14.dp,
    backgroundColor: Color? = null,
    gradientColors: List<Color>? = null,
    strokeWidth: Dp = 1.dp,
    contentAlignment: Alignment = Alignment.Center,
    selected: Boolean = false,
    darkTheme: Boolean = LocalAeroDarkTheme.current,
    tintOverride: Color? = null,
    onClick: (() -> Unit)? = null
) {
    val cat = tool.category
    val defaultGradient = if (darkTheme) {
        listOf(cat.darkStart, cat.darkEnd)
    } else {
        listOf(cat.lightStart, cat.lightEnd)
    }
    val defaultTint = if (darkTheme) cat.darkTint else cat.lightTint

    val resolvedTint by animateColorAsState(
        targetValue = tintOverride ?: if (selected) MaterialTheme.colorScheme.primary else defaultTint,
        label = "tool_icon_tint"
    )

    AeroIconContainer(
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        backgroundColor = backgroundColor,
        gradientColors = if (backgroundColor == null) (gradientColors ?: defaultGradient) else null,
        strokeWidth = strokeWidth,
        strokeColor = if (selected) resolvedTint.copy(alpha = 0.8f) else resolvedTint.copy(alpha = 0.16f),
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
    size: Dp = 44.dp,
    iconSize: Dp = (size.value * 0.5f).dp,
    cornerRadius: Dp = 14.dp,
    backgroundColor: Color? = null,
    gradientColors: List<Color>? = null,
    strokeWidth: Dp = 1.dp,
    contentAlignment: Alignment = Alignment.Center,
    selected: Boolean = false,
    darkTheme: Boolean = LocalAeroDarkTheme.current,
    onClick: (() -> Unit)? = null
) {
    val defaultGradient = if (darkTheme) {
        listOf(category.darkStart, category.darkEnd)
    } else {
        listOf(category.lightStart, category.lightEnd)
    }
    val tint = if (darkTheme) category.darkTint else category.lightTint

    AeroIconContainer(
        modifier = modifier,
        size = size,
        cornerRadius = cornerRadius,
        backgroundColor = backgroundColor,
        gradientColors = if (backgroundColor == null) (gradientColors ?: defaultGradient) else null,
        strokeWidth = strokeWidth,
        strokeColor = if (selected) tint.copy(alpha = 0.8f) else tint.copy(alpha = 0.18f),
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
    size: Dp = 24.dp
) {
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.08f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "nav_icon_scale"
    )
    val tint by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.onSurfaceVariant
        },
        label = "nav_icon_tint"
    )

    Icon(
        imageVector = if (selected) selectedVector else unselectedVector,
        contentDescription = contentDescription,
        tint = tint,
        modifier = modifier
            .scale(scale)
            .size(size)
    )
}

@Composable
fun AeroActionIcon(
    vector: ImageVector,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    size: Dp = 20.dp,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: (() -> Unit)? = null
) {
    if (onClick != null) {
        IconButton(
            onClick = onClick,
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
