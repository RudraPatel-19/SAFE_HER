package com.example.core

import com.example.data.local.OfflineSosPacketEntity
import java.util.UUID

/**
 * Validates GPS coordinates before attaching them to SOS packets, journeys, or Room breadcrumbs.
 * Rejects NaN, Infinite, out-of-range coordinates, and uninitialized Null Island (0.0, 0.0).
 */
object LocationValidator {
    fun isValidCoordinate(latitude: Double, longitude: Double): Boolean {
        if (latitude.isNaN() || longitude.isNaN() || latitude.isInfinite() || longitude.isInfinite()) {
            return false
        }
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) {
            return false
        }
        if (latitude == 0.0 && longitude == 0.0) {
            return false
        }
        return true
    }

    fun resolveSafeCoordinates(
        liveLat: Double?,
        liveLng: Double?,
        fallbackLat: Double?,
        fallbackLng: Double?,
        defaultLat: Double = 23.2156,
        defaultLng: Double = 72.6369
    ): Pair<Double, Double> {
        if (liveLat != null && liveLng != null && isValidCoordinate(liveLat, liveLng)) {
            return liveLat to liveLng
        }
        if (fallbackLat != null && fallbackLng != null && isValidCoordinate(fallbackLat, fallbackLng)) {
            return fallbackLat to fallbackLng
        }
        return defaultLat to defaultLng
    }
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
    const val MAX_TRUSTED_GUARDIANS = 5

    private val ALLOWED_FIRESTORE_CATEGORIES = setOf(
        "HARASSMENT",
        "UNSAFE_LOCATION",
        "POOR_LIGHTING",
        "SUSPICIOUS_ACTIVITY",
        "SAFE_HAVEN"
    )

    fun normalizePhoneDigits(phone: String): String = phone.filter { it.isDigit() }

    fun isDuplicateGuardianPhone(candidatePhone: String, existingPhones: List<String>): Boolean {
        val candidateDigits = normalizePhoneDigits(candidatePhone)
        if (candidateDigits.length < 3) return false
        val candidateTail = candidateDigits.takeLast(10)
        return existingPhones.any { existing ->
            val existingDigits = normalizePhoneDigits(existing)
            existingDigits.isNotEmpty() &&
                (existingDigits == candidateDigits ||
                    (candidateTail.length >= 7 && existingDigits.takeLast(10) == candidateTail))
        }
    }

    /**
     * Maps all 9 Reporting Hub UI category codes onto the exact 5 categories permitted by firestore.rules
     * so every report passes zero-trust server validation without weakening security rules.
     */
    fun normalizeCommunityCategoryForFirestore(rawCategory: String): String {
        val upper = rawCategory.trim().uppercase()
        if (upper in ALLOWED_FIRESTORE_CATEGORIES) return upper
        return when (upper) {
            "STALKING", "EYE_TEASING", "EVE_TEASING" -> "HARASSMENT"
            "UNSAFE_TAXI", "OTHER" -> "SUSPICIOUS_ACTIVITY"
            "MISSING_PERSON" -> "SAFE_HAVEN"
            else -> "SUSPICIOUS_ACTIVITY"
        }
    }

    fun normalizeSeverity(rawSeverity: String): String {
        return when (rawSeverity.trim().uppercase()) {
            "HIGH", "MEDIUM", "LOW" -> rawSeverity.trim().uppercase()
            else -> "MEDIUM"
        }
    }

    private val ALLOWED_FIRESTORE_TRIGGER_TYPES = setOf(
        "BUTTON",
        "SHAKE",
        "SILENT",
        "DURESS_PIN",
        "JOURNEY_ESCALATION",
        "VOICE",
        "VOICE_DISTRESS",
        "POWER_SHORTCUT",
        "TEST_MODE"
    )

    private val ALLOWED_FIRESTORE_DELIVERY_STATUSES = setOf(
        "QUEUED_OFFLINE",
        "RELAYED_MESH",
        "SYNCED_CLOUD",
        "DELIVERED"
    )

    /**
     * Normalizes all UI SOS trigger labels (e.g. HOME_BUTTON, COUNTDOWN_SOS, LONG_PRESS,
     * IMMEDIATE_OVERRIDE) onto the exact enum set enforced by firestore.rules isValidIncident().
     */
    fun normalizeIncidentTriggerTypeForFirestore(rawTriggerType: String): String {
        val upper = rawTriggerType.trim().uppercase()
        if (upper in ALLOWED_FIRESTORE_TRIGGER_TYPES) return upper
        return when (upper) {
            "HOME_BUTTON", "COUNTDOWN_SOS", "LONG_PRESS", "IMMEDIATE_OVERRIDE", "SOS_BUTTON" -> "BUTTON"
            "SILENT_SOS" -> "SILENT"
            "DURESS" -> "DURESS_PIN"
            else -> "BUTTON"
        }
    }

    fun normalizeIncidentDeliveryStatusForFirestore(rawStatus: String): String {
        val upper = rawStatus.trim().uppercase()
        return if (upper in ALLOWED_FIRESTORE_DELIVERY_STATUSES) upper else "QUEUED_OFFLINE"
    }
}
