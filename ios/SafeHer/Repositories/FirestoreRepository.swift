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

/// Supabase PostgreSQL repository for SafeHer iOS (keeps `FirestoreRepository` symbol for drop-in MVVM compatibility).
///
/// Architecture:
/// - Firebase Authentication owns user identity and issues fresh ID tokens.
/// - Every query/mutation executes against Supabase PostgREST (`public.*` tables) with `Authorization: Bearer <firebase_id_token>`.
/// - Cloud Firestore is NOT used anywhere.
final class FirestoreRepository {
    private let firebaseConfig: SafeHerFirebaseConfig
    private let supabaseConfig: SafeHerSupabaseConfig

    init(
        firebaseConfig: SafeHerFirebaseConfig = .shared,
        supabaseConfig: SafeHerSupabaseConfig = .shared
    ) {
        self.firebaseConfig = firebaseConfig
        self.supabaseConfig = supabaseConfig
    }

    // MARK: - 1. User Profile (public.user_profiles)

    func fetchUserProfile(uid: String) async throws -> UserProfileRecord? {
        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.userProfiles,
            queryItems: [
                URLQueryItem(name: "user_id", value: "eq.\(uid)"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "limit", value: "1")
            ]
        )
        return SafeHerSupabaseCodec.decodeRowArray(from: data)
            .first
            .flatMap(UserProfileRecord.fromSupabaseRow)
    }

    func upsertUserProfile(_ profile: UserProfileRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        if let err = InputValidator.validateFullName(profile.fullName) {
            throw FirestoreRepositoryError.validation(err)
        }
        if !profile.email.isEmpty, let err = InputValidator.validateEmail(profile.email) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validatePhone(profile.phone, required: false) {
            throw FirestoreRepositoryError.validation(err)
        }
        let existing = try? await fetchUserProfile(uid: profile.userId)
        let row = profile.toSupabaseRow(isCreate: existing == nil)
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.userProfiles,
            queryItems: [URLQueryItem(name: "on_conflict", value: "user_id")],
            jsonBody: row,
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func syncUserProfileAfterAuth(session: AuthSession) async throws -> UserProfileRecord {
        let existing = try? await fetchUserProfile(uid: session.uid)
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
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.userProfiles,
            queryItems: [URLQueryItem(name: "on_conflict", value: "user_id")],
            jsonBody: merged.toSupabaseRow(isCreate: existing == nil),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
        return merged
    }

    // MARK: - 2. Guardians / Emergency Contacts (public.guardians)

    func fetchGuardians(uid: String) async throws -> [GuardianRecord] {
        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.guardians,
            queryItems: [
                URLQueryItem(name: "user_id", value: "eq.\(uid)"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "order", value: "priority.asc")
            ]
        )
        return SafeHerSupabaseCodec.decodeRowArray(from: data).compactMap(GuardianRecord.fromSupabaseRow)
    }

    func saveGuardian(uid: String, guardian: GuardianRecord, isCreate: Bool, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        if let err = InputValidator.validateSafeText(guardian.name, fieldLabel: "Contact name", minLength: 1, maxLength: 80) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validatePhone(guardian.phone, required: true) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateSafeText(guardian.relation, fieldLabel: "Relationship", minLength: 1, maxLength: 40) {
            throw FirestoreRepositoryError.validation(err)
        }
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.guardians,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: guardian.toSupabaseRow(uid: uid, isCreate: isCreate),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func deleteGuardian(uid: String, guardianId: String, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "DELETE",
            table: SafeHerTable.guardians,
            queryItems: [
                URLQueryItem(name: "id", value: "eq.\(guardianId)"),
                URLQueryItem(name: "user_id", value: "eq.\(uid)")
            ],
            prefer: "return=minimal"
        )
    }

    // MARK: - 3. Incidents (public.sos_incidents)

    func fetchIncidents(uid: String, limit: Int = 25) async throws -> [IncidentRecord] {
        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.sosIncidents,
            queryItems: [
                URLQueryItem(name: "user_id", value: "eq.\(uid)"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "order", value: "created_at.desc"),
                URLQueryItem(name: "limit", value: "\(max(1, limit))")
            ]
        )
        return SafeHerSupabaseCodec.decodeRowArray(from: data).compactMap(IncidentRecord.fromSupabaseRow)
    }

    func createIncident(uid: String, incident: IncidentRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.sosIncidents,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: incident.toSupabaseRow(uid: uid),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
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
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "PATCH",
            table: SafeHerTable.sosIncidents,
            queryItems: [
                URLQueryItem(name: "id", value: "eq.\(incidentId)"),
                URLQueryItem(name: "user_id", value: "eq.\(uid)")
            ],
            jsonBody: [
                "status": newStatus.rawValue,
                "delivery_status": deliveryStatus.rawValue,
                "updated_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "return=minimal"
        )
    }

    // MARK: - 4. Journeys (public.safe_journeys)

    func fetchJourneys(uid: String, limit: Int = 15) async throws -> [SafeJourneyRecord] {
        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.safeJourneys,
            queryItems: [
                URLQueryItem(name: "user_id", value: "eq.\(uid)"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "order", value: "created_at.desc"),
                URLQueryItem(name: "limit", value: "\(max(1, limit))")
            ]
        )
        return SafeHerSupabaseCodec.decodeRowArray(from: data).compactMap(SafeJourneyRecord.fromSupabaseRow)
    }

    func createJourney(uid: String, journey: SafeJourneyRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        if let err = InputValidator.validateSafeText(journey.originLabel, fieldLabel: "Origin", minLength: 1, maxLength: 140) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateSafeText(journey.destinationLabel, fieldLabel: "Destination", minLength: 1, maxLength: 140) {
            throw FirestoreRepositoryError.validation(err)
        }
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.safeJourneys,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: journey.toSupabaseRow(uid: uid),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func updateJourneyStatus(
        uid: String,
        journeyId: String,
        status: JourneyStatus,
        isEmailVerified: Bool
    ) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "PATCH",
            table: SafeHerTable.safeJourneys,
            queryItems: [
                URLQueryItem(name: "id", value: "eq.\(journeyId)"),
                URLQueryItem(name: "user_id", value: "eq.\(uid)")
            ],
            jsonBody: [
                "status": status.rawValue,
                "updated_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "return=minimal"
        )
    }

    // MARK: - 7. Community Reports (public.community_reports)

    func fetchCommunityReports(limit: Int = 30) async throws -> [CommunityReportRecord] {
        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.communityReports,
            queryItems: [
                URLQueryItem(name: "visibility", value: "eq.COMMUNITY"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "order", value: "created_at.desc"),
                URLQueryItem(name: "limit", value: "\(max(1, limit))")
            ]
        )
        return SafeHerSupabaseCodec.decodeRowArray(from: data).compactMap(CommunityReportRecord.fromSupabaseRow)
    }

    func submitCommunityReport(_ report: CommunityReportRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        if let err = InputValidator.validateSafeText(report.locationLabel, fieldLabel: "Location", minLength: 2, maxLength: 160) {
            throw FirestoreRepositoryError.validation(err)
        }
        if let err = InputValidator.validateSafeText(report.description, fieldLabel: "Description", minLength: 3, maxLength: 600) {
            throw FirestoreRepositoryError.validation(err)
        }
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.communityReports,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: report.toSupabaseRow(),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func updateCommunityReportStatus(reportId: String, status: CommunityReportStatus, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "PATCH",
            table: SafeHerTable.communityReports,
            queryItems: [URLQueryItem(name: "id", value: "eq.\(reportId)")],
            jsonBody: [
                "status": status.rawValue,
                "updated_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "return=minimal"
        )
    }

    func deleteCommunityReport(reportId: String, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "DELETE",
            table: SafeHerTable.communityReports,
            queryItems: [URLQueryItem(name: "id", value: "eq.\(reportId)")],
            prefer: "return=minimal"
        )
    }

    // MARK: - 7B. Real-Time Live Location Sharing (public.live_location_shares)

    func startOrUpdateLiveLocationShare(_ share: LiveLocationShareRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.liveLocationShares,
            queryItems: [URLQueryItem(name: "on_conflict", value: "owner_uid")],
            jsonBody: share.toSupabaseRow(isCreate: true),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func stopLiveLocationShare(uid: String) async throws {
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "DELETE",
            table: SafeHerTable.liveLocationShares,
            queryItems: [URLQueryItem(name: "owner_uid", value: "eq.\(uid)")],
            prefer: "return=minimal"
        )
    }

    func fetchSharedWithMeLocations(userUid: String, userEmail: String) async throws -> [LiveLocationShareRecord] {
        let nowMs = Int64(Date().timeIntervalSince1970 * 1000)
        var merged: [String: LiveLocationShareRecord] = [:]

        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.liveLocationShares,
            queryItems: [
                URLQueryItem(name: "active", value: "eq.true"),
                URLQueryItem(name: "expires_at_ms", value: "gt.\(nowMs)"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "limit", value: "25")
            ]
        )
        let normalizedEmail = userEmail.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        for row in SafeHerSupabaseCodec.decodeRowArray(from: data).compactMap(LiveLocationShareRecord.fromSupabaseRow) {
            let matchesUid = !userUid.isEmpty && row.sharedWithUids.contains(userUid)
            let matchesEmail = !normalizedEmail.isEmpty && row.sharedWithEmails.contains(normalizedEmail)
            if (matchesUid || matchesEmail) && row.expiresAtMs > nowMs {
                merged[row.ownerUid] = row
            }
        }
        return Array(merged.values)
    }

    // MARK: - 7D. Live Polling Observers (Supabase PostgREST)

    func observeCommunityReports(
        limit: Int = 40,
        onUpdate: @escaping ([CommunityReportRecord]) -> Void
    ) -> ListenerRegistration? {
        let task = Task { [weak self] in
            while !Task.isCancelled {
                if let self, let items = try? await self.fetchCommunityReports(limit: limit) {
                    onUpdate(items)
                }
                try? await Task.sleep(nanoseconds: 15_000_000_000)
            }
        }
        return SafeHerObservationToken(task: task)
    }

    func observeNotifications(
        uid: String,
        limit: Int = 40,
        onUpdate: @escaping ([UserNotificationRecord]) -> Void
    ) -> ListenerRegistration? {
        guard !uid.isEmpty else { return nil }
        let task = Task { [weak self] in
            while !Task.isCancelled {
                if let self,
                   let data = try? await self.supabaseConfig.authenticatedRestRequest(
                       method: "GET",
                       table: SafeHerTable.userNotifications,
                       queryItems: [
                           URLQueryItem(name: "user_id", value: "eq.\(uid)"),
                           URLQueryItem(name: "select", value: "*"),
                           URLQueryItem(name: "order", value: "created_at.desc"),
                           URLQueryItem(name: "limit", value: "\(max(1, limit))")
                       ]
                   ) {
                    let items = SafeHerSupabaseCodec.decodeRowArray(from: data)
                        .compactMap(UserNotificationRecord.fromSupabaseRow)
                    onUpdate(items)
                }
                try? await Task.sleep(nanoseconds: 12_000_000_000)
            }
        }
        return SafeHerObservationToken(task: task)
    }

    func observeSharedWithMeLocations(
        userUid: String,
        onUpdate: @escaping ([LiveLocationShareRecord]) -> Void
    ) -> ListenerRegistration? {
        guard !userUid.isEmpty else { return nil }
        let task = Task { [weak self] in
            while !Task.isCancelled {
                if let self, let items = try? await self.fetchSharedWithMeLocations(userUid: userUid, userEmail: "") {
                    onUpdate(items)
                }
                try? await Task.sleep(nanoseconds: 10_000_000_000)
            }
        }
        return SafeHerObservationToken(task: task)
    }

    // MARK: - 7E. FCM Token Registration, Notifications & Confirmations

    func registerFcmToken(uid: String, deviceId: String, token: String) async throws {
        guard !uid.isEmpty, !token.isEmpty else { return }
        let safeDevice = InputValidator.sanitizePlainText(deviceId, maxLength: 100)
        let now = SafeHerSupabaseCodec.nowISOString()
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.fcmTokens,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: [
                "id": "\(uid)_\(safeDevice)",
                "user_id": uid,
                "token": token,
                "platform": "IOS",
                "device_id": safeDevice,
                "created_at": now,
                "updated_at": now
            ],
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func removeFcmToken(uid: String, deviceId: String) async throws {
        guard !uid.isEmpty else { return }
        let safeDevice = InputValidator.sanitizePlainText(deviceId, maxLength: 100)
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "DELETE",
            table: SafeHerTable.fcmTokens,
            queryItems: [
                URLQueryItem(name: "user_id", value: "eq.\(uid)"),
                URLQueryItem(name: "device_id", value: "eq.\(safeDevice)")
            ],
            prefer: "return=minimal"
        )
    }

    func acknowledgeNotification(uid: String, notificationId: String) async throws {
        guard !uid.isEmpty, !notificationId.isEmpty else { return }
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "PATCH",
            table: SafeHerTable.userNotifications,
            queryItems: [
                URLQueryItem(name: "id", value: "eq.\(notificationId)"),
                URLQueryItem(name: "user_id", value: "eq.\(uid)")
            ],
            jsonBody: [
                "read": true,
                "status": "ACKNOWLEDGED",
                "acknowledged_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "return=minimal"
        )
    }

    func confirmCommunityReport(reportId: String, uid: String) async throws {
        guard !reportId.isEmpty, !uid.isEmpty else { return }
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.communityReportConfirmations,
            queryItems: [URLQueryItem(name: "on_conflict", value: "report_id,uid")],
            jsonBody: [
                "report_id": reportId,
                "uid": uid,
                "created_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func flagCommunityReport(reportId: String, uid: String, reason: String, details: String = "") async throws {
        guard !reportId.isEmpty, !uid.isEmpty else { return }
        let allowed = Set(["INACCURATE", "SPAM", "ABUSIVE", "DUPLICATE", "RESOLVED_ON_SITE"])
        let cleanReason = allowed.contains(reason.uppercased()) ? reason.uppercased() : "INACCURATE"
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.communityReportFlags,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: [
                "id": "\(reportId)_\(uid)",
                "uid": uid,
                "report_id": reportId,
                "reason": cleanReason,
                "details": InputValidator.sanitizePlainText(details, maxLength: 300),
                "created_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    // MARK: - 7C. Community Assistance Requests (public.community_assistance_requests)

    func sendAssistanceRequest(_ request: CommunityAssistanceRequestRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.communityAssistanceRequests,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: request.toSupabaseRow(),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func respondToAssistanceRequest(requestId: String, status: String, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "PATCH",
            table: SafeHerTable.communityAssistanceRequests,
            queryItems: [URLQueryItem(name: "id", value: "eq.\(requestId)")],
            jsonBody: [
                "status": status.uppercased(),
                "updated_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "return=minimal"
        )
    }

    // MARK: - 8. Volunteers (public.volunteer_profiles)

    func fetchPublicVolunteers(limit: Int = 25) async throws -> [VolunteerProfileRecord] {
        let data = try await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.volunteerProfiles,
            queryItems: [
                URLQueryItem(name: "visibility", value: "eq.PUBLIC"),
                URLQueryItem(name: "select", value: "*"),
                URLQueryItem(name: "limit", value: "\(max(1, limit))")
            ]
        )
        return SafeHerSupabaseCodec.decodeRowArray(from: data).compactMap(VolunteerProfileRecord.fromSupabaseRow)
    }

    // MARK: - 9. Emergency Events (public.emergency_events)

    func createEmergencyEvent(_ payload: EmergencyEventWritePayload, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.emergencyEvents,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: payload.toSupabaseCreateRow(),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    func updateEmergencyEvent(_ payload: EmergencyEventWritePayload, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "PATCH",
            table: SafeHerTable.emergencyEvents,
            queryItems: [
                URLQueryItem(name: "id", value: "eq.\(payload.incidentId)"),
                URLQueryItem(name: "user_id", value: "eq.\(payload.userId)")
            ],
            jsonBody: payload.toSupabaseUpdateRow(),
            prefer: "return=minimal"
        )
    }

    func getEmergencyEventStatus(incidentId: String) async -> IncidentStatus? {
        guard !incidentId.isEmpty else { return nil }
        guard let data = try? await supabaseConfig.authenticatedRestRequest(
            method: "GET",
            table: SafeHerTable.emergencyEvents,
            queryItems: [
                URLQueryItem(name: "id", value: "eq.\(incidentId)"),
                URLQueryItem(name: "select", value: "status"),
                URLQueryItem(name: "limit", value: "1")
            ]
        ),
        let raw = SafeHerSupabaseCodec.decodeRowArray(from: data).first?["status"] as? String else {
            return nil
        }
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
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.emergencyAcknowledgments,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: [
                "id": "\(incidentId)_\(responderUid)",
                "incident_id": incidentId,
                "responder_uid": responderUid,
                "responder_name": InputValidator.sanitizePlainText(responderName, maxLength: 80),
                "response_status": normalized,
                "note": InputValidator.sanitizePlainText(note, maxLength: 240),
                "acknowledged_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    // MARK: - 10. Emergency Relay Logs (public.emergency_relay_logs)

    func createRelayLog(_ record: EmergencyRelayLogRecord, isEmailVerified: Bool) async throws {
        _ = isEmailVerified
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.emergencyRelayLogs,
            queryItems: [URLQueryItem(name: "on_conflict", value: "id")],
            jsonBody: record.toSupabaseRow(),
            prefer: "resolution=merge-duplicates,return=minimal"
        )
    }

    // MARK: - 11. Complete Owner Account Data Deletion

    func deleteAccountData(uid: String) async throws {
        let targets: [(table: String, ownerColumn: String)] = [
            (SafeHerTable.guardians, "user_id"),
            (SafeHerTable.sosIncidents, "user_id"),
            (SafeHerTable.safeJourneys, "user_id"),
            (SafeHerTable.userNotifications, "user_id"),
            (SafeHerTable.fcmTokens, "user_id"),
            (SafeHerTable.evidenceMetadata, "user_id"),
            (SafeHerTable.userFeedback, "user_id"),
            (SafeHerTable.emergencyEvents, "user_id"),
            (SafeHerTable.communityReports, "author_uid"),
            (SafeHerTable.communityAssistanceRequests, "requester_uid"),
            (SafeHerTable.volunteerProfiles, "user_id"),
            (SafeHerTable.liveLocationShares, "owner_uid"),
            (SafeHerTable.userProfiles, "user_id")
        ]
        for target in targets {
            _ = try? await supabaseConfig.authenticatedRestRequest(
                method: "DELETE",
                table: target.table,
                queryItems: [URLQueryItem(name: target.ownerColumn, value: "eq.\(uid)")],
                prefer: "return=minimal"
            )
        }
    }

    // MARK: - 12. Owner-Private In-App User Feedback (public.user_feedback)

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
        let clampedRating = max(1, min(5, rating == 0 ? 5 : rating))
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
        _ = try await supabaseConfig.authenticatedRestRequest(
            method: "POST",
            table: SafeHerTable.userFeedback,
            jsonBody: [
                "id": feedbackId,
                "user_id": uid,
                "type": cleanType,
                "category": cleanCategory,
                "rating": clampedRating,
                "message": cleanMessage,
                "platform": "IOS",
                "app_version": cleanVersion.isEmpty ? "1.0.0" : cleanVersion,
                "created_at": SafeHerSupabaseCodec.nowISOString()
            ],
            prefer: "return=minimal"
        )
        return feedbackId
    }
}
