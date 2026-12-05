package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_sos_packets")
data class OfflineSosPacketEntity(
    @PrimaryKey val packetId: String,
    val senderLabel: String,
    val triggerType: String,
    val silentMode: Boolean,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val batteryPercent: Int,
    val transport: String, // BLE, WIFI_DIRECT, STORE_AND_FORWARD
    val hopCount: Int,
    val maxHops: Int,
    val deliveryStatus: String, // QUEUED_OFFLINE, RELAYED_MESH, SYNCED_CLOUD, DELIVERED
    val relayedPeers: String,
    val syncedToCloud: Boolean,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_evidence_items")
data class LocalEvidenceEntity(
    @PrimaryKey val evidenceId: String,
    val mediaType: String, // AUDIO, PHOTO, VIDEO
    val title: String,
    val filePath: String,
    val fileName: String,
    val checksumSha256: String,
    val encrypted: Boolean,
    val latitude: Double,
    val longitude: Double,
    val locationLabel: String,
    val durationSec: Long,
    val incidentId: String?,
    val syncedToCloud: Boolean,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "location_breadcrumbs")
data class LocationBreadcrumbEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val locationLabel: String,
    val source: String, // GPS, LAST_KNOWN, JOURNEY
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "safety_alerts")
data class SafetyAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String, // SOS, GUARDIAN, JOURNEY, DEVIATION, MESH, COMMUNITY, BATTERY, DELIVERY
    val title: String,
    val message: String,
    val severity: String, // INFO, WARNING, CRITICAL, SUCCESS
    val read: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)
