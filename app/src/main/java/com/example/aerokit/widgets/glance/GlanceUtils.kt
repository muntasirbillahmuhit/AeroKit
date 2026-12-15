package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import com.example.aerokit.widgets.routing.AeroWidgetRouter

val RouteActionKey: ActionParameters.Key<String> = AeroWidgetRouter.RouteActionKey

fun openRouteAction(context: Context, route: String): Action {
    return AeroWidgetRouter.createRouteAction(context, route)
}
