import Combine
import FirebaseAuth
import Foundation

struct AuthSession: Equatable {
    let uid: String
    let email: String
    let displayName: String
    let isEmailVerified: Bool
    var photoUrl: String = ""
    var authProvider: String = "password"
    var linkedProviders: [String] = []
    var isPrivateRelayEmail: Bool = false
}

enum AuthRepositoryError: LocalizedError, Equatable {
    case firebaseNotConfigured(String)
    case providerDisabled
    case validation(String)
    case invalidCredentials
    case emailAlreadyInUse
    case accountExistsWithDifferentCredential
    case appleCancelled
    case appleAuthorizationRevoked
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
            return "This sign-in method is not enabled yet in Firebase Console (Authentication -> Sign-in method). Enable it there or continue in Local Offline Safety Mode."
        case .validation(let message):
            return message
        case .invalidCredentials:
            return "Incorrect email or password"
        case .emailAlreadyInUse:
            return "An account with this email already exists."
        case .accountExistsWithDifferentCredential:
            return "An account with this email already exists using a different sign-in method. Try your original sign-in method."
        case .appleCancelled:
            return "Sign in with Apple was cancelled."
        case .appleAuthorizationRevoked:
            return "Your Sign in with Apple authorization was revoked in Apple ID settings. Please sign in again."
        case .weakPassword:
            return "Password must be at least 8 characters and include letters and numbers."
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
    private let bruteForceProtector: AuthBruteForceProtector
    nonisolated(unsafe) private var authStateHandle: AuthStateDidChangeListenerHandle?

    init(firebaseConfig: SafeHerFirebaseConfig = .shared) {
        self.firebaseConfig = firebaseConfig
        self.bruteForceProtector = AuthBruteForceProtector(
            onAccountLocked: { account, _ in
                SecurityAuditLogger.recordRejectedSubmission(
                    context: "ios_auth_lockout",
                    fieldName: account.isEmpty ? "account" : "email_account",
                    reason: "temporary_15m_lockout_triggered"
                )
            },
            persistenceBackend: KeychainPinBackend(service: "com.safeher.ios.throttle")
        )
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
                self.currentSession = user.map { Self.mapUser($0) }
                self.hasResolvedInitialState = true
            }
        }
    }

    /// Prevents cold start from stalling indefinitely on SplashView if Firebase Auth's
    /// initial state callback is delayed on poor or offline networks.
    func resolveInitialStateFallback() {
        guard !hasResolvedInitialState else { return }
        if firebaseConfig.state.isConfigured {
            currentSession = Auth.auth().currentUser.map { Self.mapUser($0) }
        } else {
            currentSession = nil
        }
        hasResolvedInitialState = true
    }

    /// Authenticates with Firebase Auth using an Apple identity token and cryptographic raw nonce.
    /// Persists initial name/email cleanly without overwriting existing Firebase profile details on returning logins.
    func signInWithApple(payload: AppleAuthorizationPayload) async throws -> AuthSession {
        try ensureConfigured()
        guard !payload.idToken.isEmpty, !payload.rawNonce.isEmpty else {
            throw AuthRepositoryError.invalidCredentials
        }

        let credential = OAuthProvider.appleCredential(
            withIDToken: payload.idToken,
            rawNonce: payload.rawNonce,
            fullName: nil
        )

        do {
            let result = try await Auth.auth().signIn(with: credential)
            let user = result.user
            let existingDisplayName = user.displayName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            if existingDisplayName.isEmpty && !payload.fullName.isEmpty {
                let changeRequest = user.createProfileChangeRequest()
                changeRequest.displayName = payload.fullName
                try? await changeRequest.commitChanges()
                try? await user.reload()
            }
            let refreshed = Auth.auth().currentUser ?? user
            let session = Self.mapUser(
                refreshed,
                fallbackName: payload.fullName,
                fallbackEmail: payload.email,
                fallbackProvider: "apple.com"
            )
            currentSession = session
            return session
        } catch {
            throw Self.mapAppleAuthError(error)
        }
    }

    /// Explicitly links Sign in with Apple to the currently signed-in Firebase account.
    /// Never automatically merges separate accounts based on similar emails.
    func linkAppleAccount(payload: AppleAuthorizationPayload) async throws -> AuthSession {
        try ensureConfigured()
        guard let user = Auth.auth().currentUser else {
            throw AuthRepositoryError.operationFailed("Sign in first before linking Apple.")
        }
        let credential = OAuthProvider.appleCredential(
            withIDToken: payload.idToken,
            rawNonce: payload.rawNonce,
            fullName: nil
        )
        do {
            let result = try await user.link(with: credential)
            let session = Self.mapUser(
                result.user,
                fallbackName: payload.fullName,
                fallbackEmail: payload.email,
                fallbackProvider: "apple.com"
            )
            currentSession = session
            return session
        } catch {
            throw Self.mapAppleAuthError(error)
        }
    }

    func signUp(fullName: String, email: String, password: String) async throws -> AuthSession {
        try ensureConfigured()
        if InputValidator.validateFullName(fullName, context: "signup") != nil
            || InputValidator.validateEmail(email, context: "signup") != nil
            || InputValidator.validatePasswordForSignUp(password, context: "signup") != nil {
            throw AuthRepositoryError.validation("Unable to complete sign-up with the provided details.")
        }

        let cleanName = InputValidator.sanitizePlainText(fullName, maxLength: 80)
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()

        if case .blocked = bruteForceProtector.checkAllowed(accountKey: cleanEmail) {
            throw AuthRepositoryError.operationFailed("Unable to complete sign-up with the provided details.")
        }

        do {
            let result = try await Auth.auth().createUser(withEmail: cleanEmail, password: password)
            let changeRequest = result.user.createProfileChangeRequest()
            changeRequest.displayName = cleanName
            try? await changeRequest.commitChanges()
            try? await result.user.sendEmailVerification()
            try? await result.user.reload()
            _ = try? await result.user.getIDTokenForcingRefresh(true)
            // Force a token refresh so Firebase custom claims (role: "authenticated") are present for Supabase RLS.
            _ = try? await (Auth.auth().currentUser ?? result.user).getIDTokenForcingRefresh(true)

            bruteForceProtector.recordSuccess(accountKey: cleanEmail)
            let session = Self.mapUser(
                Auth.auth().currentUser ?? result.user,
                fallbackName: cleanName,
                fallbackEmail: cleanEmail,
                fallbackProvider: "password"
            )
            currentSession = session
            return session
        } catch {
            let mapped = Self.mapSignUpError(error)
            if case .emailAlreadyInUse = mapped {
                _ = bruteForceProtector.recordFailure(accountKey: cleanEmail)
            }
            throw mapped
        }
    }

    func signIn(email: String, password: String) async throws -> AuthSession {
        try ensureConfigured()
        if InputValidator.validateEmail(email, context: "login") != nil {
            throw AuthRepositoryError.invalidCredentials
        }
        guard !password.isEmpty, password.count <= 128 else {
            SecurityAuditLogger.recordRejectedSubmission(context: "login", fieldName: "password", reason: "empty_or_oversized")
            throw AuthRepositoryError.invalidCredentials
        }

        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if case .blocked = bruteForceProtector.checkAllowed(accountKey: cleanEmail) {
            throw AuthRepositoryError.invalidCredentials
        }

        do {
            let result = try await Auth.auth().signIn(withEmail: cleanEmail, password: password)
            try? await result.user.reload()
            _ = try? await result.user.getIDTokenForcingRefresh(true)
            bruteForceProtector.recordSuccess(accountKey: cleanEmail)
            let session = Self.mapUser(
                Auth.auth().currentUser ?? result.user,
                fallbackEmail: cleanEmail,
                fallbackProvider: "password"
            )
            currentSession = session
            return session
        } catch {
            let mapped = Self.mapSignInError(error)
            if mapped == .invalidCredentials {
                _ = bruteForceProtector.recordFailure(accountKey: cleanEmail)
            }
            throw mapped
        }
    }

    func sendEmailVerification() async throws {
        try ensureConfigured()
        guard let user = Auth.auth().currentUser else {
            throw AuthRepositoryError.operationFailed("Authentication session required.")
        }
        do {
            try await user.sendEmailVerification()
        } catch {
            throw Self.mapGenericAuthError(error)
        }
    }

    /// Reloads the Firebase user and forces an ID token refresh so Supabase RLS
    /// immediately observes updated Firebase JWT claims (`role: authenticated`, `email_verified`).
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
        if InputValidator.validateEmail(email, context: "password_reset") != nil {
            throw AuthRepositoryError.validation("Unable to process request with the provided details.")
        }
        let cleanEmail = email.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if case .blocked = bruteForceProtector.checkAllowed(accountKey: "reset:\(cleanEmail)") {
            return
        }
        _ = bruteForceProtector.recordFailure(accountKey: "reset:\(cleanEmail)")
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

    private static func mapUser(
        _ user: User,
        fallbackName: String = "",
        fallbackEmail: String = "",
        fallbackProvider: String = "password"
    ) -> AuthSession {
        let providers = user.providerData
            .map(\.providerID)
            .filter { !$0.isEmpty && $0 != "firebase" }
        let distinctProviders = Array(NSOrderedSet(array: providers.isEmpty ? [fallbackProvider] : providers)) as? [String] ?? [fallbackProvider]
        let primaryProvider = distinctProviders.count > 1 ? "multi" : (distinctProviders.first ?? fallbackProvider)
        let resolvedEmail = (user.email ?? "").isEmpty ? fallbackEmail : (user.email ?? "")
        let resolvedName = (user.displayName ?? "").isEmpty ? fallbackName : (user.displayName ?? "")
        let appleProvider = distinctProviders.contains("apple.com")
        let googleProvider = distinctProviders.contains("google.com")
        return AuthSession(
            uid: user.uid,
            email: resolvedEmail,
            displayName: resolvedName,
            isEmailVerified: user.isEmailVerified || appleProvider || googleProvider,
            photoUrl: user.photoURL?.absoluteString ?? "",
            authProvider: primaryProvider,
            linkedProviders: distinctProviders,
            isPrivateRelayEmail: AppleSignInHelper.isPrivateRelayEmail(resolvedEmail)
        )
    }

    private static func isProviderDisabledRaw(_ error: Error) -> Bool {
        let message = error.localizedDescription.uppercased()
        return message.contains("OPERATION_NOT_ALLOWED")
            || message.contains("CONFIGURATION_NOT_FOUND")
            || message.contains("PASSWORD_LOGIN_DISABLED")
            || message.contains("SIGN_IN_METHOD_NOT_ENABLED")
            || message.contains("ADMIN_RESTRICTED_OPERATION")
            || message.contains("17006")
    }

    static func mapAppleAuthError(_ error: Error) -> AuthRepositoryError {
        if let appleErr = error as? AppleSignInError {
            switch appleErr {
            case .cancelled:
                return .appleCancelled
            case .revoked:
                return .appleAuthorizationRevoked
            case .networkUnavailable:
                return .networkUnavailable
            case .missingNonce, .missingIdentityToken, .failed:
                return .operationFailed(appleErr.localizedDescription)
            }
        }
        if isProviderDisabledRaw(error) {
            return .providerDisabled
        }
        let nsError = error as NSError
        guard let code = AuthErrorCode(rawValue: nsError.code) else {
            return .operationFailed("Unable to sign in with Apple right now. Please try again.")
        }
        switch code {
        case .operationNotAllowed:
            return .providerDisabled
        case .accountExistsWithDifferentCredential, .credentialAlreadyInUse, .emailAlreadyInUse:
            return .accountExistsWithDifferentCredential
        case .networkError:
            return .networkUnavailable
        case .tooManyRequests:
            return .rateLimited
        case .invalidCredential, .userDisabled:
            return .invalidCredentials
        default:
            return .operationFailed("Unable to sign in with Apple right now. Please try again.")
        }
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
        case .accountExistsWithDifferentCredential:
            return .accountExistsWithDifferentCredential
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
        case .invalidEmail:
            return .validation("Please enter a valid email address.")
        case .weakPassword:
            return .weakPassword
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
