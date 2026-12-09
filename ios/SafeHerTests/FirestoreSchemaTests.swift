import XCTest
@testable import SafeHer

final class FirestoreSchemaTests: XCTestCase {

    func testNamedFirestoreDatabaseIdMatchesSharedBackend() {
        XCTAssertEqual(
            SafeHerFirebaseConfig.defaultNamedDatabaseID,
            "ai-studio-android-safeher-fa01a0d7-fde8-4d80-bfee-972a3cc38b99"
        )
        XCTAssertNotEqual(SafeHerFirebaseConfig.defaultNamedDatabaseID, "(default)")
    }

    func testJourneySerializationExcludesLocallyComputedScoreFields() {
        let journey = SafeJourneyRecord(
            id: "jrn_001",
            originLabel: "Home",
            destinationLabel: "Station",
            routeType: .balanced,
            etaMinutes: 18,
            checkInMinutes: 10,
            status: .active,
            sharedWithGuardians: false,
            autoSosEnabled: false,
            missedCheckIns: 0,
            localDistanceMeters: 1450.0
        )

        let payload = journey.toFirestoreCreateData()
        XCTAssertNil(payload["safetyScore"])
        XCTAssertNil(payload["localDistanceMeters"])
        XCTAssertEqual(payload["routeType"] as? String, "BALANCED")
        XCTAssertEqual(payload["status"] as? String, "ACTIVE")
        XCTAssertEqual(payload["etaMinutes"] as? Int, 18)
    }

    func testEmergencyEventWritePayloadMatchesRulesAndNeverContainsPins() throws {
        let event = EmergencyEventWritePayload(
            incidentId: "sos_test_123",
            userId: "uid_abc",
            emergencyType: .duress,
            status: .active,
            location: EmergencyLocationPayload(
                latitude: 23.0225,
                longitude: 72.5714,
                label: "GPS 23.02250, 72.57140",
                available: true
            ),
            locationAccuracy: 12.5,
            relayStatus: .advertisingBle
        )

        let data = event.toFirestoreCreateData()
        XCTAssertEqual(data["incidentId"] as? String, "sos_test_123")
        XCTAssertEqual(data["userId"] as? String, "uid_abc")
        XCTAssertEqual(data["emergencyType"] as? String, "DURESS")
        XCTAssertEqual(data["status"] as? String, "ACTIVE")
        XCTAssertEqual(data["relayStatus"] as? String, "ADVERTISING_BLE")

        // Verify exact 4 keys in location map required by firestore.rules validEmergencyLocation()
        let location = try XCTUnwrap(data["location"] as? [String: Any])
        XCTAssertEqual(Set(location.keys), Set(["latitude", "longitude", "label", "available"]))

        // Verify zero PIN keys exist anywhere in payload
        for key in data.keys {
            XCTAssertFalse(key.lowercased().contains("pin"), "PIN data must never be serialized to Firestore")
        }
    }

    func testCommunityReportAlwaysCreatesAsCommunityAndOpen() {
        let report = CommunityReportRecord(
            id: "rep_001",
            authorUid: "uid_abc",
            visibility: "COMMUNITY",
            anonymous: true,
            reporterLabel: "ShouldBeHidden",
            category: .poorLighting,
            severity: .high,
            locationLabel: "Main Street Underpass",
            mapX: 0.4,
            mapY: 0.6,
            description: "Street lights out near north exit.",
            hasEvidencePhoto: false,
            status: .resolved // must still serialize as OPEN on create
        )

        let data = report.toFirestoreCreateData()
        XCTAssertEqual(data["visibility"] as? String, "COMMUNITY")
        XCTAssertEqual(data["status"] as? String, "OPEN")
        XCTAssertEqual(data["reporterLabel"] as? String, "Anonymous")
        XCTAssertEqual(data["category"] as? String, "POOR_LIGHTING")
        XCTAssertEqual(data["severity"] as? String, "HIGH")
    }
}
