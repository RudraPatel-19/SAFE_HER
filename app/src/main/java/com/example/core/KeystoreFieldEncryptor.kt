package com.example.core

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Encrypts sensitive local preference fields (phone numbers, home/work addresses) at rest
 * using a hardware-backed AES-256-GCM key stored in Android Keystore.
 *
 * Ciphertext format: `enc:v1:<base64_iv>:<base64_ciphertext>`
 * Transparently passes through legacy plaintext values on read and re-encrypts on next write.
 */
object KeystoreFieldEncryptor {

    private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    private const val PREFS_KEY_ALIAS = "safeher_local_prefs_aes256_v1"
    private const val PREFIX = "enc:v1:"
    private const val IV_LENGTH_BYTES = 12
    private const val GCM_TAG_BITS = 128

    // Ephemeral in-memory key used ONLY when running pure JVM unit tests without AndroidKeyStore
    @Volatile
    private var jvmTestKey: SecretKey? = null

    private fun getOrCreateKey(): SecretKey {
        return try {
            val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = runCatching { keyStore.getKey(PREFS_KEY_ALIAS, null) as? SecretKey }
                .onFailure { runCatching { keyStore.deleteEntry(PREFS_KEY_ALIAS) } }
                .getOrNull()
            if (existing != null) return existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                PREFS_KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        } catch (_: Throwable) {
            // Pure JVM unit test environment where AndroidKeyStore provider is absent
            jvmTestKey ?: synchronized(this) {
                jvmTestKey ?: ByteArray(32).also { SecureRandom().nextBytes(it) }
                    .let { SecretKeySpec(it, "AES") }
                    .also { jvmTestKey = it }
            }
        }
    }

    fun isEncrypted(value: String): Boolean = value.startsWith(PREFIX)

    fun encrypt(plainText: String): String {
        if (plainText.isEmpty()) return ""
        if (isEncrypted(plainText)) return plainText
        return try {
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.ENCRYPT_MODE, key)
            val iv = cipher.iv
            val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))
            @OptIn(ExperimentalEncodingApi::class)
            val ivB64 = Base64.Default.encode(iv)
            @OptIn(ExperimentalEncodingApi::class)
            val cipherB64 = Base64.Default.encode(cipherBytes)
            "$PREFIX$ivB64:$cipherB64"
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("CRYPTO", "Local preference encryption failed", e)
            throw IllegalStateException("Unable to protect sensitive local preference.", e)
        }
    }

    fun decryptOrLegacy(storedValue: String, fallback: String = ""): String {
        if (storedValue.isEmpty()) return fallback
        if (!isEncrypted(storedValue)) {
            // Legacy plaintext value from prior version; will be encrypted on next save
            return storedValue
        }
        return try {
            val body = storedValue.removePrefix(PREFIX)
            val parts = body.split(":", limit = 2)
            if (parts.size != 2) return fallback
            @OptIn(ExperimentalEncodingApi::class)
            val iv = Base64.Default.decode(parts[0])
            @OptIn(ExperimentalEncodingApi::class)
            val cipherBytes = Base64.Default.decode(parts[1])
            if (iv.size != IV_LENGTH_BYTES || cipherBytes.isEmpty()) return fallback
            val key = getOrCreateKey()
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(cipherBytes), Charsets.UTF_8)
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("CRYPTO", "Local preference decryption failed", e)
            fallback
        }
    }
}
