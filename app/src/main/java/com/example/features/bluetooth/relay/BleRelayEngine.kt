package com.example.features.bluetooth.relay

import com.example.features.bluetooth.security.BleEmergencyFrame
import com.example.features.bluetooth.security.BleEmergencyPacketCodec

/**
 * Represents a nearby SafeHer emergency beacon detected via Bluetooth LE by an opted-in
 * SafeHer device (User B). Contains zero sender PII.
 */
data class DetectedBleEmergencyRelay(
    val incidentToken: String,
    val isDuress: Boolean,
    val hopCount: Int,
    val rssiDbm: Int,
    val createdAtEpochSec: Long,
    val expiresAtEpochSec: Long,
    val detectedAtMs: Long,
    val sourceDeviceHash: String,
    val relayStatus: String = "DETECTED", // DETECTED | ACCEPTED | FORWARDED | SYNCED_CLOUD
    val forwardedAtMs: Long? = null
) {
    val acceptedByUser: Boolean
        get() = relayStatus in setOf("ACCEPTED", "FORWARDED", "SYNCED_CLOUD")

    val syncedToCloud: Boolean
        get() = relayStatus == "SYNCED_CLOUD"

    val sourceAddressHash: String
        get() = sourceDeviceHash

    val distanceEstimate: String
        get() = when {
            rssiDbm >= -60 -> "~5–10m away"
            rssiDbm >= -75 -> "~10–25m away"
            rssiDbm >= -88 -> "~25–45m away"
            else -> "~45m+ away"
        }
}

sealed class RelayIngestDecision {
    data class AcceptedNew(val relay: DetectedBleEmergencyRelay) : RelayIngestDecision()
    data object RejectedDuplicate : RelayIngestDecision()
    data object RejectedExpired : RelayIngestDecision()
    data object RejectedInvalidSignature : RelayIngestDecision()
    data object RejectedMaxHops : RelayIngestDecision()
}

/**
 * Pure-Kotlin BLE SafeHer-to-SafeHer store-and-forward relay engine.
 * Handles:
 * - Frame signature & expiry verification
 * - Bounded duplicate alert prevention cache
 * - Multi-hop forwarding (increments hopCount, re-signs frame, caps at MAX_HOPS)
 * - Pending cloud-sync queue for User B's `emergency_relay_logs`
 */
class BleRelayEngine(
    private val clockEpochSec: () -> Long = { System.currentTimeMillis() / 1000L }
) {
    private val lock = Any()
    private val seenExpiriesSec = LinkedHashMap<String, Long>(64, 0.75f, false)
    private val activeRelays = LinkedHashMap<String, DetectedBleEmergencyRelay>(32, 0.75f, false)

    fun ingestRawServiceData(
        rawBytes: ByteArray,
        rssiDbm: Int,
        sourceDeviceHash: String
    ): RelayIngestDecision {
        val nowSec = clockEpochSec()
        val frame = BleEmergencyPacketCodec.decodeAndVerifyFrame(rawBytes, nowEpochSec = nowSec)
            ?: return classifyInvalidFrame(rawBytes, nowSec)

        return ingestVerifiedFrame(frame, rssiDbm, sourceDeviceHash, nowSec)
    }

    fun ingestVerifiedFrame(
        frame: BleEmergencyFrame,
        rssiDbm: Int,
        sourceDeviceHash: String,
        nowSec: Long = clockEpochSec()
    ): RelayIngestDecision {
        if (frame.isExpiredAt(nowSec)) return RelayIngestDecision.RejectedExpired
        if (frame.hopCount > BleEmergencyPacketCodec.MAX_HOPS) return RelayIngestDecision.RejectedMaxHops

        synchronized(lock) {
            pruneExpiredLocked(nowSec)
            if (seenExpiriesSec.containsKey(frame.incidentToken)) {
                return RelayIngestDecision.RejectedDuplicate
            }
            seenExpiriesSec[frame.incidentToken] = frame.expiresAtEpochSec
            trimSeenLocked()

            val relay = DetectedBleEmergencyRelay(
                incidentToken = frame.incidentToken,
                isDuress = frame.isDuress,
                hopCount = frame.hopCount,
                rssiDbm = rssiDbm,
                createdAtEpochSec = frame.createdAtEpochSec,
                expiresAtEpochSec = frame.expiresAtEpochSec,
                detectedAtMs = nowSec * 1000L,
                sourceDeviceHash = sourceDeviceHash.take(16).ifBlank { "BLE-NODE" }
            )
            activeRelays[frame.incidentToken] = relay
            return RelayIngestDecision.AcceptedNew(relay)
        }
    }

    /**
     * Marks a locally originated incident token as seen so the originating device does not
     * re-trigger an alert on its own echoed beacon.
     */
    fun markOwnIncidentSeen(incidentToken: String, expiresAtEpochSec: Long) {
        synchronized(lock) {
            seenExpiriesSec[incidentToken] = expiresAtEpochSec
            trimSeenLocked()
        }
    }

    /**
     * Builds the next-hop re-authenticated BLE frame when User B accepts & forwards a detected
     * emergency relay. Returns null if expired or already at MAX_HOPS.
     */
    fun prepareForwardFrame(incidentToken: String): Pair<BleEmergencyFrame, ByteArray>? {
        val nowSec = clockEpochSec()
        synchronized(lock) {
            pruneExpiredLocked(nowSec)
            val existing = activeRelays[incidentToken] ?: return null
            if (nowSec > existing.expiresAtEpochSec) {
                activeRelays.remove(incidentToken)
                return null
            }
            if (existing.hopCount >= BleEmergencyPacketCodec.MAX_HOPS) {
                return null
            }
            val nextHop = existing.hopCount + 1
            val remainingMin = (((existing.expiresAtEpochSec - existing.createdAtEpochSec) + 59) / 60)
                .toInt()
                .coerceIn(5, 1275)
            val nextFrame = BleEmergencyFrame(
                incidentToken = existing.incidentToken,
                isDuress = existing.isDuress,
                hopCount = nextHop,
                createdAtEpochSec = existing.createdAtEpochSec,
                ttlMinutes = remainingMin
            )
            val encoded = BleEmergencyPacketCodec.encodeFrame(nextFrame)
            activeRelays[incidentToken] = existing.copy(
                hopCount = nextHop,
                relayStatus = "FORWARDED",
                forwardedAtMs = nowSec * 1000L
            )
            return nextFrame to encoded
        }
    }

    fun markRelaySynced(incidentToken: String) {
        synchronized(lock) {
            val existing = activeRelays[incidentToken] ?: return
            activeRelays[incidentToken] = existing.copy(relayStatus = "SYNCED_CLOUD")
        }
    }

    fun dismissRelay(incidentToken: String) {
        synchronized(lock) {
            activeRelays.remove(incidentToken)
        }
    }

    fun currentActiveRelays(): List<DetectedBleEmergencyRelay> {
        val nowSec = clockEpochSec()
        synchronized(lock) {
            pruneExpiredLocked(nowSec)
            return activeRelays.values.sortedByDescending { it.detectedAtMs }
        }
    }

    fun pendingSyncRelays(): List<DetectedBleEmergencyRelay> {
        return currentActiveRelays().filter { it.relayStatus != "SYNCED_CLOUD" }
    }

    private fun classifyInvalidFrame(rawBytes: ByteArray, nowSec: Long): RelayIngestDecision {
        // Distinguish expired frames with valid HMAC from invalid/spoofed frames
        if (rawBytes.size == BleEmergencyPacketCodec.FRAME_BYTES &&
            rawBytes[0] == 0x53.toByte() && rawBytes[1] == 0x48.toByte()
        ) {
            val frameCreatedSec = java.nio.ByteBuffer.wrap(rawBytes, 9, 4).int.toLong() and 0xFFFFFFFFL
            val maybeExpired = BleEmergencyPacketCodec.decodeAndVerifyFrame(
                rawBytes,
                nowEpochSec = frameCreatedSec
            )
            if (maybeExpired != null && maybeExpired.isExpiredAt(nowSec)) {
                return RelayIngestDecision.RejectedExpired
            }
        }
        return RelayIngestDecision.RejectedInvalidSignature
    }

    private fun pruneExpiredLocked(nowSec: Long) {
        val seenIter = seenExpiriesSec.entries.iterator()
        while (seenIter.hasNext()) {
            if (nowSec > seenIter.next().value) seenIter.remove()
        }
        val relayIter = activeRelays.entries.iterator()
        while (relayIter.hasNext()) {
            if (nowSec > relayIter.next().value.expiresAtEpochSec) relayIter.remove()
        }
    }

    private fun trimSeenLocked() {
        while (seenExpiriesSec.size > MAX_SEEN_ENTRIES) {
            val oldest = seenExpiriesSec.entries.firstOrNull()?.key ?: break
            seenExpiriesSec.remove(oldest)
        }
    }

    companion object {
        private const val MAX_SEEN_ENTRIES = 256
    }
}
