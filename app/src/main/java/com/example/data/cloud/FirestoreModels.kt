package com.example.data.cloud

import androidx.annotation.Keep
import com.google.firebase.Timestamp

@Keep
data class UserProfile(
    val id: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class TrustedGuardian(
    val id: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    val guardianUid: String = "",
    val relation: String = "Family",
    val priority: Long = 1L,
    val verified: Boolean = false,
    val liveShareEnabled: Boolean = true,
    val inviteStatus: String = "INVITED",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class SosIncident(
    val id: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class SafeJourneyRecord(
    val id: String = "",
    val originLabel: String = "",
    val destinationLabel: String = "",
    val routeType: String = "SAFEST_LIT",
    val etaMinutes: Long = 20L,
    val checkInMinutes: Long = 5L,
    val status: String = "ACTIVE",
    val sharedWithGuardians: Boolean = true,
    val autoSosEnabled: Boolean = true,
    val missedCheckIns: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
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
data class EvidenceMetadata(
    val id: String = "",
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
    val fileSizeBytes: Long = 0L,
    val encryptionMode: String = "DEVICE_KEYSTORE_AES256_GCM",
    val pointCount: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class CommunityReport(
    val id: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class VolunteerProfile(
    val id: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class LiveLocationShare(
    val id: String = "",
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
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class CommunityAssistanceRequest(
    val id: String = "",
    val requesterUid: String = "",
    val requesterName: String = "",
    val volunteerUid: String = "",
    val volunteerName: String = "",
    val message: String = "",
    val locationLabel: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val status: String = "PENDING",
    val expiresAtMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class CommunityReportFlagRecord(
    val id: String = "",
    val uid: String = "",
    val reportId: String = "",
    val reason: String = "INACCURATE",
    val details: String = "",
    val createdAt: Timestamp? = null
)

@Keep
data class UserNotificationRecord(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "SAFETY",
    val status: String = "CREATED",
    val incidentId: String = "",
    val requestId: String = "",
    val failureReason: String = "",
    val read: Boolean = false,
    val acknowledgedAt: Timestamp? = null,
    val createdAt: Timestamp? = null
)

@Keep
data class FcmTokenRecord(
    val id: String = "",
    val token: String = "",
    val platform: String = "ANDROID",
    val deviceId: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class EmergencyLocationPayload(
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val label: String = "Location unavailable",
    val available: Boolean = false
)

@Keep
data class EmergencyEventRecord(
    val id: String = "",
    val incidentId: String = "",
    val incidentToken: String = "",
    val userId: String = "",
    val emergencyType: String = "NORMAL",
    val status: String = "ACTIVE",
    val lifecycleStatus: String = "CREATED",
    val authorizedRecipientUids: List<String> = emptyList(),
    val location: EmergencyLocationPayload = EmergencyLocationPayload(),
    val locationAccuracy: Double = -1.0,
    val relayStatus: String = "NONE",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
data class EmergencyAcknowledgmentRecord(
    val id: String = "",
    val responderUid: String = "",
    val responderName: String = "",
    val responseStatus: String = "ACKNOWLEDGED",
    val note: String = "",
    val acknowledgedAt: Timestamp? = null
)

@Keep
data class EmergencyRelayLogRecord(
    val id: String = "",
    val incidentId: String = "",
    val relayUserId: String = "",
    val relayDeviceReference: String = "",
    val relayStatus: String = "DETECTED",
    val hopCount: Long = 0L,
    val receivedAt: Timestamp? = null,
    val forwardedAt: Timestamp? = null
)

@Keep
data class SafetyAreaRecord(
    val id: String = "",
    val areaId: String = "",
    val visibility: String = "COMMUNITY",
    val name: String = "",
    val centerLat: Double = 0.0,
    val centerLng: Double = 0.0,
    val radiusMeters: Double = 500.0,
    val verified: Boolean = false,
    val dataSampleCount: Long = 0L,
    val verifiedSafePlacesCount: Long = 0L,
    val emergencyServicesCount: Long = 0L,
    val recentReportsCount: Long = 0L,
    val highSeverityReportsCount: Long = 0L,
    val confidenceLevel: String = "INSUFFICIENT",
    val baselineScore: Long? = null,
    val source: String = "SUPABASE_AGGREGATE",
    val updatedAt: Timestamp? = null
)

@Keep
data class VerifiedSafePlaceRecord(
    val id: String = "",
    val placeId: String = "",
    val visibility: String = "PUBLIC",
    val verified: Boolean = false,
    val name: String = "",
    val category: String = "VERIFIED_SAFE_PLACE",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String = "",
    val phone: String = "",
    val open24x7: Boolean = true,
    val updatedAt: Timestamp? = null
)
