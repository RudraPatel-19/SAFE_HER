package com.example.core

import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.Locale

enum class AllowedMediaKind(val maxSizeBytes: Int) {
    PHOTO(10 * 1024 * 1024),      // 10 MB cap for photos/avatars
    VIDEO(100 * 1024 * 1024),     // 100 MB cap for resumable video evidence clips
    AUDIO(25 * 1024 * 1024),      // 25 MB cap for voice evidence recordings
    ATTACHMENT(25 * 1024 * 1024)  // 25 MB cap for approved attachments (images/audio/video/PDF)
}

sealed interface MediaValidationResult {
    data class Accepted(
        val bytes: ByteArray,
        val detectedMimeType: String
    ) : MediaValidationResult

    data class Rejected(val reason: String) : MediaValidationResult
}

sealed interface StreamingMediaValidationResult {
    data class Accepted(
        val file: File,
        val sizeBytes: Long,
        val detectedMimeType: String,
        val fileExtension: String,
        val sha256Hex: String,
        val isTemporaryFile: Boolean
    ) : StreamingMediaValidationResult

    data class Rejected(val reason: String) : StreamingMediaValidationResult
}

/**
 * Validates user-selected media uploads by inspecting actual binary magic bytes and enforcing
 * strict size caps rather than trusting file names, extensions, or client MIME hints.
 *
 * Supports both in-memory validation for small assets and streaming validation to disk for large
 * video/audio/evidence files so memory usage remains constant.
 */
object MediaUploadValidator {

    private val SAFE_FILENAME_REGEX = Regex("^[a-zA-Z0-9._-]{1,120}$")
    private const val HEADER_INSPECT_BYTES = 512
    private const val STREAM_BUFFER_BYTES = 64 * 1024

    fun readAndValidateStream(
        inputStream: InputStream,
        expectedKind: AllowedMediaKind
    ): MediaValidationResult {
        val maxBytes = expectedKind.maxSizeBytes
        val out = ByteArrayOutputStream()
        val buffer = ByteArray(8192)
        var total = 0
        while (true) {
            val read = inputStream.read(buffer)
            if (read <= 0) break
            total += read
            if (total > maxBytes) {
                SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "size_cap_exceeded")
                return MediaValidationResult.Rejected(
                    "File exceeds maximum allowed size (${maxBytes / (1024 * 1024)} MB)."
                )
            }
            out.write(buffer, 0, read)
        }
        return validateBytes(out.toByteArray(), expectedKind)
    }

    fun validateBytes(
        bytes: ByteArray,
        expectedKind: AllowedMediaKind
    ): MediaValidationResult {
        if (bytes.isEmpty()) {
            return MediaValidationResult.Rejected("Selected file is empty.")
        }
        if (bytes.size > expectedKind.maxSizeBytes) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "size_cap_exceeded")
            return MediaValidationResult.Rejected(
                "File exceeds maximum allowed size (${expectedKind.maxSizeBytes / (1024 * 1024)} MB)."
            )
        }
        val detectedMime = validateHeaderBytes(bytes, expectedKind)
            .getOrElse { err ->
                return MediaValidationResult.Rejected(err.message ?: "Invalid media format.")
            }
        return MediaValidationResult.Accepted(bytes = bytes, detectedMimeType = detectedMime)
    }

    /**
     * Streaming validator that inspects header magic bytes FIRST before spooling to [cacheDir]
     * in 64 KB chunks while calculating SHA-256 and enforcing [maxBytesOverride].
     * Never buffers entire videos or large audio files in RAM.
     */
    fun spoolAndValidateStream(
        inputStream: InputStream,
        expectedKind: AllowedMediaKind,
        cacheDir: File,
        prefix: String = "safeher_upload_",
        maxBytesOverride: Int = expectedKind.maxSizeBytes
    ): StreamingMediaValidationResult {
        val headerBuf = ByteArray(HEADER_INSPECT_BYTES)
        var headerRead = 0
        while (headerRead < HEADER_INSPECT_BYTES) {
            val n = inputStream.read(headerBuf, headerRead, HEADER_INSPECT_BYTES - headerRead)
            if (n <= 0) break
            headerRead += n
        }
        if (headerRead <= 0) {
            return StreamingMediaValidationResult.Rejected("Selected file is empty.")
        }
        val headerSlice = if (headerRead == headerBuf.size) headerBuf else headerBuf.copyOf(headerRead)
        val detectedMime = validateHeaderBytes(headerSlice, expectedKind)
            .getOrElse { err ->
                return StreamingMediaValidationResult.Rejected(err.message ?: "Invalid media format.")
            }

        if (headerRead > maxBytesOverride) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "size_cap_exceeded")
            return StreamingMediaValidationResult.Rejected(
                "File exceeds maximum allowed size (${maxBytesOverride / (1024 * 1024)} MB)."
            )
        }

        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val ext = normalizeExtensionForMime(detectedMime, expectedKind)
        val tempFile = File.createTempFile(prefix, ".$ext", cacheDir)
        val digest = MessageDigest.getInstance("SHA-256")
        var totalBytes = 0L

        return try {
            FileOutputStream(tempFile).use { fos ->
                fos.write(headerSlice)
                digest.update(headerSlice)
                totalBytes = headerSlice.size.toLong()

                val buffer = ByteArray(STREAM_BUFFER_BYTES)
                while (true) {
                    val read = inputStream.read(buffer)
                    if (read <= 0) break
                    totalBytes += read
                    if (totalBytes > maxBytesOverride.toLong()) {
                        SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "size_cap_exceeded")
                        fos.close()
                        tempFile.delete()
                        return StreamingMediaValidationResult.Rejected(
                            "File exceeds maximum allowed size (${maxBytesOverride / (1024 * 1024)} MB)."
                        )
                    }
                    fos.write(buffer, 0, read)
                    digest.update(buffer, 0, read)
                }
                fos.flush()
            }
            val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
            StreamingMediaValidationResult.Accepted(
                file = tempFile,
                sizeBytes = totalBytes,
                detectedMimeType = detectedMime,
                fileExtension = ext,
                sha256Hex = shaHex,
                isTemporaryFile = true
            )
        } catch (err: Exception) {
            tempFile.delete()
            StreamingMediaValidationResult.Rejected("Unable to process selected file: ${err.message ?: "I/O error"}")
        }
    }

    /**
     * Validates an existing local [File] by streaming header bytes and computing SHA-256 without
     * loading the entire file into memory.
     */
    fun validateLocalFile(
        file: File,
        expectedKind: AllowedMediaKind,
        maxBytesOverride: Int = expectedKind.maxSizeBytes
    ): StreamingMediaValidationResult {
        if (!file.exists() || !file.isFile) {
            return StreamingMediaValidationResult.Rejected("Selected file does not exist.")
        }
        val length = file.length()
        if (length <= 0L) {
            return StreamingMediaValidationResult.Rejected("Selected file is empty.")
        }
        if (length > maxBytesOverride.toLong()) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "size_cap_exceeded")
            return StreamingMediaValidationResult.Rejected(
                "File exceeds maximum allowed size (${maxBytesOverride / (1024 * 1024)} MB)."
            )
        }
        return try {
            FileInputStream(file).use { fis ->
                val headerBuf = ByteArray(HEADER_INSPECT_BYTES)
                var headerRead = 0
                while (headerRead < HEADER_INSPECT_BYTES) {
                    val n = fis.read(headerBuf, headerRead, HEADER_INSPECT_BYTES - headerRead)
                    if (n <= 0) break
                    headerRead += n
                }
                val headerSlice = if (headerRead == headerBuf.size) headerBuf else headerBuf.copyOf(headerRead)
                val detectedMime = validateHeaderBytes(headerSlice, expectedKind)
                    .getOrElse { err ->
                        return StreamingMediaValidationResult.Rejected(err.message ?: "Invalid media format.")
                    }
                val digest = MessageDigest.getInstance("SHA-256")
                digest.update(headerSlice)
                val buffer = ByteArray(STREAM_BUFFER_BYTES)
                while (true) {
                    val read = fis.read(buffer)
                    if (read <= 0) break
                    digest.update(buffer, 0, read)
                }
                val shaHex = digest.digest().joinToString("") { "%02x".format(it) }
                StreamingMediaValidationResult.Accepted(
                    file = file,
                    sizeBytes = length,
                    detectedMimeType = detectedMime,
                    fileExtension = normalizeExtensionForMime(detectedMime, expectedKind),
                    sha256Hex = shaHex,
                    isTemporaryFile = false
                )
            }
        } catch (err: Exception) {
            StreamingMediaValidationResult.Rejected("Unable to validate local file: ${err.message ?: "I/O error"}")
        }
    }

    fun validateHeaderBytes(
        headerBytes: ByteArray,
        expectedKind: AllowedMediaKind
    ): Result<String> {
        if (headerBytes.isEmpty()) {
            return Result.failure(IllegalArgumentException("Selected file is empty."))
        }
        if (looksLikeExecutableOrMarkup(headerBytes)) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "executable_or_script_blocked")
            return Result.failure(IllegalArgumentException("Unsupported or unsafe file content rejected."))
        }
        val detectedMime = detectMagicMimeType(headerBytes)
            ?: run {
                SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "unknown_magic_bytes")
                return Result.failure(
                    IllegalArgumentException(
                        "File content does not match a valid ${expectedKind.name.lowercase(Locale.ROOT)} format."
                    )
                )
            }
        if (!isMimeAllowedForKind(detectedMime, expectedKind)) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "mime_mismatch_$detectedMime")
            return Result.failure(
                IllegalArgumentException(
                    "File format ($detectedMime) is not allowed for ${expectedKind.name.lowercase(Locale.ROOT)} upload."
                )
            )
        }
        return Result.success(detectedMime)
    }

    fun isMimeAllowedForKind(mimeType: String, kind: AllowedMediaKind): Boolean {
        val clean = mimeType.trim().lowercase(Locale.ROOT)
        return when (kind) {
            AllowedMediaKind.PHOTO -> clean in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/heic")
            AllowedMediaKind.VIDEO -> clean in setOf("video/mp4", "video/webm", "video/3gpp")
            AllowedMediaKind.AUDIO -> clean in setOf("audio/mp4", "audio/aac", "audio/mpeg", "audio/ogg", "audio/wav", "video/mp4")
            AllowedMediaKind.ATTACHMENT -> clean in setOf(
                "image/jpeg", "image/png", "image/webp", "image/heic",
                "video/mp4", "video/webm", "video/3gpp",
                "audio/mp4", "audio/aac", "audio/mpeg", "audio/ogg", "audio/wav",
                "application/pdf"
            )
        }
    }

    fun normalizeExtensionForMime(mimeType: String, fallbackKind: AllowedMediaKind): String {
        val clean = mimeType.trim().lowercase(Locale.ROOT)
        return when (clean) {
            "image/jpeg" -> "jpg"
            "image/png" -> "png"
            "image/webp" -> "webp"
            "image/gif" -> "gif"
            "image/heic" -> "heic"
            "video/mp4" -> "mp4"
            "video/webm" -> "webm"
            "video/3gpp" -> "3gp"
            "audio/mp4" -> "m4a"
            "audio/aac" -> "aac"
            "audio/wav" -> "wav"
            "audio/mpeg" -> "mp3"
            "audio/ogg" -> "ogg"
            "application/pdf" -> "pdf"
            else -> when (fallbackKind) {
                AllowedMediaKind.PHOTO -> "jpg"
                AllowedMediaKind.VIDEO -> "mp4"
                AllowedMediaKind.AUDIO -> "m4a"
                AllowedMediaKind.ATTACHMENT -> "bin"
            }
        }
    }

    fun sanitizeVaultFileName(rawName: String): String {
        val trimmed = rawName.trim()
        require(
            !trimmed.contains('/') &&
                !trimmed.contains('\\') &&
                !trimmed.contains("..") &&
                !trimmed.contains('\u0000') &&
                SAFE_FILENAME_REGEX.matches(trimmed)
        ) {
            "Unsafe vault filename rejected."
        }
        return trimmed
    }

    fun detectMagicMimeType(bytes: ByteArray): String? {
        if (bytes.size < 4) return null
        val b0 = bytes[0].toInt() and 0xFF
        val b1 = bytes[1].toInt() and 0xFF
        val b2 = bytes[2].toInt() and 0xFF
        val b3 = bytes[3].toInt() and 0xFF

        // JPEG: FF D8 FF
        if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return "image/jpeg"
        // PNG: 89 50 4E 47
        if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return "image/png"
        // GIF: GIF8
        if (b0 == 0x47 && b1 == 0x49 && b2 == 0x46 && b3 == 0x38) return "image/gif"
        // PDF: %PDF-
        if (bytes.size >= 5 && b0 == 0x25 && b1 == 0x50 && b2 == 0x44 && b3 == 0x46 && (bytes[4].toInt() and 0xFF) == 0x2D) {
            return "application/pdf"
        }
        // RIFF container: WEBP or WAV
        if (bytes.size >= 12 && b0 == 0x52 && b1 == 0x49 && b2 == 0x46 && b3 == 0x46) {
            val tag = String(bytes, 8, 4, Charsets.US_ASCII)
            if (tag == "WEBP") return "image/webp"
            if (tag == "WAVE") return "audio/wav"
        }
        // WebM / Matroska: 1A 45 DF A3
        if (b0 == 0x1A && b1 == 0x45 && b2 == 0xDF && b3 == 0xA3) return "video/webm"
        // OGG: OggS
        if (b0 == 0x4F && b1 == 0x67 && b2 == 0x67 && b3 == 0x53) return "audio/ogg"
        // AAC ADTS: FF F1 or FF F9
        if (b0 == 0xFF && (b1 == 0xF1 || b1 == 0xF9)) {
            return "audio/aac"
        }
        // MP3: ID3 or frame sync FF FB / FF F3
        if ((b0 == 0x49 && b1 == 0x44 && b2 == 0x33) || (b0 == 0xFF && (b1 == 0xFB || b1 == 0xF3))) {
            return "audio/mpeg"
        }
        // ISO Base Media (MP4 / M4A / 3GP / HEIC): bytes 4..7 == "ftyp"
        if (bytes.size >= 12 &&
            bytes[4].toInt() == 'f'.code &&
            bytes[5].toInt() == 't'.code &&
            bytes[6].toInt() == 'y'.code &&
            bytes[7].toInt() == 'p'.code
        ) {
            val brand = String(bytes, 8, 4, Charsets.US_ASCII).lowercase(Locale.ROOT)
            return when {
                brand.startsWith("hei") || brand.startsWith("mif") -> "image/heic"
                brand.startsWith("m4a") -> "audio/mp4"
                brand.startsWith("3gp") -> "video/3gpp"
                else -> "video/mp4"
            }
        }
        return null
    }

    private fun looksLikeExecutableOrMarkup(bytes: ByteArray): Boolean {
        if (bytes.size >= 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            // ELF binary (7F 45 4C 46)
            if (b0 == 0x7F && b1 == 0x45 && b2 == 0x4C && b3 == 0x46) return true
            // Windows PE/EXE (MZ)
            if (b0 == 0x4D && b1 == 0x5A) return true
            // ZIP / APK / JAR (PK\x03\x04)
            if (b0 == 0x50 && b1 == 0x4B && b2 == 0x03 && b3 == 0x04) return true
            // DEX bytecode ("dex\n")
            if (b0 == 0x64 && b1 == 0x65 && b2 == 0x78 && b3 == 0x0A) return true
            // Shebang script (#!)
            if (b0 == 0x23 && b1 == 0x21) return true
        }
        // Check leading 256 bytes for HTML/SVG/Script polyglot headers
        val prefixLen = minOf(bytes.size, 256)
        val header = String(bytes, 0, prefixLen, Charsets.UTF_8).trimStart().lowercase(Locale.ROOT)
        if (header.startsWith("<!doctype") ||
            header.startsWith("<html") ||
            header.startsWith("<svg") ||
            header.startsWith("<?xml") ||
            header.startsWith("<?php") ||
            header.startsWith("<script") ||
            header.contains("<script")
        ) {
            return true
        }
        return false
    }
}
