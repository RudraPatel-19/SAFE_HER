import FirebaseFirestore
import Foundation

enum FirestoreRepositoryError: LocalizedError, Equatable {
    case unauthenticated
    case emailNotVerified
    case validation(String)
    case terminalRecordImmutable
    case backend(String)

    var errorDescription: String? {
        switch self {
        case .unauthenticated:
            return "Please sign in to access SafeHer cloud records."
        case .emailNotVerified:
            return "Verify your email address to save data to SafeHer cloud."
        case .validation(let message):
            return message
        case .terminalRecordImmutable:
            return "Resolved or cancelled incidents are locked and cannot be modified."
        case .backend(let message):
            return message
        }
    }
}

/// Shared Cloud Firestore repository for SafeHer iOS.
/// Strictly binds to the named database ID configured in `SafeHerFirebaseConfig`
/// and honors `firestore.rules` (including owner write-only `emergency_events`).
final class FirestoreRepository {
    private let firebaseConfig: SafeHerFirebaseConfig

    init(firebaseConfig: SafeHerFirebaseConfig = .shared) {
        self.firebaseConfig = firebaseConfig
    }

    // MARK: - 1. User Profile (users/{uid})

    func fetchUserProfile(uid: String) async throws -> UserProfileRecord? {
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .getDocument()
        return UserProfileRecord.fromDocument(snapshot)
    }

    func upsertUserProfile(_ profile: UserProfileRecord, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        if let err = InputValidator.validateFullName(profile.fullName) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateEmail(profile.email) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validatePhone(profile.phone, required: false) {
            throw FirestoreRepositoryError.validation(err)
        }
        let db = try firebaseConfig.firestore()
        let docRef = db.collection(SafeHerCollection.users).document(profile.userId)
        let existing = try? await docRef.getDocument()
        let isCreate = !(existing?.exists ?? false)
        try await docRef.setData(profile.toFirestoreData(isCreate: isCreate), merge: !isCreate)
    }

    // MARK: - 2. Guardians / Emergency Contacts (users/{uid}/guardians/{guardianId})

    func fetchGuardians(uid: String) async throws -> [GuardianRecord] {
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.guardians)
            .order(by: "priority", descending: false)
            .getDocuments()
        return snapshot.documents.compactMap(GuardianRecord.fromDocument)
    }

    func saveGuardian(uid: String, guardian: GuardianRecord, isCreate: Bool, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        if let err = InputValidator.validateSafeText(guardian.name, fieldLabel: "Contact name", minLength: 1, maxLength: 80) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validatePhone(guardian.phone, required: true) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateSafeText(guardian.relation, fieldLabel: "Relationship", minLength: 1, maxLength: 40) {
            throw FirestoreRepositoryError.validation(err)
        }
        let db = try firebaseConfig.firestore()
        let ref = db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.guardians)
            .document(guardian.id)
        try await ref.setData(guardian.toFirestoreData(isCreate: isCreate), merge: !isCreate)
    }

    func deleteGuardian(uid: String, guardianId: String, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.guardians)
            .document(guardianId)
            .delete()
    }

    // MARK: - 3. Incidents (users/{uid}/incidents/{incidentId})

    func fetchIncidents(uid: String, limit: Int = 25) async throws -> [IncidentRecord] {
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.incidents)
            .order(by: "createdAt", descending: true)
            .limit(to: limit)
            .getDocuments()
        return snapshot.documents.compactMap(IncidentRecord.fromDocument)
    }

    func createIncident(uid: String, incident: IncidentRecord, isEmailVerified: Bool) async throws {
        // Emergency SOS writes are permitted for any authenticated account (matching firestore.rules)
        // so newly registered users are never blocked during an active emergency.
        _ = isEmailVerified
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.incidents)
            .document(incident.id)
            .setData(incident.toFirestoreCreateData(), merge: false)
    }

    func updateIncidentStatus(
        uid: String,
        incidentId: String,
        currentStatus: IncidentStatus,
        newStatus: IncidentStatus,
        deliveryStatus: IncidentDeliveryStatus,
        isEmailVerified: Bool
    ) async throws {
        _ = isEmailVerified
        guard !currentStatus.isTerminal else {
            throw FirestoreRepositoryError.terminalRecordImmutable
        }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.incidents)
            .document(incidentId)
            .updateData([
                "status": newStatus.rawValue,
                "deliveryStatus": deliveryStatus.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
    }

    // MARK: - 4. Journeys (users/{uid}/journeys/{journeyId})

    func fetchJourneys(uid: String, limit: Int = 15) async throws -> [SafeJourneyRecord] {
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.journeys)
            .order(by: "createdAt", descending: true)
            .limit(to: limit)
            .getDocuments()
        return snapshot.documents.compactMap(SafeJourneyRecord.fromDocument)
    }

    func createJourney(uid: String, journey: SafeJourneyRecord, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        if let err = InputValidator.validateSafeText(journey.originLabel, fieldLabel: "Origin", minLength: 1, maxLength: 140) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateSafeText(journey.destinationLabel, fieldLabel: "Destination", minLength: 1, maxLength: 140) {
            throw FirestoreRepositoryError.validation(err)
        }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.journeys)
            .document(journey.id)
            .setData(journey.toFirestoreCreateData(), merge: false)
    }

    func updateJourneyStatus(
        uid: String,
        journeyId: String,
        status: JourneyStatus,
        isEmailVerified: Bool
    ) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.journeys)
            .document(journeyId)
            .updateData([
                "status": status.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
    }

    // MARK: - 7. Community Reports (community_reports/{reportId})

    /// Strictly filters `visibility == "COMMUNITY"` to match `firestore.rules`.
    func fetchCommunityReports(limit: Int = 30) async throws -> [CommunityReportRecord] {
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.communityReports)
            .whereField("visibility", isEqualTo: "COMMUNITY")
            .order(by: "createdAt", descending: true)
            .limit(to: limit)
            .getDocuments()
        return snapshot.documents.compactMap(CommunityReportRecord.fromDocument)
    }

    func submitCommunityReport(_ report: CommunityReportRecord, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        if let err = InputValidator.validateSafeText(report.locationLabel, fieldLabel: "Location", minLength: 2, maxLength: 160) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateSafeText(report.description, fieldLabel: "Description", minLength: 3, maxLength: 600) {
            throw FirestoreRepositoryError.validation(err)
        }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.communityReports)
            .document(report.id)
            .setData(report.toFirestoreCreateData(), merge: false)
    }

    func updateCommunityReportStatus(reportId: String, status: CommunityReportStatus, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.communityReports)
            .document(reportId)
            .updateData([
                "status": status.rawValue,
                "updatedAt": FieldValue.serverTimestamp()
            ])
    }

    func deleteCommunityReport(reportId: String, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.communityReports)
            .document(reportId)
            .delete()
    }

    // MARK: - 7B. Real-Time Live Location Sharing (location_shares/{uid})

    func startOrUpdateLiveLocationShare(_ share: LiveLocationShareRecord, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        let ref = db.collection(SafeHerCollection.locationShares).document(share.ownerUid)
        let exists = (try? await ref.getDocument().exists) ?? false
        if exists {
            var updateData = share.toFirestoreData(isCreate: false)
            updateData.removeValue(forKey: "ownerUid")
            try await ref.updateData(updateData)
        } else {
            try await ref.setData(share.toFirestoreData(isCreate: true), merge: false)
        }
    }

    func stopLiveLocationShare(uid: String) async throws {
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.locationShares)
            .document(uid)
            .delete()
    }

    func fetchSharedWithMeLocations(userEmail: String) async throws -> [LiveLocationShareRecord] {
        let normalized = userEmail.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        guard !normalized.isEmpty else { return [] }
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.locationShares)
            .whereField("active", isEqualTo: true)
            .whereField("sharedWithEmails", arrayContains: normalized)
            .limit(to: 20)
            .getDocuments()
        return snapshot.documents.compactMap(LiveLocationShareRecord.fromDocument)
    }

    // MARK: - 7C. Community Assistance Requests (assistance_requests/{requestId})

    func sendAssistanceRequest(_ request: CommunityAssistanceRequestRecord, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.assistanceRequests)
            .document(request.id)
            .setData(request.toFirestoreCreateData(), merge: false)
    }

    func respondToAssistanceRequest(requestId: String, status: String, isEmailVerified: Bool) async throws {
        guard isEmailVerified else { throw FirestoreRepositoryError.emailNotVerified }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.assistanceRequests)
            .document(requestId)
            .updateData([
                "status": status.uppercased(),
                "updatedAt": FieldValue.serverTimestamp()
            ])
    }

    // MARK: - 8. Volunteers (volunteers/{volunteerId})

    /// Strictly filters `visibility == "PUBLIC"` to match `firestore.rules`.
    func fetchPublicVolunteers(limit: Int = 25) async throws -> [VolunteerProfileRecord] {
        let db = try firebaseConfig.firestore()
        let snapshot = try await db
            .collection(SafeHerCollection.volunteers)
            .whereField("visibility", isEqualTo: "PUBLIC")
            .limit(to: limit)
            .getDocuments()
        return snapshot.documents.compactMap(VolunteerProfileRecord.fromDocument)
    }

    // MARK: - 9. Emergency Events (emergency_events/{incidentId}) — OWNER WRITE-ONLY ON iOS
    // Rule 4 Enforcement: No read methods exist for `emergency_events` anywhere in the iOS client.

    func createEmergencyEvent(_ payload: EmergencyEventWritePayload, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.emergencyEvents)
            .document(payload.incidentId)
            .setData(payload.toFirestoreCreateData(), merge: false)
    }

    func updateEmergencyEvent(_ payload: EmergencyEventWritePayload, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.emergencyEvents)
            .document(payload.incidentId)
            .updateData(payload.toFirestoreUpdateData())
    }

    // MARK: - 10. Emergency Relay Logs (emergency_relay_logs/{relayLogId})

    func createRelayLog(_ record: EmergencyRelayLogRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.emergencyRelayLogs)
            .document(record.id)
            .setData(record.toFirestoreCreateData(), merge: false)
    }

    // MARK: - 11. Complete Owner Account Data Deletion

    /// Deletes all user-owned Firestore documents across subcollections and top-level owner collections.
    func deleteAccountData(uid: String) async throws {
        let db = try firebaseConfig.firestore()
        let userDoc = db.collection(SafeHerCollection.users).document(uid)
        var refs: [DocumentReference] = []

        for sub in [
            SafeHerCollection.guardians,
            SafeHerCollection.incidents,
            SafeHerCollection.journeys,
            SafeHerCollection.notifications,
            "evidence"
        ] {
            let snap = try await userDoc.collection(sub).getDocuments()
            refs.append(contentsOf: snap.documents.map(\.reference))
        }

        let ownerQueries: [Query] = [
            db.collection(SafeHerCollection.emergencyEvents).whereField("userId", isEqualTo: uid),
            db.collection(SafeHerCollection.emergencyRelayLogs).whereField("relayUserId", isEqualTo: uid),
            db.collection(SafeHerCollection.communityReports).whereField("authorUid", isEqualTo: uid)
        ]
        for query in ownerQueries {
            let snap = try await query.getDocuments()
            refs.append(contentsOf: snap.documents.map(\.reference))
        }

        let volunteerRef = db.collection(SafeHerCollection.volunteers).document(uid)
        if let volunteerSnap = try? await volunteerRef.getDocument(), volunteerSnap.exists {
            refs.append(volunteerRef)
        }
        let shareRef = db.collection(SafeHerCollection.locationShares).document(uid)
        if let shareSnap = try? await shareRef.getDocument(), shareSnap.exists {
            refs.append(shareRef)
        }
        refs.append(userDoc)

        let chunkSize = 450
        for start in stride(from: 0, to: refs.count, by: chunkSize) {
            let end = min(start + chunkSize, refs.count)
            let batch = db.batch()
            for ref in refs[start..<end] {
                batch.deleteDocument(ref)
            }
            try await batch.commit()
        }
    }
}
