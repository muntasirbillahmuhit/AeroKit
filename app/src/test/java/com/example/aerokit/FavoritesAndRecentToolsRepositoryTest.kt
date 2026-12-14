package com.example.aerokit

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.FavoritesRepository
import com.example.aerokit.data.RecentToolsRepository
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class FavoritesAndRecentToolsRepositoryTest {

    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Before
    fun setUp() {
        FavoritesRepository.resetForTest(context)
        RecentToolsRepository.resetForTest(context)
    }

    @After
    fun tearDown() {
        FavoritesRepository.resetForTest(context)
        RecentToolsRepository.resetForTest(context)
    }

    @Test
    fun testFavoritesEmptyByDefaultAndPersistsToggleRemoveClear() {
        assertTrue(FavoritesRepository.ensureLoaded(context).isEmpty())
        assertTrue(FavoritesRepository.favoriteIdsFlow.value.isEmpty())

        assertTrue(FavoritesRepository.toggleFavorite(context, "basic_calculator"))
        assertTrue(FavoritesRepository.toggleFavorite(context, "speed_test"))
        assertEquals(listOf("speed_test", "basic_calculator"), FavoritesRepository.favoriteIdsFlow.value)
        assertTrue(FavoritesRepository.isFavorite(context, "basic_calculator"))

        // Reload from SharedPreferences to verify durability
        FavoritesRepository.resetForTest(context = null)
        val reloaded = FavoritesRepository.ensureLoaded(context)
        assertEquals(listOf("speed_test", "basic_calculator"), reloaded)

        // Toggle removes existing favorite
        assertFalse(FavoritesRepository.toggleFavorite(context, "speed_test"))
        assertEquals(listOf("basic_calculator"), FavoritesRepository.favoriteIdsFlow.value)

        // Unknown IDs are filtered out safely
        assertTrue(FavoritesRepository.toggleFavorite(context, "nonexistent_tool_id"))
        assertEquals(listOf("basic_calculator"), FavoritesRepository.favoriteIdsFlow.value)

        FavoritesRepository.removeFavorite(context, "basic_calculator")
        assertTrue(FavoritesRepository.favoriteIdsFlow.value.isEmpty())

        FavoritesRepository.toggleFavorite(context, "json_formatter")
        assertEquals(1, FavoritesRepository.favoriteIdsFlow.value.size)
        FavoritesRepository.clearAll(context)
        assertTrue(FavoritesRepository.favoriteIdsFlow.value.isEmpty())
    }

    @Test
    fun testRecentToolsEmptyByDefaultDeduplicatesAndPersists() {
        assertTrue(RecentToolsRepository.ensureLoaded(context).isEmpty())
        assertTrue(RecentToolsRepository.entriesFlow.value.isEmpty())

        RecentToolsRepository.recordToolOpened(context, "word_counter", timestampMillis = 1_000_000L)
        RecentToolsRepository.recordToolOpened(context, "json_formatter", timestampMillis = 2_000_000L)
        RecentToolsRepository.recordToolOpened(context, "word_counter", timestampMillis = 3_000_000L)

        val entries = RecentToolsRepository.entriesFlow.value
        assertEquals(2, entries.size)
        assertEquals("word_counter", entries[0].toolId)
        assertEquals(3_000_000L, entries[0].timestampMillis)
        assertEquals("json_formatter", entries[1].toolId)

        // Unknown tool IDs ignored
        RecentToolsRepository.recordToolOpened(context, "unknown_id", timestampMillis = 4_000_000L)
        assertEquals(2, RecentToolsRepository.entriesFlow.value.size)

        // Reload from SharedPreferences
        RecentToolsRepository.resetForTest(context = null)
        val reloaded = RecentToolsRepository.ensureLoaded(context)
        assertEquals(2, reloaded.size)
        assertEquals("word_counter", reloaded[0].toolId)

        RecentToolsRepository.removeEntry(context, "word_counter")
        assertEquals(1, RecentToolsRepository.entriesFlow.value.size)
        assertEquals("json_formatter", RecentToolsRepository.entriesFlow.value[0].toolId)

        RecentToolsRepository.clearHistory(context)
        assertTrue(RecentToolsRepository.entriesFlow.value.isEmpty())
    }

    @Test
    fun testRecentToolsDateGroupingTodayYesterdayEarlier() {
        val nowCal = Calendar.getInstance().apply {
            set(2026, Calendar.MAY, 15, 14, 30, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMorning = (nowCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 8)
        }.timeInMillis
        val yesterday = (nowCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -1)
        }.timeInMillis
        val threeDaysAgo = (nowCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -3)
        }.timeInMillis

        val now = nowCal.timeInMillis
        assertEquals("TODAY", RecentToolsRepository.groupLabel(todayMorning, now))
        assertEquals("YESTERDAY", RecentToolsRepository.groupLabel(yesterday, now))
        assertEquals("EARLIER", RecentToolsRepository.groupLabel(threeDaysAgo, now))
    }
}
