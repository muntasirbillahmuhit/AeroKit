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
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.aerokit.MainActivity
import java.util.UUID

class DevToolsGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sampleUuid = UUID.randomUUID().toString().take(18) + "..."
        val sampleTimestamp = System.currentTimeMillis() / 1000

        val openAction = openRouteAction(context, "developer")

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
                        text = "AeroKit DevTools",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFFCE93D8)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "Open ↗",
                        style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 11.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // UUID Box
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(Color(0xFF282C3D))
                        .padding(6.dp)
                ) {
                    Text(
                        text = "UUID v4",
                        style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 10.sp)
                    )
                    Text(
                        text = sampleUuid,
                        style = TextStyle(color = ColorProvider(Color.White), fontSize = 11.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Unix Timestamp
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Unix: $sampleTimestamp",
                        style = TextStyle(color = ColorProvider(Color(0xFF80CBC4)), fontSize = 11.sp),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "JSON · QR · Color",
                        style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 10.sp)
                    )
                }
            }
        }
    }
}

class DevToolsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DevToolsGlanceWidget()
}
