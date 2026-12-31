package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Female
import androidx.compose.material.icons.outlined.Male
import androidx.compose.material.icons.outlined.MonitorWeight
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ToolRegistry
import com.example.data.logic.CalculatorLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import java.util.Locale

private enum class GenderOption(val label: String) {
    MALE("Male"),
    FEMALE("Female"),
}

@Composable
fun BmiCalculatorTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("bmi_calculator")!! }

    var gender by remember { mutableStateOf(GenderOption.MALE) }
    var heightText by remember { mutableStateOf("") }
    var weightText by remember { mutableStateOf("") }
    var result by remember { mutableStateOf<CalculatorLogic.BmiResult?>(null) }

    val heightVal = heightText.trim().toDoubleOrNull()
    val weightVal = weightText.trim().toDoubleOrNull()
    val canCalculate = heightVal != null && weightVal != null &&
        heightVal.isFinite() && weightVal.isFinite() &&
        heightVal > 0.0 && weightVal > 0.0

    StandardToolScreen(maxContentWidth = 600.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            bottomSpacing = 0.dp,
        )

        // Gender Selection Cards
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            GenderCard(
                label = GenderOption.MALE.label,
                icon = Icons.Outlined.Male,
                selected = gender == GenderOption.MALE,
                onClick = { gender = GenderOption.MALE },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bmi_gender_male"),
            )
            GenderCard(
                label = GenderOption.FEMALE.label,
                icon = Icons.Outlined.Female,
                selected = gender == GenderOption.FEMALE,
                onClick = { gender = GenderOption.FEMALE },
                modifier = Modifier
                    .weight(1f)
                    .testTag("bmi_gender_female"),
            )
        }

        // Height & Weight Inputs
        ImageSettingsCard(title = "Measurements") {
            AeroTextField(
                value = heightText,
                onValueChange = {
                    heightText = it
                    result = null
                },
                label = "Height (cm)",
                placeholder = "Height in cm",
                mono = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.testTag("bmi_height_input"),
            )
            Spacer(Modifier.height(12.dp))
            AeroTextField(
                value = weightText,
                onValueChange = {
                    weightText = it
                    result = null
                },
                label = "Weight (kg)",
                placeholder = "Weight in kg",
                mono = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                modifier = Modifier.testTag("bmi_weight_input"),
            )
        }

        AeroButton(
            text = "Calculate BMI",
            icon = Icons.Outlined.MonitorWeight,
            variant = AeroButtonVariant.ACCENT,
            enabled = canCalculate,
            onClick = {
                if (heightVal != null && weightVal != null) {
                    result = CalculatorLogic.calculateBmi(heightVal, weightVal)
                    vm.haptic(10L)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("bmi_calculate_button"),
        )

        // Result shown ONLY after calculating
        result?.let { res ->
            val categoryColor = when (res.category) {
                CalculatorLogic.BmiCategory.NORMAL -> c.ok
                CalculatorLogic.BmiCategory.UNDERWEIGHT,
                CalculatorLogic.BmiCategory.OVERWEIGHT,
                -> c.warn
                CalculatorLogic.BmiCategory.OBESE_CLASS_I,
                CalculatorLogic.BmiCategory.OBESE_CLASS_II,
                CalculatorLogic.BmiCategory.OBESE_CLASS_III,
                -> c.accent
            }
            ImageSettingsCard(title = "Result") {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = String.format(Locale.US, "%.1f", res.bmi),
                        color = categoryColor,
                        fontFamily = AeroMono,
                        fontWeight = FontWeight.Bold,
                        fontSize = 48.sp,
                        style = TextStyle(fontFeatureSettings = "tnum"),
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = res.category.label,
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 16.sp,
                    )
                    Spacer(Modifier.height(6.dp))
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(categoryColor.copy(alpha = 0.12f))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    ) {
                        Text(
                            text = "WHO Adult Range: ${res.category.rangeText}",
                            color = categoryColor,
                            fontFamily = AeroMono,
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp,
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "Calculated using kg / m². Standard WHO adult BMI categories apply equally regardless of gender.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 12.sp,
                    )
                }
            }
        }
    }
}

@Composable
private fun GenderCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val interaction = remember { MutableInteractionSource() }
    val shape = RoundedCornerShape(18.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .heightIn(min = 104.dp)
            .pressScale(interaction, pressedScale = 0.96f)
            .clip(shape)
            .background(if (selected) c.accent.copy(alpha = 0.12f) else c.surface)
            .border(
                width = if (selected) 2.dp else 1.dp,
                color = if (selected) c.accent else c.divider,
                shape = shape,
            )
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
            )
            .padding(vertical = 18.dp, horizontal = 12.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) c.accent else c.ink,
            modifier = Modifier.size(34.dp),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = label,
            color = if (selected) c.accent else c.ink,
            fontFamily = AeroSans,
            fontWeight = FontWeight.SemiBold,
            fontSize = 14.5.sp,
        )
    }
}
