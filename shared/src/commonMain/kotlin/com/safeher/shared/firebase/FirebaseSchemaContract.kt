package com.safeher.shared.firebase

/**
 * Single source of truth for SafeHer's shared Firebase Firestore schema constants and
 * server-rule allowlist normalizers across Android and iOS.
 */
object FirebaseSchemaContract {
    const val FIRESTORE_DATABASE_ID =
        "ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99"

    const val COLLECTION_USERS = "users"
    const val SUBCOLLECTION_GUARDIANS = "guardians"
    const val SUBCOLLECTION_INCIDENTS = "incidents"
    const val SUBCOLLECTION_JOURNEYS = "journeys"
    const val SUBCOLLECTION_EVIDENCE = "evidence"
    const val SUBCOLLECTION_USAGE = "usage"

    const val COLLECTION_EMERGENCY_EVENTS = "emergency_events"
    const val COLLECTION_EMERGENCY_RELAY_LOGS = "emergency_relay_logs"
    const val COLLECTION_COMMUNITY_REPORTS = "community_reports"
    const val COLLECTION_VOLUNTEERS = "volunteers"

    val ALLOWED_INCIDENT_TRIGGER_TYPES: Set<String> = setOf(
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

    val ALLOWED_INCIDENT_DELIVERY_STATUSES: Set<String> = setOf(
        "QUEUED_OFFLINE",
        "RELAYED_MESH",
        "SYNCED_CLOUD",
        "DELIVERED"
    )

    val ALLOWED_COMMUNITY_CATEGORIES: Set<String> = setOf(
        "HARASSMENT",
        "UNSAFE_LOCATION",
        "POOR_LIGHTING",
        "SUSPICIOUS_ACTIVITY",
        "SAFE_HAVEN"
    )

    val ALLOWED_SEVERITIES: Set<String> = setOf("HIGH", "MEDIUM", "LOW")

    /**
     * Produces a Firestore-safe deterministic document ID for idempotent offline sync.
     */
    fun sanitizeDeterministicDocId(rawId: String): String {
        val cleaned = rawId.trim()
            .replace(Regex("[^A-Za-z0-9_\\-]+"), "_")
            .trim('_')
            .take(96)
        return cleaned.ifBlank { "doc_fallback" }
    }

    fun normalizeIncidentTriggerType(rawTriggerType: String): String {
        val upper = rawTriggerType.trim().uppercase()
        if (upper in ALLOWED_INCIDENT_TRIGGER_TYPES) return upper
        return when (upper) {
            "HOME_BUTTON", "COUNTDOWN_SOS", "LONG_PRESS", "IMMEDIATE_OVERRIDE", "SOS_BUTTON" -> "BUTTON"
            "SILENT_SOS" -> "SILENT"
            "DURESS" -> "DURESS_PIN"
            else -> "BUTTON"
        }
    }

    fun normalizeIncidentDeliveryStatus(rawStatus: String): String {
        val upper = rawStatus.trim().uppercase()
        return if (upper in ALLOWED_INCIDENT_DELIVERY_STATUSES) upper else "QUEUED_OFFLINE"
    }

    fun normalizeCommunityCategory(rawCategory: String): String {
        val upper = rawCategory.trim().uppercase()
        if (upper in ALLOWED_COMMUNITY_CATEGORIES) return upper
        return when (upper) {
            "STALKING", "EYE_TEASING", "EVE_TEASING" -> "HARASSMENT"
            "UNSAFE_TAXI", "OTHER" -> "SUSPICIOUS_ACTIVITY"
            "MISSING_PERSON" -> "SAFE_HAVEN"
            else -> "SUSPICIOUS_ACTIVITY"
        }
    }

    fun normalizeSeverity(rawSeverity: String): String {
        val upper = rawSeverity.trim().uppercase()
        return if (upper in ALLOWED_SEVERITIES) upper else "MEDIUM"
    }
}
