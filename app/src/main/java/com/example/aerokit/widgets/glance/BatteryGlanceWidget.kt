package com.example.aerokit.widgets.glance

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.aerokit.MainActivity
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.widgets.actions.RefreshDeviceActionCallback

class BatteryGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val level = WidgetDataRepository.getBatteryLevel(context)
        val charging = WidgetDataRepository.isCharging(context)
        val (storageUsed, storagePercent) = WidgetDataRepository.getStorageInfo()
        val ramUsage = WidgetDataRepository.getMemoryInfo(context)

        val openAction = openRouteAction(context, "explore")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF1E202A))
                    .padding(12.dp)
                    .clickable(openAction)
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Device & Battery",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF4DD0E1)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "↻",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF90A4AE)),
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.clickable(actionRunCallback<RefreshDeviceActionCallback>())
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Battery Row
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$level%",
                        style = TextStyle(
                            color = ColorProvider(if (level > 20) Color(0xFF81C784) else Color(0xFFE57373)),
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Text(
                        text = if (charging) "⚡ Charging" else "🔋 On Battery",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFB0BEC5)),
                            fontSize = 11.sp
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Storage & RAM
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "Storage",
                            style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 10.sp)
                        )
                        Text(
                            text = storagePercent,
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Column(modifier = GlanceModifier.defaultWeight()) {
                        Text(
                            text = "RAM",
                            style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 10.sp)
                        )
                        Text(
                            text = ramUsage.split(" ")[0] + " GB",
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

class BatteryWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = BatteryGlanceWidget()
}
