package com.example.core

import com.example.data.local.OfflineSosPacketEntity
import com.safeher.shared.community.CommunityReportRules
import com.safeher.shared.contacts.GuardianValidationRules
import com.safeher.shared.emergency.EmergencyWorkflowRules
import com.safeher.shared.firebase.FirebaseSchemaContract
import java.util.UUID

/**
 * Validates GPS coordinates before attaching them to SOS packets, journeys, or Room breadcrumbs.
 * Delegates directly to the KMP :shared module.
 */
object LocationValidator {
    fun isValidCoordinate(latitude: Double, longitude: Double): Boolean =
        EmergencyWorkflowRules.isValidCoordinate(latitude, longitude)

    fun resolveSafeCoordinates(
        liveLat: Double?,
        liveLng: Double?,
        fallbackLat: Double?,
        fallbackLng: Double?,
        defaultLat: Double = 23.2156,
        defaultLng: Double = 72.6369
    ): Pair<Double, Double> = EmergencyWorkflowRules.resolveSafeCoordinates(
        liveLat = liveLat,
        liveLng = liveLng,
        fallbackLat = fallbackLat,
        fallbackLng = fallbackLng,
        defaultLat = defaultLat,
        defaultLng = defaultLng
    )
}

/**
 * Pure-Kotlin domain engine for SafeHer's offline store-and-forward SOS mesh protocol:
 * - Unique incident/packet ID generation
 * - Duplicate packet prevention (bounded replay cache)
 * - Packet TTL / expiration checks
 * - Max-hop relay bounding
 * - Store-and-forward sync queue filtering
 */
class OfflineSosMeshProtocol(
    private val packetTtlMs: Long = DEFAULT_PACKET_TTL_MS,
    private val defaultMaxHops: Int = DEFAULT_MAX_HOPS,
    private val clockMs: () -> Long = { System.currentTimeMillis() }
) {
    private val lock = Any()
    private val seenPacketIds = LinkedHashMap<String, Long>(64, 0.75f, false)

    fun generateUniquePacketId(): String {
        val raw = UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
        return "SOS-$raw"
    }

    fun createOfflinePacket(
        senderLabel: String,
        triggerType: String,
        silentMode: Boolean,
        latitude: Double,
        longitude: Double,
        locationLabel: String,
        batteryPercent: Int,
        hops: Int = 0,
        relayedPeers: List<String> = emptyList(),
        initialDeliveryStatus: String = "QUEUED_OFFLINE",
        packetId: String = generateUniquePacketId()
    ): OfflineSosPacketEntity {
        val (safeLat, safeLng) = LocationValidator.resolveSafeCoordinates(
            liveLat = latitude,
            liveLng = longitude,
            fallbackLat = null,
            fallbackLng = null
        )
        val clampedHops = hops.coerceIn(0, defaultMaxHops)
        val now = clockMs()
        val entity = OfflineSosPacketEntity(
            packetId = packetId,
            senderLabel = senderLabel.trim().ifBlank { "SafeHer Member" }.take(60),
            triggerType = triggerType.ifBlank { "BUTTON" },
            silentMode = silentMode,
            latitude = safeLat,
            longitude = safeLng,
            locationLabel = locationLabel.trim().ifBlank { "Recorded Location" }.take(160),
            batteryPercent = batteryPercent.coerceIn(0, 100),
            transport = if (clampedHops > 0) "BLE+WIFI_DIRECT" else "STORE_AND_FORWARD",
            hopCount = clampedHops,
            maxHops = defaultMaxHops,
            deliveryStatus = initialDeliveryStatus,
            relayedPeers = relayedPeers.joinToString(", "),
            syncedToCloud = false,
            createdAtMs = now
        )
        markSeen(entity.packetId, now)
        return entity
    }

    fun isExpired(packet: OfflineSosPacketEntity, nowMs: Long = clockMs()): Boolean {
        return (nowMs - packet.createdAtMs) > packetTtlMs
    }

    /**
     * Evaluates whether an incoming or outgoing mesh packet should be accepted for relay:
     * rejects duplicates, expired packets, and packets that already reached maxHops.
     */
    fun acceptForRelay(packet: OfflineSosPacketEntity, nowMs: Long = clockMs()): Boolean {
        if (packet.packetId.isBlank()) return false
        if (isExpired(packet, nowMs)) return false
        if (packet.hopCount >= packet.maxHops) return false
        synchronized(lock) {
            pruneExpiredSeenLocked(nowMs)
            if (seenPacketIds.containsKey(packet.packetId)) {
                return false
            }
            seenPacketIds[packet.packetId] = nowMs
            trimSeenCacheLocked()
            return true
        }
    }

    fun hasSeenPacket(packetId: String, nowMs: Long = clockMs()): Boolean {
        synchronized(lock) {
            pruneExpiredSeenLocked(nowMs)
            return seenPacketIds.containsKey(packetId)
        }
    }

    fun markSeen(packetId: String, nowMs: Long = clockMs()) {
        if (packetId.isBlank()) return
        synchronized(lock) {
            seenPacketIds[packetId] = nowMs
            trimSeenCacheLocked()
        }
    }

    /**
     * Filters local store-and-forward queue down to unsynced, non-expired, deduplicated packets
     * ready for cloud batch upload when internet connectivity returns.
     */
    fun selectPacketsForCloudSync(
        packets: List<OfflineSosPacketEntity>,
        nowMs: Long = clockMs()
    ): List<OfflineSosPacketEntity> {
        val distinctIds = HashSet<String>()
        return packets
            .asSequence()
            .filter { !it.syncedToCloud }
            .filter { !isExpired(it, nowMs) }
            .filter { it.packetId.isNotBlank() && distinctIds.add(it.packetId) }
            .sortedBy { it.createdAtMs }
            .toList()
    }

    private fun pruneExpiredSeenLocked(nowMs: Long) {
        val iterator = seenPacketIds.entries.iterator()
        while (iterator.hasNext()) {
            val entry = iterator.next()
            if ((nowMs - entry.value) > packetTtlMs) {
                iterator.remove()
            }
        }
    }

    private fun trimSeenCacheLocked() {
        while (seenPacketIds.size > MAX_SEEN_PACKETS) {
            val oldestKey = seenPacketIds.entries.firstOrNull()?.key ?: break
            seenPacketIds.remove(oldestKey)
        }
    }

    companion object {
        const val DEFAULT_PACKET_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
        const val DEFAULT_MAX_HOPS = 5
        private const val MAX_SEEN_PACKETS = 256
    }
}

/**
 * Pure-Kotlin domain rules for SafeHer trusted contacts, community report category parity,
 * and mobile phone normalization so both UI and ViewModel share identical validation logic.
 */
object SafeHerDomainRules {
    const val MAX_TRUSTED_GUARDIANS = GuardianValidationRules.MAX_TRUSTED_GUARDIANS

    fun normalizePhoneDigits(phone: String): String =
        GuardianValidationRules.normalizePhoneDigits(phone)

    fun isDuplicateGuardianPhone(candidatePhone: String, existingPhones: List<String>): Boolean =
        GuardianValidationRules.isDuplicateGuardianPhone(candidatePhone, existingPhones)

    fun normalizeCommunityCategoryForFirestore(rawCategory: String): String =
        CommunityReportRules.normalizeCategory(rawCategory)

    fun normalizeSeverity(rawSeverity: String): String =
        CommunityReportRules.normalizeSeverity(rawSeverity)

    fun normalizeIncidentTriggerTypeForFirestore(rawTriggerType: String): String =
        FirebaseSchemaContract.normalizeIncidentTriggerType(rawTriggerType)

    fun normalizeIncidentDeliveryStatusForFirestore(rawStatus: String): String =
        FirebaseSchemaContract.normalizeIncidentDeliveryStatus(rawStatus)
}
