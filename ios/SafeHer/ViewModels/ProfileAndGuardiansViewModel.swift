import Combine
import Foundation

@MainActor
final class ProfileAndGuardiansViewModel: ObservableObject {
    @Published var profile: UserProfileRecord?
    @Published var guardians: [GuardianRecord] = []
    @Published var recentIncidents: [IncidentRecord] = []

    @Published private(set) var isLoading: Bool = false
    @Published var statusMessage: String?
    @Published var errorMessage: String?

    @Published private(set) var hasPinsConfigured: Bool = false

    private let authRepository: AuthRepository
    private let firestoreRepository: FirestoreRepository
    private let pinStore: KeychainPinStore

    init(
        authRepository: AuthRepository,
        firestoreRepository: FirestoreRepository,
        pinStore: KeychainPinStore
    ) {
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
        self.pinStore = pinStore
        self.hasPinsConfigured = pinStore.hasConfiguredPins
    }

    func loadAll() async {
        guard let session = authRepository.currentSession else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        hasPinsConfigured = pinStore.hasConfiguredPins

        do {
            let fetchedProfile = try await firestoreRepository.fetchUserProfile(uid: session.uid)
            profile = fetchedProfile ?? UserProfileRecord(
                userId: session.uid,
                fullName: session.displayName.isEmpty ? "SafeHer Member" : session.displayName,
                email: session.email
            )
            guardians = try await firestoreRepository.fetchGuardians(uid: session.uid)
            recentIncidents = try await firestoreRepository.fetchIncidents(uid: session.uid, limit: 10)
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func saveProfile(_ updated: UserProfileRecord) async {
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return
        }
        isLoading = true
        errorMessage = nil
        statusMessage = nil
        defer { isLoading = false }

        do {
            try await firestoreRepository.upsertUserProfile(
                updated,
                isEmailVerified: session.isEmailVerified
            )
            profile = updated
            statusMessage = "Profile saved to SafeHer cloud."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func saveGuardian(
        existingId: String? = nil,
        name: String,
        phone: String,
        email: String = "",
        relation: String,
        priority: Int,
        liveSharePreference: Bool
    ) async -> Bool {
        guard let session = authRepository.currentSession else {
            errorMessage = FirestoreRepositoryError.unauthenticated.localizedDescription
            return false
        }
        isLoading = true
        errorMessage = nil
        statusMessage = nil
        defer { isLoading = false }

        let guardian = GuardianRecord(
            id: existingId ?? UUID().uuidString,
            name: name,
            phone: phone,
            email: email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased(),
            relation: relation,
            priority: priority,
            verified: false,
            liveShareEnabled: liveSharePreference,
            inviteStatus: .invited
        )

        do {
            try await firestoreRepository.saveGuardian(
                uid: session.uid,
                guardian: guardian,
                isCreate: existingId == nil,
                isEmailVerified: session.isEmailVerified
            )
            guardians = try await firestoreRepository.fetchGuardians(uid: session.uid)
            statusMessage = existingId == nil ? "Emergency contact added." : "Emergency contact updated."
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    func deleteGuardian(id: String) async {
        guard let session = authRepository.currentSession else { return }
        isLoading = true
        errorMessage = nil
        defer { isLoading = false }

        do {
            try await firestoreRepository.deleteGuardian(
                uid: session.uid,
                guardianId: id,
                isEmailVerified: session.isEmailVerified
            )
            guardians.removeAll { $0.id == id }
            statusMessage = "Contact removed."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    /// Saves 4-digit Normal & Duress PIN hashes locally in iOS Keychain (PBKDF2-HMAC-SHA256).
    /// Plaintext PINs and hashes are NEVER sent to Firestore.
    func saveDualPins(normalPin: String, duressPin: String) -> Bool {
        errorMessage = nil
        statusMessage = nil

        guard InputValidator.isValidFourDigitPin(normalPin),
              InputValidator.isValidFourDigitPin(duressPin) else {
            errorMessage = "Both PINs must be exactly 4 digits."
            return false
        }
        guard normalPin != duressPin else {
            errorMessage = "Normal PIN and Duress PIN must be different."
            return false
        }
        let ok = pinStore.savePins(normalPin: normalPin, duressPin: duressPin)
        hasPinsConfigured = pinStore.hasConfiguredPins
        if ok {
            statusMessage = "Normal and Duress PINs stored securely in iOS Keychain on this device."
        } else {
            errorMessage = "Unable to save PINs to iOS Keychain."
        }
        return ok
    }
}
