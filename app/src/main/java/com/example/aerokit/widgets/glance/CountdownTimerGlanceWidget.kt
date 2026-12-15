package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class CountdownTimerGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val config = loadWidgetConfigForGlance(context, id)
        val colors = resolveWidgetColors(config)

        val remaining = WidgetDataRepository.getPomodoroRemaining(context)
        val isRunning = WidgetDataRepository.isPomodoroRunning(context)

        val minutes = remaining / 60
        val seconds = remaining % 60
        val timeDisplay = String.format(java.util.Locale.US, "%02d:%02d", minutes, seconds)

        val titleText = if (config.title.isNotBlank()) config.title.uppercase() else "AEROKIT // TIMER"
        val openAction = AeroWidgetRouter.createRouteAction(context, Screen.CountdownTimer.route)

        provideContent {
            val size = LocalSize.current
            val isCompact = config.layoutMode == "compact" || (config.layoutMode == "auto" && size.height < 150.dp)

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(colors.background)
                    .cornerRadius(18.dp)
                    .padding(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = titleText,
                        style = TextStyle(
                            color = colors.textSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1,
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = if (isRunning) "● ACTIVE" else "PAUSED",
                        style = TextStyle(
                            color = if (isRunning) colors.accent else colors.textTertiary,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .defaultWeight()
                        .background(colors.surface)
                        .cornerRadius(10.dp)
                        .padding(vertical = 6.dp)
                        .clickable(openAction),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = timeDisplay,
                        style = TextStyle(
                            color = colors.textPrimary,
                            fontSize = if (isCompact) 24.sp else 30.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                if (!isCompact) {
                    Spacer(modifier = GlanceModifier.height(6.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        PresetButton("1m", 60, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        PresetButton("5m", 300, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        PresetButton("15m", 900, colors, GlanceModifier.defaultWeight())
                        Spacer(modifier = GlanceModifier.width(4.dp))
                        PresetButton("25m", 1500, colors, GlanceModifier.defaultWeight())
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(if (isRunning) colors.accent else colors.surfaceElevated)
                            .cornerRadius(8.dp)
                            .padding(vertical = 7.dp)
                            .clickable(
                                actionRunCallback<CountdownActionCallback>(
                                    actionParametersOf(CountdownActionCallback.ActionParam to "toggle")
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (isRunning) "PAUSE" else "START",
                            style = TextStyle(
                                color = colors.textPrimary,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }

                    Spacer(modifier = GlanceModifier.width(6.dp))

                    Box(
                        modifier = GlanceModifier
                            .defaultWeight()
                            .background(colors.surface)
                            .cornerRadius(8.dp)
                            .padding(vertical = 7.dp)
                            .clickable(
                                actionRunCallback<CountdownActionCallback>(
                                    actionParametersOf(CountdownActionCallback.ActionParam to "reset")
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "RESET",
                            style = TextStyle(
                                color = colors.textSecondary,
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

@Composable
private fun PresetButton(
    label: String,
    seconds: Int,
    colors: ResolvedWidgetColors,
    modifier: GlanceModifier = GlanceModifier
) {
    Box(
        modifier = modifier
            .background(colors.surface)
            .cornerRadius(6.dp)
            .padding(vertical = 4.dp)
            .clickable(
                actionRunCallback<CountdownActionCallback>(
                    actionParametersOf(
                        CountdownActionCallback.ActionParam to "preset",
                        CountdownActionCallback.SecondsParam to seconds.toString()
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = TextStyle(
                color = colors.textSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold
            )
        )
    }
}

class CountdownActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val action = parameters[ActionParam] ?: "toggle"
        when (action) {
            "reset" -> WidgetDataRepository.resetPomodoro(context)
            "preset" -> {
                val secs = parameters[SecondsParam]?.toIntOrNull() ?: (25 * 60)
                WidgetDataRepository.setCountdownDuration(context, secs)
            }
            else -> WidgetDataRepository.togglePomodoro(context)
        }
        CountdownTimerGlanceWidget().updateAll(context)
        PomodoroGlanceWidget().updateAll(context)
    }

    companion object {
        val ActionParam = ActionParameters.Key<String>("countdown_action")
        val SecondsParam = ActionParameters.Key<String>("countdown_secs")
    }
}

class CountdownTimerWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CountdownTimerGlanceWidget()
}
