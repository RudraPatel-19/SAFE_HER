package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val dob: String = "",
    val address: String = "",
    val bloodGroup: String = "",
    val medicalNotes: String = "",
    val photoUri: String = "",
    val language: String = "en",
    val twoFactorEnabled: Boolean = false,
    val volunteerMode: Boolean = false,
    val shakeSosEnabled: Boolean = true,
    val silentSosDefault: Boolean = false,
    val autoAudioRecord: Boolean = true,
    val trustedDevicesCount: Long = 1L,
    val authProvider: String = "password",
    val linkedProviders: List<String> = emptyList(),
    val profileCompleted: Boolean = false,
    val accountStatus: String = "ACTIVE",
    val isPrivateRelayEmail: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TrustedGuardian(
    @DocumentId val id: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val guardianUid: String = "",
    val relation: String = "Family",
    val priority: Long = 1L,
    val verified: Boolean = false,
    val liveShareEnabled: Boolean = true,
    val inviteStatus: String = "INVITED",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SosIncident(
    @DocumentId val id: String = "",
    val triggerType: String = "BUTTON",
    val status: String = "ACTIVE",
    val silentMode: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "Location unavailable",
    val deliveryStatus: String = "SYNCED_CLOUD",
    val meshHops: Long = 0L,
    val aiSummary: String = "",
    val audioEvidenceId: String = "",
    val notes: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SafeJourneyRecord(
    @DocumentId val id: String = "",
    val originLabel: String = "",
    val destinationLabel: String = "",
    val routeType: String = "SAFEST_LIT",
    val etaMinutes: Long = 20L,
    val checkInMinutes: Long = 5L,
    val status: String = "ACTIVE",
    val sharedWithGuardians: Boolean = true,
    val autoSosEnabled: Boolean = true,
    val missedCheckIns: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val safetyScore: Int
        get() {
            val base = when (routeType) {
                "SAFEST_LIT" -> 92
                "BALANCED" -> 86
                "SHORTEST" -> 79
                "FASTEST" -> 76
                else -> 88
            }
            return (base - (missedCheckIns.toInt() * 6)).coerceIn(50, 98)
        }
}

@Keep
@IgnoreExtraProperties
data class EvidenceMetadata(
    @DocumentId val id: String = "",
    val mediaType: String = "AUDIO",
    val title: String = "",
    val encrypted: Boolean = true,
    val checksum: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "",
    val localFileName: String = "",
    val storageUrl: String = "",
    val incidentId: String = "",
    val durationSec: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityReport(
    @DocumentId val id: String = "",
    val authorUid: String = "",
    val visibility: String = "COMMUNITY",
    val anonymous: Boolean = false,
    val reporterLabel: String = "SafeHer Member",
    val category: String = "UNSAFE_LOCATION",
    val severity: String = "MEDIUM",
    val locationLabel: String = "",
    val mapX: Double = 0.5,
    val mapY: Double = 0.5,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val hasRealCoordinates: Boolean = false,
    val description: String = "",
    val hasEvidencePhoto: Boolean = false,
    val mediaUrl: String = "",
    val status: String = "OPEN",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class VolunteerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val visibility: String = "PUBLIC",
    val displayName: String = "",
    val areaLabel: String = "",
    val available: Boolean = true,
    val radiusKm: Long = 5L,
    val skills: String = "First Response & Safe Escort",
    val verificationStatus: String = "SELF_REGISTERED",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationSharingEnabled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiveLocationShare(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val ownerName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val accuracyMeters: Double = -1.0,
    val locationLabel: String = "",
    val sharedWithEmails: List<String> = emptyList(),
    val sharedWithUids: List<String> = emptyList(),
    val active: Boolean = true,
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityAssistanceRequest(
    @DocumentId val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val volunteerUid: String = "",
    val volunteerName: String = "",
    val message: String = "",
    val locationLabel: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val status: String = "PENDING", // PENDING | ACCEPTED | DECLINED | RESOLVED | CANCELLED
    val expiresAtMs: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CommunityReportFlagRecord(
    @DocumentId val id: String = "",
    val uid: String = "",
    val reportId: String = "",
    val reason: String = "INACCURATE", // INACCURATE | SPAM | ABUSIVE | DUPLICATE | RESOLVED_ON_SITE
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserNotificationRecord(
    @DocumentId val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "SAFETY", // SOS | LOCATION_SHARE | ASSISTANCE_REQUEST | COMMUNITY | SYSTEM | SAFETY
    val status: String = "CREATED",  // CREATED | QUEUED | SENT_TO_PROVIDER | DELIVERED | ACKNOWLEDGED | FAILED | EXPIRED
    val incidentId: String = "",
    val requestId: String = "",
    val failureReason: String = "",
    val read: Boolean = false,
    @ServerTimestamp val acknowledgedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FcmTokenRecord(
    @DocumentId val id: String = "",
    val token: String = "",
    val platform: String = "ANDROID",
    val deviceId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmergencyLocationPayload(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val label: String = "Location unavailable",
    val available: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class EmergencyEventRecord(
    @DocumentId val id: String = "",
    val incidentId: String = "",
    val incidentToken: String = "",
    val userId: String = "",
    val emergencyType: String = "NORMAL",      // NORMAL | DURESS
    val status: String = "ACTIVE",             // ACTIVE | RESOLVED | CANCELLED
    val lifecycleStatus: String = "CREATED",   // CREATED | PROCESSING | NOTIFICATION_SENT | ACKNOWLEDGED | RESPONDING | RESOLVED | CANCELLED | FAILED
    val authorizedRecipientUids: List<String> = emptyList(),
    val location: EmergencyLocationPayload = EmergencyLocationPayload(),
    val locationAccuracy: Double = -1.0,
    val relayStatus: String = "NONE",          // NONE | QUEUED_OFFLINE | ADVERTISING_BLE | RELAYED | SYNCED
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmergencyAcknowledgmentRecord(
    @DocumentId val id: String = "",
    val responderUid: String = "",
    val responderName: String = "",
    val responseStatus: String = "ACKNOWLEDGED", // ACKNOWLEDGED | RESPONDING
    val note: String = "",
    @ServerTimestamp val acknowledgedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class EmergencyRelayLogRecord(
    @DocumentId val id: String = "",
    val incidentId: String = "",
    val relayUserId: String = "",
    val relayDeviceReference: String = "",
    val relayStatus: String = "DETECTED", // DETECTED | ACCEPTED | FORWARDED | SYNCED_CLOUD
    val hopCount: Long = 0L,
    @ServerTimestamp val receivedAt: Timestamp? = null,
    @ServerTimestamp val forwardedAt: Timestamp? = null
)
