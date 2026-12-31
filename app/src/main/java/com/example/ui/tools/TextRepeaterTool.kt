package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.data.logic.TextToolsLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlin.math.roundToInt

@Composable
fun TextRepeaterTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("text_repeater")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var input by remember { mutableStateOf("") }
    var countText by remember { mutableStateOf("10") }
    var repeatCount by remember { mutableIntStateOf(10) }
    var separateNewLine by remember { mutableStateOf(true) }

    val result = remember(input, repeatCount, separateNewLine) {
        TextToolsLogic.repeatText(input, repeatCount, separateNewLine)
    }

    StandardToolScreen(maxContentWidth = 600.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            bottomSpacing = 0.dp,
        )

        // Input Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            AeroSectionHeader("Enter Text")
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = "Type text to repeat",
                singleLine = false,
                minLines = 3,
                modifier = Modifier.testTag("repeater_text_input"),
            )
        }

        // Repeat Count Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            AeroSectionHeader("Repeat Count", count = "${repeatCount}×", highlightCount = true)
            Spacer(Modifier.height(10.dp))
            AeroTextField(
                value = countText,
                onValueChange = { raw ->
                    val digits = raw.filter(Char::isDigit).take(4)
                    countText = digits
                    digits.toIntOrNull()?.let { parsed ->
                        repeatCount = parsed.coerceIn(
                            TextToolsLogic.MIN_REPEAT_COUNT,
                            TextToolsLogic.MAX_REPEAT_COUNT,
                        )
                    }
                },
                label = "Count (${TextToolsLogic.MIN_REPEAT_COUNT}–${TextToolsLogic.MAX_REPEAT_COUNT})",
                mono = true,
                modifier = Modifier.testTag("repeater_count_input"),
            )
            Spacer(Modifier.height(8.dp))
            Slider(
                value = repeatCount.toFloat(),
                onValueChange = { v ->
                    val rounded = v.roundToInt().coerceIn(
                        TextToolsLogic.MIN_REPEAT_COUNT,
                        TextToolsLogic.MAX_REPEAT_COUNT,
                    )
                    repeatCount = rounded
                    countText = rounded.toString()
                },
                valueRange = TextToolsLogic.MIN_REPEAT_COUNT.toFloat()..TextToolsLogic.MAX_REPEAT_COUNT.toFloat(),
                colors = SliderDefaults.colors(
                    thumbColor = c.accent,
                    activeTrackColor = c.accent,
                    inactiveTrackColor = c.surface2,
                ),
                modifier = Modifier.testTag("repeater_count_slider"),
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.horizontalScroll(rememberScrollState()),
            ) {
                listOf(5, 10, 25, 50, 100).forEach { preset ->
                    AeroChip(
                        label = "${preset}×",
                        selected = repeatCount == preset,
                        onClick = {
                            repeatCount = preset
                            countText = preset.toString()
                        },
                    )
                }
            }
        }

        // Separation Settings Card
        AeroCard(contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)) {
            ToggleSwitchRow(
                label = "Separate with New Line",
                checked = separateNewLine,
                onCheckedChange = { separateNewLine = it },
                description = if (separateNewLine) "Each copy starts on a new line" else "All in same line",
                modifier = Modifier.testTag("repeater_newline_toggle"),
            )
        }

        // Action Buttons
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            AeroButton(
                text = "Copy",
                icon = Icons.Outlined.ContentCopy,
                variant = AeroButtonVariant.ACCENT,
                enabled = result.text.isNotEmpty(),
                onClick = { vm.copyText(result.text, "Repeated text copied") },
                modifier = Modifier
                    .weight(1f)
                    .testTag("repeater_copy_button"),
            )
            AeroButton(
                text = "Clear",
                icon = Icons.Outlined.DeleteOutline,
                variant = AeroButtonVariant.SECONDARY,
                enabled = input.isNotEmpty() || repeatCount != 10,
                onClick = {
                    input = ""
                    repeatCount = 10
                    countText = "10"
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("repeater_clear_button"),
            )
        }

        // Output Preview Card
        AeroCard(contentPadding = PaddingValues(16.dp)) {
            AeroSectionHeader(
                title = "Output Preview",
                count = if (input.isEmpty()) "0×" else "${result.actualCount}×",
            )
            if (result.wasTruncated) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Output capped at ${TextToolsLogic.MAX_REPEAT_OUTPUT_CHARS} characters (${result.actualCount} of ${result.requestedCount} copies) to protect device memory.",
                    color = c.warn,
                    fontFamily = AeroSans,
                    fontSize = 11.5.sp,
                )
            }
            Spacer(Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 110.dp, max = 320.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.surface2)
                    .verticalScroll(rememberScrollState())
                    .padding(12.dp),
            ) {
                if (result.text.isEmpty()) {
                    Text(
                        text = "Enter text above to see the repeated output here.",
                        color = c.muted,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                    )
                } else {
                    val previewCap = 6_000
                    val previewText = if (result.text.length > previewCap) {
                        result.text.take(previewCap) + "\n… (preview shortened — Copy gets full output)"
                    } else {
                        result.text
                    }
                    Text(
                        text = previewText,
                        color = c.ink,
                        fontFamily = AeroMono,
                        fontSize = 13.sp,
                        lineHeight = 19.sp,
                    )
                }
            }
            if (result.text.isNotEmpty()) {
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(thickness = 1.dp, color = c.divider)
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Total repetitions: ${result.actualCount} · ${result.text.length} chars",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 11.sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        }
    }
}
