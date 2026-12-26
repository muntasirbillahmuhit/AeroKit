package com.example.aerokit.features.cache.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

@Entity(tableName = "cleaning_sessions")
data class CleaningSessionEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val startTimeMillis: Long,
    val endTimeMillis: Long,
    val totalApps: Int,
    val succeededApps: Int,
    val failedApps: Int,
    val skippedApps: Int,
    val estimatedRecoveredBytes: Long,
    val mode: String, // "DIRECT_SELF", "MANUAL_GUIDED" (legacy rows may contain older values)
    val cancelled: Boolean = false
)

@Entity(
    tableName = "cleaning_app_results",
    foreignKeys = [
        ForeignKey(
            entity = CleaningSessionEntity::class,
            parentColumns = ["id"],
            childColumns = ["sessionId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["sessionId"])]
)
data class CleaningAppResultEntity(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0L,
    val sessionId: Long,
    val packageName: String,
    val appName: String,
    val cacheBeforeBytes: Long?,
    val estimatedFreedBytes: Long,
    val status: String, // "CLEARED", "FAILED", "SKIPPED", "MANUAL_REQUIRED", "CANCELLED"
    val message: String,
    val processedAtMillis: Long
)

data class CleaningSessionWithResults(
    @Embedded val session: CleaningSessionEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "sessionId"
    )
    val results: List<CleaningAppResultEntity>
)
