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

class NetworkGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val config = loadWidgetConfigForGlance(context, id)
        val colors = resolveWidgetColors(config)
        val network = WidgetDataRepository.getNetworkInfo(context)

        val titleText = if (config.title.isNotBlank()) config.title.uppercase() else "AEROKIT // NETWORK"
        val openIpAction = AeroWidgetRouter.createRouteAction(context, Screen.IpInfo.route)
        val openSpeedAction = AeroWidgetRouter.createRouteAction(context, Screen.SpeedTest.route)

        provideContent {
            val size = LocalSize.current
            val isCompact = config.layoutMode == "compact" || (config.layoutMode == "auto" && size.width < 180.dp && size.height < 160.dp)

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(colors.background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openIpAction),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                AeroWidgetHeader(
                    title = titleText,
                    actionLabel = "↻ REFRESH",
                    colors = colors,
                    action = actionRunCallback<RefreshNetworkActionCallback>()
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(colors.surface)
                        .cornerRadius(12.dp)
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Column(modifier = GlanceModifier.fillMaxWidth()) {
                        Row(
                            modifier = GlanceModifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = network.connectionType.uppercase(),
                                style = TextStyle(
                                    color = colors.textPrimary,
                                    fontSize = if (isCompact) 18.sp else 22.sp,
                                    fontWeight = FontWeight.Bold
                                ),
                                modifier = GlanceModifier.defaultWeight(),
                                maxLines = 1
                            )
                            Text(
                                text = if (network.isConnected) "● ONLINE" else "○ OFFLINE",
                                style = TextStyle(
                                    color = if (network.isConnected) colors.textPrimary else colors.accent,
                                    fontSize = 9.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            )
                        }

                        Spacer(modifier = GlanceModifier.height(2.dp))

                        Text(
                            text = network.connectionStatus,
                            style = TextStyle(
                                color = colors.textSecondary,
                                fontSize = 10.sp
                            ),
                            maxLines = 1
                        )
                    }
                }

                if (!isCompact) {
                    Spacer(modifier = GlanceModifier.height(6.dp))

                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        AeroMetricTile("LOCAL IP", network.ipAddress, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        AeroMetricTile(
                            "METERING",
                            if (network.isConnected) (if (network.isMetered) "METERED" else "UNMETERED") else "NONE",
                            colors,
                            GlanceModifier.defaultWeight()
                        )
                        if (size.width >= 180.dp) {
                            Spacer(modifier = GlanceModifier.width(6.dp))
                            AeroMetricTile(
                                "SPEED TEST",
                                "OPEN ↗",
                                colors,
                                GlanceModifier.defaultWeight().clickable(openSpeedAction)
                            )
                        }
                    }
                }
            }
        }
    }
}

class RefreshNetworkActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        NetworkGlanceWidget().update(context, glanceId)
    }
}

class NetworkWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NetworkGlanceWidget()
}
