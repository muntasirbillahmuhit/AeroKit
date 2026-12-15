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
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter
import java.util.UUID

class DevToolsGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val sampleUuid = UUID.randomUUID().toString().take(18) + "..."
        val sampleTimestamp = System.currentTimeMillis() / 1000

        val openUuidAction = AeroWidgetRouter.createRouteAction(context, Screen.UuidGenerator.route)
        val openJsonAction = AeroWidgetRouter.createRouteAction(context, Screen.JsonFormatter.route)
        val openTimestampAction = AeroWidgetRouter.createRouteAction(context, Screen.TimestampConverter.route)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openUuidAction)
            ) {
                AeroWidgetHeader(
                    title = "AEROKIT // DEV",
                    actionLabel = "↻ NEW UUID",
                    colors = resolveWidgetColors(com.example.aerokit.data.WidgetConfig()),
                    action = actionRunCallback<RefreshDevToolsActionCallback>()
                )

                Spacer(modifier = GlanceModifier.height(6.dp))

                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(AeroWidgetTheme.Surface)
                        .cornerRadius(10.dp)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "UUID V4",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextTertiary,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                    Text(
                        text = sampleUuid,
                        style = TextStyle(
                            color = AeroWidgetTheme.TextPrimary,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                    Spacer(modifier = GlanceModifier.height(4.dp))
                    Text(
                        text = "EPOCH: $sampleTimestamp",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextSecondary,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(8.dp)
                            .padding(vertical = 5.dp)
                            .clickable(openJsonAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "JSON ↗",
                            style = TextStyle(color = AeroWidgetTheme.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(8.dp)
                            .padding(vertical = 5.dp)
                            .clickable(openTimestampAction),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "UNIX ↗",
                            style = TextStyle(color = AeroWidgetTheme.TextPrimary, fontSize = 9.sp, fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }
        }
    }
}

class RefreshDevToolsActionCallback : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        DevToolsGlanceWidget().update(context, glanceId)
    }
}

class DevToolsWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DevToolsGlanceWidget()
}
