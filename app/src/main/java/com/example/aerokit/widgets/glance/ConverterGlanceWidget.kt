package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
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

class ConverterGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val openAction = openRouteAction(context, "converter")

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
                        text = "AeroKit Converters",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF81D4FA)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "10 Tools ↗",
                        style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 11.sp)
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Shortcuts grid
                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    ConverterPill("Length & Distance", "km ⇄ mi · m ⇄ ft", GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    ConverterPill("Mass & Weight", "kg ⇄ lb · g ⇄ oz", GlanceModifier.defaultWeight())
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    ConverterPill("Temperature", "°C ⇄ °F ⇄ K", GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    ConverterPill("Currency & %", "Live rates & EMI", GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun ConverterPill(title: String, subtitle: String, modifier: GlanceModifier = GlanceModifier) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(Color(0xFF282C3D))
            .padding(6.dp)
    ) {
        Text(
            text = title,
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 11.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = TextStyle(color = ColorProvider(Color(0xFF90A4AE)), fontSize = 9.sp),
            maxLines = 1
        )
    }
}

class ConverterWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ConverterGlanceWidget()
}
