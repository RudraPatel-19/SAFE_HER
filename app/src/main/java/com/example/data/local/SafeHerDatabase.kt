package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        OfflineSosPacketEntity::class,
        LocalEvidenceEntity::class,
        LocationBreadcrumbEntity::class,
        SafetyAlertEntity::class,
        OfflineMapRegionEntity::class,
        OfflineCommunityReportEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class SafeHerDatabase : RoomDatabase() {
    abstract fun safeHerDao(): SafeHerDao

    companion object {
        @Volatile
        private var INSTANCE: SafeHerDatabase? = null

        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_sos_packets_syncedToCloud_createdAtMs` " +
                        "ON `offline_sos_packets` (`syncedToCloud`, `createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_sos_packets_createdAtMs` " +
                        "ON `offline_sos_packets` (`createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_evidence_items_syncedToCloud` " +
                        "ON `local_evidence_items` (`syncedToCloud`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_local_evidence_items_createdAtMs` " +
                        "ON `local_evidence_items` (`createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_location_breadcrumbs_timestampMs` " +
                        "ON `location_breadcrumbs` (`timestampMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_safety_alerts_timestampMs` " +
                        "ON `safety_alerts` (`timestampMs`)"
                )
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `offline_map_regions` (" +
                        "`regionId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`stateOrDistrict` TEXT NOT NULL, " +
                        "`minLat` REAL NOT NULL, " +
                        "`maxLat` REAL NOT NULL, " +
                        "`minLng` REAL NOT NULL, " +
                        "`maxLng` REAL NOT NULL, " +
                        "`minZoom` INTEGER NOT NULL, " +
                        "`maxZoom` INTEGER NOT NULL, " +
                        "`totalTiles` INTEGER NOT NULL, " +
                        "`downloadedTiles` INTEGER NOT NULL, " +
                        "`sizeBytes` INTEGER NOT NULL, " +
                        "`estimatedSizeBytes` INTEGER NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`isActive` INTEGER NOT NULL, " +
                        "`attribution` TEXT NOT NULL, " +
                        "`updatedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`regionId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_map_regions_isActive` " +
                        "ON `offline_map_regions` (`isActive`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_map_regions_updatedAtMs` " +
                        "ON `offline_map_regions` (`updatedAtMs`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `offline_community_reports` (" +
                        "`reportId` TEXT NOT NULL, " +
                        "`anonymous` INTEGER NOT NULL, " +
                        "`reporterLabel` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`severity` TEXT NOT NULL, " +
                        "`locationLabel` TEXT NOT NULL, " +
                        "`latitude` REAL NOT NULL, " +
                        "`longitude` REAL NOT NULL, " +
                        "`mapX` REAL NOT NULL, " +
                        "`mapY` REAL NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`hasEvidencePhoto` INTEGER NOT NULL, " +
                        "`syncedToCloud` INTEGER NOT NULL, " +
                        "`syncError` TEXT, " +
                        "`createdAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`reportId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_community_reports_syncedToCloud_createdAtMs` " +
                        "ON `offline_community_reports` (`syncedToCloud`, `createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_offline_community_reports_createdAtMs` " +
                        "ON `offline_community_reports` (`createdAtMs`)"
                )
            }
        }

        fun getInstance(context: Context): SafeHerDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    SafeHerDatabase::class.java,
                    "safeher_offline.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
