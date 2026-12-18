package com.example.aerokit.widgets.glance

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.actions.RefreshDeviceActionCallback
import com.example.aerokit.widgets.routing.AeroWidgetRouter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BatteryGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val config = loadWidgetConfigForGlance(context, id)
        val colors = resolveWidgetColors(config)

        val level = WidgetDataRepository.getBatteryLevel(context)
        val charging = WidgetDataRepository.isCharging(context)
        val storage = WidgetDataRepository.getDetailedStorageInfo()
        val ramUsage = WidgetDataRepository.getMemoryInfo(context)

        val titleText = if (config.title.isNotBlank()) config.title.uppercase() else "AEROKIT // BATTERY"
        val openAction = AeroWidgetRouter.createRouteAction(context, Screen.BatteryMonitor.route)

        provideContent {
            val size = LocalSize.current
            val isCompact = config.layoutMode == "compact" || (config.layoutMode == "auto" && size.width < 180.dp && size.height < 160.dp)
            val isLarge = config.layoutMode == "expanded" || (config.layoutMode == "auto" && size.height >= 180.dp)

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
                AeroWidgetHeader(
                    title = titleText,
                    actionLabel = "↻ REFRESH",
                    colors = colors,
                    action = actionRunCallback<RefreshDeviceActionCallback>()
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Main Battery Reading Card
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(colors.surface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (level >= 0) "$level%" else "N/A",
                            style = TextStyle(
                                color = if (level in 0..15 && !charging) colors.accent else colors.textPrimary,
                                fontSize = if (isCompact) 24.sp else 30.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )

                        Spacer(modifier = GlanceModifier.width(10.dp))

                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = if (level < 0) "UNAVAILABLE" else if (charging) "⚡ CHARGING" else "DISCHARGING",
                                style = TextStyle(
                                    color = if (charging) colors.accent else colors.textPrimary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                maxLines = 1
                            )
                            Text(
                                text = when {
                                    level < 0 -> "Telemetry unavailable"
                                    level <= 15 && !charging -> "Low reserve"
                                    charging -> "Power connected"
                                    else -> "On battery"
                                },
                                style = TextStyle(
                                    color = colors.textSecondary,
                                    fontSize = 10.sp
                                ),
                                maxLines = 1
                            )
                        }
                    }
                }

                if (!isCompact || isLarge) {
                    Spacer(modifier = GlanceModifier.height(6.dp))

                    val ramTileValue = if (ramUsage == "Unavailable" || ramUsage.isBlank()) {
                        "N/A"
                    } else {
                        ramUsage.substringBefore(" ") + " GB"
                    }
                    val storageTileValue = if (storage.totalGb > 0L) {
                        "${storage.usedPercentage}% USED"
                    } else {
                        "N/A"
                    }

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AeroMetricTile("STORAGE", storageTileValue, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        AeroMetricTile("RAM", ramTileValue, colors, GlanceModifier.defaultWeight())
                        if (size.width >= 180.dp) {
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            AeroMetricTile("STATUS", if (charging) "AC/USB" else "IDLE", colors, GlanceModifier.defaultWeight())
                        }
                    }
                }
            }
        }
    }
}

class BatteryWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryGlanceWidget()

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action == Intent.ACTION_POWER_CONNECTED ||
            action == Intent.ACTION_POWER_DISCONNECTED ||
            action == Intent.ACTION_BATTERY_LOW ||
            action == Intent.ACTION_BATTERY_OKAY
        ) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    BatteryGlanceWidget().updateAll(context)
                } catch (e: Exception) {
                    Log.w("BatteryWidgetReceiver", "Failed to refresh battery widget on $action", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
