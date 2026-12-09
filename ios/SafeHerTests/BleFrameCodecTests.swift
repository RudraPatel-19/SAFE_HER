import XCTest
@testable import SafeHer

final class BleFrameCodecTests: XCTestCase {

    func testEncodeDecodeRoundTripPreservesFieldsAndRejectsTampering() throws {
        let now: UInt64 = 1_765_000_000
        let frame = BleEmergencyFrame(
            incidentToken: BleEmergencyPacketCodec.deriveIncidentToken(from: "DUR-2026-001"),
            isDuress: true,
            hopCount: 2,
            createdAtEpochSec: UInt32(now),
            ttlMinutes: 60
        )

        let encoded = try XCTUnwrap(BleEmergencyPacketCodec.encode(frame))
        XCTAssertEqual(encoded.count, 18)

        let decoded = try XCTUnwrap(BleEmergencyPacketCodec.decode(encoded, nowEpochSec: now + 120))
        XCTAssertEqual(decoded, frame)

        // Flip a bit in the payload -> HMAC verification must reject it
        var tampered = encoded
        tampered[4] ^= 0x01
        XCTAssertNil(BleEmergencyPacketCodec.decode(tampered, nowEpochSec: now + 120))

        // Corrupt magic header -> must reject
        var badMagic = encoded
        badMagic[0] = 0x00
        XCTAssertNil(BleEmergencyPacketCodec.decode(badMagic, nowEpochSec: now + 120))

        // Expired frame must be rejected
        XCTAssertNil(BleEmergencyPacketCodec.decode(encoded, nowEpochSec: now + 4000))
    }

    func testRelayEngineDeduplicatesAndEnforcesMaxHopLimit() throws {
        let now: UInt64 = 1_765_000_000
        let engine = BleRelayEngine()

        let hop4Frame = BleEmergencyFrame(
            incidentToken: BleEmergencyPacketCodec.deriveIncidentToken(from: "INC-HOP-TEST"),
            isDuress: false,
            hopCount: 4,
            createdAtEpochSec: UInt32(now),
            ttlMinutes: 60
        )
        let hop4Bytes = try XCTUnwrap(BleEmergencyPacketCodec.encode(hop4Frame))

        // First receive accepted and produces hop 5 forward frame
        let first = engine.processIncomingData(hop4Bytes, nowEpochSec: now + 10)
        guard case .acceptedForRelay(let received, let forwarded) = first else {
            return XCTFail("Expected acceptedForRelay")
        }
        XCTAssertEqual(received.hopCount, 4)
        XCTAssertEqual(forwarded?.hopCount, 5)

        // Duplicate incident token must be ignored
        let second = engine.processIncomingData(hop4Bytes, nowEpochSec: now + 15)
        XCTAssertEqual(second, .ignoredDuplicate)

        // Frame already at maxHops (5) must not produce a hop 6 frame
        let hop5Frame = BleEmergencyFrame(
            incidentToken: BleEmergencyPacketCodec.deriveIncidentToken(from: "INC-HOP-MAX"),
            isDuress: true,
            hopCount: 5,
            createdAtEpochSec: UInt32(now),
            ttlMinutes: 60
        )
        XCTAssertNil(hop5Frame.nextHopFrame())
        let hop5Bytes = try XCTUnwrap(BleEmergencyPacketCodec.encode(hop5Frame))
        let maxHopResult = engine.processIncomingData(hop5Bytes, nowEpochSec: now + 10)
        guard case .acceptedForRelay(_, let noForward) = maxHopResult else {
            return XCTFail("Expected acceptedForRelay at hop 5")
        }
        XCTAssertNil(noForward)
    }
}
