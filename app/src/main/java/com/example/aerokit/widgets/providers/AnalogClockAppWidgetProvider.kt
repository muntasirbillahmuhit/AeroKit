package com.example.aerokit.widgets.providers

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.widget.RemoteViews
import com.example.aerokit.R
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class AnalogClockAppWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            val isNightSystem = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val views = RemoteViews(context.packageName, R.layout.widget_analog_clock)
            views.setInt(
                R.id.widget_analog_root,
                "setBackgroundResource",
                if (isNightSystem) R.drawable.widget_card_nothing else R.drawable.widget_card_nothing_light
            )

            val pendingIntent = AeroWidgetRouter.createRoutePendingIntent(
                context,
                Screen.Clock.route,
                appWidgetId
            )
            views.setOnClickPendingIntent(R.id.widget_analog_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (appWidgetId in appWidgetIds) {
            WidgetDataRepository.removeWidgetConfig(context, appWidgetId)
        }
    }
}
