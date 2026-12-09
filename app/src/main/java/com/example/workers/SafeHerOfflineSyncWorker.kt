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
import java.util.concurrent.TimeUnit

private const val WORKER_TAG = "SafeHerOfflineSyncWorker"

/**
 * Reliable Android WorkManager background worker that drains locally queued offline
 * SOS packets, encrypted evidence metadata, and community incident reports to Cloud
 * Firestore once network connectivity is restored.
 *
 * Marks items synced ONLY after Firestore confirms write success; retries with
 * exponential backoff on transient failures.
 */
class SafeHerOfflineSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val currentUser = Firebase.auth.currentUser
        if (currentUser == null || currentUser.uid.isBlank()) {
            // No authenticated Firebase session (e.g., Local Offline Mode); wait until user signs in
            return Result.success()
        }

        val dao = SafeHerDatabase.getInstance(applicationContext).safeHerDao()
        val cloudRepo = SafeHerCloudRepository(applicationContext)

        var anyFailure = false

        // 1. Sync unsynced offline SOS packets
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
                    anyFailure = true
                }
        }

        // 2. Sync unsynced local encrypted evidence metadata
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
                    anyFailure = true
                }
        }

        // 3. Sync unsynced offline community incident reports
        val pendingReports = dao.getUnsyncedCommunityReports()
        pendingReports.forEach { report ->
            cloudRepo.submitCommunityReport(
                anonymous = report.anonymous,
                reporterLabel = report.reporterLabel,
                category = report.category,
                severity = report.severity,
                locationLabel = report.locationLabel,
                mapX = report.mapX,
                mapY = report.mapY,
                description = report.description,
                hasEvidencePhoto = report.hasEvidencePhoto
            ).onSuccess {
                dao.markCommunityReportSynced(report.reportId)
            }.onFailure { err ->
                Log.w(WORKER_TAG, "Offline report sync deferred: ${err::class.java.simpleName}")
                dao.markCommunityReportSyncError(
                    reportId = report.reportId,
                    error = err.message?.take(120) ?: "Pending network retry"
                )
                anyFailure = true
            }
        }

        return if (anyFailure && runAttemptCount < 4) {
            Result.retry()
        } else {
            Result.success()
        }
    }
}

object OfflineSyncScheduler {
    private const val UNIQUE_WORK_NAME = "safeher_offline_queue_sync"

    /**
     * Enqueues a network-constrained WorkManager job so queued offline SOS alerts
     * and incident reports automatically synchronize when connectivity returns.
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
                .enqueueUniqueWork(UNIQUE_WORK_NAME, ExistingWorkPolicy.REPLACE, request)
        }.onFailure { err ->
            Log.w(WORKER_TAG, "WorkManager schedule warning: ${err::class.java.simpleName}")
        }
    }
}
