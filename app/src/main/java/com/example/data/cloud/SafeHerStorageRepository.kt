package com.example.data.cloud

import android.content.Context
import android.net.Uri
import com.example.core.AllowedMediaKind
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.storage.StorageMetadata
import com.google.firebase.storage.storage
import com.safeher.shared.core.AppError
import com.safeher.shared.core.AppResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

/**
 * Authenticated Firebase Cloud Storage repository for SafeHer media uploads:
 * - User profile avatars (`users/{uid}/avatar/profile.jpg`)
 * - Community report photo/video evidence (`community_reports/{uid}/{reportId}/{fileName}`)
 * - Optional encrypted evidence vault blobs (`evidence_vault/{uid}/{evidenceId}/{fileName}`)
 *
 * Enforces client-side magic-byte and size validation before upload; server-side `storage.rules`
 * enforce matching path ownership, MIME allowlist, and size caps.
 */
class SafeHerStorageRepository(private val context: Context) {

    companion object {
        const val MAX_AVATAR_BYTES = 5 * 1024 * 1024
        const val MAX_REPORT_PHOTO_BYTES = 10 * 1024 * 1024
        const val MAX_REPORT_VIDEO_BYTES = 25 * 1024 * 1024
    }

    private fun requireUid(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()

    suspend fun uploadProfileAvatar(uri: Uri): AppResult<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val bytesAndMime = readAndValidate(uri, AllowedMediaKind.PHOTO, MAX_AVATAR_BYTES)
        when (bytesAndMime) {
            is AppResult.Failure -> return@withContext bytesAndMime
            is AppResult.Success -> {
                val (bytes, mime, ext) = bytesAndMime.value
                uploadBytes(
                    storagePath = "users/$uid/avatar/avatar.$ext",
                    bytes = bytes,
                    mimeType = mime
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
        val bytesAndMime = readAndValidate(uri, kind, maxBytes)
        when (bytesAndMime) {
            is AppResult.Failure -> return@withContext bytesAndMime
            is AppResult.Success -> {
                val (bytes, mime, ext) = bytesAndMime.value
                uploadBytes(
                    storagePath = "community_reports/$uid/$safeReportId/media_${System.currentTimeMillis()}.$ext",
                    bytes = bytes,
                    mimeType = mime
                )
            }
        }
    }

    suspend fun deleteByStorageUrl(downloadUrl: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (downloadUrl.isBlank()) return@withContext AppResult.Success(Unit)
        val trimmed = downloadUrl.trim()
        val isTrustedStorageUrl = trimmed.startsWith("https://firebasestorage.googleapis.com/") ||
            trimmed.startsWith("gs://")
        if (!isTrustedStorageUrl) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Unsupported storage URL."))
        }
        try {
            Firebase.storage.getReferenceFromUrl(trimmed).delete().await()
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.core.SafeHerSecurityLogger.logInternalError("STORAGE", "Failed removing stored file", e)
            AppResult.Failure(
                AppError.BackendUnavailable("Unable to remove stored file right now. Please try again.")
            )
        }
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
            com.example.core.SafeHerSecurityLogger.logInternalError("STORAGE", "Failed reading selected media stream", e)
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
        storagePath: String,
        bytes: ByteArray,
        mimeType: String
    ): AppResult<String> {
        return try {
            val ref = Firebase.storage.reference.child(storagePath)
            val metadata = StorageMetadata.Builder()
                .setContentType(mimeType)
                .build()
            ref.putBytes(bytes, metadata).await()
            val url = ref.downloadUrl.await().toString()
            AppResult.Success(url)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            com.example.core.SafeHerSecurityLogger.logInternalError("STORAGE", "Cloud media upload failed", e)
            AppResult.Failure(
                AppError.BackendUnavailable(
                    "Cloud media upload failed. Verify network connectivity and Firebase Storage configuration."
                )
            )
        }
    }
}
