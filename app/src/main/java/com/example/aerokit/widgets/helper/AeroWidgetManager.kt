package com.example.aerokit.widgets.helper

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.os.Build
import android.widget.Toast
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.widgets.glance.*
import com.example.aerokit.widgets.providers.*

object AeroWidgetManager {

    /**
     * Maps an AeroTool to its corresponding native home screen widget provider class.
     */
    fun getWidgetProviderForTool(tool: AeroTool?): Class<*>? {
        return when (tool) {
            AeroTool.CALCULATOR, AeroTool.SCIENTIFIC_CALCULATOR -> CalculatorWidgetReceiver::class.java
            AeroTool.STOPWATCH -> StopwatchAppWidgetProvider::class.java
            AeroTool.TIMER -> CountdownTimerWidgetReceiver::class.java
            AeroTool.POMODORO -> PomodoroWidgetReceiver::class.java
            AeroTool.BATTERY_INFO -> BatteryWidgetReceiver::class.java
            AeroTool.STORAGE_ANALYZER -> StorageWidgetReceiver::class.java
            AeroTool.CLOCK -> DigitalClockAppWidgetProvider::class.java
            AeroTool.NETWORK_TOOLS, AeroTool.SPEED_TEST -> NetworkWidgetReceiver::class.java
            AeroTool.WEATHER -> WeatherWidgetReceiver::class.java
            AeroTool.TASKS -> TodoListWidgetReceiver::class.java
            AeroTool.NOTES -> NotesWidgetReceiver::class.java
            AeroTool.UNIT_CONVERTER, AeroTool.CURRENCY_CONVERTER, AeroTool.TEMPERATURE_CONVERTER ->
                ConverterWidgetReceiver::class.java
            AeroTool.DEVELOPER_TOOLS, AeroTool.UUID_GENERATOR, AeroTool.JSON_FORMATTER, AeroTool.TIMESTAMP_CONVERTER ->
                DevToolsWidgetReceiver::class.java
            AeroTool.WIDGETS, AeroTool.SETTINGS -> UniversalWidgetReceiver::class.java
            else -> null
        }
    }

    /**
     * Checks if the device's default launcher supports pinning widgets programmatically (Android 8.0+).
     */
    fun isPinningSupported(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = context.getSystemService(AppWidgetManager::class.java)
            return appWidgetManager?.isRequestPinAppWidgetSupported == true
        }
        return false
    }

    /**
     * Requests the launcher to pin the widget on the Home Screen.
     * Returns true if the system pinning flow was launched, false if launcher pinning is unsupported.
     */
    fun requestPinWidget(context: Context, providerClass: Class<*>): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val appWidgetManager = context.getSystemService(AppWidgetManager::class.java)
            val myProvider = ComponentName(context, providerClass)
            if (appWidgetManager != null && appWidgetManager.isRequestPinAppWidgetSupported) {
                val requested = appWidgetManager.requestPinAppWidget(myProvider, null, null)
                if (requested) {
                    Toast.makeText(context, "Adding widget to Home Screen...", Toast.LENGTH_SHORT).show()
                    return true
                }
            }
        }
        return false
    }
}
