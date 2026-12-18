package com.example.aerokit.widgets.providers

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Non-exported internal receiver for stopwatch widget button PendingIntents.
 * Prevents external applications from spoofing widget control broadcasts.
 */
class StopwatchControlReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        StopwatchAppWidgetProvider.handleControlAction(context, action)
    }
}
