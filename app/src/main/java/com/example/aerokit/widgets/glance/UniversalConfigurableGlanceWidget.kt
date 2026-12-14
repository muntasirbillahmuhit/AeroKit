package com.example.aerokit.widgets.glance

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.aerokit.MainActivity
import com.example.aerokit.data.WidgetDataRepository

class UniversalConfigurableGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val config = WidgetDataRepository.getWidgetConfig(context, appWidgetId)

        val accent = when (config.accentColor) {
            "purple" -> Color(0xFFAB47BC)
            "green" -> Color(0xFF66BB6A)
            "orange" -> Color(0xFFFFA726)
            else -> Color(0xFF2F7FF5)
        }

        val bgColor = when (config.theme) {
            "light" -> Color(0xFFF5F7FB)
            "dark" -> Color(0xFF14161F)
            else -> Color(0xFF1E202A) // system / default
        }

        val textColor = if (config.theme == "light") Color(0xFF1A1C24) else Color.White
        val subColor = if (config.theme == "light") Color(0xFF616161) else Color(0xFF90A4AE)

        val toolTitle = if (config.title.isNotBlank()) config.title else when (config.selectedTool) {
            "calculator" -> "AeroKit Calculator"
            "notes" -> "AeroKit Notes"
            "todo" -> "AeroKit Tasks"
            "battery" -> "Battery & Device"
            "weather" -> "Weather Forecast"
            "devtools" -> "Developer Studio"
            else -> "AeroKit Utility"
        }

        val targetRoute = when (config.selectedTool) {
            "calculator" -> "calculator"
            "notes" -> "developer"
            "todo" -> "productivity"
            "battery" -> "explore"
            "weather" -> "network"
            "devtools" -> "developer"
            else -> "explore"
        }

        val openAction = openRouteAction(context, targetRoute)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(bgColor)
                    .padding(14.dp)
                    .clickable(openAction),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = toolTitle,
                        style = TextStyle(
                            color = ColorProvider(accent),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "Open ↗",
                        style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                when (config.selectedTool) {
                    "calculator" -> {
                        val expr = WidgetDataRepository.getCalcExpression(context)
                        val res = WidgetDataRepository.getCalcResult(context)
                        Text(text = expr, style = TextStyle(color = ColorProvider(subColor), fontSize = 12.sp))
                        Text(text = "= $res", style = TextStyle(color = ColorProvider(textColor), fontSize = 20.sp, fontWeight = FontWeight.Bold))
                    }
                    "notes" -> {
                        val notes = WidgetDataRepository.getNotes(context)
                        val note = notes.firstOrNull()
                        Text(
                            text = note?.title ?: "No notes yet",
                            style = TextStyle(color = ColorProvider(textColor), fontSize = 13.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = note?.content ?: "Tap to write a note",
                            style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp),
                            maxLines = 2
                        )
                    }
                    "todo" -> {
                        val todos = WidgetDataRepository.getTodos(context)
                        Text(
                            text = "${todos.count { !it.isDone }} active tasks",
                            style = TextStyle(color = ColorProvider(textColor), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = todos.firstOrNull { !it.isDone }?.text ?: "All caught up!",
                            style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp),
                            maxLines = 1
                        )
                    }
                    "battery" -> {
                        val level = WidgetDataRepository.getBatteryLevel(context)
                        val chg = WidgetDataRepository.isCharging(context)
                        Text(
                            text = "$level% ${if (chg) "⚡ Charging" else "🔋"}",
                            style = TextStyle(color = ColorProvider(textColor), fontSize = 20.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Storage: ${WidgetDataRepository.getStorageInfo().second} used",
                            style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp)
                        )
                    }
                    else -> {
                        Text(
                            text = "AeroKit Tool",
                            style = TextStyle(color = ColorProvider(textColor), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Tap to open and customize",
                            style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp)
                        )
                    }
                }
            }
        }
    }
}

class UniversalWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UniversalConfigurableGlanceWidget()
}
