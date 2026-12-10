package com.safeher.shared

import com.safeher.shared.emergency.EmergencyLifecycleStatus
import com.safeher.shared.emergency.OfflineSosDeliveryStage
import com.safeher.shared.firebase.FirebaseSchemaContract
import com.safeher.shared.sync.ConflictResolutionOutcome
import com.safeher.shared.sync.OfflineSyncConflictPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class Phase5To7EmergencySyncTest {

    @Test
    fun emergencyLifecycle_enforcesValidForwardTransitionsAndLocksTerminalStates() {
        assertTrue(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.CREATED,
                EmergencyLifecycleStatus.PROCESSING
            )
        )
        assertTrue(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.PROCESSING,
                EmergencyLifecycleStatus.NOTIFICATION_SENT
            )
        )
        assertTrue(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.NOTIFICATION_SENT,
                EmergencyLifecycleStatus.ACKNOWLEDGED
            )
        )
        assertTrue(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.ACKNOWLEDGED,
                EmergencyLifecycleStatus.RESPONDING
            )
        )
        assertTrue(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.RESPONDING,
                EmergencyLifecycleStatus.RESOLVED
            )
        )

        // Cannot regress from ACKNOWLEDGED back to CREATED or PROCESSING
        assertFalse(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.ACKNOWLEDGED,
                EmergencyLifecycleStatus.CREATED
            )
        )
        assertFalse(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.RESPONDING,
                EmergencyLifecycleStatus.NOTIFICATION_SENT
            )
        )

        // Terminal states RESOLVED and CANCELLED can NEVER be reopened
        assertTrue(EmergencyLifecycleStatus.RESOLVED.isTerminal)
        assertTrue(EmergencyLifecycleStatus.CANCELLED.isTerminal)
        assertFalse(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.RESOLVED,
                EmergencyLifecycleStatus.CREATED
            )
        )
        assertFalse(
            EmergencyLifecycleStatus.isValidTransition(
                EmergencyLifecycleStatus.CANCELLED,
                EmergencyLifecycleStatus.PROCESSING
            )
        )
    }

    @Test
    fun offlineSosDeliveryStage_neverClaimsLocalOrWaitingReachedRemoteContacts() {
        assertFalse(OfflineSosDeliveryStage.CREATED_LOCALLY.hasReachedRemoteContacts)
        assertFalse(OfflineSosDeliveryStage.WAITING_FOR_NETWORK.hasReachedRemoteContacts)
        assertFalse(OfflineSosDeliveryStage.SUBMITTED_TO_BACKEND.hasReachedRemoteContacts)

        assertTrue(OfflineSosDeliveryStage.NOTIFICATION_ACCEPTED_BY_PROVIDER.hasReachedRemoteContacts)
        assertTrue(OfflineSosDeliveryStage.RECIPIENT_ACKNOWLEDGED.hasReachedRemoteContacts)
        assertTrue(OfflineSosDeliveryStage.RESOLVED.hasReachedRemoteContacts)
    }

    @Test
    fun conflictPolicy_neverReopensTerminalEmergencyOrAssistanceRequest() {
        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = "RESOLVED",
                localProposedStatus = "ACTIVE"
            )
        )
        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = "CANCELLED",
                localProposedStatus = "ACTIVE"
            )
        )
        assertEquals(
            ConflictResolutionOutcome.DISCARD_STALE_LOCAL,
            OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = "ACTIVE",
                localProposedStatus = "ACTIVE"
            )
        )
        assertEquals(
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION,
            OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = null,
                localProposedStatus = "ACTIVE"
            )
        )

        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveAssistanceRequestConflict(
                serverStatus = "DECLINED",
                localProposedStatus = "PENDING"
            )
        )
        assertEquals(
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION,
            OfflineSyncConflictPolicy.resolveAssistanceRequestConflict(
                serverStatus = "PENDING",
                localProposedStatus = "ACCEPTED"
            )
        )
    }

    @Test
    fun conflictPolicy_handlesProfileTimestampsReportsSharesAndBackoff() {
        // Newer server timestamp wins over older offline profile edit
        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveTimestampedProfileConflict(
                serverUpdatedAtMs = 2000L,
                localMutationCreatedAtMs = 1500L
            )
        )
        assertEquals(
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION,
            OfflineSyncConflictPolicy.resolveTimestampedProfileConflict(
                serverUpdatedAtMs = 1000L,
                localMutationCreatedAtMs = 1500L
            )
        )

        // Community report deduplication & terminal RESOLVED lock
        assertEquals(
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION,
            OfflineSyncConflictPolicy.resolveCommunityReportConflict(serverExists = false, serverStatus = null)
        )
        assertEquals(
            ConflictResolutionOutcome.DISCARD_STALE_LOCAL,
            OfflineSyncConflictPolicy.resolveCommunityReportConflict(serverExists = true, serverStatus = "OPEN")
        )
        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveCommunityReportConflict(serverExists = true, serverStatus = "RESOLVED")
        )

        // Expired or inactive location share cannot be resurrected by stale local mutation
        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveLocationShareConflict(
                serverActive = true,
                serverExpiresAtMs = 5000L,
                nowMs = 6000L
            )
        )
        assertEquals(
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION,
            OfflineSyncConflictPolicy.resolveLocationShareConflict(
                serverActive = true,
                serverExpiresAtMs = 9000L,
                nowMs = 6000L
            )
        )

        // Exponential backoff clamped to [15s, 900s]
        assertEquals(15L, OfflineSyncConflictPolicy.computeBackoffDelaySeconds(0))
        assertEquals(30L, OfflineSyncConflictPolicy.computeBackoffDelaySeconds(1))
        assertEquals(60L, OfflineSyncConflictPolicy.computeBackoffDelaySeconds(2))
        assertEquals(900L, OfflineSyncConflictPolicy.computeBackoffDelaySeconds(6))
        assertEquals(900L, OfflineSyncConflictPolicy.computeBackoffDelaySeconds(99))
    }

    @Test
    fun schemaContract_includesPhase5And6Constants() {
        assertEquals("acknowledgments", FirebaseSchemaContract.SUBCOLLECTION_ACKNOWLEDGMENTS)
        assertEquals("flags", FirebaseSchemaContract.SUBCOLLECTION_FLAGS)
        assertTrue(FirebaseSchemaContract.ALLOWED_SOS_COUNTDOWN_SECONDS.containsAll(listOf(3, 5, 10)))
        assertTrue(FirebaseSchemaContract.ALLOWED_FLAG_REASONS.contains("INACCURATE"))
        assertEquals(
            EmergencyLifecycleStatus.ALL_WIRE_VALUES,
            FirebaseSchemaContract.ALLOWED_EMERGENCY_LIFECYCLE_STATUSES
        )
    }
}
