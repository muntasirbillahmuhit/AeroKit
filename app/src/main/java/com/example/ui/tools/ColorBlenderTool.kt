package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToastTone
import com.example.data.ToolRegistry
import com.example.data.logic.ColorBlenderLogic
import com.example.data.logic.RgbColor
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorBlenderTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("color_blender")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var hexInput by remember { mutableStateOf("#FF0000") }
    var rInput by remember { mutableStateOf("255") }
    var gInput by remember { mutableStateOf("0") }
    var bInput by remember { mutableStateOf("0") }
    val colorsToBlend = remember { mutableStateListOf<RgbColor>() }
    var blendedResult by remember { mutableStateOf<RgbColor?>(null) }

    val hexPreview = remember(hexInput) { ColorBlenderLogic.parseHex(hexInput) }
    val rgbPreview = remember(rInput, gInput, bInput) { ColorBlenderLogic.parseRgbInputs(rInput, gInput, bInput) }

    StandardToolScreen {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
            onToggleFavorite = { vm.toggleFavorite(tool.id) },
            bottomSpacing = 2.dp,
        )

        AeroCard {
            AeroSectionHeader("Quick Add")
            Spacer(Modifier.height(10.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
            ) {
                ColorBlenderLogic.QUICK_ADD_SWATCHES.forEachIndexed { idx, swatch ->
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .pressScale(interaction, pressedScale = 0.88f)
                            .minimumInteractiveComponentSize()
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                interactionSource = interaction,
                                indication = ripple(bounded = false, radius = 24.dp),
                                onClick = {
                                    colorsToBlend.add(swatch)
                                    vm.haptic(8L)
                                },
                            )
                            .testTag("blender_quick_swatch_$idx"),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(swatch.toArgbInt()))
                                .border(1.5.dp, c.divider, CircleShape),
                        )
                    }
                }
            }
        }

        AeroCard {
            AeroSectionHeader("Add by HEX")
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(hexPreview?.let { Color(it.toArgbInt()) } ?: c.surface2)
                        .border(1.dp, c.divider, RoundedCornerShape(10.dp)),
                )
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { hexInput = it.take(7) },
                    singleLine = true,
                    placeholder = { Text("#FF0000", color = c.muted, fontFamily = AeroMono) },
                    textStyle = TextStyle(color = c.ink, fontFamily = AeroMono, fontSize = 14.sp),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = c.accent,
                        unfocusedBorderColor = c.divider,
                        focusedContainerColor = c.bg,
                        unfocusedContainerColor = c.bg,
                        cursorColor = c.accent,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("blender_hex_input"),
                )
                AddSquareButton(
                    contentDescription = "Add HEX color",
                    onClick = {
                        val parsed = ColorBlenderLogic.parseHex(hexInput)
                        if (parsed != null) {
                            colorsToBlend.add(parsed)
                            hexInput = parsed.toHex()
                            vm.haptic(10L)
                        } else {
                            vm.showToast("Enter a valid HEX color like #FF0000", ToastTone.ERROR)
                        }
                    },
                    modifier = Modifier.testTag("blender_add_hex_button"),
                )
            }
        }

        AeroCard {
            AeroSectionHeader("Add by RGB")
            Spacer(Modifier.height(10.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                RgbMiniField("R", rInput, { rInput = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f).testTag("blender_r_input"))
                RgbMiniField("G", gInput, { gInput = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f).testTag("blender_g_input"))
                RgbMiniField("B", bInput, { bInput = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f).testTag("blender_b_input"))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(rgbPreview?.let { Color(it.toArgbInt()) } ?: c.surface2)
                        .border(1.dp, c.divider, RoundedCornerShape(8.dp)),
                )
                AddSquareButton(
                    contentDescription = "Add RGB color",
                    onClick = {
                        val parsed = ColorBlenderLogic.parseRgbInputs(rInput, gInput, bInput)
                        if (parsed != null) {
                            colorsToBlend.add(parsed)
                            vm.haptic(10L)
                        } else {
                            vm.showToast("RGB values must be between 0 and 255", ToastTone.ERROR)
                        }
                    },
                    modifier = Modifier.testTag("blender_add_rgb_button"),
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            AeroSectionHeader(
                title = "Colors to Blend",
                count = "(${colorsToBlend.size})",
                highlightCount = colorsToBlend.isNotEmpty(),
                trailing = if (colorsToBlend.isNotEmpty()) {
                    {
                        AeroButton(
                            text = "Clear All",
                            variant = AeroButtonVariant.GHOST,
                            compact = true,
                            onClick = {
                                colorsToBlend.clear()
                                blendedResult = null
                            },
                            modifier = Modifier.testTag("blender_clear_all"),
                        )
                    }
                } else null,
            )

            if (colorsToBlend.isEmpty()) {
                AeroEmptyState(
                    icon = Icons.Outlined.Palette,
                    title = "Add colors to blend",
                    message = "Tap a quick swatch or add colors by HEX or RGB above.",
                    modifier = Modifier.testTag("blender_empty_state"),
                )
            } else {
                AeroCard(contentPadding = PaddingValues(12.dp)) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        colorsToBlend.forEachIndexed { idx, color ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(c.bg)
                                    .border(1.dp, c.divider, RoundedCornerShape(10.dp))
                                    .padding(start = 10.dp, end = 2.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clip(CircleShape)
                                        .background(Color(color.toArgbInt()))
                                        .border(1.dp, c.divider, CircleShape),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = color.toHex(),
                                    color = c.ink,
                                    fontFamily = AeroMono,
                                    fontSize = 12.sp,
                                )
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
                                        .clickable {
                                            if (idx in colorsToBlend.indices) {
                                                colorsToBlend.removeAt(idx)
                                            }
                                        }
                                        .testTag("blender_remove_color_$idx"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Close,
                                        contentDescription = "Remove ${color.toHex()}",
                                        tint = c.muted,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        AeroButton(
            text = "Blend Colors",
            icon = Icons.Outlined.Palette,
            variant = AeroButtonVariant.ACCENT,
            onClick = {
                val result = ColorBlenderLogic.blendColors(colorsToBlend)
                if (result != null) {
                    blendedResult = result
                    vm.haptic(14L)
                } else {
                    vm.showToast("Add at least one color to blend", ToastTone.ERROR)
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("blender_blend_button"),
        )

        blendedResult?.let { blended ->
            AeroCard(modifier = Modifier.testTag("blender_result_card")) {
                AeroSectionHeader("Blended Output")
                Spacer(Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(blended.toArgbInt()))
                        .border(1.dp, c.divider, RoundedCornerShape(14.dp)),
                )
                if (colorsToBlend.size >= 2) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(Brush.horizontalGradient(colorsToBlend.map { Color(it.toArgbInt()) }))
                            .border(1.dp, c.divider, RoundedCornerShape(7.dp)),
                    )
                }
                Spacer(Modifier.height(12.dp))
                Text(
                    text = blended.toHex(),
                    color = c.ink,
                    fontFamily = AeroDot,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${blended.toRgbString()}  ·  ${blended.toHslString()}",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 12.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CopyButton(
                        text = blended.toHex(),
                        onCopy = { vm.copyText(it, "HEX copied") },
                        label = "Copy HEX",
                        modifier = Modifier.testTag("blender_copy_hex"),
                    )
                    CopyButton(
                        text = blended.toRgbString(),
                        onCopy = { vm.copyText(it, "RGB copied") },
                        label = "Copy RGB",
                        modifier = Modifier.testTag("blender_copy_rgb"),
                    )
                }
            }
        }
    }
}

@Composable
private fun AddSquareButton(
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    val interaction = remember { MutableInteractionSource() }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .pressScale(interaction, pressedScale = 0.92f)
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(c.ink)
            .clickable(
                interactionSource = interaction,
                indication = ripple(),
                onClick = onClick,
            ),
    ) {
        Icon(
            imageVector = Icons.Outlined.Add,
            contentDescription = contentDescription,
            tint = c.bg,
            modifier = Modifier.size(20.dp),
        )
    }
}

@Composable
private fun RgbMiniField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = AeroTheme.colors
    Column(modifier = modifier) {
        Text(
            text = label,
            color = c.muted,
            fontFamily = AeroMono,
            fontSize = 10.5.sp,
            letterSpacing = 0.8.sp,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            textStyle = TextStyle(color = c.ink, fontFamily = AeroMono, fontSize = 13.5.sp),
            shape = RoundedCornerShape(10.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = c.accent,
                unfocusedBorderColor = c.divider,
                focusedContainerColor = c.bg,
                unfocusedContainerColor = c.bg,
                cursorColor = c.accent,
            ),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
