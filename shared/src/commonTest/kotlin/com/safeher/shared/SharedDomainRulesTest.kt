package com.safeher.shared

import com.safeher.shared.authentication.AuthValidationRules
import com.safeher.shared.community.CommunityReportRules
import com.safeher.shared.contacts.GuardianValidationRules
import com.safeher.shared.emergency.EmergencyWorkflowRules
import com.safeher.shared.firebase.FirebaseSchemaContract
import com.safeher.shared.tracking.SharedOfflineMapCatalog
import com.safeher.shared.tracking.SharedOfflineMapMath
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SharedDomainRulesTest {

    @Test
    fun firebaseSchemaNormalizersMatchFirestoreRules() {
        assertEquals("BUTTON", FirebaseSchemaContract.normalizeIncidentTriggerType("HOME_BUTTON"))
        assertEquals("DURESS_PIN", FirebaseSchemaContract.normalizeIncidentTriggerType("DURESS"))
        assertEquals("QUEUED_OFFLINE", FirebaseSchemaContract.normalizeIncidentDeliveryStatus("UNKNOWN"))
        assertEquals("HARASSMENT", CommunityReportRules.normalizeCategory("STALKING"))
        assertEquals("SAFE_HAVEN", CommunityReportRules.normalizeCategory("MISSING_PERSON"))
        assertEquals("rep_123_abc", FirebaseSchemaContract.sanitizeDeterministicDocId("rep/123..abc"))
    }

    @Test
    fun authAndDualPinValidationRejectWeakOrIdenticalInputs() {
        assertTrue(AuthValidationRules.isValidEmail("user@safeher.app"))
        assertFalse(AuthValidationRules.isValidEmail("not-an-email"))
        assertNotNull(AuthValidationRules.validatePassword("password123"))
        assertNotNull(AuthValidationRules.validatePassword("short1"))
        assertNull(AuthValidationRules.validatePassword("SafeHer2026"))
        assertNotNull(AuthValidationRules.validateDualPins("2580", "2580"))
        assertNull(AuthValidationRules.validateDualPins("2580", "9417"))
    }

    @Test
    fun guardianValidationEnforcesMaxFiveAndDuplicateNormalization() {
        val existing = listOf("+91 98765 43210")
        assertTrue(GuardianValidationRules.isDuplicateGuardianPhone("9876543210", existing))
        assertNotNull(GuardianValidationRules.canAddGuardian(5, "9123456789", existing))
        assertNotNull(GuardianValidationRules.canAddGuardian(1, "9876543210", existing))
        assertNull(GuardianValidationRules.canAddGuardian(1, "+91 91234 56789", existing))
        assertEquals("+91112", GuardianValidationRules.sanitizeDialNumber("+91 112;drop"))
    }

    @Test
    fun emergencyCoordinateAndRelayHopChecksWork() {
        assertFalse(EmergencyWorkflowRules.isValidCoordinate(0.0, 0.0))
        assertFalse(EmergencyWorkflowRules.isValidCoordinate(Double.NaN, 72.6))
        assertTrue(EmergencyWorkflowRules.isValidCoordinate(23.2156, 72.6369))
        assertTrue(EmergencyWorkflowRules.canForwardRelay(hopCount = 4, createdAtMs = 1_000L, nowMs = 2_000L))
        assertFalse(EmergencyWorkflowRules.canForwardRelay(hopCount = 5, createdAtMs = 1_000L, nowMs = 2_000L))
    }

    @Test
    fun offlineMapMathAndCatalogOperateWithoutPlatformApis() {
        val bounds = SharedOfflineMapMath.boundsAroundPoint(23.2156, 72.6369, 6.0)
        assertTrue(bounds.contains(23.2156, 72.6369))
        val plan = SharedOfflineMapMath.planTileDownload(bounds, 11, 14)
        assertTrue(plan.tiles.isNotEmpty())
        assertTrue(plan.tiles.size <= SharedOfflineMapMath.MAX_TILES_PER_REGION)
        assertTrue(SharedOfflineMapCatalog.searchOffline("Gandhinagar").isNotEmpty())
        assertEquals("1.0 MB", SharedOfflineMapMath.formatBytes(1_048_576L))
    }
}
