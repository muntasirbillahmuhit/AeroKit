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

class WeatherGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val openAction = openRouteAction(context, "network")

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
                        text = "Weather & Network",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF80DEEA)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "Details ↗",
                        style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 11.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "22°C",
                        style = TextStyle(
                            color = ColorProvider(Color.White),
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Spacer(modifier = GlanceModifier.width(10.dp))
                    Column {
                        Text(
                            text = "Partly Cloudy ⛅",
                            style = TextStyle(color = ColorProvider(Color(0xFFFFD54F)), fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "Humidity 58% · Wind 12 km/h",
                            style = TextStyle(color = ColorProvider(Color(0xFFB0BEC5)), fontSize = 10.sp)
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Text(
                    text = "WiFi Connected · 48 Mbps",
                    style = TextStyle(color = ColorProvider(Color(0xFF81C784)), fontSize = 10.sp)
                )
            }
        }
    }
}

class WeatherWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherGlanceWidget()
}
