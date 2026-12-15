package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class QuickShortcutsGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val calcAction = AeroWidgetRouter.createRouteAction(context, Screen.Calculator.route)
        val convAction = AeroWidgetRouter.createRouteAction(context, Screen.Converter.route)
        val stopAction = AeroWidgetRouter.createRouteAction(context, Screen.Stopwatch.route)
        val battAction = AeroWidgetRouter.createRouteAction(context, Screen.BatteryMonitor.route)

        provideContent {
            Row(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                ShortcutItem("CALC", "Calculator", calcAction, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ShortcutItem("UNIT", "Converter", convAction, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ShortcutItem("TIME", "Stopwatch", stopAction, GlanceModifier.defaultWeight())
                Spacer(modifier = GlanceModifier.width(6.dp))
                ShortcutItem("BATT", "Battery", battAction, GlanceModifier.defaultWeight())
            }
        }
    }
}

@Composable
private fun ShortcutItem(code: String, label: String, action: Action, modifier: GlanceModifier = GlanceModifier) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(AeroWidgetTheme.Surface)
            .cornerRadius(10.dp)
            .padding(6.dp)
            .clickable(action),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = code,
            style = TextStyle(
                color = AeroWidgetTheme.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
        )
        Spacer(modifier = GlanceModifier.height(2.dp))
        Text(
            text = label,
            style = TextStyle(
                color = AeroWidgetTheme.TextSecondary,
                fontSize = 9.sp,
                fontWeight = FontWeight.Medium
            ),
            maxLines = 1
        )
    }
}

class QuickShortcutsWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = QuickShortcutsGlanceWidget()
}
