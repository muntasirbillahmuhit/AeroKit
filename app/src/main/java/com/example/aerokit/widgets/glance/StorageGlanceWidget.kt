package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class StorageGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val config = loadWidgetConfigForGlance(context, id)
        val colors = resolveWidgetColors(config)
        val storage = WidgetDataRepository.getDetailedStorageInfo()

        val titleText = if (config.title.isNotBlank()) config.title.uppercase() else "AEROKIT // STORAGE"
        val openAction = AeroWidgetRouter.createRouteAction(context, Screen.StorageAnalyzer.route)

        provideContent {
            val size = LocalSize.current
            val isCompact = config.layoutMode == "compact" || (config.layoutMode == "auto" && size.width < 180.dp && size.height < 160.dp)

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(colors.background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openAction),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AeroWidgetHeader(
                    title = titleText,
                    actionLabel = "↻ REFRESH",
                    colors = colors,
                    action = actionRunCallback<RefreshStorageActionCallback>()
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Main Storage Card
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(colors.surface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = GlanceModifier.defaultWeight()) {
                            Text(
                                text = "${storage.usedPercentage}%",
                                style = TextStyle(
                                    color = if (storage.usedPercentage >= 90) colors.accent else colors.textPrimary,
                                    fontSize = if (isCompact) 22.sp else 28.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "USED CAPACITY",
                                style = TextStyle(
                                    color = colors.textSecondary,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "${storage.formattedUsed} / ${storage.formattedTotal}",
                                style = TextStyle(
                                    color = colors.textPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                            Text(
                                text = "${storage.formattedFree} free",
                                style = TextStyle(
                                    color = colors.textSecondary,
                                    fontSize = 10.sp
                                )
                            )
                        }
                    }
                }

                if (!isCompact) {
                    Spacer(modifier = GlanceModifier.height(6.dp))

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AeroMetricTile("USED", storage.formattedUsed, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        AeroMetricTile("AVAILABLE", storage.formattedFree, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        AeroMetricTile("TOTAL", storage.formattedTotal, colors, GlanceModifier.defaultWeight())
                    }
                }
            }
        }
    }
}

class RefreshStorageActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        StorageGlanceWidget().update(context, glanceId)
    }
}

class StorageWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = StorageGlanceWidget()
}
