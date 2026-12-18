package com.example.aerokit.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import com.example.aerokit.R
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class StopwatchAppWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            buildWidgetViews(context, appWidgetManager, appWidgetId)
        }
    }

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        super.onDeleted(context, appWidgetIds)
        for (appWidgetId in appWidgetIds) {
            WidgetDataRepository.removeWidgetConfig(context, appWidgetId)
        }
    }

    companion object {
        const val PREFS_NAME = "aerokit_stopwatch_prefs"
        const val ACTION_START = "com.example.aerokit.widget.STOPWATCH_START"
        const val ACTION_STOP = "com.example.aerokit.widget.STOPWATCH_STOP"
        const val ACTION_RESET = "com.example.aerokit.widget.STOPWATCH_RESET"

        internal fun handleControlAction(context: Context, action: String) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val now = SystemClock.elapsedRealtime()

            when (action) {
                ACTION_START -> {
                    val isRunning = prefs.getBoolean("is_running", false)
                    if (!isRunning) {
                        val savedElapsed = prefs.getLong("elapsed_time", 0L).coerceAtLeast(0L)
                        val newBase = now - savedElapsed
                        prefs.edit()
                            .putBoolean("is_running", true)
                            .putLong("base_time", newBase)
                            .apply()
                        updateAllWidgets(context)
                    }
                }
                ACTION_STOP -> {
                    val isRunning = prefs.getBoolean("is_running", false)
                    if (isRunning) {
                        val base = prefs.getLong("base_time", now)
                        val elapsed = if (base > now) 0L else (now - base).coerceAtLeast(0L)
                        prefs.edit()
                            .putBoolean("is_running", false)
                            .putLong("elapsed_time", elapsed)
                            .apply()
                        updateAllWidgets(context)
                    }
                }
                ACTION_RESET -> {
                    prefs.edit()
                        .putBoolean("is_running", false)
                        .putLong("base_time", 0L)
                        .putLong("elapsed_time", 0L)
                        .apply()
                    updateAllWidgets(context)
                }
            }
        }

        private fun updateAllWidgets(context: Context) {
            val appWidgetManager = AppWidgetManager.getInstance(context)
            val ids = appWidgetManager.getAppWidgetIds(
                ComponentName(context, StopwatchAppWidgetProvider::class.java)
            )
            for (id in ids) {
                buildWidgetViews(context, appWidgetManager, id)
            }
        }

        private fun buildWidgetViews(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val views = RemoteViews(context.packageName, R.layout.widget_stopwatch)
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val now = SystemClock.elapsedRealtime()
            var isRunning = prefs.getBoolean("is_running", false)
            val baseTime = prefs.getLong("base_time", now)
            val elapsedTime = prefs.getLong("elapsed_time", 0L).coerceAtLeast(0L)

            // Guard against device reboot resetting SystemClock.elapsedRealtime()
            if (isRunning && baseTime > now) {
                isRunning = false
                prefs.edit()
                    .putBoolean("is_running", false)
                    .putLong("base_time", 0L)
                    .putLong("elapsed_time", 0L)
                    .apply()
            }

            if (isRunning) {
                views.setChronometer(R.id.chronometer_view, baseTime, "%s", true)
            } else {
                views.setChronometer(R.id.chronometer_view, now - elapsedTime, "%s", false)
            }

            val startIntent = Intent(context, StopwatchControlReceiver::class.java).apply {
                action = ACTION_START
            }
            val pStart = PendingIntent.getBroadcast(
                context, 101, startIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_stopwatch_start, pStart)

            val stopIntent = Intent(context, StopwatchControlReceiver::class.java).apply {
                action = ACTION_STOP
            }
            val pStop = PendingIntent.getBroadcast(
                context, 102, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_stopwatch_stop, pStop)

            val resetIntent = Intent(context, StopwatchControlReceiver::class.java).apply {
                action = ACTION_RESET
            }
            val pReset = PendingIntent.getBroadcast(
                context, 103, resetIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.btn_stopwatch_reset, pReset)

            val pOpen = AeroWidgetRouter.createRoutePendingIntent(
                context,
                Screen.Stopwatch.route,
                appWidgetId
            )
            views.setOnClickPendingIntent(R.id.widget_stopwatch_root, pOpen)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }

        fun resetRunningAfterReboot(context: Context) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.getBoolean("is_running", false)) {
                prefs.edit()
                    .putBoolean("is_running", false)
                    .putLong("base_time", 0L)
                    .apply()
            }
        }
    }
}
