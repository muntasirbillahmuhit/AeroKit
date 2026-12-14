package com.example.aerokit.widgets.glance

import android.content.ComponentName
import android.content.Context
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import com.example.aerokit.MainActivity

val RouteActionKey = ActionParameters.Key<String>("route")

fun openRouteAction(context: Context, route: String): Action {
    return actionStartActivity(
        ComponentName(context, MainActivity::class.java),
        actionParametersOf(RouteActionKey to route)
    )
}
