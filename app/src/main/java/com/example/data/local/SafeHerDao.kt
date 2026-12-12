package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface SafeHerDao {
    // Offline SOS Mesh Store-and-Forward Queue
    @Query("SELECT * FROM offline_sos_packets ORDER BY createdAtMs DESC LIMIT 50")
    fun observeSosPackets(): Flow<List<OfflineSosPacketEntity>>

    @Query("SELECT * FROM offline_sos_packets WHERE syncedToCloud = 0 ORDER BY createdAtMs ASC")
    suspend fun getUnsyncedSosPackets(): List<OfflineSosPacketEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSosPacket(packet: OfflineSosPacketEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSosPackets(packets: List<OfflineSosPacketEntity>)

    @Query("UPDATE offline_sos_packets SET deliveryStatus = :status, hopCount = :hops, relayedPeers = :peers WHERE packetId = :packetId")
    suspend fun updatePacketRelay(packetId: String, status: String, hops: Int, peers: String)

    @Query("UPDATE offline_sos_packets SET syncedToCloud = 1, deliveryStatus = 'SYNCED_CLOUD' WHERE packetId = :packetId")
    suspend fun markPacketSynced(packetId: String)

    @Query("UPDATE offline_sos_packets SET syncedToCloud = 1, deliveryStatus = 'SYNCED_CLOUD' WHERE packetId IN (:packetIds)")
    suspend fun markPacketsSynced(packetIds: List<String>)

    @Query("DELETE FROM offline_sos_packets WHERE packetId = :packetId")
    suspend fun deleteSosPacket(packetId: String)

    @Query("DELETE FROM offline_sos_packets WHERE packetId IN (:packetIds)")
    suspend fun deleteSosPackets(packetIds: List<String>)

    @Transaction
    suspend fun deleteSosPacketsBatch(packetIds: List<String>) {
        packetIds.distinct().chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
            if (chunk.isNotEmpty()) deleteSosPackets(chunk)
        }
    }

    @Query("DELETE FROM offline_sos_packets WHERE triggerType = :triggerType")
    suspend fun deleteSosPacketsByTriggerType(triggerType: String)

    // Encrypted Local Evidence Vault
    @Query("SELECT * FROM local_evidence_items ORDER BY createdAtMs DESC")
    fun observeLocalEvidence(): Flow<List<LocalEvidenceEntity>>

    @Query("SELECT * FROM local_evidence_items WHERE syncedToCloud = 0")
    suspend fun getUnsyncedEvidence(): List<LocalEvidenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvidence(item: LocalEvidenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvidences(items: List<LocalEvidenceEntity>)

    @Query("SELECT * FROM local_evidence_items WHERE evidenceId = :evidenceId LIMIT 1")
    suspend fun getEvidenceById(evidenceId: String): LocalEvidenceEntity?

    @Query("UPDATE local_evidence_items SET syncedToCloud = 1 WHERE evidenceId = :evidenceId")
    suspend fun markEvidenceSynced(evidenceId: String)

    @Query("UPDATE local_evidence_items SET syncedToCloud = 1, storageUrl = :storageUrl WHERE evidenceId = :evidenceId")
    suspend fun markEvidenceSyncedWithStorage(evidenceId: String, storageUrl: String)

    @Query("UPDATE local_evidence_items SET syncedToCloud = 1 WHERE evidenceId IN (:evidenceIds)")
    suspend fun markEvidencesSynced(evidenceIds: List<String>)

    @Query("DELETE FROM local_evidence_items WHERE evidenceId = :evidenceId")
    suspend fun deleteEvidence(evidenceId: String)

    // GPS Breadcrumbs & Last-Known Location
    @Query("SELECT * FROM location_breadcrumbs ORDER BY timestampMs DESC LIMIT 40")
    fun observeBreadcrumbs(): Flow<List<LocationBreadcrumbEntity>>

    @Query("SELECT * FROM location_breadcrumbs WHERE timestampMs >= :sinceMs ORDER BY timestampMs ASC LIMIT 500")
    suspend fun getBreadcrumbsSince(sinceMs: Long): List<LocationBreadcrumbEntity>

    @Query("SELECT * FROM location_breadcrumbs ORDER BY timestampMs DESC LIMIT :limit")
    suspend fun getRecentBreadcrumbs(limit: Int = 100): List<LocationBreadcrumbEntity>

    @Query("SELECT * FROM location_breadcrumbs ORDER BY timestampMs DESC LIMIT 1")
    suspend fun getLastKnownLocation(): LocationBreadcrumbEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBreadcrumb(breadcrumb: LocationBreadcrumbEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBreadcrumbs(breadcrumbs: List<LocationBreadcrumbEntity>)

    // Notifications & Alerts Feed
    @Query("SELECT * FROM safety_alerts ORDER BY timestampMs DESC LIMIT 80")
    fun observeAlerts(): Flow<List<SafetyAlertEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlert(alert: SafetyAlertEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAlerts(alerts: List<SafetyAlertEntity>)

    @Query("UPDATE safety_alerts SET read = 1")
    suspend fun markAllAlertsRead()

    @Query("DELETE FROM offline_sos_packets")
    suspend fun clearPackets()

    @Query("DELETE FROM local_evidence_items")
    suspend fun clearEvidence()

    @Query("DELETE FROM location_breadcrumbs")
    suspend fun clearBreadcrumbs()

    @Query("DELETE FROM safety_alerts")
    suspend fun clearAlerts()

    // Downloadable Offline Map Regions
    @Query("SELECT * FROM offline_map_regions ORDER BY isActive DESC, updatedAtMs DESC")
    fun observeOfflineMapRegions(): Flow<List<OfflineMapRegionEntity>>

    @Query("SELECT * FROM offline_map_regions WHERE regionId = :regionId LIMIT 1")
    suspend fun getOfflineMapRegion(regionId: String): OfflineMapRegionEntity?

    @Query("SELECT * FROM offline_map_regions WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveOfflineMapRegion(): OfflineMapRegionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineMapRegion(region: OfflineMapRegionEntity)

    @Query("UPDATE offline_map_regions SET downloadedTiles = :downloaded, sizeBytes = :sizeBytes, status = :status, updatedAtMs = :updatedAtMs WHERE regionId = :regionId")
    suspend fun updateOfflineMapProgress(
        regionId: String,
        downloaded: Int,
        sizeBytes: Long,
        status: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("UPDATE offline_map_regions SET isActive = CASE WHEN regionId = :regionId THEN 1 ELSE 0 END")
    suspend fun setActiveOfflineMapRegion(regionId: String)

    @Query("UPDATE offline_map_regions SET status = 'PAUSED', updatedAtMs = :updatedAtMs WHERE status = 'DOWNLOADING'")
    suspend fun markStaleDownloadsPaused(updatedAtMs: Long = System.currentTimeMillis())

    @Query("SELECT * FROM offline_map_regions WHERE status = 'READY' ORDER BY updatedAtMs DESC LIMIT 1")
    suspend fun getLatestReadyOfflineMapRegion(): OfflineMapRegionEntity?

    @Query("DELETE FROM offline_map_regions WHERE regionId = :regionId")
    suspend fun deleteOfflineMapRegion(regionId: String)

    // Offline-Queued Community Incident Reports
    @Query("SELECT * FROM offline_community_reports ORDER BY createdAtMs DESC LIMIT 60")
    fun observeOfflineCommunityReports(): Flow<List<OfflineCommunityReportEntity>>

    @Query("SELECT * FROM offline_community_reports WHERE syncedToCloud = 0 ORDER BY createdAtMs ASC")
    suspend fun getUnsyncedCommunityReports(): List<OfflineCommunityReportEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineCommunityReport(report: OfflineCommunityReportEntity)

    @Query("UPDATE offline_community_reports SET syncedToCloud = 1, syncError = NULL WHERE reportId = :reportId")
    suspend fun markCommunityReportSynced(reportId: String)

    @Query("UPDATE offline_community_reports SET syncError = :error, retryCount = retryCount + 1, lastAttemptAtMs = :attemptAtMs WHERE reportId = :reportId")
    suspend fun markCommunityReportSyncError(
        reportId: String,
        error: String,
        attemptAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM offline_community_reports")
    suspend fun clearOfflineCommunityReports()

    // Cached Trusted Guardians (read-only offline snapshot)
    @Query("SELECT * FROM cached_guardians ORDER BY priority ASC")
    fun observeCachedGuardians(): Flow<List<CachedGuardianEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedGuardians(guardians: List<CachedGuardianEntity>)

    @Query("DELETE FROM cached_guardians")
    suspend fun clearCachedGuardians()

    @Transaction
    suspend fun replaceCachedGuardians(guardians: List<CachedGuardianEntity>) {
        clearCachedGuardians()
        if (guardians.isNotEmpty()) {
            upsertCachedGuardians(guardians)
        }
    }

    // Cached Community Reports (read-only offline snapshot)
    @Query("SELECT * FROM cached_community_reports ORDER BY createdAtMs DESC LIMIT 100")
    fun observeCachedCommunityReports(): Flow<List<CachedCommunityReportEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedCommunityReports(reports: List<CachedCommunityReportEntity>)

    @Query("DELETE FROM cached_community_reports")
    suspend fun clearCachedCommunityReports()

    @Transaction
    suspend fun replaceCachedCommunityReports(reports: List<CachedCommunityReportEntity>) {
        clearCachedCommunityReports()
        if (reports.isNotEmpty()) {
            upsertCachedCommunityReports(reports)
        }
    }

    // Cached Firestore Safety Areas (read-only offline snapshot)
    @Query("SELECT * FROM cached_safety_areas ORDER BY updatedAtMs DESC LIMIT 120")
    fun observeCachedSafetyAreas(): Flow<List<CachedSafetyAreaEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedSafetyAreas(areas: List<CachedSafetyAreaEntity>)

    @Query("DELETE FROM cached_safety_areas")
    suspend fun clearCachedSafetyAreas()

    @Transaction
    suspend fun replaceCachedSafetyAreas(areas: List<CachedSafetyAreaEntity>) {
        clearCachedSafetyAreas()
        if (areas.isNotEmpty()) {
            upsertCachedSafetyAreas(areas)
        }
    }

    // Cached Safe Locations (Overpass + Firestore verified safe places offline snapshot)
    @Query("SELECT * FROM cached_safe_places ORDER BY cachedAtMs DESC LIMIT 120")
    fun observeCachedSafePlaces(): Flow<List<CachedSafePlaceEntity>>

    @Query("SELECT * FROM cached_safe_places WHERE source = :source ORDER BY cachedAtMs DESC LIMIT 120")
    suspend fun getCachedSafePlacesBySource(source: String): List<CachedSafePlaceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCachedSafePlaces(places: List<CachedSafePlaceEntity>)

    @Query("DELETE FROM cached_safe_places WHERE source = :source")
    suspend fun clearCachedSafePlacesBySource(source: String)

    @Query("DELETE FROM cached_safe_places")
    suspend fun clearCachedSafePlaces()

    @Transaction
    suspend fun replaceCachedSafePlacesBySource(source: String, places: List<CachedSafePlaceEntity>) {
        clearCachedSafePlacesBySource(source)
        if (places.isNotEmpty()) {
            upsertCachedSafePlaces(places)
        }
    }

    /**
     * Batches synced-flag updates for both offline SOS packets and evidence items in a single
     * SQLite transaction, chunking ID lists at 400 to stay safely below SQLite's 999-parameter cap.
     */
    @Transaction
    suspend fun markSyncedBatch(
        packetIds: List<String>,
        evidenceIds: List<String>
    ) {
        packetIds.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
            if (chunk.isNotEmpty()) markPacketsSynced(chunk)
        }
        evidenceIds.chunked(SQLITE_BIND_CHUNK_SIZE).forEach { chunk ->
            if (chunk.isNotEmpty()) markEvidencesSynced(chunk)
        }
    }

    // Offline Pending Cloud Mutations Queue (settings, routes, consents, journey locations)
    @Query("SELECT COUNT(*) FROM pending_sync_operations WHERE ownerUid = '' OR ownerUid = :activeUid")
    fun observePendingSyncOperationsCount(activeUid: String): Flow<Int>

    @Query("SELECT * FROM pending_sync_operations WHERE ownerUid = '' OR ownerUid = :activeUid ORDER BY createdAtMs ASC LIMIT 200")
    suspend fun getPendingSyncOperationsForUser(activeUid: String): List<PendingSyncOperationEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPendingSyncOperation(op: PendingSyncOperationEntity)

    @Query("DELETE FROM pending_sync_operations WHERE id = :id")
    suspend fun deletePendingSyncOperation(id: String)

    @Query("UPDATE pending_sync_operations SET lastError = :error, retryCount = retryCount + 1, updatedAtMs = :updatedAtMs WHERE id = :id")
    suspend fun markPendingSyncOperationError(
        id: String,
        error: String,
        updatedAtMs: Long = System.currentTimeMillis()
    )

    @Query("DELETE FROM pending_sync_operations")
    suspend fun clearPendingSyncOperations()

    /**
     * Atomically clears user operational tables and sensitive offline caches inside one Room
     * transaction on sign-out or account deletion (preserves downloaded map tiles).
     */
    @Transaction
    suspend fun clearAllTablesInTransaction() {
        clearPackets()
        clearEvidence()
        clearBreadcrumbs()
        clearAlerts()
        clearOfflineCommunityReports()
        clearPendingSyncOperations()
        clearCachedGuardians()
        clearCachedCommunityReports()
        clearCachedSafetyAreas()
        clearCachedSafePlaces()
    }

    companion object {
        const val SQLITE_BIND_CHUNK_SIZE = 400
    }
}
