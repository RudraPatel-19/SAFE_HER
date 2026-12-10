import FirebaseFirestore
import Foundation

/// Exact Firestore collection paths matching `firestore.rules` and Android `FirestoreModels.kt`.
enum SafeHerCollection {
    static let users = "users"
    static let guardians = "guardians"
    static let incidents = "incidents"
    static let journeys = "journeys"
    static let evidence = "evidence"
    static let usage = "usage"
    static let communityReports = "community_reports"
    static let volunteers = "volunteers"
    static let emergencyEvents = "emergency_events"
    static let emergencyRelayLogs = "emergency_relay_logs"
    static let locationShares = "location_shares"
    static let assistanceRequests = "assistance_requests"
    static let notifications = "notifications"
    static let fcmTokens = "fcm_tokens"
    static let confirmations = "confirmations"
    static let flags = "flags"
    static let acknowledgments = "acknowledgments"
    static let feedback = "feedback"
}

// MARK: - Enums (Exact wire strings validated by firestore.rules)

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

/// Explicit 7-state client emergency delivery lifecycle matching KMP `:shared` `EmergencyDeliveryState`.
/// Strictly distinguishes backend cloud acceptance (`submittedToBackend`) from external SMS/responder confirmation (`deliveryConfirmed`).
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

    func toFirestoreDeliveryStatus(meshRelayed: Bool = false) -> IncidentDeliveryStatus {
        switch self {
        case .created, .storedLocally, .pendingSync, .deliveryFailed:
            return meshRelayed ? .relayedMesh : .queuedOffline
        case .submittedToBackend, .cancelled:
            return .syncedCloud
        case .deliveryConfirmed:
            return .delivered
        }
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

    static func fromDocument(_ doc: DocumentSnapshot) -> EmergencyAcknowledgmentRecord? {
        guard let data = doc.data() else { return nil }
        return EmergencyAcknowledgmentRecord(
            incidentId: (data["incidentId"] as? String) ?? "",
            responderUid: (data["responderUid"] as? String) ?? doc.documentID,
            responderName: (data["responderName"] as? String) ?? "Trusted Contact",
            responseStatus: (data["responseStatus"] as? String) ?? "ACKNOWLEDGED",
            note: (data["note"] as? String) ?? "",
            acknowledgedAt: (data["acknowledgedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 1. users/{uid}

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

    /// Merges incoming authentication metadata into an existing `users/{uid}` document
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

    func toFirestoreData(isCreate: Bool) -> [String: Any] {
        let allowedProviders = ["google.com", "apple.com", "password", "multi"]
        let safeProvider = allowedProviders.contains(authProvider) ? authProvider : "password"
        let allowedStatuses = ["ACTIVE", "PENDING_VERIFICATION", "DEACTIVATED"]
        let safeStatus = allowedStatuses.contains(accountStatus) ? accountStatus : "ACTIVE"
        let safeLinked = Array(linkedProviders.prefix(5))

        var data: [String: Any] = [
            "userId": userId,
            "fullName": InputValidator.sanitizePlainText(fullName.isEmpty ? Self.defaultMemberName : fullName, maxLength: 80),
            "email": InputValidator.sanitizePlainText(email, maxLength: 120),
            "phone": InputValidator.sanitizePlainText(phone, maxLength: 24),
            "dob": InputValidator.sanitizePlainText(dob, maxLength: 32),
            "address": InputValidator.sanitizePlainText(address, maxLength: 200),
            "bloodGroup": InputValidator.sanitizePlainText(bloodGroup, maxLength: 16),
            "medicalNotes": InputValidator.sanitizePlainText(medicalNotes, maxLength: 300),
            "photoUri": InputValidator.sanitizePlainText(photoUri, maxLength: 500),
            "language": language.rawValue,
            "twoFactorEnabled": twoFactorEnabled,
            "volunteerMode": volunteerMode,
            "shakeSosEnabled": shakeSosEnabled,
            "silentSosDefault": silentSosDefault,
            "autoAudioRecord": autoAudioRecord,
            "trustedDevicesCount": min(20, max(0, trustedDevicesCount)),
            "authProvider": safeProvider,
            "linkedProviders": safeLinked,
            "profileCompleted": profileCompleted,
            "accountStatus": safeStatus,
            "isPrivateRelayEmail": isPrivateRelayEmail,
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if isCreate {
            data["createdAt"] = FieldValue.serverTimestamp()
        }
        return data
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> UserProfileRecord? {
        guard let data = doc.data() else { return nil }
        return UserProfileRecord(
            userId: (data["userId"] as? String) ?? doc.documentID,
            fullName: (data["fullName"] as? String) ?? "",
            email: (data["email"] as? String) ?? "",
            phone: (data["phone"] as? String) ?? "",
            dob: (data["dob"] as? String) ?? "",
            address: (data["address"] as? String) ?? "",
            bloodGroup: (data["bloodGroup"] as? String) ?? "",
            medicalNotes: (data["medicalNotes"] as? String) ?? "",
            photoUri: (data["photoUri"] as? String) ?? "",
            language: SupportedLanguage(rawValue: (data["language"] as? String) ?? "en") ?? .en,
            twoFactorEnabled: (data["twoFactorEnabled"] as? Bool) ?? false,
            volunteerMode: (data["volunteerMode"] as? Bool) ?? false,
            shakeSosEnabled: (data["shakeSosEnabled"] as? Bool) ?? true,
            silentSosDefault: (data["silentSosDefault"] as? Bool) ?? false,
            autoAudioRecord: (data["autoAudioRecord"] as? Bool) ?? false,
            trustedDevicesCount: (data["trustedDevicesCount"] as? Int) ?? 1,
            authProvider: (data["authProvider"] as? String) ?? "password",
            linkedProviders: (data["linkedProviders"] as? [String]) ?? [],
            profileCompleted: (data["profileCompleted"] as? Bool) ?? false,
            accountStatus: (data["accountStatus"] as? String) ?? "ACTIVE",
            isPrivateRelayEmail: (data["isPrivateRelayEmail"] as? Bool) ?? false,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 2. users/{uid}/guardians/{guardianId}

struct GuardianRecord: Identifiable, Equatable {
    var id: String
    var name: String
    var phone: String
    var email: String = ""
    var guardianUid: String = ""
    var relation: String
    var priority: Int = 1
    var verified: Bool = false
    /// Preference toggle only — does NOT grant cross-user Firestore live-tracking access.
    var liveShareEnabled: Bool = false
    var inviteStatus: GuardianInviteStatus = .invited
    var createdAt: Date?
    var updatedAt: Date?

    func toFirestoreData(isCreate: Bool) -> [String: Any] {
        var data: [String: Any] = [
            "name": InputValidator.sanitizePlainText(name, maxLength: 80),
            "phone": InputValidator.sanitizePlainText(phone, maxLength: 30),
            "email": InputValidator.sanitizePlainText(email.lowercased(), maxLength: 160),
            "guardianUid": InputValidator.sanitizePlainText(guardianUid, maxLength: 128),
            "relation": InputValidator.sanitizePlainText(relation, maxLength: 40),
            "priority": min(10, max(1, priority)),
            "verified": verified,
            "liveShareEnabled": liveShareEnabled,
            "inviteStatus": inviteStatus.rawValue,
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if isCreate {
            data["createdAt"] = FieldValue.serverTimestamp()
        }
        return data
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> GuardianRecord? {
        guard let data = doc.data() else { return nil }
        return GuardianRecord(
            id: doc.documentID,
            name: (data["name"] as? String) ?? "",
            phone: (data["phone"] as? String) ?? "",
            email: (data["email"] as? String) ?? "",
            guardianUid: (data["guardianUid"] as? String) ?? "",
            relation: (data["relation"] as? String) ?? "",
            priority: (data["priority"] as? Int) ?? 1,
            verified: (data["verified"] as? Bool) ?? false,
            liveShareEnabled: (data["liveShareEnabled"] as? Bool) ?? false,
            inviteStatus: GuardianInviteStatus(rawValue: (data["inviteStatus"] as? String) ?? "INVITED") ?? .invited,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 3. users/{uid}/incidents/{incidentId}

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

    func toFirestoreCreateData() -> [String: Any] {
        [
            "triggerType": triggerType.rawValue,
            "status": status.rawValue,
            "silentMode": silentMode,
            "latitude": latitude,
            "longitude": longitude,
            "locationLabel": InputValidator.sanitizePlainText(locationLabel, maxLength: 180),
            "deliveryStatus": deliveryStatus.rawValue,
            "meshHops": min(50, max(0, meshHops)),
            "aiSummary": InputValidator.sanitizePlainText(aiSummary, maxLength: 500),
            "audioEvidenceId": InputValidator.sanitizePlainText(audioEvidenceId, maxLength: 80),
            "notes": InputValidator.sanitizePlainText(notes, maxLength: 500),
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp()
        ]
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> IncidentRecord? {
        guard let data = doc.data() else { return nil }
        return IncidentRecord(
            id: doc.documentID,
            triggerType: IncidentTriggerType(rawValue: (data["triggerType"] as? String) ?? "BUTTON") ?? .button,
            status: IncidentStatus(rawValue: (data["status"] as? String) ?? "ACTIVE") ?? .active,
            silentMode: (data["silentMode"] as? Bool) ?? false,
            latitude: (data["latitude"] as? Double) ?? 0.0,
            longitude: (data["longitude"] as? Double) ?? 0.0,
            locationLabel: (data["locationLabel"] as? String) ?? "",
            deliveryStatus: IncidentDeliveryStatus(rawValue: (data["deliveryStatus"] as? String) ?? "SYNCED_CLOUD") ?? .syncedCloud,
            meshHops: (data["meshHops"] as? Int) ?? 0,
            aiSummary: (data["aiSummary"] as? String) ?? "",
            audioEvidenceId: (data["audioEvidenceId"] as? String) ?? "",
            notes: (data["notes"] as? String) ?? "",
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 4. users/{uid}/journeys/{journeyId}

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
    /// Strictly local display field — NEVER persisted to Firestore (mirrors Android `@Exclude`).
    var localDistanceMeters: Double? = nil
    var createdAt: Date?
    var updatedAt: Date?

    func toFirestoreCreateData() -> [String: Any] {
        [
            "originLabel": InputValidator.sanitizePlainText(originLabel, maxLength: 140),
            "destinationLabel": InputValidator.sanitizePlainText(destinationLabel, maxLength: 140),
            "routeType": routeType.rawValue,
            "etaMinutes": min(600, max(1, etaMinutes)),
            "checkInMinutes": min(120, max(1, checkInMinutes)),
            "status": status.rawValue,
            "sharedWithGuardians": sharedWithGuardians,
            "autoSosEnabled": autoSosEnabled,
            "missedCheckIns": min(50, max(0, missedCheckIns)),
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp()
        ]
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> SafeJourneyRecord? {
        guard let data = doc.data() else { return nil }
        return SafeJourneyRecord(
            id: doc.documentID,
            originLabel: (data["originLabel"] as? String) ?? "",
            destinationLabel: (data["destinationLabel"] as? String) ?? "",
            routeType: JourneyRouteType(rawValue: (data["routeType"] as? String) ?? "BALANCED") ?? .balanced,
            etaMinutes: (data["etaMinutes"] as? Int) ?? 15,
            checkInMinutes: (data["checkInMinutes"] as? Int) ?? 10,
            status: JourneyStatus(rawValue: (data["status"] as? String) ?? "ACTIVE") ?? .active,
            sharedWithGuardians: (data["sharedWithGuardians"] as? Bool) ?? false,
            autoSosEnabled: (data["autoSosEnabled"] as? Bool) ?? false,
            missedCheckIns: (data["missedCheckIns"] as? Int) ?? 0,
            localDistanceMeters: nil,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 5. users/{uid}/evidence/{evidenceId}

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

    func toFirestoreCreateData() -> [String: Any] {
        [
            "incidentId": InputValidator.sanitizePlainText(incidentId, maxLength: 80),
            "mediaType": mediaType.rawValue,
            "title": InputValidator.sanitizePlainText(title, maxLength: 120),
            "durationSec": min(14_400, max(0, durationSec)),
            "encrypted": encrypted,
            "checksum": InputValidator.sanitizePlainText(checksum, maxLength: 128),
            "latitude": latitude,
            "longitude": longitude,
            "locationLabel": InputValidator.sanitizePlainText(locationLabel, maxLength: 180),
            "localFileName": localFileName,
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp()
        ]
    }
}

// MARK: - 6. users/{uid}/usage/{yyyy-MM-dd}

struct DailyUsageRecord: Identifiable, Equatable {
    var id: String { dayKey }
    var dayKey: String
    var aiRequestsCount: Int
    var lastRequestAt: Date?
    var updatedAt: Date?
}

// MARK: - 7. community_reports/{reportId}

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

    func toFirestoreCreateData() -> [String: Any] {
        let validCoords = hasRealCoordinates &&
            !latitude.isNaN && !longitude.isNaN &&
            latitude >= -90.0 && latitude <= 90.0 &&
            longitude >= -180.0 && longitude <= 180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
        var data: [String: Any] = [
            "authorUid": authorUid,
            "visibility": "COMMUNITY",
            "anonymous": anonymous,
            "reporterLabel": anonymous ? "Anonymous" : InputValidator.sanitizePlainText(reporterLabel, maxLength: 80),
            "category": category.rawValue,
            "severity": severity.rawValue,
            "locationLabel": InputValidator.sanitizePlainText(locationLabel, maxLength: 160),
            "mapX": min(1.0, max(0.0, mapX)),
            "mapY": min(1.0, max(0.0, mapY)),
            "latitude": validCoords ? latitude : 0.0,
            "longitude": validCoords ? longitude : 0.0,
            "hasRealCoordinates": validCoords,
            "description": InputValidator.sanitizePlainText(description, maxLength: 600),
            "hasEvidencePhoto": hasEvidencePhoto,
            "status": CommunityReportStatus.open.rawValue,
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if !mediaUrl.isEmpty {
            data["mediaUrl"] = InputValidator.sanitizePlainText(mediaUrl, maxLength: 500)
        }
        return data
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> CommunityReportRecord? {
        guard let data = doc.data() else { return nil }
        let lat = (data["latitude"] as? Double) ?? 0.0
        let lng = (data["longitude"] as? Double) ?? 0.0
        let hasCoords = (data["hasRealCoordinates"] as? Bool) ?? (!(lat == 0.0 && lng == 0.0))
        return CommunityReportRecord(
            id: doc.documentID,
            authorUid: (data["authorUid"] as? String) ?? "",
            visibility: (data["visibility"] as? String) ?? "COMMUNITY",
            anonymous: (data["anonymous"] as? Bool) ?? true,
            reporterLabel: (data["reporterLabel"] as? String) ?? "Anonymous",
            category: CommunityReportCategory(rawValue: (data["category"] as? String) ?? "UNSAFE_LOCATION") ?? .unsafeLocation,
            severity: CommunityReportSeverity(rawValue: (data["severity"] as? String) ?? "MEDIUM") ?? .medium,
            locationLabel: (data["locationLabel"] as? String) ?? "",
            mapX: (data["mapX"] as? Double) ?? 0.5,
            mapY: (data["mapY"] as? Double) ?? 0.5,
            latitude: lat,
            longitude: lng,
            hasRealCoordinates: hasCoords,
            description: (data["description"] as? String) ?? "",
            hasEvidencePhoto: (data["hasEvidencePhoto"] as? Bool) ?? false,
            mediaUrl: (data["mediaUrl"] as? String) ?? "",
            status: CommunityReportStatus(rawValue: (data["status"] as? String) ?? "OPEN") ?? .open,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 8. volunteers/{volunteerId}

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

    func toFirestoreData(isCreate: Bool) -> [String: Any] {
        let validCoords = locationSharingEnabled &&
            !latitude.isNaN && !longitude.isNaN &&
            latitude >= -90.0 && latitude <= 90.0 &&
            longitude >= -180.0 && longitude <= 180.0 &&
            !(latitude == 0.0 && longitude == 0.0)
        var data: [String: Any] = [
            "userId": userId,
            "visibility": "PUBLIC",
            "displayName": InputValidator.sanitizePlainText(displayName, maxLength: 80),
            "areaLabel": InputValidator.sanitizePlainText(areaLabel, maxLength: 140),
            "available": available,
            "radiusKm": min(25, max(1, radiusKm)),
            "skills": InputValidator.sanitizePlainText(skills, maxLength: 200),
            "verificationStatus": "SELF_REGISTERED",
            "latitude": validCoords ? latitude : 0.0,
            "longitude": validCoords ? longitude : 0.0,
            "locationSharingEnabled": validCoords,
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if isCreate {
            data["createdAt"] = FieldValue.serverTimestamp()
        }
        return data
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> VolunteerProfileRecord? {
        guard let data = doc.data() else { return nil }
        return VolunteerProfileRecord(
            id: doc.documentID,
            userId: (data["userId"] as? String) ?? doc.documentID,
            visibility: (data["visibility"] as? String) ?? "PUBLIC",
            displayName: (data["displayName"] as? String) ?? "",
            areaLabel: (data["areaLabel"] as? String) ?? "",
            available: (data["available"] as? Bool) ?? false,
            radiusKm: (data["radiusKm"] as? Int) ?? 3,
            skills: (data["skills"] as? String) ?? "",
            verificationStatus: (data["verificationStatus"] as? String) ?? "SELF_REGISTERED",
            latitude: (data["latitude"] as? Double) ?? 0.0,
            longitude: (data["longitude"] as? Double) ?? 0.0,
            locationSharingEnabled: (data["locationSharingEnabled"] as? Bool) ?? false,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 9. emergency_events/{incidentId} (STRICTLY OWNER WRITE-ONLY ON iOS)

struct EmergencyLocationPayload: Equatable {
    var latitude: Double
    var longitude: Double
    var label: String
    var available: Bool

    /// Exact 4-key map required by `firestore.rules` `validEmergencyLocation`.
    func toFirestoreMap() -> [String: Any] {
        [
            "latitude": latitude,
            "longitude": longitude,
            "label": InputValidator.sanitizePlainText(label, maxLength: 180),
            "available": available
        ]
    }
}

/// Strictly write-only model for `emergency_events/{incidentId}`.
/// Never includes Normal PIN, Duress PIN, or PIN hashes. Never read by iOS clients.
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

    func toFirestoreCreateData() -> [String: Any] {
        [
            "incidentId": incidentId,
            "userId": userId,
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp(),
            "emergencyType": emergencyType.rawValue,
            "status": status.rawValue,
            "lifecycleStatus": lifecycleStatus.rawValue,
            "authorizedRecipientUids": Array(Set(authorizedRecipientUids.filter { !$0.isEmpty && $0 != userId })).prefix(10).map { $0 },
            "location": location.toFirestoreMap(),
            "locationAccuracy": min(50_000.0, max(-1.0, locationAccuracy)),
            "relayStatus": relayStatus.rawValue
        ]
    }

    func toFirestoreUpdateData() -> [String: Any] {
        [
            "updatedAt": FieldValue.serverTimestamp(),
            "status": status.rawValue,
            "lifecycleStatus": lifecycleStatus.rawValue,
            "location": location.toFirestoreMap(),
            "locationAccuracy": min(50_000.0, max(-1.0, locationAccuracy)),
            "relayStatus": relayStatus.rawValue
        ]
    }
}

// MARK: - 10. emergency_relay_logs/{relayLogId}

struct EmergencyRelayLogRecord: Identifiable, Equatable {
    var id: String
    var incidentId: String
    var relayUserId: String
    var relayDeviceReference: String
    var relayStatus: RelayLogStatus
    var hopCount: Int

    func toFirestoreCreateData() -> [String: Any] {
        [
            "incidentId": InputValidator.sanitizePlainText(incidentId, maxLength: 80),
            "relayUserId": relayUserId,
            "relayDeviceReference": InputValidator.sanitizePlainText(relayDeviceReference, maxLength: 80),
            "receivedAt": FieldValue.serverTimestamp(),
            "forwardedAt": FieldValue.serverTimestamp(),
            "relayStatus": relayStatus.rawValue,
            "hopCount": min(10, max(0, hopCount))
        ]
    }
}

// MARK: - 11. location_shares/{shareId}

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

    func toFirestoreData(isCreate: Bool) -> [String: Any] {
        var data: [String: Any] = [
            "ownerUid": ownerUid,
            "ownerName": InputValidator.sanitizePlainText(ownerName, maxLength: 80),
            "active": active,
            "latitude": latitude,
            "longitude": longitude,
            "accuracyMeters": max(-1.0, accuracyMeters),
            "locationLabel": InputValidator.sanitizePlainText(locationLabel, maxLength: 160),
            "sharedWithEmails": Array(Set(sharedWithEmails.map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }.filter { !$0.isEmpty })).prefix(10).map { $0 },
            "sharedWithUids": Array(Set(sharedWithUids.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }.filter { !$0.isEmpty })).prefix(10).map { $0 },
            "expiresAtMs": expiresAtMs,
            "updatedAt": FieldValue.serverTimestamp()
        ]
        if isCreate {
            data["createdAt"] = FieldValue.serverTimestamp()
        }
        return data
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> LiveLocationShareRecord? {
        guard let data = doc.data() else { return nil }
        return LiveLocationShareRecord(
            id: doc.documentID,
            ownerUid: (data["ownerUid"] as? String) ?? doc.documentID,
            ownerName: (data["ownerName"] as? String) ?? "",
            active: (data["active"] as? Bool) ?? false,
            latitude: (data["latitude"] as? Double) ?? 0.0,
            longitude: (data["longitude"] as? Double) ?? 0.0,
            accuracyMeters: (data["accuracyMeters"] as? Double) ?? -1.0,
            locationLabel: (data["locationLabel"] as? String) ?? "",
            sharedWithEmails: (data["sharedWithEmails"] as? [String]) ?? [],
            sharedWithUids: (data["sharedWithUids"] as? [String]) ?? [],
            expiresAtMs: (data["expiresAtMs"] as? Int64) ?? 0,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue(),
            updatedAt: (data["updatedAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 12. assistance_requests/{requestId}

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

    func toFirestoreCreateData() -> [String: Any] {
        let computedExpiry = expiresAtMs > 0
            ? expiresAtMs
            : Int64((Date().timeIntervalSince1970 + 3600) * 1000)
        return [
            "requesterUid": requesterUid,
            "requesterName": InputValidator.sanitizePlainText(requesterName, maxLength: 80),
            "volunteerUid": volunteerUid,
            "volunteerName": InputValidator.sanitizePlainText(volunteerName, maxLength: 80),
            "message": InputValidator.sanitizePlainText(message, maxLength: 300),
            "locationLabel": InputValidator.sanitizePlainText(locationLabel, maxLength: 160),
            "latitude": latitude,
            "longitude": longitude,
            "status": "PENDING",
            "expiresAtMs": computedExpiry,
            "createdAt": FieldValue.serverTimestamp(),
            "updatedAt": FieldValue.serverTimestamp()
        ]
    }

    static func fromDocument(_ doc: DocumentSnapshot) -> CommunityAssistanceRequestRecord? {
        guard let data = doc.data() else { return nil }
        return CommunityAssistanceRequestRecord(
            id: doc.documentID,
            requesterUid: (data["requesterUid"] as? String) ?? "",
            requesterName: (data["requesterName"] as? String) ?? "",
            volunteerUid: (data["volunteerUid"] as? String) ?? "",
            volunteerName: (data["volunteerName"] as? String) ?? "",
            message: (data["message"] as? String) ?? "",
            locationLabel: (data["locationLabel"] as? String) ?? "",
            latitude: (data["latitude"] as? Double) ?? 0.0,
            longitude: (data["longitude"] as? Double) ?? 0.0,
            status: (data["status"] as? String) ?? "PENDING",
            expiresAtMs: (data["expiresAtMs"] as? Int64) ?? 0,
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue()
        )
    }
}

// MARK: - 13. users/{uid}/notifications/{notificationId}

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

    static func fromDocument(_ doc: DocumentSnapshot) -> UserNotificationRecord? {
        guard let data = doc.data() else { return nil }
        return UserNotificationRecord(
            id: doc.documentID,
            title: (data["title"] as? String) ?? "",
            body: (data["body"] as? String) ?? "",
            category: (data["category"] as? String) ?? "SYSTEM",
            severity: (data["severity"] as? String) ?? "INFO",
            status: (data["status"] as? String) ?? "CREATED",
            read: (data["read"] as? Bool) ?? false,
            incidentId: (data["incidentId"] as? String) ?? "",
            requestId: (data["requestId"] as? String) ?? "",
            createdAt: (data["createdAt"] as? Timestamp)?.dateValue()
        )
    }
}
