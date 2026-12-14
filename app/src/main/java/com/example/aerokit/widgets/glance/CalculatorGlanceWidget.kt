package com.example.aerokit.widgets.glance

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.*
import androidx.glance.action.ActionParameters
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
import com.example.aerokit.widgets.actions.CalculatorActionCallback

class CalculatorGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val expr = WidgetDataRepository.getCalcExpression(context)
        val res = WidgetDataRepository.getCalcResult(context)

        val mainComponent = ComponentName(context, MainActivity::class.java)
        val routeKey = ActionParameters.Key<String>("route")
        val openCalcAction = actionStartActivity(mainComponent, actionParametersOf(routeKey to "calculator"))

        provideContent {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(Color(0xFF1E202A))
                    .padding(12.dp)
                    .clickable(openCalcAction),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header & Display
                Row(
                    modifier = GlanceModifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AeroKit Calc",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF6C9EFF)),
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "Sci Calc ↗",
                        style = TextStyle(
                            color = ColorProvider(Color(0xFF90A4AE)),
                            fontSize = 11.sp
                        ),
                        modifier = GlanceModifier.clickable(openCalcAction)
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Display Screen
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(Color(0xFF12141C))
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Column(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = expr,
                            style = TextStyle(
                                color = ColorProvider(Color(0xFF90A4AE)),
                                fontSize = 12.sp
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = "= $res",
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(6.dp))

                // Keypad Row 1: 7, 8, 9, ÷, C
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalcKey("7", GlanceModifier.defaultWeight())
                    CalcKey("8", GlanceModifier.defaultWeight())
                    CalcKey("9", GlanceModifier.defaultWeight())
                    CalcKey("÷", GlanceModifier.defaultWeight(), isOp = true)
                    CalcKey("C", GlanceModifier.defaultWeight(), isSpecial = true)
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Keypad Row 2: 4, 5, 6, ×, ⌫
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalcKey("4", GlanceModifier.defaultWeight())
                    CalcKey("5", GlanceModifier.defaultWeight())
                    CalcKey("6", GlanceModifier.defaultWeight())
                    CalcKey("×", GlanceModifier.defaultWeight(), isOp = true)
                    CalcKey("⌫", GlanceModifier.defaultWeight(), isSpecial = true)
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Keypad Row 3: 1, 2, 3, -, +
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalcKey("1", GlanceModifier.defaultWeight())
                    CalcKey("2", GlanceModifier.defaultWeight())
                    CalcKey("3", GlanceModifier.defaultWeight())
                    CalcKey("-", GlanceModifier.defaultWeight(), isOp = true)
                    CalcKey("+", GlanceModifier.defaultWeight(), isOp = true)
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Keypad Row 4: 0, ., =
                Row(
                    modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CalcKey("0", GlanceModifier.defaultWeight())
                    CalcKey(".", GlanceModifier.defaultWeight())
                    CalcKey("=", GlanceModifier.defaultWeight(), isEquals = true)
                }
            }
        }
    }
}

@Composable
private fun CalcKey(
    key: String,
    modifier: GlanceModifier = GlanceModifier,
    isOp: Boolean = false,
    isSpecial: Boolean = false,
    isEquals: Boolean = false
) {
    val bg = when {
        isEquals -> Color(0xFF2F7FF5)
        isOp -> Color(0xFF2E344A)
        isSpecial -> Color(0xFF3E2D3E)
        else -> Color(0xFF282C3D)
    }
    val textColor = when {
        isEquals -> Color.White
        isOp -> Color(0xFF82B1FF)
        isSpecial -> Color(0xFFFF8A80)
        else -> Color.White
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 2.dp)
            .background(bg)
            .clickable(
                actionRunCallback<CalculatorActionCallback>(
                    actionParametersOf(CalculatorActionCallback.KeyParam to key)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = key,
            style = TextStyle(
                color = ColorProvider(textColor),
                fontSize = 14.sp,
                fontWeight = if (isEquals || isOp) FontWeight.Bold else FontWeight.Normal
            )
        )
    }
}

class CalculatorWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalculatorGlanceWidget()
}
