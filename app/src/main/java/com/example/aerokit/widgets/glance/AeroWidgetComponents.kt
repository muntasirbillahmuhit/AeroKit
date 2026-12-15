package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.cornerRadius
import androidx.glance.layout.*
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.example.aerokit.data.WidgetConfig
import com.example.aerokit.data.WidgetDataRepository

data class ResolvedWidgetColors(
    val background: ColorProvider,
    val surface: ColorProvider,
    val surfaceElevated: ColorProvider,
    val textPrimary: ColorProvider,
    val textSecondary: ColorProvider,
    val textTertiary: ColorProvider,
    val accent: ColorProvider
)

object AeroWidgetSizes {
    val SMALL = DpSize(120.dp, 110.dp)     // ~2x2
    val MEDIUM = DpSize(220.dp, 110.dp)    // ~4x2
    val LARGE = DpSize(220.dp, 210.dp)     // ~4x4

    val RESPONSIVE_MODE = SizeMode.Responsive(setOf(SMALL, MEDIUM, LARGE))
}

fun resolveWidgetColors(config: WidgetConfig): ResolvedWidgetColors {
    val accentProvider = when (config.accentColor) {
        "white" -> AeroWidgetTheme.TextPrimary
        "gray" -> AeroWidgetTheme.TextSecondary
        else -> AeroWidgetTheme.AccentRed
    }

    return when (config.theme) {
        "light" -> ResolvedWidgetColors(
            background = ColorProvider(Color(0xFFF4F4F2)),
            surface = ColorProvider(Color(0xFFEBEBE8)),
            surfaceElevated = ColorProvider(Color(0xFFFFFFFF)),
            textPrimary = ColorProvider(Color(0xFF121214)),
            textSecondary = ColorProvider(Color(0xFF707074)),
            textTertiary = ColorProvider(Color(0xFF9E9EA2)),
            accent = when (config.accentColor) {
                "white" -> ColorProvider(Color(0xFF121214))
                "gray" -> ColorProvider(Color(0xFF707074))
                else -> ColorProvider(Color(0xFFD32F2F))
            }
        )
        "dark" -> ResolvedWidgetColors(
            background = ColorProvider(Color(0xFF101012)),
            surface = ColorProvider(Color(0xFF19191C)),
            surfaceElevated = ColorProvider(Color(0xFF222226)),
            textPrimary = ColorProvider(Color(0xFFFFFFFF)),
            textSecondary = ColorProvider(Color(0xFF8E8E95)),
            textTertiary = ColorProvider(Color(0xFF5E5E65)),
            accent = when (config.accentColor) {
                "white" -> ColorProvider(Color(0xFFFFFFFF))
                "gray" -> ColorProvider(Color(0xFF8E8E95))
                else -> ColorProvider(Color(0xFFFF453A))
            }
        )
        else -> ResolvedWidgetColors(
            background = AeroWidgetTheme.Background,
            surface = AeroWidgetTheme.Surface,
            surfaceElevated = AeroWidgetTheme.SurfaceElevated,
            textPrimary = AeroWidgetTheme.TextPrimary,
            textSecondary = AeroWidgetTheme.TextSecondary,
            textTertiary = AeroWidgetTheme.TextTertiary,
            accent = accentProvider
        )
    }
}

suspend fun loadWidgetConfigForGlance(context: Context, id: GlanceId): WidgetConfig {
    return try {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        WidgetDataRepository.getWidgetConfig(context, appWidgetId)
    } catch (_: Exception) {
        WidgetConfig()
    }
}

@Composable
fun AeroWidgetHeader(
    title: String,
    actionLabel: String,
    colors: ResolvedWidgetColors,
    action: Action
) {
    Row(
        modifier = GlanceModifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight()
        )
        Text(
            text = actionLabel,
            style = TextStyle(
                color = colors.accent,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold
            ),
            modifier = GlanceModifier.clickable(action)
        )
    }
}

@Composable
fun AeroMetricTile(
    label: String,
    value: String,
    colors: ResolvedWidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .background(colors.surface)
            .cornerRadius(8.dp)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = colors.textTertiary,
                fontSize = 8.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = value,
            style = TextStyle(
                color = colors.textPrimary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

abstract class BaseAeroGlanceWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (appWidgetId in appWidgetIds) {
            WidgetDataRepository.removeWidgetConfig(context, appWidgetId)
        }
    }
}
