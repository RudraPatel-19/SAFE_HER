package com.example.auth

import android.content.Context
import android.util.Log
import com.example.core.AuthBruteForceProtector
import com.example.core.EncryptedFileThrottleStore
import com.example.core.FirebaseErrorCategory
import com.example.core.FirebaseErrorMapper
import com.example.core.SafeHerNotificationHelper
import com.example.core.SafeHerSecurityLogger
import com.example.core.SecurityInputValidator
import com.example.core.ThrottleDecision
import com.example.core.ValidationResult
import java.util.concurrent.atomic.AtomicBoolean
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseTooManyRequestsException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

private const val EMAIL_AUTH_TAG = "SafeHerEmailAuth"
private val emailThrottleStoreAttached = AtomicBoolean(false)

/**
 * Initializes Firebase Auth strictly for Email/Password authentication
 * and configures localized verification/reset emails using the device language.
 */
fun initializeEmailPasswordAuth(): FirebaseAuth? {
    return runCatching {
        val auth = Firebase.auth
        runCatching { auth.useAppLanguage() }
        auth
    }.onFailure { e ->
        Log.e(EMAIL_AUTH_TAG, "Firebase Auth initialization failed: ${e::class.java.simpleName}")
    }.getOrNull()
}

/**
 * Optional alert dispatch hook invoked when an account hits repeated brute-force failures
 * (for triggering security notification / audit telemetry without leaking lockout state to attacker).
 */
@Volatile
internal var onEmailAuthLockoutAlert: ((maskedEmail: String, lockedUntilMs: Long) -> Unit)? = null

/**
 * Attaches AES-256-GCM persistent storage for email sign-in brute-force throttling so lockouts
 * survive app force-close or device reboot, and wires an on-device security alert notification.
 */
fun ensureEmailAuthThrottlePersistence(context: Context) {
    if (!emailThrottleStoreAttached.compareAndSet(false, true)) return
    val appCtx = context.applicationContext
    emailAuthBruteForceProtector.attachPersistenceStore(
        EncryptedFileThrottleStore(appCtx, "email_auth_throttle.enc")
    )
    if (onEmailAuthLockoutAlert == null) {
        onEmailAuthLockoutAlert = { maskedEmail, _ ->
            runCatching {
                SafeHerNotificationHelper(appCtx).postSafetyAlert(
                    category = "SECURITY",
                    title = "Sign-In Temporarily Locked",
                    message = "Multiple failed sign-in attempts detected for $maskedEmail. Sign-in is locked for 15 minutes.",
                    severity = "WARNING",
                    silent = false
                )
            }
        }
    }
}

/**
 * Shared two-layer brute-force protector for email/password authentication.
 * Returns uniform generic error messages so attackers cannot distinguish invalid
 * accounts, wrong passwords, rate limits, or temporary lockouts.
 */
internal val emailAuthBruteForceProtector = AuthBruteForceProtector(
    publicFailureMessage = FirebaseErrorMapper.MSG_WRONG_PASSWORD,
    onAccountLocked = { normalizedAccount, lockedUntilMs ->
        val masked = SafeHerSecurityLogger.maskEmail(normalizedAccount).ifBlank { "account" }
        SafeHerSecurityLogger.logEvent(
            category = "AUTH_LOCKOUT",
            message = "Temporary 15-minute sign-in lockout triggered for $masked after repeated failures.",
            severity = "WARN"
        )
        onEmailAuthLockoutAlert?.invoke(masked, lockedUntilMs)
    }
)

sealed interface EmailLoginValidation {
    data class Valid(val normalizedEmail: String, val password: String) : EmailLoginValidation
    data class Invalid(val publicMessage: String) : EmailLoginValidation
}

sealed interface EmailRegistrationValidation {
    data class Valid(
        val fullName: String,
        val normalizedEmail: String,
        val password: String,
        val optionalE164Phone: String
    ) : EmailRegistrationValidation

    data class Invalid(val publicMessage: String) : EmailRegistrationValidation
}

sealed interface EmailAuthResult {
    data class SignedIn(
        val email: String,
        val emailVerified: Boolean,
        val userId: String = ""
    ) : EmailAuthResult

    data class RegisteredVerificationSent(
        val email: String,
        val optionalE164Phone: String,
        val verificationEmailSent: Boolean = true,
        val userId: String = ""
    ) : EmailAuthResult

    data class ProviderUnavailable(
        val userMessage: String,
        val isProviderDisabled: Boolean = false
    ) : EmailAuthResult
    data class Failed(val userMessage: String) : EmailAuthResult
}

sealed interface PasswordResetResult {
    data class Sent(val message: String) : PasswordResetResult
    data class Failed(val message: String) : PasswordResetResult
}

sealed interface EmailVerificationRefreshResult {
    data object Verified : EmailVerificationRefreshResult
    data class StillUnverified(val message: String) : EmailVerificationRefreshResult
    data class Failed(val message: String) : EmailVerificationRefreshResult
}

sealed interface EmailVerificationResendResult {
    data class Sent(val message: String) : EmailVerificationResendResult
    data class Failed(val message: String) : EmailVerificationResendResult
}

internal enum class ClassifiedAuthErrorKind {
    NETWORK,
    PROVIDER_DISABLED,
    RECAPTCHA_OR_APP_CHECK,
    PLAY_SERVICES_UNAVAILABLE,
    TOO_MANY_REQUESTS,
    WEAK_PASSWORD,
    INVALID_EMAIL,
    EMAIL_ALREADY_IN_USE,
    ACCOUNT_DISABLED,
    DIFFERENT_CREDENTIAL,
    REQUIRES_RECENT_LOGIN,
    CREDENTIALS_OR_ACCOUNT
}

internal data class ClassifiedAuthError(
    val kind: ClassifiedAuthErrorKind,
    val userMessage: String,
    val isProviderUnavailable: Boolean,
    val shouldCountBruteForceFailure: Boolean,
    val isProviderDisabled: Boolean = false
)

/**
 * Pure field-by-field validation for Email/Password login.
 * Provides clear client-side feedback for malformed email or empty password without leaking backend account state.
 */
fun validateEmailLoginInput(rawEmail: String, rawPassword: String): EmailLoginValidation {
    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "email_login")
    if (emailCheck is ValidationResult.Invalid) {
        return EmailLoginValidation.Invalid(FirebaseErrorMapper.MSG_INVALID_EMAIL)
    }
    if (rawPassword.isEmpty() || rawPassword.length > 128) {
        SecurityInputValidator.recordRejectedSubmission("email_login", "password", "empty_or_oversized")
        return EmailLoginValidation.Invalid(FirebaseErrorMapper.MSG_EMPTY_PASSWORD)
    }
    return EmailLoginValidation.Valid(
        normalizedEmail = (emailCheck as ValidationResult.Valid).sanitizedValue,
        password = rawPassword
    )
}

/**
 * Pure field-by-field validation for Email/Password registration.
 * Rejects HTML/script payloads, malformed emails, weak/breached passwords, and mismatched confirmation
 * with clear actionable messages.
 */
fun validateEmailRegistrationInput(
    rawFullName: String,
    rawEmail: String,
    rawPassword: String,
    rawConfirmPassword: String,
    countryCode: String = "+91",
    rawOptionalMobile: String = ""
): EmailRegistrationValidation {
    val nameCheck = SecurityInputValidator.validateName(rawFullName, fieldName = "fullName", context = "email_register")
    if (nameCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid(FirebaseErrorMapper.MSG_INVALID_NAME)
    }

    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "email_register")
    if (emailCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid(FirebaseErrorMapper.MSG_INVALID_EMAIL)
    }

    var sanitizedPhone = ""
    if (rawOptionalMobile.isNotBlank()) {
        val phoneCheck = SecurityInputValidator.validateLoginMobileNumber(
            countryCode = countryCode,
            rawLocalNumber = rawOptionalMobile,
            context = "email_register"
        )
        if (phoneCheck is ValidationResult.Invalid) {
            return EmailRegistrationValidation.Invalid(FirebaseErrorMapper.MSG_INVALID_PHONE)
        }
        sanitizedPhone = (phoneCheck as ValidationResult.Valid).sanitizedValue
    }

    val passwordCheck = SecurityInputValidator.validateStrongPassword(rawPassword, context = "email_register")
    if (passwordCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid(FirebaseErrorMapper.MSG_WEAK_PASSWORD)
    }

    if (rawPassword != rawConfirmPassword) {
        SecurityInputValidator.recordRejectedSubmission("email_register", "confirmPassword", "password_mismatch")
        return EmailRegistrationValidation.Invalid(FirebaseErrorMapper.MSG_PASSWORD_MISMATCH)
    }

    return EmailRegistrationValidation.Valid(
        fullName = (nameCheck as ValidationResult.Valid).sanitizedValue,
        normalizedEmail = (emailCheck as ValidationResult.Valid).sanitizedValue,
        password = rawPassword,
        optionalE164Phone = sanitizedPhone
    )
}

private fun toClassifiedAuthError(mapped: com.example.core.MappedFirebaseError): ClassifiedAuthError {
    val kind = when (mapped.category) {
        FirebaseErrorCategory.NETWORK_OFFLINE -> ClassifiedAuthErrorKind.NETWORK
        FirebaseErrorCategory.PROVIDER_DISABLED -> ClassifiedAuthErrorKind.PROVIDER_DISABLED
        FirebaseErrorCategory.RECAPTCHA_OR_APP_CHECK -> ClassifiedAuthErrorKind.RECAPTCHA_OR_APP_CHECK
        FirebaseErrorCategory.PLAY_SERVICES_UNAVAILABLE -> ClassifiedAuthErrorKind.PLAY_SERVICES_UNAVAILABLE
        FirebaseErrorCategory.TOO_MANY_REQUESTS -> ClassifiedAuthErrorKind.TOO_MANY_REQUESTS
        FirebaseErrorCategory.WEAK_PASSWORD -> ClassifiedAuthErrorKind.WEAK_PASSWORD
        FirebaseErrorCategory.INVALID_EMAIL -> ClassifiedAuthErrorKind.INVALID_EMAIL
        FirebaseErrorCategory.ACCOUNT_EXISTS -> ClassifiedAuthErrorKind.EMAIL_ALREADY_IN_USE
        FirebaseErrorCategory.ACCOUNT_DISABLED -> ClassifiedAuthErrorKind.ACCOUNT_DISABLED
        FirebaseErrorCategory.DIFFERENT_CREDENTIAL -> ClassifiedAuthErrorKind.DIFFERENT_CREDENTIAL
        FirebaseErrorCategory.REQUIRES_RECENT_LOGIN -> ClassifiedAuthErrorKind.REQUIRES_RECENT_LOGIN
        else -> ClassifiedAuthErrorKind.CREDENTIALS_OR_ACCOUNT
    }
    return ClassifiedAuthError(
        kind = kind,
        userMessage = mapped.userMessage,
        isProviderUnavailable = mapped.isProviderUnavailable,
        shouldCountBruteForceFailure = mapped.shouldCountBruteForceFailure,
        isProviderDisabled = mapped.isProviderDisabled
    )
}

/**
 * Pure classifier for Firebase Email/Password authentication errors backed by [FirebaseErrorMapper].
 */
internal fun classifyFirebaseAuthError(
    errorCode: String,
    rawMessage: String,
    isNetwork: Boolean,
    isTooManyRequests: Boolean,
    isWeakPasswordException: Boolean,
    isRegistration: Boolean
): ClassifiedAuthError {
    val mapped = FirebaseErrorMapper.mapAuthError(
        errorCode = errorCode,
        rawMessage = rawMessage,
        isNetwork = isNetwork,
        isTooManyRequests = isTooManyRequests,
        isWeakPasswordException = isWeakPasswordException,
        isRegistration = isRegistration
    )
    return toClassifiedAuthError(mapped)
}

internal fun classifyAuthException(e: Exception, isRegistration: Boolean): ClassifiedAuthError {
    return toClassifiedAuthError(
        FirebaseErrorMapper.mapAuthException(e, isRegistration = isRegistration)
    )
}

/**
 * Signs in an existing user using Firebase Email/Password authentication (`signInWithEmailAndPassword`).
 * Enforces input validation, two-layer brute-force throttling, and generic credential errors.
 */
fun signInWithEmailPassword(
    email: String,
    password: String,
    scope: CoroutineScope,
    onResult: (EmailAuthResult) -> Unit
) {
    val validated = validateEmailLoginInput(email, password)
    if (validated is EmailLoginValidation.Invalid) {
        onResult(EmailAuthResult.Failed(validated.publicMessage))
        return
    }
    val input = validated as EmailLoginValidation.Valid

    when (val throttle = emailAuthBruteForceProtector.checkAllowed(input.normalizedEmail)) {
        is ThrottleDecision.Blocked -> {
            onResult(EmailAuthResult.Failed(throttle.publicMessage))
            return
        }
        ThrottleDecision.Allowed -> Unit
    }

    scope.launch {
        try {
            val authResult = Firebase.auth
                .signInWithEmailAndPassword(input.normalizedEmail, input.password)
                .await()
            val user = authResult.user
            withContext(NonCancellable) {
                emailAuthBruteForceProtector.recordSuccess(input.normalizedEmail)
                onResult(
                    EmailAuthResult.SignedIn(
                        email = user?.email.orEmpty().ifBlank { input.normalizedEmail },
                        emailVerified = user?.isEmailVerified == true,
                        userId = user?.uid.orEmpty()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            Log.w(EMAIL_AUTH_TAG, "Email sign-in failed [${e::class.java.simpleName}, code=$errorCode]")
            val classified = classifyAuthException(e, isRegistration = false)
            if (classified.isProviderUnavailable) {
                onResult(
                    EmailAuthResult.ProviderUnavailable(
                        userMessage = classified.userMessage,
                        isProviderDisabled = classified.isProviderDisabled
                    )
                )
            } else if (classified.shouldCountBruteForceFailure) {
                val blocked = emailAuthBruteForceProtector.recordFailure(input.normalizedEmail)
                onResult(EmailAuthResult.Failed(blocked.publicMessage))
            } else {
                onResult(EmailAuthResult.Failed(classified.userMessage))
            }
        }
    }
}

/**
 * Registers a new user with Firebase Email/Password authentication (`createUserWithEmailAndPassword`),
 * sets the profile display name, and dispatches an email verification link inside [NonCancellable]
 * so screen transitions triggered by Firebase's AuthStateListener cannot cancel post-signup steps.
 */
fun registerWithEmailPassword(
    fullName: String,
    email: String,
    password: String,
    confirmPassword: String,
    countryCode: String = "+91",
    optionalMobile: String = "",
    scope: CoroutineScope,
    onPhoneSaved: (suspend (String) -> Unit)? = null,
    onResult: (EmailAuthResult) -> Unit
) {
    val validated = validateEmailRegistrationInput(
        rawFullName = fullName,
        rawEmail = email,
        rawPassword = password,
        rawConfirmPassword = confirmPassword,
        countryCode = countryCode,
        rawOptionalMobile = optionalMobile
    )
    if (validated is EmailRegistrationValidation.Invalid) {
        onResult(EmailAuthResult.Failed(validated.publicMessage))
        return
    }
    val input = validated as EmailRegistrationValidation.Valid

    when (val throttle = emailAuthBruteForceProtector.checkAllowed(input.normalizedEmail)) {
        is ThrottleDecision.Blocked -> {
            onResult(EmailAuthResult.Failed(throttle.publicMessage))
            return
        }
        ThrottleDecision.Allowed -> Unit
    }

    scope.launch {
        try {
            val authResult = Firebase.auth
                .createUserWithEmailAndPassword(input.normalizedEmail, input.password)
                .await()
            val user = authResult.user
            withContext(NonCancellable) {
                var verificationSent = false
                if (user != null) {
                    runCatching {
                        val profileUpdate = UserProfileChangeRequest.Builder()
                            .setDisplayName(input.fullName)
                            .build()
                        user.updateProfile(profileUpdate).await()
                    }.onFailure { profileErr ->
                        Log.w(EMAIL_AUTH_TAG, "Display name update warning: ${profileErr::class.java.simpleName}")
                    }
                    verificationSent = runCatching {
                        user.sendEmailVerification().await()
                    }.onFailure { verifyErr ->
                        Log.w(EMAIL_AUTH_TAG, "Verification email warning: ${verifyErr::class.java.simpleName}")
                    }.isSuccess
                }
                if (input.optionalE164Phone.isNotBlank() && onPhoneSaved != null) {
                    runCatching { onPhoneSaved(input.optionalE164Phone) }
                }
                emailAuthBruteForceProtector.recordSuccess(input.normalizedEmail)
                onResult(
                    EmailAuthResult.RegisteredVerificationSent(
                        email = user?.email.orEmpty().ifBlank { input.normalizedEmail },
                        optionalE164Phone = input.optionalE164Phone,
                        verificationEmailSent = verificationSent,
                        userId = user?.uid.orEmpty()
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            Log.w(EMAIL_AUTH_TAG, "Email registration failed [${e::class.java.simpleName}, code=$errorCode]")
            val classified = classifyAuthException(e, isRegistration = true)
            if (classified.isProviderUnavailable) {
                onResult(
                    EmailAuthResult.ProviderUnavailable(
                        userMessage = classified.userMessage,
                        isProviderDisabled = classified.isProviderDisabled
                    )
                )
            } else {
                if (classified.shouldCountBruteForceFailure) {
                    emailAuthBruteForceProtector.recordFailure(input.normalizedEmail)
                }
                onResult(EmailAuthResult.Failed(classified.userMessage))
            }
        }
    }
}

/**
 * Triggers Firebase password reset email while keeping account existence non-enumerating
 * and surfacing genuine network or configuration issues cleanly.
 */
fun sendPasswordResetEmailSafe(
    rawEmail: String,
    scope: CoroutineScope,
    onComplete: (PasswordResetResult) -> Unit
) {
    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "password_reset")
    if (emailCheck is ValidationResult.Invalid) {
        onComplete(PasswordResetResult.Failed(FirebaseErrorMapper.MSG_INVALID_EMAIL))
        return
    }
    val cleanEmail = (emailCheck as ValidationResult.Valid).sanitizedValue
    if (emailAuthBruteForceProtector.checkAllowed("reset:$cleanEmail") is ThrottleDecision.Blocked) {
        onComplete(PasswordResetResult.Sent(ValidationResult.GENERIC_RESET_MESSAGE))
        return
    }
    scope.launch {
        try {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
            onComplete(PasswordResetResult.Sent(ValidationResult.GENERIC_RESET_MESSAGE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
            Log.w(EMAIL_AUTH_TAG, "Password reset error [${e::class.java.simpleName}, code=$errorCode]")
            val classified = classifyAuthException(e, isRegistration = false)
            when (classified.kind) {
                ClassifiedAuthErrorKind.NETWORK,
                ClassifiedAuthErrorKind.PROVIDER_DISABLED,
                ClassifiedAuthErrorKind.RECAPTCHA_OR_APP_CHECK,
                ClassifiedAuthErrorKind.TOO_MANY_REQUESTS -> {
                    onComplete(PasswordResetResult.Failed(classified.userMessage))
                }
                else -> {
                    // Never confirm whether an email address is registered
                    onComplete(PasswordResetResult.Sent(ValidationResult.GENERIC_RESET_MESSAGE))
                }
            }
        }
    }
}

/**
 * Reloads the current Firebase user and forces an ID token refresh when verified so
 * Firestore security rules (`request.auth.token.email_verified == true`) immediately authorize access.
 */
suspend fun refreshEmailVerificationStatus(user: FirebaseUser): EmailVerificationRefreshResult {
    return try {
        user.reload().await()
        val refreshed = Firebase.auth.currentUser ?: user
        if (refreshed.isEmailVerified) {
            runCatching { refreshed.getIdToken(true).await() }
            EmailVerificationRefreshResult.Verified
        } else {
            EmailVerificationRefreshResult.StillUnverified(
                "Email not verified yet. Open the verification link in your inbox, then tap Continue."
            )
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        Log.w(EMAIL_AUTH_TAG, "Verification refresh failed [${e::class.java.simpleName}, code=$errorCode]")
        val classified = classifyAuthException(e, isRegistration = false)
        val msg = when (classified.kind) {
            ClassifiedAuthErrorKind.NETWORK,
            ClassifiedAuthErrorKind.TOO_MANY_REQUESTS -> classified.userMessage
            else -> "Could not check verification status right now. Please try again."
        }
        EmailVerificationRefreshResult.Failed(msg)
    }
}

/**
 * Resends the Firebase email verification link with clear loading/success/error results.
 */
suspend fun resendEmailVerificationSafe(user: FirebaseUser): EmailVerificationResendResult {
    return try {
        user.sendEmailVerification().await()
        EmailVerificationResendResult.Sent(
            "Verification email sent. Please check your inbox and spam folder."
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        Log.w(EMAIL_AUTH_TAG, "Verification resend failed [${e::class.java.simpleName}, code=$errorCode]")
        val classified = classifyAuthException(e, isRegistration = false)
        val msg = when (classified.kind) {
            ClassifiedAuthErrorKind.NETWORK,
            ClassifiedAuthErrorKind.TOO_MANY_REQUESTS,
            ClassifiedAuthErrorKind.PROVIDER_DISABLED -> classified.userMessage
            else -> "Could not send verification email right now. Please try again shortly."
        }
        EmailVerificationResendResult.Failed(msg)
    }
}

/**
 * Signs out of Firebase Auth, clears Jetpack Credential Manager state when [context] is provided,
 * and cleans up local offline session state cleanly inside [NonCancellable].
 */
fun performSafeSignOut(
    scope: CoroutineScope,
    context: android.content.Context? = null,
    beforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                beforeSignOut()
            } catch (e: Exception) {
                Log.w(EMAIL_AUTH_TAG, "Sign-out pre-cleanup warning: ${e::class.java.simpleName}")
            }
            if (context != null) {
                clearGoogleCredentialState(context)
            }
            runCatching { Firebase.auth.signOut() }
                .onFailure { err ->
                    Log.w(EMAIL_AUTH_TAG, "Firebase sign-out skipped: ${err::class.java.simpleName}")
                }
            onSignOutComplete()
        }
    }
}
