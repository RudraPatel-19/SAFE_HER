import XCTest
@testable import SafeHer

final class FirestoreSchemaTests: XCTestCase {

    func testFirebaseProjectIdAndSupabaseConfigValidation() {
        XCTAssertEqual(
            SafeHerFirebaseConfig.expectedFirebaseProjectID,
            "gen-lang-client-0178664543"
        )

        let secretRejected = SafeHerSupabaseConfig.validateConfig(
            urlString: "https://example.supabase.co",
            publishableKey: "sb_secret_not_allowed_on_mobile"
        )
        XCTAssertFalse(secretRejected.isValid)
        XCTAssertEqual(secretRejected.error, .secretKeyRejected)

        let serviceRoleRejected = SafeHerSupabaseConfig.validateConfig(
            urlString: "https://example.supabase.co",
            publishableKey: "eyJ_service_role_key_example"
        )
        XCTAssertFalse(serviceRoleRejected.isValid)
        XCTAssertEqual(serviceRoleRejected.error, .secretKeyRejected)

        let valid = SafeHerSupabaseConfig.validateConfig(
            urlString: "https://example.supabase.co",
            publishableKey: "sb_publishable_demo_public_key"
        )
        XCTAssertTrue(valid.isValid)
        XCTAssertNil(valid.error)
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

        let payload = journey.toSupabaseRow(uid: "uid_abc")
        XCTAssertNil(payload["safetyScore"])
        XCTAssertNil(payload["localDistanceMeters"])
        XCTAssertEqual(payload["user_id"] as? String, "uid_abc")
        XCTAssertEqual(payload["route_type"] as? String, "BALANCED")
        XCTAssertEqual(payload["status"] as? String, "ACTIVE")
        XCTAssertEqual(payload["eta_minutes"] as? Int, 18)
    }

    func testEmergencyEventWritePayloadMatchesSupabaseSchemaAndNeverContainsPins() {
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

        let data = event.toSupabaseCreateRow()
        XCTAssertEqual(data["id"] as? String, "sos_test_123")
        XCTAssertEqual(data["incident_id"] as? String, "sos_test_123")
        XCTAssertEqual(data["user_id"] as? String, "uid_abc")
        XCTAssertEqual(data["emergency_type"] as? String, "DURESS")
        XCTAssertEqual(data["status"] as? String, "ACTIVE")
        XCTAssertEqual(data["relay_status"] as? String, "ADVERTISING_BLE")
        XCTAssertEqual(data["location_latitude"] as? Double, 23.0225)
        XCTAssertEqual(data["location_longitude"] as? Double, 72.5714)
        XCTAssertEqual(data["location_available"] as? Bool, true)

        // Verify zero PIN keys exist anywhere in payload
        for key in data.keys {
            XCTAssertFalse(key.lowercased().contains("pin"), "PIN data must never be serialized to cloud database")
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

        let data = report.toSupabaseRow()
        XCTAssertEqual(data["visibility"] as? String, "COMMUNITY")
        XCTAssertEqual(data["status"] as? String, "OPEN")
        XCTAssertEqual(data["reporter_label"] as? String, "Anonymous")
        XCTAssertEqual(data["category"] as? String, "POOR_LIGHTING")
        XCTAssertEqual(data["severity"] as? String, "HIGH")
    }
}
