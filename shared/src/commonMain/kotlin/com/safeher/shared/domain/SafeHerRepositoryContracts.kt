package com.safeher.shared.domain

import com.safeher.shared.core.AppResult

/**
 * Explicit GPS fix quality state so UI never conflates current GPS, stale last-known GPS, and unavailable GPS.
 */
enum class LocationFixState(val displayLabel: String) {
    CURRENT("Live GPS"),
    LAST_KNOWN("Last Known GPS"),
    UNAVAILABLE("Location Unavailable"),
    PERMISSION_DENIED("Location Permission Denied"),
    GPS_DISABLED("GPS Disabled"),
    TIMEOUT("GPS Fix Timed Out");

    val hasUsableCoordinates: Boolean
        get() = this == CURRENT || this == LAST_KNOWN
}

data class SharedLocationFix(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Double,
    val timestampMs: Long,
    val fixState: LocationFixState,
    val addressLabel: String = ""
) {
    val isValid: Boolean
        get() = fixState.hasUsableCoordinates &&
            !latitude.isNaN() && !longitude.isNaN() &&
            latitude in -90.0..90.0 && longitude in -180.0..180.0 &&
            !(latitude == 0.0 && longitude == 0.0)

    companion object {
        fun unavailable(state: LocationFixState = LocationFixState.UNAVAILABLE): SharedLocationFix =
            SharedLocationFix(
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = -1.0,
                timestampMs = 0L,
                fixState = state,
                addressLabel = state.displayLabel
            )
    }
}

enum class SharedPlaceCategory(val wireValue: String, val displayLabel: String) {
    POLICE("POLICE", "Police Station"),
    HOSPITAL("HOSPITAL", "Hospital"),
    FIRE_STATION("FIRE_STATION", "Fire Station"),
    PHARMACY("PHARMACY", "Pharmacy"),
    EMERGENCY_MEDICAL("EMERGENCY_MEDICAL", "Emergency Medical"),
    SAFE_HAVEN("SAFE_HAVEN", "Safe Haven")
}

enum class SharedRouteMode(val wireValue: String, val displayLabel: String) {
    DRIVING("DRIVING", "Driving (Road Network)"),
    WALKING("WALKING", "Walking"),
    CYCLING("CYCLING", "Cycling")
}

/**
 * Classification of heatmap records so unverified community reports are never labeled as confirmed crimes.
 */
enum class HeatmapSourceType(val wireValue: String, val displayLabel: String) {
    COMMUNITY_UNVERIFIED("COMMUNITY_UNVERIFIED", "Community Reported (Unverified)"),
    COMMUNITY_REVIEWED("COMMUNITY_REVIEWED", "Reviewed Community Report"),
    ACTIVE_EMERGENCY("ACTIVE_EMERGENCY", "Active Emergency Incident"),
    SAFE_HAVEN("SAFE_HAVEN", "Community Safe Haven")
}

data class SharedHeatmapPoint(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val intensity: Double,
    val category: String,
    val severity: String,
    val sourceType: HeatmapSourceType,
    val timestampMs: Long,
    val radiusMeters: Double
)

/**
 * Shared repository/gateway interfaces separating domain logic from platform & Firebase implementations.
 */
interface SafeHerLocationGateway {
    fun currentLocationSnapshot(): SharedLocationFix
    suspend fun requestFreshFix(timeoutMs: Long = 6_000L): AppResult<SharedLocationFix>
}

interface SafeHerNotificationGateway {
    suspend fun registerDeviceToken(uid: String, token: String, platform: String): AppResult<Unit>
    suspend fun removeDeviceToken(uid: String, token: String): AppResult<Unit>
    suspend fun acknowledgeNotification(uid: String, notificationId: String): AppResult<Unit>
}
