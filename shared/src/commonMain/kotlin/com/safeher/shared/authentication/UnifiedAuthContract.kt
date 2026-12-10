package com.safeher.shared.authentication

/**
 * Canonical cross-platform authentication provider identifiers matching Firebase Auth `providerId`.
 */
enum class AuthProviderType(val firebaseProviderId: String) {
    GOOGLE("google.com"),
    APPLE("apple.com"),
    EMAIL_PASSWORD("password"),
    MULTI("multi");

    companion object {
        fun fromProviderId(raw: String?): AuthProviderType {
            return when (raw?.trim()?.lowercase()) {
                "google.com", "google" -> GOOGLE
                "apple.com", "apple" -> APPLE
                "password", "email", "email_password" -> EMAIL_PASSWORD
                "multi" -> MULTI
                else -> EMAIL_PASSWORD
            }
        }
    }
}

enum class AccountStatus(val wireValue: String) {
    ACTIVE("ACTIVE"),
    PENDING_VERIFICATION("PENDING_VERIFICATION"),
    DEACTIVATED("DEACTIVATED");

    companion object {
        fun fromWire(raw: String?): AccountStatus {
            return entries.firstOrNull { it.wireValue.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
        }
    }
}

/**
 * Shared cross-platform representation of `users/{uid}` synchronized across Android and iOS.
 * Passwords, OAuth ID tokens, access tokens, and raw nonces are strictly excluded.
 */
data class UnifiedUserProfile(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String = "",
    val phoneNumber: String = "",
    val authProvider: AuthProviderType = AuthProviderType.EMAIL_PASSWORD,
    val linkedProviders: List<String> = listOf(authProvider.firebaseProviderId),
    val profileCompleted: Boolean = false,
    val accountStatus: AccountStatus = AccountStatus.ACTIVE,
    val isPrivateRelayEmail: Boolean = false
)

/**
 * Result of evaluating whether an incoming provider credential may be linked to an existing account.
 * Never permits silent auto-merging based on email string similarity alone.
 */
sealed interface AccountLinkDecision {
    data object AlreadyLinked : AccountLinkDecision
    data class RequireExplicitAuthenticatedLink(val existingProviders: List<String>) : AccountLinkDecision
    data object RejectUnverifiedEmailCollision : AccountLinkDecision
}

/**
 * Pure domain rules shared across Android and iOS authentication flows.
 */
object UnifiedAuthRules {

    const val DEFAULT_MEMBER_NAME = "SafeHer Member"
    private const val APPLE_PRIVATE_RELAY_SUFFIX = "@privaterelay.appleid.com"

    /**
     * Detects Apple Hide My Email private relay addresses (`@privaterelay.appleid.com`).
     */
    fun isApplePrivateRelayEmail(email: String?): Boolean {
        val clean = email?.trim()?.lowercase().orEmpty()
        return clean.endsWith(APPLE_PRIVATE_RELAY_SUFFIX) && clean.length > APPLE_PRIVATE_RELAY_SUFFIX.length
    }

    /**
     * Safely merges incoming auth metadata with an existing Firestore `users/{uid}` document.
     *
     * Guarantees:
     * 1. Returning Sign in with Apple logins (which omit name/email) NEVER overwrite existing non-empty values.
     * 2. Existing non-empty photo URLs and phone numbers are preserved when incoming fields are blank.
     * 3. Linked provider IDs are deduplicated and capped at 5 entries matching `firestore.rules`.
     * 4. `profileCompleted` reflects real identity completeness without counting placeholder names.
     */
    fun mergeProfileNonDestructively(
        existing: UnifiedUserProfile?,
        uid: String,
        incomingDisplayName: String?,
        incomingEmail: String?,
        incomingPhotoUrl: String? = null,
        incomingPhoneNumber: String? = null,
        provider: AuthProviderType,
        emailVerified: Boolean = true
    ): UnifiedUserProfile {
        val cleanUid = uid.trim()
        val incomingNameClean = incomingDisplayName?.trim().orEmpty().take(80)
        val incomingEmailClean = incomingEmail?.trim().orEmpty().take(120)
        val incomingPhotoClean = incomingPhotoUrl?.trim().orEmpty().take(500)
        val incomingPhoneClean = incomingPhoneNumber?.trim().orEmpty().take(24)

        val resolvedName = when {
            existing != null &&
                existing.displayName.isNotBlank() &&
                existing.displayName != DEFAULT_MEMBER_NAME -> existing.displayName
            incomingNameClean.isNotBlank() -> incomingNameClean
            existing != null && existing.displayName.isNotBlank() -> existing.displayName
            else -> DEFAULT_MEMBER_NAME
        }

        val resolvedEmail = when {
            existing != null && existing.email.isNotBlank() -> existing.email
            incomingEmailClean.isNotBlank() -> incomingEmailClean
            else -> ""
        }

        val resolvedPhoto = when {
            existing != null && existing.photoUrl.isNotBlank() -> existing.photoUrl
            incomingPhotoClean.isNotBlank() -> incomingPhotoClean
            else -> ""
        }

        val resolvedPhone = when {
            existing != null && existing.phoneNumber.isNotBlank() -> existing.phoneNumber
            incomingPhoneClean.isNotBlank() -> incomingPhoneClean
            else -> ""
        }

        val mergedProviders = buildList {
            existing?.linkedProviders?.forEach { p ->
                val clean = p.trim().lowercase()
                if (clean.isNotBlank() && clean !in this) add(clean)
            }
            val incomingId = provider.firebaseProviderId
            if (incomingId !in this) add(incomingId)
        }.take(5)

        val resolvedProvider = if (mergedProviders.size > 1) {
            AuthProviderType.MULTI
        } else {
            AuthProviderType.fromProviderId(mergedProviders.firstOrNull() ?: provider.firebaseProviderId)
        }

        val isRelay = isApplePrivateRelayEmail(resolvedEmail) || existing?.isPrivateRelayEmail == true
        val hasRealName = resolvedName.isNotBlank() && resolvedName != DEFAULT_MEMBER_NAME
        val completed = hasRealName && (resolvedEmail.isNotBlank() || resolvedPhone.isNotBlank())
        val status = when {
            existing?.accountStatus == AccountStatus.DEACTIVATED -> AccountStatus.DEACTIVATED
            emailVerified || provider == AuthProviderType.GOOGLE || provider == AuthProviderType.APPLE -> AccountStatus.ACTIVE
            else -> AccountStatus.PENDING_VERIFICATION
        }

        return UnifiedUserProfile(
            uid = cleanUid,
            displayName = resolvedName,
            email = resolvedEmail,
            photoUrl = resolvedPhoto,
            phoneNumber = resolvedPhone,
            authProvider = resolvedProvider,
            linkedProviders = mergedProviders,
            profileCompleted = completed,
            accountStatus = status,
            isPrivateRelayEmail = isRelay
        )
    }

    /**
     * Evaluates cross-provider account linking requests.
     * Prevents automatic merging of accounts merely because email addresses look similar.
     */
    fun evaluateAccountLinkSafety(
        existingProviders: List<String>,
        incomingProvider: AuthProviderType,
        existingEmailVerified: Boolean,
        incomingEmailVerified: Boolean
    ): AccountLinkDecision {
        val normalizedExisting = existingProviders.map { it.trim().lowercase() }.filter { it.isNotBlank() }
        if (incomingProvider.firebaseProviderId in normalizedExisting) {
            return AccountLinkDecision.AlreadyLinked
        }
        if (!existingEmailVerified || !incomingEmailVerified) {
            return AccountLinkDecision.RejectUnverifiedEmailCollision
        }
        return AccountLinkDecision.RequireExplicitAuthenticatedLink(normalizedExisting)
    }
}
