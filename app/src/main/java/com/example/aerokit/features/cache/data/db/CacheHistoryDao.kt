package com.example.aerokit.features.cache.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CacheHistoryDao {

    @Transaction
    @Query("SELECT * FROM cleaning_sessions ORDER BY startTimeMillis DESC")
    fun observeSessionsWithResults(): Flow<List<CleaningSessionWithResults>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSession(session: CleaningSessionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertResults(results: List<CleaningAppResultEntity>)

    @Transaction
    suspend fun insertSessionWithResults(
        session: CleaningSessionEntity,
        results: List<CleaningAppResultEntity>
    ): Long {
        val sessionId = insertSession(session)
        if (results.isNotEmpty()) {
            insertResults(results.map { it.copy(sessionId = sessionId) })
        }
        return sessionId
    }

    @Query("DELETE FROM cleaning_sessions WHERE id = :sessionId")
    suspend fun deleteSession(sessionId: Long)

    @Query("DELETE FROM cleaning_sessions")
    suspend fun clearAllSessions()
}
