package com.example.core

import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

data class CredentialVerifyOutcome(
    val valid: Boolean,
    val needsRehash: Boolean = false,
    val upgradedHash: String? = null
)

/**
 * Strong salted password / Safety PIN hasher using PBKDF2-HMAC-SHA256 (120,000 iterations),
 * 16-byte SecureRandom per-user salt, constant-time byte comparison (MessageDigest.isEqual),
 * and transparent automatic migration from legacy static-salt SHA-256 hashes on next login/unlock.
 */
object CredentialHasher {

    private const val ALGORITHM = "PBKDF2WithHmacSHA256"
    private const val PREFIX = "pbkdf2_sha256"
    const val CURRENT_ITERATIONS: Int = 120_000
    private const val SALT_BYTES: Int = 16
    private const val KEY_LENGTH_BITS: Int = 256
    private val LEGACY_HEX_REGEX = Regex("^[0-9a-f]{64}$")

    private val secureRandom = SecureRandom()

    @OptIn(ExperimentalEncodingApi::class)
    private val urlSafeNoPadEncoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT)

    @OptIn(ExperimentalEncodingApi::class)
    private val urlSafeOptionalPadDecoder = Base64.UrlSafe.withPadding(Base64.PaddingOption.ABSENT_OPTIONAL)

    @OptIn(ExperimentalEncodingApi::class)
    fun hash(secret: String, iterations: Int = CURRENT_ITERATIONS): String {
        val salt = ByteArray(SALT_BYTES).also { secureRandom.nextBytes(it) }
        val derived = deriveKey(secret, salt, iterations)
        val saltB64 = urlSafeNoPadEncoder.encode(salt)
        val hashB64 = urlSafeNoPadEncoder.encode(derived)
        return "$PREFIX$$iterations$$saltB64$$hashB64"
    }

    /**
     * Verifies [inputSecret] against [storedHash] using constant-time byte comparison.
     * Rejects blank/malformed hashes (no bypass) and produces an upgraded PBKDF2 hash
     * whenever a legacy SHA-256 hash or lower-cost PBKDF2 hash succeeds.
     */
    fun verify(inputSecret: String, storedHash: String): CredentialVerifyOutcome {
        if (inputSecret.isEmpty() || storedHash.isBlank()) {
            return CredentialVerifyOutcome(valid = false)
        }

        // Case 1: Current PBKDF2-HMAC-SHA256 format
        if (storedHash.startsWith("$PREFIX$")) {
            val parts = storedHash.split('$')
            if (parts.size != 4) return CredentialVerifyOutcome(valid = false)
            val iterations = parts[1].toIntOrNull() ?: return CredentialVerifyOutcome(valid = false)
            if (iterations < 10_000 || iterations > 2_000_000) return CredentialVerifyOutcome(valid = false)

            @OptIn(ExperimentalEncodingApi::class)
            val salt = runCatching { urlSafeOptionalPadDecoder.decode(parts[2]) }.getOrNull()
                ?: return CredentialVerifyOutcome(valid = false)
            @OptIn(ExperimentalEncodingApi::class)
            val expectedBytes = runCatching { urlSafeOptionalPadDecoder.decode(parts[3]) }.getOrNull()
                ?: return CredentialVerifyOutcome(valid = false)

            val computedBytes = deriveKey(inputSecret, salt, iterations)
            val matches = MessageDigest.isEqual(computedBytes, expectedBytes)
            if (!matches) return CredentialVerifyOutcome(valid = false)

            val needsUpgrade = iterations < CURRENT_ITERATIONS
            return CredentialVerifyOutcome(
                valid = true,
                needsRehash = needsUpgrade,
                upgradedHash = if (needsUpgrade) hash(inputSecret) else null
            )
        }

        // Case 2: Transparent migration from legacy v1 static-salt SHA-256 hex digest
        if (LEGACY_HEX_REGEX.matches(storedHash)) {
            val legacyDigest = MessageDigest.getInstance("SHA-256")
                .digest("safeher_salt_v1:$inputSecret".toByteArray(Charsets.UTF_8))
            val expectedBytes = hexToBytes(storedHash) ?: return CredentialVerifyOutcome(valid = false)
            val matches = MessageDigest.isEqual(legacyDigest, expectedBytes)
            return if (matches) {
                CredentialVerifyOutcome(
                    valid = true,
                    needsRehash = true,
                    upgradedHash = hash(inputSecret)
                )
            } else {
                CredentialVerifyOutcome(valid = false)
            }
        }

        return CredentialVerifyOutcome(valid = false)
    }

    private fun deriveKey(secret: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, KEY_LENGTH_BITS)
        return try {
            SecretKeyFactory.getInstance(ALGORITHM).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun hexToBytes(hex: String): ByteArray? {
        if (hex.length % 2 != 0) return null
        return try {
            ByteArray(hex.length / 2) { i ->
                hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
            }
        } catch (_: NumberFormatException) {
            null
        }
    }
}
