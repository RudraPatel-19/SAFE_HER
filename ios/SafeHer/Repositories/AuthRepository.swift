import Combine
import FirebaseAuth
import Foundation

struct AuthSession: Equatable {
    let uid: String
    let email: String
    let displayName: String
    let isEmailVerified: Bool
}

enum AuthRepositoryError: LocalizedError, Equatable {
    case firebaseNotConfigured(String)
    case providerDisabled
    case validation(String)
    case invalidCredentials
    case emailAlreadyInUse
    case weakPassword
    case networkUnavailable
    case rateLimited
    case emailVerificationRequired
    case operationFailed(String)

    var isProviderOrNetworkUnavailable: Bool {
        switch self {
        case .providerDisabled, .networkUnavailable, .firebaseNotConfigured:
            return true
        default:
            return false
        }
    }

    var errorDescription: String? {
        switch self {
        case .firebaseNotConfigured(let message):
            return message
        case .providerDisabled:
            return "Email/Password sign-in is not enabled yet in Firebase Console (Authentication -> Sign-in method). Enable it there or continue in Local Offline Safety Mode."
        case .validation(let message):
            return message
        case .invalidCredentials:
            return "Invalid email or password."
        case .emailAlreadyInUse:
            return "This email is already registered. Try signing in or resetting your password."
        case .weakPassword:
            return "Password does not meet security requirements."
        case .networkUnavailable:
            return "Network unavailable. Check your internet connection or continue in Local Offline Safety Mode."
        case .rateLimited:
            return "Too many attempts. Please wait a few minutes before trying again."
        case .emailVerificationRequired:
            return "Please verify your email address before syncing cloud records."
        case .operationFailed(let message):
            return message
        }
    }
}

@MainActor
final class AuthRepository: ObservableObject {
    @Published private(set) var currentSession: AuthSession?
    @Published private(set) var hasResolvedInitialState: Bool = false

    private let firebaseConfig: SafeHerFirebaseConfig
    private var authStateHandle: AuthStateDidChangeListenerHandle?

    init(firebaseConfig: SafeHerFirebaseConfig = .shared) {
        self.firebaseConfig = firebaseConfig
        attachListenerIfConfigured()
    }

    deinit {
        if let handle = authStateHandle {
            Auth.auth().removeStateDidChangeListener(handle)
        }
    }

    func attachListenerIfConfigured() {
        guard authStateHandle == nil else { return }
        guard firebaseConfig.state.isConfigured else {
            currentSession = nil
            hasResolvedInitialState = true
            return
        }
        authStateHandle = Auth.auth().addStateDidChangeListener { [weak self] _, user in
            Task { @MainActor [weak self] in
                guard let self else { return }
                self.currentSession = user.map(Self.mapUser)
                self.hasResolvedInitialState = true
            }
        }
    }

    /// Prevents cold start from stalling indefinitely on SplashView if Firebase Auth's
    /// initial state callback is delayed on poor or offline networks.
    func resolveInitialStateFallback() {
        guard !hasResolvedInitialState else { return }
        if firebaseConfig.state.isConfigured {
            currentSession = Auth.auth().currentUser.map(Self.mapUser)
        } else {
            currentSession = nil
        }
        hasResolvedInitialState = true
    }

    func signUp(fullName: String, email: String, password: String) async throws -> AuthSession {
        try ensureConfigured()
        if let err = InputValidator.validateFullName(fullName) {
            throw AuthRepositoryError.validation(err)
        }
        if let err = InputValidator.validateEmail(email) {
            throw AuthRepositoryError.validation(err)
        }
        if let err = InputValidator.validatePasswordForSignUp(password) {
            throw AuthRepositoryError.validation(err)
        }

        let cleanName = InputValidator.sanitizePlainText(fullName, maxLength: 100)
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)

        do {
            let result = try await Auth.auth().createUser(withEmail: cleanEmail, password: password)
            let changeRequest = result.user.createProfileChangeRequest()
            changeRequest.displayName = cleanName
            try? await changeRequest.commitChanges()
            try? await result.user.sendEmailVerification()
            try? await result.user.reload()

            let session = Self.mapUser(Auth.auth().currentUser ?? result.user, fallbackName: cleanName)
            currentSession = session
            return session
        } catch {
            throw Self.mapSignUpError(error)
        }
    }

    func signIn(email: String, password: String) async throws -> AuthSession {
        try ensureConfigured()
        if let err = InputValidator.validateEmail(email) {
            throw AuthRepositoryError.validation(err)
        }
        guard !password.isEmpty else {
            throw AuthRepositoryError.validation("Password is required.")
        }

        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            let result = try await Auth.auth().signIn(withEmail: cleanEmail, password: password)
            try? await result.user.reload()
            let session = Self.mapUser(Auth.auth().currentUser ?? result.user)
            currentSession = session
            return session
        } catch {
            throw Self.mapSignInError(error)
        }
    }

    func sendEmailVerification() async throws {
        try ensureConfigured()
        guard let user = Auth.auth().currentUser else {
            throw AuthRepositoryError.operationFailed("No active signed-in account.")
        }
        do {
            try await user.sendEmailVerification()
        } catch {
            throw Self.mapGenericAuthError(error)
        }
    }

    /// Reloads the Firebase user and forces an ID token refresh so Firestore security rules
    /// immediately observe `request.auth.token.email_verified == true`.
    func reloadAndRefreshVerificationStatus() async throws -> AuthSession? {
        try ensureConfigured()
        guard let user = Auth.auth().currentUser else {
            currentSession = nil
            return nil
        }
        do {
            try await user.reload()
            _ = try await user.getIDTokenResult(forcingRefresh: true)
            let updated = Auth.auth().currentUser ?? user
            let session = Self.mapUser(updated)
            currentSession = session
            return session
        } catch {
            throw Self.mapGenericAuthError(error)
        }
    }

    func sendPasswordReset(email: String) async throws {
        try ensureConfigured()
        if let err = InputValidator.validateEmail(email) {
            throw AuthRepositoryError.validation(err)
        }
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines)
        do {
            try await Auth.auth().sendPasswordReset(withEmail: cleanEmail)
        } catch {
            // Do not leak whether an email address is registered.
            let nsError = error as NSError
            if let code = AuthErrorCode(rawValue: nsError.code), code == .userNotFound {
                return
            }
            throw Self.mapGenericAuthError(error)
        }
    }

    func signOut() throws {
        guard firebaseConfig.state.isConfigured else {
            currentSession = nil
            return
        }
        try Auth.auth().signOut()
        currentSession = nil
    }

    func deleteAccount() async throws {
        try ensureConfigured()
        guard let user = Auth.auth().currentUser else {
            currentSession = nil
            return
        }
        do {
            try await user.delete()
            currentSession = nil
        } catch {
            let nsError = error as NSError
            if let code = AuthErrorCode(rawValue: nsError.code), code == .requiresRecentLogin {
                throw AuthRepositoryError.operationFailed(
                    "For security, please sign in again before permanently deleting your account."
                )
            }
            throw Self.mapGenericAuthError(error)
        }
    }

    private func ensureConfigured() throws {
        if case .misconfigured(let message) = firebaseConfig.state {
            throw AuthRepositoryError.firebaseNotConfigured(message)
        }
    }

    private static func mapUser(_ user: User, fallbackName: String = "") -> AuthSession {
        AuthSession(
            uid: user.uid,
            email: user.email ?? "",
            displayName: user.displayName ?? fallbackName,
            isEmailVerified: user.isEmailVerified
        )
    }

    private static func isProviderDisabledRaw(_ error: Error) -> Bool {
        let message = error.localizedDescription.uppercased()
        return message.contains("OPERATION_NOT_ALLOWED")
            || message.contains("CONFIGURATION_NOT_FOUND")
            || message.contains("PASSWORD_LOGIN_DISABLED")
            || message.contains("ADMIN_RESTRICTED_OPERATION")
            || message.contains("17006")
    }

    /// Non-enumerating sign-in error mapper.
    static func mapSignInError(_ error: Error) -> AuthRepositoryError {
        if isProviderDisabledRaw(error) {
            return .providerDisabled
        }
        let nsError = error as NSError
        guard let code = AuthErrorCode(rawValue: nsError.code) else {
            return .operationFailed("Authentication failed. Please try again.")
        }
        switch code {
        case .operationNotAllowed:
            return .providerDisabled
        case .userNotFound, .wrongPassword, .invalidCredential, .invalidEmail, .userDisabled:
            return .invalidCredentials
        case .networkError:
            return .networkUnavailable
        case .tooManyRequests:
            return .rateLimited
        default:
            return .operationFailed("Unable to sign in right now. Please try again.")
        }
    }

    static func mapSignUpError(_ error: Error) -> AuthRepositoryError {
        if isProviderDisabledRaw(error) {
            return .providerDisabled
        }
        let nsError = error as NSError
        guard let code = AuthErrorCode(rawValue: nsError.code) else {
            return .operationFailed("Unable to create account. Please try again.")
        }
        switch code {
        case .operationNotAllowed:
            return .providerDisabled
        case .emailAlreadyInUse:
            return .emailAlreadyInUse
        case .weakPassword:
            return .weakPassword
        case .invalidEmail:
            return .validation("Please enter a valid email address.")
        case .networkError:
            return .networkUnavailable
        case .tooManyRequests:
            return .rateLimited
        default:
            return .operationFailed("Unable to create account right now. Please try again.")
        }
    }

    private static func mapGenericAuthError(_ error: Error) -> AuthRepositoryError {
        if isProviderDisabledRaw(error) {
            return .providerDisabled
        }
        let nsError = error as NSError
        guard let code = AuthErrorCode(rawValue: nsError.code) else {
            return .operationFailed("Request failed. Please try again.")
        }
        switch code {
        case .operationNotAllowed:
            return .providerDisabled
        case .networkError:
            return .networkUnavailable
        case .tooManyRequests:
            return .rateLimited
        default:
            return .operationFailed("Request could not be completed. Please try again.")
        }
    }
}
