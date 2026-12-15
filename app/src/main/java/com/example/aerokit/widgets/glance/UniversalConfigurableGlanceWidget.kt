package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class UniversalConfigurableGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val config = WidgetDataRepository.getWidgetConfig(context, appWidgetId)

        val accentColor = when (config.accentColor) {
            "red" -> Color(0xFFFF453A)
            "white" -> Color.White
            "gray" -> Color(0xFFA0A0A5)
            else -> Color(0xFFFF453A)
        }

        val bgColor = when (config.theme) {
            "light" -> Color(0xFFF4F4F2)
            "dark" -> Color(0xFF101012)
            else -> Color(0xFF141416)
        }

        val cardBg = when (config.theme) {
            "light" -> Color(0xFFEBEBE8)
            "dark" -> Color(0xFF19191C)
            else -> Color(0xFF1C1C20)
        }

        val textColor = if (config.theme == "light") Color(0xFF111111) else Color.White
        val subColor = if (config.theme == "light") Color(0xFF707074) else Color(0xFF8E8E95)

        val toolTitle = if (config.title.isNotBlank()) config.title.uppercase() else when (config.selectedTool) {
            "calculator" -> "AEROKIT // CALC"
            "stopwatch" -> "AEROKIT // STOPWATCH"
            "timer" -> "AEROKIT // TIMER"
            "battery" -> "AEROKIT // BATTERY"
            "storage" -> "AEROKIT // STORAGE"
            "network" -> "AEROKIT // NETWORK"
            "notes" -> "AEROKIT // NOTES"
            "todo" -> "AEROKIT // TASKS"
            else -> "AEROKIT // UTILITY"
        }

        val targetRoute = when (config.selectedTool) {
            "calculator" -> Screen.Calculator.route
            "stopwatch" -> Screen.Stopwatch.route
            "timer" -> Screen.CountdownTimer.route
            "battery" -> Screen.BatteryMonitor.route
            "storage" -> Screen.StorageAnalyzer.route
            "network" -> Screen.IpInfo.route
            "notes" -> Screen.QuickNotes.route
            "todo" -> Screen.DailyTasks.route
            else -> Screen.Explore.route
        }

        val openAction = AeroWidgetRouter.createRouteAction(context, targetRoute)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(bgColor)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openAction),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = toolTitle,
                        style = TextStyle(
                            color = ColorProvider(accentColor),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "OPEN ↗",
                        style = TextStyle(color = ColorProvider(subColor), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(cardBg)
                        .cornerRadius(10.dp)
                        .padding(10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    when (config.selectedTool) {
                        "calculator" -> {
                            val expr = WidgetDataRepository.getCalcExpression(context)
                            val res = WidgetDataRepository.getCalcResult(context)
                            Column {
                                Text(text = expr, style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp))
                                Text(text = "= $res", style = TextStyle(color = ColorProvider(textColor), fontSize = 22.sp, fontWeight = FontWeight.Bold))
                            }
                        }
                        "notes" -> {
                            val notes = WidgetDataRepository.getNotes(context)
                            val note = notes.firstOrNull()
                            Column {
                                Text(
                                    text = note?.title ?: "No notes captured",
                                    style = TextStyle(color = ColorProvider(textColor), fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Spacer(modifier = GlanceModifier.height(2.dp))
                                Text(
                                    text = note?.content ?: "Tap to capture quick note",
                                    style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp),
                                    maxLines = 2
                                )
                            }
                        }
                        "todo" -> {
                            val todos = WidgetDataRepository.getTodos(context)
                            val remaining = todos.count { !it.isDone }
                            Column {
                                Text(
                                    text = "$remaining ACTIVE TASKS",
                                    style = TextStyle(color = ColorProvider(textColor), fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                )
                                Spacer(modifier = GlanceModifier.height(2.dp))
                                Text(
                                    text = todos.firstOrNull { !it.isDone }?.text ?: "All tasks completed",
                                    style = TextStyle(color = ColorProvider(subColor), fontSize = 11.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        "battery" -> {
                            val level = WidgetDataRepository.getBatteryLevel(context)
                            val chg = WidgetDataRepository.isCharging(context)
                            Column {
                                Text(
                                    text = "$level%",
                                    style = TextStyle(color = ColorProvider(textColor), fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (chg) "⚡ CHARGING" else "ON BATTERY",
                                    style = TextStyle(color = ColorProvider(subColor), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        "storage" -> {
                            val storage = WidgetDataRepository.getDetailedStorageInfo()
                            Column {
                                Text(
                                    text = "${storage.usedPercentage}% USED",
                                    style = TextStyle(color = ColorProvider(textColor), fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "${storage.formattedUsed} used · ${storage.formattedFree} free",
                                    style = TextStyle(color = ColorProvider(subColor), fontSize = 10.sp)
                                )
                            }
                        }
                        "network" -> {
                            val net = WidgetDataRepository.getNetworkInfo(context)
                            Column {
                                Text(
                                    text = net.connectionType.uppercase(),
                                    style = TextStyle(color = ColorProvider(textColor), fontSize = 16.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = net.connectionStatus,
                                    style = TextStyle(color = ColorProvider(subColor), fontSize = 10.sp)
                                )
                            }
                        }
                        else -> {
                            Column {
                                Text(
                                    text = "AEROKIT TOOL",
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
    }
}

class UniversalWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = UniversalConfigurableGlanceWidget()
}
