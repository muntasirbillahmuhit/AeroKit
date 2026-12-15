package com.example.aerokit.widgets.shortcuts

import android.content.Context
import androidx.core.graphics.drawable.IconCompat
import androidx.core.content.pm.ShortcutInfoCompat
import androidx.core.content.pm.ShortcutManagerCompat
import com.example.aerokit.R
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

object AeroShortcutManager {

    /**
     * Updates dynamic app shortcuts based on user favorites and top tools.
     * Respects Android launcher limits (typically max 4 dynamic shortcuts).
     */
    fun updateDynamicShortcuts(context: Context) {
        try {
            val maxCount = ShortcutManagerCompat.getMaxShortcutCountPerActivity(context).coerceAtMost(4)
            if (maxCount <= 0) return

            val favoriteIds = FavoritesRepository.ensureLoaded(context)
            val shortcuts = mutableListOf<ShortcutInfoCompat>()
            val addedRoutes = mutableSetOf<String>()

            // 1. Prioritize user favorites
            for (favId in favoriteIds) {
                if (shortcuts.size >= maxCount) break
                val tool = ToolRegistry.toolById(favId) ?: continue
                if (addedRoutes.contains(tool.route)) continue

                val shortcut = ShortcutInfoCompat.Builder(context, "dyn_${tool.id}")
                    .setShortLabel(tool.name.take(12))
                    .setLongLabel("AeroKit: ${tool.name}")
                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                    .setIntent(AeroWidgetRouter.createRouteIntent(context, tool.route))
                    .build()

                shortcuts.add(shortcut)
                addedRoutes.add(tool.route)
            }

            // 2. Default essential utility shortcuts if slots remain
            val defaultShortcuts = listOf(
                Triple("dyn_calc", "Calculator", Screen.Calculator.route),
                Triple("dyn_stopwatch", "Stopwatch", Screen.Stopwatch.route),
                Triple("dyn_timer", "Timer", Screen.CountdownTimer.route),
                Triple("dyn_storage", "Storage", Screen.StorageAnalyzer.route),
                Triple("dyn_battery", "Battery", Screen.BatteryMonitor.route)
            )

            for ((id, label, route) in defaultShortcuts) {
                if (shortcuts.size >= maxCount) break
                if (addedRoutes.contains(route)) continue

                val shortcut = ShortcutInfoCompat.Builder(context, id)
                    .setShortLabel(label)
                    .setLongLabel("AeroKit $label")
                    .setIcon(IconCompat.createWithResource(context, R.mipmap.ic_launcher))
                    .setIntent(AeroWidgetRouter.createRouteIntent(context, route))
                    .build()

                shortcuts.add(shortcut)
                addedRoutes.add(route)
            }

            ShortcutManagerCompat.setDynamicShortcuts(context, shortcuts)
        } catch (_: Exception) {
            // Launcher shortcut sync failed gracefully
        }
    }
}
