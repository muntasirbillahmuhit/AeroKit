package com.example

import com.example.data.NoteChecklistItem
import com.example.data.NoteItem
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteItemSerializationTest {

    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun legacyNoteJson_deserializesWithSafeDefaults() {
        val legacy = """{"id":"n1","title":"Old Note","content":"Body text","updatedAt":1700000000000}"""
        val decoded = json.decodeFromString<NoteItem>(legacy)
        assertEquals("n1", decoded.id)
        assertEquals("Old Note", decoded.title)
        assertEquals("Body text", decoded.content)
        assertEquals(1700000000000L, decoded.updatedAt)
        assertFalse(decoded.isPinned)
        assertFalse(decoded.isArchived)
        assertNull(decoded.colorHex)
        assertFalse(decoded.isChecklist)
        assertTrue(decoded.checklistItems.isEmpty())
    }

    @Test
    fun modernChecklistNote_roundTripsCleanly() {
        val note = NoteItem(
            id = "n2",
            title = "Groceries",
            content = "",
            updatedAt = 1700000001000L,
            isPinned = true,
            isArchived = false,
            colorHex = "#FFF3C4",
            isChecklist = true,
            checklistItems = listOf(
                NoteChecklistItem("c1", "Milk", isChecked = true),
                NoteChecklistItem("c2", "Bread", isChecked = false),
            ),
        )
        val encoded = json.encodeToString(note)
        val decoded = json.decodeFromString<NoteItem>(encoded)
        assertEquals(note, decoded)
    }
}
