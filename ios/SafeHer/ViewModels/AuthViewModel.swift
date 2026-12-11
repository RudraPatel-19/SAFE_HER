import AuthenticationServices
import Combine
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
    private let appleSignInHelper: AppleSignInHelper

    init(
        authRepository: AuthRepository,
        firestoreRepository: FirestoreRepository,
        appleSignInHelper: AppleSignInHelper = AppleSignInHelper()
    ) {
        self.authRepository = authRepository
        self.firestoreRepository = firestoreRepository
        self.appleSignInHelper = appleSignInHelper
    }

    // MARK: - Sign in with Apple

    func prepareAppleSignInRequest(_ request: ASAuthorizationAppleIDRequest) {
        errorMessage = nil
        infoMessage = nil
        isProviderOrNetworkUnavailable = false
        appleSignInHelper.prepareRequest(request)
    }

    func handleAppleSignInCompletion(_ result: Result<ASAuthorization, Error>) async {
        errorMessage = nil
        infoMessage = nil
        isProviderOrNetworkUnavailable = false
        isLoading = true
        defer { isLoading = false }

        do {
            let payload = try appleSignInHelper.handleAuthorizationResult(result)
            let session = try await authRepository.signInWithApple(payload: payload)
            await syncUserProfileNonDestructively(session: session)
            infoMessage = session.isPrivateRelayEmail
                ? "Signed in with Apple (Private Relay email protected)."
                : "Signed in with Apple."
        } catch let appleError as AppleSignInError {
            switch appleError {
            case .cancelled:
                // Silent clean reset on user cancellation
                errorMessage = nil
            case .networkUnavailable:
                isProviderOrNetworkUnavailable = true
                errorMessage = appleError.localizedDescription
            default:
                errorMessage = appleError.localizedDescription
            }
        } catch let authError as AuthRepositoryError {
            if authError == .appleCancelled {
                errorMessage = nil
            } else {
                isProviderOrNetworkUnavailable = authError.isProviderOrNetworkUnavailable
                errorMessage = authError.localizedDescription
            }
        } catch {
            errorMessage = error.localizedDescription
        }
    }

    /// Checks whether a persisted Sign in with Apple session was revoked in iOS Settings.
    func verifyAppleSessionOnLaunch() async {
        guard let session = authRepository.currentSession,
              session.linkedProviders.contains("apple.com") || session.authProvider == "apple.com" else {
            return
        }
        guard let state = await appleSignInHelper.checkRevocationStatus() else { return }
        if state == .revoked || state == .notFound {
            appleSignInHelper.clearActiveAppleSessionMarker()
            try? authRepository.signOut()
            errorMessage = AuthRepositoryError.appleAuthorizationRevoked.localizedDescription
        }
    }

    // MARK: - Email / Password Authentication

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
            SecurityAuditLogger.recordRejectedSubmission(context: "signup", fieldName: "confirmPassword", reason: "password_mismatch")
            errorMessage = "Unable to complete sign-up with the provided details."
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
            await syncUserProfileNonDestructively(session: session)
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
            await syncUserProfileNonDestructively(session: session)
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
            infoMessage = "If that email is registered, you'll receive a reset link"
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
                    await syncUserProfileNonDestructively(session: session)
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
        appleSignInHelper.clearActiveAppleSessionMarker()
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
            appleSignInHelper.clearActiveAppleSessionMarker()
            infoMessage = "Account and cloud records permanently deleted."
            return true
        } catch {
            errorMessage = error.localizedDescription
            return false
        }
    }

    private func syncUserProfileNonDestructively(session: AuthSession) async {
        do {
            _ = try await firestoreRepository.syncUserProfileAfterAuth(session: session)
        } catch {
            // Non-fatal: user can still complete profile later from ProfileView.
        }
    }
}
