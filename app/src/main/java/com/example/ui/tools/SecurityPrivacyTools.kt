package com.example.ui.tools

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.ToolRegistry
import com.example.data.logic.SecureRngLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme

@Composable
fun RandomNumberGeneratorTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("random_number_generator")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    val c = AeroTheme.colors

    var modeIndex by remember { mutableIntStateOf(0) } // 0=Integer, 1=Hex
    var minText by remember { mutableStateOf("1") }
    var maxText by remember { mutableStateOf("100") }
    var hexBytesText by remember { mutableStateOf("16") }
    var uppercaseHex by remember { mutableStateOf(false) }
    var output by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    fun generate() {
        errorMsg = null
        if (modeIndex == 0) {
            val minVal = minText.trim().toBigIntegerOrNull()
            val maxVal = maxText.trim().toBigIntegerOrNull()
            if (minVal == null || maxVal == null) {
                errorMsg = "Enter valid integer bounds."
                return
            }
            SecureRngLogic.randomIntegerInRange(minVal, maxVal)
                .onSuccess {
                    output = it.toString()
                    vm.haptic(10L)
                }
                .onFailure { errorMsg = it.message }
        } else {
            val count = hexBytesText.trim().toIntOrNull()
            if (count == null) {
                errorMsg = "Enter a byte count between 1 and 512."
                return
            }
            SecureRngLogic.randomHexBytes(count, uppercaseHex)
                .onSuccess {
                    output = it
                    vm.haptic(10L)
                }
                .onFailure { errorMsg = it.message }
        }
    }

    StandardToolScreen(horizontalPadding = 16.dp, verticalPadding = 16.dp, sectionSpacing = 14.dp) {
        StandardToolHeader(
            title = tool.name,
            subtitle = tool.shortSubtitle,
            onBack = { vm.goBack() },
            toolId = tool.id,
            isFavorite = tool.id in favs,
        )

        AeroCard {
            SegmentedOptionBar(
                options = listOf("Integer", "Hex Bytes"),
                selectedIndex = modeIndex,
                onSelect = {
                    modeIndex = it
                    errorMsg = null
                },
            )
            Spacer(Modifier.height(12.dp))
            if (modeIndex == 0) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    AeroTextField(minText, { minText = it }, label = "Min", mono = true, modifier = Modifier.weight(1f))
                    AeroTextField(maxText, { maxText = it }, label = "Max", mono = true, modifier = Modifier.weight(1f))
                }
            } else {
                AeroTextField(hexBytesText, { hexBytesText = it }, label = "Byte Length (1–512)", mono = true)
                Spacer(Modifier.height(6.dp))
                ToggleSwitchRow("Uppercase Hex", uppercaseHex, { uppercaseHex = it })
            }
            Spacer(Modifier.height(12.dp))
            AeroButton(
                text = "Generate Secure Value",
                icon = Icons.Outlined.Casino,
                variant = AeroButtonVariant.ACCENT,
                onClick = { generate() },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rng_generate_button"),
            )
        }

        if (errorMsg != null) {
            AeroCard { Text(errorMsg!!, color = c.accent, fontFamily = AeroSans, fontSize = 13.sp) }
        }

        if (output.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader(
                    title = "CSPRNG Output",
                    trailing = { CopyButton(text = output, label = "Copy", onCopy = { vm.copyText(it, "Random value copied") }) },
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = output,
                    color = c.ink,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = if (output.length > 24) 13.sp else 24.sp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(c.surface2)
                        .padding(14.dp),
                )
            }
        }
    }
}
