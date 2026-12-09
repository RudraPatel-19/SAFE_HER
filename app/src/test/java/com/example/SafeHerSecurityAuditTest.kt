package com.example

import com.example.core.OfflineSosMeshProtocol
import com.example.data.cloud.redactUserIdInPath
import com.example.features.bluetooth.relay.BleRelayEngine
import com.example.features.bluetooth.relay.RelayIngestDecision
import com.example.features.bluetooth.security.BleEmergencyFrame
import com.example.features.bluetooth.security.BleEmergencyPacketCodec
import com.example.features.sos.duress.PersistedEmergencySession
import com.example.features.sos.pin.DualPinManager
import com.example.features.sos.pin.DualPinVerifyResult
import com.example.workers.OfflineSyncCoordinator
import com.google.firebase.firestore.FirebaseFirestoreException
import com.safeher.shared.emergency.EmergencyWorkflowRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Security, privacy, offline reliability, and emergency workflow verification tests.
 */
class SafeHerSecurityAuditTest {

    @Test
    fun expiredAuthSession_andPermissionDenied_classifiedAsPermanentSyncFailures() {
        assertTrue(OfflineSyncCoordinator.isPermanentAuthOrPermissionCode("UNAUTHENTICATED"))
        assertTrue(OfflineSyncCoordinator.isPermanentAuthOrPermissionCode("PERMISSION_DENIED"))
        assertFalse(OfflineSyncCoordinator.isPermanentAuthOrPermissionCode("UNAVAILABLE"))
        assertFalse(OfflineSyncCoordinator.isPermanentAuthOrPermissionCode("DEADLINE_EXCEEDED"))

        assertTrue(OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(IllegalStateException("user-token-expired")))
        assertTrue(OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(SecurityException("PERMISSION_DENIED: missing auth")))
        assertFalse(OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(RuntimeException("network timeout")))
    }

    @Test
    fun firestoreErrorPathRedaction_masksUserIdsBeforeLogging() {
        val incidentPath = "users/abc123UID999/incidents/SH-12345"
        val volunteerPath = "volunteers/abc123UID999"
        assertEquals("users/[redacted]/incidents/SH-12345", redactUserIdInPath(incidentPath))
        assertEquals("volunteers/[redacted]", redactUserIdInPath(volunteerPath))
        assertFalse(redactUserIdInPath(incidentPath).contains("abc123UID999"))
    }

    @Test
    fun incorrectPin_neverCancelsSos_andProducesDistinctOutcomesFromNormalAndDuress() {
        val manager = DualPinManager()
        val normalHash = manager.hashPin("4829")
        val duressHash = manager.hashPin("7391")

        val wrong = manager.evaluatePin("9513", normalHash, duressHash)
        assertTrue(wrong is DualPinVerifyResult.Incorrect)

        val duress = manager.evaluatePin("7391", normalHash, duressHash)
        assertEquals(DualPinVerifyResult.DuressPinMatched, duress)

        val normal = manager.evaluatePin("4829", normalHash, duressHash)
        assertEquals(DualPinVerifyResult.NormalPinMatched, normal)
        assertNotEquals(normal, duress)
    }

    @Test
    fun appRestart_persistedEmergencySession_restoresPacketIdAndLocationUnavailableState() {
        val original = PersistedEmergencySession(
            active = true,
            incidentId = "INC-1700000000",
            packetId = "SH-ABCDEF12",
            emergencyType = "NORMAL",
            discreetUiMode = false,
            startedAtMillis = 1_700_000_000_000L,
            latitude = 0.0,
            longitude = 0.0,
            locationAccuracyMeters = -1f,
            locationAvailable = false,
            locationLabel = "Location unavailable"
        )
        val restored = PersistedEmergencySession.deserialize(original.serialize())
        assertTrue(restored.active)
        assertEquals("INC-1700000000", restored.incidentId)
        assertEquals("SH-ABCDEF12", restored.packetId)
        assertFalse(restored.locationAvailable)
        assertEquals("Location unavailable", restored.locationLabel)
    }

    @Test
    fun locationPermissionDenied_andGpsUnavailable_doNotAcceptNullIslandCoordinates() {
        assertFalse(EmergencyWorkflowRules.isValidCoordinate(0.0, 0.0))
        assertFalse(EmergencyWorkflowRules.isValidCoordinate(Double.NaN, 72.6))
        assertFalse(EmergencyWorkflowRules.isValidCoordinate(95.0, 72.6))
        assertTrue(EmergencyWorkflowRules.isValidCoordinate(23.2156, 72.6369))

        val resolved = EmergencyWorkflowRules.resolveSafeCoordinates(
            liveLat = 0.0,
            liveLng = 0.0,
            fallbackLat = 28.6139,
            fallbackLng = 77.2090
        )
        assertEquals(28.6139, resolved.first, 0.0001)
        assertEquals(77.2090, resolved.second, 0.0001)
    }

    @Test
    fun offlineSosQueue_deduplicatesSyncedAndRetainsPendingPacketsForReconnect() {
        val protocol = OfflineSosMeshProtocol()
        val p1 = protocol.createOfflinePacket(
            senderLabel = "Member",
            triggerType = "BUTTON",
            silentMode = false,
            latitude = 23.2156,
            longitude = 72.6369,
            locationLabel = "Main Road",
            batteryPercent = 64,
            hops = 0,
            relayedPeers = emptyList(),
            initialDeliveryStatus = "QUEUED_OFFLINE",
            packetId = "SH-OFFLINE-01"
        )
        val p2Synced = p1.copy(packetId = "SH-SYNCED-02", syncedToCloud = true, deliveryStatus = "SYNCED_CLOUD")

        val selected = protocol.selectPacketsForCloudSync(listOf(p1, p2Synced))
        assertEquals(1, selected.size)
        assertEquals("SH-OFFLINE-01", selected.first().packetId)
    }

    @Test
    fun bleRelay_rejectsTamperedSignature_futureSkew_expiredPackets_duplicates_andMaxHops() {
        var nowSec = 1_750_000_000L
        val token = BleEmergencyPacketCodec.deriveIncidentToken("INC-TEST-001")
        val validFrame = BleEmergencyFrame(
            incidentToken = token,
            isDuress = false,
            hopCount = 1,
            createdAtEpochSec = nowSec,
            ttlMinutes = 30
        )
        val encoded = BleEmergencyPacketCodec.encodeFrame(validFrame)

        // 1. Tampered signature rejected
        val tampered = encoded.copyOf()
        tampered[17] = (tampered[17].toInt() xor 0xFF).toByte()
        assertNull(BleEmergencyPacketCodec.decodeAndVerifyFrame(tampered, nowEpochSec = nowSec))

        // 2. Future clock skew (>10 minutes ahead) rejected
        val futureFrame = validFrame.copy(createdAtEpochSec = nowSec + 3600L)
        val futureBytes = BleEmergencyPacketCodec.encodeFrame(futureFrame)
        assertNull(BleEmergencyPacketCodec.decodeAndVerifyFrame(futureBytes, nowEpochSec = nowSec))

        // 3. Expired packet rejected
        val expiredEngine = BleRelayEngine(clockEpochSec = { nowSec + 3600L })
        val expiredDecision = expiredEngine.ingestRawServiceData(encoded, rssiDbm = -60, sourceDeviceHash = "AA11")
        assertEquals(RelayIngestDecision.RejectedExpired, expiredDecision)

        // 4. Duplicate replay rejected
        val engine = BleRelayEngine(clockEpochSec = { nowSec })
        assertTrue(engine.ingestRawServiceData(encoded, rssiDbm = -60, sourceDeviceHash = "AA11") is RelayIngestDecision.AcceptedNew)
        nowSec += 5
        assertEquals(RelayIngestDecision.RejectedDuplicate, engine.ingestRawServiceData(encoded, rssiDbm = -60, sourceDeviceHash = "AA11"))

        // 5. Max hop count (5) cannot be forwarded further
        assertFalse(EmergencyWorkflowRules.canForwardRelay(hopCount = 5, createdAtMs = 1000L, nowMs = 2000L))
    }
}
