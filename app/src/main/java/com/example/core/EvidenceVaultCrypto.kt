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
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

private const val VAULT_TAG = "EvidenceVaultCrypto"
private const val ANDROID_KEYSTORE = "AndroidKeyStore"
private const val VAULT_KEY_ALIAS = "safeher_evidence_vault_aes256_v2"
private const val LEGACY_PREFS_NAME = "safeher_vault_key_store"

object EvidenceVaultCrypto {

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
        require(payload.size > 12) { "Corrupted encrypted evidence payload." }
        val iv = payload.copyOfRange(0, 12)
        val ciphertext = payload.copyOfRange(12, payload.size)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }

    fun encryptBytesToVault(
        context: Context,
        fileName: String,
        plainBytes: ByteArray
    ): Pair<File, String> {
        val key = getOrCreateVaultKey(context)
        val payload = encryptWithKey(key, plainBytes)

        val outFile = resolveConfinedFile(vaultDirectory(context), fileName)
        outFile.writeBytes(payload)
        val checksum = sha256Hex(plainBytes)
        return outFile to checksum
    }

    fun decryptVaultFile(context: Context, encryptedFile: File): ByteArray {
        val confined = resolveConfinedFile(vaultDirectory(context), encryptedFile.name)
        val raw = confined.readBytes()
        val key = getOrCreateVaultKey(context)
        return decryptWithKey(key, raw)
    }

    fun encryptExistingFileInPlace(context: Context, rawFile: File, targetFileName: String): Pair<File, String> {
        val bytes = if (rawFile.exists()) rawFile.readBytes() else ByteArray(0)
        val result = encryptBytesToVault(context, targetFileName, bytes)
        if (rawFile.exists() && rawFile.canonicalPath != result.first.canonicalPath) {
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
