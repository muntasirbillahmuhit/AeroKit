package com.example.aerokit

import android.content.Context
import android.provider.Settings
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.aerokit.data.ToolRegistry
import com.example.aerokit.features.cache.data.AppCacheItem
import com.example.aerokit.features.cache.data.CacheAnalysisRepository
import com.example.aerokit.features.cache.data.CacheHistoryRepository
import com.example.aerokit.features.cache.data.CleaningAppOutcome
import com.example.aerokit.features.cache.data.CleaningMode
import com.example.aerokit.features.cache.data.CleaningOutcomeStatus
import com.example.aerokit.features.cache.data.CleaningProgressState
import com.example.aerokit.features.cache.data.db.AeroCacheDatabase
import com.example.aerokit.ui.navigation.Screen
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ClearCacheManagerTest {

    private lateinit var database: AeroCacheDatabase
    private lateinit var repository: CacheHistoryRepository

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AeroCacheDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = CacheHistoryRepository(database.cacheHistoryDao())
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun clearCacheToolIsRegisteredSearchableAndRoutable() {
        val tool = ToolRegistry.toolById("clear_cache")
        assertNotNull(tool)
        assertEquals("Clear Cache", tool?.name)
        assertEquals(ToolRegistry.CATEGORY_SYSTEM, tool?.categoryId)
        assertEquals(Screen.ClearCache.route, tool?.route)

        val searchResults = ToolRegistry.searchTools("cache")
        assertTrue(searchResults.any { it.id == "clear_cache" })
        assertEquals(Screen.ClearCache.route, MainActivity.resolveSafeNavigationRoute(Screen.ClearCache.route))
    }

    @Test
    fun buildAppInfoIntentTargetsRequestedPackage() {
        val intent = CacheAnalysisRepository.buildAppInfoIntent("com.example.sample")
        assertEquals(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, intent.action)
        assertEquals("package:com.example.sample", intent.dataString)
    }

    @Test
    fun analyzeInstalledAppsIncludesSelfAppWithoutSpecialPermissions() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val snapshot = CacheAnalysisRepository.analyzeInstalledApps(context)
        assertNull(snapshot.errorMessage)
        assertTrue(snapshot.apps.any { it.packageName == context.packageName && it.isSelfApp })
    }

    @Test
    fun sortLargestCacheFirstPlacesNullsLast() {
        val input = listOf(
            AppCacheItem("pkg.unknown", "Unknown", null, null, null, false, false),
            AppCacheItem("pkg.small", "Small", 1_024L, null, null, false, false),
            AppCacheItem("pkg.large", "Large", 50_000_000L, null, null, false, false),
            AppCacheItem("pkg.zero", "Zero", 0L, null, null, false, false)
        )
        val sorted = CacheAnalysisRepository.sortLargestCacheFirst(input)
        assertEquals(listOf("pkg.large", "pkg.small", "pkg.zero", "pkg.unknown"), sorted.map { it.packageName })
    }

    @Test
    fun roomHistoryRepositoryPersistsReadsAndDeletesSessions() = runBlocking {
        val progress = CleaningProgressState(
            isRunning = false,
            isFinished = true,
            cancelled = false,
            processedCount = 2,
            totalCount = 2,
            succeededCount = 1,
            failedCount = 0,
            skippedCount = 1,
            estimatedRecoveredBytes = 2048L,
            startTimeMillis = 1_700_000_000_000L,
            endTimeMillis = 1_700_000_005_000L,
            mode = CleaningMode.MANUAL_GUIDED,
            outcomes = listOf(
                CleaningAppOutcome(
                    packageName = "com.example.aerokit",
                    appName = "AeroKit",
                    cacheBeforeBytes = 2048L,
                    estimatedFreedBytes = 2048L,
                    status = CleaningOutcomeStatus.CLEARED,
                    message = "Cleared directly",
                    processedAtMillis = 1_700_000_002_000L
                ),
                CleaningAppOutcome(
                    packageName = "com.example.other",
                    appName = "Other App",
                    cacheBeforeBytes = null,
                    estimatedFreedBytes = 0L,
                    status = CleaningOutcomeStatus.MANUAL_REQUIRED,
                    message = "Open App Info to clear cache safely",
                    processedAtMillis = 1_700_000_004_000L
                )
            )
        )

        val sessionId = repository.recordSession(progress)
        val saved = repository.sessionsWithResults.first()
        assertEquals(1, saved.size)
        assertEquals(sessionId, saved.first().session.id)
        assertEquals(2, saved.first().results.size)
        assertEquals(2048L, saved.first().session.estimatedRecoveredBytes)

        repository.deleteSession(sessionId)
        assertTrue(repository.sessionsWithResults.first().isEmpty())
    }
}
