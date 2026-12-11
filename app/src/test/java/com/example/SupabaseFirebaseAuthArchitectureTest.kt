package com.example

import com.example.core.FirebaseErrorCategory
import com.example.core.FirebaseErrorMapper
import com.example.core.SafeHerSecurityLogger
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.SafeJourneyRecord
import com.example.data.cloud.SosIncident
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SupabaseAuthRequiredException
import com.example.data.supabase.SupabasePermissionException
import com.example.data.supabase.SupabaseSessionExpiredException
import com.example.data.supabase.toDomain
import com.example.data.supabase.toSupabaseRow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Unit tests verifying the mandatory Firebase Authentication + Supabase PostgreSQL architecture:
 * - Secret/service_role keys are rejected on mobile clients.
 * - Unauthenticated Supabase requests are blocked locally.
 * - Expired Firebase JWT (401/PGRST301) triggers one forced token refresh and retry.
 * - RLS 403/42501 permission denials fail immediately without looping.
 * - DTO round-trips preserve Firebase UID scoping and omit PIN/password secrets.
 * - Security logger redacts Supabase secret & publishable keys.
 */
class SupabaseFirebaseAuthArchitectureTest {

    @Test
    fun validateConfiguration_rejectsSecretKeysAndNonHttpsUrls() {
        val secretError = SafeHerSupabaseClient.validateConfiguration(
            url = "https://demo-project.supabase.co",
            publishableKey = "sb_secret_forbidden_mobile_key"
        )
        assertNotNull("sb_secret_ keys must be rejected", secretError)
        assertTrue(secretError!!.contains("forbidden", ignoreCase = true))

        val serviceRoleError = SafeHerSupabaseClient.validateConfiguration(
            url = "https://demo-project.supabase.co",
            publishableKey = "jwt_with_service_role_claim"
        )
        assertNotNull("service_role keys must be rejected", serviceRoleError)

        val httpError = SafeHerSupabaseClient.validateConfiguration(
            url = "http://demo-project.supabase.co",
            publishableKey = "sb_publishable_demo_key"
        )
        assertNotNull("Non-HTTPS URLs must be rejected", httpError)

        val valid = SafeHerSupabaseClient.validateConfiguration(
            url = "https://demo-project.supabase.co",
            publishableKey = "sb_publishable_demo_key"
        )
        assertNull("Valid HTTPS URL + publishable key must pass validation", valid)
    }

    @Test
    fun executeAuthenticatedWithTokenRetry_blocksUnauthenticatedCalls() = runBlocking {
        var blockInvoked = false
        var caught: Throwable? = null
        try {
            SafeHerSupabaseClient.executeAuthenticatedWithTokenRetry(
                tokenProvider = { null },
                block = {
                    blockInvoked = true
                    "never"
                }
            )
        } catch (err: Throwable) {
            caught = err
        }

        assertFalse("Supabase call must not execute when no Firebase ID token exists", blockInvoked)
        assertTrue("Expected SupabaseAuthRequiredException", caught is SupabaseAuthRequiredException)
    }

    @Test
    fun executeAuthenticatedWithTokenRetry_refreshesOnceOn401AndSucceeds() = runBlocking {
        val refreshFlags = mutableListOf<Boolean>()
        var attempts = 0

        val result = SafeHerSupabaseClient.executeAuthenticatedWithTokenRetry(
            tokenProvider = { forceRefresh ->
                refreshFlags.add(forceRefresh)
                if (forceRefresh) "fresh_firebase_jwt" else "stale_firebase_jwt"
            },
            block = {
                attempts++
                if (attempts == 1) {
                    throw IllegalStateException("HTTP 401 PGRST301 JWT expired")
                }
                "synced_ok"
            }
        )

        assertEquals("synced_ok", result)
        assertEquals(2, attempts)
        assertEquals(listOf(false, true), refreshFlags)
    }

    @Test
    fun executeAuthenticatedWithTokenRetry_throwsSessionExpiredWhenRetryAlso401() = runBlocking {
        var attempts = 0
        var caught: Throwable? = null

        try {
            SafeHerSupabaseClient.executeAuthenticatedWithTokenRetry(
                tokenProvider = { forceRefresh -> if (forceRefresh) "still_bad_jwt" else "stale_jwt" },
                block = {
                    attempts++
                    throw IllegalStateException("401 invalid JWT")
                }
            )
        } catch (err: Throwable) {
            caught = err
        }

        assertEquals(2, attempts)
        assertTrue("Expected SupabaseSessionExpiredException", caught is SupabaseSessionExpiredException)
    }

    @Test
    fun executeAuthenticatedWithTokenRetry_failsImmediatelyOnRls403WithoutRetrying() = runBlocking {
        var attempts = 0
        var caught: Throwable? = null

        try {
            SafeHerSupabaseClient.executeAuthenticatedWithTokenRetry(
                tokenProvider = { "valid_firebase_jwt" },
                block = {
                    attempts++
                    throw IllegalStateException("42501 new row violates row-level security policy")
                }
            )
        } catch (err: Throwable) {
            caught = err
        }

        assertEquals(1, attempts)
        assertTrue("Expected SupabasePermissionException", caught is SupabasePermissionException)
    }

    @Test
    fun errorMapper_mapsSupabaseStatusCodesAndExceptionsCleanly() {
        val unauth = FirebaseErrorMapper.mapSupabaseHttpStatus(401, "PGRST301")
        assertEquals(FirebaseErrorCategory.UNAUTHENTICATED, unauth.category)

        val forbidden = FirebaseErrorMapper.mapSupabaseHttpStatus(403, "42501")
        assertEquals(FirebaseErrorCategory.PERMISSION_DENIED, forbidden.category)

        val transient = FirebaseErrorMapper.mapSupabaseHttpStatus(503)
        assertEquals(FirebaseErrorCategory.NETWORK_OFFLINE, transient.category)
        assertTrue(transient.isOfflineOrTransient)

        val permErr = FirebaseErrorMapper.mapCloudError(SupabasePermissionException())
        assertEquals(FirebaseErrorCategory.PERMISSION_DENIED, permErr.category)
    }

    @Test
    fun dtoRoundTrips_preserveFirebaseUidAndDomainFields() {
        val profile = UserProfile(
            id = "firebase_uid_123",
            userId = "firebase_uid_123",
            fullName = "Asha Patel",
            email = "asha@example.com",
            phone = "+919876543210",
            trustedDevicesCount = 2
        )
        val profileRoundTrip = profile.toSupabaseRow().toDomain()
        assertEquals("firebase_uid_123", profileRoundTrip.userId)
        assertEquals("Asha Patel", profileRoundTrip.fullName)
        assertEquals(2, profileRoundTrip.trustedDevicesCount)

        val guardian = TrustedGuardian(
            id = "g_1",
            name = "Meera",
            phone = "+919800000001",
            email = "meera@example.com",
            relation = "Sister",
            priority = 1
        )
        val guardianRoundTrip = guardian.toSupabaseRow("firebase_uid_123").toDomain()
        assertEquals("g_1", guardianRoundTrip.id)
        assertEquals("Meera", guardianRoundTrip.name)

        val incident = SosIncident(
            id = "SH-9001",
            triggerType = "BUTTON",
            status = "ACTIVE",
            latitude = 23.0225,
            longitude = 72.5714,
            locationLabel = "SG Highway"
        )
        val incidentRoundTrip = incident.toSupabaseRow("firebase_uid_123").toDomain()
        assertEquals("SH-9001", incidentRoundTrip.id)
        assertEquals("ACTIVE", incidentRoundTrip.status)

        val journey = SafeJourneyRecord(
            id = "jrn_1",
            originLabel = "Campus",
            destinationLabel = "Home",
            etaMinutes = 15,
            checkInMinutes = 5
        )
        val journeyRoundTrip = journey.toSupabaseRow("firebase_uid_123").toDomain()
        assertEquals("jrn_1", journeyRoundTrip.id)
        assertEquals("Campus", journeyRoundTrip.originLabel)

        val report = CommunityReport(
            id = "rep_1",
            authorUid = "firebase_uid_123",
            category = "POOR_LIGHTING",
            severity = "HIGH",
            locationLabel = "North Gate",
            description = "Street lights out"
        )
        val reportRoundTrip = report.toSupabaseRow().toDomain()
        assertEquals("rep_1", reportRoundTrip.id)
        assertEquals("firebase_uid_123", reportRoundTrip.authorUid)
    }

    @Test
    fun securityLogger_redactsSupabaseSecretAndPublishableKeys() {
        val raw = "Failed call with sb_secret_abcd1234567890_XYZ and sb_publishable_qrst9876543210_ABC"
        val redacted = SafeHerSecurityLogger.redactSecrets(raw)
        assertFalse(redacted.contains("sb_secret_abcd"))
        assertFalse(redacted.contains("sb_publishable_qrst"))
        assertTrue(redacted.contains("[REDACTED_SUPABASE_SECRET]"))
        assertTrue(redacted.contains("[REDACTED_SUPABASE_KEY]"))
    }
}
