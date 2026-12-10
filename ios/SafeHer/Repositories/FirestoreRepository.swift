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
        if let err = InputValidator.validateFullName(profile.fullName) {
            throw FirestoreRepositoryError.validation(err)
        }
        if !profile.email.isEmpty, let err = InputValidator.validateEmail(profile.email) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validatePhone(profile.phone, required: false) {
            throw FirestoreRepositoryError.validation(err)
        }
        let db = try firebaseConfig.firestore()
        let docRef = db.collection(SafeHerCollection.users).document(profile.userId)
        let existing = try? await docRef.getDocument()
        let isCreate = !(existing?.exists ?? false)
        var payload = profile.toFirestoreData(isCreate: isCreate)
        if !isCreate {
            payload.removeValue(forKey: "userId")
            payload.removeValue(forKey: "createdAt")
            try await docRef.updateData(payload)
        } else {
            try await docRef.setData(payload, merge: false)
        }
    }

    /// Synchronizes `users/{uid}` non-destructively after Sign in with Apple or Email/Password auth.
    /// Guarantees returning Apple logins (which omit name/email) never overwrite existing non-empty fields.
    func syncUserProfileAfterAuth(session: AuthSession) async throws -> UserProfileRecord {
        let db = try firebaseConfig.firestore()
        let docRef = db.collection(SafeHerCollection.users).document(session.uid)
        let snapshot = try? await docRef.getDocument()
        let existing = snapshot.flatMap(UserProfileRecord.fromDocument)
        let merged = UserProfileRecord.mergedNonDestructively(
            existing: existing,
            uid: session.uid,
            incomingName: session.displayName,
            incomingEmail: session.email,
            incomingPhotoUri: session.photoUrl,
            providerId: session.authProvider,
            providerIds: session.linkedProviders,
            emailVerified: session.isEmailVerified
        )
        if existing == nil {
            try await docRef.setData(merged.toFirestoreData(isCreate: true), merge: false)
        } else {
            var updatePayload = merged.toFirestoreData(isCreate: false)
            updatePayload.removeValue(forKey: "userId")
            updatePayload.removeValue(forKey: "createdAt")
            try await docRef.updateData(updatePayload)
        }
        return merged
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

    func fetchSharedWithMeLocations(userUid: String, userEmail: String) async throws -> [LiveLocationShareRecord] {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        let db = try firebaseConfig.firestore()
        var merged: [String: LiveLocationShareRecord] = [:]

        if !userUid.isEmpty {
            let uidSnap = try? await db
                .collection(SafeHerCollection.locationShares)
                .whereField("active", isEqualTo: true)
                .whereField("sharedWithUids", arrayContains: userUid)
                .whereField("expiresAtMs", isGreaterThan: nowMs)
                .limit(to: 20)
                .getDocuments()
            uidSnap?.documents.compactMap(LiveLocationShareRecord.fromDocument).forEach { merged[$0.ownerUid] = $0 }
        }

        let normalized = userEmail.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if !normalized.isEmpty {
            let emailSnap = try? await db
                .collection(SafeHerCollection.locationShares)
                .whereField("active", isEqualTo: true)
                .whereField("sharedWithEmails", arrayContains: normalized)
                .whereField("expiresAtMs", isGreaterThan: nowMs)
                .limit(to: 20)
                .getDocuments()
            emailSnap?.documents.compactMap(LiveLocationShareRecord.fromDocument).forEach { merged[$0.ownerUid] = $0 }
        }
        return Array(merged.values).filter { $0.expiresAtMs > nowMs }
    }

    // MARK: - 7D. Real-Time Snapshot Listeners (Phase 4 Cross-Platform Sync)

    func observeCommunityReports(
        limit: Int = 40,
        onUpdate: @escaping ([CommunityReportRecord]) -> Void
    ) -> ListenerRegistration? {
        guard let db = try? firebaseConfig.firestore() else { return nil }
        return db
            .collection(SafeHerCollection.communityReports)
            .whereField("visibility", isEqualTo: "COMMUNITY")
            .limit(to: limit)
            .addSnapshotListener { snapshot, _ in
                guard let docs = snapshot?.documents else { return }
                let items = docs.compactMap(CommunityReportRecord.fromDocument)
                    .sorted { ($0.createdAt ?? .distantPast) > ($1.createdAt ?? .distantPast) }
                onUpdate(items)
            }
    }

    func observeNotifications(
        uid: String,
        limit: Int = 40,
        onUpdate: @escaping ([UserNotificationRecord]) -> Void
    ) -> ListenerRegistration? {
        guard !uid.isEmpty, let db = try? firebaseConfig.firestore() else { return nil }
        return db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.notifications)
            .limit(to: limit)
            .addSnapshotListener { snapshot, _ in
                guard let docs = snapshot?.documents else { return }
                let items = docs.compactMap(UserNotificationRecord.fromDocument)
                    .sorted { ($0.createdAt ?? .distantPast) > ($1.createdAt ?? .distantPast) }
                onUpdate(items)
            }
    }

    func observeSharedWithMeLocations(
        userUid: String,
        onUpdate: @escaping ([LiveLocationShareRecord]) -> Void
    ) -> ListenerRegistration? {
        guard !userUid.isEmpty, let db = try? firebaseConfig.firestore() else { return nil }
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        return db
            .collection(SafeHerCollection.locationShares)
            .whereField("active", isEqualTo: true)
            .whereField("sharedWithUids", arrayContains: userUid)
            .whereField("expiresAtMs", isGreaterThan: nowMs)
            .limit(to: 20)
            .addSnapshotListener { snapshot, _ in
                let currentMs = Int64(Date().timeIntervalSince1970 * 1000)
                let items = (snapshot?.documents.compactMap(LiveLocationShareRecord.fromDocument) ?? [])
                    .filter { $0.expiresAtMs > currentMs }
                onUpdate(items)
            }
    }

    // MARK: - 7E. FCM Token Registration, Notifications & Confirmations

    func registerFcmToken(uid: String, deviceId: String, token: String) async throws {
        guard !uid.isEmpty, !token.isEmpty else { return }
        let db = try firebaseConfig.firestore()
        let safeDevice = InputValidator.sanitizePlainText(deviceId, maxLength: 100)
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.fcmTokens)
            .document(safeDevice)
            .setData([
                "token": token,
                "platform": "IOS",
                "deviceId": safeDevice,
                "createdAt": FieldValue.serverTimestamp(),
                "updatedAt": FieldValue.serverTimestamp()
            ], merge: true)
    }

    func removeFcmToken(uid: String, deviceId: String) async throws {
        guard !uid.isEmpty else { return }
        let db = try firebaseConfig.firestore()
        let safeDevice = InputValidator.sanitizePlainText(deviceId, maxLength: 100)
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.fcmTokens)
            .document(safeDevice)
            .delete()
    }

    func acknowledgeNotification(uid: String, notificationId: String) async throws {
        guard !uid.isEmpty, !notificationId.isEmpty else { return }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.notifications)
            .document(notificationId)
            .updateData([
                "read": true,
                "status": "ACKNOWLEDGED",
                "acknowledgedAt": FieldValue.serverTimestamp()
            ])
    }

    func confirmCommunityReport(reportId: String, uid: String) async throws {
        guard !reportId.isEmpty, !uid.isEmpty else { return }
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.communityReports)
            .document(reportId)
            .collection(SafeHerCollection.confirmations)
            .document(uid)
            .setData([
                "uid": uid,
                "reportId": reportId,
                "createdAt": FieldValue.serverTimestamp()
            ], merge: false)
    }

    func flagCommunityReport(reportId: String, uid: String, reason: String, details: String = "") async throws {
        guard !reportId.isEmpty, !uid.isEmpty else { return }
        let allowed = Set(["INACCURATE", "SPAM", "ABUSIVE", "DUPLICATE", "RESOLVED_ON_SITE"])
        let cleanReason = allowed.contains(reason.uppercased()) ? reason.uppercased() : "INACCURATE"
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.communityReports)
            .document(reportId)
            .collection(SafeHerCollection.flags)
            .document(uid)
            .setData([
                "flaggerUid": uid,
                "reportId": reportId,
                "reason": cleanReason,
                "details": InputValidator.sanitizePlainText(details, maxLength: 300),
                "createdAt": FieldValue.serverTimestamp()
            ], merge: false)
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

    func getEmergencyEventStatus(incidentId: String) async -> IncidentStatus? {
        guard !incidentId.isEmpty, let db = try? firebaseConfig.firestore() else { return nil }
        guard let snap = try? await db
            .collection(SafeHerCollection.emergencyEvents)
            .document(incidentId)
            .getDocument(),
            snap.exists,
            let raw = snap.data()?["status"] as? String
        else { return nil }
        return IncidentStatus(rawValue: raw)
    }

    func acknowledgeEmergencyIncident(
        incidentId: String,
        responderUid: String,
        responderName: String,
        responseStatus: String = "ACKNOWLEDGED",
        note: String = ""
    ) async throws {
        guard !incidentId.isEmpty, !responderUid.isEmpty else { return }
        let normalized = responseStatus.uppercased() == "RESPONDING" ? "RESPONDING" : "ACKNOWLEDGED"
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.emergencyEvents)
            .document(incidentId)
            .collection(SafeHerCollection.acknowledgments)
            .document(responderUid)
            .setData([
                "incidentId": incidentId,
                "responderUid": responderUid,
                "responderName": InputValidator.sanitizePlainText(responderName, maxLength: 80),
                "responseStatus": normalized,
                "note": InputValidator.sanitizePlainText(note, maxLength: 240),
                "acknowledgedAt": FieldValue.serverTimestamp()
            ], merge: true)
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
    /// Intentionally excludes `usage` because `firestore.rules` forbids client deletion to prevent AI quota resets.
    func deleteAccountData(uid: String) async throws {
        let db = try firebaseConfig.firestore()
        let userDoc = db.collection(SafeHerCollection.users).document(uid)
        var refs: [DocumentReference] = []

        for sub in [
            SafeHerCollection.guardians,
            SafeHerCollection.incidents,
            SafeHerCollection.journeys,
            SafeHerCollection.notifications,
            SafeHerCollection.fcmTokens,
            SafeHerCollection.evidence,
            SafeHerCollection.feedback
        ] {
            let snap = try await userDoc.collection(sub).getDocuments()
            refs.append(contentsOf: snap.documents.map(\.reference))
        }

        let ownerQueries: [Query] = [
            db.collection(SafeHerCollection.emergencyEvents).whereField("userId", isEqualTo: uid),
            db.collection(SafeHerCollection.emergencyRelayLogs).whereField("relayUserId", isEqualTo: uid),
            db.collection(SafeHerCollection.communityReports).whereField("authorUid", isEqualTo: uid),
            db.collection(SafeHerCollection.assistanceRequests).whereField("requesterUid", isEqualTo: uid)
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

    // MARK: - 12. Owner-Private In-App User Feedback (users/{uid}/feedback/{feedbackId})

    func submitUserFeedback(
        uid: String,
        type: String,
        category: String,
        rating: Int,
        message: String,
        appVersion: String
    ) async throws -> String {
        let allowedTypes = Set(["FEEDBACK", "BUG_REPORT", "FEATURE_REQUEST"])
        let allowedCategories = Set(["UI_UX", "LOGIN", "SOS", "LOCATION", "NOTIFICATION", "PERFORMANCE", "OTHER"])
        let cleanType = allowedTypes.contains(type.uppercased()) ? type.uppercased() : "FEEDBACK"
        let cleanCategory = allowedCategories.contains(category.uppercased()) ? category.uppercased() : "OTHER"
        let clampedRating = max(0, min(5, rating))
        let cleanMessage = InputValidator.sanitizePlainText(message, maxLength: 1200)
        guard cleanMessage.count >= 10 else {
            throw NSError(
                domain: "SafeHerFeedback",
                code: 400,
                userInfo: [NSLocalizedDescriptionKey: "Please provide at least 10 characters so our team can investigate."]
            )
        }
        let cleanVersion = InputValidator.sanitizePlainText(appVersion, maxLength: 24)
        let feedbackId = "fb_\(Int(Date().timeIntervalSince1970 * 1000))_\(UUID().uuidString.prefix(8))"
        let db = try firebaseConfig.firestore()
        try await db
            .collection(SafeHerCollection.users)
            .document(uid)
            .collection(SafeHerCollection.feedback)
            .document(feedbackId)
            .setData([
                "userId": uid,
                "type": cleanType,
                "category": cleanCategory,
                "rating": clampedRating,
                "message": cleanMessage,
                "platform": "IOS",
                "appVersion": cleanVersion.isEmpty ? "1.0.0" : cleanVersion,
                "createdAt": FieldValue.serverTimestamp()
            ], merge: false)
        return feedbackId
    }
}
