package com.example

import com.example.core.AuthBruteForceProtector
import com.example.features.bluetooth.relay.BleRelayEngine
import com.example.features.bluetooth.relay.RelayIngestDecision
import com.example.features.bluetooth.security.BleEmergencyFrame
import com.example.features.bluetooth.security.BleEmergencyPacketCodec
import com.example.features.sos.duress.PersistedEmergencySession
import com.example.features.sos.pin.DualPinConfigValidation
import com.example.features.sos.pin.DualPinManager
import com.example.features.sos.pin.DualPinVerifyResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit test suite verifying:
 * 1. 4-digit Normal & Duress PIN validation, PBKDF2-SHA256 matching, brute-force lockout, and non-SOS on typos.
 * 2. Encrypted local emergency session persistence round-trip across app restarts.
 * 3. Compact 18-byte BLE SafeHer-to-SafeHer packet codec (HMAC-SHA256 tamper resistance, zero PII, AES-GCM).
 * 4. BLE multi-hop relay engine (dedup, expiry rejection, hop increment, MAX_HOPS cap, pending cloud sync queue).
 */
class DuressPinAndBleRelayTest {

    @Test
    fun dualPinValidation_rejectsWeakSameOrMismatchedPins() {
        val manager = DualPinManager()

        assertTrue(manager.validatePinPair("1234", "7391", "7391") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validatePinPair("4829", "0000", "0000") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validatePinPair("4829", "4829", "4829") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validatePinPair("4829", "7391", "7392") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validatePinPair("482", "7391", "7391") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validatePinPair("4829", "7391", "7391") is DualPinConfigValidation.Valid)
    }

    @Test
    fun dualPinVerification_distinguishesNormalDuressAndIncorrectWithLockout() {
        var fakeClockMs = 1_700_000_000_000L
        val manager = DualPinManager(
            AuthBruteForceProtector(
                layer2LockoutThreshold = 5,
                layer2LockoutDurationMs = 15L * 60L * 1000L,
                clockMs = { fakeClockMs }
            )
        )
        val normalHash = manager.hashPin("4829")
        val duressHash = manager.hashPin("7391")

        // Never plaintext
        assertFalse(normalHash.contains("4829"))
        assertFalse(duressHash.contains("7391"))

        assertEquals(
            DualPinVerifyResult.NormalPinMatched,
            manager.evaluatePin("4829", normalHash, duressHash)
        )
        assertEquals(
            DualPinVerifyResult.DuressPinMatched,
            manager.evaluatePin("7391", normalHash, duressHash)
        )

        // Incorrect attempts never trigger Duress SOS and eventually lock out
        repeat(4) {
            val res = manager.evaluatePin("9513", normalHash, duressHash)
            assertTrue("Expected Incorrect on wrong PIN, got $res", res is DualPinVerifyResult.Incorrect)
            fakeClockMs += 10_000L // advance past short backoff delay
        }
        val fifth = manager.evaluatePin("9513", normalHash, duressHash)
        assertTrue("Expected lockout on 5th failed attempt, got $fifth", fifth is DualPinVerifyResult.LockedOut)
    }

    @Test
    fun persistedEmergencySession_survivesSerializeDeserializeRoundTrip() {
        val original = PersistedEmergencySession(
            active = true,
            incidentId = "DUR-987654",
            packetId = "SOS-ABCD12",
            emergencyType = "DURESS",
            discreetUiMode = true,
            startedAtMillis = 1_733_000_000_000L,
            latitude = 23.2156,
            longitude = 72.6369,
            locationAccuracyMeters = 14.5f,
            locationAvailable = true,
            locationLabel = "Sector 7, Gandhinagar"
        )
        val serialized = original.serialize()
        assertTrue(serialized.startsWith("v1|1|DUR-987654|"))

        val restored = PersistedEmergencySession.deserialize(serialized)
        assertEquals(original, restored)
        assertFalse(PersistedEmergencySession.deserialize("").active)
    }

    @Test
    fun blePacketCodec_fitsLegacy31ByteLimit_rejectsTampering_andContainsZeroPii() {
        val nowSec = 1_733_000_000L
        val token = BleEmergencyPacketCodec.deriveIncidentToken("DUR-1001")
        assertEquals(12, token.length)

        val frame = BleEmergencyFrame(
            incidentToken = token,
            isDuress = true,
            hopCount = 1,
            createdAtEpochSec = nowSec,
            ttlMinutes = 60
        )
        val wire = BleEmergencyPacketCodec.encodeFrame(frame)
        assertEquals(BleEmergencyPacketCodec.FRAME_BYTES, wire.size)
        assertTrue("Wire frame must fit inside 31-byte legacy BLE advertisement", wire.size <= 18)

        val decoded = BleEmergencyPacketCodec.decodeAndVerifyFrame(wire, nowEpochSec = nowSec + 120L)
        assertNotNull(decoded)
        assertEquals(token, decoded?.incidentToken)
        assertEquals(true, decoded?.isDuress)
        assertEquals(1, decoded?.hopCount)

        // Single-bit tamper must fail HMAC verification
        val tampered = wire.copyOf()
        tampered[4] = (tampered[4].toInt() xor 0x01).toByte()
        assertNull(BleEmergencyPacketCodec.decodeAndVerifyFrame(tampered, nowEpochSec = nowSec + 120L))

        // Expired frame must fail decoding
        assertNull(BleEmergencyPacketCodec.decodeAndVerifyFrame(wire, nowEpochSec = nowSec + 7200L))

        // AES-256-GCM store-and-forward payload round-trip
        val secretPayload = "incident=$token;lat=23.2156;lng=72.6369"
        val cipherBytes = BleEmergencyPacketCodec.encryptRelayPayload(secretPayload.toByteArray(Charsets.UTF_8))
        assertFalse(String(cipherBytes, Charsets.ISO_8859_1).contains(token))
        val decrypted = BleEmergencyPacketCodec.decryptRelayPayload(cipherBytes)?.toString(Charsets.UTF_8)
        assertEquals(secretPayload, decrypted)
    }

    @Test
    fun bleRelayEngine_enforcesDedupExpiryMultiHopIncrementAndMaxHopCap() {
        var clockSec = 1_733_000_000L
        val engine = BleRelayEngine(clockEpochSec = { clockSec })

        val token = BleEmergencyPacketCodec.deriveIncidentToken("INC-RELAY-1")
        val initialFrame = BleEmergencyFrame(
            incidentToken = token,
            isDuress = false,
            hopCount = 0,
            createdAtEpochSec = clockSec,
            ttlMinutes = 30
        )
        val raw = BleEmergencyPacketCodec.encodeFrame(initialFrame)

        // First ingest accepted
        val first = engine.ingestRawServiceData(raw, rssiDbm = -64, sourceDeviceHash = "NODE1234")
        assertTrue(first is RelayIngestDecision.AcceptedNew)

        // Duplicate beacon rejected
        val dup = engine.ingestRawServiceData(raw, rssiDbm = -62, sourceDeviceHash = "NODE1234")
        assertEquals(RelayIngestDecision.RejectedDuplicate, dup)

        // User B accepts & forwards -> hop increments to 1 and frame re-signs cleanly
        val forward1 = engine.prepareForwardFrame(token)
        assertNotNull(forward1)
        assertEquals(1, forward1?.first?.hopCount)
        assertEquals(1, engine.pendingSyncRelays().size)

        // Marking synced removes it from pending sync queue
        engine.markRelaySynced(token)
        assertEquals(0, engine.pendingSyncRelays().size)

        // Max-hop frame cannot be forwarded further
        val maxToken = BleEmergencyPacketCodec.deriveIncidentToken("INC-MAX-HOP")
        val maxFrame = BleEmergencyFrame(
            incidentToken = maxToken,
            isDuress = true,
            hopCount = BleEmergencyPacketCodec.MAX_HOPS,
            createdAtEpochSec = clockSec,
            ttlMinutes = 30
        )
        val maxIngest = engine.ingestVerifiedFrame(maxFrame, rssiDbm = -70, sourceDeviceHash = "NODE9999")
        assertTrue(maxIngest is RelayIngestDecision.AcceptedNew)
        assertNull(engine.prepareForwardFrame(maxToken))

        // Expired frame rejected
        clockSec += 3600L
        val expiredDecision = engine.ingestRawServiceData(raw, rssiDbm = -65, sourceDeviceHash = "NODE1234")
        assertEquals(RelayIngestDecision.RejectedExpired, expiredDecision)
    }
}
