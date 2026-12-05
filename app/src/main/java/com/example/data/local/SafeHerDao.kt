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

    // Encrypted Local Evidence Vault
    @Query("SELECT * FROM local_evidence_items ORDER BY createdAtMs DESC")
    fun observeLocalEvidence(): Flow<List<LocalEvidenceEntity>>

    @Query("SELECT * FROM local_evidence_items WHERE syncedToCloud = 0")
    suspend fun getUnsyncedEvidence(): List<LocalEvidenceEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvidence(item: LocalEvidenceEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertEvidences(items: List<LocalEvidenceEntity>)

    @Query("UPDATE local_evidence_items SET syncedToCloud = 1 WHERE evidenceId = :evidenceId")
    suspend fun markEvidenceSynced(evidenceId: String)

    @Query("UPDATE local_evidence_items SET syncedToCloud = 1 WHERE evidenceId IN (:evidenceIds)")
    suspend fun markEvidencesSynced(evidenceIds: List<String>)

    @Query("DELETE FROM local_evidence_items WHERE evidenceId = :evidenceId")
    suspend fun deleteEvidence(evidenceId: String)

    // GPS Breadcrumbs & Last-Known Location
    @Query("SELECT * FROM location_breadcrumbs ORDER BY timestampMs DESC LIMIT 40")
    fun observeBreadcrumbs(): Flow<List<LocationBreadcrumbEntity>>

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

    /**
     * Atomically clears all local tables inside one Room transaction instead of 4 separate locks.
     */
    @Transaction
    suspend fun clearAllTablesInTransaction() {
        clearPackets()
        clearEvidence()
        clearBreadcrumbs()
        clearAlerts()
    }

    companion object {
        const val SQLITE_BIND_CHUNK_SIZE = 400
    }
}
