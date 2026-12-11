import Combine
import Foundation

@MainActor
final class CommunityReportsViewModel: ObservableObject {
    @Published private(set) var reports: [CommunityReportRecord] = []
    @Published private(set) var volunteers: [VolunteerProfileRecord] = []
    @Published private(set) var isLoading: Bool = false
    @Published var statusMessage: String?
    @Published var errorMessage: String?

    private let authRepository: AuthRepository
    private let firestoreRepository: FirestoreRepository
    private let locationService: LocationService?
    nonisolated(unsafe) private var reportsListener: ListenerRegistration?

    init(
        authRepository: AuthRepository,
        firestoreRepository: FirestoreRepository,
        locationService: LocationService? = nil
    ) {
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
        self.locationService = locationService
    }

    deinit {
        reportsListener?.remove()
    }

    func loadCommunityData() async {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        if reportsListener == nil {
            reportsListener = firestoreRepository.observeCommunityReports(limit: 40) { [weak self] liveReports in
                Task { @MainActor in
                    self?.reports = liveReports
                }
            }
        }

        do {
            async let fetchedReports = firestoreRepository.fetchCommunityReports(limit: 40)
            async let fetchedVolunteers = firestoreRepository.fetchPublicVolunteers(limit: 20)
            reports = try await fetchedReports
            volunteers = try await fetchedVolunteers
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func submitReport(
        category: CommunityReportCategory,
        severity: CommunityReportSeverity,
        locationLabel: String,
        description: String,
        anonymous: Bool
    ) async -> Bool {
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return false
        }
        isLoading = true
        errorMessage = nil
        statusMessage = nil
        defer { isLoading = false }

        let captured = await locationService?.captureCurrentLocation() ?? .unavailable
        let hasRealCoords = captured.isAvailable && !(captured.latitude == 0.0 && captured.longitude == 0.0)
        let resolvedLocationLabel = locationLabel.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? (hasRealCoords ? captured.label : "Location unspecified")
            : locationLabel

        let report = CommunityReportRecord(
            id: "rep_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(14))",
            authorUid: session.uid,
            visibility: "COMMUNITY",
            anonymous: anonymous,
            reporterLabel: anonymous ? "Anonymous" : (session.displayName.isEmpty ? "SafeHer Member" : session.displayName),
            category: category,
            severity: severity,
            locationLabel: resolvedLocationLabel,
            mapX: 0.5,
            mapY: 0.5,
            latitude: hasRealCoords ? captured.latitude : 0.0,
            longitude: hasRealCoords ? captured.longitude : 0.0,
            hasRealCoordinates: hasRealCoords,
            description: description,
            hasEvidencePhoto: false,
            status: .open
        )

        let previousReports = reports
        reports.insert(report, at: 0)
        do {
            try await firestoreRepository.submitCommunityReport(
                report,
                isEmailVerified: session.isEmailVerified
            )
            statusMessage = hasRealCoords
                ? "Geo-tagged safety report submitted to SafeHer community feed."
                : "Safety report submitted (GPS unavailable — not plotted on map)."
            reports = try await firestoreRepository.fetchCommunityReports(limit: 40)
            return true
        } catch {
            reports = previousReports
            errorMessage = error.localizedDescription
            return false
        }
    }

    var currentUserUid: String {
        authRepository.currentSession?.uid ?? ""
    }

    func confirmReport(reportId: String) async {
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return
        }
        errorMessage = nil
        statusMessage = nil
        do {
            try await firestoreRepository.confirmCommunityReport(reportId: reportId, uid: session.uid)
            statusMessage = "Thank you — your confirmation helps verify this community report."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func flagReport(reportId: String, reason: String, details: String = "") async -> Bool {
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return false
        }
        errorMessage = nil
        statusMessage = nil
        do {
            try await firestoreRepository.flagCommunityReport(
                reportId: reportId,
                uid: session.uid,
                reason: reason,
                details: details
            )
            statusMessage = "Report flagged for safety review (\(reason))."
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func resolveOwnReport(reportId: String) async {
        guard let session = authRepository.currentSession else { return }
        errorMessage = nil
        statusMessage = nil
        let previousReports = reports
        if let idx = reports.firstIndex(where: { $0.id == reportId }) {
            reports[idx].status = .resolved
        }
        do {
            try await firestoreRepository.updateCommunityReportStatus(
                reportId: reportId,
                status: .resolved,
                isEmailVerified: session.isEmailVerified
            )
            reports = try await firestoreRepository.fetchCommunityReports(limit: 40)
            statusMessage = "Report marked as resolved."
        } catch {
            reports = previousReports
            errorMessage = "Unable to update report — changes reverted: \(error.localizedDescription)"
        }
    }

    func deleteOwnReport(reportId: String) async {
        guard let session = authRepository.currentSession else { return }
        errorMessage = nil
        statusMessage = nil
        let previousReports = reports
        reports.removeAll { $0.id == reportId }
        do {
            try await firestoreRepository.deleteCommunityReport(
                reportId: reportId,
                isEmailVerified: session.isEmailVerified
            )
            statusMessage = "Report deleted."
        } catch {
            reports = previousReports
            errorMessage = "Unable to delete report — restored: \(error.localizedDescription)"
        }
    }
}
