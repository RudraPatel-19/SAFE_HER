import FirebaseFirestore
import SwiftUI
import UIKit

/// Dedicated Live Location Tracking, Location Sharing, Permission Management & Journey History screen.
/// Mirrors Android's LiveTrackingScreen using real CoreLocation GPS and Cloud Firestore `location_shares` + `users/{uid}/journeys`.
struct LiveTrackingView: View {
    @ObservedObject var locationService: LocationService
    @ObservedObject var profileViewModel: ProfileAndGuardiansViewModel
    let authRepository: AuthRepository
    let firestoreRepository: FirestoreRepository
    var onOpenSafeRoutes: () -> Void = {}

    @State private var durationMinutes: Int = 60
    @State private var recipientEmailInput: String = ""
    @State private var activeShare: LiveLocationShareRecord?
    @State private var incomingShares: [LiveLocationShareRecord] = []
    @State private var journeys: [SafeJourneyRecord] = []
    @State private var isBusy: Bool = false
    @State private var statusBanner: String?
    @State private var errorBanner: String?
    @State private var incomingListener: ListenerRegistration?

    private let durationChoices: [(label: String, minutes: Int)] = [
        ("15m", 15),
        ("1h", 60),
        ("4h", 240),
        ("8h", 480)
    ]

    var body: some View {
        ScrollView {
            VStack(spacing: SafeHerTheme.sectionSpacing) {
                if let error = errorBanner {
                    SafeHerStatusBanner(message: error, tone: .danger)
                }
                if let status = statusBanner {
                    SafeHerStatusBanner(message: status, tone: .success)
                }

                liveGpsAndPermissionsCard
                liveCloudSharingCard
                incomingSharesCard
                journeyHistoryCard
            }
            .padding(16)
        }
        .background(SafeHerTheme.background)
        .navigationTitle("Live Tracking & Journeys")
        .navigationBarTitleDisplayMode(.inline)
        .task {
            await loadTrackingData()
        }
        .refreshable {
            await loadTrackingData()
        }
        .onDisappear {
            incomingListener?.remove()
            incomingListener = nil
        }
    }

    private var liveGpsAndPermissionsCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Label("Real-Time GPS & Permissions", systemImage: "location.fill")
                        .font(.headline)
                        .foregroundStyle(SafeHerTheme.darkLavender)
                    Spacer()
                    StatusPill(
                        text: locationService.isAuthorized ? "Authorized" : "Action Needed",
                        color: locationService.isAuthorized ? SafeHerTheme.safeGreen : SafeHerTheme.warningAmber
                    )
                }

                Text("Permission: \(locationService.permissionSummary)")
                    .font(.subheadline)
                    .foregroundStyle(SafeHerTheme.primaryText)

                if let loc = locationService.latestLocation {
                    Text(locationService.reverseGeocodedAddress ?? String(format: "GPS %.5f, %.5f", loc.coordinate.latitude, loc.coordinate.longitude))
                        .font(.footnote.weight(.medium))
                        .foregroundStyle(SafeHerTheme.primaryText)
                    Text(String(format: "Lat %.5f, Lng %.5f • Accuracy ±%.0fm", loc.coordinate.latitude, loc.coordinate.longitude, max(0, loc.horizontalAccuracy)))
                        .font(.caption.monospaced())
                        .foregroundStyle(SafeHerTheme.secondaryText)
                } else {
                    Text("No live GPS fix acquired yet. SafeHer never fabricates coordinates.")
                        .font(.caption)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                }

                HStack(spacing: 10) {
                    Button {
                        if locationService.isAuthorized {
                            locationService.startUpdatingLocation()
                            Task { _ = await locationService.captureCurrentLocation() }
                        } else {
                            locationService.requestWhenInUseAuthorization()
                        }
                    } label: {
                        Label(locationService.isAuthorized ? "Refresh GPS" : "Grant Location", systemImage: "location.viewfinder")
                            .font(.caption.weight(.semibold))
                    }
                    .buttonStyle(.borderedProminent)
                    .tint(SafeHerTheme.darkLavender)

                    Button {
                        if let url = URL(string: UIApplication.openSettingsURLString) {
                            UIApplication.shared.open(url)
                        }
                    } label: {
                        Label("iOS Settings", systemImage: "gearshape.fill")
                            .font(.caption.weight(.semibold))
                    }
                    .buttonStyle(.bordered)
                    .tint(SafeHerTheme.darkLavender)
                }
            }
        }
    }

    private var liveCloudSharingCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 12) {
                HStack {
                    Label("Cloud Live Location Share", systemImage: "dot.radiowaves.left.and.right")
                        .font(.headline)
                        .foregroundStyle(SafeHerTheme.primaryText)
                    Spacer()
                    StatusPill(
                        text: activeShare?.active == true ? "LIVE" : "OFF",
                        color: activeShare?.active == true ? SafeHerTheme.safeGreen : SafeHerTheme.secondaryText
                    )
                }

                Text("Share your real-time GPS coordinates via Firestore `location_shares` with specific SafeHer email recipients for a bounded duration.")
                    .font(.caption)
                    .foregroundStyle(SafeHerTheme.secondaryText)

                HStack(spacing: 8) {
                    ForEach(durationChoices, id: \.minutes) { choice in
                        Button {
                            durationMinutes = choice.minutes
                        } label: {
                            Text(choice.label)
                                .font(.caption.weight(.semibold))
                                .padding(.horizontal, 12)
                                .padding(.vertical, 6)
                                .background(
                                    durationMinutes == choice.minutes
                                        ? SafeHerTheme.darkLavender
                                        : SafeHerTheme.surfaceVariant
                                )
                                .foregroundStyle(
                                    durationMinutes == choice.minutes
                                        ? Color.white
                                        : SafeHerTheme.primaryText
                                )
                                .clipShape(Capsule())
                        }
                        .buttonStyle(.plain)
                    }
                }

                TextField("Recipient SafeHer emails (comma-separated)", text: $recipientEmailInput)
                    .keyboardType(.emailAddress)
                    .textInputAutocapitalization(.never)
                    .autocorrectionDisabled()
                    .textFieldStyle(.roundedBorder)

                if let share = activeShare, share.active {
                    VStack(alignment: .leading, spacing: 6) {
                        Text("Sharing with: \(share.sharedWithEmails.isEmpty ? "Linked contacts" : share.sharedWithEmails.joined(separator: ", "))")
                            .font(.caption)
                            .foregroundStyle(SafeHerTheme.safeGreen)

                        ForEach(share.sharedWithEmails, id: \.self) { email in
                            HStack {
                                Text(email)
                                    .font(.caption.monospaced())
                                Spacer()
                                Button("Revoke") {
                                    Task { await revokeEmail(email) }
                                }
                                .font(.caption2.weight(.semibold))
                                .foregroundStyle(SafeHerTheme.emergencyRed)
                            }
                        }
                    }

                    SafeHerPrimaryButton(
                        title: "Stop Live Location Share",
                        systemImage: "stop.circle.fill",
                        tint: SafeHerTheme.emergencyRed,
                        isLoading: isBusy
                    ) {
                        Task { await stopLiveShare() }
                    }
                } else {
                    SafeHerPrimaryButton(
                        title: "Start Live Location Share",
                        systemImage: "location.north.line.fill",
                        isLoading: isBusy
                    ) {
                        Task { await startLiveShare() }
                    }
                }
            }
        }
    }

    private var incomingSharesCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                Label("Shared With Me (\(incomingShares.count))", systemImage: "person.wave.2.fill")
                    .font(.headline)
                    .foregroundStyle(SafeHerTheme.primaryText)

                if incomingShares.isEmpty {
                    Text("No active live location shares received from trusted contacts right now.")
                        .font(.footnote)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                } else {
                    ForEach(incomingShares) { share in
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text(share.ownerName.isEmpty ? "SafeHer Member" : share.ownerName)
                                    .font(.subheadline.weight(.semibold))
                                Spacer()
                                StatusPill(text: "LIVE", color: SafeHerTheme.safeGreen)
                            }
                            Text(share.locationLabel.isEmpty
                                ? String(format: "%.5f, %.5f", share.latitude, share.longitude)
                                : share.locationLabel)
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.secondaryText)
                        }
                        if share.id != incomingShares.last?.id {
                            Divider()
                        }
                    }
                }
            }
        }
    }

    private var journeyHistoryCard: some View {
        SafeHerCard {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Label("Journey Tracking History", systemImage: "clock.arrow.circlepath")
                        .font(.headline)
                        .foregroundStyle(SafeHerTheme.primaryText)
                    Spacer()
                    Button("Start Journey") {
                        onOpenSafeRoutes()
                    }
                    .font(.caption.weight(.semibold))
                    .tint(SafeHerTheme.darkLavender)
                }

                if journeys.isEmpty {
                    Text("No journeys logged yet. Start a monitored Safe Journey from the Routes tab to track check-ins and arrival history.")
                        .font(.footnote)
                        .foregroundStyle(SafeHerTheme.secondaryText)
                } else {
                    ForEach(journeys.prefix(8)) { journey in
                        VStack(alignment: .leading, spacing: 4) {
                            HStack {
                                Text(journey.destinationLabel)
                                    .font(.subheadline.weight(.semibold))
                                    .lineLimit(1)
                                Spacer()
                                StatusPill(
                                    text: journey.status.rawValue,
                                    color: journey.status == .completed
                                        ? SafeHerTheme.safeGreen
                                        : (journey.status == .active ? SafeHerTheme.darkLavender : SafeHerTheme.warningAmber)
                                )
                            }
                            Text("From \(journey.originLabel) • \(journey.routeType.displayName) • ETA \(journey.etaMinutes)m")
                                .font(.caption)
                                .foregroundStyle(SafeHerTheme.secondaryText)

                            if journey.status == .active {
                                Button("End Active Journey (Arrived Safely)") {
                                    Task { await completeJourney(journey) }
                                }
                                .font(.caption.weight(.semibold))
                                .buttonStyle(.bordered)
                                .tint(SafeHerTheme.safeGreen)
                                .padding(.top, 4)
                            }
                        }
                        if journey.id != journeys.prefix(8).last?.id {
                            Divider()
                        }
                    }
                }
            }
        }
    }

    private func loadTrackingData() async {
        guard let session = authRepository.currentSession else { return }
        if recipientEmailInput.isEmpty {
            let guardianEmails = profileViewModel.guardians
                .filter { $0.liveShareEnabled && !$0.email.isEmpty }
                .map(\.email)
            if !guardianEmails.isEmpty {
                recipientEmailInput = guardianEmails.joined(separator: ", ")
            }
        }
        do {
            async let fetchedJourneys = firestoreRepository.fetchJourneys(uid: session.uid, limit: 15)
            async let fetchedIncoming = firestoreRepository.fetchSharedWithMeLocations(
                userUid: session.uid,
                userEmail: session.email
            )
            journeys = try await fetchedJourneys
            incomingShares = try await fetchedIncoming
        } catch {
            errorBanner = error.localizedDescription
        }

        if incomingListener == nil {
            incomingListener = firestoreRepository.observeSharedWithMeLocations(userUid: session.uid) { items in
                Task { @MainActor in
                    self.incomingShares = items
                }
            }
        }
    }

    private func startLiveShare() async {
        guard let session = authRepository.currentSession else {
            errorBanner = FirestoreRepositoryError.unauthenticated.localizedDescription
            return
        }
        isBusy = true
        errorBanner = nil
        statusBanner = nil
        defer { isBusy = false }

        let captured = await locationService.captureCurrentLocation()
        guard captured.isAvailable else {
            errorBanner = "Real GPS fix unavailable (\(captured.label)). Enable Location Services and retry."
            return
        }

        let parsedEmails = recipientEmailInput
            .split(separator: ",")
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }
            .filter { !$0.isEmpty && $0.contains("@") }
        let guardianUids = profileViewModel.guardians
            .filter { $0.liveShareEnabled && !$0.guardianUid.isEmpty }
            .map(\.guardianUid)

        guard !parsedEmails.isEmpty || !guardianUids.isEmpty else {
            errorBanner = "Enter at least one valid recipient SafeHer email or enable live-share on a linked contact."
            return
        }

        let expiresAtMs = Int64((Date().timeIntervalSince1970 + Double(durationMinutes * 60)) * 1000)
        let record = LiveLocationShareRecord(
            id: session.uid,
            ownerUid: session.uid,
            ownerName: profileViewModel.profile?.fullName.isEmpty == false
                ? (profileViewModel.profile?.fullName ?? "SafeHer Member")
                : (session.displayName.isEmpty ? "SafeHer Member" : session.displayName),
            active: true,
            latitude: captured.latitude,
            longitude: captured.longitude,
            accuracyMeters: captured.horizontalAccuracy,
            locationLabel: captured.label,
            sharedWithEmails: parsedEmails,
            sharedWithUids: guardianUids,
            expiresAtMs: expiresAtMs
        )

        do {
            try await firestoreRepository.startOrUpdateLiveLocationShare(
                record,
                isEmailVerified: session.isEmailVerified
            )
            activeShare = record
            statusBanner = "Live location share active for \(durationMinutes) minutes."
        } catch {
            errorBanner = error.localizedDescription
        }
    }

    private func revokeEmail(_ emailToRemove: String) async {
        guard let session = authRepository.currentSession, var share = activeShare else { return }
        let remaining = share.sharedWithEmails.filter { $0.lowercased() != emailToRemove.lowercased() }
        if remaining.isEmpty && share.sharedWithUids.isEmpty {
            await stopLiveShare()
            return
        }
        share.sharedWithEmails = remaining
        do {
            try await firestoreRepository.startOrUpdateLiveLocationShare(
                share,
                isEmailVerified: session.isEmailVerified
            )
            activeShare = share
            statusBanner = "Revoked live-location access for \(emailToRemove)."
        } catch {
            errorBanner = error.localizedDescription
        }
    }

    private func stopLiveShare() async {
        guard let session = authRepository.currentSession else { return }
        isBusy = true
        errorBanner = nil
        defer { isBusy = false }
        do {
            try await firestoreRepository.stopLiveLocationShare(uid: session.uid)
            activeShare = nil
            statusBanner = "Live location sharing stopped."
        } catch {
            errorBanner = error.localizedDescription
        }
    }

    private func completeJourney(_ journey: SafeJourneyRecord) async {
        guard let session = authRepository.currentSession else { return }
        do {
            try await firestoreRepository.updateJourneyStatus(
                uid: session.uid,
                journeyId: journey.id,
                status: .completed,
                isEmailVerified: session.isEmailVerified
            )
            journeys = try await firestoreRepository.fetchJourneys(uid: session.uid, limit: 15)
            statusBanner = "Journey to \(journey.destinationLabel) marked as arrived safely."
        } catch {
            errorBanner = error.localizedDescription
        }
    }
}
