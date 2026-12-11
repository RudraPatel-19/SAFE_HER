package com.example.data.cloud

import android.content.Context
import android.net.Uri
import com.example.core.AllowedMediaKind
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.core.SafeHerSecurityLogger
import com.example.data.supabase.SafeHerSupabaseClient
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.safeher.shared.core.AppError
import com.safeher.shared.core.AppResult
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.hours

/**
 * Authenticated Supabase Storage repository for SafeHer media uploads:
 * - User profile avatars (`safeher-media/avatars/{uid}/avatar.{ext}`)
 * - Community report photo/video evidence (`safeher-media/community_reports/{uid}/{reportId}/{fileName}`)
 * - Encrypted Evidence Vault blobs (`evidence-vault/{uid}/{evidenceId}/{fileName}`)
 *
 * Authenticated via Firebase ID tokens supplied by [SafeHerSupabaseClient].
 */
class SafeHerStorageRepository(private val context: Context) {

    companion object {
        const val MAX_AVATAR_BYTES = 5 * 1024 * 1024
        const val MAX_REPORT_PHOTO_BYTES = 10 * 1024 * 1024
        const val MAX_REPORT_VIDEO_BYTES = 25 * 1024 * 1024
        const val MAX_EVIDENCE_BLOB_BYTES = 50 * 1024 * 1024

        const val BUCKET_MEDIA = "safeher-media"
        const val BUCKET_EVIDENCE = "evidence-vault"
        private const val SUPABASE_URI_SCHEME = "supabase://"
    }

    private fun requireUid(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    suspend fun uploadProfileAvatar(uri: Uri): AppResult<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        when (val bytesAndMime = readAndValidate(uri, AllowedMediaKind.PHOTO, MAX_AVATAR_BYTES)) {
            is AppResult.Failure -> bytesAndMime
            is AppResult.Success -> {
                val (bytes, mime, ext) = bytesAndMime.value
                uploadBytes(
                    bucketId = BUCKET_MEDIA,
                    storagePath = "avatars/$uid/avatar.$ext",
                    bytes = bytes,
                    mimeType = mime,
                    returnSignedUrl = true
                )
            }
        }
    }

    suspend fun uploadCommunityReportMedia(
        reportId: String,
        uri: Uri,
        isVideo: Boolean
    ): AppResult<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val safeReportId = reportId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        if (safeReportId.isBlank()) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Invalid report ID"))
        }
        val kind = if (isVideo) AllowedMediaKind.VIDEO else AllowedMediaKind.PHOTO
        val maxBytes = if (isVideo) MAX_REPORT_VIDEO_BYTES else MAX_REPORT_PHOTO_BYTES
        when (val bytesAndMime = readAndValidate(uri, kind, maxBytes)) {
            is AppResult.Failure -> bytesAndMime
            is AppResult.Success -> {
                val (bytes, mime, ext) = bytesAndMime.value
                uploadBytes(
                    bucketId = BUCKET_MEDIA,
                    storagePath = "community_reports/$uid/$safeReportId/media_${System.currentTimeMillis()}.$ext",
                    bytes = bytes,
                    mimeType = mime,
                    returnSignedUrl = true
                )
            }
        }
    }

    suspend fun uploadEncryptedEvidenceBlob(
        evidenceId: String,
        encryptedFileName: String,
        encryptedBytes: ByteArray
    ): AppResult<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val safeEvidenceId = evidenceId.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(64)
        if (safeEvidenceId.isBlank()) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Invalid evidence ID."))
        }
        if (encryptedBytes.size <= 12) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Encrypted evidence payload is empty."))
        }
        if (encryptedBytes.size > MAX_EVIDENCE_BLOB_BYTES) {
            return@withContext AppResult.Failure(
                AppError.ValidationFailed("Encrypted evidence exceeds the 50 MB cloud vault limit.")
            )
        }
        val safeFileName = runCatching {
            MediaUploadValidator.sanitizeVaultFileName(encryptedFileName)
        }.getOrElse {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Invalid vault file name."))
        }
        uploadBytes(
            bucketId = BUCKET_EVIDENCE,
            storagePath = "$uid/$safeEvidenceId/$safeFileName",
            bytes = encryptedBytes,
            mimeType = "application/octet-stream",
            returnSignedUrl = false
        )
    }

    suspend fun downloadEncryptedEvidenceBlob(storageRef: String): AppResult<ByteArray> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val parsed = parseBucketAndPath(storageRef)
            ?: return@withContext AppResult.Failure(AppError.ValidationFailed("Unsupported or unauthorized cloud vault reference."))
        val (bucketId, objectPath) = parsed
        if (bucketId != BUCKET_EVIDENCE || !objectPath.startsWith("$uid/")) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Unauthorized cloud vault object path."))
        }
        try {
            val bytes = SafeHerSupabaseClient.withAuthenticatedClient { client, _ ->
                client.storage.from(bucketId).downloadAuthenticated(objectPath)
            }
            if (bytes.size <= 12) {
                AppResult.Failure(AppError.BackendUnavailable("Downloaded encrypted evidence blob is corrupted."))
            } else {
                AppResult.Success(bytes)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Encrypted evidence download failed", e)
            AppResult.Failure(AppError.BackendUnavailable("Unable to download encrypted evidence from cloud vault."))
        }
    }

    suspend fun deleteByStorageUrl(storageRef: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (storageRef.isBlank()) return@withContext AppResult.Success(Unit)
        val parsed = parseBucketAndPath(storageRef)
            ?: return@withContext AppResult.Failure(AppError.ValidationFailed("Unsupported storage reference."))
        val (bucketId, objectPath) = parsed
        try {
            SafeHerSupabaseClient.withAuthenticatedClient { client, _ ->
                client.storage.from(bucketId).delete(objectPath)
            }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Failed removing stored file", e)
            AppResult.Failure(AppError.BackendUnavailable("Unable to remove stored file right now. Please try again."))
        }
    }

    private fun parseBucketAndPath(rawRef: String): Pair<String, String>? {
        val trimmed = rawRef.trim()
        if (trimmed.startsWith(SUPABASE_URI_SCHEME)) {
            val remainder = trimmed.removePrefix(SUPABASE_URI_SCHEME)
            val slash = remainder.indexOf('/')
            if (slash <= 0 || slash >= remainder.lastIndex) return null
            return remainder.substring(0, slash) to remainder.substring(slash + 1)
        }
        val marker = "/storage/v1/object/"
        val idx = trimmed.indexOf(marker)
        if (idx >= 0) {
            val after = trimmed.substring(idx + marker.length).substringBefore("?")
            val segments = after.split("/").filter { it.isNotBlank() }
            if (segments.size >= 3 && segments[0] in setOf("sign", "authenticated", "public")) {
                return segments[1] to segments.drop(2).joinToString("/")
            }
            if (segments.size >= 2) {
                return segments[0] to segments.drop(1).joinToString("/")
            }
        }
        return null
    }

    private fun readAndValidate(
        uri: Uri,
        kind: AllowedMediaKind,
        maxBytes: Int
    ): AppResult<Triple<ByteArray, String, String>> {
        val validation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                MediaUploadValidator.readAndValidateStream(stream, kind)
            } ?: MediaValidationResult.Rejected("Unable to open selected file.")
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Failed reading selected media stream", e)
            MediaValidationResult.Rejected("Unable to read selected file.")
        }
        return when (validation) {
            is MediaValidationResult.Rejected -> {
                AppResult.Failure(AppError.ValidationFailed(validation.reason))
            }
            is MediaValidationResult.Accepted -> {
                if (validation.bytes.size > maxBytes) {
                    val mb = maxBytes / (1024 * 1024)
                    AppResult.Failure(
                        AppError.ValidationFailed("File exceeds maximum allowed size of ${mb} MB.")
                    )
                } else {
                    val ext = when {
                        validation.detectedMimeType.contains("png") -> "png"
                        validation.detectedMimeType.contains("webp") -> "webp"
                        validation.detectedMimeType.contains("gif") -> "gif"
                        validation.detectedMimeType.contains("heic") -> "heic"
                        validation.detectedMimeType.contains("webm") -> "webm"
                        validation.detectedMimeType.contains("3gpp") -> "3gp"
                        validation.detectedMimeType.contains("mp4") -> "mp4"
                        else -> if (kind == AllowedMediaKind.VIDEO) "mp4" else "jpg"
                    }
                    AppResult.Success(Triple(validation.bytes, validation.detectedMimeType, ext))
                }
            }
        }
    }

    private suspend fun uploadBytes(
        bucketId: String,
        storagePath: String,
        bytes: ByteArray,
        mimeType: String,
        returnSignedUrl: Boolean
    ): AppResult<String> {
        return try {
            val resultRef = SafeHerSupabaseClient.withAuthenticatedClient { client, _ ->
                val bucket = client.storage.from(bucketId)
                bucket.upload(path = storagePath, data = bytes) {
                    upsert = true
                    contentType = ContentType.parse(mimeType)
                }
                if (returnSignedUrl) {
                    bucket.createSignedUrl(path = storagePath, expiresIn = 24.hours)
                } else {
                    "$SUPABASE_URI_SCHEME$bucketId/$storagePath"
                }
            }
            AppResult.Success(resultRef)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Supabase Storage upload failed", e)
            AppResult.Failure(
                AppError.BackendUnavailable(
                    "Cloud media upload failed. Verify network connectivity and Supabase Storage configuration."
                )
            )
        }
    }
}
