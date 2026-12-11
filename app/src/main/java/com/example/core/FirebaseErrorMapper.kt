package com.example.core

import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SupabaseAuthRequiredException
import com.example.data.supabase.SupabaseConfigurationException
import com.example.data.supabase.SupabasePermissionException
import com.example.data.supabase.SupabaseSessionExpiredException
import com.google.firebase.FirebaseApiNotAvailableException
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import io.github.jan.supabase.exceptions.HttpRequestException
import io.github.jan.supabase.exceptions.RestException
import java.io.IOException

enum class FirebaseErrorCategory {
    INVALID_EMAIL,
    WRONG_PASSWORD,
    ACCOUNT_EXISTS,
    ACCOUNT_DISABLED,
    DIFFERENT_CREDENTIAL,
    WEAK_PASSWORD,
    PASSWORD_MISMATCH,
    REQUIRES_RECENT_LOGIN,
    NETWORK_OFFLINE,
    PERMISSION_DENIED,
    UNAUTHENTICATED,
    PROVIDER_DISABLED,
    RECAPTCHA_OR_APP_CHECK,
    PLAY_SERVICES_UNAVAILABLE,
    TOO_MANY_REQUESTS,
    FAILED_PRECONDITION,
    RESOURCE_EXHAUSTED,
    UNKNOWN
}

data class MappedFirebaseError(
    val category: FirebaseErrorCategory,
    val userMessage: String,
    val isOfflineOrTransient: Boolean = false,
    val isProviderUnavailable: Boolean = false,
    val isProviderDisabled: Boolean = false,
    val shouldCountBruteForceFailure: Boolean = false
)

/**
 * Centralized Firebase Authentication + Supabase PostgreSQL/Storage error mapper for SafeHer.
 */
object FirebaseErrorMapper {

    const val MSG_INVALID_EMAIL = "Please enter a valid email address."
    const val MSG_WRONG_PASSWORD = "Incorrect email or password."
    const val MSG_ACCOUNT_EXISTS = "An account with this email already exists."
    const val MSG_ACCOUNT_DISABLED =
        "This account has been disabled. Please contact support if you need help."
    const val MSG_DIFFERENT_CREDENTIAL =
        "An account with this email already exists using a different sign-in method. Sign in with Google or your original method."
    const val MSG_WEAK_PASSWORD =
        "Password must be at least 8 characters and include letters and numbers."
    const val MSG_PASSWORD_MISMATCH = "Passwords do not match."
    const val MSG_REQUIRES_RECENT_LOGIN =
        "For your security, please sign in again before completing this action."
    const val MSG_INVALID_NAME = "Please enter a valid full name."
    const val MSG_INVALID_PHONE = "Please enter a valid mobile number or leave it blank."
    const val MSG_EMPTY_PASSWORD = "Please enter your password."
    const val MSG_NETWORK_OFFLINE =
        "You're offline. Your local safety features are still available."
    const val MSG_PERMISSION_DENIED =
        "You don't have permission to access this data. Please contact support if this continues."
    const val MSG_UNAUTHENTICATED =
        "Your session expired. Please sign in again to sync your data."
    const val MSG_PROVIDER_DISABLED =
        "Email/Password sign-in is disabled in Firebase Console. Enable it under Authentication → Sign-in method, use Google Sign-In, or continue in Local Offline Safety Mode."
    const val MSG_RECAPTCHA_OR_APP_CHECK =
        "Security verification with Firebase failed. Check internet/Google Play services and Firebase Authentication settings, or continue in Local Offline Safety Mode."
    const val MSG_PLAY_SERVICES_UNAVAILABLE =
        "Google Play services is unavailable on this device. You can continue in Local Offline Safety Mode."
    const val MSG_TOO_MANY_REQUESTS =
        "Too many authentication attempts. Please wait a few minutes and try again."
    const val MSG_RESOURCE_EXHAUSTED =
        "Usage limit reached. Please wait a moment and try again."
    const val MSG_UNKNOWN_FALLBACK = "Something went wrong. Please try again."

    fun isNetworkThrowable(error: Throwable?): Boolean {
        if (error == null) return false
        return generateSequence(error) { it.cause }.any { cause ->
            cause is FirebaseNetworkException ||
                cause is HttpRequestException ||
                cause is IOException ||
                cause.message.orEmpty().let { msg ->
                    msg.contains("network", ignoreCase = true) ||
                        msg.contains("Unable to resolve host", ignoreCase = true) ||
                        msg.contains("timeout", ignoreCase = true) ||
                        msg.contains("interrupted connection", ignoreCase = true) ||
                        msg.contains("unreachable", ignoreCase = true) ||
                        msg.contains("offline", ignoreCase = true)
                }
        }
    }

    fun mapAuthError(
        errorCode: String,
        rawMessage: String,
        isNetwork: Boolean,
        isTooManyRequests: Boolean,
        isWeakPasswordException: Boolean,
        isRegistration: Boolean,
        isApiNotAvailable: Boolean = false,
        isUserCollisionException: Boolean = false,
        isInvalidUserException: Boolean = false,
        isInvalidCredentialsException: Boolean = false
    ): MappedFirebaseError {
        if (isNetwork) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.NETWORK_OFFLINE,
                userMessage = MSG_NETWORK_OFFLINE,
                isOfflineOrTransient = true,
                isProviderUnavailable = true,
                isProviderDisabled = false,
                shouldCountBruteForceFailure = false
            )
        }

        val normalizedCode = errorCode.trim().uppercase()
        val providerDisabled = normalizedCode == "ERROR_OPERATION_NOT_ALLOWED" ||
            normalizedCode == "OPERATION_NOT_ALLOWED" ||
            normalizedCode == "ERROR_ADMIN_RESTRICTED_OPERATION" ||
            normalizedCode == "ADMIN_RESTRICTED_OPERATION" ||
            rawMessage.contains("17006") ||
            rawMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
            rawMessage.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
            rawMessage.contains("PASSWORD_LOGIN_DISABLED", ignoreCase = true) ||
            rawMessage.contains("SIGN_IN_METHOD_NOT_ENABLED", ignoreCase = true) ||
            rawMessage.contains("ADMIN_RESTRICTED_OPERATION", ignoreCase = true)

        if (providerDisabled) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.PROVIDER_DISABLED,
                userMessage = MSG_PROVIDER_DISABLED,
                isOfflineOrTransient = false,
                isProviderUnavailable = true,
                isProviderDisabled = true,
                shouldCountBruteForceFailure = false
            )
        }

        if (isApiNotAvailable || rawMessage.contains("API_NOT_AVAILABLE", ignoreCase = true)) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.PLAY_SERVICES_UNAVAILABLE,
                userMessage = MSG_PLAY_SERVICES_UNAVAILABLE,
                isOfflineOrTransient = false,
                isProviderUnavailable = true,
                isProviderDisabled = false,
                shouldCountBruteForceFailure = false
            )
        }

        val recaptchaOrAppCheckFailure = rawMessage.contains("recaptcha", ignoreCase = true) ||
            rawMessage.contains("app-check", ignoreCase = true) ||
            rawMessage.contains("app_check", ignoreCase = true) ||
            normalizedCode == "ERROR_APP_NOT_AUTHORIZED" ||
            normalizedCode == "ERROR_MISSING_APP_CREDENTIAL"

        if (recaptchaOrAppCheckFailure) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.RECAPTCHA_OR_APP_CHECK,
                userMessage = MSG_RECAPTCHA_OR_APP_CHECK,
                isOfflineOrTransient = false,
                isProviderUnavailable = true,
                isProviderDisabled = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (isTooManyRequests ||
            normalizedCode == "ERROR_TOO_MANY_REQUESTS" ||
            rawMessage.contains("TOO_MANY_ATTEMPTS_TRY_LATER", ignoreCase = true)
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.TOO_MANY_REQUESTS,
                userMessage = MSG_TOO_MANY_REQUESTS,
                isOfflineOrTransient = true,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (normalizedCode == "ERROR_REQUIRES_RECENT_LOGIN" ||
            normalizedCode == "ERROR_USER_TOKEN_EXPIRED" ||
            rawMessage.contains("CREDENTIAL_TOO_OLD_LOGIN_AGAIN", ignoreCase = true)
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.REQUIRES_RECENT_LOGIN,
                userMessage = MSG_REQUIRES_RECENT_LOGIN,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (normalizedCode == "ERROR_USER_DISABLED" ||
            rawMessage.contains("USER_DISABLED", ignoreCase = true)
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.ACCOUNT_DISABLED,
                userMessage = MSG_ACCOUNT_DISABLED,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (normalizedCode == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ||
            normalizedCode == "ERROR_CREDENTIAL_ALREADY_IN_USE"
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.DIFFERENT_CREDENTIAL,
                userMessage = MSG_DIFFERENT_CREDENTIAL,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (normalizedCode == "ERROR_INVALID_EMAIL" ||
            normalizedCode == "ERROR_MISSING_EMAIL" ||
            rawMessage.contains("INVALID_EMAIL", ignoreCase = true) ||
            rawMessage.contains("badly formatted", ignoreCase = true)
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.INVALID_EMAIL,
                userMessage = MSG_INVALID_EMAIL,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (normalizedCode == "ERROR_MISSING_PASSWORD") {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.WRONG_PASSWORD,
                userMessage = MSG_EMPTY_PASSWORD,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (isRegistration && (
                isWeakPasswordException ||
                    normalizedCode == "ERROR_WEAK_PASSWORD" ||
                    rawMessage.contains("WEAK_PASSWORD", ignoreCase = true)
                )
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.WEAK_PASSWORD,
                userMessage = MSG_WEAK_PASSWORD,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        if (isRegistration && (
                isUserCollisionException ||
                    normalizedCode == "ERROR_EMAIL_ALREADY_IN_USE" ||
                    normalizedCode == "EMAIL_EXISTS" ||
                    rawMessage.contains("already in use", ignoreCase = true) ||
                    rawMessage.contains("EMAIL_EXISTS", ignoreCase = true)
                )
        ) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.ACCOUNT_EXISTS,
                userMessage = MSG_ACCOUNT_EXISTS,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = false
            )
        }

        val credentialMismatch = isInvalidUserException ||
            isInvalidCredentialsException ||
            normalizedCode == "ERROR_WRONG_PASSWORD" ||
            normalizedCode == "ERROR_INVALID_CREDENTIAL" ||
            normalizedCode == "ERROR_USER_NOT_FOUND" ||
            rawMessage.contains("INVALID_LOGIN_CREDENTIALS", ignoreCase = true) ||
            rawMessage.contains("WRONG_PASSWORD", ignoreCase = true) ||
            rawMessage.contains("INVALID_PASSWORD", ignoreCase = true)

        if (!isRegistration || credentialMismatch) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.WRONG_PASSWORD,
                userMessage = MSG_WRONG_PASSWORD,
                isOfflineOrTransient = false,
                isProviderUnavailable = false,
                shouldCountBruteForceFailure = !isRegistration
            )
        }

        return MappedFirebaseError(
            category = FirebaseErrorCategory.UNKNOWN,
            userMessage = ValidationResult.GENERIC_SIGNUP_ERROR,
            isOfflineOrTransient = false,
            isProviderUnavailable = false,
            shouldCountBruteForceFailure = false
        )
    }

    fun mapAuthException(error: Throwable, isRegistration: Boolean): MappedFirebaseError {
        val causeChain = generateSequence(error) { it.cause }.toList()
        val authCode = causeChain
            .filterIsInstance<FirebaseAuthException>()
            .firstOrNull()
            ?.errorCode
            .orEmpty()
        val combinedMessage = causeChain
            .mapNotNull { it.message?.takeIf(String::isNotBlank) }
            .joinToString(" | ")
        return mapAuthError(
            errorCode = authCode,
            rawMessage = combinedMessage,
            isNetwork = isNetworkThrowable(error),
            isTooManyRequests = causeChain.any { it is FirebaseTooManyRequestsException },
            isWeakPasswordException = causeChain.any { it is FirebaseAuthWeakPasswordException },
            isRegistration = isRegistration,
            isApiNotAvailable = causeChain.any { it is FirebaseApiNotAvailableException },
            isUserCollisionException = causeChain.any { it is FirebaseAuthUserCollisionException },
            isInvalidUserException = causeChain.any { it is FirebaseAuthInvalidUserException },
            isInvalidCredentialsException = causeChain.any { it is FirebaseAuthInvalidCredentialsException }
        )
    }

    fun mapCloudError(
        error: Throwable?,
        isDeviceOnline: Boolean = true,
        fallback: String = MSG_UNKNOWN_FALLBACK
    ): MappedFirebaseError {
        if (error == null) {
            return MappedFirebaseError(FirebaseErrorCategory.UNKNOWN, fallback)
        }
        val causes = generateSequence(error) { it.cause }.toList()
        causes.filterIsInstance<AiQuotaExceededException>().firstOrNull()?.let { quotaErr ->
            return MappedFirebaseError(
                category = FirebaseErrorCategory.RESOURCE_EXHAUSTED,
                userMessage = quotaErr.publicMessage
            )
        }
        causes.filterIsInstance<SupabaseConfigurationException>().firstOrNull()?.let { configErr ->
            return MappedFirebaseError(
                category = FirebaseErrorCategory.FAILED_PRECONDITION,
                userMessage = configErr.message ?: "Supabase cloud sync is not configured yet. Local safety features remain active.",
                isOfflineOrTransient = true
            )
        }
        if (!isDeviceOnline || isNetworkThrowable(error)) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.NETWORK_OFFLINE,
                userMessage = MSG_NETWORK_OFFLINE,
                isOfflineOrTransient = true
            )
        }
        if (causes.any { it is SupabaseAuthRequiredException || it is SupabaseSessionExpiredException }) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.UNAUTHENTICATED,
                userMessage = MSG_UNAUTHENTICATED
            )
        }
        if (causes.any { it is SupabasePermissionException } || SafeHerSupabaseClient.isPermissionDenied(error)) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.PERMISSION_DENIED,
                userMessage = MSG_PERMISSION_DENIED
            )
        }
        if (SafeHerSupabaseClient.isJwtExpiredOrUnauthorized(error)) {
            return MappedFirebaseError(
                category = FirebaseErrorCategory.UNAUTHENTICATED,
                userMessage = MSG_UNAUTHENTICATED
            )
        }
        causes.filterIsInstance<RestException>().firstOrNull()?.let { rest ->
            return mapSupabaseHttpStatus(rest.statusCode, rest.error, fallback)
        }
        causes.filterIsInstance<FirebaseAuthException>().firstOrNull()?.let { authError ->
            return mapAuthException(authError, isRegistration = false)
        }
        return MappedFirebaseError(
            category = FirebaseErrorCategory.UNKNOWN,
            userMessage = fallback
        )
    }

    fun mapFirestoreError(
        error: Throwable?,
        isDeviceOnline: Boolean = true,
        fallback: String = MSG_UNKNOWN_FALLBACK
    ): MappedFirebaseError = mapCloudError(error, isDeviceOnline, fallback)

    fun mapSupabaseHttpStatus(
        statusCode: Int,
        pgCode: String = "",
        fallback: String = MSG_UNKNOWN_FALLBACK
    ): MappedFirebaseError {
        val code = pgCode.trim().uppercase()
        return when {
            statusCode == 401 || code == "PGRST301" || code == "PGRST303" -> MappedFirebaseError(
                category = FirebaseErrorCategory.UNAUTHENTICATED,
                userMessage = MSG_UNAUTHENTICATED
            )
            statusCode == 403 || code == "42501" -> MappedFirebaseError(
                category = FirebaseErrorCategory.PERMISSION_DENIED,
                userMessage = MSG_PERMISSION_DENIED
            )
            statusCode == 429 -> MappedFirebaseError(
                category = FirebaseErrorCategory.RESOURCE_EXHAUSTED,
                userMessage = MSG_RESOURCE_EXHAUSTED,
                isOfflineOrTransient = true
            )
            statusCode in 500..599 || statusCode == 408 -> MappedFirebaseError(
                category = FirebaseErrorCategory.NETWORK_OFFLINE,
                userMessage = MSG_NETWORK_OFFLINE,
                isOfflineOrTransient = true
            )
            code == "42P01" || code == "PGRST205" -> MappedFirebaseError(
                category = FirebaseErrorCategory.FAILED_PRECONDITION,
                userMessage = "Cloud database schema is initializing. Local safety features remain active.",
                isOfflineOrTransient = true
            )
            else -> MappedFirebaseError(
                category = FirebaseErrorCategory.UNKNOWN,
                userMessage = fallback
            )
        }
    }

    fun mapFirestoreCodeName(
        codeName: String,
        fallback: String = MSG_UNKNOWN_FALLBACK
    ): MappedFirebaseError {
        return when (codeName.trim().uppercase()) {
            "PERMISSION_DENIED", "42501", "403" -> MappedFirebaseError(
                category = FirebaseErrorCategory.PERMISSION_DENIED,
                userMessage = MSG_PERMISSION_DENIED
            )
            "UNAUTHENTICATED", "PGRST301", "PGRST303", "401" -> MappedFirebaseError(
                category = FirebaseErrorCategory.UNAUTHENTICATED,
                userMessage = MSG_UNAUTHENTICATED
            )
            "UNAVAILABLE", "DEADLINE_EXCEEDED", "503", "504" -> MappedFirebaseError(
                category = FirebaseErrorCategory.NETWORK_OFFLINE,
                userMessage = MSG_NETWORK_OFFLINE,
                isOfflineOrTransient = true
            )
            "FAILED_PRECONDITION", "42P01", "PGRST205" -> MappedFirebaseError(
                category = FirebaseErrorCategory.FAILED_PRECONDITION,
                userMessage = "Cloud sync is initializing. Local safety features remain active.",
                isOfflineOrTransient = true
            )
            "RESOURCE_EXHAUSTED", "429" -> MappedFirebaseError(
                category = FirebaseErrorCategory.RESOURCE_EXHAUSTED,
                userMessage = MSG_RESOURCE_EXHAUSTED,
                isOfflineOrTransient = true
            )
            else -> MappedFirebaseError(
                category = FirebaseErrorCategory.UNKNOWN,
                userMessage = fallback
            )
        }
    }
}
