package com.example.workers

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.data.cloud.OfflineEvidenceBatchItem
import com.example.data.cloud.OfflineIncidentBatchItem
import com.example.data.cloud.SafeHerCloudRepository
import com.example.data.cloud.SafeHerStorageRepository
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SafeHerDao
import com.example.data.local.SafeHerDatabase
import com.example.data.local.SecurityPrefsStore
import com.example.data.supabase.JourneyLocationRow
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SavedRouteRow
import com.example.data.supabase.SupabaseAuthRequiredException
import com.example.data.supabase.SupabasePermissionException
import com.example.data.supabase.SupabaseSessionExpiredException
import com.example.data.supabase.UserConsentRow
import com.example.data.supabase.UserSettingsRow
import com.example.data.supabase.toDomain
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.safeher.shared.core.AppResult
import com.safeher.shared.sync.ConflictResolutionOutcome
import com.safeher.shared.sync.OfflineSyncConflictPolicy
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.concurrent.TimeUnit

private const val WORKER_TAG = "SafeHerOfflineSyncWorker"

data class PendingQueueDrainReport(
    val syncedCount: Int = 0,
    val anyTransientFailure: Boolean = false,
    val anyPermanentAuthFailure: Boolean = false,
    val lastErrorMessage: String = ""
)

/**
 * Shared process-wide synchronization lock preventing foreground [SafeHerViewModel]
 * reconnect sync and background [SafeHerOfflineSyncWorker] from racing on the same
 * unsynced Room rows.
 */
object OfflineSyncCoordinator {
    val syncMutex: Mutex = Mutex()

    @Volatile
    var simulatedOfflineMode: Boolean = false

    const val DIAGNOSTIC_SYNC_TRIGGER_TYPE: String = "DIAGNOSTIC_SYNC_PROBE"
    const val OP_USER_SETTINGS = "USER_SETTINGS"
    const val OP_SAVED_ROUTE_UPSERT = "SAVED_ROUTE_UPSERT"
    const val OP_SAVED_ROUTE_DELETE = "SAVED_ROUTE_DELETE"
    const val OP_USER_CONSENT = "USER_CONSENT"
    const val OP_JOURNEY_LOCATION = "JOURNEY_LOCATION"

    /**
     * Prevents queued offline data created under User A from ever synchronizing into
     * User B's Supabase account if the signed-in identity changed while offline.
     */
    fun belongsToActiveUser(itemOwnerUid: String, activeUid: String): Boolean {
        val cleanActive = activeUid.trim()
        if (cleanActive.isBlank()) return false
        val cleanOwner = itemOwnerUid.trim()
        return cleanOwner.isEmpty() || cleanOwner == cleanActive
    }

    fun isPermanentAuthOrPermissionCode(codeName: String): Boolean {
        val upper = codeName.trim().uppercase()
        return upper == "UNAUTHENTICATED" ||
            upper == "PERMISSION_DENIED" ||
            upper == "42501" ||
            upper == "PGRST301" ||
            upper == "PGRST303"
    }

    fun isPermanentAuthOrPermissionFailure(error: Throwable): Boolean {
        val causes = generateSequence(error) { it.cause }.toList()
        if (causes.any {
                it is SupabaseAuthRequiredException ||
                    it is SupabaseSessionExpiredException ||
                    it is SupabasePermissionException
            }
        ) {
            return true
        }
        if (SafeHerSupabaseClient.isPermissionDenied(error) ||
            SafeHerSupabaseClient.isJwtExpiredOrUnauthorized(error)
        ) {
            return true
        }
        val msg = error.message.orEmpty().lowercase()
        return msg.contains("unauthenticated") ||
            msg.contains("permission_denied") ||
            msg.contains("permission denied") ||
            msg.contains("42501") ||
            msg.contains("token expired") ||
            msg.contains("user-token-expired") ||
            msg.contains("user-disabled")
    }

    suspend fun drainPendingSyncOperations(
        dao: SafeHerDao,
        cloudRepo: SafeHerCloudRepository,
        activeUid: String
    ): PendingQueueDrainReport {
        val pendingOps = dao.getPendingSyncOperationsForUser(activeUid)
            .filter { belongsToActiveUser(it.ownerUid, activeUid) }
        if (pendingOps.isEmpty()) return PendingQueueDrainReport()

        var synced = 0
        var anyTransient = false
        var anyAuthFailure = false
        var lastError = ""

        for (op in pendingOps) {
            val result: Result<Unit> = runCatching {
                when (op.operationType) {
                    OP_USER_SETTINGS -> {
                        val row = SafeHerSupabaseClient.json.decodeFromString(UserSettingsRow.serializer(), op.payloadJson)
                        cloudRepo.upsertUserSettings(row.toDomain()).getOrThrow()
                    }
                    OP_SAVED_ROUTE_UPSERT -> {
                        val row = SafeHerSupabaseClient.json.decodeFromString(SavedRouteRow.serializer(), op.payloadJson)
                        cloudRepo.upsertSavedRoute(row.toDomain()).getOrThrow()
                    }
                    OP_SAVED_ROUTE_DELETE -> {
                        cloudRepo.deleteSavedRoute(op.targetRecordId).getOrThrow()
                    }
                    OP_USER_CONSENT -> {
                        val row = SafeHerSupabaseClient.json.decodeFromString(UserConsentRow.serializer(), op.payloadJson)
                        cloudRepo.upsertUserConsent(
                            consentType = row.consentType,
                            granted = row.granted,
                            policyVersion = row.policyVersion
                        ).getOrThrow()
                    }
                    OP_JOURNEY_LOCATION -> {
                        val row = SafeHerSupabaseClient.json.decodeFromString(JourneyLocationRow.serializer(), op.payloadJson)
                        cloudRepo.recordJourneyLocation(
                            journeyId = row.journeyId,
                            latitude = row.latitude,
                            longitude = row.longitude,
                            accuracyMeters = row.accuracyMeters.toFloat(),
                            speedMps = row.speedMps.toFloat(),
                            locationLabel = row.locationLabel,
                            source = row.source
                        ).getOrThrow()
                    }
                    else -> Unit
                }
            }
            if (result.isSuccess) {
                dao.deletePendingSyncOperation(op.id)
                synced++
            } else {
                val err = result.exceptionOrNull()
                if (err != null && isPermanentAuthOrPermissionFailure(err)) {
                    dao.markPendingSyncOperationError(op.id, "Sign in again to sync")
                    anyAuthFailure = true
                    lastError = "Sign in again to resume cloud sync."
                    break
                } else {
                    dao.markPendingSyncOperationError(op.id, err?.message?.take(120) ?: "Pending retry")
                    anyTransient = true
                    lastError = "Settings/route sync waiting for network."
                }
            }
        }
        return PendingQueueDrainReport(
            syncedCount = synced,
            anyTransientFailure = anyTransient,
            anyPermanentAuthFailure = anyAuthFailure,
            lastErrorMessage = lastError
        )
    }
}

/**
 * Best-effort Android WorkManager background worker that drains locally queued offline
 * SOS packets, encrypted evidence blobs/metadata, community incident reports, media attachments,
 * and pending settings/routes/consents to Supabase PostgreSQL & Storage once network returns.
 */
class SafeHerOfflineSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = OfflineSyncCoordinator.syncMutex.withLock {
        if (OfflineSyncCoordinator.simulatedOfflineMode) {
            Log.i(WORKER_TAG, "Background sync paused while Simulated Offline diagnostic mode is active.")
            return@withLock Result.retry()
        }
        val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        if (currentUser == null || currentUser.uid.isBlank()) {
            return@withLock Result.success()
        }
        val activeUid = currentUser.uid
        val prefsStore = SecurityPrefsStore(applicationContext)

        val tokenValid = runCatching {
            val tokenResult = currentUser.getIdToken(false).await()
            !tokenResult.token.isNullOrBlank()
        }.getOrElse { err ->
            if (OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                Log.w(WORKER_TAG, "Background sync halted: session expired or revoked.")
                prefsStore.recordSyncStatus(0L, "Sign in again to resume cloud sync.")
                return@withLock Result.failure()
            }
            Log.w(WORKER_TAG, "Token check deferred: ${err::class.java.simpleName}")
            prefsStore.recordSyncStatus(0L, "Waiting for stable network to verify session.")
            return@withLock if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
        if (!tokenValid) {
            return@withLock Result.failure()
        }

        val dao = SafeHerDatabase.getInstance(applicationContext).safeHerDao()
        val cloudRepo = SafeHerCloudRepository(applicationContext)
        val storageRepo = SafeHerStorageRepository(applicationContext)

        var anyTransientFailure = false
        var anyPermanentAuthFailure = false
        var lastErrorMsg = ""

        // 1. Sync unsynced offline SOS packets owned by the active Firebase user
        val allUnsyncedPackets = dao.getUnsyncedSosPackets()
        val diagnosticIds = allUnsyncedPackets
            .filter { it.triggerType == OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE }
            .map { it.packetId }
        if (diagnosticIds.isNotEmpty()) {
            dao.deleteSosPacketsBatch(diagnosticIds)
        }
        val pendingPackets = allUnsyncedPackets.filter {
            it.triggerType != OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE &&
                OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, activeUid)
        }
        if (pendingPackets.isNotEmpty()) {
            val activeItemsToSync = mutableListOf<OfflineIncidentBatchItem>()
            val alreadyClosedPacketIds = mutableListOf<String>()
            val packetsNeedingEvent = mutableListOf<OfflineSosPacketEntity>()

            for (pkt in pendingPackets) {
                val remoteStatus = cloudRepo.getEmergencyEventStatus(pkt.packetId)
                val resolution = OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                    serverStatus = remoteStatus,
                    localProposedStatus = "ACTIVE"
                )
                if (resolution == ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE) {
                    alreadyClosedPacketIds.add(pkt.packetId)
                } else {
                    activeItemsToSync.add(
                        OfflineIncidentBatchItem(
                            packetId = pkt.packetId,
                            triggerType = pkt.triggerType,
                            silentMode = pkt.silentMode,
                            latitude = pkt.latitude,
                            longitude = pkt.longitude,
                            locationLabel = pkt.locationLabel,
                            deliveryStatus = "SYNCED_CLOUD",
                            meshHops = pkt.hopCount.toLong(),
                            notes = "Background-synced offline SOS (transport=${pkt.transport}, peers=${pkt.relayedPeers})"
                        )
                    )
                    if (remoteStatus == null) {
                        packetsNeedingEvent.add(pkt)
                    }
                }
            }

            if (alreadyClosedPacketIds.isNotEmpty()) {
                dao.markSyncedBatch(packetIds = alreadyClosedPacketIds, evidenceIds = emptyList())
            }

            if (activeItemsToSync.isNotEmpty()) {
                cloudRepo.batchCreateIncidents(activeItemsToSync)
                    .onSuccess { syncedIds ->
                        var eventSyncFailed = false
                        for (pkt in packetsNeedingEvent) {
                            if (pkt.packetId !in syncedIds) continue
                            val hasValidCoords = !pkt.latitude.isNaN() && !pkt.longitude.isNaN() &&
                                pkt.latitude in -90.0..90.0 && pkt.longitude in -180.0..180.0 &&
                                !(pkt.latitude == 0.0 && pkt.longitude == 0.0)
                            val eventRes = cloudRepo.createEmergencyEvent(
                                incidentId = pkt.packetId,
                                emergencyType = if (pkt.triggerType.contains("DURESS", ignoreCase = true)) "DURESS" else "NORMAL",
                                latitude = if (hasValidCoords) pkt.latitude else 0.0,
                                longitude = if (hasValidCoords) pkt.longitude else 0.0,
                                locationLabel = pkt.locationLabel,
                                locationAvailable = hasValidCoords,
                                locationAccuracyMeters = -1f,
                                relayStatus = "SYNCED",
                                lifecycleStatus = "CREATED"
                            )
                            if (eventRes.isFailure) {
                                val err = eventRes.exceptionOrNull()
                                if (err != null && OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                                    anyPermanentAuthFailure = true
                                    lastErrorMsg = "Sign in again to sync emergency alerts."
                                } else {
                                    anyTransientFailure = true
                                    lastErrorMsg = "Emergency dispatch sync pending retry."
                                }
                                eventSyncFailed = true
                            }
                        }
                        if (!eventSyncFailed) {
                            dao.markSyncedBatch(packetIds = syncedIds, evidenceIds = emptyList())
                        }
                    }
                    .onFailure { err ->
                        Log.w(WORKER_TAG, "Offline SOS sync deferred: ${err::class.java.simpleName}")
                        if (OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                            anyPermanentAuthFailure = true
                            lastErrorMsg = "Sign in again to sync emergency alerts."
                        } else {
                            anyTransientFailure = true
                            lastErrorMsg = "Offline SOS sync waiting for network."
                        }
                    }
            }
        }

        if (anyPermanentAuthFailure) {
            prefsStore.recordSyncStatus(0L, lastErrorMsg)
            return@withLock Result.failure()
        }

        // 2. Sync unsynced local encrypted evidence blobs via streaming/resumable Storage + media_metadata
        val pendingEvidence = dao.getUnsyncedEvidence()
            .filter { OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, activeUid) }
        if (pendingEvidence.isNotEmpty()) {
            val uploadedUrls = mutableMapOf<String, String>()
            val evBatch = pendingEvidence.map { ev ->
                var storageUrl = ev.storageUrl
                if (storageUrl.isBlank()) {
                    val encFile = File(ev.filePath)
                    if (encFile.exists() && encFile.length() in 13L..SafeHerStorageRepository.MAX_EVIDENCE_BLOB_BYTES.toLong()) {
                        when (val uploadRes = storageRepo.uploadSosEvidenceFile(ev.evidenceId, encFile, ev.fileName)) {
                            is AppResult.Success -> {
                                val uploaded = uploadRes.value
                                storageUrl = uploaded.storageRef
                                uploadedUrls[ev.evidenceId] = storageUrl
                                val medId = cloudRepo.recordMediaMetadata(
                                    mediaId = "med_${ev.evidenceId}",
                                    bucketId = uploaded.bucketId,
                                    storagePath = uploaded.storagePath,
                                    sanitizedFilename = ev.fileName,
                                    mimeType = uploaded.mimeType,
                                    fileExtension = uploaded.fileExtension,
                                    fileSizeBytes = uploaded.fileSizeBytes,
                                    mediaKind = "ENCRYPTED_EVIDENCE",
                                    checksumSha256 = ev.checksumSha256.ifBlank { uploaded.sha256Hex },
                                    durationSec = ev.durationSec.toInt(),
                                    encrypted = ev.encrypted,
                                    encryptionMode = ev.encryptionMode,
                                    linkedTable = "evidence_metadata",
                                    linkedRecordId = ev.evidenceId,
                                    latitude = ev.latitude,
                                    longitude = ev.longitude,
                                    locationLabel = ev.locationLabel,
                                    retentionPolicy = "EMERGENCY_LOCKED"
                                ).getOrNull()
                                if (!ev.incidentId.isNullOrBlank()) {
                                    cloudRepo.linkIncidentMedia(
                                        id = "imed_${ev.evidenceId}",
                                        sosIncidentId = ev.incidentId,
                                        mediaMetadataId = medId,
                                        mediaKind = when (ev.mediaType.uppercase()) {
                                            "VIDEO" -> "VIDEO"
                                            "AUDIO" -> "AUDIO"
                                            "PHOTO", "IMAGE" -> "IMAGE"
                                            else -> "DOCUMENT"
                                        },
                                        bucketId = uploaded.bucketId,
                                        storagePath = uploaded.storagePath,
                                        mimeType = uploaded.mimeType,
                                        fileSizeBytes = uploaded.fileSizeBytes,
                                        durationSec = ev.durationSec.toInt(),
                                        checksumSha256 = ev.checksumSha256,
                                        encrypted = ev.encrypted
                                    )
                                }
                            }
                            is AppResult.Failure -> {
                                anyTransientFailure = true
                                lastErrorMsg = "Encrypted evidence blob upload waiting for network."
                            }
                        }
                    }
                } else {
                    uploadedUrls[ev.evidenceId] = storageUrl
                }
                OfflineEvidenceBatchItem(
                    evidenceId = ev.evidenceId,
                    mediaType = ev.mediaType,
                    title = ev.title,
                    checksum = ev.checksumSha256,
                    latitude = ev.latitude,
                    longitude = ev.longitude,
                    locationLabel = ev.locationLabel,
                    localFileName = ev.fileName,
                    durationSec = ev.durationSec,
                    incidentId = ev.incidentId,
                    storageUrl = storageUrl,
                    fileSizeBytes = ev.fileSizeBytes,
                    encryptionMode = ev.encryptionMode,
                    pointCount = ev.pointCount
                )
            }
            cloudRepo.batchSyncEvidenceMetadata(evBatch)
                .onSuccess { syncedIds ->
                    syncedIds.forEach { id ->
                        val url = uploadedUrls[id].orEmpty()
                        if (url.isNotBlank()) {
                            dao.markEvidenceSyncedWithStorage(id, url)
                        } else {
                            dao.markEvidenceSynced(id)
                        }
                    }
                }
                .onFailure { err ->
                    Log.w(WORKER_TAG, "Offline evidence sync deferred: ${err::class.java.simpleName}")
                    if (OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                        anyPermanentAuthFailure = true
                        lastErrorMsg = "Sign in again to sync evidence metadata."
                    } else {
                        anyTransientFailure = true
                        lastErrorMsg = "Evidence metadata sync waiting for network."
                    }
                }
        }

        if (anyPermanentAuthFailure) {
            prefsStore.recordSyncStatus(0L, lastErrorMsg)
            return@withLock Result.failure()
        }

        // 3. Sync unsynced offline community/incident reports + optional queued media attachments
        val pendingReports = dao.getUnsyncedCommunityReports()
            .filter { OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, activeUid) }
        for (report in pendingReports) {
            val hasValidCoords = !report.latitude.isNaN() && !report.longitude.isNaN() &&
                report.latitude in -90.0..90.0 && report.longitude in -180.0..180.0 &&
                !(report.latitude == 0.0 && report.longitude == 0.0)

            var uploadedMediaUrl = ""
            var uploadedMediaResult: com.example.data.cloud.UploadedMediaResult? = null
            if (report.localMediaUri.isNotBlank()) {
                val parsedUri = runCatching { Uri.parse(report.localMediaUri) }.getOrNull()
                if (parsedUri != null) {
                    val uploadRes = if (report.mediaIsVideo) {
                        storageRepo.uploadIncidentVideo(report.reportId, parsedUri)
                    } else {
                        storageRepo.uploadIncidentImage(report.reportId, parsedUri)
                    }
                    when (uploadRes) {
                        is AppResult.Success -> {
                            uploadedMediaResult = uploadRes.value
                            uploadedMediaUrl = uploadRes.value.signedUrl ?: uploadRes.value.storageRef
                        }
                        is AppResult.Failure -> {
                            dao.markCommunityReportSyncError(
                                reportId = report.reportId,
                                error = uploadRes.error.userMessage.take(120)
                            )
                            anyTransientFailure = true
                            lastErrorMsg = "Queued report media upload deferred."
                            continue
                        }
                    }
                }
            }

            cloudRepo.submitCommunityReport(
                anonymous = report.anonymous,
                reporterLabel = report.reporterLabel,
                category = report.category,
                severity = report.severity,
                locationLabel = report.locationLabel,
                mapX = report.mapX,
                mapY = report.mapY,
                latitude = if (hasValidCoords) report.latitude else 0.0,
                longitude = if (hasValidCoords) report.longitude else 0.0,
                hasRealCoordinates = hasValidCoords,
                description = report.description,
                hasEvidencePhoto = report.hasEvidencePhoto || uploadedMediaUrl.isNotBlank(),
                documentId = report.reportId,
                mediaUrl = uploadedMediaUrl
            ).onSuccess {
                dao.markCommunityReportSynced(report.reportId)
                val uploaded = uploadedMediaResult
                if (uploaded != null) {
                    val incReportId = cloudRepo.createIncidentReport(
                        reportId = "inc_${report.reportId}",
                        communityReportId = report.reportId,
                        reportType = "UNSAFE_AREA",
                        category = report.category,
                        severity = report.severity,
                        title = report.category.replace('_', ' '),
                        description = report.description,
                        latitude = if (hasValidCoords) report.latitude else 0.0,
                        longitude = if (hasValidCoords) report.longitude else 0.0,
                        locationLabel = report.locationLabel,
                        anonymous = report.anonymous,
                        visibility = "COMMUNITY"
                    ).getOrNull()
                    val medId = cloudRepo.recordMediaMetadata(
                        mediaId = "med_${report.reportId}",
                        bucketId = uploaded.bucketId,
                        storagePath = uploaded.storagePath,
                        sanitizedFilename = File(uploaded.storagePath).name,
                        mimeType = uploaded.mimeType,
                        fileExtension = uploaded.fileExtension,
                        fileSizeBytes = uploaded.fileSizeBytes,
                        mediaKind = if (report.mediaIsVideo) "VIDEO" else "IMAGE",
                        checksumSha256 = uploaded.sha256Hex,
                        linkedTable = "incident_reports",
                        linkedRecordId = incReportId ?: report.reportId,
                        latitude = if (hasValidCoords) report.latitude else 0.0,
                        longitude = if (hasValidCoords) report.longitude else 0.0,
                        locationLabel = report.locationLabel
                    ).getOrNull()
                    cloudRepo.linkIncidentMedia(
                        id = "imed_${report.reportId}",
                        incidentReportId = incReportId,
                        mediaMetadataId = medId,
                        mediaKind = if (report.mediaIsVideo) "VIDEO" else "IMAGE",
                        bucketId = uploaded.bucketId,
                        storagePath = uploaded.storagePath,
                        mimeType = uploaded.mimeType,
                        fileSizeBytes = uploaded.fileSizeBytes,
                        checksumSha256 = uploaded.sha256Hex
                    )
                }
            }.onFailure { err ->
                Log.w(WORKER_TAG, "Offline report sync deferred: ${err::class.java.simpleName}")
                val isAuthErr = OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)
                dao.markCommunityReportSyncError(
                    reportId = report.reportId,
                    error = if (isAuthErr) "Sign in again to sync" else "Pending network retry"
                )
                if (isAuthErr) {
                    anyPermanentAuthFailure = true
                    lastErrorMsg = "Sign in again to sync community reports."
                } else {
                    anyTransientFailure = true
                    lastErrorMsg = "Community report sync waiting for network."
                }
            }
            if (anyPermanentAuthFailure) break
        }

        if (anyPermanentAuthFailure) {
            prefsStore.recordSyncStatus(0L, lastErrorMsg)
            return@withLock Result.failure()
        }

        // 4. Drain pending settings, saved routes, consents, and journey location breadcrumbs
        val queueDrain = OfflineSyncCoordinator.drainPendingSyncOperations(dao, cloudRepo, activeUid)
        if (queueDrain.anyPermanentAuthFailure) {
            prefsStore.recordSyncStatus(0L, queueDrain.lastErrorMessage)
            return@withLock Result.failure()
        }
        if (queueDrain.anyTransientFailure) {
            anyTransientFailure = true
            lastErrorMsg = queueDrain.lastErrorMessage
        }

        if (!anyPermanentAuthFailure && !anyTransientFailure) {
            prefsStore.recordSyncStatus(System.currentTimeMillis(), "")
        } else if (lastErrorMsg.isNotBlank()) {
            prefsStore.recordSyncStatus(0L, lastErrorMsg)
        }

        when {
            anyPermanentAuthFailure -> Result.failure()
            anyTransientFailure && runAttemptCount < 4 -> Result.retry()
            anyTransientFailure -> Result.failure()
            else -> Result.success()
        }
    }
}

object OfflineSyncScheduler {
    private const val UNIQUE_WORK_NAME = "safeher_offline_queue_sync"

    fun enqueueWhenConnected(context: Context) {
        runCatching {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val request = OneTimeWorkRequestBuilder<SafeHerOfflineSyncWorker>()
                .setConstraints(constraints)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context.applicationContext)
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.KEEP, request)
        }.onFailure { err ->
            Log.w(WORKER_TAG, "WorkManager schedule warning: ${err::class.java.simpleName}")
        }
    }

    fun cancelAll(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(UNIQUE_WORK_NAME)
        }.onFailure { err ->
            Log.w(WORKER_TAG, "WorkManager cancel warning: ${err::class.java.simpleName}")
        }
    }
}
