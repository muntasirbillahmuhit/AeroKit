package com.example.aerokit.widgets.glance

import android.content.Context
import android.content.Intent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.background
import androidx.glance.layout.*
import androidx.glance.text.*
import androidx.glance.unit.ColorProvider
import com.example.aerokit.MainActivity
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.widgets.actions.PomodoroActionCallback

class PomodoroGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val remaining = WidgetDataRepository.getPomodoroRemaining(context)
        val isRunning = WidgetDataRepository.isPomodoroRunning(context)
        val isBreak = WidgetDataRepository.isPomodoroBreak(context)

        val minutes = remaining / 60
        val seconds = remaining % 60
        val timeDisplay = String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)

        val openAction = openRouteAction(context, "productivity")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF1E202A))
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (isBreak) "Break Time ☕" else "Focus Timer 🎯",
                        style = TextStyle(
                            color = ColorProvider(if (isBreak) Color(0xFF81C784) else Color(0xFFFF7043)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "Full App ↗",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF90A4AE)),
                            fontSize = 10.sp
                        ),
                        modifier = GlanceModifier.clickable(openAction)
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Time Display
                Text(
                    text = timeDisplay,
                    style = TextStyle(
                        color = ColorProvider(Color.White),
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Bold
                    )
                )

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Actions
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = GlanceModifier
                            .background(if (isRunning) Color(0xFFEF5350) else Color(0xFF2F7FF5))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .clickable(
                                actionRunCallback<PomodoroActionCallback>(
                                    actionParametersOf(PomodoroActionCallback.ActionParam to "toggle")
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isRunning) "Pause" else "Start",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(10.dp))

                    Box(
                        modifier = GlanceModifier
                            .background(Color(0xFF374151))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                            .clickable(
                                actionRunCallback<PomodoroActionCallback>(
                                    actionParametersOf(PomodoroActionCallback.ActionParam to "reset")
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Reset",
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFECEFF1)),
                                fontSize = 12.sp
                            )
                        )
                    }
                }
            }
        }
    }
}

class PomodoroWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = PomodoroGlanceWidget()
}
