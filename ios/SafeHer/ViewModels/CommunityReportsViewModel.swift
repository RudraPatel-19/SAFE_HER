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

    init(authRepository: AuthRepository, firestoreRepository: FirestoreRepository) {
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
    }

    func loadCommunityData() async {
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            async let fetchedReports = firestoreRepository.fetchCommunityReports(limit: 30)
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

        let report = CommunityReportRecord(
            id: "rep_\(UUID().uuidString.replacingOccurrences(of: "-", with: "").prefix(14))",
            authorUid: session.uid,
            visibility: "COMMUNITY",
            anonymous: anonymous,
            reporterLabel: anonymous ? "Anonymous" : (session.displayName.isEmpty ? "SafeHer Member" : session.displayName),
            category: category,
            severity: severity,
            locationLabel: locationLabel,
            mapX: 0.5,
            mapY: 0.5,
            description: description,
            hasEvidencePhoto: false,
            status: .open
        )

        do {
            try await firestoreRepository.submitCommunityReport(
                report,
                isEmailVerified: session.isEmailVerified
            )
            statusMessage = "Safety report submitted to SafeHer community feed."
            reports = try await firestoreRepository.fetchCommunityReports(limit: 30)
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }
}
