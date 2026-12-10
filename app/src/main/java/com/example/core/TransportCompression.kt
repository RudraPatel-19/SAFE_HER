package com.example.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.util.Locale
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Transit compression and payload negotiation helper.
 *
 * SafeHer's managed Firebase SDKs (Cloud Firestore over gRPC/HTTP2 and Firebase AI Logic)
 * already negotiate TLS + transport compression natively. This utility ensures any direct
 * HTTP requests, JSON exports, or structured telemetry payloads:
 * 1. Negotiate `Accept-Encoding: gzip` explicitly and decode `Content-Encoding: gzip` safely.
 * 2. Compress JSON/text payloads only above a configurable threshold (default 1024 bytes).
 * 3. Strictly avoid double-compressing already-compressed MIME types or binary formats
 *    (GZIP, PNG, JPEG, WebP, ZIP, MP4/M4A, MP3, OGG, PDF).
 */
object TransportCompression {

    const val DEFAULT_MIN_THRESHOLD_BYTES: Int = 1024
    const val HEADER_ACCEPT_ENCODING: String = "Accept-Encoding"
    const val HEADER_CONTENT_ENCODING: String = "Content-Encoding"
    const val ACCEPTED_ENCODINGS: String = "gzip"

    private val COMPRESSIBLE_CONTENT_PREFIXES = listOf(
        "application/json",
        "application/problem+json",
        "application/ld+json",
        "application/xml",
        "application/javascript",
        "text/"
    )

    private val ALREADY_COMPRESSED_PREFIXES = listOf(
        "image/jpeg",
        "image/jpg",
        "image/png",
        "image/webp",
        "image/gif",
        "image/heic",
        "video/",
        "audio/mp4",
        "audio/mpeg",
        "audio/aac",
        "audio/ogg",
        "application/gzip",
        "application/x-gzip",
        "application/zip",
        "application/zstd",
        "application/pdf",
        "application/octet-stream"
    )

    data class CompressionResult(
        val bytes: ByteArray,
        val compressed: Boolean,
        val contentEncoding: String?,
        val originalSizeBytes: Int,
        val finalSizeBytes: Int
    ) {
        val savedBytes: Int get() = (originalSizeBytes - finalSizeBytes).coerceAtLeast(0)
        val compressionRatio: Double
            get() = if (originalSizeBytes <= 0) 1.0 else finalSizeBytes.toDouble() / originalSizeBytes.toDouble()
    }

    /**
     * Ensures outbound network requests exclusively use HTTPS (blocking cleartext HTTP or other schemes).
     */
    fun requireHttpsUrl(url: String): String {
        val trimmed = url.trim()
        require(trimmed.startsWith("https://", ignoreCase = true) && trimmed.length > 8) {
            "Only HTTPS URLs are permitted for network requests."
        }
        return trimmed
    }

    /**
     * Configures an [HttpURLConnection] to negotiate gzip-compressed API responses in transit
     * and enforces HTTPS transport.
     */
    fun applyAcceptEncoding(connection: HttpURLConnection) {
        val protocol = connection.url?.protocol?.lowercase(Locale.ROOT).orEmpty()
        require(protocol == "https") {
            "Cleartext HTTP connections are blocked; HTTPS is required."
        }
        connection.setRequestProperty(HEADER_ACCEPT_ENCODING, ACCEPTED_ENCODINGS)
    }

    /**
     * Wraps an [HttpURLConnection]'s response stream with [GZIPInputStream] when the server
     * responds with `Content-Encoding: gzip`, falling back cleanly to the raw stream otherwise.
     */
    fun openDecodedResponseStream(connection: HttpURLConnection): InputStream {
        val raw = if (connection.responseCode in 200..299) {
            connection.inputStream
        } else {
            connection.errorStream ?: connection.inputStream
        }
        val encoding = connection.getHeaderField(HEADER_CONTENT_ENCODING)?.lowercase(Locale.ROOT).orEmpty()
        return if (encoding.contains("gzip")) GZIPInputStream(raw) else raw
    }

    /**
     * Compresses [payload] with gzip when:
     * - [payload] size is >= [minSizeBytes]
     * - [contentType] is compressible JSON/text
     * - [payload] does not already begin with compressed magic bytes
     * - gzip actually reduces transfer size
     */
    fun compressIfBeneficial(
        payload: ByteArray,
        contentType: String = "application/json",
        minSizeBytes: Int = DEFAULT_MIN_THRESHOLD_BYTES
    ): CompressionResult {
        if (payload.size < minSizeBytes) {
            return CompressionResult(
                bytes = payload,
                compressed = false,
                contentEncoding = null,
                originalSizeBytes = payload.size,
                finalSizeBytes = payload.size
            )
        }
        if (!isCompressibleContentType(contentType) || hasCompressedMagicBytes(payload)) {
            return CompressionResult(
                bytes = payload,
                compressed = false,
                contentEncoding = null,
                originalSizeBytes = payload.size,
                finalSizeBytes = payload.size
            )
        }

        val baos = ByteArrayOutputStream(payload.size / 2)
        GZIPOutputStream(baos).use { gzip ->
            gzip.write(payload)
        }
        val gzipped = baos.toByteArray()

        return if (gzipped.size < payload.size) {
            CompressionResult(
                bytes = gzipped,
                compressed = true,
                contentEncoding = "gzip",
                originalSizeBytes = payload.size,
                finalSizeBytes = gzipped.size
            )
        } else {
            CompressionResult(
                bytes = payload,
                compressed = false,
                contentEncoding = null,
                originalSizeBytes = payload.size,
                finalSizeBytes = payload.size
            )
        }
    }

    /**
     * Transparently decompresses gzipped bytes (verified by gzip magic header) or returns raw bytes.
     */
    fun decompressIfGzipped(payload: ByteArray): ByteArray {
        if (!isGzipped(payload)) return payload
        return GZIPInputStream(ByteArrayInputStream(payload)).use { it.readBytes() }
    }

    /**
     * Decodes a UTF-8 HTTP response body when `Accept-Encoding: gzip` was explicitly requested.
     * Decompresses via GZIP only when `Content-Encoding` indicates gzip or gzip magic bytes are present,
     * leaving plain JSON/text untouched.
     */
    fun decodeResponseBody(payload: ByteArray, contentEncoding: String?): String {
        val encodingHeader = contentEncoding?.lowercase(Locale.ROOT).orEmpty()
        val decodedBytes = if (encodingHeader.contains("gzip") || isGzipped(payload)) {
            decompressIfGzipped(payload)
        } else {
            payload
        }
        return decodedBytes.toString(Charsets.UTF_8)
    }

    fun isCompressibleContentType(contentType: String?): Boolean {
        val normalized = contentType
            ?.substringBefore(';')
            ?.trim()
            ?.lowercase(Locale.ROOT)
            .orEmpty()
        if (normalized.isEmpty()) return false
        if (ALREADY_COMPRESSED_PREFIXES.any { normalized.startsWith(it) }) return false
        return COMPRESSIBLE_CONTENT_PREFIXES.any { normalized.startsWith(it) }
    }

    fun isGzipped(bytes: ByteArray): Boolean {
        return bytes.size >= 2 &&
            (bytes[0].toInt() and 0xFF) == 0x1F &&
            (bytes[1].toInt() and 0xFF) == 0x8B
    }

    fun hasCompressedMagicBytes(bytes: ByteArray): Boolean {
        if (isGzipped(bytes)) return true
        if (bytes.size >= 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            val b2 = bytes[2].toInt() and 0xFF
            val b3 = bytes[3].toInt() and 0xFF
            // PNG: 89 50 4E 47
            if (b0 == 0x89 && b1 == 0x50 && b2 == 0x4E && b3 == 0x47) return true
            // JPEG: FF D8 FF
            if (b0 == 0xFF && b1 == 0xD8 && b2 == 0xFF) return true
            // ZIP / DOCX / APK: 50 4B 03 04
            if (b0 == 0x50 && b1 == 0x4B && b2 == 0x03 && b3 == 0x04) return true
            // PDF: 25 50 44 46 (%PDF)
            if (b0 == 0x25 && b1 == 0x50 && b2 == 0x44 && b3 == 0x46) return true
            // ZSTD: 28 B5 2F FD
            if (b0 == 0x28 && b1 == 0xB5 && b2 == 0x2F && b3 == 0xFD) return true
        }
        // MP4 / M4A container: bytes 4..7 == "ftyp"
        if (bytes.size >= 8 &&
            bytes[4].toInt() == 'f'.code &&
            bytes[5].toInt() == 't'.code &&
            bytes[6].toInt() == 'y'.code &&
            bytes[7].toInt() == 'p'.code
        ) {
            return true
        }
        return false
    }
}
