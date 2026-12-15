package com.example.aerokit.widgets.glance

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.DpSize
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
import com.example.aerokit.widgets.actions.CalculatorActionCallback
import com.example.aerokit.widgets.routing.AeroWidgetRouter

class CalculatorGlanceWidget : GlanceAppWidget() {

    companion object {
        private val SMALL_SQUARE = DpSize(120.dp, 120.dp)
        private val MEDIUM_HORIZONTAL = DpSize(220.dp, 120.dp)
        private val LARGE_SQUARE = DpSize(220.dp, 220.dp)
    }

    override val sizeMode = SizeMode.Responsive(
        setOf(SMALL_SQUARE, MEDIUM_HORIZONTAL, LARGE_SQUARE)
    )

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val expr = WidgetDataRepository.getCalcExpression(context)
        val res = WidgetDataRepository.getCalcResult(context)
        val openCalcAction = AeroWidgetRouter.createRouteAction(context, Screen.Calculator.route)

        provideContent {
            val size = LocalSize.current
            val isSmall = size.height < 170.dp && size.width < 180.dp
            val isMedium = size.height < 170.dp && size.width >= 180.dp

            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(AeroWidgetTheme.Background)
                    .cornerRadius(18.dp)
                    .padding(8.dp),
                verticalAlignment = Alignment.Top,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Bar (Nothing OS Industrial Micro-typography)
                Row(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AEROKIT // CALC",
                        style = TextStyle(
                            color = AeroWidgetTheme.TextSecondary,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.defaultWeight()
                    )
                    Text(
                        text = "SCI ↗",
                        style = TextStyle(
                            color = AeroWidgetTheme.AccentRed,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = GlanceModifier.clickable(openCalcAction)
                    )
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                // Numerical Display Panel
                Box(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .background(AeroWidgetTheme.Surface)
                        .cornerRadius(10.dp)
                        .padding(horizontal = 10.dp, vertical = 6.dp)
                        .clickable(openCalcAction)
                ) {
                    Column(
                        modifier = GlanceModifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = if (expr == "0") "" else expr,
                            style = TextStyle(
                                color = AeroWidgetTheme.TextSecondary,
                                fontSize = if (isSmall) 10.sp else 12.sp
                            ),
                            maxLines = 1
                        )
                        Text(
                            text = res,
                            style = TextStyle(
                                color = AeroWidgetTheme.TextPrimary,
                                fontSize = if (isSmall) 18.sp else 22.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                    }
                }

                Spacer(modifier = GlanceModifier.height(4.dp))

                if (isSmall) {
                    // 2x2 Small Layout: Quick operators & equals
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("C", GlanceModifier.defaultWeight(), isSpecial = true)
                        CalcKey("⌫", GlanceModifier.defaultWeight(), isSpecial = true)
                        CalcKey("+", GlanceModifier.defaultWeight(), isOp = true)
                        CalcKey("=", GlanceModifier.defaultWeight(), isEquals = true)
                    }
                } else if (isMedium) {
                    // Medium Horizontal (4x2): Compact two-row keypad
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("7", GlanceModifier.defaultWeight())
                        CalcKey("8", GlanceModifier.defaultWeight())
                        CalcKey("9", GlanceModifier.defaultWeight())
                        CalcKey("÷", GlanceModifier.defaultWeight(), isOp = true)
                        CalcKey("×", GlanceModifier.defaultWeight(), isOp = true)
                        CalcKey("C", GlanceModifier.defaultWeight(), isSpecial = true)
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("4", GlanceModifier.defaultWeight())
                        CalcKey("5", GlanceModifier.defaultWeight())
                        CalcKey("6", GlanceModifier.defaultWeight())
                        CalcKey("-", GlanceModifier.defaultWeight(), isOp = true)
                        CalcKey("+", GlanceModifier.defaultWeight(), isOp = true)
                        CalcKey("=", GlanceModifier.defaultWeight(), isEquals = true)
                    }
                } else {
                    // Standard / Large Layout (3x3 / 4x4): Full 5-row Nothing OS Keypad
                    // Row 1: C, ⌫, ÷, ×
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("C", GlanceModifier.defaultWeight(), isSpecial = true)
                        CalcKey("⌫", GlanceModifier.defaultWeight(), isSpecial = true)
                        CalcKey("÷", GlanceModifier.defaultWeight(), isOp = true)
                        CalcKey("×", GlanceModifier.defaultWeight(), isOp = true)
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    // Row 2: 7, 8, 9, -
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("7", GlanceModifier.defaultWeight())
                        CalcKey("8", GlanceModifier.defaultWeight())
                        CalcKey("9", GlanceModifier.defaultWeight())
                        CalcKey("-", GlanceModifier.defaultWeight(), isOp = true)
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    // Row 3: 4, 5, 6, +
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("4", GlanceModifier.defaultWeight())
                        CalcKey("5", GlanceModifier.defaultWeight())
                        CalcKey("6", GlanceModifier.defaultWeight())
                        CalcKey("+", GlanceModifier.defaultWeight(), isOp = true)
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    // Row 4: 1, 2, 3, =
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("1", GlanceModifier.defaultWeight())
                        CalcKey("2", GlanceModifier.defaultWeight())
                        CalcKey("3", GlanceModifier.defaultWeight())
                        CalcKey("=", GlanceModifier.defaultWeight(), isEquals = true)
                    }
                    Spacer(modifier = GlanceModifier.height(3.dp))
                    // Row 5: 0, .
                    Row(
                        modifier = GlanceModifier.fillMaxWidth().defaultWeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CalcKey("0", GlanceModifier.defaultWeight())
                        CalcKey(".", GlanceModifier.defaultWeight())
                    }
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
        isEquals -> AeroWidgetTheme.AccentRed
        isSpecial -> AeroWidgetTheme.SurfaceElevated
        isOp -> AeroWidgetTheme.Surface
        else -> AeroWidgetTheme.Surface
    }

    val textColor = when {
        isEquals -> AeroWidgetTheme.TextPrimary
        isSpecial -> AeroWidgetTheme.AccentRed
        isOp -> AeroWidgetTheme.TextSecondary
        else -> AeroWidgetTheme.TextPrimary
    }

    Box(
        modifier = modifier
            .fillMaxHeight()
            .padding(horizontal = 2.dp)
            .background(bg)
            .cornerRadius(8.dp)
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
                color = textColor,
                fontSize = if (isEquals) 16.sp else 14.sp,
                fontWeight = if (isEquals || isOp || isSpecial) FontWeight.Bold else FontWeight.Medium
            )
        )
    }
}

class CalculatorWidgetReceiver : BaseAeroGlanceWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = CalculatorGlanceWidget()
}
