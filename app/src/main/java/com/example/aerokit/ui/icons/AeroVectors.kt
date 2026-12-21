package com.example.aerokit.ui.icons

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathBuilder
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Minimalist Lucide-inspired vector icons crafted on a 24x24 grid
 * with uniform 1.9dp stroke width, rounded caps, and rounded joins.
 */
object AeroVectors {

    private fun strokeIcon(
        name: String,
        strokeWidth: Float = 1.9f,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = null,
            stroke = SolidColor(Color.Black),
            strokeLineWidth = strokeWidth,
            strokeLineCap = StrokeCap.Round,
            strokeLineJoin = StrokeJoin.Round,
            pathBuilder = block
        )
    }.build()

    private fun filledIcon(
        name: String,
        block: PathBuilder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply {
        path(
            fill = SolidColor(Color.Black),
            pathFillType = PathFillType.NonZero,
            pathBuilder = block
        )
    }.build()

    private fun PathBuilder.roundedRect(x: Float, y: Float, w: Float, h: Float, r: Float) {
        moveTo(x + r, y)
        lineTo(x + w - r, y)
        quadTo(x + w, y, x + w, y + r)
        lineTo(x + w, y + h - r)
        quadTo(x + w, y + h, x + w - r, y + h)
        lineTo(x + r, y + h)
        quadTo(x, y + h, x, y + h - r)
        lineTo(x, y + r)
        quadTo(x, y, x + r, y)
        close()
    }

    private fun PathBuilder.circle(cx: Float, cy: Float, r: Float) {
        moveTo(cx - r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx + r, cy)
        arcTo(r, r, 0f, isMoreThanHalf = true, isPositiveArc = true, cx - r, cy)
        close()
    }

    // --- CALCULATOR & MATH ---
    val Calculator: ImageVector by lazy {
        strokeIcon("AeroCalculator") {
            roundedRect(4f, 2f, 16f, 20f, 2.5f)
            // Display screen line
            roundedRect(7.5f, 5.5f, 9f, 3.5f, 0.8f)
            // 2x3 button dots
            moveTo(8f, 13f); lineTo(8.01f, 13f)
            moveTo(12f, 13f); lineTo(12.01f, 13f)
            moveTo(16f, 13f); lineTo(16.01f, 13f)
            moveTo(8f, 16.5f); lineTo(8.01f, 16.5f)
            moveTo(12f, 16.5f); lineTo(12.01f, 16.5f)
            moveTo(16f, 16.5f); lineTo(16f, 18.5f)
            moveTo(8f, 19.5f); lineTo(8.01f, 19.5f)
            moveTo(12f, 19.5f); lineTo(12.01f, 19.5f)
        }
    }

    val ScientificCalculator: ImageVector by lazy {
        strokeIcon("AeroScientificCalculator") {
            // Clean radical + f(x) style symbol
            moveTo(3f, 13f)
            lineTo(5.5f, 13f)
            lineTo(8f, 19f)
            lineTo(11.5f, 5f)
            lineTo(21f, 5f)
            // Inner x
            moveTo(14f, 11f); lineTo(19f, 17f)
            moveTo(19f, 11f); lineTo(14f, 17f)
        }
    }

    val Percentage: ImageVector by lazy {
        strokeIcon("AeroPercentage") {
            moveTo(19f, 5f); lineTo(5f, 19f)
            circle(6.5f, 6.5f, 2.5f)
            circle(17.5f, 17.5f, 2.5f)
        }
    }

    val AgeCalculator: ImageVector by lazy {
        strokeIcon("AeroAgeCalculator") {
            roundedRect(3f, 5f, 18f, 16f, 2.5f)
            moveTo(16f, 3f); lineTo(16f, 7f)
            moveTo(8f, 3f); lineTo(8f, 7f)
            moveTo(3f, 10f); lineTo(21f, 10f)
            moveTo(12f, 13f); lineTo(12f, 18f)
            moveTo(9.5f, 15.5f); lineTo(14.5f, 15.5f)
        }
    }

    // --- CLOCK & TIME ---
    val Clock: ImageVector by lazy {
        strokeIcon("AeroClock") {
            circle(12f, 12f, 9f)
            moveTo(12f, 7f); lineTo(12f, 12f); lineTo(15.5f, 14f)
        }
    }

    val Stopwatch: ImageVector by lazy {
        strokeIcon("AeroStopwatch") {
            circle(12f, 13f, 8f)
            moveTo(10f, 2f); lineTo(14f, 2f)
            moveTo(12f, 2f); lineTo(12f, 5f)
            moveTo(18f, 7f); lineTo(19.5f, 5.5f)
            moveTo(12f, 13f); lineTo(15f, 10f)
        }
    }

    val Timer: ImageVector by lazy {
        strokeIcon("AeroTimer") {
            moveTo(6f, 3f); lineTo(18f, 3f)
            moveTo(6f, 21f); lineTo(18f, 21f)
            moveTo(7f, 3f)
            curveTo(7f, 8f, 12f, 10f, 12f, 12f)
            curveTo(12f, 14f, 7f, 16f, 7f, 21f)
            moveTo(17f, 3f)
            curveTo(17f, 8f, 12f, 10f, 12f, 12f)
            curveTo(12f, 14f, 17f, 16f, 17f, 21f)
        }
    }

    val Calendar: ImageVector by lazy {
        strokeIcon("AeroCalendar") {
            roundedRect(3f, 4f, 18f, 18f, 2.5f)
            moveTo(16f, 2f); lineTo(16f, 6f)
            moveTo(8f, 2f); lineTo(8f, 6f)
            moveTo(3f, 10f); lineTo(21f, 10f)
            moveTo(8f, 14f); lineTo(8.01f, 14f)
            moveTo(12f, 14f); lineTo(12.01f, 14f)
            moveTo(16f, 14f); lineTo(16.01f, 14f)
            moveTo(8f, 18f); lineTo(8.01f, 18f)
            moveTo(12f, 18f); lineTo(12.01f, 18f)
        }
    }

    // --- PRODUCTIVITY & NOTES ---
    val Notes: ImageVector by lazy {
        strokeIcon("AeroNotes") {
            moveTo(14f, 3f)
            lineTo(6f, 3f)
            quadTo(4f, 3f, 4f, 5f)
            lineTo(4f, 19f)
            quadTo(4f, 21f, 6f, 21f)
            lineTo(18f, 21f)
            quadTo(20f, 21f, 20f, 19f)
            lineTo(20f, 9f)
            close()
            moveTo(14f, 3f); lineTo(14f, 9f); lineTo(20f, 9f)
            moveTo(8f, 13f); lineTo(16f, 13f)
            moveTo(8f, 17f); lineTo(13f, 17f)
        }
    }

    val Tasks: ImageVector by lazy {
        strokeIcon("AeroTasks") {
            roundedRect(3.5f, 3.5f, 17f, 17f, 3f)
            moveTo(8f, 12f); lineTo(11f, 15f); lineTo(16.5f, 9f)
        }
    }

    // --- CONVERTERS ---
    val UnitConverter: ImageVector by lazy {
        strokeIcon("AeroUnitConverter") {
            // Bidirectional horizontal arrows + scale ticks
            moveTo(4f, 8f); lineTo(20f, 8f)
            moveTo(16f, 4f); lineTo(20f, 8f); lineTo(16f, 12f)
            moveTo(20f, 16f); lineTo(4f, 16f)
            moveTo(8f, 12f); lineTo(4f, 16f); lineTo(8f, 20f)
        }
    }

    val CurrencyConverter: ImageVector by lazy {
        strokeIcon("AeroCurrencyConverter") {
            circle(12f, 12f, 9f)
            moveTo(14.5f, 9f)
            curveTo(14.5f, 7.8f, 13.4f, 7f, 12f, 7f)
            curveTo(10.5f, 7f, 9.5f, 7.9f, 9.5f, 9.2f)
            curveTo(9.5f, 10.6f, 10.6f, 11.2f, 12f, 11.8f)
            curveTo(13.5f, 12.4f, 14.5f, 13.1f, 14.5f, 14.6f)
            curveTo(14.5f, 16f, 13.4f, 17f, 12f, 17f)
            curveTo(10.5f, 17f, 9.5f, 16.1f, 9.5f, 15f)
            moveTo(12f, 5.5f); lineTo(12f, 7f)
            moveTo(12f, 17f); lineTo(12f, 18.5f)
        }
    }

    val Temperature: ImageVector by lazy {
        strokeIcon("AeroTemperature") {
            moveTo(14f, 14.76f)
            lineTo(14f, 5f)
            arcTo(2f, 2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 10f, 5f)
            lineTo(10f, 14.76f)
            arcTo(4f, 4f, 0f, isMoreThanHalf = true, isPositiveArc = false, 14f, 14.76f)
            close()
            moveTo(12f, 10f); lineTo(12f, 17f)
        }
    }

    // --- DEVELOPER TOOLS ---
    val QrGenerator: ImageVector by lazy {
        strokeIcon("AeroQrGenerator") {
            roundedRect(3f, 3f, 7f, 7f, 1f)
            roundedRect(14f, 3f, 7f, 7f, 1f)
            roundedRect(3f, 14f, 7f, 7f, 1f)
            moveTo(14f, 14f); lineTo(17f, 14f); lineTo(17f, 17f)
            moveTo(21f, 14f); lineTo(21f, 17f)
            moveTo(14f, 21f); lineTo(17f, 21f)
            moveTo(18f, 21f); lineTo(21f, 21f); lineTo(21f, 19f)
        }
    }

    val PasswordGenerator: ImageVector by lazy {
        strokeIcon("AeroPasswordGenerator") {
            roundedRect(4f, 10f, 16f, 11f, 2.5f)
            moveTo(7.5f, 10f); lineTo(7.5f, 7f)
            arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 16.5f, 7f)
            lineTo(16.5f, 10f)
            moveTo(8.5f, 15.5f); lineTo(8.51f, 15.5f)
            moveTo(12f, 15.5f); lineTo(12.01f, 15.5f)
            moveTo(15.5f, 15.5f); lineTo(15.51f, 15.5f)
        }
    }

    val JsonFormatter: ImageVector by lazy {
        strokeIcon("AeroJsonFormatter") {
            // { } curly braces
            moveTo(8f, 4f)
            quadTo(5.5f, 4f, 5.5f, 6.5f)
            lineTo(5.5f, 10f)
            quadTo(5.5f, 12f, 3.5f, 12f)
            quadTo(5.5f, 12f, 5.5f, 14f)
            lineTo(5.5f, 17.5f)
            quadTo(5.5f, 20f, 8f, 20f)

            moveTo(16f, 4f)
            quadTo(18.5f, 4f, 18.5f, 6.5f)
            lineTo(18.5f, 10f)
            quadTo(18.5f, 12f, 20.5f, 12f)
            quadTo(18.5f, 12f, 18.5f, 14f)
            lineTo(18.5f, 17.5f)
            quadTo(18.5f, 20f, 16f, 20f)
        }
    }

    val DeveloperTools: ImageVector by lazy {
        strokeIcon("AeroDeveloperTools") {
            moveTo(8f, 7f); lineTo(3f, 12f); lineTo(8f, 17f)
            moveTo(16f, 7f); lineTo(21f, 12f); lineTo(16f, 17f)
            moveTo(13.5f, 5f); lineTo(10.5f, 19f)
        }
    }

    val Uuid: ImageVector by lazy {
        strokeIcon("AeroUuid") {
            moveTo(4f, 9f); lineTo(20f, 9f)
            moveTo(4f, 15f); lineTo(20f, 15f)
            moveTo(10f, 4f); lineTo(8f, 20f)
            moveTo(16f, 4f); lineTo(14f, 20f)
        }
    }

    // --- DEVICE & SYSTEM ---
    val BatteryInfo: ImageVector by lazy {
        strokeIcon("AeroBatteryInfo") {
            roundedRect(2f, 7f, 18f, 10f, 2f)
            moveTo(22f, 10.5f); lineTo(22f, 13.5f)
            moveTo(11f, 9.5f); lineTo(9f, 12f); lineTo(13f, 12f); lineTo(11f, 14.5f)
        }
    }

    val DeviceInfo: ImageVector by lazy {
        strokeIcon("AeroDeviceInfo") {
            roundedRect(6f, 2.5f, 12f, 19f, 2.5f)
            moveTo(11f, 18f); lineTo(13f, 18f)
            moveTo(12f, 7.5f); lineTo(12.01f, 7.5f)
            moveTo(12f, 10.5f); lineTo(12f, 14.5f)
        }
    }

    val StorageAnalyzer: ImageVector by lazy {
        strokeIcon("AeroStorageAnalyzer") {
            roundedRect(3.5f, 4f, 17f, 6.5f, 2f)
            roundedRect(3.5f, 13.5f, 17f, 6.5f, 2f)
            moveTo(7.5f, 7.25f); lineTo(7.51f, 7.25f)
            moveTo(7.5f, 16.75f); lineTo(7.51f, 16.75f)
            moveTo(11.5f, 7.25f); lineTo(16.5f, 7.25f)
            moveTo(11.5f, 16.75f); lineTo(16.5f, 16.75f)
        }
    }

    val ClearCache: ImageVector by lazy {
        strokeIcon("AeroClearCache") {
            moveTo(4f, 14.5f); lineTo(20f, 14.5f)
            moveTo(6f, 14.5f); lineTo(4.5f, 20f); lineTo(19.5f, 20f); lineTo(18f, 14.5f)
            moveTo(9.5f, 14.5f); lineTo(9f, 18.5f)
            moveTo(14.5f, 14.5f); lineTo(15f, 18.5f)
            moveTo(12f, 4f); lineTo(12f, 14.5f)
            moveTo(9f, 7f); lineTo(15f, 7f)
        }
    }

    val SensorTester: ImageVector by lazy {
        strokeIcon("AeroSensorTester") {
            moveTo(3f, 12f); lineTo(6.5f, 12f); lineTo(9f, 5.5f); lineTo(12.5f, 18.5f); lineTo(15.5f, 9f); lineTo(17.5f, 12f); lineTo(21f, 12f)
        }
    }

    // --- WEATHER & NETWORK ---
    val Weather: ImageVector by lazy {
        strokeIcon("AeroWeather") {
            // Sun + Cloud
            moveTo(12f, 3f); lineTo(12f, 4.5f)
            moveTo(6.5f, 5.5f); lineTo(7.5f, 6.5f)
            moveTo(17.5f, 5.5f); lineTo(16.5f, 6.5f)
            moveTo(9f, 10.5f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.5f, 9f)
            moveTo(7f, 19f)
            lineTo(17f, 19f)
            arcTo(3.5f, 3.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 17.5f, 12.1f)
            arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 9f, 13f)
            arcTo(3f, 3f, 0f, isMoreThanHalf = false, isPositiveArc = false, 7f, 19f)
            close()
        }
    }

    val NetworkTools: ImageVector by lazy {
        strokeIcon("AeroNetworkTools") {
            moveTo(5f, 12.55f)
            arcTo(11f, 11f, 0f, isMoreThanHalf = false, isPositiveArc = true, 19f, 12.55f)
            moveTo(8.53f, 16.11f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 15.47f, 16.11f)
            moveTo(2f, 9f)
            arcTo(15f, 15f, 0f, isMoreThanHalf = false, isPositiveArc = true, 22f, 9f)
            moveTo(12f, 19.5f); lineTo(12.01f, 19.5f)
        }
    }

    val SpeedTest: ImageVector by lazy {
        strokeIcon("AeroSpeedTest") {
            moveTo(4.5f, 16.5f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = true, 19.5f, 16.5f)
            moveTo(12f, 14f); lineTo(16f, 9.5f)
            circle(12f, 14f, 1.5f)
        }
    }

    val WifiAnalyzer: ImageVector by lazy {
        strokeIcon("AeroWifiAnalyzer") {
            moveTo(2.5f, 8.8f)
            arcTo(14.5f, 14.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 21.5f, 8.8f)
            moveTo(5.8f, 12.2f)
            arcTo(9.5f, 9.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18.2f, 12.2f)
            moveTo(9.1f, 15.6f)
            arcTo(4.5f, 4.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 14.9f, 15.6f)
            circle(12f, 19f, 1f)
        }
    }

    val PingTest: ImageVector by lazy {
        strokeIcon("AeroPingTest") {
            circle(12f, 12f, 9f)
            circle(12f, 12f, 5f)
            circle(12f, 12f, 1.2f)
            moveTo(12f, 3f); lineTo(12f, 5.5f)
            moveTo(12f, 18.5f); lineTo(12f, 21f)
        }
    }

    val DnsLookup: ImageVector by lazy {
        strokeIcon("AeroDnsLookup") {
            circle(12f, 12f, 9f)
            moveTo(3.5f, 9.5f); lineTo(20.5f, 9.5f)
            moveTo(3.5f, 14.5f); lineTo(20.5f, 14.5f)
            moveTo(12f, 3f)
            arcTo(13f, 13f, 0f, isMoreThanHalf = false, isPositiveArc = true, 12f, 21f)
            moveTo(12f, 3f)
            arcTo(13f, 13f, 0f, isMoreThanHalf = false, isPositiveArc = false, 12f, 21f)
        }
    }

    val ConnectionMonitor: ImageVector by lazy {
        strokeIcon("AeroConnectionMonitor") {
            moveTo(3f, 12f); lineTo(7f, 12f); lineTo(9.5f, 6f); lineTo(13f, 18f); lineTo(16f, 10f); lineTo(17.5f, 12f); lineTo(21f, 12f)
        }
    }

    val NetworkReport: ImageVector by lazy {
        strokeIcon("AeroNetworkReport") {
            roundedRect(4.5f, 3f, 15f, 18f, 2f)
            moveTo(8f, 8f); lineTo(16f, 8f)
            moveTo(8f, 12f); lineTo(16f, 12f)
            moveTo(8f, 16f); lineTo(13f, 16f)
        }
    }

    // --- TEXT, IMAGE, PDF ---
    val TextTools: ImageVector by lazy {
        strokeIcon("AeroTextTools") {
            moveTo(4f, 6f); lineTo(20f, 6f)
            moveTo(12f, 6f); lineTo(12f, 19f)
            moveTo(9f, 19f); lineTo(15f, 19f)
        }
    }

    val ImageTools: ImageVector by lazy {
        strokeIcon("AeroImageTools") {
            roundedRect(3f, 3f, 18f, 18f, 3f)
            circle(8.5f, 8.5f, 1.5f)
            moveTo(21f, 15f); lineTo(16f, 10f); lineTo(5f, 21f)
        }
    }

    val ColorPicker: ImageVector by lazy {
        strokeIcon("AeroColorPicker") {
            moveTo(19f, 5f)
            arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 16f, 5f)
            lineTo(13.5f, 7.5f)
            lineTo(16.5f, 10.5f)
            lineTo(19f, 8f)
            arcTo(2.1f, 2.1f, 0f, isMoreThanHalf = false, isPositiveArc = false, 19f, 5f)
            close()
            moveTo(14.5f, 8.5f); lineTo(6f, 17f); lineTo(4.5f, 19.5f); lineTo(7f, 18f); lineTo(15.5f, 9.5f)
        }
    }

    val PdfTools: ImageVector by lazy {
        strokeIcon("AeroPdfTools") {
            moveTo(14f, 2.5f)
            lineTo(6.5f, 2.5f)
            quadTo(4.5f, 2.5f, 4.5f, 4.5f)
            lineTo(4.5f, 19.5f)
            quadTo(4.5f, 21.5f, 6.5f, 21.5f)
            lineTo(17.5f, 21.5f)
            quadTo(19.5f, 21.5f, 19.5f, 19.5f)
            lineTo(19.5f, 8f)
            close()
            moveTo(14f, 2.5f); lineTo(14f, 8f); lineTo(19.5f, 8f)
            moveTo(8f, 14f); lineTo(16f, 14f)
            moveTo(8f, 17.5f); lineTo(12.5f, 17.5f)
        }
    }

    // --- WIDGETS, BRAND & SYSTEM ---
    val Widgets: ImageVector by lazy {
        strokeIcon("AeroWidgets") {
            roundedRect(3.5f, 3.5f, 7f, 7f, 1.8f)
            roundedRect(3.5f, 13.5f, 7f, 7f, 1.8f)
            roundedRect(13.5f, 13.5f, 7f, 7f, 1.8f)
            // Tilted/accent widget tile top right
            roundedRect(14.5f, 3.5f, 6f, 6f, 1.8f)
        }
    }

    val Toolbox: ImageVector by lazy {
        strokeIcon("AeroToolbox") {
            roundedRect(3f, 7.5f, 18f, 13f, 2.5f)
            moveTo(8.5f, 7.5f); lineTo(8.5f, 5f)
            quadTo(8.5f, 3.5f, 10f, 3.5f)
            lineTo(14f, 3.5f)
            quadTo(15.5f, 3.5f, 15.5f, 5f)
            lineTo(15.5f, 7.5f)
            moveTo(3f, 13f); lineTo(21f, 13f)
            moveTo(10f, 13f); lineTo(10f, 15f)
            moveTo(14f, 13f); lineTo(14f, 15f)
        }
    }

    val SettingsOutlined: ImageVector by lazy {
        strokeIcon("AeroSettingsOutlined") {
            circle(12f, 12f, 3f)
            moveTo(12f, 2.5f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f); lineTo(7.1f, 7.1f)
            moveTo(16.9f, 16.9f); lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f); lineTo(16.9f, 7.1f)
            moveTo(7.1f, 16.9f); lineTo(5.3f, 18.7f)
        }
    }

    val SettingsFilled: ImageVector by lazy {
        strokeIcon("AeroSettingsFilled", strokeWidth = 2.3f) {
            circle(12f, 12f, 3.2f)
            moveTo(12f, 2.5f); lineTo(12f, 5f)
            moveTo(12f, 19f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(5f, 12f)
            moveTo(19f, 12f); lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f); lineTo(7.1f, 7.1f)
            moveTo(16.9f, 16.9f); lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f); lineTo(16.9f, 7.1f)
            moveTo(7.1f, 16.9f); lineTo(5.3f, 18.7f)
        }
    }

    // --- NAVIGATION ICONS (Outlined & Filled) ---
    val HomeOutlined: ImageVector by lazy {
        strokeIcon("AeroHomeOutlined") {
            moveTo(3f, 10.5f)
            lineTo(12f, 3f)
            lineTo(21f, 10.5f)
            lineTo(21f, 19.5f)
            quadTo(21f, 21f, 19.5f, 21f)
            lineTo(4.5f, 21f)
            quadTo(3f, 21f, 3f, 19.5f)
            close()
            moveTo(9.5f, 21f); lineTo(9.5f, 14f); lineTo(14.5f, 14f); lineTo(14.5f, 21f)
        }
    }

    val HomeFilled: ImageVector by lazy {
        filledIcon("AeroHomeFilled") {
            moveTo(12f, 2.8f)
            lineTo(2.8f, 10.3f)
            lineTo(2.8f, 19.5f)
            quadTo(2.8f, 21.2f, 4.5f, 21.2f)
            lineTo(9.5f, 21.2f)
            lineTo(9.5f, 14.5f)
            lineTo(14.5f, 14.5f)
            lineTo(14.5f, 21.2f)
            lineTo(19.5f, 21.2f)
            quadTo(21.2f, 21.2f, 21.2f, 19.5f)
            lineTo(21.2f, 10.3f)
            close()
        }
    }

    val ExploreOutlined: ImageVector by lazy {
        strokeIcon("AeroExploreOutlined") {
            roundedRect(3.5f, 3.5f, 7f, 7f, 1.8f)
            roundedRect(13.5f, 3.5f, 7f, 7f, 1.8f)
            roundedRect(3.5f, 13.5f, 7f, 7f, 1.8f)
            roundedRect(13.5f, 13.5f, 7f, 7f, 1.8f)
        }
    }

    val ExploreFilled: ImageVector by lazy {
        filledIcon("AeroExploreFilled") {
            roundedRect(3.2f, 3.2f, 7.6f, 7.6f, 2.2f)
            roundedRect(13.2f, 3.2f, 7.6f, 7.6f, 2.2f)
            roundedRect(3.2f, 13.2f, 7.6f, 7.6f, 2.2f)
            roundedRect(13.2f, 13.2f, 7.6f, 7.6f, 2.2f)
        }
    }

    val FavoritesOutlined: ImageVector by lazy {
        strokeIcon("AeroFavoritesOutlined") {
            moveTo(12f, 20.5f)
            curveTo(12f, 20.5f, 3.5f, 14.8f, 3.5f, 8.8f)
            curveTo(3.5f, 5.7f, 5.9f, 3.5f, 8.5f, 3.5f)
            curveTo(10.2f, 3.5f, 11.4f, 4.4f, 12f, 5.6f)
            curveTo(12.6f, 4.4f, 13.8f, 3.5f, 15.5f, 3.5f)
            curveTo(18.1f, 3.5f, 20.5f, 5.7f, 20.5f, 8.8f)
            curveTo(20.5f, 14.8f, 12f, 20.5f, 12f, 20.5f)
            close()
        }
    }

    val FavoritesFilled: ImageVector by lazy {
        filledIcon("AeroFavoritesFilled") {
            moveTo(12f, 20.8f)
            curveTo(12f, 20.8f, 3.2f, 15f, 3.2f, 8.8f)
            curveTo(3.2f, 5.5f, 5.8f, 3.2f, 8.5f, 3.2f)
            curveTo(10.3f, 3.2f, 11.5f, 4.2f, 12f, 5.4f)
            curveTo(12.5f, 4.2f, 13.7f, 3.2f, 15.5f, 3.2f)
            curveTo(18.2f, 3.2f, 20.8f, 5.5f, 20.8f, 8.8f)
            curveTo(20.8f, 15f, 12f, 20.8f, 12f, 20.8f)
            close()
        }
    }

    val History: ImageVector by lazy {
        strokeIcon("AeroHistory") {
            moveTo(3f, 12f)
            arcTo(9f, 9f, 0f, isMoreThanHalf = true, isPositiveArc = false, 5.6f, 5.6f)
            moveTo(3f, 4f); lineTo(3f, 8.5f); lineTo(7.5f, 8.5f)
            moveTo(12f, 7.5f); lineTo(12f, 12f); lineTo(15f, 14f)
        }
    }

    // --- ACTION ICONS ---
    val Search: ImageVector by lazy {
        strokeIcon("AeroSearch") {
            circle(11f, 11f, 7f)
            moveTo(20f, 20f); lineTo(16.2f, 16.2f)
        }
    }

    val SwapVert: ImageVector by lazy {
        strokeIcon("AeroSwapVert") {
            moveTo(8f, 4f); lineTo(8f, 20f)
            moveTo(4.5f, 7.5f); lineTo(8f, 4f); lineTo(11.5f, 7.5f)
            moveTo(16f, 20f); lineTo(16f, 4f)
            moveTo(12.5f, 16.5f); lineTo(16f, 20f); lineTo(19.5f, 16.5f)
        }
    }

    val Refresh: ImageVector by lazy {
        strokeIcon("AeroRefresh") {
            moveTo(20f, 11f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 5.5f, 6.5f)
            moveTo(4f, 4f); lineTo(4f, 8.5f); lineTo(8.5f, 8.5f)
            moveTo(4f, 13f)
            arcTo(8f, 8f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.5f, 17.5f)
            moveTo(20f, 20f); lineTo(20f, 15.5f); lineTo(15.5f, 15.5f)
        }
    }

    val ChevronRight: ImageVector by lazy {
        strokeIcon("AeroChevronRight") {
            moveTo(9f, 6f); lineTo(15f, 12f); lineTo(9f, 18f)
        }
    }

    val ArrowBack: ImageVector by lazy {
        strokeIcon("AeroArrowBack") {
            moveTo(19f, 12f); lineTo(5f, 12f)
            moveTo(11f, 6f); lineTo(5f, 12f); lineTo(11f, 18f)
        }
    }

    val Check: ImageVector by lazy {
        strokeIcon("AeroCheck") {
            moveTo(5f, 12.5f); lineTo(9.5f, 17f); lineTo(19f, 7f)
        }
    }

    val Info: ImageVector by lazy {
        strokeIcon("AeroInfo") {
            circle(12f, 12f, 9f)
            moveTo(12f, 16f); lineTo(12f, 11.5f)
            moveTo(12f, 8.5f); lineTo(12.01f, 8.5f)
        }
    }

    val ContentCopy: ImageVector by lazy {
        strokeIcon("AeroContentCopy") {
            roundedRect(9f, 9f, 11f, 11f, 2f)
            moveTo(5f, 15f)
            quadTo(4f, 15f, 4f, 14f)
            lineTo(4f, 6f)
            quadTo(4f, 4f, 6f, 4f)
            lineTo(14f, 4f)
            quadTo(15f, 4f, 15f, 5f)
        }
    }

    val Share: ImageVector by lazy {
        strokeIcon("AeroShare") {
            circle(18f, 5f, 2.5f)
            circle(6f, 12f, 2.5f)
            circle(18f, 19f, 2.5f)
            moveTo(8.3f, 13.3f); lineTo(15.7f, 17.7f)
            moveTo(15.7f, 6.3f); lineTo(8.3f, 10.7f)
        }
    }

    val Delete: ImageVector by lazy {
        strokeIcon("AeroDelete") {
            moveTo(3f, 6f); lineTo(21f, 6f)
            moveTo(8f, 6f); lineTo(8f, 4f)
            quadTo(8f, 3f, 9f, 3f); lineTo(15f, 3f)
            quadTo(16f, 3f, 16f, 4f); lineTo(16f, 6f)
            moveTo(6f, 6f); lineTo(7f, 19.5f)
            quadTo(7.1f, 21f, 8.6f, 21f); lineTo(15.4f, 21f)
            quadTo(16.9f, 21f, 17f, 19.5f); lineTo(18f, 6f)
            moveTo(10f, 10.5f); lineTo(10f, 16.5f)
            moveTo(14f, 10.5f); lineTo(14f, 16.5f)
        }
    }

    val QrScanner: ImageVector by lazy {
        strokeIcon("AeroQrScanner") {
            // Corner viewfinder brackets
            moveTo(3f, 7f); lineTo(3f, 4.5f); quadTo(3f, 3f, 4.5f, 3f); lineTo(7f, 3f)
            moveTo(17f, 3f); lineTo(19.5f, 3f); quadTo(21f, 3f, 21f, 4.5f); lineTo(21f, 7f)
            moveTo(21f, 17f); lineTo(21f, 19.5f); quadTo(21f, 21f, 19.5f, 21f); lineTo(17f, 21f)
            moveTo(7f, 21f); lineTo(4.5f, 21f); quadTo(3f, 21f, 3f, 19.5f); lineTo(3f, 17f)
            // Scan line + inner QR glyph
            moveTo(5f, 12f); lineTo(19f, 12f)
            roundedRect(7f, 6.5f, 3.5f, 3.5f, 0.7f)
            roundedRect(13.5f, 6.5f, 3.5f, 3.5f, 0.7f)
            roundedRect(7f, 14f, 3.5f, 3.5f, 0.7f)
            moveTo(14f, 15f); lineTo(17f, 15f)
            moveTo(14f, 17.5f); lineTo(17f, 17.5f)
        }
    }

    val Compass: ImageVector by lazy {
        strokeIcon("AeroCompass") {
            circle(12f, 12f, 9f)
            // Compass needle diamond
            moveTo(15.8f, 8.2f)
            lineTo(13.5f, 13.5f)
            lineTo(8.2f, 15.8f)
            lineTo(10.5f, 10.5f)
            close()
        }
    }

    val BubbleLevel: ImageVector by lazy {
        strokeIcon("AeroBubbleLevel") {
            roundedRect(3f, 8f, 18f, 8f, 4f)
            moveTo(9f, 8f); lineTo(9f, 16f)
            moveTo(15f, 8f); lineTo(15f, 16f)
            circle(12f, 12f, 2f)
        }
    }

    val SoundMeter: ImageVector by lazy {
        strokeIcon("AeroSoundMeter") {
            // 5-bar acoustic waveform representing ambient sound level
            moveTo(4f, 10f); lineTo(4f, 14f)
            moveTo(8f, 6.5f); lineTo(8f, 17.5f)
            moveTo(12f, 3.5f); lineTo(12f, 20.5f)
            moveTo(16f, 7.5f); lineTo(16f, 16.5f)
            moveTo(20f, 10f); lineTo(20f, 14f)
        }
    }

    val LightMeter: ImageVector by lazy {
        strokeIcon("AeroLightMeter") {
            circle(12f, 12f, 4.5f)
            moveTo(12f, 2.5f); lineTo(12f, 4.5f)
            moveTo(12f, 19.5f); lineTo(12f, 21.5f)
            moveTo(2.5f, 12f); lineTo(4.5f, 12f)
            moveTo(19.5f, 12f); lineTo(21.5f, 12f)
            moveTo(5.3f, 5.3f); lineTo(6.7f, 6.7f)
            moveTo(17.3f, 17.3f); lineTo(18.7f, 18.7f)
            moveTo(18.7f, 5.3f); lineTo(17.3f, 6.7f)
            moveTo(6.7f, 17.3f); lineTo(5.3f, 18.7f)
        }
    }

    val Magnetometer: ImageVector by lazy {
        strokeIcon("AeroMagnetometer") {
            // Minimalist U-shaped horseshoe magnet with pole dividers
            moveTo(6f, 4f)
            lineTo(6f, 13f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18f, 13f)
            lineTo(18f, 4f)
            lineTo(14.5f, 4f)
            lineTo(14.5f, 13f)
            arcTo(2.5f, 2.5f, 0f, isMoreThanHalf = false, isPositiveArc = true, 9.5f, 13f)
            lineTo(9.5f, 4f)
            close()
            moveTo(6f, 8f); lineTo(9.5f, 8f)
            moveTo(14.5f, 8f); lineTo(18f, 8f)
        }
    }

    val Altimeter: ImageVector by lazy {
        strokeIcon("AeroAltimeter") {
            // Minimalist twin peaks with altitude baseline and peak elevation tick
            moveTo(3f, 19f)
            lineTo(9.5f, 7f)
            lineTo(14f, 15f)
            lineTo(16.5f, 11f)
            lineTo(21f, 19f)
            close()
            moveTo(16f, 5f); lineTo(21f, 5f)
            moveTo(18.5f, 3f); lineTo(18.5f, 8.5f)
        }
    }

    val Flashlight: ImageVector by lazy {
        strokeIcon("AeroFlashlight") {
            // Vertical handheld torch body + flared bezel + subtle beam rays
            moveTo(8f, 6f); lineTo(16f, 6f); lineTo(15f, 9.5f); lineTo(9f, 9.5f); close()
            moveTo(9f, 9.5f); lineTo(9f, 19.5f); quadTo(9f, 21f, 10.5f, 21f)
            lineTo(13.5f, 21f); quadTo(15f, 21f, 15f, 19.5f); lineTo(15f, 9.5f)
            moveTo(12f, 13f); lineTo(12f, 15.5f)
            // Beam ticks above bezel
            moveTo(12f, 2f); lineTo(12f, 3.8f)
            moveTo(7.2f, 2.8f); lineTo(8.3f, 4.1f)
            moveTo(16.8f, 2.8f); lineTo(15.7f, 4.1f)
        }
    }

    val HapticTester: ImageVector by lazy {
        strokeIcon("AeroHapticTester") {
            roundedRect(8.5f, 4.5f, 7f, 15f, 1.8f)
            moveTo(11f, 16.5f); lineTo(13f, 16.5f)
            // Left vibration waves
            moveTo(5.5f, 8.5f); lineTo(4.5f, 10.5f); lineTo(5.5f, 12f); lineTo(4.5f, 13.5f); lineTo(5.5f, 15.5f)
            // Right vibration waves
            moveTo(18.5f, 8.5f); lineTo(19.5f, 10.5f); lineTo(18.5f, 12f); lineTo(19.5f, 13.5f); lineTo(18.5f, 15.5f)
        }
    }

    val Close: ImageVector by lazy {
        strokeIcon("AeroClose") {
            moveTo(18f, 6f); lineTo(6f, 18f)
            moveTo(6f, 6f); lineTo(18f, 18f)
        }
    }

    val ThemeSun: ImageVector by lazy {
        strokeIcon("AeroThemeSun") {
            circle(12f, 12f, 4f)
            moveTo(12f, 2f); lineTo(12f, 4f)
            moveTo(12f, 20f); lineTo(12f, 22f)
            moveTo(4.93f, 4.93f); lineTo(6.34f, 6.34f)
            moveTo(17.66f, 17.66f); lineTo(19.07f, 19.07f)
            moveTo(2f, 12f); lineTo(4f, 12f)
            moveTo(20f, 12f); lineTo(22f, 12f)
            moveTo(6.34f, 17.66f); lineTo(4.93f, 19.07f)
            moveTo(19.07f, 4.93f); lineTo(17.66f, 6.34f)
        }
    }

    val ThemeMoon: ImageVector by lazy {
        strokeIcon("AeroThemeMoon") {
            moveTo(20.5f, 14.5f)
            arcTo(8.5f, 8.5f, 0f, isMoreThanHalf = true, isPositiveArc = true, 9.5f, 3.5f)
            arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 20.5f, 14.5f)
            close()
        }
    }

    val ThemeAuto: ImageVector by lazy {
        strokeIcon("AeroThemeAuto") {
            circle(12f, 12f, 9f)
            moveTo(12f, 3f); lineTo(12f, 21f)
            moveTo(12f, 8f); lineTo(16f, 12f)
            moveTo(12f, 13f); lineTo(17.5f, 18.5f)
        }
    }

    val Send: ImageVector by lazy {
        strokeIcon("AeroSend") {
            moveTo(21f, 3f); lineTo(10f, 14f)
            moveTo(21f, 3f); lineTo(14f, 21f); lineTo(10f, 14f); lineTo(3f, 10f); close()
        }
    }

    val Download: ImageVector by lazy {
        strokeIcon("AeroDownload") {
            moveTo(12f, 3f); lineTo(12f, 15f)
            moveTo(7f, 10.5f); lineTo(12f, 15.5f); lineTo(17f, 10.5f)
            moveTo(4f, 17.5f); lineTo(4f, 19.5f); quadTo(4f, 21f, 5.5f, 21f)
            lineTo(18.5f, 21f); quadTo(20f, 21f, 20f, 19.5f); lineTo(20f, 17.5f)
        }
    }

    val Bell: ImageVector by lazy {
        strokeIcon("AeroBell") {
            moveTo(6f, 8.5f)
            arcTo(6f, 6f, 0f, isMoreThanHalf = false, isPositiveArc = true, 18f, 8.5f)
            curveTo(18f, 15f, 20.5f, 16.5f, 20.5f, 16.5f)
            lineTo(3.5f, 16.5f)
            curveTo(3.5f, 16.5f, 6f, 15f, 6f, 8.5f)
            moveTo(10f, 20f)
            arcTo(2.2f, 2.2f, 0f, isMoreThanHalf = false, isPositiveArc = false, 14f, 20f)
        }
    }

    val Camera: ImageVector by lazy {
        strokeIcon("AeroCamera") {
            moveTo(4f, 7.5f)
            lineTo(7.5f, 7.5f)
            lineTo(9.2f, 4.8f)
            lineTo(14.8f, 4.8f)
            lineTo(16.5f, 7.5f)
            lineTo(20f, 7.5f)
            quadTo(21.5f, 7.5f, 21.5f, 9f)
            lineTo(21.5f, 18f)
            quadTo(21.5f, 19.5f, 20f, 19.5f)
            lineTo(4f, 19.5f)
            quadTo(2.5f, 19.5f, 2.5f, 18f)
            lineTo(2.5f, 9f)
            quadTo(2.5f, 7.5f, 4f, 7.5f)
            close()
            circle(12f, 13.5f, 3.3f)
        }
    }

    val Mic: ImageVector by lazy {
        strokeIcon("AeroMic") {
            roundedRect(9f, 3f, 6f, 11f, 3f)
            moveTo(5.5f, 11f)
            arcTo(6.5f, 6.5f, 0f, isMoreThanHalf = false, isPositiveArc = false, 18.5f, 11f)
            moveTo(12f, 17.5f); lineTo(12f, 21f)
            moveTo(8.5f, 21f); lineTo(15.5f, 21f)
        }
    }

    val Shield: ImageVector by lazy {
        strokeIcon("AeroShield") {
            moveTo(12f, 3f)
            lineTo(19.5f, 6f)
            lineTo(19.5f, 11.8f)
            curveTo(19.5f, 16.4f, 16.2f, 19.8f, 12f, 21f)
            curveTo(7.8f, 19.8f, 4.5f, 16.4f, 4.5f, 11.8f)
            lineTo(4.5f, 6f)
            close()
            moveTo(9.2f, 12.2f); lineTo(11.2f, 14.2f); lineTo(15f, 10.2f)
        }
    }
}
