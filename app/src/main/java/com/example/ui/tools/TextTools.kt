package com.example.ui.tools

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.data.logic.TextToolsLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroTheme

@Composable
fun WordCounterTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("word_counter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    var text by remember { mutableStateOf("") }
    val stats = remember(text) { TextToolsLogic.analyzeText(text) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile("Words", "${stats.words}", Modifier.weight(1f))
                StatTile("Chars", "${stats.characters}", Modifier.weight(1f))
                StatTile("No Space", "${stats.charsNoSpaces}", Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                StatTile("Sentences", "${stats.sentences}", Modifier.weight(1f))
                StatTile("Lines", "${stats.lines}", Modifier.weight(1f))
                StatTile("Read Time", stats.readTimeLabel, Modifier.weight(1f))
            }
        }

        AeroCard {
            AeroTextField(value = text, onValueChange = { text = it }, label = "Text Input", placeholder = "Paste or type text to analyze…", singleLine = false, minLines = 7)
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyButton(text = text, onCopy = { vm.copyText(it) }, label = "Copy Text")
                AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = { text = "" })
            }
        }
    }
}

@Composable
fun CaseConverterTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("case_converter")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var mode by remember { mutableStateOf("Title Case") }
    val output = remember(input, mode) { TextToolsLogic.convertCase(input, mode) }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.horizontalScroll(rememberScrollState())) {
            TextToolsLogic.CASE_MODES.forEach { m -> AeroChip(m, mode == m, { mode = m }) }
        }

        AeroCard {
            AeroTextField(value = input, onValueChange = { input = it }, label = "Input", singleLine = false, minLines = 4)
        }

        AeroCard {
            AeroSectionHeader("Output ($mode)")
            Spacer(Modifier.height(8.dp))
            Text(output.ifEmpty { "—" }, color = AeroTheme.colors.ink, fontFamily = AeroMono, fontSize = 13.5.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyButton(text = output, onCopy = { vm.copyText(it) })
                AeroButton("Use as Input", variant = AeroButtonVariant.SECONDARY, compact = true, onClick = { input = output })
            }
        }
    }
}

@Composable
fun TextCleanerTool(vm: AeroViewModel) {
    val tool = remember { ToolRegistry.toolById("text_cleaner")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()
    var input by remember { mutableStateOf("") }
    var trimSpaces by remember { mutableStateOf(true) }
    var removeBlank by remember { mutableStateOf(true) }
    var dedup by remember { mutableStateOf(false) }
    var sort by remember { mutableStateOf(false) }

    val output = remember(input, trimSpaces, removeBlank, dedup, sort) {
        TextToolsLogic.cleanText(input, trimSpaces, removeBlank, dedup, sort)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, tool.shortSubtitle, { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            ToggleSwitchRow("Trim extra whitespace", trimSpaces, { trimSpaces = it })
            HorizontalDivider(color = AeroTheme.colors.divider)
            ToggleSwitchRow("Remove blank lines", removeBlank, { removeBlank = it })
            HorizontalDivider(color = AeroTheme.colors.divider)
            ToggleSwitchRow("Deduplicate lines", dedup, { dedup = it })
            HorizontalDivider(color = AeroTheme.colors.divider)
            ToggleSwitchRow("Sort lines A–Z", sort, { sort = it })
        }

        AeroCard {
            AeroTextField(value = input, onValueChange = { input = it }, label = "Raw Text", placeholder = "Paste or type text", singleLine = false, minLines = 5, mono = true)
            if (input.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = { input = "" })
            }
        }

        if (output.isNotEmpty()) {
            AeroCard {
                AeroSectionHeader("Cleaned Output", count = "${output.lines().size} lines")
                Spacer(Modifier.height(8.dp))
                Text(output, color = AeroTheme.colors.ink, fontFamily = AeroMono, fontSize = 13.sp)
                Spacer(Modifier.height(12.dp))
                CopyButton(text = output, onCopy = { vm.copyText(it) })
            }
        }
    }
}
