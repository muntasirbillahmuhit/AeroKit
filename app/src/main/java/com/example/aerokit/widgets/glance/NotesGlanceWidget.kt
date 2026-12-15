package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class NotesGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val notes = WidgetDataRepository.getNotes(context)
        val latest = notes.firstOrNull()

        val openAction = AeroWidgetRouter.createRouteAction(context, Screen.QuickNotes.route)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openAction),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AEROKIT // NOTES",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "+ NEW ↗",
                        style = TextStyle(
                            color = AeroWidgetTheme.AccentRed,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                if (latest == null) {
                    Box(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(10.dp)
                            .padding(10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tap to create a quick note",
                            style = TextStyle(color = AeroWidgetTheme.TextSecondary, fontSize = 11.sp)
                        )
                    }
                } else {
                    Column(
                        modifier = GlanceModifier
                            .fillMaxSize()
                            .background(AeroWidgetTheme.Surface)
                            .cornerRadius(10.dp)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = latest.title.ifBlank { "UNTITLED NOTE" }.uppercase(),
                            style = TextStyle(
                                color = AeroWidgetTheme.TextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.height(4.dp))
                        Text(
                            text = latest.content.ifBlank { "No content recorded." },
                            style = TextStyle(
                                color = AeroWidgetTheme.TextSecondary,
                                fontSize = 11.sp
                            ),
                            maxLines = 3
                        )
                    }
                }
            }
        }
    }
}

class NotesWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = NotesGlanceWidget()
}
