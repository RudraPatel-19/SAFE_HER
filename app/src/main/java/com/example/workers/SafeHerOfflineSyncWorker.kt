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
import com.example.data.local.SafeHerDatabase
import com.example.data.local.SecurityPrefsStore
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SupabaseAuthRequiredException
import com.example.data.supabase.SupabasePermissionException
import com.example.data.supabase.SupabaseSessionExpiredException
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

/**
 * Shared process-wide synchronization lock preventing foreground [SafeHerViewModel]
 * reconnect sync and background [SafeHerOfflineSyncWorker] from racing on the same
 * unsynced Room rows.
 */
object OfflineSyncCoordinator {
    val syncMutex: Mutex = Mutex()

    /**
     * Diagnostic-only gate set when the user enables Simulated Offline Mode in Settings.
     * Prevents background WorkManager jobs from prematurely syncing queued packets while
     * the device still has real Wi-Fi/cellular connectivity.
     */
    @Volatile
    var simulatedOfflineMode: Boolean = false

    const val DIAGNOSTIC_SYNC_TRIGGER_TYPE: String = "DIAGNOSTIC_SYNC_PROBE"

    fun isPermanentAuthOrPermissionCode(codeName: String): Boolean {
        val upper = codeName.trim().uppercase()
        return upper == "UNAUTHENTICATED" ||
            upper == "PERMISSION_DENIED" ||
            upper == "42501" ||
            upper == "PGRST301" ||
            upper == "PGRST303"
    }

    /**
     * Classifies whether a cloud sync error represents an expired/revoked session or
     * RLS permission error that should stop background retries immediately rather than
     * looping under exponential backoff.
     */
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
}

/**
 * Best-effort Android WorkManager background worker that drains locally queued offline
 * SOS packets, encrypted evidence metadata, and community incident reports (including queued
 * media attachments) to Cloud Firestore/Storage once network connectivity is restored.
 *
 * Uses deterministic document IDs, [OfflineSyncConflictPolicy], and [OfflineSyncCoordinator.syncMutex]
 * so retries never create duplicates or reopen resolved emergencies, verifies the Firebase Auth token
 * before writing, and marks items synced ONLY after cloud confirmation.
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

        val prefsStore = SecurityPrefsStore(applicationContext)

        // Verify the cached Firebase Auth session token is still valid before attempting writes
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

        // 1. Sync unsynced offline SOS packets (conflict-safe + triggers emergency_events push fan-out).
        // Defense-in-depth: never sync diagnostic probe packets to Firestore emergency_events.
        val allUnsyncedPackets = dao.getUnsyncedSosPackets()
        val diagnosticIds = allUnsyncedPackets
            .filter { it.triggerType == OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE }
            .map { it.packetId }
        if (diagnosticIds.isNotEmpty()) {
            dao.deleteSosPacketsBatch(diagnosticIds)
        }
        val pendingPackets = allUnsyncedPackets.filterNot {
            it.triggerType == OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE
        }
        if (pendingPackets.isNotEmpty()) {
            val activeItemsToSync = mutableListOf<OfflineIncidentBatchItem>()
            val alreadyClosedPacketIds = mutableListOf<String>()
            val packetsNeedingEvent = mutableListOf<com.example.data.local.OfflineSosPacketEntity>()

            for (pkt in pendingPackets) {
                val remoteStatus = cloudRepo.getEmergencyEventStatus(pkt.packetId)
                val resolution = OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                    serverStatus = remoteStatus,
                    localProposedStatus = "ACTIVE"
                )
                if (resolution == ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE) {
                    // Server already marks this SOS RESOLVED/CANCELLED; never silently reopen it.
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
                        // Also create top-level emergency_events docs so Cloud Functions notify guardians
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

        // 2. Sync unsynced local encrypted evidence blobs (Storage) + metadata (Firestore)
        val pendingEvidence = dao.getUnsyncedEvidence()
        if (pendingEvidence.isNotEmpty()) {
            val uploadedUrls = mutableMapOf<String, String>()
            val evBatch = pendingEvidence.map { ev ->
                var storageUrl = ev.storageUrl
                if (storageUrl.isBlank()) {
                    val encFile = File(ev.filePath)
                    if (encFile.exists() && encFile.length() in 13L..SafeHerStorageRepository.MAX_EVIDENCE_BLOB_BYTES.toLong()) {
                        val encBytes = runCatching { encFile.readBytes() }.getOrNull()
                        if (encBytes != null) {
                            when (val uploadRes = storageRepo.uploadEncryptedEvidenceBlob(ev.evidenceId, ev.fileName, encBytes)) {
                                is AppResult.Success -> {
                                    storageUrl = uploadRes.value
                                    uploadedUrls[ev.evidenceId] = storageUrl
                                }
                                is AppResult.Failure -> {
                                    anyTransientFailure = true
                                    lastErrorMsg = "Encrypted evidence blob upload waiting for network."
                                }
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

        // 3. Sync unsynced offline community incident reports + optional queued media attachments
        val pendingReports = dao.getUnsyncedCommunityReports()
        for (report in pendingReports) {
            val hasValidCoords = !report.latitude.isNaN() && !report.longitude.isNaN() &&
                report.latitude in -90.0..90.0 && report.longitude in -180.0..180.0 &&
                !(report.latitude == 0.0 && report.longitude == 0.0)

            var uploadedMediaUrl = ""
            if (report.localMediaUri.isNotBlank()) {
                val parsedUri = runCatching { Uri.parse(report.localMediaUri) }.getOrNull()
                if (parsedUri != null) {
                    when (val uploadRes = storageRepo.uploadCommunityReportMedia(report.reportId, parsedUri, report.mediaIsVideo)) {
                        is AppResult.Success -> uploadedMediaUrl = uploadRes.value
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

    /**
     * Enqueues a network-constrained WorkManager job so queued offline SOS alerts
     * and incident reports synchronize on a best-effort basis when connectivity returns.
     */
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

    /**
     * Cancels any pending offline sync work (called during sign-out or account deletion).
     */
    fun cancelAll(context: Context) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(UNIQUE_WORK_NAME)
        }.onFailure { err ->
            Log.w(WORKER_TAG, "WorkManager cancel warning: ${err::class.java.simpleName}")
        }
    }
}
