package com.example.core

import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.Locale

enum class AllowedMediaKind(val maxSizeBytes: Int) {
    PHOTO(10 * 1024 * 1024), // 10 MB cap for photos/avatars
    VIDEO(25 * 1024 * 1024), // 25 MB cap for video evidence clips
    AUDIO(15 * 1024 * 1024)  // 15 MB cap for encrypted voice evidence
}

sealed interface MediaValidationResult {
    data class Accepted(
        val bytes: ByteArray,
        val detectedMimeType: String
    ) : MediaValidationResult

    data class Rejected(val reason: String) : MediaValidationResult
}

/**
 * Validates user-selected media uploads by inspecting actual binary magic bytes and enforcing
 * strict size caps rather than trusting file names, extensions, or client MIME hints.
 *
 * Also blocks executable, archive, or HTML/script payloads masquerading as images/videos.
 */
object MediaUploadValidator {

    private val SAFE_FILENAME_REGEX = Regex("^[a-zA-Z0-9._-]{1,120}$")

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
        if (looksLikeExecutableOrMarkup(bytes)) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "executable_or_script_blocked")
            return MediaValidationResult.Rejected("Unsupported or unsafe file content rejected.")
        }

        val detectedMime = detectMagicMimeType(bytes)
            ?: run {
                SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "unknown_magic_bytes")
                return MediaValidationResult.Rejected("File content does not match a valid ${expectedKind.name.lowercase(Locale.ROOT)} format.")
            }

        val allowed = when (expectedKind) {
            AllowedMediaKind.PHOTO -> detectedMime in setOf("image/jpeg", "image/png", "image/webp", "image/gif", "image/heic")
            AllowedMediaKind.VIDEO -> detectedMime in setOf("video/mp4", "video/webm", "video/3gpp")
            AllowedMediaKind.AUDIO -> detectedMime in setOf("audio/mp4", "audio/mpeg", "audio/ogg", "audio/wav", "video/mp4")
        }

        if (!allowed) {
            SecurityInputValidator.recordRejectedSubmission("media_upload", expectedKind.name, "mime_mismatch_$detectedMime")
            return MediaValidationResult.Rejected("File format ($detectedMime) is not allowed for ${expectedKind.name.lowercase(Locale.ROOT)} upload.")
        }

        return MediaValidationResult.Accepted(bytes = bytes, detectedMimeType = detectedMime)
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
