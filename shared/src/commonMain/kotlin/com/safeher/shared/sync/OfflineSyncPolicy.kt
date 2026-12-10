package com.safeher.shared.sync

import com.safeher.shared.emergency.EmergencyLifecycleStatus

/**
 * Deterministic offline-first conflict-resolution policies shared across Android and iOS.
 *
 * Core invariants:
 * - Server authorization is always authoritative.
 * - A resolved or cancelled emergency / journey / assistance request is NEVER silently reopened by stale offline data.
 * - Newer server timestamps win over older offline edits unless the local operation is an additive idempotent create.
 */
enum class ConflictResolutionOutcome {
    APPLY_LOCAL_MUTATION,
    KEEP_SERVER_AUTHORITATIVE,
    DISCARD_STALE_LOCAL
}

enum class SyncConnectivityState(val label: String) {
    ONLINE("Online"),
    OFFLINE("Offline"),
    SYNCHRONIZING("Synchronizing"),
    SYNC_FAILED("Sync Failed")
}

object OfflineSyncConflictPolicy {

    private val TERMINAL_EMERGENCY_STATUSES = setOf("RESOLVED", "CANCELLED")
    private val TERMINAL_ASSISTANCE_STATUSES = setOf("DECLINED", "RESOLVED", "CANCELLED")

    fun resolveEmergencyStatusConflict(
        serverStatus: String?,
        localProposedStatus: String,
        serverLifecycle: EmergencyLifecycleStatus? = null,
        localProposedLifecycle: EmergencyLifecycleStatus? = null
    ): ConflictResolutionOutcome {
        val srv = serverStatus?.trim()?.uppercase().orEmpty()
        if (srv in TERMINAL_EMERGENCY_STATUSES) {
            return ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE
        }
        if (serverLifecycle != null && localProposedLifecycle != null) {
            if (!EmergencyLifecycleStatus.isValidTransition(serverLifecycle, localProposedLifecycle)) {
                return ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE
            }
        }
        val loc = localProposedStatus.trim().uppercase()
        if (srv == loc) return ConflictResolutionOutcome.DISCARD_STALE_LOCAL
        return ConflictResolutionOutcome.APPLY_LOCAL_MUTATION
    }

    fun resolveAssistanceRequestConflict(
        serverStatus: String?,
        localProposedStatus: String
    ): ConflictResolutionOutcome {
        val srv = serverStatus?.trim()?.uppercase().orEmpty()
        if (srv in TERMINAL_ASSISTANCE_STATUSES) {
            return ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE
        }
        val loc = localProposedStatus.trim().uppercase()
        if (srv == loc) return ConflictResolutionOutcome.DISCARD_STALE_LOCAL
        return ConflictResolutionOutcome.APPLY_LOCAL_MUTATION
    }

    fun resolveTimestampedProfileConflict(
        serverUpdatedAtMs: Long,
        localMutationCreatedAtMs: Long
    ): ConflictResolutionOutcome {
        return if (serverUpdatedAtMs > localMutationCreatedAtMs) {
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE
        } else {
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION
        }
    }

    fun resolveCommunityReportConflict(
        serverExists: Boolean,
        serverStatus: String?
    ): ConflictResolutionOutcome {
        if (!serverExists) return ConflictResolutionOutcome.APPLY_LOCAL_MUTATION
        if (serverStatus?.equals("RESOLVED", ignoreCase = true) == true) {
            return ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE
        }
        // Idempotent offline report create already exists on server -> do not duplicate or clobber
        return ConflictResolutionOutcome.DISCARD_STALE_LOCAL
    }

    fun resolveLocationShareConflict(
        serverActive: Boolean,
        serverExpiresAtMs: Long,
        nowMs: Long
    ): ConflictResolutionOutcome {
        if (!serverActive || serverExpiresAtMs <= nowMs) {
            return ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE
        }
        return ConflictResolutionOutcome.APPLY_LOCAL_MUTATION
    }

    /**
     * Exponential backoff delay (seconds) capped at 15 minutes for offline retry queues.
     */
    fun computeBackoffDelaySeconds(attemptNumber: Int): Long {
        val safeAttempt = attemptNumber.coerceIn(0, 6)
        val seconds = 15L * (1L shl safeAttempt)
        return seconds.coerceAtMost(900L)
    }
}
