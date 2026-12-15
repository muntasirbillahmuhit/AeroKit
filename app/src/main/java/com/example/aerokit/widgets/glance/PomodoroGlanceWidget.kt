package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.actions.PomodoroActionCallback
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class PomodoroGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val remaining = WidgetDataRepository.getPomodoroRemaining(context)
        val isRunning = WidgetDataRepository.isPomodoroRunning(context)
        val isBreak = WidgetDataRepository.isPomodoroBreak(context)

        val minutes = remaining / 60
        val seconds = remaining % 60
        val timeDisplay = String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)

        val openAction = AeroWidgetRouter.createRouteAction(context, Screen.PomodoroTimer.route)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Header Bar
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBreak) "AEROKIT // BREAK" else "AEROKIT // POMODORO",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "FOCUS ↗",
                        style = TextStyle(
                            color = AeroWidgetTheme.AccentRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.clickable(openAction)
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Time Display Card
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(AeroWidgetTheme.Surface)
                        .cornerRadius(10.dp)
                        .padding(vertical = 8.dp)
                        .clickable(openAction),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = timeDisplay,
                        style = TextStyle(
                            color = AeroWidgetTheme.TextPrimary,
                            fontSize = 28.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Action Buttons
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(if (isRunning) AeroWidgetTheme.AccentRed else AeroWidgetTheme.SurfaceElevated)
                            .cornerRadius(8.dp)
                            .padding(vertical = 8.dp)
                            .clickable(
                                actionRunCallback<PomodoroActionCallback>(
                                    actionParametersOf(PomodoroActionCallback.ActionParam to "toggle")
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isRunning) "PAUSE" else "START",
                            style = TextStyle(
                                color = AeroWidgetTheme.TextPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(8.dp))

                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(8.dp)
                            .padding(vertical = 8.dp)
                            .clickable(
                                actionRunCallback<PomodoroActionCallback>(
                                    actionParametersOf(PomodoroActionCallback.ActionParam to "reset")
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "RESET",
                            style = TextStyle(
                                color = AeroWidgetTheme.TextSecondary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Medium
                            )
                        )
                    }
                }
            }
        }
    }
}

class PomodoroWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PomodoroGlanceWidget()
}
