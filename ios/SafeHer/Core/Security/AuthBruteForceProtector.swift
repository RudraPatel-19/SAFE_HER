import CryptoKit
import Foundation

enum ThrottleDecision: Equatable {
    case allowed
    case blocked(retryAfterSeconds: TimeInterval, accountJustLocked: Bool, publicMessage: String)
}

/// Two-layer brute-force protector for iOS authentication matching SafeHer's Android implementation.
/// - Layer 1 (Device sliding window): 15 failures per 15 minutes across all identifiers.
/// - Layer 2 (Per-account progressive backoff & lockout): 2s backoff on attempt 3, 5s on attempt 4,
///   and 15-minute temporary lockout + alert hook on attempt 5.
/// Persists state in iOS Keychain when configured with a `PinStorageBackend` so app kills don't reset lockouts.
final class AuthBruteForceProtector {
    private struct AccountState: Codable {
        var failureTimestamps: [TimeInterval] = []
        var cooldownUntil: TimeInterval = 0
        var lockedUntil: TimeInterval = 0
    }

    private struct PersistedState: Codable {
        var globalFailures: [TimeInterval] = []
        var perAccount: [String: AccountState] = [:]
    }

    static let layer1MaxAttempts = 15
    static let layer2LockoutThreshold = 5
    static let windowSeconds: TimeInterval = 15 * 60
    static let lockoutDurationSeconds: TimeInterval = 15 * 60

    private let lock = NSLock()
    private let layer1MaxAttempts: Int
    private let layer1WindowSeconds: TimeInterval
    private let layer2LockoutThreshold: Int
    private let layer2LockoutDurationSeconds: TimeInterval
    private let publicFailureMessage: String
    private let clock: () -> TimeInterval
    private let onAccountLocked: ((String, TimeInterval) -> Void)?
    private let persistenceBackend: PinStorageBackend?
    private let storageKey = "safeher_auth_throttle_v1"

    private var globalFailures: [TimeInterval] = []
    private var perAccount: [String: AccountState] = [:]

    init(
        layer1MaxAttempts: Int = AuthBruteForceProtector.layer1MaxAttempts,
        layer1WindowSeconds: TimeInterval = AuthBruteForceProtector.windowSeconds,
        layer2LockoutThreshold: Int = AuthBruteForceProtector.layer2LockoutThreshold,
        layer2LockoutDurationSeconds: TimeInterval = AuthBruteForceProtector.lockoutDurationSeconds,
        publicFailureMessage: String = "Incorrect email or password",
        clock: @escaping () -> TimeInterval = { Date().timeIntervalSince1970 },
        onAccountLocked: ((String, TimeInterval) -> Void)? = nil,
        persistenceBackend: PinStorageBackend? = nil
    ) {
        self.layer1MaxAttempts = layer1MaxAttempts
        self.layer1WindowSeconds = layer1WindowSeconds
        self.layer2LockoutThreshold = layer2LockoutThreshold
        self.layer2LockoutDurationSeconds = layer2LockoutDurationSeconds
        self.publicFailureMessage = publicFailureMessage
        self.clock = clock
        self.onAccountLocked = onAccountLocked
        self.persistenceBackend = persistenceBackend

        if let data = persistenceBackend?.read(account: storageKey),
           let decoded = try? JSONDecoder().decode(PersistedState.self, from: data) {
            self.globalFailures = decoded.globalFailures
            self.perAccount = decoded.perAccount
        }
    }

    func checkAllowed(accountKey: String) -> ThrottleDecision {
        lock.lock()
        defer { lock.unlock() }

        let now = clock()
        let key = normalizeKey(accountKey)

        let globalCountBefore = globalFailures.count
        globalFailures.removeAll { (now - $0) > layer1WindowSeconds }
        var dirty = globalFailures.count != globalCountBefore
        if globalFailures.count >= layer1MaxAttempts {
            if dirty { saveStateLocked() }
            let oldest = globalFailures.first ?? now
            let retryAfter = max(1, layer1WindowSeconds - (now - oldest))
            return .blocked(retryAfterSeconds: retryAfter, accountJustLocked: false, publicMessage: publicFailureMessage)
        }

        guard var acct = perAccount[key] else {
            if dirty { saveStateLocked() }
            return .allowed
        }
        let acctCountBefore = acct.failureTimestamps.count
        acct.failureTimestamps.removeAll { (now - $0) > layer1WindowSeconds }
        if acct.failureTimestamps.count != acctCountBefore {
            dirty = true
        }
        perAccount[key] = acct
        if dirty { saveStateLocked() }

        if now < acct.lockedUntil {
            return .blocked(
                retryAfterSeconds: max(1, acct.lockedUntil - now),
                accountJustLocked: false,
                publicMessage: publicFailureMessage
            )
        }
        if now < acct.cooldownUntil {
            return .blocked(
                retryAfterSeconds: max(0.5, acct.cooldownUntil - now),
                accountJustLocked: false,
                publicMessage: publicFailureMessage
            )
        }
        return .allowed
    }

    @discardableResult
    func recordFailure(accountKey: String) -> ThrottleDecision {
        var lockCallbackTarget: (String, TimeInterval)?
        let decision: ThrottleDecision = {
            lock.lock()
            defer { lock.unlock() }

            let now = clock()
            let key = normalizeKey(accountKey)

            globalFailures.removeAll { (now - $0) > layer1WindowSeconds }
            globalFailures.append(now)

            var acct = perAccount[key] ?? AccountState()
            acct.failureTimestamps.removeAll { (now - $0) > layer1WindowSeconds }
            acct.failureTimestamps.append(now)

            let count = acct.failureTimestamps.count
            var justLocked = false
            let retryAfter: TimeInterval
            if count >= layer2LockoutThreshold {
                acct.lockedUntil = now + layer2LockoutDurationSeconds
                justLocked = true
                retryAfter = layer2LockoutDurationSeconds
                let rawNormalized = accountKey.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                lockCallbackTarget = (rawNormalized, acct.lockedUntil)
            } else if count == 4 {
                acct.cooldownUntil = now + 5
                retryAfter = 5
            } else if count == 3 {
                acct.cooldownUntil = now + 2
                retryAfter = 2
            } else {
                retryAfter = 0
            }

            perAccount[key] = acct
            saveStateLocked()
            return .blocked(
                retryAfterSeconds: retryAfter,
                accountJustLocked: justLocked,
                publicMessage: publicFailureMessage
            )
        }()

        if let target = lockCallbackTarget {
            onAccountLocked?(target.0, target.1)
        }
        return decision
    }

    func recordSuccess(accountKey: String) {
        lock.lock()
        defer { lock.unlock() }
        if perAccount.removeValue(forKey: normalizeKey(accountKey)) != nil {
            saveStateLocked()
        }
    }

    private func saveStateLocked() {
        guard let backend = persistenceBackend,
              let data = try? JSONEncoder().encode(PersistedState(globalFailures: globalFailures, perAccount: perAccount)) else {
            return
        }
        _ = backend.write(account: storageKey, data: data)
    }

    private func normalizeKey(_ raw: String) -> String {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let keyMaterial = trimmed.isEmpty ? "default_account" : trimmed
        let digest = SHA256.hash(data: Data(keyMaterial.utf8))
        return digest.prefix(16).map { String(format: "%02x", $0) }.joined()
    }
}
