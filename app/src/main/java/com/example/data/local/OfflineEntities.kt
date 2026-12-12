package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "offline_sos_packets",
    indices = [
        Index(value = ["syncedToCloud", "createdAtMs"]),
        Index(value = ["createdAtMs"])
    ]
)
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
    val createdAtMs: Long = System.currentTimeMillis(),
    val ownerUid: String = ""
)

@Entity(
    tableName = "local_evidence_items",
    indices = [
        Index(value = ["syncedToCloud"]),
        Index(value = ["createdAtMs"])
    ]
)
data class LocalEvidenceEntity(
    @PrimaryKey val evidenceId: String,
    val mediaType: String, // AUDIO, PHOTO, VIDEO, LOCATION_HISTORY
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
    val createdAtMs: Long = System.currentTimeMillis(),
    val storageUrl: String = "",
    val fileSizeBytes: Long = 0L,
    val encryptionMode: String = "DEVICE_KEYSTORE_AES256_GCM",
    val pointCount: Int = 0,
    val ownerUid: String = ""
)

@Entity(
    tableName = "location_breadcrumbs",
    indices = [Index(value = ["timestampMs"])]
)
data class LocationBreadcrumbEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val locationLabel: String,
    val source: String, // GPS, LAST_KNOWN, JOURNEY
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "safety_alerts",
    indices = [Index(value = ["timestampMs"])]
)
data class SafetyAlertEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val category: String, // SOS, GUARDIAN, JOURNEY, DEVIATION, MESH, COMMUNITY, BATTERY, DELIVERY
    val title: String,
    val message: String,
    val severity: String, // INFO, WARNING, CRITICAL, SUCCESS
    val read: Boolean = false,
    val timestampMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "offline_map_regions",
    indices = [
        Index(value = ["isActive"]),
        Index(value = ["updatedAtMs"])
    ]
)
data class OfflineMapRegionEntity(
    @PrimaryKey val regionId: String,
    val name: String,
    val stateOrDistrict: String,
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double,
    val minZoom: Int,
    val maxZoom: Int,
    val totalTiles: Int,
    val downloadedTiles: Int,
    val sizeBytes: Long,
    val estimatedSizeBytes: Long,
    val status: String, // READY, DOWNLOADING, PAUSED, FAILED, CANCELLED
    val isActive: Boolean = false,
    val attribution: String = "© OpenStreetMap contributors · © CARTO",
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "offline_community_reports",
    indices = [
        Index(value = ["syncedToCloud", "createdAtMs"]),
        Index(value = ["createdAtMs"])
    ]
)
data class OfflineCommunityReportEntity(
    @PrimaryKey val reportId: String,
    val anonymous: Boolean,
    val reporterLabel: String,
    val category: String,
    val severity: String,
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val mapX: Double,
    val mapY: Double,
    val description: String,
    val hasEvidencePhoto: Boolean,
    val localMediaUri: String = "",
    val mediaIsVideo: Boolean = false,
    val retryCount: Int = 0,
    val lastAttemptAtMs: Long = 0L,
    val syncedToCloud: Boolean = false,
    val syncError: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val ownerUid: String = ""
)

@Entity(
    tableName = "pending_sync_operations",
    indices = [
        Index(value = ["ownerUid", "createdAtMs"]),
        Index(value = ["operationType"])
    ]
)
data class PendingSyncOperationEntity(
    @PrimaryKey val id: String,
    val ownerUid: String,
    val operationType: String, // USER_SETTINGS, SAVED_ROUTE_UPSERT, SAVED_ROUTE_DELETE, USER_CONSENT, JOURNEY_LOCATION
    val targetRecordId: String,
    val payloadJson: String,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val createdAtMs: Long = System.currentTimeMillis(),
    val updatedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_guardians",
    indices = [
        Index(value = ["priority"]),
        Index(value = ["cachedAtMs"])
    ]
)
data class CachedGuardianEntity(
    @PrimaryKey val guardianId: String,
    val name: String,
    val phone: String,
    val email: String,
    val relation: String,
    val priority: Long,
    val verified: Boolean,
    val liveShareEnabled: Boolean,
    val inviteStatus: String,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_community_reports",
    indices = [
        Index(value = ["createdAtMs"]),
        Index(value = ["category"])
    ]
)
data class CachedCommunityReportEntity(
    @PrimaryKey val reportId: String,
    val authorUid: String,
    val anonymous: Boolean,
    val reporterLabel: String,
    val category: String,
    val severity: String,
    val locationLabel: String,
    val latitude: Double,
    val longitude: Double,
    val hasRealCoordinates: Boolean,
    val mapX: Double,
    val mapY: Double,
    val description: String,
    val hasEvidencePhoto: Boolean,
    val mediaUrl: String,
    val status: String,
    val createdAtMs: Long,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_safety_areas",
    indices = [
        Index(value = ["updatedAtMs"]),
        Index(value = ["cachedAtMs"])
    ]
)
data class CachedSafetyAreaEntity(
    @PrimaryKey val areaId: String,
    val name: String,
    val centerLat: Double,
    val centerLng: Double,
    val radiusMeters: Double,
    val baselineScore: Long?,
    val riskClassification: String,
    val confidenceLevel: String,
    val verifiedSafePlacesCount: Long,
    val emergencyServicesCount: Long,
    val recentReportsCount: Long,
    val highSeverityReportsCount: Long,
    val dataSampleCount: Long,
    val verified: Boolean,
    val updatedAtMs: Long,
    val cachedAtMs: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "cached_safe_places",
    indices = [
        Index(value = ["type"]),
        Index(value = ["cachedAtMs"])
    ]
)
data class CachedSafePlaceEntity(
    @PrimaryKey val placeId: String,
    val name: String,
    val type: String, // POLICE, HOSPITAL, FIRE_STATION, VERIFIED_SAFE_PLACE, EMERGENCY_ASSISTANCE, PHARMACY, TRANSIT
    val phone: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val open24x7: Boolean,
    val verifiedSource: Boolean,
    val source: String, // OVERPASS | SUPABASE
    val cachedAtMs: Long = System.currentTimeMillis()
)
