package com.example.aerokit.widgets.actions

import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.updateAll
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.widgets.glance.*

class CalculatorActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val key = parameters[KeyParam] ?: return
        WidgetDataRepository.appendCalcInput(context, key)
        CalculatorGlanceWidget().update(context, glanceId)
    }

    companion object {
        val KeyParam = ActionParameters.Key<String>("calc_key")
    }
}

class TodoToggleActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val todoId = parameters[TodoIdParam] ?: return
        WidgetDataRepository.toggleTodo(context, todoId)
        TodoListGlanceWidget().update(context, glanceId)
    }

    companion object {
        val TodoIdParam = ActionParameters.Key<String>("todo_id")
    }
}

class PomodoroActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        val action = parameters[ActionParam] ?: "toggle"
        if (action == "reset") {
            WidgetDataRepository.resetPomodoro(context)
        } else {
            WidgetDataRepository.togglePomodoro(context)
        }
        PomodoroGlanceWidget().update(context, glanceId)
        CountdownTimerGlanceWidget().updateAll(context)
    }

    companion object {
        val ActionParam = ActionParameters.Key<String>("pomo_action")
    }
}

class RefreshDeviceActionCallback : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        BatteryGlanceWidget().update(context, glanceId)
    }
}
