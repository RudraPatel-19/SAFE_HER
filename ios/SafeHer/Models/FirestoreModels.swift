import Foundation

/// Cancellation token returned by polling / live observation helpers (replaces Firestore ListenerRegistration).
final class SafeHerObservationToken {
    private let lock = NSLock()
    private var task: Task<Void, Never>?

    init(task: Task<Void, Never>) {
        self.task = task
    }

    func remove() {
        lock.lock()
        let active = task
        task = nil
        lock.unlock()
        active?.cancel()
    }

    deinit {
        remove()
    }
}

typealias ListenerRegistration = SafeHerObservationToken

/// Exact Supabase PostgreSQL table names matching `supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql`
/// and Android `SafeHerCloudRepository.kt`.
enum SafeHerTable {
    static let userProfiles = "user_profiles"
    static let userAiUsage = "user_ai_usage"
    static let guardians = "guardians"
    static let sosIncidents = "sos_incidents"
    static let safeJourneys = "safe_journeys"
    static let evidenceMetadata = "evidence_metadata"
    static let communityReports = "community_reports"
    static let communityReportConfirmations = "community_report_confirmations"
    static let communityReportFlags = "community_report_flags"
    static let safetyAreas = "safety_areas"
    static let verifiedSafePlaces = "verified_safe_places"
    static let volunteerProfiles = "volunteer_profiles"
    static let emergencyEvents = "emergency_events"
    static let emergencyAcknowledgments = "emergency_acknowledgments"
    static let emergencyRelayLogs = "emergency_relay_logs"
    static let liveLocationShares = "live_location_shares"
    static let communityAssistanceRequests = "community_assistance_requests"
    static let userNotifications = "user_notifications"
    static let fcmTokens = "fcm_tokens"
    static let userFeedback = "user_feedback"
}

enum SafeHerSupabaseCodec {
    private static let isoWithFraction: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime, .withFractionalSeconds]
        return f
    }()

    private static let isoBasic: ISO8601DateFormatter = {
        let f = ISO8601DateFormatter()
        f.formatOptions = [.withInternetDateTime]
        return f
    }()

    static func nowISOString() -> String {
        isoWithFraction.string(from: Date())
    }

    static func parseDate(_ value: Any?) -> Date? {
        guard let str = value as? String, !str.isEmpty else { return nil }
        return isoWithFraction.date(from: str) ?? isoBasic.date(from: str)
    }

    static func doubleValue(_ value: Any?, default fallback: Double = 0.0) -> Double {
        if let d = value as? Double { return d }
        if let n = value as? NSNumber { return n.doubleValue }
        if let s = value as? String, let d = Double(s) { return d }
        return fallback
    }

    static func intValue(_ value: Any?, default fallback: Int = 0) -> Int {
        if let i = value as? Int { return i }
        if let n = value as? NSNumber { return n.intValue }
        if let s = value as? String, let i = Int(s) { return i }
        return fallback
    }

    static func int64Value(_ value: Any?, default fallback: Int64 = 0) -> Int64 {
        if let i = value as? Int64 { return i }
        if let n = value as? NSNumber { return n.int64Value }
        if let s = value as? String, let i = Int64(s) { return i }
        return fallback
    }

    static func boolValue(_ value: Any?, default fallback: Bool = false) -> Bool {
        if let b = value as? Bool { return b }
        if let n = value as? NSNumber { return n.boolValue }
        return fallback
    }

    static func stringArray(_ value: Any?) -> [String] {
        if let arr = value as? [String] { return arr }
        if let arr = value as? [Any] { return arr.compactMap { $0 as? String } }
        return []
    }

    static func decodeRowArray(from data: Data) -> [[String: Any]] {
        guard !data.isEmpty,
              let parsed = try? JSONSerialization.jsonObject(with: data, options: []),
              let rows = parsed as? [[String: Any]] else {
            return []
        }
        return rows
    }
}

// MARK: - Enums (Exact wire strings validated by Supabase PostgreSQL CHECK constraints)

enum SupportedLanguage: String, Codable, CaseIterable, Identifiable {
    case en
    case hi
    case gu

    var id: String { rawValue }
    var displayName: String {
        switch self {
        case .en: return "English"
        case .hi: return "Hindi"
        case .gu: return "Gujarati"
        }
    }
}

enum GuardianInviteStatus: String, Codable, CaseIterable {
    case invited = "INVITED"
    case verified = "VERIFIED"
    case pending = "PENDING"
}

enum IncidentTriggerType: String, Codable, CaseIterable {
    case button = "BUTTON"
    case shake = "SHAKE"
    case silent = "SILENT"
    case duressPin = "DURESS_PIN"
    case journeyEscalation = "JOURNEY_ESCALATION"
    case voice = "VOICE"
    case voiceDistress = "VOICE_DISTRESS"
    case powerShortcut = "POWER_SHORTCUT"
    case testMode = "TEST_MODE"
}

enum IncidentStatus: String, Codable, CaseIterable {
    case active = "ACTIVE"
    case resolved = "RESOLVED"
    case cancelled = "CANCELLED"

    var isTerminal: Bool {
        self == .resolved || self == .cancelled
    }
}

enum IncidentDeliveryStatus: String, Codable, CaseIterable {
    case queuedOffline = "QUEUED_OFFLINE"
    case relayedMesh = "RELAYED_MESH"
    case syncedCloud = "SYNCED_CLOUD"
    case delivered = "DELIVERED"
}

enum EmergencyDeliveryState: String, Codable, CaseIterable {
    case created = "CREATED"
    case storedLocally = "STORED_LOCALLY"
    case pendingSync = "PENDING_SYNC"
    case submittedToBackend = "SUBMITTED_TO_BACKEND"
    case deliveryConfirmed = "DELIVERY_CONFIRMED"
    case deliveryFailed = "DELIVERY_FAILED"
    case cancelled = "CANCELLED"

    var displayLabel: String {
        switch self {
        case .created: return "Created"
        case .storedLocally: return "Stored Locally"
        case .pendingSync: return "Pending Cloud Sync"
        case .submittedToBackend: return "Submitted to Cloud Backup"
        case .deliveryConfirmed: return "Alert Handoff Confirmed"
        case .deliveryFailed: return "Sync / Delivery Failed"
        case .cancelled: return "Cancelled / Resolved"
        }
    }

    var isBackendAccepted: Bool {
        self == .submittedToBackend || self == .deliveryConfirmed
    }

    func toCloudDeliveryStatus(meshRelayed: Bool = false) -> IncidentDeliveryStatus {
        switch self {
        case .created, .storedLocally, .pendingSync, .deliveryFailed:
            return meshRelayed ? .relayedMesh : .queuedOffline
        case .submittedToBackend, .cancelled:
            return .syncedCloud
        case .deliveryConfirmed:
            return .delivered
        }
    }

    func toFirestoreDeliveryStatus(meshRelayed: Bool = false) -> IncidentDeliveryStatus {
        toCloudDeliveryStatus(meshRelayed: meshRelayed)
    }
}

enum JourneyRouteType: String, Codable, CaseIterable, Identifiable {
    case safestLit = "SAFEST_LIT"
    case balanced = "BALANCED"
    case mainRoad = "MAIN_ROAD"
    case shortest = "SHORTEST"
    case fastest = "FASTEST"

    var id: String { rawValue }
    var displayName: String {
        switch self {
        case .safestLit: return "Main Lit Route"
        case .balanced: return "Balanced"
        case .mainRoad: return "Main Roads"
        case .shortest: return "Shortest"
        case .fastest: return "Fastest"
        }
    }
}

enum JourneyStatus: String, Codable, CaseIterable {
    case active = "ACTIVE"
    case completed = "COMPLETED"
    case cancelled = "CANCELLED"
    case delayed = "DELAYED"
    case deviated = "DEVIATED"
    case escalated = "ESCALATED"
}

enum EvidenceMediaType: String, Codable, CaseIterable {
    case audio = "AUDIO"
    case photo = "PHOTO"
    case video = "VIDEO"
}

enum CommunityReportCategory: String, Codable, CaseIterable, Identifiable {
    case harassment = "HARASSMENT"
    case unsafeLocation = "UNSAFE_LOCATION"
    case poorLighting = "POOR_LIGHTING"
    case suspiciousActivity = "SUSPICIOUS_ACTIVITY"
    case safeHaven = "SAFE_HAVEN"

    var id: String { rawValue }
    var displayName: String {
        switch self {
        case .harassment: return "Harassment"
        case .unsafeLocation: return "Unsafe Location"
        case .poorLighting: return "Poor Lighting"
        case .suspiciousActivity: return "Suspicious Activity"
        case .safeHaven: return "Safe Haven"
        }
    }
}

enum CommunityReportSeverity: String, Codable, CaseIterable, Identifiable {
    case low = "LOW"
    case medium = "MEDIUM"
    case high = "HIGH"

    var id: String { rawValue }
    var displayName: String { rawValue.capitalized }
}

enum CommunityReportStatus: String, Codable, CaseIterable {
    case open = "OPEN"
    case reviewed = "REVIEWED"
    case resolved = "RESOLVED"
}

enum EmergencyEventType: String, Codable, CaseIterable {
    case normal = "NORMAL"
    case duress = "DURESS"
}

enum EmergencyRelayStatus: String, Codable, CaseIterable {
    case none = "NONE"
    case queuedOffline = "QUEUED_OFFLINE"
    case advertisingBle = "ADVERTISING_BLE"
    case relayed = "RELAYED"
    case synced = "SYNCED"
}

enum RelayLogStatus: String, Codable, CaseIterable {
    case detected = "DETECTED"
    case accepted = "ACCEPTED"
    case forwarded = "FORWARDED"
    case syncedCloud = "SYNCED_CLOUD"
}

enum EmergencyLifecycleStatus: String, Codable, CaseIterable {
    case created = "CREATED"
    case processing = "PROCESSING"
    case notificationSent = "NOTIFICATION_SENT"
    case acknowledged = "ACKNOWLEDGED"
    case responding = "RESPONDING"
    case resolved = "RESOLVED"
    case cancelled = "CANCELLED"
    case failed = "FAILED"

    var isTerminal: Bool {
        self == .resolved || self == .cancelled
    }
}

struct EmergencyAcknowledgmentRecord: Identifiable, Equatable {
    var id: String { responderUid }
    var incidentId: String
    var responderUid: String
    var responderName: String
    var responseStatus: String
    var note: String = ""
    var acknowledgedAt: Date?

    static func fromSupabaseRow(_ row: [String: Any]) -> EmergencyAcknowledgmentRecord? {
        guard let responderUid = row["responder_uid"] as? String, !responderUid.isEmpty else { return nil }
        return EmergencyAcknowledgmentRecord(
            incidentId: (row["incident_id"] as? String) ?? "",
            responderUid: responderUid,
            responderName: (row["responder_name"] as? String) ?? "Trusted Contact",
            responseStatus: (row["response_status"] as? String) ?? "ACKNOWLEDGED",
            note: (row["note"] as? String) ?? "",
            acknowledgedAt: SafeHerSupabaseCodec.parseDate(row["acknowledged_at"])
        )
    }
}

// MARK: - 1. public.user_profiles

struct UserProfileRecord: Identifiable, Equatable {
    var id: String { userId }
    var userId: String
    var fullName: String
    var email: String
    var phone: String = ""
    var dob: String = ""
    var address: String = ""
    var bloodGroup: String = ""
    var medicalNotes: String = ""
    var photoUri: String = ""
    var language: SupportedLanguage = .en
    var twoFactorEnabled: Bool = false
    var volunteerMode: Bool = false
    var shakeSosEnabled: Bool = true
    var silentSosDefault: Bool = false
    var autoAudioRecord: Bool = false
    var trustedDevicesCount: Int = 1
    var authProvider: String = "password"
    var linkedProviders: [String] = []
    var profileCompleted: Bool = false
    var accountStatus: String = "ACTIVE"
    var isPrivateRelayEmail: Bool = false
    var createdAt: Date?
    var updatedAt: Date?

    static let defaultMemberName = "SafeHer Member"

    /// Merges incoming authentication metadata into an existing `user_profiles` row
    /// without ever overwriting non-empty existing fields with blank returning Apple login values.
    static func mergedNonDestructively(
        existing: UserProfileRecord?,
        uid: String,
        incomingName: String,
        incomingEmail: String,
        incomingPhotoUri: String = "",
        incomingPhone: String = "",
        providerId: String,
        providerIds: [String] = [],
        emailVerified: Bool = true
    ) -> UserProfileRecord {
        let cleanName = InputValidator.sanitizePlainText(incomingName, maxLength: 80)
        let cleanEmail = InputValidator.sanitizePlainText(incomingEmail, maxLength: 120)
        let cleanPhoto = InputValidator.sanitizePlainText(incomingPhotoUri, maxLength: 500)
        let cleanPhone = InputValidator.sanitizePlainText(incomingPhone, maxLength: 24)

        let resolvedName: String
        if let existing, !existing.fullName.isEmpty, existing.fullName != defaultMemberName {
            resolvedName = existing.fullName
        } else if !cleanName.isEmpty {
            resolvedName = cleanName
        } else if let existing, !existing.fullName.isEmpty {
            resolvedName = existing.fullName
        } else {
            resolvedName = defaultMemberName
        }

        let resolvedEmail: String
        if let existing, !existing.email.isEmpty {
            resolvedEmail = existing.email
        } else {
            resolvedEmail = cleanEmail
        }

        let resolvedPhoto: String
        if let existing, !existing.photoUri.isEmpty {
            resolvedPhoto = existing.photoUri
        } else {
            resolvedPhoto = cleanPhoto
        }

        let resolvedPhone: String
        if let existing, !existing.phone.isEmpty {
            resolvedPhone = existing.phone
        } else {
            resolvedPhone = cleanPhone
        }

        var mergedProviders: [String] = []
        let candidates = (existing?.linkedProviders ?? []) + providerIds + [providerId]
        for raw in candidates {
            let p = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            if !p.isEmpty && p != "firebase" && !mergedProviders.contains(p) {
                mergedProviders.append(p)
            }
        }
        if mergedProviders.count > 5 {
            mergedProviders = Array(mergedProviders.prefix(5))
        }

        let normalizedProvider: String
        if mergedProviders.count > 1 {
            normalizedProvider = "multi"
        } else if let only = mergedProviders.first,
                  ["google.com", "apple.com", "password", "multi"].contains(only) {
            normalizedProvider = only
        } else {
            normalizedProvider = "password"
        }

        let isRelay = AppleSignInHelper.isPrivateRelayEmail(resolvedEmail)
            || (existing?.isPrivateRelayEmail ?? false)
        let completed = !resolvedName.isEmpty
            && resolvedName != defaultMemberName
            && (!resolvedEmail.isEmpty || !resolvedPhone.isEmpty)
        let status: String
        if existing?.accountStatus == "DEACTIVATED" {
            status = "DEACTIVATED"
        } else if emailVerified || normalizedProvider == "apple.com" || normalizedProvider == "google.com" || normalizedProvider == "multi" {
            status = "ACTIVE"
        } else {
            status = "PENDING_VERIFICATION"
        }

        var base = existing ?? UserProfileRecord(userId: uid, fullName: resolvedName, email: resolvedEmail)
        base.userId = uid
        base.fullName = resolvedName
        base.email = resolvedEmail
        base.phone = resolvedPhone
        base.photoUri = resolvedPhoto
        base.authProvider = normalizedProvider
        base.linkedProviders = mergedProviders
        base.profileCompleted = completed
        base.accountStatus = status
        base.isPrivateRelayEmail = isRelay
        return base
    }

    func toSupabaseRow(isCreate: Bool) -> [String: Any] {
        let allowedProviders = ["google.com", "apple.com", "password", "multi"]
        let safeProvider = allowedProviders.contains(authProvider) ? authProvider : "password"
        let allowedStatuses = ["ACTIVE", "PENDING_VERIFICATION", "DEACTIVATED"]
        let safeStatus = allowedStatuses.contains(accountStatus) ? accountStatus : "ACTIVE"
        let safeLinked = Array(linkedProviders.prefix(5))
        let now = SafeHerSupabaseCodec.nowISOString()

        var data: [String: Any] = [
            "user_id": userId,
            "full_name": InputValidator.sanitizePlainText(fullName.isEmpty ? Self.defaultMemberName : fullName, maxLength: 80),
            "email": InputValidator.sanitizePlainText(email, maxLength: 120),
            "phone": InputValidator.sanitizePlainText(phone, maxLength: 24),
            "dob": InputValidator.sanitizePlainText(dob, maxLength: 32),
            "address": InputValidator.sanitizePlainText(address, maxLength: 200),
            "blood_group": InputValidator.sanitizePlainText(bloodGroup, maxLength: 16),
            "medical_notes": InputValidator.sanitizePlainText(medicalNotes, maxLength: 300),
            "photo_uri": InputValidator.sanitizePlainText(photoUri, maxLength: 500),
            "language": language.rawValue,
            "two_factor_enabled": twoFactorEnabled,
            "volunteer_mode": volunteerMode,
            "shake_sos_enabled": shakeSosEnabled,
            "silent_sos_default": silentSosDefault,
            "auto_audio_record": autoAudioRecord,
            "trusted_devices_count": min(20, max(1, trustedDevicesCount)),
            "auth_provider": safeProvider,
            "linked_providers": safeLinked,
            "profile_completed": profileCompleted,
            "account_status": safeStatus,
            "is_private_relay_email": isPrivateRelayEmail,
            "updated_at": now
        ]
        if isCreate {
            data["created_at"] = now
        }
        return data
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> UserProfileRecord? {
        guard let uid = row["user_id"] as? String, !uid.isEmpty else { return nil }
        return UserProfileRecord(
            userId: uid,
            fullName: (row["full_name"] as? String) ?? "",
            email: (row["email"] as? String) ?? "",
            phone: (row["phone"] as? String) ?? "",
            dob: (row["dob"] as? String) ?? "",
            address: (row["address"] as? String) ?? "",
            bloodGroup: (row["blood_group"] as? String) ?? "",
            medicalNotes: (row["medical_notes"] as? String) ?? "",
            photoUri: (row["photo_uri"] as? String) ?? "",
            language: SupportedLanguage(rawValue: (row["language"] as? String) ?? "en") ?? .en,
            twoFactorEnabled: SafeHerSupabaseCodec.boolValue(row["two_factor_enabled"]),
            volunteerMode: SafeHerSupabaseCodec.boolValue(row["volunteer_mode"]),
            shakeSosEnabled: SafeHerSupabaseCodec.boolValue(row["shake_sos_enabled"], default: true),
            silentSosDefault: SafeHerSupabaseCodec.boolValue(row["silent_sos_default"]),
            autoAudioRecord: SafeHerSupabaseCodec.boolValue(row["auto_audio_record"]),
            trustedDevicesCount: max(1, SafeHerSupabaseCodec.intValue(row["trusted_devices_count"], default: 1)),
            authProvider: (row["auth_provider"] as? String) ?? "password",
            linkedProviders: SafeHerSupabaseCodec.stringArray(row["linked_providers"]),
            profileCompleted: SafeHerSupabaseCodec.boolValue(row["profile_completed"]),
            accountStatus: (row["account_status"] as? String) ?? "ACTIVE",
            isPrivateRelayEmail: SafeHerSupabaseCodec.boolValue(row["is_private_relay_email"]),
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 2. public.guardians

struct GuardianRecord: Identifiable, Equatable {
    var id: String
    var name: String
    var phone: String
    var email: String = ""
    var guardianUid: String = ""
    var relation: String
    var priority: Int = 1
    var verified: Bool = false
    var liveShareEnabled: Bool = false
    var inviteStatus: GuardianInviteStatus = .invited
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow(uid: String, isCreate: Bool) -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        var data: [String: Any] = [
            "id": id,
            "user_id": uid,
            "name": InputValidator.sanitizePlainText(name, maxLength: 80),
            "phone": InputValidator.sanitizePlainText(phone, maxLength: 30),
            "email": InputValidator.sanitizePlainText(email.lowercased(), maxLength: 160),
            "guardian_uid": InputValidator.sanitizePlainText(guardianUid, maxLength: 128),
            "relation": InputValidator.sanitizePlainText(relation, maxLength: 40),
            "priority": min(10, max(1, priority)),
            "verified": verified,
            "live_share_enabled": liveShareEnabled,
            "invite_status": inviteStatus.rawValue,
            "updated_at": now
        ]
        if isCreate {
            data["created_at"] = now
        }
        return data
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> GuardianRecord? {
        guard let id = row["id"] as? String, !id.isEmpty else { return nil }
        return GuardianRecord(
            id: id,
            name: (row["name"] as? String) ?? "",
            phone: (row["phone"] as? String) ?? "",
            email: (row["email"] as? String) ?? "",
            guardianUid: (row["guardian_uid"] as? String) ?? "",
            relation: (row["relation"] as? String) ?? "",
            priority: SafeHerSupabaseCodec.intValue(row["priority"], default: 1),
            verified: SafeHerSupabaseCodec.boolValue(row["verified"]),
            liveShareEnabled: SafeHerSupabaseCodec.boolValue(row["live_share_enabled"]),
            inviteStatus: GuardianInviteStatus(rawValue: (row["invite_status"] as? String) ?? "INVITED") ?? .invited,
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 3. public.sos_incidents

struct IncidentRecord: Identifiable, Equatable {
    var id: String
    var triggerType: IncidentTriggerType
    var status: IncidentStatus
    var silentMode: Bool
    var latitude: Double
    var longitude: Double
    var locationLabel: String
    var deliveryStatus: IncidentDeliveryStatus
    var meshHops: Int
    var aiSummary: String = ""
    var audioEvidenceId: String = ""
    var notes: String = ""
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow(uid: String) -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": id,
            "user_id": uid,
            "trigger_type": triggerType.rawValue,
            "status": status.rawValue,
            "silent_mode": silentMode,
            "latitude": latitude,
            "longitude": longitude,
            "location_label": InputValidator.sanitizePlainText(locationLabel, maxLength: 180),
            "delivery_status": deliveryStatus.rawValue,
            "mesh_hops": min(50, max(0, meshHops)),
            "ai_summary": InputValidator.sanitizePlainText(aiSummary, maxLength: 500),
            "audio_evidence_id": InputValidator.sanitizePlainText(audioEvidenceId, maxLength: 80),
            "notes": InputValidator.sanitizePlainText(notes, maxLength: 500),
            "created_at": now,
            "updated_at": now
        ]
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> IncidentRecord? {
        guard let id = row["id"] as? String, !id.isEmpty else { return nil }
        return IncidentRecord(
            id: id,
            triggerType: IncidentTriggerType(rawValue: (row["trigger_type"] as? String) ?? "BUTTON") ?? .button,
            status: IncidentStatus(rawValue: (row["status"] as? String) ?? "ACTIVE") ?? .active,
            silentMode: SafeHerSupabaseCodec.boolValue(row["silent_mode"]),
            latitude: SafeHerSupabaseCodec.doubleValue(row["latitude"]),
            longitude: SafeHerSupabaseCodec.doubleValue(row["longitude"]),
            locationLabel: (row["location_label"] as? String) ?? "",
            deliveryStatus: IncidentDeliveryStatus(rawValue: (row["delivery_status"] as? String) ?? "SYNCED_CLOUD") ?? .syncedCloud,
            meshHops: SafeHerSupabaseCodec.intValue(row["mesh_hops"]),
            aiSummary: (row["ai_summary"] as? String) ?? "",
            audioEvidenceId: (row["audio_evidence_id"] as? String) ?? "",
            notes: (row["notes"] as? String) ?? "",
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 4. public.safe_journeys

struct SafeJourneyRecord: Identifiable, Equatable {
    var id: String
    var originLabel: String
    var destinationLabel: String
    var routeType: JourneyRouteType = .balanced
    var etaMinutes: Int = 15
    var checkInMinutes: Int = 10
    var status: JourneyStatus = .active
    var sharedWithGuardians: Bool = false
    var autoSosEnabled: Bool = false
    var missedCheckIns: Int = 0
    /// Strictly local display field — NEVER persisted to Supabase PostgreSQL.
    var localDistanceMeters: Double? = nil
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow(uid: String) -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": id,
            "user_id": uid,
            "origin_label": InputValidator.sanitizePlainText(originLabel, maxLength: 140),
            "destination_label": InputValidator.sanitizePlainText(destinationLabel, maxLength: 140),
            "route_type": routeType.rawValue,
            "eta_minutes": min(600, max(1, etaMinutes)),
            "check_in_minutes": min(120, max(1, checkInMinutes)),
            "status": status.rawValue,
            "shared_with_guardians": sharedWithGuardians,
            "auto_sos_enabled": autoSosEnabled,
            "missed_check_ins": min(50, max(0, missedCheckIns)),
            "created_at": now,
            "updated_at": now
        ]
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> SafeJourneyRecord? {
        guard let id = row["id"] as? String, !id.isEmpty else { return nil }
        return SafeJourneyRecord(
            id: id,
            originLabel: (row["origin_label"] as? String) ?? "",
            destinationLabel: (row["destination_label"] as? String) ?? "",
            routeType: JourneyRouteType(rawValue: (row["route_type"] as? String) ?? "BALANCED") ?? .balanced,
            etaMinutes: SafeHerSupabaseCodec.intValue(row["eta_minutes"], default: 15),
            checkInMinutes: SafeHerSupabaseCodec.intValue(row["check_in_minutes"], default: 10),
            status: JourneyStatus(rawValue: (row["status"] as? String) ?? "ACTIVE") ?? .active,
            sharedWithGuardians: SafeHerSupabaseCodec.boolValue(row["shared_with_guardians"]),
            autoSosEnabled: SafeHerSupabaseCodec.boolValue(row["auto_sos_enabled"]),
            missedCheckIns: SafeHerSupabaseCodec.intValue(row["missed_check_ins"]),
            localDistanceMeters: nil,
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 5. public.evidence_metadata

struct EvidenceVaultRecord: Identifiable, Equatable {
    var id: String
    var incidentId: String = ""
    var mediaType: EvidenceMediaType = .audio
    var title: String
    var durationSec: Int = 0
    var encrypted: Bool = true
    var checksum: String
    var latitude: Double
    var longitude: Double
    var locationLabel: String
    var localFileName: String
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow(uid: String) -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": id,
            "user_id": uid,
            "incident_id": InputValidator.sanitizePlainText(incidentId, maxLength: 80),
            "media_type": mediaType.rawValue,
            "title": InputValidator.sanitizePlainText(title, maxLength: 120),
            "duration_sec": min(14_400, max(0, durationSec)),
            "encrypted": encrypted,
            "checksum": InputValidator.sanitizePlainText(checksum, maxLength: 128),
            "latitude": latitude,
            "longitude": longitude,
            "location_label": InputValidator.sanitizePlainText(locationLabel, maxLength: 180),
            "local_file_name": localFileName,
            "created_at": now,
            "updated_at": now
        ]
    }
}

// MARK: - 6. public.user_ai_usage

struct DailyUsageRecord: Identifiable, Equatable {
    var id: String { dayKey }
    var dayKey: String
    var aiRequestsCount: Int
    var lastRequestAt: Date?
    var updatedAt: Date?
}

// MARK: - 7. public.community_reports

struct CommunityReportRecord: Identifiable, Equatable {
    var id: String
    var authorUid: String
    var visibility: String = "COMMUNITY"
    var anonymous: Bool = true
    var reporterLabel: String = "Anonymous"
    var category: CommunityReportCategory
    var severity: CommunityReportSeverity
    var locationLabel: String
    var mapX: Double = 0.5
    var mapY: Double = 0.5
    var latitude: Double = 0.0
    var longitude: Double = 0.0
    var hasRealCoordinates: Bool = false
    var description: String
    var hasEvidencePhoto: Bool = false
    var mediaUrl: String = ""
    var status: CommunityReportStatus = .open
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow() -> [String: Any] {
        let validCoords = hasRealCoordinates &&
            !latitude.isNaN && !longitude.isNaN &&
            latitude >= -90.0 && latitude <= 90.0 &&
            longitude >= -180.0 && longitude <= 180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": id,
            "author_uid": authorUid,
            "visibility": "COMMUNITY",
            "anonymous": anonymous,
            "reporter_label": anonymous ? "Anonymous" : InputValidator.sanitizePlainText(reporterLabel, maxLength: 80),
            "category": category.rawValue,
            "severity": severity.rawValue,
            "location_label": InputValidator.sanitizePlainText(locationLabel, maxLength: 160),
            "map_x": min(1.0, max(0.0, mapX)),
            "map_y": min(1.0, max(0.0, mapY)),
            "latitude": validCoords ? latitude : 0.0,
            "longitude": validCoords ? longitude : 0.0,
            "has_real_coordinates": validCoords,
            "description": InputValidator.sanitizePlainText(description, maxLength: 600),
            "has_evidence_photo": hasEvidencePhoto,
            "media_url": InputValidator.sanitizePlainText(mediaUrl, maxLength: 500),
            "status": CommunityReportStatus.open.rawValue,
            "created_at": now,
            "updated_at": now
        ]
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> CommunityReportRecord? {
        guard let id = row["id"] as? String, !id.isEmpty else { return nil }
        let lat = SafeHerSupabaseCodec.doubleValue(row["latitude"])
        let lng = SafeHerSupabaseCodec.doubleValue(row["longitude"])
        let hasCoords = SafeHerSupabaseCodec.boolValue(row["has_real_coordinates"], default: !(lat == 0.0 && lng == 0.0))
        return CommunityReportRecord(
            id: id,
            authorUid: (row["author_uid"] as? String) ?? "",
            visibility: (row["visibility"] as? String) ?? "COMMUNITY",
            anonymous: SafeHerSupabaseCodec.boolValue(row["anonymous"], default: true),
            reporterLabel: (row["reporter_label"] as? String) ?? "Anonymous",
            category: CommunityReportCategory(rawValue: (row["category"] as? String) ?? "UNSAFE_LOCATION") ?? .unsafeLocation,
            severity: CommunityReportSeverity(rawValue: (row["severity"] as? String) ?? "MEDIUM") ?? .medium,
            locationLabel: (row["location_label"] as? String) ?? "",
            mapX: SafeHerSupabaseCodec.doubleValue(row["map_x"], default: 0.5),
            mapY: SafeHerSupabaseCodec.doubleValue(row["map_y"], default: 0.5),
            latitude: lat,
            longitude: lng,
            hasRealCoordinates: hasCoords,
            description: (row["description"] as? String) ?? "",
            hasEvidencePhoto: SafeHerSupabaseCodec.boolValue(row["has_evidence_photo"]),
            mediaUrl: (row["media_url"] as? String) ?? "",
            status: CommunityReportStatus(rawValue: (row["status"] as? String) ?? "OPEN") ?? .open,
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 8. public.volunteer_profiles

struct VolunteerProfileRecord: Identifiable, Equatable {
    var id: String
    var userId: String
    var visibility: String = "PUBLIC"
    var displayName: String
    var areaLabel: String
    var available: Bool = false
    var radiusKm: Int = 3
    var skills: String = "Community Escort"
    var verificationStatus: String = "SELF_REGISTERED"
    var latitude: Double = 0.0
    var longitude: Double = 0.0
    var locationSharingEnabled: Bool = false
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow(isCreate: Bool) -> [String: Any] {
        let validCoords = locationSharingEnabled &&
            !latitude.isNaN && !longitude.isNaN &&
            latitude >= -90.0 && latitude <= 90.0 &&
            longitude >= -180.0 && longitude <= 180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
        let now = SafeHerSupabaseCodec.nowISOString()
        var data: [String: Any] = [
            "user_id": userId,
            "visibility": "PUBLIC",
            "display_name": InputValidator.sanitizePlainText(displayName, maxLength: 80),
            "area_label": InputValidator.sanitizePlainText(areaLabel, maxLength: 140),
            "available": available,
            "radius_km": min(25, max(1, radiusKm)),
            "skills": InputValidator.sanitizePlainText(skills, maxLength: 200),
            "verification_status": "SELF_REGISTERED",
            "latitude": validCoords ? latitude : 0.0,
            "longitude": validCoords ? longitude : 0.0,
            "location_sharing_enabled": validCoords,
            "updated_at": now
        ]
        if isCreate {
            data["created_at"] = now
        }
        return data
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> VolunteerProfileRecord? {
        guard let uid = row["user_id"] as? String, !uid.isEmpty else { return nil }
        return VolunteerProfileRecord(
            id: uid,
            userId: uid,
            visibility: (row["visibility"] as? String) ?? "PUBLIC",
            displayName: (row["display_name"] as? String) ?? "",
            areaLabel: (row["area_label"] as? String) ?? "",
            available: SafeHerSupabaseCodec.boolValue(row["available"]),
            radiusKm: SafeHerSupabaseCodec.intValue(row["radius_km"], default: 3),
            skills: (row["skills"] as? String) ?? "",
            verificationStatus: (row["verification_status"] as? String) ?? "SELF_REGISTERED",
            latitude: SafeHerSupabaseCodec.doubleValue(row["latitude"]),
            longitude: SafeHerSupabaseCodec.doubleValue(row["longitude"]),
            locationSharingEnabled: SafeHerSupabaseCodec.boolValue(row["location_sharing_enabled"]),
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 9. public.emergency_events

struct EmergencyLocationPayload: Equatable {
    var latitude: Double
    var longitude: Double
    var label: String
    var available: Bool
}

/// Write payload for `public.emergency_events`.
/// Never includes Normal PIN, Duress PIN, or PIN hashes.
struct EmergencyEventWritePayload: Equatable {
    var incidentId: String
    var userId: String
    var emergencyType: EmergencyEventType
    var status: IncidentStatus
    var lifecycleStatus: EmergencyLifecycleStatus = .created
    var authorizedRecipientUids: [String] = []
    var location: EmergencyLocationPayload
    var locationAccuracy: Double
    var relayStatus: EmergencyRelayStatus

    func toSupabaseCreateRow() -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": incidentId,
            "incident_id": incidentId,
            "user_id": userId,
            "created_at": now,
            "updated_at": now,
            "emergency_type": emergencyType.rawValue,
            "status": status.rawValue,
            "lifecycle_status": lifecycleStatus.rawValue,
            "authorized_recipient_uids": Array(Set(authorizedRecipientUids.filter { !$0.isEmpty && $0 != userId })).prefix(10).map { $0 },
            "location_latitude": location.latitude,
            "location_longitude": location.longitude,
            "location_label": InputValidator.sanitizePlainText(location.label, maxLength: 180),
            "location_available": location.available,
            "location_accuracy": min(50_000.0, max(-1.0, locationAccuracy)),
            "relay_status": relayStatus.rawValue
        ]
    }

    func toSupabaseUpdateRow() -> [String: Any] {
        [
            "updated_at": SafeHerSupabaseCodec.nowISOString(),
            "status": status.rawValue,
            "lifecycle_status": lifecycleStatus.rawValue,
            "location_latitude": location.latitude,
            "location_longitude": location.longitude,
            "location_label": InputValidator.sanitizePlainText(location.label, maxLength: 180),
            "location_available": location.available,
            "location_accuracy": min(50_000.0, max(-1.0, locationAccuracy)),
            "relay_status": relayStatus.rawValue
        ]
    }
}

// MARK: - 10. public.emergency_relay_logs

struct EmergencyRelayLogRecord: Identifiable, Equatable {
    var id: String
    var incidentId: String
    var relayUserId: String
    var relayDeviceReference: String
    var relayStatus: RelayLogStatus
    var hopCount: Int

    func toSupabaseRow() -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": id,
            "incident_id": InputValidator.sanitizePlainText(incidentId, maxLength: 80),
            "relay_user_id": relayUserId,
            "relay_device_reference": InputValidator.sanitizePlainText(relayDeviceReference, maxLength: 80),
            "received_at": now,
            "forwarded_at": now,
            "relay_status": relayStatus.rawValue,
            "hop_count": min(10, max(0, hopCount))
        ]
    }
}

// MARK: - 11. public.live_location_shares

struct LiveLocationShareRecord: Identifiable, Equatable {
    var id: String
    var ownerUid: String
    var ownerName: String
    var active: Bool
    var latitude: Double
    var longitude: Double
    var accuracyMeters: Double
    var locationLabel: String
    var sharedWithEmails: [String]
    var sharedWithUids: [String] = []
    var expiresAtMs: Int64
    var createdAt: Date?
    var updatedAt: Date?

    func toSupabaseRow(isCreate: Bool) -> [String: Any] {
        let now = SafeHerSupabaseCodec.nowISOString()
        var data: [String: Any] = [
            "owner_uid": ownerUid,
            "owner_name": InputValidator.sanitizePlainText(ownerName, maxLength: 80),
            "active": active,
            "latitude": latitude,
            "longitude": longitude,
            "accuracy_meters": max(-1.0, accuracyMeters),
            "location_label": InputValidator.sanitizePlainText(locationLabel, maxLength: 160),
            "shared_with_emails": Array(Set(sharedWithEmails.map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }.filter { !$0.isEmpty })).prefix(10).map { $0 },
            "shared_with_uids": Array(Set(sharedWithUids.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty })).prefix(10).map { $0 },
            "expires_at_ms": expiresAtMs,
            "updated_at": now
        ]
        if isCreate {
            data["created_at"] = now
        }
        return data
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> LiveLocationShareRecord? {
        guard let ownerUid = row["owner_uid"] as? String, !ownerUid.isEmpty else { return nil }
        return LiveLocationShareRecord(
            id: ownerUid,
            ownerUid: ownerUid,
            ownerName: (row["owner_name"] as? String) ?? "",
            active: SafeHerSupabaseCodec.boolValue(row["active"]),
            latitude: SafeHerSupabaseCodec.doubleValue(row["latitude"]),
            longitude: SafeHerSupabaseCodec.doubleValue(row["longitude"]),
            accuracyMeters: SafeHerSupabaseCodec.doubleValue(row["accuracy_meters"], default: -1.0),
            locationLabel: (row["location_label"] as? String) ?? "",
            sharedWithEmails: SafeHerSupabaseCodec.stringArray(row["shared_with_emails"]),
            sharedWithUids: SafeHerSupabaseCodec.stringArray(row["shared_with_uids"]),
            expiresAtMs: SafeHerSupabaseCodec.int64Value(row["expires_at_ms"]),
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"]),
            updatedAt: SafeHerSupabaseCodec.parseDate(row["updated_at"])
        )
    }
}

// MARK: - 12. public.community_assistance_requests

struct CommunityAssistanceRequestRecord: Identifiable, Equatable {
    var id: String
    var requesterUid: String
    var requesterName: String
    var volunteerUid: String
    var volunteerName: String
    var message: String
    var locationLabel: String
    var latitude: Double
    var longitude: Double
    var status: String
    var expiresAtMs: Int64 = 0
    var createdAt: Date?

    func toSupabaseRow() -> [String: Any] {
        let computedExpiry = expiresAtMs > 0
            ? expiresAtMs
            : Int64((Date().timeIntervalSince1970 + 3600) * 1000)
        let now = SafeHerSupabaseCodec.nowISOString()
        return [
            "id": id,
            "requester_uid": requesterUid,
            "requester_name": InputValidator.sanitizePlainText(requesterName, maxLength: 80),
            "volunteer_uid": volunteerUid,
            "volunteer_name": InputValidator.sanitizePlainText(volunteerName, maxLength: 80),
            "message": InputValidator.sanitizePlainText(message, maxLength: 300),
            "location_label": InputValidator.sanitizePlainText(locationLabel, maxLength: 160),
            "latitude": latitude,
            "longitude": longitude,
            "status": "PENDING",
            "expires_at_ms": computedExpiry,
            "created_at": now,
            "updated_at": now
        ]
    }

    static func fromSupabaseRow(_ row: [String: Any]) -> CommunityAssistanceRequestRecord? {
        guard let id = row["id"] as? String, !id.isEmpty else { return nil }
        return CommunityAssistanceRequestRecord(
            id: id,
            requesterUid: (row["requester_uid"] as? String) ?? "",
            requesterName: (row["requester_name"] as? String) ?? "",
            volunteerUid: (row["volunteer_uid"] as? String) ?? "",
            volunteerName: (row["volunteer_name"] as? String) ?? "",
            message: (row["message"] as? String) ?? "",
            locationLabel: (row["location_label"] as? String) ?? "",
            latitude: SafeHerSupabaseCodec.doubleValue(row["latitude"]),
            longitude: SafeHerSupabaseCodec.doubleValue(row["longitude"]),
            status: (row["status"] as? String) ?? "PENDING",
            expiresAtMs: SafeHerSupabaseCodec.int64Value(row["expires_at_ms"]),
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"])
        )
    }
}

// MARK: - 13. public.user_notifications

struct UserNotificationRecord: Identifiable, Equatable {
    var id: String
    var title: String
    var body: String
    var category: String
    var severity: String
    var status: String
    var read: Bool
    var incidentId: String = ""
    var requestId: String = ""
    var createdAt: Date?

    static func fromSupabaseRow(_ row: [String: Any]) -> UserNotificationRecord? {
        guard let id = row["id"] as? String, !id.isEmpty else { return nil }
        return UserNotificationRecord(
            id: id,
            title: (row["title"] as? String) ?? "",
            body: (row["body"] as? String) ?? "",
            category: (row["category"] as? String) ?? "SYSTEM",
            severity: (row["severity"] as? String) ?? "INFO",
            status: (row["status"] as? String) ?? "CREATED",
            read: SafeHerSupabaseCodec.boolValue(row["read"]),
            incidentId: (row["incident_id"] as? String) ?? "",
            requestId: (row["request_id"] as? String) ?? "",
            createdAt: SafeHerSupabaseCodec.parseDate(row["created_at"])
        )
    }
}
