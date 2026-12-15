package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class WeatherGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val cached = WidgetDataRepository.getCachedWeather(context)
        val network = WidgetDataRepository.getNetworkInfo(context)
        val openWeatherAction = AeroWidgetRouter.createRouteAction(context, Screen.Weather.route)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openWeatherAction)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (cached != null) "WEATHER // ${cached.city.uppercase()}" else "AEROKIT // WEATHER",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight(),
                        maxLines = 1
                    )
                    Text(
                        text = "OPEN ↗",
                        style = TextStyle(
                            color = AeroWidgetTheme.AccentRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(AeroWidgetTheme.Surface)
                        .cornerRadius(12.dp)
                        .padding(10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (cached != null) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${cached.tempC.toInt()}°C",
                                style = TextStyle(
                                    color = AeroWidgetTheme.TextPrimary,
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Spacer(modifier = GlanceModifier.width(10.dp))
                            Column(modifier = GlanceModifier.defaultWeight()) {
                                Text(
                                    text = cached.condition,
                                    style = TextStyle(
                                        color = AeroWidgetTheme.TextPrimary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    maxLines = 1
                                )
                                Text(
                                    text = "Humidity ${cached.humidity}% · Wind ${cached.windKmh.toInt()} km/h",
                                    style = TextStyle(
                                        color = AeroWidgetTheme.TextSecondary,
                                        fontSize = 10.sp
                                    ),
                                    maxLines = 1
                                )
                            }
                        }
                    } else {
                        Column(modifier = GlanceModifier.fillMaxWidth()) {
                            Text(
                                text = "TAP TO LOAD FORECAST",
                                style = TextStyle(
                                    color = AeroWidgetTheme.TextPrimary,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "Live Open-Meteo telemetry on demand",
                                style = TextStyle(
                                    color = AeroWidgetTheme.TextSecondary,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Text(
                    text = "${network.connectionType} · ${network.connectionStatus}",
                    style = TextStyle(
                        color = AeroWidgetTheme.TextSecondary,
                        fontSize = 10.sp
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

class WeatherWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = WeatherGlanceWidget()
}
