package com.example.ui.tools

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items as staggeredItems
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.Notes
import androidx.compose.material.icons.automirrored.outlined.StickyNote2
import androidx.compose.material.icons.automirrored.outlined.ViewList
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.state.AeroViewModel
import com.example.ui.components.AeroEmptyState
import com.example.ui.theme.AeroDot
import com.example.ui.theme.AeroMono
import com.example.ui.theme.AeroSans
import com.example.ui.theme.AeroTheme
import kotlinx.coroutines.delay
import java.util.UUID

private data class NotePaletteColor(
    val key: String?,
    val label: String,
    val lightHex: Long,
    val darkHex: Long,
)

private val NOTE_PALETTE = listOf(
    NotePaletteColor(null, "Default", 0L, 0L),
    NotePaletteColor("#F28B82", "Coral", 0xFFFCE8E6, 0xFF3E2424),
    NotePaletteColor("#FBBC04", "Amber", 0xFFFEF3CD, 0xFF3D3218),
    NotePaletteColor("#CCFF90", "Sage", 0xFFEAF6DC, 0xFF233622),
    NotePaletteColor("#A7FFEB", "Teal", 0xFFDDF5F0, 0xFF1A3533),
    NotePaletteColor("#AECBFA", "Sky", 0xFFE2ECFC, 0xFF1F2D42),
    NotePaletteColor("#D7AEFB", "Lavender", 0xFFF0E6FA, 0xFF2F2340),
)

private fun resolveNoteBackground(colorHex: String?, isDark: Boolean, fallback: Color): Color {
    if (colorHex.isNullOrBlank()) return fallback
    val match = NOTE_PALETTE.firstOrNull { it.key.equals(colorHex, ignoreCase = true) } ?: return fallback
    val raw = if (isDark) match.darkHex else match.lightHex
    return if (raw == 0L) fallback else Color(raw)
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun QuickNotesTool(vm: AeroViewModel) {
    val c = AeroTheme.colors
    var notes by remember { mutableStateOf(vm.storage.loadNotes()) }
    var searchQuery by remember { mutableStateOf("") }
    var isGridView by remember { mutableStateOf(true) }
    var showArchive by remember { mutableStateOf(false) }

    var editingNote by remember { mutableStateOf<NoteItem?>(null) }
    var recentlyDeleted by remember { mutableStateOf<NoteItem?>(null) }

    fun persist(next: List<NoteItem>) {
        notes = next
        vm.storage.saveNotes(next)
    }

    fun upsertNote(item: NoteItem) {
        val isEmpty = item.title.isBlank() &&
            item.content.isBlank() &&
            item.checklistItems.all { it.text.isBlank() }
        if (isEmpty) {
            if (notes.any { it.id == item.id }) {
                persist(notes.filterNot { it.id == item.id })
            }
            return
        }
        val cleaned = item.copy(
            checklistItems = if (item.isChecklist) item.checklistItems.filter { it.text.isNotBlank() || !it.isChecked } else item.checklistItems,
            updatedAt = System.currentTimeMillis(),
        )
        val remaining = notes.filterNot { it.id == cleaned.id }
        persist(listOf(cleaned) + remaining)
    }

    fun deleteNote(note: NoteItem) {
        recentlyDeleted = note
        persist(notes.filterNot { it.id == note.id })
        if (editingNote?.id == note.id) {
            editingNote = null
        }
    }

    fun undoDelete() {
        val deleted = recentlyDeleted ?: return
        recentlyDeleted = null
        persist(listOf(deleted) + notes.filterNot { it.id == deleted.id })
    }

    fun startNewNote(checklist: Boolean) {
        editingNote = NoteItem(
            id = UUID.randomUUID().toString(),
            title = "",
            content = "",
            updatedAt = System.currentTimeMillis(),
            isChecklist = checklist,
            checklistItems = if (checklist) listOf(NoteChecklistItem(UUID.randomUUID().toString(), "")) else emptyList(),
        )
    }

    LaunchedEffect(Unit) {
        AeroSession.consumeHandoff("quick_notes")?.let { h ->
            val handoffNote = NoteItem(
                id = UUID.randomUUID().toString(),
                title = h.titleHint.orEmpty(),
                content = h.text,
                updatedAt = System.currentTimeMillis(),
            )
            upsertNote(handoffNote)
            editingNote = handoffNote
        }
    }

    LaunchedEffect(recentlyDeleted) {
        if (recentlyDeleted != null) {
            delay(4500L)
            recentlyDeleted = null
        }
    }

    val activeEditor = editingNote
    if (activeEditor != null) {
        NoteEditorScreen(
            initial = activeEditor,
            onSave = { updated -> upsertNote(updated) },
            onClose = { finalNote ->
                upsertNote(finalNote)
                editingNote = null
            },
            onDelete = { deleteNote(it) },
            onCopy = { vm.copyText(it) },
        )
        return
    }

    BackHandler(enabled = showArchive) {
        showArchive = false
    }

    val visibleNotes = remember(notes, searchQuery, showArchive) {
        val q = searchQuery.trim().lowercase()
        notes
            .filter { it.isArchived == showArchive }
            .filter { n ->
                q.isEmpty() ||
                    n.title.lowercase().contains(q) ||
                    n.content.lowercase().contains(q) ||
                    n.checklistItems.any { it.text.lowercase().contains(q) }
            }
            .sortedByDescending { it.updatedAt }
    }
    val pinnedNotes = remember(visibleNotes) { visibleNotes.filter { it.isPinned } }
    val otherNotes = remember(visibleNotes) { visibleNotes.filterNot { it.isPinned } }

    Box(modifier = Modifier.fillMaxSize().background(c.bg)) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search / Toolbar Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
                    .heightIn(min = 52.dp)
                    .clip(RoundedCornerShape(26.dp))
                    .background(c.surface)
                    .border(1.dp, c.divider, RoundedCornerShape(26.dp))
                    .padding(horizontal = 4.dp),
            ) {
                IconButton(
                    onClick = { if (showArchive) showArchive = false else vm.goBack() },
                    modifier = Modifier.testTag("notes_back_button"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                        contentDescription = if (showArchive) "Back to notes" else "Go back",
                        tint = c.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (searchQuery.isEmpty()) {
                        Text(
                            text = if (showArchive) "Search archived notes" else "Search notes",
                            color = c.muted,
                            fontFamily = AeroSans,
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    BasicTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        singleLine = true,
                        textStyle = TextStyle(color = c.ink, fontFamily = AeroSans, fontSize = 15.sp),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().testTag("notes_search_input"),
                    )
                }
                if (searchQuery.isNotEmpty()) {
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(Icons.Outlined.Close, contentDescription = "Clear search", tint = c.muted, modifier = Modifier.size(18.dp))
                    }
                }
                IconButton(
                    onClick = { showArchive = !showArchive },
                    modifier = Modifier.testTag("notes_archive_toggle"),
                ) {
                    Icon(
                        imageVector = if (showArchive) Icons.Outlined.Inventory2 else Icons.Outlined.Archive,
                        contentDescription = if (showArchive) "Show active notes" else "Show archive",
                        tint = if (showArchive) c.accent else c.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
                IconButton(
                    onClick = { isGridView = !isGridView },
                    modifier = Modifier.testTag("notes_layout_toggle"),
                ) {
                    Icon(
                        imageVector = if (isGridView) Icons.AutoMirrored.Outlined.ViewList else Icons.Outlined.GridView,
                        contentDescription = if (isGridView) "Switch to list view" else "Switch to grid view",
                        tint = c.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            if (showArchive) {
                Text(
                    text = "ARCHIVE",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 11.sp,
                    letterSpacing = 1.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp),
                )
            }

            // Notes Content
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                if (visibleNotes.isEmpty()) {
                    Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                        AeroEmptyState(
                            icon = if (showArchive) Icons.Outlined.Archive else Icons.AutoMirrored.Outlined.StickyNote2,
                            title = when {
                                searchQuery.isNotBlank() -> "No matching notes"
                                showArchive -> "Archive is empty"
                                else -> "No notes yet"
                            },
                            message = when {
                                searchQuery.isNotBlank() -> "Try a different search keyword."
                                showArchive -> "Archived notes will appear here."
                                else -> "Tap Take a note below to capture a thought or checklist."
                            },
                        )
                    }
                } else if (isGridView) {
                    LazyVerticalStaggeredGrid(
                        columns = StaggeredGridCells.Fixed(2),
                        verticalItemSpacing = 10.dp,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(key = "hdr_pinned", span = StaggeredGridItemSpan.FullLine) {
                                Text(
                                    "PINNED",
                                    color = c.muted,
                                    fontFamily = AeroMono,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            staggeredItems(pinnedNotes, key = { it.id }) { note ->
                                NotePreviewCard(
                                    note = note,
                                    onClick = { editingNote = note },
                                    onToggleCheck = { itemId ->
                                        val nextItems = note.checklistItems.map {
                                            if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
                                        }
                                        upsertNote(note.copy(checklistItems = nextItems))
                                    },
                                )
                            }
                            if (otherNotes.isNotEmpty()) {
                                item(key = "hdr_others", span = StaggeredGridItemSpan.FullLine) {
                                    Text(
                                        "OTHERS",
                                        color = c.muted,
                                        fontFamily = AeroMono,
                                        fontSize = 10.5.sp,
                                        letterSpacing = 0.9.sp,
                                        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                                    )
                                }
                            }
                        }
                        staggeredItems(otherNotes, key = { it.id }) { note ->
                            NotePreviewCard(
                                note = note,
                                onClick = { editingNote = note },
                                onToggleCheck = { itemId ->
                                    val nextItems = note.checklistItems.map {
                                        if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
                                    }
                                    upsertNote(note.copy(checklistItems = nextItems))
                                },
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(start = 12.dp, end = 12.dp, top = 6.dp, bottom = 84.dp),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        if (pinnedNotes.isNotEmpty()) {
                            item(key = "hdr_pinned") {
                                Text(
                                    "PINNED",
                                    color = c.muted,
                                    fontFamily = AeroMono,
                                    fontSize = 10.5.sp,
                                    letterSpacing = 0.9.sp,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                )
                            }
                            items(pinnedNotes, key = { it.id }) { note ->
                                NotePreviewCard(
                                    note = note,
                                    onClick = { editingNote = note },
                                    onToggleCheck = { itemId ->
                                        val nextItems = note.checklistItems.map {
                                            if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
                                        }
                                        upsertNote(note.copy(checklistItems = nextItems))
                                    },
                                )
                            }
                            if (otherNotes.isNotEmpty()) {
                                item(key = "hdr_others") {
                                    Text(
                                        "OTHERS",
                                        color = c.muted,
                                        fontFamily = AeroMono,
                                        fontSize = 10.5.sp,
                                        letterSpacing = 0.9.sp,
                                        modifier = Modifier.padding(start = 6.dp, end = 6.dp, top = 8.dp, bottom = 2.dp),
                                    )
                                }
                            }
                        }
                        items(otherNotes, key = { it.id }) { note ->
                            NotePreviewCard(
                                note = note,
                                onClick = { editingNote = note },
                                onToggleCheck = { itemId ->
                                    val nextItems = note.checklistItems.map {
                                        if (it.id == itemId) it.copy(isChecked = !it.isChecked) else it
                                    }
                                    upsertNote(note.copy(checklistItems = nextItems))
                                },
                            )
                        }
                    }
                }
            }
        }

        // Undo Banner
        AnimatedVisibility(
            visible = recentlyDeleted != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 16.dp, vertical = if (!showArchive) 74.dp else 20.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(c.ink)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Text("Note deleted", color = c.bg, fontFamily = AeroSans, fontSize = 13.5.sp)
                Text(
                    text = "UNDO",
                    color = c.accent,
                    fontFamily = AeroMono,
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.5.sp,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clickable { undoDelete() }
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("notes_undo_delete"),
                )
            }
        }

        // Quick "Take a note" bottom bar
        if (!showArchive) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(c.surface)
                    .border(1.dp, c.divider, RoundedCornerShape(topStart = 0.dp, topEnd = 0.dp))
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .heightIn(min = 52.dp),
            ) {
                Text(
                    text = "Take a note",
                    color = c.muted,
                    fontFamily = AeroSans,
                    fontSize = 15.sp,
                    modifier = Modifier
                        .weight(1f)
                        .clickable { startNewNote(checklist = false) }
                        .padding(vertical = 12.dp)
                        .testTag("notes_quick_add"),
                )
                IconButton(
                    onClick = { startNewNote(checklist = true) },
                    modifier = Modifier.testTag("notes_quick_checklist"),
                ) {
                    Icon(Icons.Outlined.CheckBox, contentDescription = "New checklist", tint = c.ink, modifier = Modifier.size(22.dp))
                }
            }
        }
    }
}

@Composable
private fun NotePreviewCard(
    note: NoteItem,
    onClick: () -> Unit,
    onToggleCheck: (String) -> Unit,
) {
    val c = AeroTheme.colors
    val cardBg = resolveNoteBackground(note.colorHex, c.isDark, c.surface)
    val borderColor = if (note.colorHex == null) c.divider else c.ink.copy(alpha = 0.14f)
    Column(
        verticalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(cardBg)
            .border(1.dp, borderColor, RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
            .testTag("note_card_${note.id}"),
    ) {
        if (note.title.isNotBlank() || note.isPinned) {
            Row(verticalAlignment = Alignment.Top, modifier = Modifier.fillMaxWidth()) {
                if (note.title.isNotBlank()) {
                    Text(
                        text = note.title,
                        color = c.ink,
                        fontFamily = AeroSans,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 14.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (note.isPinned) {
                    Icon(
                        imageVector = Icons.Filled.PushPin,
                        contentDescription = "Pinned",
                        tint = c.muted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
        }

        if (note.isChecklist && note.checklistItems.isNotEmpty()) {
            val preview = note.checklistItems.take(6)
            preview.forEach { item ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onToggleCheck(item.id) }
                        .padding(vertical = 2.dp),
                ) {
                    Icon(
                        imageVector = if (item.isChecked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                        contentDescription = if (item.isChecked) "Checked" else "Unchecked",
                        tint = if (item.isChecked) c.muted else c.ink,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = item.text,
                        color = if (item.isChecked) c.muted else c.ink,
                        fontFamily = AeroSans,
                        fontSize = 13.sp,
                        textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (note.checklistItems.size > preview.size) {
                Text(
                    "+${note.checklistItems.size - preview.size} more",
                    color = c.muted,
                    fontFamily = AeroMono,
                    fontSize = 10.5.sp,
                )
            }
        } else if (note.content.isNotBlank()) {
            Text(
                text = note.content,
                color = c.ink.copy(alpha = 0.88f),
                fontFamily = AeroSans,
                fontSize = 13.sp,
                lineHeight = 18.sp,
                maxLines = 8,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun NoteEditorScreen(
    initial: NoteItem,
    onSave: (NoteItem) -> Unit,
    onClose: (NoteItem) -> Unit,
    onDelete: (NoteItem) -> Unit,
    onCopy: (String) -> Unit,
) {
    val c = AeroTheme.colors
    var title by remember(initial.id) { mutableStateOf(initial.title) }
    var content by remember(initial.id) { mutableStateOf(initial.content) }
    var isPinned by remember(initial.id) { mutableStateOf(initial.isPinned) }
    var isArchived by remember(initial.id) { mutableStateOf(initial.isArchived) }
    var colorHex by remember(initial.id) { mutableStateOf(initial.colorHex) }
    var isChecklist by remember(initial.id) { mutableStateOf(initial.isChecklist) }
    var items by remember(initial.id) { mutableStateOf(initial.checklistItems) }
    var showColorBar by remember { mutableStateOf(false) }

    fun currentSnapshot(): NoteItem = initial.copy(
        title = title,
        content = content,
        isPinned = isPinned,
        isArchived = isArchived,
        colorHex = colorHex,
        isChecklist = isChecklist,
        checklistItems = items,
        updatedAt = System.currentTimeMillis(),
    )

    // Autosave on every edit after brief debounce
    LaunchedEffect(title, content, isPinned, isArchived, colorHex, isChecklist, items) {
        delay(350L)
        onSave(currentSnapshot())
    }

    BackHandler {
        onClose(currentSnapshot())
    }

    val bg = resolveNoteBackground(colorHex, c.isDark, c.bg)

    Column(modifier = Modifier.fillMaxSize().background(bg)) {
        // Editor Top Bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 6.dp),
        ) {
            IconButton(onClick = { onClose(currentSnapshot()) }, modifier = Modifier.testTag("editor_back")) {
                Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Save and close", tint = c.ink)
            }
            Spacer(Modifier.weight(1f))
            IconButton(onClick = { isPinned = !isPinned }, modifier = Modifier.testTag("editor_pin")) {
                Icon(
                    imageVector = if (isPinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                    contentDescription = if (isPinned) "Unpin note" else "Pin note",
                    tint = if (isPinned) c.accent else c.ink,
                )
            }
            IconButton(
                onClick = {
                    val nextArchived = !isArchived
                    isArchived = nextArchived
                    onClose(currentSnapshot().copy(isArchived = nextArchived))
                },
                modifier = Modifier.testTag("editor_archive"),
            ) {
                Icon(
                    imageVector = if (isArchived) Icons.Outlined.Unarchive else Icons.Outlined.Archive,
                    contentDescription = if (isArchived) "Unarchive note" else "Archive note",
                    tint = c.ink,
                )
            }
            IconButton(onClick = { onDelete(currentSnapshot()) }, modifier = Modifier.testTag("editor_delete")) {
                Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete note", tint = c.ink)
            }
        }

        // Editable Body
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(modifier = Modifier.fillMaxWidth()) {
                if (title.isEmpty()) {
                    Text("Title", color = c.muted, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 22.sp)
                }
                BasicTextField(
                    value = title,
                    onValueChange = { title = it },
                    textStyle = TextStyle(color = c.ink, fontFamily = AeroDot, fontWeight = FontWeight.Bold, fontSize = 22.sp),
                    cursorBrush = SolidColor(c.accent),
                    modifier = Modifier.fillMaxWidth().testTag("editor_title"),
                )
            }

            if (isChecklist) {
                items.forEachIndexed { idx, item ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        IconButton(
                            onClick = {
                                items = items.toMutableList().also {
                                    it[idx] = item.copy(isChecked = !item.isChecked)
                                }
                            },
                        ) {
                            Icon(
                                imageVector = if (item.isChecked) Icons.Outlined.CheckBox else Icons.Outlined.CheckBoxOutlineBlank,
                                contentDescription = if (item.isChecked) "Uncheck item" else "Check item",
                                tint = if (item.isChecked) c.muted else c.ink,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                        Box(modifier = Modifier.weight(1f)) {
                            if (item.text.isEmpty()) {
                                Text("List item", color = c.muted, fontFamily = AeroSans, fontSize = 15.sp)
                            }
                            BasicTextField(
                                value = item.text,
                                onValueChange = { newText ->
                                    items = items.toMutableList().also {
                                        it[idx] = item.copy(text = newText)
                                    }
                                },
                                textStyle = TextStyle(
                                    color = if (item.isChecked) c.muted else c.ink,
                                    fontFamily = AeroSans,
                                    fontSize = 15.sp,
                                    textDecoration = if (item.isChecked) TextDecoration.LineThrough else TextDecoration.None,
                                ),
                                cursorBrush = SolidColor(c.accent),
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                        IconButton(
                            onClick = { items = items.filterNot { it.id == item.id } },
                        ) {
                            Icon(Icons.Outlined.Close, contentDescription = "Remove item", tint = c.muted, modifier = Modifier.size(18.dp))
                        }
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clickable {
                            items = items + NoteChecklistItem(UUID.randomUUID().toString(), "")
                        }
                        .padding(horizontal = 12.dp),
                ) {
                    Icon(Icons.Outlined.Add, contentDescription = null, tint = c.muted, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(12.dp))
                    Text("List item", color = c.muted, fontFamily = AeroSans, fontSize = 15.sp)
                }
            } else {
                Box(modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp)) {
                    if (content.isEmpty()) {
                        Text("Note", color = c.muted, fontFamily = AeroSans, fontSize = 15.5.sp)
                    }
                    BasicTextField(
                        value = content,
                        onValueChange = { content = it },
                        textStyle = TextStyle(color = c.ink, fontFamily = AeroSans, fontSize = 15.5.sp, lineHeight = 22.sp),
                        cursorBrush = SolidColor(c.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 320.dp).testTag("editor_content"),
                    )
                }
            }
        }

        // Color Palette Strip
        if (showColorBar) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                NOTE_PALETTE.forEach { pal ->
                    val selected = colorHex == pal.key
                    val swatch = resolveNoteBackground(pal.key, c.isDark, c.surface)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(swatch)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) c.accent else c.divider,
                                shape = CircleShape,
                            )
                            .clickable { colorHex = pal.key },
                    ) {
                        if (selected) {
                            Icon(Icons.Outlined.Check, contentDescription = pal.label, tint = c.accent, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }

        // Bottom Editor Toolbar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier
                .fillMaxWidth()
                .background(bg)
                .border(1.dp, c.divider.copy(alpha = 0.6f))
                .padding(horizontal = 8.dp, vertical = 4.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = { showColorBar = !showColorBar },
                    modifier = Modifier.testTag("editor_color_button"),
                ) {
                    Icon(Icons.Outlined.Palette, contentDescription = "Note color", tint = if (showColorBar) c.accent else c.ink, modifier = Modifier.size(20.dp))
                }
                IconButton(
                    onClick = {
                        if (isChecklist) {
                            // Convert checklist back to plain text
                            content = items.filter { it.text.isNotBlank() }.joinToString("\n") { it.text }
                            items = emptyList()
                            isChecklist = false
                        } else {
                            // Convert plain text lines into checklist items
                            val lines = content.lines().map { it.trim() }.filter { it.isNotEmpty() }
                            items = if (lines.isEmpty()) {
                                listOf(NoteChecklistItem(UUID.randomUUID().toString(), ""))
                            } else {
                                lines.map { NoteChecklistItem(UUID.randomUUID().toString(), it) }
                            }
                            content = ""
                            isChecklist = true
                        }
                    },
                    modifier = Modifier.testTag("editor_checklist_toggle"),
                ) {
                    Icon(
                        imageVector = if (isChecklist) Icons.AutoMirrored.Outlined.Notes else Icons.Outlined.CheckBox,
                        contentDescription = if (isChecklist) "Convert to text note" else "Convert to checklist",
                        tint = c.ink,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
            Text(
                text = "Autosaved",
                color = c.muted,
                fontFamily = AeroMono,
                fontSize = 10.5.sp,
            )
            IconButton(
                onClick = {
                    val body = if (isChecklist) {
                        items.filter { it.text.isNotBlank() }.joinToString("\n") {
                            "${if (it.isChecked) "[x]" else "[ ]"} ${it.text}"
                        }
                    } else content
                    val full = listOf(title.trim(), body.trim()).filter { it.isNotEmpty() }.joinToString("\n\n")
                    if (full.isNotEmpty()) onCopy(full)
                },
            ) {
                Icon(Icons.Outlined.ContentCopy, contentDescription = "Copy note", tint = c.ink, modifier = Modifier.size(19.dp))
            }
        }
    }
}
