import Foundation
import XCTest
@testable import SafeHer

private final class InMemoryPinBackend: PinStorageBackend {
    private var storage: [String: Data] = [:]

    func write(account: String, data: Data) -> Bool {
        storage[account] = data
        return true
    }

    func read(account: String) -> Data? {
        storage[account]
    }

    func delete(account: String) {
        storage.removeValue(forKey: account)
    }
}

final class OfflineQueueAndSecurityTests: XCTestCase {

    func testDualPinVerificationLockoutAndSessionPersistence() {
        let backend = InMemoryPinBackend()
        let store = KeychainPinStore(backend: backend, iterations: 1_000)

        XCTAssertFalse(store.hasConfiguredPins)
        // Identical PINs must be rejected
        XCTAssertFalse(store.savePins(normalPin: "1234", duressPin: "1234"))
        // Non-4-digit PINs must be rejected
        XCTAssertFalse(store.savePins(normalPin: "123", duressPin: "5678"))
        // Valid distinct PINs succeed
        XCTAssertTrue(store.savePins(normalPin: "1234", duressPin: "9876"))
        XCTAssertTrue(store.hasConfiguredPins)

        let now = Date(timeIntervalSince1970: 1_765_000_000)
        XCTAssertEqual(store.verify(enteredPin: "1234", now: now), .normalPin)
        XCTAssertEqual(store.verify(enteredPin: "9876", now: now), .duressPin)

        // 5 consecutive wrong entries trigger lockout
        for attempt in 1...4 {
            XCTAssertEqual(store.verify(enteredPin: "0000", now: now), .incorrect(remainingAttempts: 5 - attempt))
        }
        if case .lockedOut = store.verify(enteredPin: "0000", now: now) {
            // Expected lockout
        } else {
            XCTFail("Expected lockout after 5 wrong PIN attempts")
        }

        // Even correct PIN is blocked during active lockout window
        if case .lockedOut = store.verify(enteredPin: "1234", now: now.addingTimeInterval(60)) {
            // Expected still locked
        } else {
            XCTFail("Expected lockout to persist during cooldown")
        }

        // After lockout expires, valid PIN succeeds
        XCTAssertEqual(store.verify(enteredPin: "1234", now: now.addingTimeInterval(305)), .normalPin)

        // Persisted active duress session survives reload
        let session = PersistedEmergencySession(
            incidentId: "sos_duress_1",
            isDuress: true,
            isActive: true,
            startedAtEpochSec: now.timeIntervalSince1970
        )
        store.saveActiveSession(session)
        XCTAssertEqual(store.readActiveSession(), session)
        store.clearActiveSession()
        XCTAssertNil(store.readActiveSession())
    }

    func testOfflineEmergencyStoreDeduplicatesAndTracksRetryFailure() {
        let tempDir = FileManager.default.temporaryDirectory
            .appendingPathComponent("SafeHerTests-\(UUID().uuidString)", isDirectory: true)
        defer { try? FileManager.default.removeItem(at: tempDir) }

        let store = OfflineEmergencyStore(directoryURL: tempDir)
        let item1 = OfflineQueuedEmergencyItem(
            id: "sos_1-create",
            incidentId: "sos_1",
            userId: "uid_1",
            kind: .createEmergencyIncident,
            triggerType: .button,
            emergencyType: .normal,
            status: .active,
            silentMode: false,
            latitude: 23.0,
            longitude: 72.5,
            locationLabel: "GPS 23.0, 72.5",
            locationAvailable: true,
            locationAccuracy: 10.0,
            relayStatus: .queuedOffline,
            meshHops: 0,
            createdAtEpochSec: 1_765_000_000,
            retryCount: 0,
            syncState: .pending,
            lastError: nil
        )

        store.enqueue(item1)
        // Re-enqueue same (incidentId, kind) must deduplicate rather than duplicate
        store.enqueue(item1)
        XCTAssertEqual(store.loadAll().count, 1)

        // Marking failed increments retry count
        let afterFail = store.markFailed(id: item1.id, errorMessage: "Offline")
        XCTAssertEqual(afterFail.first?.retryCount, 1)
        XCTAssertEqual(afterFail.first?.syncState, .failed)

        // Removing clears item
        store.remove(id: item1.id)
        XCTAssertTrue(store.loadAll().isEmpty)
    }

    func testInputValidatorRejectsMarkupAndWeakPasswords() {
        XCTAssertNotNil(InputValidator.validateFullName("<script>alert(1)</script>"))
        XCTAssertNil(InputValidator.validateFullName("Ananya Patel"))

        XCTAssertNotNil(InputValidator.validateEmail("not-an-email"))
        XCTAssertNil(InputValidator.validateEmail("member@example.com"))

        XCTAssertNotNil(InputValidator.validatePasswordForSignUp("weakpass"))
        XCTAssertNil(InputValidator.validatePasswordForSignUp("StrongPass1"))

        XCTAssertFalse(InputValidator.isValidLocalFileName("../escape.m4a"))
        XCTAssertTrue(InputValidator.isValidLocalFileName("audio_evidence_01.m4a"))
    }
}
