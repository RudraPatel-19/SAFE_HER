package com.example.core

import com.example.data.local.LocationBreadcrumbEntity
import java.nio.charset.StandardCharsets

/**
 * Encryption envelope mode stored with each Evidence Vault item.
 *
 * - [DEVICE_KEYSTORE_AES256_GCM]: Hardware-backed Android Keystore AES-256-GCM key (device-bound).
 * - [PASSPHRASE_AES256_GCM]: User recovery passphrase derived via PBKDF2-HMAC-SHA256 (120,000 iters,
 *   16-byte random salt) + AES-256-GCM so encrypted cloud backups can be restored on another device.
 */
object EvidenceEncryptionMode {
    const val DEVICE_KEYSTORE_AES256_GCM = "DEVICE_KEYSTORE_AES256_GCM"
    const val PASSPHRASE_AES256_GCM = "PASSPHRASE_AES256_GCM"

    fun displayLabel(mode: String): String = when (mode) {
        PASSPHRASE_AES256_GCM -> "Passphrase E2EE (Portable)"
        else -> "Device Keystore E2EE"
    }
}

data class LocationHistoryPoint(
    val latitude: Double,
    val longitude: Double,
    val accuracyMeters: Float,
    val locationLabel: String,
    val source: String,
    val timestampMs: Long
)

data class EncryptedLocationTrailSnapshot(
    val incidentId: String?,
    val capturedAtMs: Long,
    val summaryLabel: String,
    val points: List<LocationHistoryPoint>
)

/**
 * Pure-Kotlin deterministic JSON serializer/parser for emergency location history trails.
 * Stored strictly as AES-256-GCM ciphertext locally and in Firebase Storage; never uploaded in plaintext.
 */
object EvidenceLocationTrailCodec {

    private const val SCHEMA_VERSION = 1

    fun fromBreadcrumbs(
        breadcrumbs: List<LocationBreadcrumbEntity>,
        incidentId: String?,
        capturedAtMs: Long = System.currentTimeMillis(),
        fallbackLabel: String = "Emergency Location Trail"
    ): EncryptedLocationTrailSnapshot {
        val sortedPoints = breadcrumbs
            .filter {
                !it.latitude.isNaN() && !it.longitude.isNaN() &&
                    it.latitude in -90.0..90.0 && it.longitude in -180.0..180.0 &&
                    !(it.latitude == 0.0 && it.longitude == 0.0)
            }
            .sortedBy { it.timestampMs }
            .takeLast(500)
            .map { bc ->
                LocationHistoryPoint(
                    latitude = bc.latitude,
                    longitude = bc.longitude,
                    accuracyMeters = bc.accuracyMeters.coerceIn(0f, 10_000f),
                    locationLabel = SecurityInputValidator.stripHtmlTags(bc.locationLabel)
                        .ifBlank { "Recorded Coordinate" }
                        .take(160),
                    source = bc.source.filter { it.isLetterOrDigit() || it == '_' }.ifBlank { "GPS" }.take(24),
                    timestampMs = bc.timestampMs
                )
            }
        val latestLabel = sortedPoints.lastOrNull()?.locationLabel?.ifBlank { null } ?: fallbackLabel
        return EncryptedLocationTrailSnapshot(
            incidentId = incidentId?.take(128)?.ifBlank { null },
            capturedAtMs = capturedAtMs,
            summaryLabel = latestLabel,
            points = sortedPoints
        )
    }

    fun encodeToUtf8Bytes(snapshot: EncryptedLocationTrailSnapshot): ByteArray {
        val sb = StringBuilder(256 + snapshot.points.size * 128)
        sb.append('{')
        sb.append("\"schemaVersion\":").append(SCHEMA_VERSION).append(',')
        sb.append("\"incidentId\":")
        if (snapshot.incidentId.isNullOrBlank()) {
            sb.append("null")
        } else {
            sb.append('"').append(escapeJson(snapshot.incidentId)).append('"')
        }
        sb.append(',')
        sb.append("\"capturedAtMs\":").append(snapshot.capturedAtMs).append(',')
        sb.append("\"summaryLabel\":\"").append(escapeJson(snapshot.summaryLabel)).append("\",")
        sb.append("\"pointCount\":").append(snapshot.points.size).append(',')
        sb.append("\"points\":[")
        snapshot.points.forEachIndexed { index, pt ->
            if (index > 0) sb.append(',')
            sb.append('{')
            sb.append("\"lat\":").append(pt.latitude).append(',')
            sb.append("\"lng\":").append(pt.longitude).append(',')
            sb.append("\"acc\":").append(pt.accuracyMeters).append(',')
            sb.append("\"label\":\"").append(escapeJson(pt.locationLabel)).append("\",")
            sb.append("\"src\":\"").append(escapeJson(pt.source)).append("\",")
            sb.append("\"ts\":").append(pt.timestampMs)
            sb.append('}')
        }
        sb.append("]}")
        return sb.toString().toByteArray(StandardCharsets.UTF_8)
    }

    fun decodeFromUtf8Bytes(bytes: ByteArray): EncryptedLocationTrailSnapshot? {
        if (bytes.isEmpty() || bytes.size > 4 * 1024 * 1024) return null
        val json = runCatching { String(bytes, StandardCharsets.UTF_8) }.getOrNull() ?: return null
        return runCatching {
            val incidentId = extractNullableStringField(json, "incidentId")
            val capturedAtMs = extractLongField(json, "capturedAtMs") ?: 0L
            val summaryLabel = extractNullableStringField(json, "summaryLabel") ?: "Location Trail"
            val pointsStart = json.indexOf("\"points\":[")
            if (pointsStart < 0) return@runCatching null
            val arrayStart = json.indexOf('[', pointsStart)
            val arrayEnd = json.lastIndexOf(']')
            if (arrayStart < 0 || arrayEnd <= arrayStart) return@runCatching null
            val arrayBody = json.substring(arrayStart + 1, arrayEnd)
            val points = parsePointObjects(arrayBody)
            EncryptedLocationTrailSnapshot(
                incidentId = incidentId,
                capturedAtMs = capturedAtMs,
                summaryLabel = summaryLabel,
                points = points
            )
        }.getOrNull()
    }

    private fun parsePointObjects(arrayBody: String): List<LocationHistoryPoint> {
        val result = mutableListOf<LocationHistoryPoint>()
        var idx = 0
        val len = arrayBody.length
        while (idx < len) {
            val objStart = arrayBody.indexOf('{', idx)
            if (objStart < 0) break
            var cursor = objStart + 1
            var inString = false
            var escaped = false
            var objEnd = -1
            while (cursor < len) {
                val ch = arrayBody[cursor]
                if (inString) {
                    if (escaped) {
                        escaped = false
                    } else if (ch == '\\') {
                        escaped = true
                    } else if (ch == '"') {
                        inString = false
                    }
                } else {
                    if (ch == '"') {
                        inString = true
                    } else if (ch == '}') {
                        objEnd = cursor
                        break
                    }
                }
                cursor++
            }
            if (objEnd < 0) break
            val obj = arrayBody.substring(objStart, objEnd + 1)
            val lat = extractDoubleField(obj, "lat")
            val lng = extractDoubleField(obj, "lng")
            if (lat != null && lng != null && lat in -90.0..90.0 && lng in -180.0..180.0) {
                val acc = (extractDoubleField(obj, "acc") ?: 0.0).toFloat()
                val label = extractNullableStringField(obj, "label") ?: "Recorded Coordinate"
                val src = extractNullableStringField(obj, "src") ?: "GPS"
                val ts = extractLongField(obj, "ts") ?: 0L
                result.add(
                    LocationHistoryPoint(
                        latitude = lat,
                        longitude = lng,
                        accuracyMeters = acc,
                        locationLabel = label,
                        source = src,
                        timestampMs = ts
                    )
                )
            }
            idx = objEnd + 1
        }
        return result
    }

    private fun extractNullableStringField(json: String, field: String): String? {
        val token = "\"$field\":"
        val start = json.indexOf(token)
        if (start < 0) return null
        var i = start + token.length
        while (i < json.length && json[i].isWhitespace()) i++
        if (i >= json.length) return null
        if (json.startsWith("null", i)) return null
        if (json[i] != '"') return null
        i++
        val sb = StringBuilder()
        var escaped = false
        while (i < json.length) {
            val ch = json[i]
            if (escaped) {
                when (ch) {
                    '"', '\\', '/' -> sb.append(ch)
                    'n' -> sb.append('\n')
                    'r' -> sb.append('\r')
                    't' -> sb.append('\t')
                    'u' -> {
                        if (i + 4 < json.length) {
                            val hex = json.substring(i + 1, i + 5)
                            hex.toIntOrNull(16)?.let { sb.append(it.toChar()) }
                            i += 4
                        }
                    }
                    else -> sb.append(ch)
                }
                escaped = false
            } else if (ch == '\\') {
                escaped = true
            } else if (ch == '"') {
                return sb.toString()
            } else {
                sb.append(ch)
            }
            i++
        }
        return null
    }

    private fun extractLongField(json: String, field: String): Long? {
        val token = "\"$field\":"
        val start = json.indexOf(token)
        if (start < 0) return null
        var i = start + token.length
        while (i < json.length && json[i].isWhitespace()) i++
        val sb = StringBuilder()
        while (i < json.length && (json[i].isDigit() || json[i] == '-')) {
            sb.append(json[i])
            i++
        }
        return sb.toString().toLongOrNull()
    }

    private fun extractDoubleField(json: String, field: String): Double? {
        val token = "\"$field\":"
        val start = json.indexOf(token)
        if (start < 0) return null
        var i = start + token.length
        while (i < json.length && json[i].isWhitespace()) i++
        val sb = StringBuilder()
        while (i < json.length && (json[i].isDigit() || json[i] in ".-+eE")) {
            sb.append(json[i])
            i++
        }
        return sb.toString().toDoubleOrNull()
    }

    private fun escapeJson(value: String): String {
        val sb = StringBuilder(value.length + 8)
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        return sb.toString()
    }
}
