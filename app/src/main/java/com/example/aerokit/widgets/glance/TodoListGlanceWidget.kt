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
import com.example.aerokit.widgets.actions.TodoToggleActionCallback

class TodoListGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val todos = WidgetDataRepository.getTodos(context)

        val openAction = openRouteAction(context, "productivity")

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF1E202A))
                    .padding(12.dp)
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AeroKit Tasks",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF6C9EFF)),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "+ Open ↗",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF90A4AE)),
                            fontSize = 11.sp
                        ),
                        modifier = GlanceModifier.clickable(openAction)
                    )
                }

                Spacer(modifier = GlanceModifier.height(8.dp))

                // Tasks list
                if (todos.isEmpty()) {
                    Box(
                        modifier = GlanceModifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "All tasks completed! 🎉",
                            style = TextStyle(color = ColorProvider(Color(0xFFB0BEC5)), fontSize = 12.sp)
                        )
                    }
                } else {
                    Column(modifier = GlanceModifier.fillMaxSize()) {
                        todos.take(4).forEach { item ->
                            Row(
                                modifier = GlanceModifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Checkbox box
                                Box(
                                    modifier = GlanceModifier
                                        .size(18.dp)
                                        .background(if (item.isDone) Color(0xFF2F7FF5) else Color(0xFF2E344A))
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
                                            color = ColorProvider(Color.White),
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    )
                                }

                                Spacer(modifier = GlanceModifier.width(8.dp))

                                Text(
                                    text = item.text,
                                    style = TextStyle(
                                        color = ColorProvider(if (item.isDone) Color(0xFF78909C) else Color.White),
                                        fontSize = 12.sp,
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

class TodoListWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = TodoListGlanceWidget()
}
