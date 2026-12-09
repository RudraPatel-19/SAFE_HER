package com.safeher.shared.emergency

import com.safeher.shared.firebase.FirebaseSchemaContract

/**
 * Explicit, honest lifecycle states for an emergency SOS record across Android, iOS,
 * and shared KMP logic.
 *
 * Critical reliability invariant:
 * - [SUBMITTED_TO_BACKEND] means SafeHer Cloud (Firestore) accepted the incident record.
 *   It does NOT mean an emergency contact or 112/911 responder received or read an alert.
 * - [DELIVERY_CONFIRMED] is reached ONLY after an explicit external alert handoff
 *   (e.g., user-initiated emergency SMS/dialer dispatch or confirmed recipient receipt).
 */
enum class EmergencyDeliveryState(
    val displayLabel: String,
    val detailText: String
) {
    CREATED(
        displayLabel = "Created",
        detailText = "Emergency event initialized on device."
    ),
    STORED_LOCALLY(
        displayLabel = "Stored Locally",
        detailText = "Saved durably to local encrypted/offline queue."
    ),
    PENDING_SYNC(
        displayLabel = "Pending Cloud Sync",
        detailText = "Queued locally; waiting for network connectivity and valid cloud session."
    ),
    SUBMITTED_TO_BACKEND(
        displayLabel = "Submitted to Cloud Backup",
        detailText = "Accepted by SafeHer Cloud. Does not confirm SMS or emergency responder receipt."
    ),
    DELIVERY_CONFIRMED(
        displayLabel = "Alert Handoff Confirmed",
        detailText = "Emergency alert handed off via SMS/dialer or confirmed by recipient."
    ),
    DELIVERY_FAILED(
        displayLabel = "Sync / Delivery Failed",
        detailText = "Cloud sync or alert handoff failed; emergency remains stored locally for retry."
    ),
    CANCELLED(
        displayLabel = "Cancelled / Resolved",
        detailText = "Emergency deactivated after verified confirmation."
    );

    val isTerminal: Boolean
        get() = this == CANCELLED

    val isBackendAccepted: Boolean
        get() = this == SUBMITTED_TO_BACKEND || this == DELIVERY_CONFIRMED

    val isRecipientDeliveryConfirmed: Boolean
        get() = this == DELIVERY_CONFIRMED

    /**
     * Maps the richer client-side lifecycle state to the strict Firestore `deliveryStatus`
     * allowlist enforced by `firestore.rules`.
     */
    fun toFirestoreDeliveryStatus(meshRelayed: Boolean = false): String {
        val raw = when (this) {
            CREATED, STORED_LOCALLY, PENDING_SYNC, DELIVERY_FAILED ->
                if (meshRelayed) "RELAYED_MESH" else "QUEUED_OFFLINE"
            SUBMITTED_TO_BACKEND, CANCELLED -> "SYNCED_CLOUD"
            DELIVERY_CONFIRMED -> "DELIVERED"
        }
        return FirebaseSchemaContract.normalizeIncidentDeliveryStatus(raw)
    }
}

sealed interface EmergencyDeliveryEvent {
    data object SavedToLocalQueue : EmergencyDeliveryEvent
    data object QueuedForBackgroundSync : EmergencyDeliveryEvent
    data object BackendAccepted : EmergencyDeliveryEvent
    data object ExternalAlertHandoffConfirmed : EmergencyDeliveryEvent
    data class Failed(val reason: String) : EmergencyDeliveryEvent
    data object CancelledAfterVerification : EmergencyDeliveryEvent
}

object EmergencyDeliveryLifecycle {
    /**
     * Pure deterministic state transition function.
     * - Once [EmergencyDeliveryState.CANCELLED], non-cancel events cannot revive the record.
     * - [EmergencyDeliveryEvent.BackendAccepted] never skips to [EmergencyDeliveryState.DELIVERY_CONFIRMED].
     * - If external handoff was already confirmed, a later backend sync completion does not downgrade it.
     */
    fun transition(
        current: EmergencyDeliveryState,
        event: EmergencyDeliveryEvent
    ): EmergencyDeliveryState {
        if (current == EmergencyDeliveryState.CANCELLED) {
            return EmergencyDeliveryState.CANCELLED
        }
        return when (event) {
            EmergencyDeliveryEvent.SavedToLocalQueue ->
                if (current == EmergencyDeliveryState.CREATED) {
                    EmergencyDeliveryState.STORED_LOCALLY
                } else {
                    current
                }
            EmergencyDeliveryEvent.QueuedForBackgroundSync ->
                when (current) {
                    EmergencyDeliveryState.CREATED,
                    EmergencyDeliveryState.STORED_LOCALLY,
                    EmergencyDeliveryState.DELIVERY_FAILED -> EmergencyDeliveryState.PENDING_SYNC
                    else -> current
                }
            EmergencyDeliveryEvent.BackendAccepted ->
                if (current == EmergencyDeliveryState.DELIVERY_CONFIRMED) {
                    EmergencyDeliveryState.DELIVERY_CONFIRMED
                } else {
                    EmergencyDeliveryState.SUBMITTED_TO_BACKEND
                }
            EmergencyDeliveryEvent.ExternalAlertHandoffConfirmed ->
                EmergencyDeliveryState.DELIVERY_CONFIRMED
            is EmergencyDeliveryEvent.Failed ->
                if (current == EmergencyDeliveryState.DELIVERY_CONFIRMED) {
                    EmergencyDeliveryState.DELIVERY_CONFIRMED
                } else {
                    EmergencyDeliveryState.DELIVERY_FAILED
                }
            EmergencyDeliveryEvent.CancelledAfterVerification ->
                EmergencyDeliveryState.CANCELLED
        }
    }
}
