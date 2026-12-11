package com.example.data.supabase

import com.example.data.cloud.CommunityAssistanceRequest
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyAcknowledgmentRecord
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.EmergencyLocationPayload
import com.example.data.cloud.EmergencyRelayLogRecord
import com.example.data.cloud.EvidenceMetadata
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.SafetyAreaRecord
import com.example.data.cloud.SosIncident
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserNotificationRecord
import com.example.data.cloud.UserProfile
import com.example.data.cloud.VerifiedSafePlaceRecord
import com.example.data.cloud.VolunteerProfile
import com.google.firebase.Timestamp
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.time.Instant
import java.util.Date

internal object SupabaseTables {
    const val USER_PROFILES = "user_profiles"
    const val GUARDIANS = "guardians"
    const val SOS_INCIDENTS = "sos_incidents"
    const val SAFE_JOURNEYS = "safe_journeys"
    const val EVIDENCE_METADATA = "evidence_metadata"
    const val COMMUNITY_REPORTS = "community_reports"
    const val COMMUNITY_REPORT_CONFIRMATIONS = "community_report_confirmations"
    const val COMMUNITY_REPORT_FLAGS = "community_report_flags"
    const val SAFETY_AREAS = "safety_areas"
    const val VERIFIED_SAFE_PLACES = "verified_safe_places"
    const val VOLUNTEER_PROFILES = "volunteer_profiles"
    const val EMERGENCY_EVENTS = "emergency_events"
    const val EMERGENCY_ACKNOWLEDGMENTS = "emergency_acknowledgments"
    const val EMERGENCY_RELAY_LOGS = "emergency_relay_logs"
    const val LIVE_LOCATION_SHARES = "live_location_shares"
    const val COMMUNITY_ASSISTANCE_REQUESTS = "community_assistance_requests"
    const val USER_NOTIFICATIONS = "user_notifications"
    const val FCM_TOKENS = "fcm_tokens"
    const val USER_FEEDBACK = "user_feedback"
}

internal fun parseIsoTimestamp(raw: String?): Timestamp? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val instant = Instant.parse(raw)
        Timestamp(Date.from(instant))
    }.getOrNull()
}

internal fun nowIsoUtc(): String = Instant.now().toString()

@Serializable
data class UserProfileRow(
    @SerialName("user_id") val userId: String = "",
    @SerialName("full_name") val fullName: String = "",
    val email: String = "",
    val phone: String = "",
    val dob: String = "",
    val address: String = "",
    @SerialName("blood_group") val bloodGroup: String = "",
    @SerialName("medical_notes") val medicalNotes: String = "",
    @SerialName("photo_uri") val photoUri: String = "",
    val language: String = "en",
    @SerialName("two_factor_enabled") val twoFactorEnabled: Boolean = false,
    @SerialName("volunteer_mode") val volunteerMode: Boolean = false,
    @SerialName("shake_sos_enabled") val shakeSosEnabled: Boolean = true,
    @SerialName("silent_sos_default") val silentSosDefault: Boolean = false,
    @SerialName("auto_audio_record") val autoAudioRecord: Boolean = true,
    @SerialName("trusted_devices_count") val trustedDevicesCount: Int = 1,
    @SerialName("auth_provider") val authProvider: String = "password",
    @SerialName("linked_providers") val linkedProviders: List<String> = emptyList(),
    @SerialName("profile_completed") val profileCompleted: Boolean = false,
    @SerialName("account_status") val accountStatus: String = "ACTIVE",
    @SerialName("is_private_relay_email") val isPrivateRelayEmail: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun UserProfileRow.toDomain(): UserProfile = UserProfile(
    id = userId,
    userId = userId,
    fullName = fullName,
    email = email,
    phone = phone,
    dob = dob,
    address = address,
    bloodGroup = bloodGroup,
    medicalNotes = medicalNotes,
    photoUri = photoUri,
    language = language,
    twoFactorEnabled = twoFactorEnabled,
    volunteerMode = volunteerMode,
    shakeSosEnabled = shakeSosEnabled,
    silentSosDefault = silentSosDefault,
    autoAudioRecord = autoAudioRecord,
    trustedDevicesCount = trustedDevicesCount.toLong().coerceAtLeast(1L),
    authProvider = authProvider,
    linkedProviders = linkedProviders,
    profileCompleted = profileCompleted,
    accountStatus = accountStatus,
    isPrivateRelayEmail = isPrivateRelayEmail,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

fun UserProfile.toSupabaseRow(): UserProfileRow = UserProfileRow(
    userId = userId.ifBlank { id },
    fullName = fullName,
    email = email,
    phone = phone,
    dob = dob,
    address = address,
    bloodGroup = bloodGroup,
    medicalNotes = medicalNotes,
    photoUri = photoUri,
    language = language,
    twoFactorEnabled = twoFactorEnabled,
    volunteerMode = volunteerMode,
    shakeSosEnabled = shakeSosEnabled,
    silentSosDefault = silentSosDefault,
    autoAudioRecord = autoAudioRecord,
    trustedDevicesCount = trustedDevicesCount.toInt().coerceAtLeast(1),
    authProvider = authProvider,
    linkedProviders = linkedProviders,
    profileCompleted = profileCompleted,
    accountStatus = accountStatus,
    isPrivateRelayEmail = isPrivateRelayEmail,
    updatedAt = nowIsoUtc()
)

@Serializable
data class GuardianRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val name: String = "",
    val phone: String = "",
    val email: String = "",
    @SerialName("guardian_uid") val guardianUid: String = "",
    val relation: String = "Family",
    val priority: Int = 1,
    val verified: Boolean = false,
    @SerialName("live_share_enabled") val liveShareEnabled: Boolean = true,
    @SerialName("invite_status") val inviteStatus: String = "INVITED",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun GuardianRow.toDomain(): TrustedGuardian = TrustedGuardian(
    id = id,
    name = name,
    phone = phone,
    email = email,
    guardianUid = guardianUid,
    relation = relation,
    priority = priority.toLong(),
    verified = verified,
    liveShareEnabled = liveShareEnabled,
    inviteStatus = inviteStatus,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

fun TrustedGuardian.toSupabaseRow(userId: String): GuardianRow = GuardianRow(
    id = id,
    userId = userId,
    name = name,
    phone = phone,
    email = email,
    guardianUid = guardianUid,
    relation = relation,
    priority = priority.toInt().coerceIn(1, 10),
    verified = verified,
    liveShareEnabled = liveShareEnabled,
    inviteStatus = inviteStatus,
    updatedAt = nowIsoUtc()
)

@Serializable
data class SosIncidentRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("trigger_type") val triggerType: String = "BUTTON",
    val status: String = "ACTIVE",
    @SerialName("silent_mode") val silentMode: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("location_label") val locationLabel: String = "Location unavailable",
    @SerialName("delivery_status") val deliveryStatus: String = "SYNCED_CLOUD",
    @SerialName("mesh_hops") val meshHops: Int = 0,
    @SerialName("ai_summary") val aiSummary: String = "",
    @SerialName("audio_evidence_id") val audioEvidenceId: String = "",
    val notes: String = "",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun SosIncidentRow.toDomain(): SosIncident = SosIncident(
    id = id,
    triggerType = triggerType,
    status = status,
    silentMode = silentMode,
    latitude = latitude,
    longitude = longitude,
    locationLabel = locationLabel,
    deliveryStatus = deliveryStatus,
    meshHops = meshHops.toLong(),
    aiSummary = aiSummary,
    audioEvidenceId = audioEvidenceId,
    notes = notes,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

fun SosIncident.toSupabaseRow(userId: String): SosIncidentRow = SosIncidentRow(
    id = id,
    userId = userId,
    triggerType = triggerType,
    status = status,
    silentMode = silentMode,
    latitude = latitude,
    longitude = longitude,
    locationLabel = locationLabel,
    deliveryStatus = deliveryStatus,
    meshHops = meshHops.toInt().coerceAtLeast(0),
    aiSummary = aiSummary,
    audioEvidenceId = audioEvidenceId,
    notes = notes,
    updatedAt = nowIsoUtc()
)

@Serializable
data class SafeJourneyRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("origin_label") val originLabel: String = "",
    @SerialName("destination_label") val destinationLabel: String = "",
    @SerialName("route_type") val routeType: String = "SAFEST_LIT",
    @SerialName("eta_minutes") val etaMinutes: Int = 20,
    @SerialName("check_in_minutes") val checkInMinutes: Int = 5,
    val status: String = "ACTIVE",
    @SerialName("shared_with_guardians") val sharedWithGuardians: Boolean = true,
    @SerialName("auto_sos_enabled") val autoSosEnabled: Boolean = true,
    @SerialName("missed_check_ins") val missedCheckIns: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun SafeJourneyRow.toDomain(): SafeJourneyRecord = SafeJourneyRecord(
    id = id,
    originLabel = originLabel,
    destinationLabel = destinationLabel,
    routeType = routeType,
    etaMinutes = etaMinutes.toLong(),
    checkInMinutes = checkInMinutes.toLong(),
    status = status,
    sharedWithGuardians = sharedWithGuardians,
    autoSosEnabled = autoSosEnabled,
    missedCheckIns = missedCheckIns.toLong(),
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

fun SafeJourneyRecord.toSupabaseRow(userId: String): SafeJourneyRow = SafeJourneyRow(
    id = id,
    userId = userId,
    originLabel = originLabel,
    destinationLabel = destinationLabel,
    routeType = routeType,
    etaMinutes = etaMinutes.toInt().coerceAtLeast(1),
    checkInMinutes = checkInMinutes.toInt().coerceAtLeast(1),
    status = status,
    sharedWithGuardians = sharedWithGuardians,
    autoSosEnabled = autoSosEnabled,
    missedCheckIns = missedCheckIns.toInt().coerceAtLeast(0),
    updatedAt = nowIsoUtc()
)

@Serializable
data class EvidenceMetadataRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("media_type") val mediaType: String = "AUDIO",
    val title: String = "",
    val encrypted: Boolean = true,
    val checksum: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("location_label") val locationLabel: String = "",
    @SerialName("local_file_name") val localFileName: String = "",
    @SerialName("storage_url") val storageUrl: String = "",
    @SerialName("incident_id") val incidentId: String = "",
    @SerialName("duration_sec") val durationSec: Int = 0,
    @SerialName("file_size_bytes") val fileSizeBytes: Long = 0L,
    @SerialName("encryption_mode") val encryptionMode: String = "DEVICE_KEYSTORE_AES256_GCM",
    @SerialName("point_count") val pointCount: Int = 0,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun EvidenceMetadataRow.toDomain(): EvidenceMetadata = EvidenceMetadata(
    id = id,
    mediaType = mediaType,
    title = title,
    encrypted = encrypted,
    checksum = checksum,
    latitude = latitude,
    longitude = longitude,
    locationLabel = locationLabel,
    localFileName = localFileName,
    storageUrl = storageUrl,
    incidentId = incidentId,
    durationSec = durationSec.toLong(),
    fileSizeBytes = fileSizeBytes,
    encryptionMode = encryptionMode,
    pointCount = pointCount.toLong(),
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class CommunityReportRow(
    val id: String = "",
    @SerialName("author_uid") val authorUid: String = "",
    val visibility: String = "COMMUNITY",
    val anonymous: Boolean = false,
    @SerialName("reporter_label") val reporterLabel: String = "SafeHer Member",
    val category: String = "UNSAFE_LOCATION",
    val severity: String = "MEDIUM",
    @SerialName("location_label") val locationLabel: String = "",
    @SerialName("map_x") val mapX: Double = 0.5,
    @SerialName("map_y") val mapY: Double = 0.5,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("has_real_coordinates") val hasRealCoordinates: Boolean = false,
    val description: String = "",
    @SerialName("has_evidence_photo") val hasEvidencePhoto: Boolean = false,
    @SerialName("media_url") val mediaUrl: String = "",
    val status: String = "OPEN",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun CommunityReportRow.toDomain(): CommunityReport = CommunityReport(
    id = id,
    authorUid = authorUid,
    visibility = visibility,
    anonymous = anonymous,
    reporterLabel = reporterLabel,
    category = category,
    severity = severity,
    locationLabel = locationLabel,
    mapX = mapX,
    mapY = mapY,
    latitude = latitude,
    longitude = longitude,
    hasRealCoordinates = hasRealCoordinates,
    description = description,
    hasEvidencePhoto = hasEvidencePhoto,
    mediaUrl = mediaUrl,
    status = status,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

fun CommunityReport.toSupabaseRow(): CommunityReportRow = CommunityReportRow(
    id = id,
    authorUid = authorUid,
    visibility = visibility,
    anonymous = anonymous,
    reporterLabel = reporterLabel,
    category = category,
    severity = severity,
    locationLabel = locationLabel,
    mapX = mapX,
    mapY = mapY,
    latitude = latitude,
    longitude = longitude,
    hasRealCoordinates = hasRealCoordinates,
    description = description,
    hasEvidencePhoto = hasEvidencePhoto,
    mediaUrl = mediaUrl,
    status = status,
    updatedAt = nowIsoUtc()
)

@Serializable
data class CommunityReportConfirmationRow(
    @SerialName("report_id") val reportId: String,
    val uid: String
)

@Serializable
data class CommunityReportFlagRow(
    val id: String,
    val uid: String,
    @SerialName("report_id") val reportId: String,
    val reason: String,
    val details: String
)

@Serializable
data class SafetyAreaRow(
    val id: String = "",
    @SerialName("area_id") val areaId: String = "",
    val visibility: String = "COMMUNITY",
    val name: String = "",
    @SerialName("center_lat") val centerLat: Double = 0.0,
    @SerialName("center_lng") val centerLng: Double = 0.0,
    @SerialName("radius_meters") val radiusMeters: Double = 500.0,
    val verified: Boolean = false,
    @SerialName("data_sample_count") val dataSampleCount: Int = 0,
    @SerialName("verified_safe_places_count") val verifiedSafePlacesCount: Int = 0,
    @SerialName("emergency_services_count") val emergencyServicesCount: Int = 0,
    @SerialName("recent_reports_count") val recentReportsCount: Int = 0,
    @SerialName("high_severity_reports_count") val highSeverityReportsCount: Int = 0,
    @SerialName("confidence_level") val confidenceLevel: String = "INSUFFICIENT",
    @SerialName("baseline_score") val baselineScore: Int? = null,
    val source: String = "SUPABASE_AGGREGATE",
    @SerialName("updated_at") val updatedAt: String? = null
)

fun SafetyAreaRow.toDomain(): SafetyAreaRecord = SafetyAreaRecord(
    id = id,
    areaId = areaId,
    visibility = visibility,
    name = name,
    centerLat = centerLat,
    centerLng = centerLng,
    radiusMeters = radiusMeters,
    verified = verified,
    dataSampleCount = dataSampleCount.toLong(),
    verifiedSafePlacesCount = verifiedSafePlacesCount.toLong(),
    emergencyServicesCount = emergencyServicesCount.toLong(),
    recentReportsCount = recentReportsCount.toLong(),
    highSeverityReportsCount = highSeverityReportsCount.toLong(),
    confidenceLevel = confidenceLevel,
    baselineScore = baselineScore?.toLong(),
    source = source,
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class VerifiedSafePlaceRow(
    val id: String = "",
    @SerialName("place_id") val placeId: String = "",
    val visibility: String = "PUBLIC",
    val verified: Boolean = false,
    val name: String = "",
    val category: String = "VERIFIED_SAFE_PLACE",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val address: String = "",
    val phone: String = "",
    @SerialName("open_24x7") val open24x7: Boolean = true,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun VerifiedSafePlaceRow.toDomain(): VerifiedSafePlaceRecord = VerifiedSafePlaceRecord(
    id = id,
    placeId = placeId,
    visibility = visibility,
    verified = verified,
    name = name,
    category = category,
    latitude = latitude,
    longitude = longitude,
    address = address,
    phone = phone,
    open24x7 = open24x7,
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class VolunteerProfileRow(
    @SerialName("user_id") val userId: String = "",
    val visibility: String = "PUBLIC",
    @SerialName("display_name") val displayName: String = "",
    @SerialName("area_label") val areaLabel: String = "",
    val available: Boolean = true,
    @SerialName("radius_km") val radiusKm: Int = 5,
    val skills: String = "First Response & Safe Escort",
    @SerialName("verification_status") val verificationStatus: String = "SELF_REGISTERED",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("location_sharing_enabled") val locationSharingEnabled: Boolean = false,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun VolunteerProfileRow.toDomain(): VolunteerProfile = VolunteerProfile(
    id = userId,
    userId = userId,
    visibility = visibility,
    displayName = displayName,
    areaLabel = areaLabel,
    available = available,
    radiusKm = radiusKm.toLong(),
    skills = skills,
    verificationStatus = verificationStatus,
    latitude = latitude,
    longitude = longitude,
    locationSharingEnabled = locationSharingEnabled,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class EmergencyEventRow(
    val id: String = "",
    @SerialName("incident_id") val incidentId: String = "",
    @SerialName("incident_token") val incidentToken: String = "",
    @SerialName("user_id") val userId: String = "",
    @SerialName("emergency_type") val emergencyType: String = "NORMAL",
    val status: String = "ACTIVE",
    @SerialName("lifecycle_status") val lifecycleStatus: String = "CREATED",
    @SerialName("authorized_recipient_uids") val authorizedRecipientUids: List<String> = emptyList(),
    @SerialName("location_latitude") val locationLatitude: Double = 0.0,
    @SerialName("location_longitude") val locationLongitude: Double = 0.0,
    @SerialName("location_label") val locationLabel: String = "Location unavailable",
    @SerialName("location_available") val locationAvailable: Boolean = false,
    @SerialName("location_accuracy") val locationAccuracy: Double = -1.0,
    @SerialName("relay_status") val relayStatus: String = "NONE",
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun EmergencyEventRow.toDomain(): EmergencyEventRecord = EmergencyEventRecord(
    id = id,
    incidentId = incidentId,
    incidentToken = incidentToken,
    userId = userId,
    emergencyType = emergencyType,
    status = status,
    lifecycleStatus = lifecycleStatus,
    authorizedRecipientUids = authorizedRecipientUids,
    location = EmergencyLocationPayload(
        latitude = locationLatitude,
        longitude = locationLongitude,
        label = locationLabel,
        available = locationAvailable
    ),
    locationAccuracy = locationAccuracy,
    relayStatus = relayStatus,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class EmergencyAcknowledgmentRow(
    val id: String = "",
    @SerialName("incident_id") val incidentId: String = "",
    @SerialName("responder_uid") val responderUid: String = "",
    @SerialName("responder_name") val responderName: String = "",
    @SerialName("response_status") val responseStatus: String = "ACKNOWLEDGED",
    val note: String = "",
    @SerialName("acknowledged_at") val acknowledgedAt: String? = null
)

fun EmergencyAcknowledgmentRow.toDomain(): EmergencyAcknowledgmentRecord = EmergencyAcknowledgmentRecord(
    id = id,
    responderUid = responderUid,
    responderName = responderName,
    responseStatus = responseStatus,
    note = note,
    acknowledgedAt = parseIsoTimestamp(acknowledgedAt)
)

@Serializable
data class EmergencyRelayLogRow(
    val id: String = "",
    @SerialName("incident_id") val incidentId: String = "",
    @SerialName("relay_user_id") val relayUserId: String = "",
    @SerialName("relay_device_reference") val relayDeviceReference: String = "",
    @SerialName("relay_status") val relayStatus: String = "DETECTED",
    @SerialName("hop_count") val hopCount: Int = 0,
    @SerialName("received_at") val receivedAt: String? = null,
    @SerialName("forwarded_at") val forwardedAt: String? = null
)

@Serializable
data class LiveLocationShareRow(
    @SerialName("owner_uid") val ownerUid: String = "",
    @SerialName("owner_name") val ownerName: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    @SerialName("accuracy_meters") val accuracyMeters: Double = -1.0,
    @SerialName("location_label") val locationLabel: String = "",
    @SerialName("shared_with_emails") val sharedWithEmails: List<String> = emptyList(),
    @SerialName("shared_with_uids") val sharedWithUids: List<String> = emptyList(),
    val active: Boolean = true,
    @SerialName("expires_at_ms") val expiresAtMs: Long = 0L,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun LiveLocationShareRow.toDomain(): LiveLocationShare = LiveLocationShare(
    id = ownerUid,
    ownerUid = ownerUid,
    ownerName = ownerName,
    latitude = latitude,
    longitude = longitude,
    accuracyMeters = accuracyMeters,
    locationLabel = locationLabel,
    sharedWithEmails = sharedWithEmails,
    sharedWithUids = sharedWithUids,
    active = active,
    expiresAtMs = expiresAtMs,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class CommunityAssistanceRequestRow(
    val id: String = "",
    @SerialName("requester_uid") val requesterUid: String = "",
    @SerialName("requester_name") val requesterName: String = "",
    @SerialName("volunteer_uid") val volunteerUid: String = "",
    @SerialName("volunteer_name") val volunteerName: String = "",
    val message: String = "",
    @SerialName("location_label") val locationLabel: String = "",
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val status: String = "PENDING",
    @SerialName("expires_at_ms") val expiresAtMs: Long = 0L,
    @SerialName("created_at") val createdAt: String? = null,
    @SerialName("updated_at") val updatedAt: String? = null
)

fun CommunityAssistanceRequestRow.toDomain(): CommunityAssistanceRequest = CommunityAssistanceRequest(
    id = id,
    requesterUid = requesterUid,
    requesterName = requesterName,
    volunteerUid = volunteerUid,
    volunteerName = volunteerName,
    message = message,
    locationLabel = locationLabel,
    latitude = latitude,
    longitude = longitude,
    status = status,
    expiresAtMs = expiresAtMs,
    createdAt = parseIsoTimestamp(createdAt),
    updatedAt = parseIsoTimestamp(updatedAt)
)

@Serializable
data class UserNotificationRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = "SAFETY",
    val status: String = "CREATED",
    @SerialName("incident_id") val incidentId: String = "",
    @SerialName("request_id") val requestId: String = "",
    @SerialName("failure_reason") val failureReason: String = "",
    val read: Boolean = false,
    @SerialName("acknowledged_at") val acknowledgedAt: String? = null,
    @SerialName("created_at") val createdAt: String? = null
)

fun UserNotificationRow.toDomain(): UserNotificationRecord = UserNotificationRecord(
    id = id,
    title = title,
    body = body,
    category = category,
    status = status,
    incidentId = incidentId,
    requestId = requestId,
    failureReason = failureReason,
    read = read,
    acknowledgedAt = parseIsoTimestamp(acknowledgedAt),
    createdAt = parseIsoTimestamp(createdAt)
)

@Serializable
data class FcmTokenRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val token: String = "",
    val platform: String = "ANDROID",
    @SerialName("device_id") val deviceId: String = "",
    @SerialName("updated_at") val updatedAt: String? = null
)

@Serializable
data class UserFeedbackRow(
    val id: String = "",
    @SerialName("user_id") val userId: String = "",
    val type: String = "FEEDBACK",
    val category: String = "GENERAL",
    val rating: Int = 5,
    val message: String = "",
    val platform: String = "ANDROID",
    @SerialName("app_version") val appVersion: String = "1.0.0"
)

@Serializable
data class AiQuotaRpcParams(
    @SerialName("p_day_key") val dayKey: String,
    @SerialName("p_max_daily") val maxDaily: Int = 30,
    @SerialName("p_cooldown_seconds") val cooldownSeconds: Int = 5
)

@Serializable
data class AiQuotaRpcResponse(
    val allowed: Boolean = false,
    val reason: String? = null,
    val count: Int = 0
)
