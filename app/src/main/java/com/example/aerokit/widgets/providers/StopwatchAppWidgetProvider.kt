package com.example.aerokit.widgets.providers

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.SystemClock
import android.widget.RemoteViews
import com.example.aerokit.MainActivity
import com.example.aerokit.R

class StopwatchAppWidgetProvider : AppWidgetProvider() {

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        val prefs = context.getSharedPreferences("aerokit_stopwatch_prefs", Context.MODE_PRIVATE)

        when (action) {
            ACTION_START -> {
                val base = prefs.getLong("base_time", 0L)
                val elapsed = prefs.getLong("elapsed_time", 0L)
                val newBase = if (base == 0L) SystemClock.elapsedRealtime() else SystemClock.elapsedRealtime() - elapsed
                prefs.edit()
                    .putBoolean("is_running", true)
                    .putLong("base_time", newBase)
                    .apply()
                updateAllWidgets(context)
            }
            ACTION_STOP -> {
                val isRunning = prefs.getBoolean("is_running", false)
                if (isRunning) {
                    val base = prefs.getLong("base_time", SystemClock.elapsedRealtime())
                    val elapsed = SystemClock.elapsedRealtime() - base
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

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (appWidgetId in appWidgetIds) {
            buildWidgetViews(context, appWidgetManager, appWidgetId)
        }
    }

    private fun updateAllWidgets(context: Context) {
        val appWidgetManager = AppWidgetManager.getInstance(context)
        val ids = appWidgetManager.getAppWidgetIds(ComponentName(context, StopwatchAppWidgetProvider::class.java))
        for (id in ids) {
            buildWidgetViews(context, appWidgetManager, id)
        }
    }

    private fun buildWidgetViews(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int) {
        val views = RemoteViews(context.packageName, R.layout.widget_stopwatch)
        val prefs = context.getSharedPreferences("aerokit_stopwatch_prefs", Context.MODE_PRIVATE)
        val isRunning = prefs.getBoolean("is_running", false)
        val baseTime = prefs.getLong("base_time", SystemClock.elapsedRealtime())
        val elapsedTime = prefs.getLong("elapsed_time", 0L)

        if (isRunning) {
            views.setChronometer(R.id.chronometer_view, baseTime, "%s", true)
        } else {
            views.setChronometer(R.id.chronometer_view, SystemClock.elapsedRealtime() - elapsedTime, "%s", false)
        }

        // Action Start
        val startIntent = Intent(context, StopwatchAppWidgetProvider::class.java).apply {
            action = ACTION_START
        }
        val pStart = PendingIntent.getBroadcast(
            context, 101, startIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.btn_stopwatch_start, pStart)

        // Action Stop
        val stopIntent = Intent(context, StopwatchAppWidgetProvider::class.java).apply {
            action = ACTION_STOP
        }
        val pStop = PendingIntent.getBroadcast(
            context, 102, stopIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.btn_stopwatch_stop, pStop)

        // Action Reset
        val resetIntent = Intent(context, StopwatchAppWidgetProvider::class.java).apply {
            action = ACTION_RESET
        }
        val pReset = PendingIntent.getBroadcast(
            context, 103, resetIntent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.btn_stopwatch_reset, pReset)

        // Click root to open Productivity
        val openApp = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("route", "productivity")
        }
        val pOpen = PendingIntent.getActivity(
            context, appWidgetId, openApp, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        views.setOnClickPendingIntent(R.id.widget_stopwatch_root, pOpen)

        appWidgetManager.updateAppWidget(appWidgetId, views)
    }

    companion object {
        const val ACTION_START = "com.example.aerokit.widget.STOPWATCH_START"
        const val ACTION_STOP = "com.example.aerokit.widget.STOPWATCH_STOP"
        const val ACTION_RESET = "com.example.aerokit.widget.STOPWATCH_RESET"
    }
}
