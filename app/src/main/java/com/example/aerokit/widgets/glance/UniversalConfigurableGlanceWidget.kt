package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.data.formatCountdownTime
import com.example.aerokit.data.formatStopwatchTime
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class UniversalConfigurableGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val config = loadWidgetConfigForGlance(context, id)
        val colors = resolveWidgetColors(config)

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

        if (config.selectedTool == "stopwatch" || config.selectedTool == "timer") {
            PrecisionTimerEngine.ensureLoaded(context)
        }
        val stopwatchSnapshot = if (config.selectedTool == "stopwatch") {
            PrecisionTimerEngine.stopwatchState.value
        } else {
            null
        }
        val countdownSnapshot = if (config.selectedTool == "timer") {
            PrecisionTimerEngine.countdownState.value
        } else {
            null
        }

        val openAction = AeroWidgetRouter.createRouteAction(context, targetRoute)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(colors.background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openAction),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = toolTitle,
                        style = TextStyle(
                            color = colors.accent,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "OPEN ↗",
                        style = TextStyle(color = colors.textSecondary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(colors.surface)
                        .cornerRadius(10.dp)
                        .padding(10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    when (config.selectedTool) {
                        "calculator" -> {
                            val expr = WidgetDataRepository.getCalcExpression(context)
                            val res = WidgetDataRepository.getCalcResult(context)
                            Column {
                                Text(text = expr, style = TextStyle(color = colors.textSecondary, fontSize = 11.sp), maxLines = 1)
                                Text(text = "= $res", style = TextStyle(color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold), maxLines = 1)
                            }
                        }
                        "stopwatch" -> {
                            val sw = stopwatchSnapshot
                            val elapsed = sw?.currentElapsedMs() ?: 0L
                            val status = when {
                                sw?.isRunning == true -> "RUNNING"
                                elapsed > 0L -> "PAUSED"
                                else -> "READY"
                            }
                            Column {
                                Text(
                                    text = formatStopwatchTime(elapsed),
                                    style = TextStyle(color = colors.textPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Text(
                                    text = "$status · ${sw?.laps?.size ?: 0} LAPS",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 10.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        "timer" -> {
                            val cd = countdownSnapshot
                            val status = when {
                                cd?.alarmTriggered == true -> "FINISHED"
                                cd?.isRunning == true -> "RUNNING"
                                else -> "PAUSED"
                            }
                            Column {
                                Text(
                                    text = formatCountdownTime(cd?.remainingMs ?: 0L),
                                    style = TextStyle(color = colors.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Text(
                                    text = "${(cd?.label ?: "Timer").uppercase()} · $status",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 10.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        "notes" -> {
                            val notes = WidgetDataRepository.getNotes(context)
                            val note = notes.firstOrNull()
                            Column {
                                Text(
                                    text = note?.title ?: "No notes captured",
                                    style = TextStyle(color = colors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Spacer(modifier = GlanceModifier.height(2.dp))
                                Text(
                                    text = note?.content ?: "Tap to capture quick note",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 11.sp),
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
                                    style = TextStyle(color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Spacer(modifier = GlanceModifier.height(2.dp))
                                Text(
                                    text = todos.firstOrNull { !it.isDone }?.text ?: "All tasks completed",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 11.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        "battery" -> {
                            val level = WidgetDataRepository.getBatteryLevel(context)
                            val chg = WidgetDataRepository.isCharging(context)
                            Column {
                                Text(
                                    text = if (level >= 0) "$level%" else "N/A",
                                    style = TextStyle(color = colors.textPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (level < 0) "BATTERY UNAVAILABLE" else if (chg) "⚡ CHARGING" else "ON BATTERY",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                )
                            }
                        }
                        "storage" -> {
                            val storage = WidgetDataRepository.getDetailedStorageInfo()
                            Column {
                                Text(
                                    text = if (storage.totalGb > 0L) "${storage.usedPercentage}% USED" else "UNAVAILABLE",
                                    style = TextStyle(color = colors.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = if (storage.totalGb > 0L) "${storage.formattedUsed} used · ${storage.formattedFree} free" else "Storage stats unavailable",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 10.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        "network" -> {
                            val net = WidgetDataRepository.getNetworkInfo(context)
                            Column {
                                Text(
                                    text = net.connectionType.uppercase(),
                                    style = TextStyle(color = colors.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1
                                )
                                Text(
                                    text = net.connectionStatus,
                                    style = TextStyle(color = colors.textSecondary, fontSize = 10.sp),
                                    maxLines = 1
                                )
                            }
                        }
                        else -> {
                            Column {
                                Text(
                                    text = "AEROKIT TOOL",
                                    style = TextStyle(color = colors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = "Tap to open and customize",
                                    style = TextStyle(color = colors.textSecondary, fontSize = 11.sp)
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
