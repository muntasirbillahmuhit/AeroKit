package com.example.aerokit.widgets.routing

import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.glance.action.Action
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.actionStartActivity
import com.example.aerokit.MainActivity

object AeroWidgetRouter {
    val RouteActionKey = ActionParameters.Key<String>("route")
    const val EXTRA_ROUTE = "route"

    fun createRouteIntent(context: Context, route: String): Intent {
        return Intent(context, MainActivity::class.java).apply {
            action = Intent.ACTION_VIEW
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_ROUTE, route)
        }
    }

    fun createRoutePendingIntent(
        context: Context,
        route: String,
        requestCode: Int = route.hashCode()
    ): PendingIntent {
        val intent = createRouteIntent(context, route)
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun createRouteAction(context: Context, route: String): Action {
        return actionStartActivity(
            ComponentName(context, MainActivity::class.java),
            actionParametersOf(RouteActionKey to route)
        )
    }
}
