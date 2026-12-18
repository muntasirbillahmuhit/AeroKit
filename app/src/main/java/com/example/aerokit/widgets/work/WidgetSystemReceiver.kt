package com.example.aerokit.widgets.work

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.aerokit.data.PrecisionTimerEngine
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.widgets.providers.StopwatchAppWidgetProvider
import com.example.aerokit.widgets.shortcuts.AeroShortcutManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class WidgetSystemReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            val isReboot = action == Intent.ACTION_BOOT_COMPLETED
            if (isReboot) {
                StopwatchAppWidgetProvider.resetRunningAfterReboot(context)
            }
            PrecisionTimerEngine.restoreAfterBootOrPackageUpdate(context, isReboot = isReboot)
            AeroShortcutManager.updateDynamicShortcuts(context)
            WidgetUpdateWorker.schedulePeriodic(context)

            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.IO).launch {
                try {
                    WidgetDataRepository.refreshAllWidgetsSuspend(context)
                } catch (e: Exception) {
                    Log.w("WidgetSystemReceiver", "Widget refresh failed after $action", e)
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
