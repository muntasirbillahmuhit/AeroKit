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
import com.example.aerokit.widgets.actions.TodoToggleActionCallback
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class TodoListGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val todos = WidgetDataRepository.getTodos(context)
        val openAction = AeroWidgetRouter.createRouteAction(context, Screen.DailyTasks.route)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AEROKIT // TASKS",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "OPEN ↗",
                        style = TextStyle(
                            color = AeroWidgetTheme.AccentRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.clickable(openAction)
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Tasks list
                if (todos.isEmpty()) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(10.dp)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All tasks completed",
                            style = TextStyle(color = AeroWidgetTheme.TextSecondary, fontSize = 11.sp)
                        )
                    }
                } else {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(10.dp)
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                    ) {
                        todos.take(4).forEach { item ->
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(vertical = 3.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Checkbox box
                                Box(
                                    modifier = GlanceModifier
                                        .size(16.dp)
                                        .background(if (item.isDone) AeroWidgetTheme.AccentRed else AeroWidgetTheme.SurfaceElevated)
                                        .cornerRadius(4.dp)
                                        .clickable(
                                            actionRunCallback<TodoToggleActionCallback>(
                                                actionParametersOf(TodoToggleActionCallback.TodoIdParam to item.id)
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = if (item.isDone) "✓" else "",
                                        style = TextStyle(
                                            color = AeroWidgetTheme.TextPrimary,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }

                                Spacer(modifier = GlanceModifier.width(8.dp))

                                Text(
                                    text = item.text,
                                    style = TextStyle(
                                        color = if (item.isDone) AeroWidgetTheme.TextTertiary else AeroWidgetTheme.TextPrimary,
                                        fontSize = 11.sp,
                                        textDecoration = if (item.isDone) TextDecoration.LineThrough else TextDecoration.None
                                    ),
                                    maxLines = 1,
                                    modifier = GlanceModifier.defaultWeight()
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

class TodoListWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoListGlanceWidget()
}
