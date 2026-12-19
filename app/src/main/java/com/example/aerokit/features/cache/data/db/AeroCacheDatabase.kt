package com.example.aerokit.features.cache.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        CleaningSessionEntity::class,
        CleaningAppResultEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AeroCacheDatabase : RoomDatabase() {
    abstract fun cacheHistoryDao(): CacheHistoryDao

    companion object {
        private const val DATABASE_NAME = "aerokit_cache_manager.db"

        @Volatile
        private var instance: AeroCacheDatabase? = null

        fun getInstance(context: Context): AeroCacheDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    AeroCacheDatabase::class.java,
                    DATABASE_NAME
                ).build().also { instance = it }
            }
        }
    }
}
