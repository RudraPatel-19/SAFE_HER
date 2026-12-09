package com.example.workers

import android.content.Context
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
import com.example.data.local.SafeHerDatabase
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

private const val WORKER_TAG = "SafeHerOfflineSyncWorker"

/**
 * Shared process-wide synchronization lock preventing foreground [SafeHerViewModel]
 * reconnect sync and background [SafeHerOfflineSyncWorker] from racing on the same
 * unsynced Room rows.
 */
object OfflineSyncCoordinator {
    val syncMutex: Mutex = Mutex()

    fun isPermanentAuthOrPermissionCode(codeName: String): Boolean {
        val upper = codeName.trim().uppercase()
        return upper == "UNAUTHENTICATED" || upper == "PERMISSION_DENIED"
    }

    /**
     * Classifies whether a cloud sync error represents an expired/revoked session or
     * permission error that should stop background retries immediately rather than
     * looping under exponential backoff.
     */
    fun isPermanentAuthOrPermissionFailure(error: Throwable): Boolean {
        val root = generateSequence(error) { it.cause }.firstOrNull {
            it is FirebaseFirestoreException
        } as? FirebaseFirestoreException
        if (root != null) {
            return isPermanentAuthOrPermissionCode(root.code.name)
        }
        val msg = error.message.orEmpty().lowercase()
        return msg.contains("unauthenticated") ||
            msg.contains("permission_denied") ||
            msg.contains("permission denied") ||
            msg.contains("token expired") ||
            msg.contains("user-token-expired") ||
            msg.contains("user-disabled")
    }
}

/**
 * Best-effort Android WorkManager background worker that drains locally queued offline
 * SOS packets, encrypted evidence metadata, and community incident reports to Cloud
 * Firestore once network connectivity is restored.
 *
 * Uses deterministic document IDs and [OfflineSyncCoordinator.syncMutex] so retries
 * never create duplicate Firestore documents, verifies the Firebase Auth token before
 * writing, stops retrying immediately on expired/revoked sessions, and marks items synced
 * ONLY after Firestore confirms write success.
 */
class SafeHerOfflineSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = OfflineSyncCoordinator.syncMutex.withLock {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null || currentUser.uid.isBlank()) {
            // No authenticated Firebase session (e.g., Local Offline Mode); wait until user signs in
            return@withLock Result.success()
        }

        // Verify the cached Firebase Auth session token is still valid before attempting writes
        val tokenValid = runCatching {
            val tokenResult = currentUser.getIdToken(false).await()
            !tokenResult.token.isNullOrBlank()
        }.getOrElse { err ->
            if (OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                Log.w(WORKER_TAG, "Background sync halted: session expired or revoked.")
                return@withLock Result.failure()
            }
            // Transient network error while validating token; retry with backoff
            Log.w(WORKER_TAG, "Token check deferred: ${err::class.java.simpleName}")
            return@withLock if (runAttemptCount < 4) Result.retry() else Result.failure()
        }
        if (!tokenValid) {
            return@withLock Result.failure()
        }

        val dao = SafeHerDatabase.getInstance(applicationContext).safeHerDao()
        val cloudRepo = SafeHerCloudRepository(applicationContext)

        var anyTransientFailure = false
        var anyPermanentAuthFailure = false

        // 1. Sync unsynced offline SOS packets (idempotent by packetId)
        val pendingPackets = dao.getUnsyncedSosPackets()
        if (pendingPackets.isNotEmpty()) {
            val batchItems = pendingPackets.map { pkt ->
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
            }
            cloudRepo.batchCreateIncidents(batchItems)
                .onSuccess { syncedIds ->
                    dao.markSyncedBatch(packetIds = syncedIds, evidenceIds = emptyList())
                }
                .onFailure { err ->
                    Log.w(WORKER_TAG, "Offline SOS sync deferred: ${err::class.java.simpleName}")
                    if (OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                        anyPermanentAuthFailure = true
                    } else {
                        anyTransientFailure = true
                    }
                }
        }

        if (anyPermanentAuthFailure) {
            return@withLock Result.failure()
        }

        // 2. Sync unsynced local encrypted evidence metadata (idempotent by evidenceId)
        val pendingEvidence = dao.getUnsyncedEvidence()
        if (pendingEvidence.isNotEmpty()) {
            val evBatch = pendingEvidence.map { ev ->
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
                    incidentId = ev.incidentId
                )
            }
            cloudRepo.batchSyncEvidenceMetadata(evBatch)
                .onSuccess { syncedIds ->
                    dao.markSyncedBatch(packetIds = emptyList(), evidenceIds = syncedIds)
                }
                .onFailure { err ->
                    Log.w(WORKER_TAG, "Offline evidence sync deferred: ${err::class.java.simpleName}")
                    if (OfflineSyncCoordinator.isPermanentAuthOrPermissionFailure(err)) {
                        anyPermanentAuthFailure = true
                    } else {
                        anyTransientFailure = true
                    }
                }
        }

        if (anyPermanentAuthFailure) {
            return@withLock Result.failure()
        }

        // 3. Sync unsynced offline community incident reports (idempotent by reportId)
        val pendingReports = dao.getUnsyncedCommunityReports()
        for (report in pendingReports) {
            val hasValidCoords = !report.latitude.isNaN() && !report.longitude.isNaN() &&
                report.latitude in -90.0..90.0 && report.longitude in -180.0..180.0 &&
                !(report.latitude == 0.0 && report.longitude == 0.0)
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
                hasEvidencePhoto = report.hasEvidencePhoto,
                documentId = report.reportId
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
                } else {
                    anyTransientFailure = true
                }
            }
            if (anyPermanentAuthFailure) break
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
