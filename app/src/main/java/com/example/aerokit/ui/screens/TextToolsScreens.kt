package com.example.aerokit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.aerokit.data.NoteItem
import com.example.aerokit.data.WidgetDataRepository
import com.example.aerokit.ui.icons.AeroTool
import com.example.aerokit.ui.theme.LiquidGlassCard
import com.example.aerokit.ui.theme.LiquidGlassChip
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.ceil

@Composable
fun WordCounterScreen(onBackClick: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }

    val stats = remember(input) {
        val trimmed = input.trim()
        val words = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("\\s+")).size
        val chars = input.length
        val charsNoSpace = input.count { !it.isWhitespace() }
        val lines = if (input.isEmpty()) 0 else input.lines().size
        val sentences = if (trimmed.isEmpty()) 0 else trimmed.split(Regex("[.!?]+")).count { it.isNotBlank() }
        val readSeconds = if (words == 0) 0 else ceil(words / 3.3).toInt()
        listOf(
            "Words" to words.toString(),
            "Characters" to chars.toString(),
            "No Spaces" to charsNoSpace.toString(),
            "Sentences" to sentences.toString(),
            "Lines" to lines.toString(),
            "Read Time" to if (readSeconds < 60) "${readSeconds}s" else "${readSeconds / 60}m ${readSeconds % 60}s"
        )
    }

    ToolScreenScaffold(
        title = "Word Counter",
        subtitle = "Words, characters, lines & reading time",
        tool = AeroTool.TEXT_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Enter or paste text") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 180.dp),
                shape = RoundedCornerShape(18.dp)
            )
        }
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                if (input.isNotEmpty()) {
                    TextButton(onClick = { input = "" }) {
                        Text("Clear text")
                    }
                }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                for (chunk in stats.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        for ((label, value) in chunk) {
                            LiquidGlassCard(
                                modifier = Modifier.weight(1f),
                                cornerRadius = 18.dp,
                                contentPadding = PaddingValues(16.dp)
                            ) {
                                Column {
                                    Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CaseConverterScreen(onBackClick: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("aero kit utility suite") }
    var selectedMode by rememberSaveable { mutableStateOf("Title Case") }

    val modes = remember {
        listOf("UPPERCASE", "lowercase", "Title Case", "Sentence case", "camelCase", "snake_case", "kebab-case")
    }

    val converted = remember(input, selectedMode) {
        convertCaseText(input, selectedMode)
    }

    ToolScreenScaffold(
        title = "Case Converter",
        subtitle = "Transform text letter casing",
        tool = AeroTool.TEXT_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Source text") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp),
                shape = RoundedCornerShape(18.dp)
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                for (chunk in modes.chunked(2)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (mode in chunk) {
                            LiquidGlassChip(
                                label = mode,
                                selected = selectedMode == mode,
                                onClick = { selectedMode = mode },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (chunk.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item {
            CopyableOutputCard(
                label = selectedMode,
                output = converted
            )
        }
    }
}

internal fun convertCaseText(text: String, mode: String): String {
    val words = text.trim().split(Regex("[\\s_-]+")).filter { it.isNotEmpty() }
    return when (mode) {
        "UPPERCASE" -> text.uppercase(Locale.getDefault())
        "lowercase" -> text.lowercase(Locale.getDefault())
        "Title Case" -> words.joinToString(" ") { w ->
            w.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
        }
        "Sentence case" -> text.lowercase(Locale.getDefault()).replaceFirstChar { it.titlecase(Locale.getDefault()) }
        "camelCase" -> words.mapIndexed { idx, w ->
            val lower = w.lowercase(Locale.getDefault())
            if (idx == 0) lower else lower.replaceFirstChar { it.titlecase(Locale.getDefault()) }
        }.joinToString("")
        "snake_case" -> words.joinToString("_") { it.lowercase(Locale.getDefault()) }
        "kebab-case" -> words.joinToString("-") { it.lowercase(Locale.getDefault()) }
        else -> text
    }
}

@Composable
fun TextCleanerScreen(onBackClick: () -> Unit) {
    var input by rememberSaveable { mutableStateOf("") }
    var trimSpaces by rememberSaveable { mutableStateOf(true) }
    var removeBlankLines by rememberSaveable { mutableStateOf(true) }
    var deduplicateLines by rememberSaveable { mutableStateOf(false) }
    var sortLines by rememberSaveable { mutableStateOf(false) }

    val cleaned = remember(input, trimSpaces, removeBlankLines, deduplicateLines, sortLines) {
        var lines = input.lines()
        if (trimSpaces) {
            lines = lines.map { it.trim().replace(Regex("\\s+"), " ") }
        }
        if (removeBlankLines) {
            lines = lines.filter { it.isNotBlank() }
        }
        if (deduplicateLines) {
            lines = lines.distinct()
        }
        if (sortLines) {
            lines = lines.sortedWith(String.CASE_INSENSITIVE_ORDER)
        }
        lines.joinToString("\n")
    }

    ToolScreenScaffold(
        title = "Text Cleaner",
        subtitle = "Trim spaces, deduplicate & sort",
        tool = AeroTool.TEXT_TOOLS,
        onBackClick = onBackClick
    ) {
        item {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Paste messy text") },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 140.dp),
                shape = RoundedCornerShape(18.dp)
            )
        }
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(14.dp)
            ) {
                Column {
                    CleanToggleRow("Collapse extra spaces & trim", trimSpaces) { trimSpaces = it }
                    CleanToggleRow("Remove blank lines", removeBlankLines) { removeBlankLines = it }
                    CleanToggleRow("Remove duplicate lines", deduplicateLines) { deduplicateLines = it }
                    CleanToggleRow("Sort lines A–Z", sortLines) { sortLines = it }
                }
            }
        }
        item {
            CopyableOutputCard(
                label = "Cleaned Output",
                output = cleaned
            )
        }
    }
}

@Composable
private fun CleanToggleRow(label: String, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, style = MaterialTheme.typography.bodyMedium)
        Switch(checked = checked, onCheckedChange = onToggle)
    }
}

@Composable
fun QuickNotesScreen(onBackClick: () -> Unit) {
    val context = LocalContext.current
    var notes by remember { mutableStateOf(WidgetDataRepository.getNotes(context)) }
    var titleInput by rememberSaveable { mutableStateOf("") }
    var contentInput by rememberSaveable { mutableStateOf("") }

    ToolScreenScaffold(
        title = "Quick Notes",
        subtitle = "Synced with Home Screen Notes widget",
        tool = AeroTool.NOTES,
        onBackClick = onBackClick
    ) {
        item {
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 22.dp,
                elevated = true,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = titleInput,
                        onValueChange = { titleInput = it },
                        label = { Text("Note title") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = contentInput,
                        onValueChange = { contentInput = it },
                        label = { Text("Write a note...") },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp),
                        shape = RoundedCornerShape(14.dp)
                    )
                    Button(
                        onClick = {
                            if (titleInput.isNotBlank() || contentInput.isNotBlank()) {
                                val resolvedTitle = titleInput.ifBlank { "Quick Note" }
                                WidgetDataRepository.addNote(context, resolvedTitle, contentInput.ifBlank { resolvedTitle })
                                notes = WidgetDataRepository.getNotes(context)
                                titleInput = ""
                                contentInput = ""
                            }
                        },
                        enabled = titleInput.isNotBlank() || contentInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text("Save Note")
                    }
                }
            }
        }

        items(notes, key = { it.id }) { note: NoteItem ->
            val formattedDate = remember(note.updatedAt) {
                SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()).format(Date(note.updatedAt))
            }
            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 20.dp,
                contentPadding = PaddingValues(16.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = note.title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                val updated = notes.filterNot { it.id == note.id }
                                WidgetDataRepository.saveNotes(context, updated)
                                notes = updated
                            }
                        ) {
                            Text("Delete", color = MaterialTheme.colorScheme.error)
                        }
                    }
                    Text(
                        text = note.content,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = formattedDate,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
