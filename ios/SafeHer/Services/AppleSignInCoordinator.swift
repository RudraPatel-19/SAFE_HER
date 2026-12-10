import AuthenticationServices
import CryptoKit
import Foundation
import Security

/// Cached initial Apple authorization details stored in iOS Keychain.
/// Apple only supplies `fullName` and `email` on the VERY FIRST authorization;
/// persisting non-secret identity metadata locally guarantees returning logins and retries
/// never lose the user's real name or private relay email.
struct CachedAppleIdentity: Codable, Equatable {
    let appleUserId: String
    let fullName: String
    let email: String
    let isPrivateRelayEmail: Bool
}

struct AppleAuthorizationPayload: Equatable {
    let appleUserId: String
    let idToken: String
    let rawNonce: String
    let fullName: String
    let email: String
    let isPrivateRelayEmail: Bool
}

enum AppleSignInError: LocalizedError, Equatable {
    case cancelled
    case missingNonce
    case missingIdentityToken
    case revoked
    case networkUnavailable
    case failed(String)

    var errorDescription: String? {
        switch self {
        case .cancelled:
            return "Sign in with Apple was cancelled."
        case .missingNonce:
            return "Apple security nonce verification failed. Please try signing in again."
        case .missingIdentityToken:
            return "Apple did not return a valid identity token. Please try again."
        case .revoked:
            return "Your Sign in with Apple authorization was revoked in Apple ID settings. Please sign in again."
        case .networkUnavailable:
            return "Network unavailable. Check your internet connection or continue in Local Offline Safety Mode."
        case .failed(let message):
            return message
        }
    }
}

/// Keychain-backed store for initial Apple identity metadata (never stores tokens or nonces).
final class AppleIdentityKeychainStore {
    private let backend: PinStorageBackend
    private let accountPrefix = "apple_identity_"
    private let lastUserKey = "apple_last_user_id"

    init(backend: PinStorageBackend = KeychainPinBackend(service: "com.safeher.ios.apple.identity")) {
        self.backend = backend
    }

    func saveInitialIfAvailable(appleUserId: String, fullName: String, email: String) -> CachedAppleIdentity {
        let existing = load(appleUserId: appleUserId)
        let resolvedName = !fullName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? fullName.trimmingCharacters(in: .whitespacesAndNewlines)
            : (existing?.fullName ?? "")
        let resolvedEmail = !email.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? email.trimmingCharacters(in: .whitespacesAndNewlines)
            : (existing?.email ?? "")
        let identity = CachedAppleIdentity(
            appleUserId: appleUserId,
            fullName: resolvedName,
            email: resolvedEmail,
            isPrivateRelayEmail: AppleSignInHelper.isPrivateRelayEmail(resolvedEmail)
                || (existing?.isPrivateRelayEmail ?? false)
        )
        if let encoded = try? JSONEncoder().encode(identity) {
            _ = backend.write(account: accountPrefix + appleUserId, data: encoded)
        }
        if let idData = appleUserId.data(using: .utf8) {
            _ = backend.write(account: lastUserKey, data: idData)
        }
        return identity
    }

    func load(appleUserId: String) -> CachedAppleIdentity? {
        guard let data = backend.read(account: accountPrefix + appleUserId) else { return nil }
        return try? JSONDecoder().decode(CachedAppleIdentity.self, from: data)
    }

    func lastSignedInAppleUserId() -> String? {
        guard let data = backend.read(account: lastUserKey),
              let id = String(data: data, encoding: .utf8),
              !id.isEmpty else {
            return nil
        }
        return id
    }

    func clearLastSignedInAppleUserId() {
        backend.delete(account: lastUserKey)
    }
}

/// Pure cryptographic nonce, private-relay detection, and Sign in with Apple coordinator helpers.
final class AppleSignInHelper {
    private static let privateRelaySuffix = "@privaterelay.appleid.com"
    private let identityStore: AppleIdentityKeychainStore
    private(set) var currentRawNonce: String?

    init(identityStore: AppleIdentityKeychainStore = AppleIdentityKeychainStore()) {
        self.identityStore = identityStore
    }

    /// Generates a cryptographically secure URL-safe random nonce string for Firebase Apple OAuth validation.
    static func randomNonceString(length: Int = 32) -> String {
        precondition(length > 0)
        var randomBytes = [UInt8](repeating: 0, count: length)
        let errorCode = SecRandomCopyBytes(kSecRandomDefault, randomBytes.count, &randomBytes)
        if errorCode != errSecSuccess {
            // Fallback using SystemRandomNumberGenerator if SecRandomCopyBytes fails in a restricted sandbox
            var generator = SystemRandomNumberGenerator()
            for i in 0..<length {
                randomBytes[i] = UInt8.random(in: 0...255, using: &generator)
            }
        }
        let charset: [Character] = Array("0123456789ABCDEFGHIJKLMNOPQRSTUVXYZabcdefghijklmnopqrstuvwxyz-._")
        let nonce = randomBytes.map { byte in
            charset[Int(byte) % charset.count]
        }
        return String(nonce)
    }

    /// Computes lowercase hex SHA-256 digest of the raw nonce (sent in `ASAuthorizationAppleIDRequest.nonce`).
    static func sha256(_ input: String) -> String {
        let inputData = Data(input.utf8)
        let hashedData = SHA256.hash(data: inputData)
        return hashedData.compactMap { String(format: "%02x", $0) }.joined()
    }

    static func isPrivateRelayEmail(_ email: String?) -> Bool {
        let clean = (email ?? "").trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        return clean.hasSuffix(privateRelaySuffix) && clean.count > privateRelaySuffix.count
    }

    static func formatPersonName(_ components: PersonNameComponents?) -> String {
        guard let components else { return "" }
        let formatter = PersonNameComponentsFormatter()
        let formatted = formatter.string(from: components).trimmingCharacters(in: .whitespacesAndNewlines)
        if !formatted.isEmpty { return formatted }
        return [components.givenName, components.familyName]
            .compactMap { $0?.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
            .joined(separator: " ")
    }

    /// Configures an `ASAuthorizationAppleIDRequest` with requested scopes and fresh SHA-256 nonce.
    func prepareRequest(_ request: ASAuthorizationAppleIDRequest) {
        let rawNonce = Self.randomNonceString()
        currentRawNonce = rawNonce
        request.requestedScopes = [.fullName, .email]
        request.nonce = Self.sha256(rawNonce)
    }

    /// Extracts and validates the Firebase-ready Apple authorization payload from `SignInWithAppleButton`.
    func handleAuthorizationResult(_ result: Result<ASAuthorization, Error>) throws -> AppleAuthorizationPayload {
        switch result {
        case .failure(let error):
            throw Self.mapAuthorizationError(error)
        case .success(let authorization):
            guard let credential = authorization.credential as? ASAuthorizationAppleIDCredential else {
                throw AppleSignInError.failed("Unexpected Apple credential type.")
            }
            guard let rawNonce = currentRawNonce, !rawNonce.isEmpty else {
                throw AppleSignInError.missingNonce
            }
            currentRawNonce = nil

            guard let tokenData = credential.identityToken,
                  let idToken = String(data: tokenData, encoding: .utf8),
                  !idToken.isEmpty else {
                throw AppleSignInError.missingIdentityToken
            }

            let rawFullName = Self.formatPersonName(credential.fullName)
            let rawEmail = credential.email?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
            let cached = identityStore.saveInitialIfAvailable(
                appleUserId: credential.user,
                fullName: rawFullName,
                email: rawEmail
            )

            return AppleAuthorizationPayload(
                appleUserId: credential.user,
                idToken: idToken,
                rawNonce: rawNonce,
                fullName: cached.fullName,
                email: cached.email,
                isPrivateRelayEmail: cached.isPrivateRelayEmail
            )
        }
    }

    /// Checks whether the user's Sign in with Apple grant is still authorized or was revoked in iOS Settings.
    func checkRevocationStatus() async -> ASAuthorizationAppleIDProvider.CredentialState? {
        guard let appleUserId = identityStore.lastSignedInAppleUserId() else {
            return nil
        }
        return await withCheckedContinuation { continuation in
            ASAuthorizationAppleIDProvider().getCredentialState(forUserID: appleUserId) { state, _ in
                continuation.resume(returning: state)
            }
        }
    }

    func clearActiveAppleSessionMarker() {
        currentRawNonce = nil
        identityStore.clearLastSignedInAppleUserId()
    }

    static func mapAuthorizationError(_ error: Error) -> AppleSignInError {
        if let authError = error as? ASAuthorizationError {
            switch authError.code {
            case .canceled:
                return .cancelled
            case .notInteractive:
                return .failed("Apple Sign-In requires interactive confirmation.")
            case .failed, .invalidResponse, .notHandled, .unknown:
                return .failed("Apple Sign-In could not be completed. Please try again.")
            @unknown default:
                return .failed("Apple Sign-In failed. Please try again.")
            }
        }
        let nsError = error as NSError
        if nsError.domain == ASAuthorizationError.errorDomain,
           nsError.code == ASAuthorizationError.canceled.rawValue {
            return .cancelled
        }
        if nsError.domain == NSURLErrorDomain {
            return .networkUnavailable
        }
        return .failed("Apple Sign-In failed. Please try again.")
    }
}
