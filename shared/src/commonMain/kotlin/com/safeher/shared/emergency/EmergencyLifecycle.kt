package com.safeher.shared.emergency

/**
 * Complete, honest SOS emergency lifecycle states shared across Android, iOS, and Cloud Functions.
 * Never equates a local save or Firestore write with a delivered notification or physical responder dispatch.
 */
enum class EmergencyLifecycleStatus(val wireValue: String, val displayLabel: String) {
    CREATED("CREATED", "SOS Created"),
    PROCESSING("PROCESSING", "Processing Alert"),
    NOTIFICATION_SENT("NOTIFICATION_SENT", "Notification Sent to Provider"),
    ACKNOWLEDGED("ACKNOWLEDGED", "Acknowledged by Contact"),
    RESPONDING("RESPONDING", "Contact Responding"),
    RESOLVED("RESOLVED", "Resolved"),
    CANCELLED("CANCELLED", "Cancelled"),
    FAILED("FAILED", "Delivery Failed");

    val isTerminal: Boolean
        get() = this == RESOLVED || this == CANCELLED

    companion object {
        val ALL_WIRE_VALUES: Set<String> = entries.map { it.wireValue }.toSet()

        fun fromWire(raw: String?): EmergencyLifecycleStatus {
            val upper = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull { it.wireValue == upper } ?: CREATED
        }

        /**
         * Enforces valid state transitions so terminal emergencies cannot be silently reopened
         * and status cannot regress from ACKNOWLEDGED/RESPONDING back to CREATED.
         */
        fun isValidTransition(
            from: EmergencyLifecycleStatus,
            to: EmergencyLifecycleStatus
        ): Boolean {
            if (from == to) return true
            if (from.isTerminal) return false
            return when (from) {
                CREATED -> to in setOf(PROCESSING, NOTIFICATION_SENT, ACKNOWLEDGED, RESOLVED, CANCELLED, FAILED)
                PROCESSING -> to in setOf(NOTIFICATION_SENT, ACKNOWLEDGED, RESPONDING, RESOLVED, CANCELLED, FAILED)
                NOTIFICATION_SENT -> to in setOf(ACKNOWLEDGED, RESPONDING, RESOLVED, CANCELLED, FAILED)
                ACKNOWLEDGED -> to in setOf(RESPONDING, RESOLVED, CANCELLED)
                RESPONDING -> to in setOf(RESOLVED, CANCELLED)
                FAILED -> to in setOf(PROCESSING, NOTIFICATION_SENT, ACKNOWLEDGED, RESOLVED, CANCELLED)
                RESOLVED, CANCELLED -> false
            }
        }
    }
}

/**
 * Honest 6-stage offline-aware delivery progression for SOS events.
 * Explicitly prevents displaying "SOS delivered" when an event is only saved locally.
 */
enum class OfflineSosDeliveryStage(val wireValue: String, val userLabel: String) {
    CREATED_LOCALLY("CREATED_LOCALLY", "SOS created locally on device"),
    WAITING_FOR_NETWORK("WAITING_FOR_NETWORK", "Waiting for internet (not yet sent to remote contacts)"),
    SUBMITTED_TO_BACKEND("SUBMITTED_TO_BACKEND", "Submitted to SafeHer cloud backend"),
    NOTIFICATION_ACCEPTED_BY_PROVIDER("NOTIFICATION_ACCEPTED_BY_PROVIDER", "Push notification accepted by provider"),
    RECIPIENT_ACKNOWLEDGED("RECIPIENT_ACKNOWLEDGED", "Acknowledged by trusted contact"),
    RESOLVED("RESOLVED", "Emergency resolved");

    val hasReachedRemoteContacts: Boolean
        get() = this == NOTIFICATION_ACCEPTED_BY_PROVIDER || this == RECIPIENT_ACKNOWLEDGED || this == RESOLVED
}

/**
 * Validated recipient acknowledgment record for an emergency incident.
 */
data class EmergencyAcknowledgmentSummary(
    val responderUid: String,
    val responderName: String,
    val responseStatus: String, // ACKNOWLEDGED | RESPONDING
    val note: String = "",
    val acknowledgedAtMs: Long = 0L
)
