package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        OfflineSosPacketEntity::class,
        LocalEvidenceEntity::class,
        LocationBreadcrumbEntity::class,
        SafetyAlertEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class SafeHerDatabase : RoomDatabase() {
    abstract fun safeHerDao(): SafeHerDao

    companion object {
        @Volatile
        private var INSTANCE: SafeHerDatabase? = null

        fun getInstance(context: Context): SafeHerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SafeHerDatabase::class.java,
                    "safeher_offline.db"
                ).fallbackToDestructiveMigration(dropAllTables = true).build().also {
                    INSTANCE = it
                }
            }
        }
    }
}
