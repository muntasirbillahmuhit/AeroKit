package com.example.ui.tools

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.*
import com.example.data.logic.TextToolsLogic
import com.example.state.AeroViewModel
import com.example.ui.components.*
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import java.util.UUID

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
    var input by remember { mutableStateOf("hello world from AeroKit utility toolbox") }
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
            AeroTextField(value = input, onValueChange = { input = it }, label = "Raw Text", placeholder = "Paste messy text here…", singleLine = false, minLines = 5, mono = true)
        }

        AeroCard {
            AeroSectionHeader("Cleaned Output", count = "${if (output.isEmpty()) 0 else output.lines().size} lines")
            Spacer(Modifier.height(8.dp))
            Text(output.ifEmpty { "Cleaned result appears here." }, color = if (output.isEmpty()) AeroTheme.colors.muted else AeroTheme.colors.ink, fontFamily = AeroMono, fontSize = 13.sp)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                CopyButton(text = output, onCopy = { vm.copyText(it) })
                AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = { input = "" })
            }
        }
    }
}

@Composable
fun QuickNotesTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    val tool = remember { ToolRegistry.toolById("quick_notes")!! }
    val favs by vm.favoriteIds.collectAsStateWithLifecycle()

    var notes by remember { mutableStateOf(vm.storage.loadNotes()) }
    var editingId by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var content by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        AeroSession.consumeHandoff("quick_notes")?.let { h ->
            editingId = null
            title = h.titleHint ?: "Scanned Note"
            content = h.text
        }
    }

    fun persist(next: List<NoteItem>) {
        notes = next
        vm.storage.saveNotes(next)
    }

    fun saveNote() {
        if (title.isBlank() && content.isBlank()) {
            vm.showToast("Enter a title or note content", ToastTone.ERROR)
            return
        }
        val now = System.currentTimeMillis()
        val id = editingId ?: UUID.randomUUID().toString()
        val item = NoteItem(id, title.trim().ifEmpty { "Untitled Note" }, content, now)
        persist(listOf(item) + notes.filterNot { it.id == id })
        editingId = null
        title = ""
        content = ""
        vm.haptic(10L)
        vm.showToast("Note saved locally", ToastTone.OK)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        ToolScreenHeader(tool.name, "${notes.size} saved", { vm.goBack() }, toolId = tool.id, isFavorite = tool.id in favs, onToggleFavorite = { vm.toggleFavorite(tool.id) })

        AeroCard {
            AeroSectionHeader(if (editingId != null) "Edit Note" else "New Note")
            Spacer(Modifier.height(10.dp))
            AeroTextField(value = title, onValueChange = { title = it }, label = "Title", placeholder = "Note title")
            Spacer(Modifier.height(10.dp))
            AeroTextField(value = content, onValueChange = { content = it }, label = "Content", placeholder = "Write something…", singleLine = false, minLines = 4)
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AeroButton(if (editingId != null) "Update Note" else "Save Note", icon = Icons.Outlined.Save, variant = AeroButtonVariant.ACCENT, onClick = { saveNote() })
                if (editingId != null || title.isNotEmpty() || content.isNotEmpty()) {
                    AeroButton("Clear", variant = AeroButtonVariant.GHOST, compact = true, onClick = {
                        editingId = null; title = ""; content = ""
                    })
                }
            }
        }

        if (notes.isEmpty()) {
            AeroEmptyState(
                icon = Icons.AutoMirrored.Outlined.StickyNote2,
                title = "No saved notes",
                message = "Notes stay private and local on your device.",
            )
        } else {
            AeroSectionHeader("Saved Notes", count = "${notes.size}")
            AeroCard(contentPadding = PaddingValues(0.dp)) {
                notes.forEachIndexed { idx, note ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                editingId = note.id
                                title = note.title
                                content = note.content
                            }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(note.title, color = c.ink, fontFamily = AeroSans, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(note.content.ifBlank { "Empty note" }, color = c.muted, fontFamily = AeroSans, fontSize = 12.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            Text(formatMinimalTimestamp(note.updatedAt), color = c.muted, fontFamily = AeroMono, fontSize = 10.sp)
                        }
                        IconButton(onClick = { vm.copyText("${note.title}\n${note.content}") }) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy note", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                        IconButton(onClick = {
                            persist(notes.filterNot { it.id == note.id })
                            if (editingId == note.id) { editingId = null; title = ""; content = "" }
                        }) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = c.accent, modifier = Modifier.size(18.dp))
                        }
                    }
                    if (idx < notes.lastIndex) HorizontalDivider(color = c.divider)
                }
            }
        }
    }
}
