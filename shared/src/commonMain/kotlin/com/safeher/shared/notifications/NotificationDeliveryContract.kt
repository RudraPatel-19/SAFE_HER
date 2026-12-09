package com.safeher.shared.notifications

/**
 * Explicit server-backed push notification delivery lifecycle.
 * Strictly separates Firestore record creation and FCM/APNs provider handoff from confirmed recipient delivery.
 */
enum class NotificationDeliveryStatus(val wireValue: String, val displayLabel: String) {
    CREATED("CREATED", "Created"),
    QUEUED("QUEUED", "Queued for Dispatch"),
    SENT_TO_PROVIDER("SENT_TO_PROVIDER", "Sent to Push Provider"),
    DELIVERED("DELIVERED", "Delivered to Device"),
    ACKNOWLEDGED("ACKNOWLEDGED", "Acknowledged by Recipient"),
    FAILED("FAILED", "Delivery Failed"),
    EXPIRED("EXPIRED", "Expired");

    val isSentOrBeyond: Boolean
        get() = this == SENT_TO_PROVIDER || this == DELIVERED || this == ACKNOWLEDGED

    val isDeliveredToRecipient: Boolean
        get() = this == DELIVERED || this == ACKNOWLEDGED

    val isTerminal: Boolean
        get() = this == ACKNOWLEDGED || this == FAILED || this == EXPIRED

    companion object {
        val ALLOWED_WIRE_VALUES: Set<String> = entries.map { it.wireValue }.toSet()

        fun fromWire(raw: String?): NotificationDeliveryStatus {
            val normalized = raw?.trim()?.uppercase() ?: return CREATED
            return entries.firstOrNull { it.wireValue == normalized } ?: CREATED
        }
    }
}

enum class NotificationCategory(val wireValue: String) {
    SOS_ALERT("SOS_ALERT"),
    SOS_UPDATE("SOS_UPDATE"),
    ASSISTANCE_REQUEST("ASSISTANCE_REQUEST"),
    ASSISTANCE_UPDATE("ASSISTANCE_UPDATE"),
    LOCATION_SHARE("LOCATION_SHARE"),
    BLE_RELAY_MATCH("BLE_RELAY_MATCH"),
    SAFETY_ALERT("SAFETY_ALERT");

    companion object {
        val ALLOWED_WIRE_VALUES: Set<String> = entries.map { it.wireValue }.toSet()

        fun fromWire(raw: String?): NotificationCategory {
            val normalized = raw?.trim()?.uppercase() ?: return SAFETY_ALERT
            return entries.firstOrNull { it.wireValue == normalized } ?: SAFETY_ALERT
        }
    }
}
