package com.example.features.bluetooth.security

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.Mac
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Decoded, authenticated SafeHer BLE emergency beacon frame.
 * Contains ZERO personal PII (no name, phone number, or email).
 */
data class BleEmergencyFrame(
    val incidentToken: String,     // 12-char uppercase hex token (6 bytes on air)
    val isDuress: Boolean,
    val hopCount: Int,             // 0..5
    val createdAtEpochSec: Long,
    val ttlMinutes: Int            // 5..1275 minutes
) {
    val expiresAtEpochSec: Long get() = createdAtEpochSec + (ttlMinutes * 60L)

    fun isExpiredAt(nowEpochSec: Long): Boolean = nowEpochSec > expiresAtEpochSec
}

/**
 * Compact 18-byte BLE Service Data frame codec + AES-256-GCM envelope helper for
 * SafeHer-to-SafeHer emergency relay communication.
 *
 * Wire format (18 bytes — strictly fits legacy 31-byte BLE 4.x advertisement packets):
 *   [0..1]   Magic "SH" (0x53, 0x48)
 *   [2]      Header: bits 7..4 = version (0x1), bit 3 = duress flag, bits 2..0 = hopCount (0..5)
 *   [3..8]   6-byte unique incident token
 *   [9..12]  4-byte epoch seconds (big-endian unsigned 32-bit)
 *   [13]     1-byte TTL in 5-minute units (1..255 => 5..1275 min)
 *   [14..17] 4-byte truncated HMAC-SHA256 authentication tag over bytes [0..13]
 */
object BleEmergencyPacketCodec {

    const val FRAME_BYTES = 18
    const val MAX_HOPS = 5
    const val DEFAULT_TTL_MINUTES = 60

    private const val MAGIC_0: Byte = 0x53 // 'S'
    private const val MAGIC_1: Byte = 0x48 // 'H'
    private const val PROTOCOL_VERSION = 1
    private const val HMAC_ALGORITHM = "HmacSHA256"
    private const val AES_TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_IV_BYTES = 12
    private const val GCM_TAG_BITS = 128

    private val secureRandom = SecureRandom()

    // Protocol-domain shared authentication key for inter-device BLE frame verification.
    // Note: Protects against random BLE noise and casual spoofing; not a substitute for
    // per-user PKI in adversarial nation-state threat models (documented in README limitations).
    private val defaultHmacKeyBytes: ByteArray by lazy {
        MessageDigest.getInstance("SHA-256")
            .digest("SafeHer.BLE.EmergencyRelay.Auth.v1".toByteArray(Charsets.UTF_8))
    }

    private val defaultAesKeyBytes: ByteArray by lazy {
        MessageDigest.getInstance("SHA-256")
            .digest("SafeHer.BLE.StoreForward.Enc.v1".toByteArray(Charsets.UTF_8))
    }

    /**
     * Derives a stable 12-char uppercase hex token (6 bytes) from any SafeHer incident ID.
     */
    fun deriveIncidentToken(incidentId: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(incidentId.trim().toByteArray(Charsets.UTF_8))
        return digest.take(6).joinToString("") { "%02X".format(it) }
    }

    fun encodeFrame(
        frame: BleEmergencyFrame,
        hmacKey: ByteArray = defaultHmacKeyBytes
    ): ByteArray {
        val tokenBytes = hexToSixBytes(frame.incidentToken)
        val clampedHops = frame.hopCount.coerceIn(0, MAX_HOPS)
        val ttlUnits = ((frame.ttlMinutes.coerceIn(5, 1275) + 4) / 5).coerceIn(1, 255)
        val headerByte = ((PROTOCOL_VERSION and 0x0F) shl 4) or
            (if (frame.isDuress) 0x08 else 0x00) or
            (clampedHops and 0x07)

        val buf = ByteBuffer.allocate(FRAME_BYTES)
        buf.put(MAGIC_0)
        buf.put(MAGIC_1)
        buf.put(headerByte.toByte())
        buf.put(tokenBytes)
        buf.putInt(frame.createdAtEpochSec.toInt())
        buf.put(ttlUnits.toByte())

        val body = ByteArray(14)
        buf.rewind()
        buf.get(body)

        val macTag = computeTruncatedHmac(body, hmacKey)
        buf.position(14)
        buf.put(macTag)
        return buf.array()
    }

    fun decodeAndVerifyFrame(
        rawBytes: ByteArray,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        hmacKey: ByteArray = defaultHmacKeyBytes
    ): BleEmergencyFrame? {
        if (rawBytes.size != FRAME_BYTES) return null
        if (rawBytes[0] != MAGIC_0 || rawBytes[1] != MAGIC_1) return null

        val body = rawBytes.copyOfRange(0, 14)
        val providedTag = rawBytes.copyOfRange(14, 18)
        val expectedTag = computeTruncatedHmac(body, hmacKey)
        if (!MessageDigest.isEqual(providedTag, expectedTag)) return null

        val header = rawBytes[2].toInt() and 0xFF
        val version = (header ushr 4) and 0x0F
        if (version != PROTOCOL_VERSION) return null

        val isDuress = (header and 0x08) != 0
        val hopCount = header and 0x07
        if (hopCount > MAX_HOPS) return null

        val tokenHex = rawBytes.copyOfRange(3, 9).joinToString("") { "%02X".format(it) }
        val createdAtSec = ByteBuffer.wrap(rawBytes, 9, 4).int.toLong() and 0xFFFFFFFFL
        val ttlUnits = rawBytes[13].toInt() and 0xFF
        if (ttlUnits <= 0) return null
        val ttlMinutes = ttlUnits * 5

        // Reject absurd future timestamps (> 10 min clock skew) or expired beacons
        if (createdAtSec > nowEpochSec + 600L) return null
        val decoded = BleEmergencyFrame(
            incidentToken = tokenHex,
            isDuress = isDuress,
            hopCount = hopCount,
            createdAtEpochSec = createdAtSec,
            ttlMinutes = ttlMinutes
        )
        if (decoded.isExpiredAt(nowEpochSec)) return null
        return decoded
    }

    /**
     * Encrypts an optional store-and-forward relay metadata envelope (incident token + coarse
     * location + accuracy, never PII) using AES-256-GCM with random 12-byte IV.
     */
    fun encryptRelayPayload(
        plaintext: ByteArray,
        aesKey: ByteArray = defaultAesKeyBytes
    ): ByteArray {
        val iv = ByteArray(GCM_IV_BYTES).also { secureRandom.nextBytes(it) }
        val cipher = Cipher.getInstance(AES_TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
        val ciphertext = cipher.doFinal(plaintext)
        return ByteArray(iv.size + ciphertext.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(ciphertext, 0, this, iv.size, ciphertext.size)
        }
    }

    fun decryptRelayPayload(
        encrypted: ByteArray,
        aesKey: ByteArray = defaultAesKeyBytes
    ): ByteArray? {
        if (encrypted.size <= GCM_IV_BYTES + 16) return null
        return try {
            val iv = encrypted.copyOfRange(0, GCM_IV_BYTES)
            val ciphertext = encrypted.copyOfRange(GCM_IV_BYTES, encrypted.size)
            val cipher = Cipher.getInstance(AES_TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(aesKey, "AES"), GCMParameterSpec(GCM_TAG_BITS, iv))
            cipher.doFinal(ciphertext)
        } catch (_: Exception) {
            null
        }
    }

    private fun computeTruncatedHmac(body: ByteArray, hmacKey: ByteArray): ByteArray {
        val mac = Mac.getInstance(HMAC_ALGORITHM)
        mac.init(SecretKeySpec(hmacKey, HMAC_ALGORITHM))
        return mac.doFinal(body).copyOfRange(0, 4)
    }

    private fun hexToSixBytes(hex: String): ByteArray {
        val clean = hex.trim().uppercase().filter { it in '0'..'9' || it in 'A'..'F' }
        val padded = clean.padEnd(12, '0').take(12)
        return ByteArray(6) { idx ->
            padded.substring(idx * 2, idx * 2 + 2).toInt(16).toByte()
        }
    }
}
