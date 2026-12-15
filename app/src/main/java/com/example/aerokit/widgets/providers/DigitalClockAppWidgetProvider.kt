package com.example.aerokit.widgets.providers

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.RemoteViews
import com.example.aerokit.R
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class DigitalClockAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            updateWidget(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        updateWidget(context, appWidgetManager, appWidgetId)
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (appWidgetId in appWidgetIds) {
            WidgetDataRepository.removeWidgetConfig(context, appWidgetId)
        }
    }

    companion object {
        fun updateWidget(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
            val config = WidgetDataRepository.getWidgetConfig(context, appWidgetId)
            val views = RemoteViews(context.packageName, R.layout.widget_digital_clock)

            val isNightSystem = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
            val isLight = when (config.theme) {
                "light" -> true
                "dark" -> false
                else -> !isNightSystem
            }

            val bgRes = if (isLight) R.drawable.widget_card_nothing_light else R.drawable.widget_card_nothing
            val primaryColor = if (isLight) Color.parseColor("#121214") else Color.WHITE
            val secondaryColor = if (isLight) Color.parseColor("#707074") else Color.parseColor("#8E8E95")

            views.setInt(R.id.widget_clock_root, "setBackgroundResource", bgRes)
            views.setTextColor(R.id.text_clock_header, secondaryColor)
            views.setTextColor(R.id.text_clock_time, primaryColor)
            views.setTextColor(R.id.text_clock_date, secondaryColor)

            if (config.title.isNotBlank()) {
                views.setTextViewText(R.id.text_clock_header, config.title.uppercase())
            } else {
                views.setTextViewText(R.id.text_clock_header, "AEROKIT // CLOCK")
            }

            val options = appWidgetManager.getAppWidgetOptions(appWidgetId)
            val minHeight = options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 80)
            val isCompact = config.layoutMode == "compact" || (config.layoutMode == "auto" && minHeight < 70)

            views.setViewVisibility(R.id.text_clock_header, if (isCompact) View.GONE else View.VISIBLE)
            views.setViewVisibility(R.id.text_clock_date, if (config.showDate) View.VISIBLE else View.GONE)

            val format24 = if (config.showSeconds) "HH:mm:ss" else "HH:mm"
            val format12 = if (config.use24Hour) format24 else if (config.showSeconds) "hh:mm:ss a" else "hh:mm a"
            views.setCharSequence(R.id.text_clock_time, "setFormat12Hour", format12)
            views.setCharSequence(R.id.text_clock_time, "setFormat24Hour", format24)

            val pendingIntent = AeroWidgetRouter.createRoutePendingIntent(
                context,
                Screen.Clock.route,
                appWidgetId
            )
            views.setOnClickPendingIntent(R.id.widget_clock_root, pendingIntent)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
