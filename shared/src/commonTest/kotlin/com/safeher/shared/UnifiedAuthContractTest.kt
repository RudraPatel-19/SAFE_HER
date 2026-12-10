package com.safeher.shared

import com.safeher.shared.authentication.AccountLinkDecision
import com.safeher.shared.authentication.AccountStatus
import com.safeher.shared.authentication.AuthProviderType
import com.safeher.shared.authentication.UnifiedAuthRules
import com.safeher.shared.authentication.UnifiedUserProfile
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class UnifiedAuthContractTest {

    @Test
    fun applePrivateRelayDetectionHandlesValidAndInvalidEmails() {
        assertTrue(UnifiedAuthRules.isApplePrivateRelayEmail("abc123xyz@privaterelay.appleid.com"))
        assertTrue(UnifiedAuthRules.isApplePrivateRelayEmail("  User.Relay@PRIVATERELAY.APPLEID.COM "))
        assertFalse(UnifiedAuthRules.isApplePrivateRelayEmail("@privaterelay.appleid.com"))
        assertFalse(UnifiedAuthRules.isApplePrivateRelayEmail("ananya@gmail.com"))
        assertFalse(UnifiedAuthRules.isApplePrivateRelayEmail(""))
        assertFalse(UnifiedAuthRules.isApplePrivateRelayEmail(null))
    }

    @Test
    fun firstTimeGoogleLoginCreatesCompleteActiveProfile() {
        val merged = UnifiedAuthRules.mergeProfileNonDestructively(
            existing = null,
            uid = "uid_google_1",
            incomingDisplayName = "Ananya Verma",
            incomingEmail = "ananya.verma@gmail.com",
            incomingPhotoUrl = "https://lh3.googleusercontent.com/avatar.jpg",
            provider = AuthProviderType.GOOGLE,
            emailVerified = true
        )

        assertEquals("uid_google_1", merged.uid)
        assertEquals("Ananya Verma", merged.displayName)
        assertEquals("ananya.verma@gmail.com", merged.email)
        assertEquals("https://lh3.googleusercontent.com/avatar.jpg", merged.photoUrl)
        assertEquals(AuthProviderType.GOOGLE, merged.authProvider)
        assertEquals(listOf("google.com"), merged.linkedProviders)
        assertTrue(merged.profileCompleted)
        assertEquals(AccountStatus.ACTIVE, merged.accountStatus)
        assertFalse(merged.isPrivateRelayEmail)
    }

    @Test
    fun returningAppleLoginWithBlankNameAndEmailNeverOverwritesExistingProfile() {
        val firstLogin = UnifiedAuthRules.mergeProfileNonDestructively(
            existing = null,
            uid = "uid_apple_1",
            incomingDisplayName = "Priya Nair",
            incomingEmail = "kx92m@privaterelay.appleid.com",
            provider = AuthProviderType.APPLE,
            emailVerified = true
        )
        assertTrue(firstLogin.isPrivateRelayEmail)
        assertTrue(firstLogin.profileCompleted)
        assertEquals("Priya Nair", firstLogin.displayName)

        // Apple omits fullName and email on subsequent authorizations
        val returningLogin = UnifiedAuthRules.mergeProfileNonDestructively(
            existing = firstLogin,
            uid = "uid_apple_1",
            incomingDisplayName = "",
            incomingEmail = "",
            incomingPhotoUrl = "",
            incomingPhoneNumber = "",
            provider = AuthProviderType.APPLE,
            emailVerified = true
        )

        assertEquals("Priya Nair", returningLogin.displayName)
        assertEquals("kx92m@privaterelay.appleid.com", returningLogin.email)
        assertEquals(AuthProviderType.APPLE, returningLogin.authProvider)
        assertEquals(listOf("apple.com"), returningLogin.linkedProviders)
        assertTrue(returningLogin.isPrivateRelayEmail)
        assertTrue(returningLogin.profileCompleted)
    }

    @Test
    fun linkingSecondProviderTransitionsAuthProviderToMultiAndPreservesExistingFields() {
        val existing = UnifiedUserProfile(
            uid = "uid_multi_1",
            displayName = "Kavya Patel",
            email = "kavya@example.com",
            phoneNumber = "+919876543210",
            authProvider = AuthProviderType.EMAIL_PASSWORD,
            linkedProviders = listOf("password"),
            profileCompleted = true,
            accountStatus = AccountStatus.ACTIVE
        )

        val linked = UnifiedAuthRules.mergeProfileNonDestructively(
            existing = existing,
            uid = "uid_multi_1",
            incomingDisplayName = "Kavya P.",
            incomingEmail = "kavya@example.com",
            incomingPhotoUrl = "https://example.com/photo.png",
            provider = AuthProviderType.GOOGLE,
            emailVerified = true
        )

        assertEquals("Kavya Patel", linked.displayName)
        assertEquals("+919876543210", linked.phoneNumber)
        assertEquals("https://example.com/photo.png", linked.photoUrl)
        assertEquals(AuthProviderType.MULTI, linked.authProvider)
        assertEquals(listOf("password", "google.com"), linked.linkedProviders)
    }

    @Test
    fun unverifiedEmailRegistrationStartsPendingVerificationAndNotCompletedWithoutRealName() {
        val profile = UnifiedAuthRules.mergeProfileNonDestructively(
            existing = null,
            uid = "uid_email_1",
            incomingDisplayName = "",
            incomingEmail = "new@example.com",
            provider = AuthProviderType.EMAIL_PASSWORD,
            emailVerified = false
        )

        assertEquals(UnifiedAuthRules.DEFAULT_MEMBER_NAME, profile.displayName)
        assertFalse(profile.profileCompleted)
        assertEquals(AccountStatus.PENDING_VERIFICATION, profile.accountStatus)
    }

    @Test
    fun accountLinkingSafetyNeverAllowsSilentAutoMerge() {
        val already = UnifiedAuthRules.evaluateAccountLinkSafety(
            existingProviders = listOf("google.com"),
            incomingProvider = AuthProviderType.GOOGLE,
            existingEmailVerified = true,
            incomingEmailVerified = true
        )
        assertIs<AccountLinkDecision.AlreadyLinked>(already)

        val unverified = UnifiedAuthRules.evaluateAccountLinkSafety(
            existingProviders = listOf("password"),
            incomingProvider = AuthProviderType.GOOGLE,
            existingEmailVerified = false,
            incomingEmailVerified = true
        )
        assertIs<AccountLinkDecision.RejectUnverifiedEmailCollision>(unverified)

        val explicit = UnifiedAuthRules.evaluateAccountLinkSafety(
            existingProviders = listOf("password"),
            incomingProvider = AuthProviderType.GOOGLE,
            existingEmailVerified = true,
            incomingEmailVerified = true
        )
        assertIs<AccountLinkDecision.RequireExplicitAuthenticatedLink>(explicit)
        assertEquals(listOf("password"), explicit.existingProviders)
    }
}
