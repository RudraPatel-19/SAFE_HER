package com.safeher.shared.emergency

import com.safeher.shared.firebase.FirebaseSchemaContract

/**
 * Shared emergency SOS & BLE 0xFE9A relay protocol constants and coordinate validation.
 */
object EmergencyWorkflowRules {
    const val BLE_SERVICE_UUID_16_BIT = "FE9A"
    const val BLE_FRAME_SIZE_BYTES = 18
    const val BLE_PROTOCOL_VERSION = 1
    const val MAX_RELAY_HOPS = 5
    const val DEFAULT_PACKET_TTL_MS = 6L * 60L * 60L * 1000L // 6 hours
    const val SOS_COUNTDOWN_SECONDS = 3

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

    fun normalizeTriggerType(raw: String): String =
        FirebaseSchemaContract.normalizeIncidentTriggerType(raw)

    fun normalizeDeliveryStatus(raw: String): String =
        FirebaseSchemaContract.normalizeIncidentDeliveryStatus(raw)

    fun canForwardRelay(hopCount: Int, createdAtMs: Long, nowMs: Long, ttlMs: Long = DEFAULT_PACKET_TTL_MS): Boolean {
        if (hopCount < 0 || hopCount >= MAX_RELAY_HOPS) return false
        return (nowMs - createdAtMs) in 0..ttlMs
    }
}
