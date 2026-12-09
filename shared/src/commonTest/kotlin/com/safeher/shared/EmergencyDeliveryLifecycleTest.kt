package com.safeher.shared

import com.safeher.shared.emergency.EmergencyDeliveryEvent
import com.safeher.shared.emergency.EmergencyDeliveryLifecycle
import com.safeher.shared.emergency.EmergencyDeliveryState
import com.safeher.shared.firebase.FirebaseSchemaContract
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class EmergencyDeliveryLifecycleTest {

    @Test
    fun backendAcceptance_neverClaimsRecipientDeliveryConfirmed() {
        var state = EmergencyDeliveryState.CREATED
        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.SavedToLocalQueue)
        assertEquals(EmergencyDeliveryState.STORED_LOCALLY, state)
        assertFalse(state.isBackendAccepted)
        assertFalse(state.isRecipientDeliveryConfirmed)

        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.QueuedForBackgroundSync)
        assertEquals(EmergencyDeliveryState.PENDING_SYNC, state)

        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.BackendAccepted)
        assertEquals(EmergencyDeliveryState.SUBMITTED_TO_BACKEND, state)
        assertTrue(state.isBackendAccepted)
        assertFalse(state.isRecipientDeliveryConfirmed)
    }

    @Test
    fun externalAlertHandoff_reachesDeliveryConfirmed_andSurvivesLaterBackendSync() {
        var state = EmergencyDeliveryState.PENDING_SYNC
        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.ExternalAlertHandoffConfirmed)
        assertEquals(EmergencyDeliveryState.DELIVERY_CONFIRMED, state)
        assertTrue(state.isRecipientDeliveryConfirmed)

        // Later reconnect sync must not downgrade confirmed external alert handoff
        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.BackendAccepted)
        assertEquals(EmergencyDeliveryState.DELIVERY_CONFIRMED, state)
    }

    @Test
    fun syncFailure_canRecoverOnReconnectRetry() {
        var state = EmergencyDeliveryState.STORED_LOCALLY
        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.Failed("Network unreachable"))
        assertEquals(EmergencyDeliveryState.DELIVERY_FAILED, state)

        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.QueuedForBackgroundSync)
        assertEquals(EmergencyDeliveryState.PENDING_SYNC, state)

        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.BackendAccepted)
        assertEquals(EmergencyDeliveryState.SUBMITTED_TO_BACKEND, state)
    }

    @Test
    fun cancelledState_isTerminalAndCannotBeRevived() {
        var state = EmergencyDeliveryState.SUBMITTED_TO_BACKEND
        state = EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.CancelledAfterVerification)
        assertEquals(EmergencyDeliveryState.CANCELLED, state)
        assertTrue(state.isTerminal)

        assertEquals(
            EmergencyDeliveryState.CANCELLED,
            EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.BackendAccepted)
        )
        assertEquals(
            EmergencyDeliveryState.CANCELLED,
            EmergencyDeliveryLifecycle.transition(state, EmergencyDeliveryEvent.Failed("stale error"))
        )
    }

    @Test
    fun allLifecycleStates_mapToFirestoreAllowlistValues() {
        EmergencyDeliveryState.entries.forEach { state ->
            val normalMapped = state.toFirestoreDeliveryStatus(meshRelayed = false)
            val meshMapped = state.toFirestoreDeliveryStatus(meshRelayed = true)
            assertTrue(normalMapped in FirebaseSchemaContract.ALLOWED_INCIDENT_DELIVERY_STATUSES)
            assertTrue(meshMapped in FirebaseSchemaContract.ALLOWED_INCIDENT_DELIVERY_STATUSES)
        }
    }
}
