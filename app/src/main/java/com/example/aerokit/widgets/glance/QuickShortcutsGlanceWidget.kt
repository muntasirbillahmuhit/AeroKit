package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider

class QuickShortcutsGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val calcAction = openRouteAction(context, "calculator")
        val convAction = openRouteAction(context, "converter")
        val todoAction = openRouteAction(context, "productivity")
        val devAction = openRouteAction(context, "developer")

        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF1E202A))
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShortcutItem("🧮", "Calc", calcAction, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ShortcutItem("🔄", "Convert", convAction, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ShortcutItem("📋", "Tasks", todoAction, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ShortcutItem("⚡", "Dev", devAction, GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun ShortcutItem(emoji: String, label: String, action: Action, modifier: GlanceModifier = GlanceModifier) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(Color(0xFF282C3D))
            .padding(6.dp)
            .clickable(action),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = emoji, style = TextStyle(fontSize = 18.sp))
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = label,
            style = TextStyle(color = ColorProvider(Color.White), fontSize = 10.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
    }
}

class QuickShortcutsWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickShortcutsGlanceWidget()
}
