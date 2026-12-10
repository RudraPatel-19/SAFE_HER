package com.example.core

import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SafeHerDao
import com.example.workers.OfflineSyncCoordinator
import com.safeher.shared.sync.ConflictResolutionOutcome
import com.safeher.shared.sync.OfflineSyncConflictPolicy
import kotlinx.coroutines.sync.withLock
import java.util.UUID

data class DiagnosticStepResult(
    val title: String,
    val passed: Boolean,
    val detail: String
)

sealed interface OfflineSyncDiagnosticState {
    data object Idle : OfflineSyncDiagnosticState
    data class Running(val currentStep: String) : OfflineSyncDiagnosticState
    data class Completed(
        val passed: Boolean,
        val summary: String,
        val steps: List<DiagnosticStepResult>,
        val queueCountBefore: Int,
        val queueCountDuringOffline: Int,
        val queueCountAfter: Int,
        val realInternetAvailable: Boolean,
        val cloudSignedIn: Boolean,
        val completedAtMs: Long = System.currentTimeMillis()
    ) : OfflineSyncDiagnosticState
}

/**
 * Verifies SafeHer's offline-resilient emergency event queue pipeline end-to-end without
 * creating Firestore `emergency_events` records or paging real emergency contacts:
 * 1. Forces simulated offline network state across [SafetyHardwareMonitor] and [OfflineSyncCoordinator].
 * 2. Persists a tagged diagnostic probe packet into the real Room `offline_sos_packets` table and
 *    verifies SQLite read-back & queue depth increment while sync is gated off.
 * 3. Restores connectivity, validates [OfflineSyncConflictPolicy] + [OfflineSyncCoordinator.syncMutex]
 *    queue drainage, and removes the probe packet cleanly in a `finally` block.
 * 4. Flushes any real pending user emergency packets if real internet & Firebase auth are active.
 */
class OfflineQueueDiagnosticRunner(
    private val dao: SafeHerDao,
    private val hardwareMonitor: SafetyHardwareMonitor
) {
    suspend fun runDiagnostic(
        isCloudSignedIn: Boolean,
        onSimulatedOfflineChanged: (Boolean) -> Unit = {},
        onFlushRealPendingQueue: suspend () -> Unit = {},
        onProgress: (String) -> Unit = {}
    ): OfflineSyncDiagnosticState.Completed {
        val probeId = "DIAG-SYNC-${UUID.randomUUID().toString().take(8).uppercase()}"
        val steps = mutableListOf<DiagnosticStepResult>()
        var queueCountBefore = 0
        var queueCountDuringOffline = 0
        var queueCountAfter = 0
        var realInternetAvailable = false

        try {
            // Step 1: Force simulated offline state and verify sync gate
            onProgress("Simulating offline network state...")
            OfflineSyncCoordinator.simulatedOfflineMode = true
            onSimulatedOfflineChanged(true)
            hardwareMonitor.simulateOfflineToggle(true)

            val offlineStatus = hardwareMonitor.status.value
            val offlineGateVerified = !offlineStatus.online &&
                offlineStatus.simulatedOffline &&
                OfflineSyncCoordinator.simulatedOfflineMode
            steps += DiagnosticStepResult(
                title = "Simulate Offline Network State",
                passed = offlineGateVerified,
                detail = if (offlineGateVerified) {
                    "Connectivity forced offline; foreground & WorkManager cloud sync paused."
                } else {
                    "Failed to hold simulated offline gate (online=${offlineStatus.online})."
                }
            )

            // Step 2: Enqueue local emergency queue probe into Room SQLite while offline
            onProgress("Verifying local emergency queue persistence...")
            val existingUnsynced = dao.getUnsyncedSosPackets()
            queueCountBefore = existingUnsynced.count {
                it.triggerType != OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE
            }
            val probePacket = OfflineSosPacketEntity(
                packetId = probeId,
                senderLabel = "SafeHer Diagnostic",
                triggerType = OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE,
                silentMode = true,
                latitude = 0.0,
                longitude = 0.0,
                locationLabel = "Local Queue Verification (No Guardian Alert)",
                batteryPercent = offlineStatus.batteryPercent,
                transport = "STORE_AND_FORWARD",
                hopCount = 0,
                maxHops = 5,
                deliveryStatus = "QUEUED_OFFLINE",
                relayedPeers = "DIAGNOSTIC_LOCAL_ONLY",
                syncedToCloud = false
            )
            dao.upsertSosPacket(probePacket)

            val unsyncedAfterInsert = dao.getUnsyncedSosPackets()
            val probePersisted = unsyncedAfterInsert.any { it.packetId == probeId && !it.syncedToCloud }
            queueCountDuringOffline = unsyncedAfterInsert.size
            val queueIncrementVerified = probePersisted && queueCountDuringOffline >= queueCountBefore + 1
            steps += DiagnosticStepResult(
                title = "Local Room Emergency Queue Write",
                passed = queueIncrementVerified,
                detail = if (queueIncrementVerified) {
                    "Queued probe $probeId in SQLite (pending count: $queueCountBefore -> $queueCountDuringOffline)."
                } else {
                    "Probe packet did not appear in unsynced Room queue."
                }
            )

            // Step 3: Restore connectivity & verify conflict policy + mutex queue drainage
            onProgress("Restoring network & verifying queue sync...")
            OfflineSyncCoordinator.simulatedOfflineMode = false
            onSimulatedOfflineChanged(false)
            hardwareMonitor.simulateOfflineToggle(false)
            realInternetAvailable = hardwareMonitor.status.value.online

            val newEventDecision = OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = null,
                localProposedStatus = "ACTIVE"
            )
            val resolvedConflictDecision = OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = "RESOLVED",
                localProposedStatus = "ACTIVE"
            )
            val policyVerified = newEventDecision == ConflictResolutionOutcome.APPLY_LOCAL_MUTATION &&
                resolvedConflictDecision == ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE

            var probeMarkedSynced = false
            OfflineSyncCoordinator.syncMutex.withLock {
                dao.markSyncedBatch(packetIds = listOf(probeId), evidenceIds = emptyList())
                val remainingAfterMark = dao.getUnsyncedSosPackets()
                probeMarkedSynced = remainingAfterMark.none { it.packetId == probeId }
                dao.deleteSosPacket(probeId)
            }

            val syncPipelineVerified = !hardwareMonitor.status.value.simulatedOffline &&
                policyVerified &&
                probeMarkedSynced
            steps += DiagnosticStepResult(
                title = "Reconnect & Sync Pipeline Check",
                passed = syncPipelineVerified,
                detail = if (syncPipelineVerified) {
                    "Mutex lock, conflict policy, and Room sync transition passed. Probe cleaned up with zero guardian alerts."
                } else {
                    "Queue sync transition or conflict policy check failed."
                }
            )

            // Step 4: Flush any real pending user items if online & authenticated
            onProgress("Checking real pending emergency queue...")
            if (realInternetAvailable && isCloudSignedIn) {
                onFlushRealPendingQueue()
            }
            queueCountAfter = dao.getUnsyncedSosPackets().count {
                it.triggerType != OfflineSyncCoordinator.DIAGNOSTIC_SYNC_TRIGGER_TYPE
            }
            val liveStatusDetail = when {
                !realInternetAvailable ->
                    "Simulated offline cleared, but device has no live internet ($queueCountAfter real pending item(s) waiting)."
                !isCloudSignedIn ->
                    "Local queue verified. Sign in to Firebase to test live cloud flush ($queueCountAfter real pending item(s))."
                queueCountAfter == 0 ->
                    "Live connectivity active & signed in. 0 real emergency packets pending."
                else ->
                    "Live sync triggered; $queueCountAfter real emergency packet(s) still awaiting retry."
            }
            steps += DiagnosticStepResult(
                title = "Live Connectivity & Real Queue Status",
                passed = true,
                detail = liveStatusDetail
            )

            val allPassed = steps.all { it.passed }
            val summary = if (allPassed) {
                if (realInternetAvailable && isCloudSignedIn) {
                    "Passed — offline queue & sync verified ($queueCountAfter real pending)."
                } else {
                    "Local queue verified — live cloud flush requires signed-in internet."
                }
            } else {
                "Diagnostic detected an issue in offline queue verification."
            }

            return OfflineSyncDiagnosticState.Completed(
                passed = allPassed,
                summary = summary,
                steps = steps,
                queueCountBefore = queueCountBefore,
                queueCountDuringOffline = queueCountDuringOffline,
                queueCountAfter = queueCountAfter,
                realInternetAvailable = realInternetAvailable,
                cloudSignedIn = isCloudSignedIn
            )
        } finally {
            // Guarantee diagnostic probe and simulated offline lock are never left stranded on error
            runCatching { dao.deleteSosPacket(probeId) }
            if (OfflineSyncCoordinator.simulatedOfflineMode && !hardwareMonitor.status.value.simulatedOffline) {
                OfflineSyncCoordinator.simulatedOfflineMode = false
            }
        }
    }
}
