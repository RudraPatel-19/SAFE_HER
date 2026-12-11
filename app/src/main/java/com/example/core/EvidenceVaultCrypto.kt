package com.example.core

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Log
import androidx.core.content.FileProvider
import androidx.core.content.edit
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

private const val VAULT_TAG = "EvidenceVaultCrypto"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val VAULT_KEY_ALIAS = "safeher_evidence_vault_aes256_v2"
private const val LEGACY_PREFS_NAME = "safeher_vault_key_store"
private const val PBKDF2_ALGORITHM = "PBKDF2WithHmacSHA256"
private const val PBKDF2_ITERATIONS = 120_000
private const val PASSPHRASE_SALT_BYTES = 16
private const val GCM_IV_BYTES = 12
private const val GCM_TAG_BITS = 128

data class VaultEncryptResult(
    val file: File,
    val checksumSha256: String,
    val fileSizeBytes: Long,
    val encryptionMode: String,
    val encryptedBytes: ByteArray
)

sealed class VaultIntegrityResult {
    data class Verified(val decryptedByteCount: Int, val encryptionMode: String) : VaultIntegrityResult()
    data class PassphraseRequired(val message: String) : VaultIntegrityResult()
    data class Failed(val reason: String) : VaultIntegrityResult()
}

object EvidenceVaultCrypto {

    private val PASSPHRASE_MAGIC = byteArrayOf('S'.code.toByte(), 'H'.code.toByte(), 'P'.code.toByte(), '1'.code.toByte())
    private val secureRandom = SecureRandom()

    /**
     * Loads or generates a hardware-backed AES-256-GCM key inside Android Keystore.
     * Also clears any legacy plaintext SharedPreferences key from earlier versions.
     */
    private fun getOrCreateVaultKey(context: Context): SecretKey {
        // Purge any legacy plaintext key store if present
        runCatching {
            val legacy = context.getSharedPreferences(LEGACY_PREFS_NAME, Context.MODE_PRIVATE)
            if (legacy.contains("aes_key_v1")) {
                legacy.edit { clear() }
            }
        }

        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(VAULT_KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            VAULT_KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGen.init(spec)
        return keyGen.generateKey()
    }

    fun vaultDirectory(context: Context): File {
        val dir = File(context.filesDir, "evidence_vault")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    fun cameraCaptureDirectory(context: Context): File {
        val dir = File(context.cacheDir, "camera_captures")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    /**
     * Creates a confined temporary camera capture file inside cacheDir/camera_captures/
     * and returns both the file and its FileProvider URI. Callers must encrypt and delete
     * the temporary file immediately after capture.
     */
    fun createTemporaryCameraCaptureUri(context: Context): Pair<File, Uri> {
        val dir = cameraCaptureDirectory(context)
        // Purge any orphaned temporary captures older than 30 minutes
        val cutoff = System.currentTimeMillis() - 30 * 60 * 1000L
        dir.listFiles()?.forEach { old ->
            if (old.isFile && old.lastModified() < cutoff) {
                runCatching { old.delete() }
            }
        }
        val tempFile = File(dir, "capture_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        return tempFile to uri
    }

    /**
     * Resolves [fileName] strictly inside [baseDir] using canonical path verification
     * to prevent directory traversal (`../`) escapes.
     */
    fun resolveConfinedFile(baseDir: File, fileName: String): File {
        val safeName = MediaUploadValidator.sanitizeVaultFileName(fileName)
        val canonicalBase = baseDir.canonicalFile
        val target = File(canonicalBase, safeName).canonicalFile
        val expectedPrefix = canonicalBase.path + File.separator
        require(target.path.startsWith(expectedPrefix)) {
            "Path traversal attempt blocked."
        }
        return target
    }

    internal fun encryptWithKey(key: SecretKey, plainBytes: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key)
        val iv = cipher.iv
        val encrypted = cipher.doFinal(plainBytes)
        return ByteArray(iv.size + encrypted.size).apply {
            System.arraycopy(iv, 0, this, 0, iv.size)
            System.arraycopy(encrypted, 0, this, iv.size, encrypted.size)
        }
    }

    internal fun decryptWithKey(key: SecretKey, payload: ByteArray): ByteArray {
        require(payload.size > GCM_IV_BYTES) { "Corrupted encrypted evidence payload." }
        val iv = payload.copyOfRange(0, GCM_IV_BYTES)
        val ciphertext = payload.copyOfRange(GCM_IV_BYTES, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    fun isPassphraseEncryptedPayload(payload: ByteArray): Boolean {
        if (payload.size <= PASSPHRASE_MAGIC.size + PASSPHRASE_SALT_BYTES + GCM_IV_BYTES) return false
        return payload[0] == PASSPHRASE_MAGIC[0] &&
            payload[1] == PASSPHRASE_MAGIC[1] &&
            payload[2] == PASSPHRASE_MAGIC[2] &&
            payload[3] == PASSPHRASE_MAGIC[3]
    }

    private fun derivePassphraseKey(passphrase: CharArray, salt: ByteArray): SecretKey {
        val spec = PBEKeySpec(passphrase, salt, PBKDF2_ITERATIONS, 256)
        return try {
            val factory = SecretKeyFactory.getInstance(PBKDF2_ALGORITHM)
            val keyBytes = factory.generateSecret(spec).encoded
            try {
                SecretKeySpec(keyBytes, "AES")
            } finally {
                keyBytes.fill(0)
            }
        } finally {
            spec.clearPassword()
        }
    }

    /**
     * Encrypts [plainBytes] using PBKDF2-HMAC-SHA256 + AES-256-GCM so encrypted cloud backups
     * remain zero-knowledge to the server yet portable across devices with the user's passphrase.
     * Envelope format: [4-byte magic 'SHP1'][16-byte random salt][12-byte GCM IV][ciphertext + tag].
     */
    fun encryptWithPassphrase(passphrase: CharArray, plainBytes: ByteArray): ByteArray {
        require(passphrase.size >= 8) { "Vault recovery passphrase must be at least 8 characters." }
        val salt = ByteArray(PASSPHRASE_SALT_BYTES).also { secureRandom.nextBytes(it) }
        val key = derivePassphraseKey(passphrase, salt)
        val ivAndCipher = encryptWithKey(key, plainBytes)
        return ByteArray(PASSPHRASE_MAGIC.size + salt.size + ivAndCipher.size).apply {
            System.arraycopy(PASSPHRASE_MAGIC, 0, this, 0, PASSPHRASE_MAGIC.size)
            System.arraycopy(salt, 0, this, PASSPHRASE_MAGIC.size, salt.size)
            System.arraycopy(ivAndCipher, 0, this, PASSPHRASE_MAGIC.size + salt.size, ivAndCipher.size)
        }
    }

    fun decryptWithPassphrase(passphrase: CharArray, payload: ByteArray): ByteArray {
        require(isPassphraseEncryptedPayload(payload)) { "Not a passphrase-encrypted evidence envelope." }
        require(passphrase.isNotEmpty()) { "Vault recovery passphrase is required." }
        val saltStart = PASSPHRASE_MAGIC.size
        val ivStart = saltStart + PASSPHRASE_SALT_BYTES
        val salt = payload.copyOfRange(saltStart, ivStart)
        val ivAndCipher = payload.copyOfRange(ivStart, payload.size)
        val key = derivePassphraseKey(passphrase, salt)
        return decryptWithKey(key, ivAndCipher)
    }

    fun encryptBytesToVault(
        context: Context,
        fileName: String,
        plainBytes: ByteArray
    ): Pair<File, String> {
        val result = encryptBytesToVaultWithMode(context, fileName, plainBytes, cloudPassphrase = null)
        return result.file to result.checksumSha256
    }

    fun encryptBytesToVaultWithMode(
        context: Context,
        fileName: String,
        plainBytes: ByteArray,
        cloudPassphrase: CharArray? = null
    ): VaultEncryptResult {
        val usePassphrase = cloudPassphrase != null && cloudPassphrase.size >= 8
        val payload = if (usePassphrase) {
            encryptWithPassphrase(cloudPassphrase!!, plainBytes)
        } else {
            val key = getOrCreateVaultKey(context)
            encryptWithKey(key, plainBytes)
        }
        val mode = if (usePassphrase) {
            EvidenceEncryptionMode.PASSPHRASE_AES256_GCM
        } else {
            EvidenceEncryptionMode.DEVICE_KEYSTORE_AES256_GCM
        }
        val outFile = resolveConfinedFile(vaultDirectory(context), fileName)
        outFile.writeBytes(payload)
        val checksum = sha256Hex(plainBytes)
        return VaultEncryptResult(
            file = outFile,
            checksumSha256 = checksum,
            fileSizeBytes = payload.size.toLong(),
            encryptionMode = mode,
            encryptedBytes = payload
        )
    }

    fun decryptVaultFile(context: Context, encryptedFile: File): ByteArray {
        val confined = resolveConfinedFile(vaultDirectory(context), encryptedFile.name)
        val raw = confined.readBytes()
        val key = getOrCreateVaultKey(context)
        return decryptWithKey(key, raw)
    }

    fun decryptVaultFileSmart(
        context: Context,
        encryptedFile: File,
        passphrase: CharArray? = null
    ): ByteArray {
        val confined = resolveConfinedFile(vaultDirectory(context), encryptedFile.name)
        val raw = confined.readBytes()
        return if (isPassphraseEncryptedPayload(raw)) {
            require(passphrase != null && passphrase.isNotEmpty()) {
                "Vault recovery passphrase required to decrypt this portable backup."
            }
            decryptWithPassphrase(passphrase, raw)
        } else {
            val key = getOrCreateVaultKey(context)
            decryptWithKey(key, raw)
        }
    }

    fun writeCiphertextToVault(
        context: Context,
        fileName: String,
        encryptedBytes: ByteArray
    ): File {
        require(encryptedBytes.size > GCM_IV_BYTES) { "Encrypted evidence blob is incomplete or empty." }
        val target = resolveConfinedFile(vaultDirectory(context), fileName)
        target.writeBytes(encryptedBytes)
        return target
    }

    fun verifyVaultFileIntegrity(
        context: Context,
        encryptedFile: File,
        expectedChecksum: String,
        passphrase: CharArray? = null
    ): VaultIntegrityResult {
        return try {
            val confined = resolveConfinedFile(vaultDirectory(context), encryptedFile.name)
            if (!confined.exists()) {
                return VaultIntegrityResult.Failed("Encrypted file is not present on this device.")
            }
            val raw = confined.readBytes()
            val isPassphraseMode = isPassphraseEncryptedPayload(raw)
            if (isPassphraseMode && (passphrase == null || passphrase.isEmpty())) {
                return VaultIntegrityResult.PassphraseRequired(
                    "Enter your Vault Recovery Passphrase to verify and decrypt this portable backup."
                )
            }
            val plain = if (isPassphraseMode) {
                decryptWithPassphrase(passphrase!!, raw)
            } else {
                decryptWithKey(getOrCreateVaultKey(context), raw)
            }
            val actualChecksum = sha256Hex(plain)
            val matches = MessageDigest.isEqual(
                actualChecksum.toByteArray(Charsets.UTF_8),
                expectedChecksum.trim().lowercase().toByteArray(Charsets.UTF_8)
            )
            if (matches) {
                VaultIntegrityResult.Verified(
                    decryptedByteCount = plain.size,
                    encryptionMode = if (isPassphraseMode) {
                        EvidenceEncryptionMode.PASSPHRASE_AES256_GCM
                    } else {
                        EvidenceEncryptionMode.DEVICE_KEYSTORE_AES256_GCM
                    }
                )
            } else {
                VaultIntegrityResult.Failed("SHA-256 digest mismatch — file integrity check failed.")
            }
        } catch (e: Exception) {
            VaultIntegrityResult.Failed(
                if (e.javaClass.simpleName.contains("AEADBadTag", ignoreCase = true)) {
                    "Authentication tag failed — wrong passphrase, different device keystore, or tampered file."
                } else {
                    e.localizedMessage ?: "Unable to verify encrypted evidence file."
                }
            )
        }
    }

    fun encryptExistingFileInPlace(
        context: Context,
        rawFile: File,
        targetFileName: String,
        cloudPassphrase: CharArray? = null
    ): Pair<File, String> {
        val bytes = if (rawFile.exists()) rawFile.readBytes() else ByteArray(0)
        val result = encryptBytesToVaultWithMode(context, targetFileName, bytes, cloudPassphrase)
        if (rawFile.exists() && rawFile.canonicalPath != result.file.canonicalPath) {
            rawFile.delete()
        }
        return result.file to result.checksumSha256
    }

    fun encryptExistingFileInPlaceWithMode(
        context: Context,
        rawFile: File,
        targetFileName: String,
        cloudPassphrase: CharArray? = null
    ): VaultEncryptResult {
        val bytes = if (rawFile.exists()) rawFile.readBytes() else ByteArray(0)
        val result = encryptBytesToVaultWithMode(context, targetFileName, bytes, cloudPassphrase)
        if (rawFile.exists() && rawFile.canonicalPath != result.file.canonicalPath) {
            rawFile.delete()
        }
        return result
    }

    fun createAuthorizedShareIntent(context: Context, encryptedFile: File, title: String): Intent? {
        return try {
            val vaultDir = vaultDirectory(context).canonicalFile
            val canonicalTarget = encryptedFile.canonicalFile
            if (!canonicalTarget.path.startsWith(vaultDir.path + File.separator)) {
                SecurityInputValidator.recordRejectedSubmission("vault_export", "filePath", "outside_vault_directory")
                return null
            }
            val uri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                canonicalTarget
            )
            Intent(Intent.ACTION_SEND).apply {
                // Always serve as non-executable binary octet-stream
                type = "application/octet-stream"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "SafeHer Encrypted Evidence: ${SecurityInputValidator.stripHtmlTags(title)}")
                putExtra(
                    Intent.EXTRA_TEXT,
                    "Authorized SafeHer Evidence Vault export (${SecurityInputValidator.stripHtmlTags(title)}). Encrypted with AES-256-GCM."
                )
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (e: Exception) {
            Log.e(VAULT_TAG, "Failed to build authorized share intent", e)
            null
        }
    }

    fun sha256Hex(data: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(data)
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }
}
