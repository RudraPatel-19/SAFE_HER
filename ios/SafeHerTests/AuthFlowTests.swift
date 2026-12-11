import AuthenticationServices
import Foundation
import XCTest
@testable import SafeHer

private final class InMemoryAppleStorageBackend: PinStorageBackend {
    private var store: [String: Data] = [:]

    func write(account: String, data: Data) -> Bool {
        store[account] = data
        return true
    }

    func read(account: String) -> Data? {
        store[account]
    }

    func delete(account: String) {
        store.removeValue(forKey: account)
    }
}

final class AuthFlowTests: XCTestCase {

    func testAppleNonceGenerationIsRandomUrlSafeAndSha256Hex() {
        let nonce1 = AppleSignInHelper.randomNonceString(length: 32)
        let nonce2 = AppleSignInHelper.randomNonceString(length: 32)

        XCTAssertEqual(nonce1.count, 32)
        XCTAssertEqual(nonce2.count, 32)
        XCTAssertNotEqual(nonce1, nonce2)

        let hash1 = AppleSignInHelper.sha256(nonce1)
        let hash2 = AppleSignInHelper.sha256(nonce1)
        XCTAssertEqual(hash1.count, 64)
        XCTAssertEqual(hash1, hash2)
        XCTAssertNotEqual(hash1, AppleSignInHelper.sha256(nonce2))
    }

    func testApplePrivateRelayEmailDetection() {
        XCTAssertTrue(AppleSignInHelper.isPrivateRelayEmail("9x2k4abc@privaterelay.appleid.com"))
        XCTAssertTrue(AppleSignInHelper.isPrivateRelayEmail("  User@PRIVATERELAY.APPLEID.COM "))
        XCTAssertFalse(AppleSignInHelper.isPrivateRelayEmail("@privaterelay.appleid.com"))
        XCTAssertFalse(AppleSignInHelper.isPrivateRelayEmail("meera@icloud.com"))
        XCTAssertFalse(AppleSignInHelper.isPrivateRelayEmail(""))
        XCTAssertFalse(AppleSignInHelper.isPrivateRelayEmail(nil))
    }

    func testAppleIdentityKeychainStorePreservesFirstLoginDataOnReturningEmptyLogin() {
        let backend = InMemoryAppleStorageBackend()
        let store = AppleIdentityKeychainStore(backend: backend)

        let first = store.saveInitialIfAvailable(
            appleUserId: "001234.apple.user",
            fullName: "Neha Kulkarni",
            email: "relay77@privaterelay.appleid.com"
        )
        XCTAssertEqual(first.fullName, "Neha Kulkarni")
        XCTAssertEqual(first.email, "relay77@privaterelay.appleid.com")
        XCTAssertTrue(first.isPrivateRelayEmail)
        XCTAssertEqual(store.lastSignedInAppleUserId(), "001234.apple.user")

        // Returning login omits name & email — cached identity must survive intact
        let returning = store.saveInitialIfAvailable(
            appleUserId: "001234.apple.user",
            fullName: "",
            email: ""
        )
        XCTAssertEqual(returning.fullName, "Neha Kulkarni")
        XCTAssertEqual(returning.email, "relay77@privaterelay.appleid.com")
        XCTAssertTrue(returning.isPrivateRelayEmail)

        store.clearLastSignedInAppleUserId()
        XCTAssertNil(store.lastSignedInAppleUserId())
    }

    func testUserProfileNonDestructiveMergeProtectsReturningAppleUsersAndExcludesSecrets() {
        let initial = UserProfileRecord.mergedNonDestructively(
            existing: nil,
            uid: "uid_apple_ios_1",
            incomingName: "Priya Menon",
            incomingEmail: "z9q1@privaterelay.appleid.com",
            providerId: "apple.com",
            providerIds: ["apple.com"],
            emailVerified: true
        )

        XCTAssertEqual(initial.fullName, "Priya Menon")
        XCTAssertEqual(initial.email, "z9q1@privaterelay.appleid.com")
        XCTAssertEqual(initial.authProvider, "apple.com")
        XCTAssertEqual(initial.linkedProviders, ["apple.com"])
        XCTAssertTrue(initial.isPrivateRelayEmail)
        XCTAssertTrue(initial.profileCompleted)
        XCTAssertEqual(initial.accountStatus, "ACTIVE")

        // Returning Apple login sends empty name/email; existing profile must never be wiped
        let returning = UserProfileRecord.mergedNonDestructively(
            existing: initial,
            uid: "uid_apple_ios_1",
            incomingName: "",
            incomingEmail: "",
            providerId: "apple.com",
            providerIds: ["apple.com"],
            emailVerified: true
        )
        XCTAssertEqual(returning.fullName, "Priya Menon")
        XCTAssertEqual(returning.email, "z9q1@privaterelay.appleid.com")
        XCTAssertTrue(returning.isPrivateRelayEmail)
        XCTAssertTrue(returning.profileCompleted)

        // Verify Supabase row serialization matches PostgreSQL schema & omits credentials
        let payload = returning.toSupabaseRow(isCreate: true)
        XCTAssertEqual(payload["auth_provider"] as? String, "apple.com")
        XCTAssertEqual(payload["account_status"] as? String, "ACTIVE")
        XCTAssertEqual(payload["is_private_relay_email"] as? Bool, true)
        XCTAssertNil(payload["password"])
        XCTAssertNil(payload["idToken"])
        XCTAssertNil(payload["rawNonce"])
    }

    func testAppleAuthorizationErrorMappingHandlesCancelAndNetwork() {
        let cancelError = NSError(
            domain: ASAuthorizationError.errorDomain,
            code: ASAuthorizationError.canceled.rawValue,
            userInfo: nil
        )
        XCTAssertEqual(AppleSignInHelper.mapAuthorizationError(cancelError), .cancelled)

        let networkError = NSError(
            domain: NSURLErrorDomain,
            code: NSURLErrorNotConnectedToInternet,
            userInfo: nil
        )
        XCTAssertEqual(AppleSignInHelper.mapAuthorizationError(networkError), .networkUnavailable)
    }

    func testAuthErrorDescriptionsCoverAppleRevocationCancellationAndAccountCollision() {
        XCTAssertFalse((AuthRepositoryError.appleCancelled.errorDescription ?? "").isEmpty)
        XCTAssertTrue((AuthRepositoryError.appleAuthorizationRevoked.errorDescription ?? "").lowercased().contains("revoked"))
        XCTAssertTrue((AuthRepositoryError.accountExistsWithDifferentCredential.errorDescription ?? "").lowercased().contains("different"))
    }
}
