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
        OfflineCommunityReportEntity::class,
        PendingSyncOperationEntity::class,
        CachedGuardianEntity::class,
        CachedCommunityReportEntity::class,
        CachedSafetyAreaEntity::class,
        CachedSafePlaceEntity::class
    ],
    version = 7,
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

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `offline_community_reports` ADD COLUMN `localMediaUri` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `offline_community_reports` ADD COLUMN `mediaIsVideo` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `offline_community_reports` ADD COLUMN `retryCount` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `offline_community_reports` ADD COLUMN `lastAttemptAtMs` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_guardians` (" +
                        "`guardianId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`phone` TEXT NOT NULL, " +
                        "`email` TEXT NOT NULL, " +
                        "`relation` TEXT NOT NULL, " +
                        "`priority` INTEGER NOT NULL, " +
                        "`verified` INTEGER NOT NULL, " +
                        "`liveShareEnabled` INTEGER NOT NULL, " +
                        "`inviteStatus` TEXT NOT NULL, " +
                        "`cachedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`guardianId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_guardians_priority` " +
                        "ON `cached_guardians` (`priority`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_guardians_cachedAtMs` " +
                        "ON `cached_guardians` (`cachedAtMs`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_community_reports` (" +
                        "`reportId` TEXT NOT NULL, " +
                        "`authorUid` TEXT NOT NULL, " +
                        "`anonymous` INTEGER NOT NULL, " +
                        "`reporterLabel` TEXT NOT NULL, " +
                        "`category` TEXT NOT NULL, " +
                        "`severity` TEXT NOT NULL, " +
                        "`locationLabel` TEXT NOT NULL, " +
                        "`latitude` REAL NOT NULL, " +
                        "`longitude` REAL NOT NULL, " +
                        "`hasRealCoordinates` INTEGER NOT NULL, " +
                        "`mapX` REAL NOT NULL, " +
                        "`mapY` REAL NOT NULL, " +
                        "`description` TEXT NOT NULL, " +
                        "`hasEvidencePhoto` INTEGER NOT NULL, " +
                        "`mediaUrl` TEXT NOT NULL, " +
                        "`status` TEXT NOT NULL, " +
                        "`createdAtMs` INTEGER NOT NULL, " +
                        "`cachedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`reportId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_community_reports_createdAtMs` " +
                        "ON `cached_community_reports` (`createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_community_reports_category` " +
                        "ON `cached_community_reports` (`category`)"
                )
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_safety_areas` (" +
                        "`areaId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`centerLat` REAL NOT NULL, " +
                        "`centerLng` REAL NOT NULL, " +
                        "`radiusMeters` REAL NOT NULL, " +
                        "`baselineScore` INTEGER, " +
                        "`riskClassification` TEXT NOT NULL, " +
                        "`confidenceLevel` TEXT NOT NULL, " +
                        "`verifiedSafePlacesCount` INTEGER NOT NULL, " +
                        "`emergencyServicesCount` INTEGER NOT NULL, " +
                        "`recentReportsCount` INTEGER NOT NULL, " +
                        "`highSeverityReportsCount` INTEGER NOT NULL, " +
                        "`dataSampleCount` INTEGER NOT NULL, " +
                        "`verified` INTEGER NOT NULL, " +
                        "`updatedAtMs` INTEGER NOT NULL, " +
                        "`cachedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`areaId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_safety_areas_updatedAtMs` " +
                        "ON `cached_safety_areas` (`updatedAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_safety_areas_cachedAtMs` " +
                        "ON `cached_safety_areas` (`cachedAtMs`)"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `cached_safe_places` (" +
                        "`placeId` TEXT NOT NULL, " +
                        "`name` TEXT NOT NULL, " +
                        "`type` TEXT NOT NULL, " +
                        "`phone` TEXT NOT NULL, " +
                        "`address` TEXT NOT NULL, " +
                        "`latitude` REAL NOT NULL, " +
                        "`longitude` REAL NOT NULL, " +
                        "`open24x7` INTEGER NOT NULL, " +
                        "`verifiedSource` INTEGER NOT NULL, " +
                        "`source` TEXT NOT NULL, " +
                        "`cachedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`placeId`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_safe_places_type` " +
                        "ON `cached_safe_places` (`type`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_cached_safe_places_cachedAtMs` " +
                        "ON `cached_safe_places` (`cachedAtMs`)"
                )
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `local_evidence_items` ADD COLUMN `storageUrl` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `local_evidence_items` ADD COLUMN `fileSizeBytes` INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE `local_evidence_items` ADD COLUMN `encryptionMode` TEXT NOT NULL DEFAULT 'DEVICE_KEYSTORE_AES256_GCM'"
                )
                db.execSQL(
                    "ALTER TABLE `local_evidence_items` ADD COLUMN `pointCount` INTEGER NOT NULL DEFAULT 0"
                )
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE `offline_sos_packets` ADD COLUMN `ownerUid` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `local_evidence_items` ADD COLUMN `ownerUid` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE `offline_community_reports` ADD COLUMN `ownerUid` TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `pending_sync_operations` (" +
                        "`id` TEXT NOT NULL, " +
                        "`ownerUid` TEXT NOT NULL, " +
                        "`operationType` TEXT NOT NULL, " +
                        "`targetRecordId` TEXT NOT NULL, " +
                        "`payloadJson` TEXT NOT NULL, " +
                        "`retryCount` INTEGER NOT NULL, " +
                        "`lastError` TEXT, " +
                        "`createdAtMs` INTEGER NOT NULL, " +
                        "`updatedAtMs` INTEGER NOT NULL, " +
                        "PRIMARY KEY(`id`))"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pending_sync_operations_ownerUid_createdAtMs` " +
                        "ON `pending_sync_operations` (`ownerUid`, `createdAtMs`)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_pending_sync_operations_operationType` " +
                        "ON `pending_sync_operations` (`operationType`)"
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
                    .addMigrations(
                        MIGRATION_1_2,
                        MIGRATION_2_3,
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7
                    )
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
