import Foundation

@MainActor
final class AuthViewModel: ObservableObject {
    @Published var fullName: String = ""
    @Published var email: String = ""
    @Published var password: String = ""
    @Published var confirmPassword: String = ""
    @Published var isSignUpMode: Bool = false

    @Published private(set) var isLoading: Bool = false
    @Published private(set) var isProviderOrNetworkUnavailable: Bool = false
    @Published var errorMessage: String?
    @Published var infoMessage: String?

    private let authRepository: AuthRepository
    private let firestoreRepository: FirestoreRepository

    init(authRepository: AuthRepository, firestoreRepository: FirestoreRepository) {
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
    }

    func submit() async {
        errorMessage = nil
        infoMessage = nil
        isProviderOrNetworkUnavailable = false

        if isSignUpMode {
            await performSignUp()
        } else {
            await performSignIn()
        }
    }

    func performSignUp() async {
        guard password == confirmPassword else {
            errorMessage = "Passwords do not match."
            return
        }
        isLoading = true
        defer { isLoading = false }

        do {
            let session = try await authRepository.signUp(
                fullName: fullName,
                email: email,
                password: password
            )
            password = ""
            confirmPassword = ""
            isProviderOrNetworkUnavailable = false
            await ensureUserProfileExists(session: session)
            infoMessage = "Account created for \(session.email). A verification email was sent — you can continue using SafeHer now."
        } catch let authError as AuthRepositoryError {
            isProviderOrNetworkUnavailable = authError.isProviderOrNetworkUnavailable
            errorMessage = authError.localizedDescription
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func performSignIn() async {
        isLoading = true
        defer { isLoading = false }

        do {
            let session = try await authRepository.signIn(email: email, password: password)
            password = ""
            isProviderOrNetworkUnavailable = false
            await ensureUserProfileExists(session: session)
        } catch let authError as AuthRepositoryError {
            isProviderOrNetworkUnavailable = authError.isProviderOrNetworkUnavailable
            errorMessage = authError.localizedDescription
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func sendPasswordReset() async {
        errorMessage = nil
        infoMessage = nil
        isLoading = true
        defer { isLoading = false }

        do {
            try await authRepository.sendPasswordReset(email: email)
            infoMessage = "If an account exists for that email, a password reset link has been sent."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func resendVerificationEmail() async {
        errorMessage = nil
        infoMessage = nil
        isLoading = true
        defer { isLoading = false }

        do {
            try await authRepository.sendEmailVerification()
            infoMessage = "Verification email sent. Open the link in your inbox, then tap 'I Have Verified'."
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    func refreshVerificationStatus() async {
        errorMessage = nil
        infoMessage = nil
        isLoading = true
        defer { isLoading = false }

        do {
            if let session = try await authRepository.reloadAndRefreshVerificationStatus() {
                if session.isEmailVerified {
                    await ensureUserProfileExists(session: session)
                    infoMessage = "Email verified. SafeHer cloud sync is active."
                } else {
                    infoMessage = "Email is still unverified. Check your spam folder or resend the link."
                }
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    var currentSession: AuthSession? {
        authRepository.currentSession
    }

    func signOut() {
        errorMessage = nil
        infoMessage = nil
        let uid = authRepository.currentSession?.uid
        Task {
            if let uid, !uid.isEmpty {
                await PushMessagingService.shared.removeTokenBeforeSignOut(uid: uid)
            }
            do {
                try authRepository.signOut()
            } catch {
                errorMessage = error.localizedDescription
            }
        }
    }

    func deleteAccountAndData() async -> Bool {
        guard let session = authRepository.currentSession else {
            errorMessage = "No signed-in account to delete."
            return false
        }
        errorMessage = nil
        infoMessage = nil
        isLoading = true
        defer { isLoading = false }

        do {
            await PushMessagingService.shared.removeTokenBeforeSignOut(uid: session.uid)
            try await firestoreRepository.deleteAccountData(uid: session.uid)
            try await authRepository.deleteAccount()
            infoMessage = "Account and cloud records permanently deleted."
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    private func ensureUserProfileExists(session: AuthSession) async {
        do {
            if try await firestoreRepository.fetchUserProfile(uid: session.uid) == nil {
                let fallbackName = session.displayName.isEmpty
                    ? (fullName.isEmpty ? "SafeHer Member" : fullName)
                    : session.displayName
                let profile = UserProfileRecord(
                    userId: session.uid,
                    fullName: fallbackName,
                    email: session.email
                )
                try await firestoreRepository.upsertUserProfile(
                    profile,
                    isEmailVerified: session.isEmailVerified
                )
            }
        } catch {
            // Non-fatal: user can still complete profile later from ProfileView.
        }
    }
}
