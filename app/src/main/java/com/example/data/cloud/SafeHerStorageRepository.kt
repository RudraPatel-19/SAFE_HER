package com.example.data.cloud

import android.content.Context
import android.net.Uri
import com.example.core.AllowedMediaKind
import com.example.core.MediaUploadValidator
import com.example.core.SafeHerSecurityLogger
import com.example.core.StreamingMediaValidationResult
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SupabaseAuthRequiredException
import com.example.data.supabase.SupabasePermissionException
import com.example.data.supabase.SupabaseSessionExpiredException
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.safeher.shared.core.AppError
import com.safeher.shared.core.AppResult
import io.github.jan.supabase.storage.UploadData
import io.github.jan.supabase.storage.createOrContinueUpload
import io.github.jan.supabase.storage.resumable.ResumableUpload
import io.github.jan.supabase.storage.storage
import io.ktor.http.ContentType
import io.ktor.utils.io.jvm.javaio.toByteReadChannel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.seconds

enum class MediaUploadStage {
    VALIDATING,
    UPLOADING,
    LINKING,
    COMPLETED,
    CANCELLED,
    FAILED
}

data class MediaUploadProgress(
    val uploadId: String,
    val bucketId: String,
    val storagePath: String,
    val bytesUploaded: Long = 0L,
    val totalBytes: Long = 0L,
    val progressFraction: Float = 0f,
    val stage: MediaUploadStage = MediaUploadStage.VALIDATING,
    val errorMessage: String? = null
)

data class UploadedMediaResult(
    val uploadId: String,
    val bucketId: String,
    val storagePath: String,
    val storageRef: String,
    val signedUrl: String?,
    val mimeType: String,
    val fileExtension: String,
    val fileSizeBytes: Long,
    val sha256Hex: String
)

/**
 * Authenticated Supabase Storage repository for SafeHer media and encrypted evidence uploads.
 *
 * Private buckets enforced with Firebase UID folder ownership `(storage.foldername(name))[1] = firebase_uid()`:
 * - `profile-photos`: `{uid}/{recordId}/{uniqueFile}`
 * - `incident-images`: `{uid}/{recordId}/{uniqueFile}`
 * - `incident-videos`: `{uid}/{recordId}/{uniqueFile}`
 * - `voice-recordings`: `{uid}/{recordId}/{uniqueFile}`
 * - `sos-evidence`: `{uid}/{recordId}/{uniqueFile}`
 *
 * Features:
 * - Magic-byte + MIME + size validation before upload (no full-file RAM buffering for large videos/audio).
 * - Resumable TUS chunked uploads for large videos, voice recordings, and SOS evidence blobs.
 * - Live upload progress tracking, cancellation support, retry with exponential backoff, and signed URL generation.
 */
class SafeHerStorageRepository(private val context: Context) {

    companion object {
        const val MAX_AVATAR_BYTES = 10 * 1024 * 1024
        const val MAX_INCIDENT_IMAGE_BYTES = 10 * 1024 * 1024
        const val MAX_INCIDENT_VIDEO_BYTES = 100 * 1024 * 1024
        const val MAX_VOICE_RECORDING_BYTES = 25 * 1024 * 1024
        const val MAX_EVIDENCE_BLOB_BYTES = 100 * 1024 * 1024

        // Primary 5 private Supabase Storage buckets
        const val BUCKET_PROFILE_PHOTOS = "profile-photos"
        const val BUCKET_INCIDENT_IMAGES = "incident-images"
        const val BUCKET_INCIDENT_VIDEOS = "incident-videos"
        const val BUCKET_VOICE_RECORDINGS = "voice-recordings"
        const val BUCKET_SOS_EVIDENCE = "sos-evidence"

        // Legacy bucket aliases retained for backward-compatible reads/deletes
        const val BUCKET_MEDIA = "safeher-media"
        const val BUCKET_EVIDENCE = "evidence-vault"

        const val RESUMABLE_THRESHOLD_BYTES = 2L * 1024L * 1024L
        private const val SUPABASE_URI_SCHEME = "supabase://"
        private const val MAX_TRANSIENT_ATTEMPTS = 3

        val ALL_PRIVATE_BUCKETS = setOf(
            BUCKET_PROFILE_PHOTOS,
            BUCKET_INCIDENT_IMAGES,
            BUCKET_INCIDENT_VIDEOS,
            BUCKET_VOICE_RECORDINGS,
            BUCKET_SOS_EVIDENCE,
            BUCKET_MEDIA,
            BUCKET_EVIDENCE
        )
    }

    private val _uploadProgress = MutableStateFlow<Map<String, MediaUploadProgress>>(emptyMap())
    val uploadProgress: StateFlow<Map<String, MediaUploadProgress>> = _uploadProgress.asStateFlow()

    private val activeJobs = ConcurrentHashMap<String, Job>()
    private val activeResumableUploads = ConcurrentHashMap<String, ResumableUpload>()

    private fun requireUid(): String? = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()?.takeIf { it.isNotBlank() }

    private fun updateProgress(progress: MediaUploadProgress) {
        _uploadProgress.update { current -> current + (progress.uploadId to progress) }
    }

    suspend fun cancelUpload(uploadId: String) {
        activeJobs.remove(uploadId)?.cancel()
        val resumable = activeResumableUploads.remove(uploadId)
        if (resumable != null) {
            runCatching { resumable.cancel() }
        }
        _uploadProgress.update { current ->
            val existing = current[uploadId] ?: return@update current
            current + (uploadId to existing.copy(stage = MediaUploadStage.CANCELLED, errorMessage = "Upload cancelled."))
        }
    }

    // -------------------------------------------------------------------------
    // Dedicated 5-Bucket Upload APIs
    // -------------------------------------------------------------------------

    suspend fun uploadProfilePhoto(
        uri: Uri,
        recordId: String = "profile",
        uploadId: String = newUploadId("avatar")
    ): AppResult<UploadedMediaResult> = uploadFromContentUri(
        uploadId = uploadId,
        bucketId = BUCKET_PROFILE_PHOTOS,
        recordId = recordId,
        uri = uri,
        kind = AllowedMediaKind.PHOTO,
        maxBytes = MAX_AVATAR_BYTES,
        filePrefix = "avatar",
        generateSignedUrl = true,
        preferResumable = false
    )

    suspend fun uploadIncidentImage(
        incidentId: String,
        uri: Uri,
        uploadId: String = newUploadId("img")
    ): AppResult<UploadedMediaResult> = uploadFromContentUri(
        uploadId = uploadId,
        bucketId = BUCKET_INCIDENT_IMAGES,
        recordId = incidentId,
        uri = uri,
        kind = AllowedMediaKind.PHOTO,
        maxBytes = MAX_INCIDENT_IMAGE_BYTES,
        filePrefix = "incident_img",
        generateSignedUrl = true,
        preferResumable = false
    )

    suspend fun uploadIncidentVideo(
        incidentId: String,
        uri: Uri,
        uploadId: String = newUploadId("vid")
    ): AppResult<UploadedMediaResult> = uploadFromContentUri(
        uploadId = uploadId,
        bucketId = BUCKET_INCIDENT_VIDEOS,
        recordId = incidentId,
        uri = uri,
        kind = AllowedMediaKind.VIDEO,
        maxBytes = MAX_INCIDENT_VIDEO_BYTES,
        filePrefix = "incident_vid",
        generateSignedUrl = true,
        preferResumable = true
    )

    suspend fun uploadVoiceRecording(
        recordId: String,
        file: File,
        uploadId: String = newUploadId("voice")
    ): AppResult<UploadedMediaResult> = uploadLocalFile(
        uploadId = uploadId,
        bucketId = BUCKET_VOICE_RECORDINGS,
        recordId = recordId,
        file = file,
        kind = AllowedMediaKind.AUDIO,
        maxBytes = MAX_VOICE_RECORDING_BYTES,
        filePrefix = "voice",
        generateSignedUrl = true,
        preferResumable = true
    )

    suspend fun uploadSosEvidenceFile(
        evidenceId: String,
        encryptedFile: File,
        encryptedFileName: String = encryptedFile.name,
        mimeType: String = "application/octet-stream",
        uploadId: String = newUploadId("sos_ev")
    ): AppResult<UploadedMediaResult> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        if (!encryptedFile.exists() || !encryptedFile.isFile) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Encrypted evidence file does not exist."))
        }
        val fileSize = encryptedFile.length()
        if (fileSize <= 12L) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Encrypted evidence payload is empty."))
        }
        if (fileSize > MAX_EVIDENCE_BLOB_BYTES.toLong()) {
            return@withContext AppResult.Failure(
                AppError.ValidationFailed("Encrypted evidence exceeds the ${MAX_EVIDENCE_BLOB_BYTES / (1024 * 1024)} MB cloud vault limit.")
            )
        }
        val safeFileName = runCatching { MediaUploadValidator.sanitizeVaultFileName(encryptedFileName) }
            .getOrElse { return@withContext AppResult.Failure(AppError.ValidationFailed("Invalid vault file name.")) }
        val storagePath = runCatching {
            SafeHerSupabaseClient.buildOwnerStoragePath(uid, evidenceId, safeFileName)
        }.getOrElse {
            return@withContext AppResult.Failure(AppError.ValidationFailed(it.message ?: "Invalid evidence path."))
        }

        val sha256Hex = runCatching { computeFileSha256(encryptedFile) }.getOrDefault("")
        uploadFileInternal(
            uploadId = uploadId,
            bucketId = BUCKET_SOS_EVIDENCE,
            storagePath = storagePath,
            file = encryptedFile,
            mimeType = mimeType,
            fileExtension = encryptedFile.extension.ifBlank { "enc" },
            sha256Hex = sha256Hex,
            generateSignedUrl = false,
            preferResumable = fileSize >= RESUMABLE_THRESHOLD_BYTES
        )
    }

    // -------------------------------------------------------------------------
    // Backward-compatible methods for existing callers
    // -------------------------------------------------------------------------

    suspend fun uploadProfileAvatar(uri: Uri): AppResult<String> {
        return when (val res = uploadProfilePhoto(uri)) {
            is AppResult.Success -> AppResult.Success(res.value.signedUrl ?: res.value.storageRef)
            is AppResult.Failure -> res
        }
    }

    suspend fun uploadCommunityReportMedia(
        reportId: String,
        uri: Uri,
        isVideo: Boolean
    ): AppResult<String> {
        val res = if (isVideo) {
            uploadIncidentVideo(incidentId = reportId, uri = uri)
        } else {
            uploadIncidentImage(incidentId = reportId, uri = uri)
        }
        return when (res) {
            is AppResult.Success -> AppResult.Success(res.value.signedUrl ?: res.value.storageRef)
            is AppResult.Failure -> res
        }
    }

    suspend fun uploadEncryptedEvidenceBlob(
        evidenceId: String,
        encryptedFileName: String,
        encryptedBytes: ByteArray
    ): AppResult<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        if (encryptedBytes.size <= 12) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Encrypted evidence payload is empty."))
        }
        if (encryptedBytes.size > MAX_EVIDENCE_BLOB_BYTES) {
            return@withContext AppResult.Failure(
                AppError.ValidationFailed("Encrypted evidence exceeds the ${MAX_EVIDENCE_BLOB_BYTES / (1024 * 1024)} MB cloud vault limit.")
            )
        }
        val safeFileName = runCatching {
            MediaUploadValidator.sanitizeVaultFileName(encryptedFileName)
        }.getOrElse {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Invalid vault file name."))
        }
        val storagePath = runCatching {
            SafeHerSupabaseClient.buildOwnerStoragePath(uid, evidenceId, safeFileName)
        }.getOrElse {
            return@withContext AppResult.Failure(AppError.ValidationFailed(it.message ?: "Invalid evidence ID."))
        }
        val tempFile = File.createTempFile("sos_blob_", ".enc", context.cacheDir)
        try {
            tempFile.writeBytes(encryptedBytes)
            when (
                val res = uploadFileInternal(
                    uploadId = newUploadId("sos_blob"),
                    bucketId = BUCKET_SOS_EVIDENCE,
                    storagePath = storagePath,
                    file = tempFile,
                    mimeType = "application/octet-stream",
                    fileExtension = "enc",
                    sha256Hex = computeFileSha256(tempFile),
                    generateSignedUrl = false,
                    preferResumable = encryptedBytes.size >= RESUMABLE_THRESHOLD_BYTES
                )
            ) {
                is AppResult.Success -> AppResult.Success(res.value.storageRef)
                is AppResult.Failure -> res
            }
        } finally {
            tempFile.delete()
        }
    }

    // -------------------------------------------------------------------------
    // Signed URLs, Authenticated Downloads, and Owner-Scoped Deletion
    // -------------------------------------------------------------------------

    suspend fun createSignedDownloadUrl(
        storageRef: String,
        expiresInHours: Int = 24
    ): AppResult<String> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val (bucketId, objectPath) = parseBucketAndPath(storageRef)
            ?: return@withContext AppResult.Failure(AppError.ValidationFailed("Unsupported storage reference."))
        if (!isOwnerPath(uid, bucketId, objectPath)) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Unauthorized storage path."))
        }
        try {
            val signed = SafeHerSupabaseClient.withAuthenticatedClient { client, _ ->
                client.storage.from(bucketId).createSignedUrl(
                    path = objectPath,
                    expiresIn = expiresInHours.coerceIn(1, 168).hours
                )
            }
            AppResult.Success(signed)
        } catch (ce: CancellationException) {
            throw ce
        } catch (err: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Signed URL creation failed", err)
            AppResult.Failure(mapStorageException(err, "Unable to generate download link."))
        }
    }

    suspend fun downloadEncryptedEvidenceBlob(storageRef: String): AppResult<ByteArray> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val parsed = parseBucketAndPath(storageRef)
            ?: return@withContext AppResult.Failure(AppError.ValidationFailed("Unsupported or unauthorized cloud vault reference."))
        val (bucketId, objectPath) = parsed
        val isEvidenceBucket = bucketId == BUCKET_SOS_EVIDENCE || bucketId == BUCKET_EVIDENCE
        if (!isEvidenceBucket || !objectPath.startsWith("$uid/")) {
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
            AppResult.Failure(mapStorageException(e, "Unable to download encrypted evidence from cloud vault."))
        }
    }

    suspend fun deleteByStorageUrl(storageRef: String): AppResult<Unit> = withContext(Dispatchers.IO) {
        if (storageRef.isBlank()) return@withContext AppResult.Success(Unit)
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        val parsed = parseBucketAndPath(storageRef)
            ?: return@withContext AppResult.Failure(AppError.ValidationFailed("Unsupported storage reference."))
        val (bucketId, objectPath) = parsed
        if (!isOwnerPath(uid, bucketId, objectPath)) {
            return@withContext AppResult.Failure(AppError.ValidationFailed("Cannot delete media owned by another user."))
        }
        try {
            SafeHerSupabaseClient.withAuthenticatedClient { client, _ ->
                client.storage.from(bucketId).delete(objectPath)
            }
            AppResult.Success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Failed removing stored file", e)
            AppResult.Failure(mapStorageException(e, "Unable to remove stored file right now. Please try again."))
        }
    }

    // -------------------------------------------------------------------------
    // Internal Streaming + Resumable Upload Engine
    // -------------------------------------------------------------------------

    private suspend fun uploadFromContentUri(
        uploadId: String,
        bucketId: String,
        recordId: String,
        uri: Uri,
        kind: AllowedMediaKind,
        maxBytes: Int,
        filePrefix: String,
        generateSignedUrl: Boolean,
        preferResumable: Boolean
    ): AppResult<UploadedMediaResult> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())

        updateProgress(
            MediaUploadProgress(
                uploadId = uploadId,
                bucketId = bucketId,
                storagePath = "$uid/$recordId/pending",
                stage = MediaUploadStage.VALIDATING
            )
        )

        val validation = try {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                MediaUploadValidator.spoolAndValidateStream(
                    inputStream = stream,
                    expectedKind = kind,
                    cacheDir = context.cacheDir,
                    prefix = "${filePrefix}_",
                    maxBytesOverride = maxBytes
                )
            } ?: StreamingMediaValidationResult.Rejected("Unable to open selected file.")
        } catch (e: Exception) {
            SafeHerSecurityLogger.logInternalError("STORAGE", "Failed reading selected media stream", e)
            StreamingMediaValidationResult.Rejected("Unable to read selected file.")
        }

        when (validation) {
            is StreamingMediaValidationResult.Rejected -> {
                updateProgress(
                    MediaUploadProgress(
                        uploadId = uploadId,
                        bucketId = bucketId,
                        storagePath = "$uid/$recordId/rejected",
                        stage = MediaUploadStage.FAILED,
                        errorMessage = validation.reason
                    )
                )
                AppResult.Failure(AppError.ValidationFailed(validation.reason))
            }
            is StreamingMediaValidationResult.Accepted -> {
                try {
                    val uniqueFile = "${filePrefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.${validation.fileExtension}"
                    val storagePath = SafeHerSupabaseClient.buildOwnerStoragePath(uid, recordId, uniqueFile)
                    uploadFileInternal(
                        uploadId = uploadId,
                        bucketId = bucketId,
                        storagePath = storagePath,
                        file = validation.file,
                        mimeType = validation.detectedMimeType,
                        fileExtension = validation.fileExtension,
                        sha256Hex = validation.sha256Hex,
                        generateSignedUrl = generateSignedUrl,
                        preferResumable = preferResumable || validation.sizeBytes >= RESUMABLE_THRESHOLD_BYTES
                    )
                } finally {
                    if (validation.isTemporaryFile) {
                        validation.file.delete()
                    }
                }
            }
        }
    }

    private suspend fun uploadLocalFile(
        uploadId: String,
        bucketId: String,
        recordId: String,
        file: File,
        kind: AllowedMediaKind,
        maxBytes: Int,
        filePrefix: String,
        generateSignedUrl: Boolean,
        preferResumable: Boolean
    ): AppResult<UploadedMediaResult> = withContext(Dispatchers.IO) {
        val uid = requireUid()
            ?: return@withContext AppResult.Failure(AppError.AuthenticationRequired())
        updateProgress(
            MediaUploadProgress(
                uploadId = uploadId,
                bucketId = bucketId,
                storagePath = "$uid/$recordId/pending",
                stage = MediaUploadStage.VALIDATING
            )
        )
        when (val validation = MediaUploadValidator.validateLocalFile(file, kind, maxBytes)) {
            is StreamingMediaValidationResult.Rejected -> {
                updateProgress(
                    MediaUploadProgress(
                        uploadId = uploadId,
                        bucketId = bucketId,
                        storagePath = "$uid/$recordId/rejected",
                        stage = MediaUploadStage.FAILED,
                        errorMessage = validation.reason
                    )
                )
                AppResult.Failure(AppError.ValidationFailed(validation.reason))
            }
            is StreamingMediaValidationResult.Accepted -> {
                val uniqueFile = "${filePrefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}.${validation.fileExtension}"
                val storagePath = SafeHerSupabaseClient.buildOwnerStoragePath(uid, recordId, uniqueFile)
                uploadFileInternal(
                    uploadId = uploadId,
                    bucketId = bucketId,
                    storagePath = storagePath,
                    file = validation.file,
                    mimeType = validation.detectedMimeType,
                    fileExtension = validation.fileExtension,
                    sha256Hex = validation.sha256Hex,
                    generateSignedUrl = generateSignedUrl,
                    preferResumable = preferResumable || validation.sizeBytes >= RESUMABLE_THRESHOLD_BYTES
                )
            }
        }
    }

    private suspend fun uploadFileInternal(
        uploadId: String,
        bucketId: String,
        storagePath: String,
        file: File,
        mimeType: String,
        fileExtension: String,
        sha256Hex: String,
        generateSignedUrl: Boolean,
        preferResumable: Boolean
    ): AppResult<UploadedMediaResult> {
        val totalBytes = file.length()
        currentCoroutineContext()[Job]?.let { activeJobs[uploadId] = it }
        updateProgress(
            MediaUploadProgress(
                uploadId = uploadId,
                bucketId = bucketId,
                storagePath = storagePath,
                bytesUploaded = 0L,
                totalBytes = totalBytes,
                progressFraction = 0f,
                stage = MediaUploadStage.UPLOADING
            )
        )

        var lastError: Exception? = null
        try {
            for (attempt in 1..MAX_TRANSIENT_ATTEMPTS) {
                try {
                    val result = SafeHerSupabaseClient.withAuthenticatedClient { client, _ ->
                        val bucket = client.storage.from(bucketId)
                        val contentType = ContentType.parse(mimeType)
                        if (preferResumable || totalBytes >= RESUMABLE_THRESHOLD_BYTES) {
                            val resumable = bucket.resumable.createOrContinueUpload(
                                path = storagePath,
                                file = file
                            ) {
                                upsert = true
                                this.contentType = contentType
                            }
                            activeResumableUploads[uploadId] = resumable
                            coroutineScope {
                                val progressJob = launch {
                                    resumable.stateFlow.collect { state ->
                                        val fraction = state.progress.coerceIn(0f, 1f)
                                        updateProgress(
                                            MediaUploadProgress(
                                                uploadId = uploadId,
                                                bucketId = bucketId,
                                                storagePath = storagePath,
                                                bytesUploaded = (totalBytes * fraction).toLong(),
                                                totalBytes = totalBytes,
                                                progressFraction = fraction,
                                                stage = MediaUploadStage.UPLOADING
                                            )
                                        )
                                    }
                                }
                                try {
                                    resumable.startOrResumeUploading()
                                } finally {
                                    progressJob.cancel()
                                    activeResumableUploads.remove(uploadId)
                                }
                            }
                        } else {
                            FileInputStream(file).use { fis ->
                                val channel = fis.toByteReadChannel(context = Dispatchers.IO)
                                bucket.upload(
                                    path = storagePath,
                                    data = UploadData(stream = channel, size = totalBytes)
                                ) {
                                    upsert = true
                                    this.contentType = contentType
                                }
                            }
                        }

                        updateProgress(
                            MediaUploadProgress(
                                uploadId = uploadId,
                                bucketId = bucketId,
                                storagePath = storagePath,
                                bytesUploaded = totalBytes,
                                totalBytes = totalBytes,
                                progressFraction = 1f,
                                stage = MediaUploadStage.LINKING
                            )
                        )

                        val signedUrl = if (generateSignedUrl) {
                            runCatching {
                                bucket.createSignedUrl(path = storagePath, expiresIn = 24.hours)
                            }.getOrNull()
                        } else {
                            null
                        }

                        UploadedMediaResult(
                            uploadId = uploadId,
                            bucketId = bucketId,
                            storagePath = storagePath,
                            storageRef = "$SUPABASE_URI_SCHEME$bucketId/$storagePath",
                            signedUrl = signedUrl,
                            mimeType = mimeType,
                            fileExtension = fileExtension,
                            fileSizeBytes = totalBytes,
                            sha256Hex = sha256Hex
                        )
                    }

                    updateProgress(
                        MediaUploadProgress(
                            uploadId = uploadId,
                            bucketId = bucketId,
                            storagePath = storagePath,
                            bytesUploaded = totalBytes,
                            totalBytes = totalBytes,
                            progressFraction = 1f,
                            stage = MediaUploadStage.COMPLETED
                        )
                    )
                    return AppResult.Success(result)
                } catch (ce: CancellationException) {
                    updateProgress(
                        MediaUploadProgress(
                            uploadId = uploadId,
                            bucketId = bucketId,
                            storagePath = storagePath,
                            bytesUploaded = 0L,
                            totalBytes = totalBytes,
                            progressFraction = 0f,
                            stage = MediaUploadStage.CANCELLED,
                            errorMessage = "Upload cancelled."
                        )
                    )
                    throw ce
                } catch (err: Exception) {
                    lastError = err
                    if (err is SupabaseAuthRequiredException ||
                        err is SupabaseSessionExpiredException ||
                        err is SupabasePermissionException ||
                        SafeHerSupabaseClient.isPermissionDenied(err)
                    ) {
                        break
                    }
                    if (attempt < MAX_TRANSIENT_ATTEMPTS) {
                        delay((attempt * 2).seconds)
                    }
                }
            }

            val finalErr = lastError ?: IllegalStateException("Upload failed")
            SafeHerSecurityLogger.logInternalError("STORAGE", "Supabase Storage upload failed", finalErr)
            val mapped = mapStorageException(
                finalErr,
                "Cloud media upload failed. Verify network connectivity and Supabase Storage configuration."
            )
            updateProgress(
                MediaUploadProgress(
                    uploadId = uploadId,
                    bucketId = bucketId,
                    storagePath = storagePath,
                    bytesUploaded = 0L,
                    totalBytes = totalBytes,
                    progressFraction = 0f,
                    stage = MediaUploadStage.FAILED,
                    errorMessage = mapped.userMessage
                )
            )
            return AppResult.Failure(mapped)
        } finally {
            activeJobs.remove(uploadId)
            activeResumableUploads.remove(uploadId)
        }
    }

    internal fun parseBucketAndPath(rawRef: String): Pair<String, String>? {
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

    private fun isOwnerPath(uid: String, bucketId: String, objectPath: String): Boolean {
        if (bucketId !in ALL_PRIVATE_BUCKETS) return false
        return objectPath.startsWith("$uid/") ||
            objectPath.startsWith("avatars/$uid/") ||
            objectPath.startsWith("community_reports/$uid/")
    }

    private fun mapStorageException(err: Exception, fallbackMessage: String): AppError {
        return when {
            err is SupabaseAuthRequiredException || err is SupabaseSessionExpiredException ->
                AppError.AuthenticationRequired(err.message ?: "Please sign in again.")
            err is SupabasePermissionException || SafeHerSupabaseClient.isPermissionDenied(err) ->
                AppError.PermissionDenied("You do not have permission to access this private file.")
            else -> AppError.BackendUnavailable(fallbackMessage)
        }
    }

    private fun computeFileSha256(file: File): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(64 * 1024)
        FileInputStream(file).use { fis ->
            while (true) {
                val n = fis.read(buffer)
                if (n <= 0) break
                digest.update(buffer, 0, n)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private fun newUploadId(prefix: String): String =
        "${prefix}_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(8)}"
}
