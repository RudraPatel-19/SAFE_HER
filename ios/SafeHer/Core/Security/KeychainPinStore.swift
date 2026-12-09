import CommonCrypto
import Foundation
import Security

enum DualPinVerifyOutcome: Equatable {
    case normalPin
    case duressPin
    case incorrect(remainingAttempts: Int)
    case lockedOut(until: Date)
    case notConfigured
}

struct PersistedEmergencySession: Codable, Equatable {
    let incidentId: String
    let isDuress: Bool
    let isActive: Bool
    let startedAtEpochSec: TimeInterval
}

protocol PinStorageBackend {
    func write(account: String, data: Data) -> Bool
    func read(account: String) -> Data?
    func delete(account: String)
}

final class KeychainPinBackend: PinStorageBackend {
    private let service: String

    init(service: String = "com.safeher.ios.pins") {
        self.service = service
    }

    func write(account: String, data: Data) -> Bool {
        let baseQuery: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(baseQuery as CFDictionary)
        var attributes = baseQuery
        attributes[kSecValueData as String] = data
        attributes[kSecAttrAccessible as String] = kSecAttrAccessibleAfterFirstUnlockThisDeviceOnly
        return SecItemAdd(attributes as CFDictionary, nil) == errSecSuccess
    }

    func read(account: String) -> Data? {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account,
            kSecReturnData as String: true,
            kSecMatchLimit as String: kSecMatchLimitOne
        ]
        var result: AnyObject?
        guard SecItemCopyMatching(query as CFDictionary, &result) == errSecSuccess,
              let data = result as? Data else {
            return nil
        }
        return data
    }

    func delete(account: String) {
        let query: [String: Any] = [
            kSecClass as String: kSecClassGenericPassword,
            kSecAttrService as String: service,
            kSecAttrAccount as String: account
        ]
        SecItemDelete(query as CFDictionary)
    }
}

/// iOS Keychain-backed 4-digit Normal & Duress PIN store using PBKDF2-HMAC-SHA256 (120,000 iterations).
/// Plaintext PINs and hashes are strictly device-local and NEVER uploaded to Firestore or logged.
final class KeychainPinStore {
    private struct LockoutMetadata: Codable {
        var consecutiveFailures: Int
        var lockedUntilEpochSec: TimeInterval?
    }

    private let backend: PinStorageBackend
    private let normalKey = "normal_pin_hash_v1"
    private let duressKey = "duress_pin_hash_v1"
    private let lockoutKey = "pin_lockout_state_v1"
    private let activeSessionKey = "active_emergency_session_v1"
    private let iterations: UInt32
    private let maxFailedAttempts = 5
    private let lockoutDurationSec: TimeInterval = 300

    init(
        backend: PinStorageBackend = KeychainPinBackend(),
        iterations: UInt32 = 120_000
    ) {
        self.backend = backend
        self.iterations = iterations
    }

    var hasConfiguredPins: Bool {
        readString(account: normalKey) != nil && readString(account: duressKey) != nil
    }

    func savePins(normalPin: String, duressPin: String) -> Bool {
        guard InputValidator.isValidFourDigitPin(normalPin),
              InputValidator.isValidFourDigitPin(duressPin),
              normalPin != duressPin else {
            return false
        }
        guard let normalHash = pbkdf2Hash(pin: normalPin),
              let duressHash = pbkdf2Hash(pin: duressPin) else {
            return false
        }
        let saved = writeString(account: normalKey, value: normalHash)
            && writeString(account: duressKey, value: duressHash)
        if saved {
            resetLockout()
        }
        return saved
    }

    func verify(enteredPin: String, now: Date = Date()) -> DualPinVerifyOutcome {
        guard let storedNormal = readString(account: normalKey),
              let storedDuress = readString(account: duressKey) else {
            return .notConfigured
        }

        var lockout = readLockout()
        if let untilEpoch = lockout.lockedUntilEpochSec {
            let until = Date(timeIntervalSince1970: untilEpoch)
            if now < until {
                return .lockedOut(until: until)
            } else {
                lockout = LockoutMetadata(consecutiveFailures: 0, lockedUntilEpochSec: nil)
                saveLockout(lockout)
            }
        }

        guard InputValidator.isValidFourDigitPin(enteredPin) else {
            return recordFailure(current: lockout, now: now)
        }

        if verifyHash(pin: enteredPin, stored: storedNormal) {
            resetLockout()
            return .normalPin
        }

        if verifyHash(pin: enteredPin, stored: storedDuress) {
            resetLockout()
            return .duressPin
        }

        return recordFailure(current: lockout, now: now)
    }

    func saveActiveSession(_ session: PersistedEmergencySession) {
        if let encoded = try? JSONEncoder().encode(session) {
            _ = backend.write(account: activeSessionKey, data: encoded)
        }
    }

    func readActiveSession() -> PersistedEmergencySession? {
        guard let data = backend.read(account: activeSessionKey) else { return nil }
        return try? JSONDecoder().decode(PersistedEmergencySession.self, from: data)
    }

    func clearActiveSession() {
        backend.delete(account: activeSessionKey)
    }

    func clearAllPins() {
        backend.delete(account: normalKey)
        backend.delete(account: duressKey)
        backend.delete(account: lockoutKey)
    }

    private func recordFailure(current: LockoutMetadata, now: Date) -> DualPinVerifyOutcome {
        var updated = current
        updated.consecutiveFailures += 1
        if updated.consecutiveFailures >= maxFailedAttempts {
            let until = now.addingTimeInterval(lockoutDurationSec)
            updated.lockedUntilEpochSec = until.timeIntervalSince1970
            saveLockout(updated)
            return .lockedOut(until: until)
        }
        saveLockout(updated)
        return .incorrect(remainingAttempts: max(0, maxFailedAttempts - updated.consecutiveFailures))
    }

    private func readLockout() -> LockoutMetadata {
        guard let data = backend.read(account: lockoutKey),
              let decoded = try? JSONDecoder().decode(LockoutMetadata.self, from: data) else {
            return LockoutMetadata(consecutiveFailures: 0, lockedUntilEpochSec: nil)
        }
        return decoded
    }

    private func saveLockout(_ metadata: LockoutMetadata) {
        if let data = try? JSONEncoder().encode(metadata) {
            _ = backend.write(account: lockoutKey, data: data)
        }
    }

    private func resetLockout() {
        backend.delete(account: lockoutKey)
    }

    private func pbkdf2Hash(pin: String) -> String? {
        var salt = Data(count: 16)
        let status: OSStatus = salt.withUnsafeMutableBytes { ptr in
            guard let baseAddress = ptr.baseAddress else { return errSecParam }
            return SecRandomCopyBytes(kSecRandomDefault, 16, baseAddress)
        }
        guard status == errSecSuccess else { return nil }
        guard let derived = deriveKey(pin: pin, salt: salt, iterations: iterations) else { return nil }
        return "pbkdf2_sha256$\(iterations)$\(salt.base64EncodedString())$\(derived.base64EncodedString())"
    }

    private func verifyHash(pin: String, stored: String) -> Bool {
        let parts = stored.split(separator: "$")
        guard parts.count == 4,
              parts[0] == "pbkdf2_sha256",
              let iter = UInt32(parts[1]),
              let salt = Data(base64Encoded: String(parts[2])),
              let expected = Data(base64Encoded: String(parts[3])),
              let actual = deriveKey(pin: pin, salt: salt, iterations: iter),
              actual.count == expected.count else {
            return false
        }
        var diff: UInt8 = 0
        for (a, b) in zip(actual, expected) {
            diff |= (a ^ b)
        }
        return diff == 0
    }

    private func deriveKey(pin: String, salt: Data, iterations: UInt32) -> Data? {
        let passwordData = Data(pin.utf8)
        var derived = Data(count: 32)
        let result: Int32 = derived.withUnsafeMutableBytes { derivedBytes in
            salt.withUnsafeBytes { saltBytes in
                passwordData.withUnsafeBytes { passBytes in
                    guard let derivedPtr = derivedBytes.baseAddress?.assumingMemoryBound(to: UInt8.self),
                          let saltPtr = saltBytes.baseAddress?.assumingMemoryBound(to: UInt8.self),
                          let passPtr = passBytes.baseAddress?.assumingMemoryBound(to: Int8.self) else {
                        return Int32(kCCParamError)
                    }
                    return CCKeyDerivationPBKDF(
                        CCPBKDFAlgorithm(kCCPBKDF2),
                        passPtr,
                        passwordData.count,
                        saltPtr,
                        salt.count,
                        CCPseudoRandomAlgorithm(kCCPRFHmacAlgSHA256),
                        iterations,
                        derivedPtr,
                        32
                    )
                }
            }
        }
        return result == kCCSuccess ? derived : nil
    }

    private func writeString(account: String, value: String) -> Bool {
        backend.write(account: account, data: Data(value.utf8))
    }

    private func readString(account: String) -> String? {
        guard let data = backend.read(account: account) else { return nil }
        return String(data: data, encoding: .utf8)
    }
}
