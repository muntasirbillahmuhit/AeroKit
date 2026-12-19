package com.example.aerokit.features.cache.data

import com.example.aerokit.features.cache.data.db.CacheHistoryDao
import com.example.aerokit.features.cache.data.db.CleaningAppResultEntity
import com.example.aerokit.features.cache.data.db.CleaningSessionEntity
import com.example.aerokit.features.cache.data.db.CleaningSessionWithResults
import kotlinx.coroutines.flow.Flow

class CacheHistoryRepository(private val dao: CacheHistoryDao) {

    val sessionsWithResults: Flow<List<CleaningSessionWithResults>> =
        dao.observeSessionsWithResults()

    suspend fun recordSession(progress: CleaningProgressState): Long {
        val start = progress.startTimeMillis.takeIf { it > 0L } ?: System.currentTimeMillis()
        val end = progress.endTimeMillis.takeIf { it >= start } ?: System.currentTimeMillis()
        val session = CleaningSessionEntity(
            startTimeMillis = start,
            endTimeMillis = end,
            totalApps = progress.totalCount,
            succeededApps = progress.succeededCount,
            failedApps = progress.failedCount,
            skippedApps = progress.skippedCount,
            estimatedRecoveredBytes = progress.estimatedRecoveredBytes.coerceAtLeast(0L),
            mode = progress.mode.storageValue,
            cancelled = progress.cancelled
        )
        val entities = progress.outcomes.map { outcome ->
            CleaningAppResultEntity(
                sessionId = 0L,
                packageName = outcome.packageName,
                appName = outcome.appName,
                cacheBeforeBytes = outcome.cacheBeforeBytes,
                estimatedFreedBytes = outcome.estimatedFreedBytes.coerceAtLeast(0L),
                status = outcome.status.name,
                message = outcome.message,
                processedAtMillis = outcome.processedAtMillis
            )
        }
        return dao.insertSessionWithResults(session, entities)
    }

    suspend fun deleteSession(sessionId: Long) {
        dao.deleteSession(sessionId)
    }

    suspend fun clearAllHistory() {
        dao.clearAllSessions()
    }
}
