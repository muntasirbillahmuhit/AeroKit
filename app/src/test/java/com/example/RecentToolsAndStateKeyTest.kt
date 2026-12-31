package com.example

import com.example.data.AppTab
import com.example.data.AppView
import com.example.data.RecentToolEntry
import com.example.data.SettingsSection
import com.example.data.ToolRegistry
import com.example.data.deduplicateRecentEntries
import com.example.data.recordToolOpenInList
import com.example.data.stateKey
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RecentToolsAndStateKeyTest {

    @Test
    fun recordToolOpenInList_reopeningSameToolTenTimesKeepsSingleEntryWithLatestTimestamp() {
        var list = emptyList<RecentToolEntry>()
        for (i in 1..10) {
            list = recordToolOpenInList(list, "basic_calculator", timestampMillis = 1_000L + i)
        }
        assertEquals(1, list.size)
        assertEquals("basic_calculator", list.single().toolId)
        assertEquals(1_010L, list.single().timestampMillis)
    }

    @Test
    fun recordToolOpenInList_movesReopenedToolToTopMostRecentFirst() {
        var list = emptyList<RecentToolEntry>()
        list = recordToolOpenInList(list, "basic_calculator", timestampMillis = 100L)
        list = recordToolOpenInList(list, "compass", timestampMillis = 200L)
        list = recordToolOpenInList(list, "length_converter", timestampMillis = 300L)
        assertEquals(listOf("length_converter", "compass", "basic_calculator"), list.map { it.toolId })

        list = recordToolOpenInList(list, "basic_calculator", timestampMillis = 400L)
        assertEquals(listOf("basic_calculator", "length_converter", "compass"), list.map { it.toolId })
        assertEquals(400L, list.first().timestampMillis)
        assertEquals(3, list.size)
    }

    @Test
    fun recordToolOpenInList_sameMillisecondPlacesNewlyOpenedToolFirst() {
        var list = recordToolOpenInList(emptyList(), "compass", timestampMillis = 500L)
        list = recordToolOpenInList(list, "basic_calculator", timestampMillis = 500L)
        assertEquals(listOf("basic_calculator", "compass"), list.map { it.toolId })
    }

    @Test
    fun deduplicateRecentEntries_filtersInvalidEntriesAndKeepsNewestTimestamp() {
        val raw = listOf(
            RecentToolEntry("basic_calculator", 100L),
            RecentToolEntry("compass", 250L),
            RecentToolEntry("basic_calculator", 400L),
            RecentToolEntry("nonexistent_tool", 999L),
            RecentToolEntry("length_converter", 0L),
            RecentToolEntry("dns_lookup", -10L),
        )
        val deduped = deduplicateRecentEntries(raw, maxCount = 2)
        assertEquals(2, deduped.size)
        assertEquals(listOf("basic_calculator", "compass"), deduped.map { it.toolId })
        assertEquals(400L, deduped.first().timestampMillis)
    }

    @Test
    fun recordToolOpenInList_ignoresUnknownToolId() {
        val initial = listOf(RecentToolEntry("compass", 200L))
        val result = recordToolOpenInList(initial, "does_not_exist", timestampMillis = 300L)
        assertEquals(initial, result)
    }

    @Test
    fun legacyRecentJsonWithOpenCount_decodesCleanlyWithoutUsageField() {
        val json = Json { ignoreUnknownKeys = true }
        val raw = """[{"toolId":"basic_calculator","timestampMillis":1700000000000,"openCount":7}]"""
        val parsed = json.decodeFromString<List<RecentToolEntry>>(raw)
        assertEquals(1, parsed.size)
        assertEquals("basic_calculator", parsed.single().toolId)
        assertEquals(1700000000000L, parsed.single().timestampMillis)
    }

    @Test
    fun resolveToolBadge_neverShowsUsageCountIndicator() {
        val calc = ToolRegistry.toolById("basic_calculator")!!
        val badge = ToolRegistry.resolveToolBadge(calc, isFavorite = false, isActive = false)
        assertFalse(badge.label.contains("×"))
        assertEquals("CALC", badge.label)
    }

    @Test
    fun appViewStateKey_producesUniqueStableKeys() {
        val keys = buildList {
            AppTab.entries.forEach { add(AppView.Tab(it).stateKey()) }
            SettingsSection.entries.forEach { add(AppView.SettingsSub(it).stateKey()) }
            add(AppView.Category("calculators").stateKey())
            add(AppView.Category("converters").stateKey())
            add(AppView.Tool("basic_calculator").stateKey())
            add(AppView.Tool("basic_calculator", "history").stateKey())
            add(AppView.Tool("compass").stateKey())
        }
        assertEquals(keys.size, keys.toSet().size)
        assertTrue(AppView.Tab(AppTab.HOME).stateKey().startsWith("tab_"))
    }
}
