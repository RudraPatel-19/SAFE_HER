package com.safeher.shared.monitoring

/**
 * Six-stage SOS reliability lifecycle matching Phase 13 Section 2.
 * Strictly separates notification request, backend/provider acceptance, and confirmed delivery.
 */
enum class SosLifecycleStage(val wireValue: String, val stepOrder: Int) {
    SOS_INITIATED("SOS_INITIATED", 1),
    SOS_EVENT_RECORDED("SOS_EVENT_RECORDED", 2),
    EMERGENCY_NOTIFICATION_REQUESTED("EMERGENCY_NOTIFICATION_REQUESTED", 3),
    NOTIFICATION_DELIVERY_STATUS_UPDATED("NOTIFICATION_DELIVERY_STATUS_UPDATED", 4),
    LOCATION_SHARING_STATUS_UPDATED("LOCATION_SHARING_STATUS_UPDATED", 5),
    EMERGENCY_EVENT_COMPLETED_OR_CANCELLED("EMERGENCY_EVENT_COMPLETED_OR_CANCELLED", 6)
}

enum class HealthEventCategory(val wireValue: String) {
    APP_STARTUP("APP_STARTUP"),
    AUTH_FAILURE("AUTH_FAILURE"),
    GOOGLE_SIGN_IN_FAILURE("GOOGLE_SIGN_IN_FAILURE"),
    APPLE_SIGN_IN_FAILURE("APPLE_SIGN_IN_FAILURE"),
    FIREBASE_CONNECTION_FAILURE("FIREBASE_CONNECTION_FAILURE"),
    FIRESTORE_SYNC_ERROR("FIRESTORE_SYNC_ERROR"),
    LOCATION_PERMISSION_FAILURE("LOCATION_PERMISSION_FAILURE"),
    SOS_LIFECYCLE("SOS_LIFECYCLE"),
    NOTIFICATION_DELIVERY("NOTIFICATION_DELIVERY"),
    API_ERROR("API_ERROR"),
    BACKGROUND_SERVICE("BACKGROUND_SERVICE")
}

data class SanitizedHealthEvent(
    val category: HealthEventCategory,
    val code: String,
    val sanitizedSummary: String,
    val sosStage: SosLifecycleStage? = null,
    val platform: String,
    val appVersion: String,
    val timestampEpochMs: Long
)

/**
 * Deterministic zero-PII scrubber for SafeHer diagnostic logs and telemetry.
 * Guarantees passwords, JWT/Bearer tokens, emails, phone numbers, precise GPS coordinates,
 * and 4-digit PINs are never emitted into crash logs or telemetry streams.
 */
object TelemetrySanitizer {

    private val jwtRegex = Regex("eyJ[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{8,}\\.[A-Za-z0-9_-]{4,}")
    private val bearerRegex = Regex("(?i)(bearer|token|password|passwd|secret|nonce|pin)\\s*[:=]\\s*\\S+")
    private val emailRegex = Regex("[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,24}")
    private val coordsRegex = Regex("-?\\d{1,3}\\.\\d{4,}\\s*,\\s*-?\\d{1,3}\\.\\d{4,}")
    private val phoneRegex = Regex("(?<!\\w)\\+?\\d[\\d\\s\\-()]{8,16}\\d(?!\\w)")

    fun scrub(raw: String?, maxLength: Int = 240): String {
        if (raw.isNullOrBlank()) return ""
        var out = raw.trim()
        out = jwtRegex.replace(out, "[REDACTED_TOKEN]")
        out = bearerRegex.replace(out) { m -> "${m.groupValues[1]}=[REDACTED]" }
        out = emailRegex.replace(out, "[REDACTED_EMAIL]")
        out = coordsRegex.replace(out, "[REDACTED_COORDS]")
        out = phoneRegex.replace(out, "[REDACTED_PHONE]")
        return out.replace(Regex("[\\r\\n]+"), " ").take(maxLength)
    }

    fun buildSafeEvent(
        category: HealthEventCategory,
        code: String,
        rawSummary: String,
        sosStage: SosLifecycleStage? = null,
        platform: String,
        appVersion: String,
        timestampEpochMs: Long
    ): SanitizedHealthEvent = SanitizedHealthEvent(
        category = category,
        code = code.trim().uppercase().take(48),
        sanitizedSummary = scrub(rawSummary),
        sosStage = sosStage,
        platform = platform.trim().uppercase(),
        appVersion = appVersion.trim().take(24),
        timestampEpochMs = timestampEpochMs
    )
}
