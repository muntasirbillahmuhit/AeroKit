package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.*
import androidx.glance.layout.*
import androidx.glance.text.*
import com.example.aerokit.ui.navigation.Screen
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class ConverterGlanceWidget : GlanceAppWidget() {

    override val sizeMode = AeroWidgetSizes.RESPONSIVE_MODE

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val openLength = AeroWidgetRouter.createRouteAction(context, "converter?tab=length")
        val openWeight = AeroWidgetRouter.createRouteAction(context, "converter?tab=weight")
        val openTemp = AeroWidgetRouter.createRouteAction(context, "converter?tab=temperature")
        val openCurrency = AeroWidgetRouter.createRouteAction(context, "converter?tab=currency")
        val openAll = AeroWidgetRouter.createRouteAction(context, Screen.Converter.route)

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(12.dp)
                    .clickable(openAll)
            ) {
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AEROKIT // CONVERTER",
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
                        )
                    )
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    ConverterPill("LENGTH", "m · km · mi · ft", openLength, GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    ConverterPill("WEIGHT", "kg · g · lb · oz", openWeight, GlanceModifier.defaultWeight())
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                Row(modifier = GlanceModifier.fillMaxWidth().defaultWeight()) {
                    ConverterPill("TEMP", "°C · °F · K", openTemp, GlanceModifier.defaultWeight())
                    Spacer(modifier = GlanceModifier.width(6.dp))
                    ConverterPill("FX RATES", "Currency", openCurrency, GlanceModifier.defaultWeight())
                }
            }
        }
    }
}

@Composable
private fun ConverterPill(
    title: String,
    subtitle: String,
    action: Action,
    modifier: GlanceModifier = GlanceModifier
) {
    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(AeroWidgetTheme.Surface)
            .cornerRadius(10.dp)
            .padding(8.dp)
            .clickable(action),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = TextStyle(
                color = AeroWidgetTheme.TextPrimary,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
        Text(
            text = subtitle,
            style = TextStyle(
                color = AeroWidgetTheme.TextSecondary,
                fontSize = 9.sp
            ),
            maxLines = 1
        )
    }
}

class ConverterWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ConverterGlanceWidget()
}
