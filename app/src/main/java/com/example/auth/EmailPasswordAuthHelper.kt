package com.example.auth

import android.content.Context
import android.util.Log
import com.example.core.AuthBruteForceProtector
import com.example.core.EncryptedFileThrottleStore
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
    publicFailureMessage = ValidationResult.GENERIC_AUTH_ERROR,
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

    data class ProviderUnavailable(val userMessage: String) : EmailAuthResult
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
    TOO_MANY_REQUESTS,
    WEAK_PASSWORD,
    INVALID_EMAIL,
    EMAIL_ALREADY_IN_USE,
    CREDENTIALS_OR_ACCOUNT
}

internal data class ClassifiedAuthError(
    val kind: ClassifiedAuthErrorKind,
    val userMessage: String,
    val isProviderUnavailable: Boolean,
    val shouldCountBruteForceFailure: Boolean
)

/**
 * Pure field-by-field validation for Email/Password login.
 * Keeps failure messages generic to avoid leaking which field failed or whether an email exists.
 */
fun validateEmailLoginInput(rawEmail: String, rawPassword: String): EmailLoginValidation {
    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "email_login")
    if (emailCheck is ValidationResult.Invalid) {
        return EmailLoginValidation.Invalid(ValidationResult.GENERIC_AUTH_ERROR)
    }
    if (rawPassword.isEmpty() || rawPassword.length > 128) {
        SecurityInputValidator.recordRejectedSubmission("email_login", "password", "empty_or_oversized")
        return EmailLoginValidation.Invalid(ValidationResult.GENERIC_AUTH_ERROR)
    }
    return EmailLoginValidation.Valid(
        normalizedEmail = (emailCheck as ValidationResult.Valid).sanitizedValue,
        password = rawPassword
    )
}

/**
 * Pure field-by-field validation for Email/Password registration.
 * Rejects HTML/script payloads, weak/breached passwords, and mismatched confirmation.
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
        return EmailRegistrationValidation.Invalid(ValidationResult.GENERIC_SIGNUP_ERROR)
    }

    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "email_register")
    if (emailCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid(ValidationResult.GENERIC_SIGNUP_ERROR)
    }

    var sanitizedPhone = ""
    if (rawOptionalMobile.isNotBlank()) {
        val phoneCheck = SecurityInputValidator.validateLoginMobileNumber(
            countryCode = countryCode,
            rawLocalNumber = rawOptionalMobile,
            context = "email_register"
        )
        if (phoneCheck is ValidationResult.Invalid) {
            return EmailRegistrationValidation.Invalid(ValidationResult.GENERIC_SIGNUP_ERROR)
        }
        sanitizedPhone = (phoneCheck as ValidationResult.Valid).sanitizedValue
    }

    val passwordCheck = SecurityInputValidator.validateStrongPassword(rawPassword, context = "email_register")
    if (passwordCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid(ValidationResult.GENERIC_SIGNUP_ERROR)
    }

    if (rawPassword != rawConfirmPassword) {
        SecurityInputValidator.recordRejectedSubmission("email_register", "confirmPassword", "password_mismatch")
        return EmailRegistrationValidation.Invalid(ValidationResult.GENERIC_SIGNUP_ERROR)
    }

    return EmailRegistrationValidation.Valid(
        fullName = (nameCheck as ValidationResult.Valid).sanitizedValue,
        normalizedEmail = (emailCheck as ValidationResult.Valid).sanitizedValue,
        password = rawPassword,
        optionalE164Phone = sanitizedPhone
    )
}

private fun isNetworkAuthError(e: Throwable): Boolean {
    val causes = generateSequence(e) { it.cause }
    return causes.any { cause ->
        cause is FirebaseNetworkException ||
            cause is IOException ||
            cause.message.orEmpty().let { msg ->
                msg.contains("network", ignoreCase = true) ||
                    msg.contains("Unable to resolve host", ignoreCase = true) ||
                    msg.contains("timeout", ignoreCase = true) ||
                    msg.contains("interrupted connection", ignoreCase = true) ||
                    msg.contains("unreachable", ignoreCase = true)
            }
    }
}

/**
 * Pure classifier for Firebase Email/Password authentication errors so every failure mode
 * maps deterministically without leaking sensitive credentials or enumerating accounts.
 */
internal fun classifyFirebaseAuthError(
    errorCode: String,
    rawMessage: String,
    isNetwork: Boolean,
    isTooManyRequests: Boolean,
    isWeakPasswordException: Boolean,
    isRegistration: Boolean
): ClassifiedAuthError {
    if (isNetwork) {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.NETWORK,
            userMessage = "No internet connection detected. Check your network or continue in Local Offline Safety Mode.",
            isProviderUnavailable = true,
            shouldCountBruteForceFailure = false
        )
    }

    val normalizedCode = errorCode.trim().uppercase()
    val providerDisabled = normalizedCode == "ERROR_OPERATION_NOT_ALLOWED" ||
        normalizedCode == "OPERATION_NOT_ALLOWED" ||
        normalizedCode == "ERROR_ADMIN_RESTRICTED_OPERATION" ||
        rawMessage.contains("17006") ||
        rawMessage.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
        rawMessage.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
        rawMessage.contains("PASSWORD_LOGIN_DISABLED", ignoreCase = true) ||
        rawMessage.contains("ADMIN_RESTRICTED_OPERATION", ignoreCase = true)

    if (providerDisabled) {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.PROVIDER_DISABLED,
            userMessage = "Email/Password sign-in is not enabled yet in Firebase Console (Authentication → Sign-in method). Enable it there or continue in Local Offline Safety Mode.",
            isProviderUnavailable = true,
            shouldCountBruteForceFailure = false
        )
    }

    val recaptchaOrAppCheckFailure = rawMessage.contains("recaptcha", ignoreCase = true) ||
        rawMessage.contains("app-check", ignoreCase = true) ||
        rawMessage.contains("app_check", ignoreCase = true) ||
        normalizedCode == "ERROR_APP_NOT_AUTHORIZED" ||
        normalizedCode == "ERROR_MISSING_APP_CREDENTIAL"

    if (recaptchaOrAppCheckFailure) {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.RECAPTCHA_OR_APP_CHECK,
            userMessage = "Security verification with Firebase failed. Check internet/Google Play services and Firebase Authentication settings, or continue in Local Offline Safety Mode.",
            isProviderUnavailable = true,
            shouldCountBruteForceFailure = false
        )
    }

    if (isTooManyRequests ||
        normalizedCode == "ERROR_TOO_MANY_REQUESTS" ||
        rawMessage.contains("TOO_MANY_ATTEMPTS_TRY_LATER", ignoreCase = true)
    ) {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.TOO_MANY_REQUESTS,
            userMessage = "Too many authentication attempts. Please wait a few minutes and try again.",
            isProviderUnavailable = false,
            shouldCountBruteForceFailure = false
        )
    }

    if (isRegistration && (isWeakPasswordException || normalizedCode == "ERROR_WEAK_PASSWORD")) {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.WEAK_PASSWORD,
            userMessage = ValidationResult.GENERIC_SIGNUP_ERROR,
            isProviderUnavailable = false,
            shouldCountBruteForceFailure = false
        )
    }

    if (isRegistration && (
            normalizedCode == "ERROR_EMAIL_ALREADY_IN_USE" ||
                normalizedCode == "EMAIL_EXISTS" ||
                rawMessage.contains("already in use", ignoreCase = true) ||
                rawMessage.contains("EMAIL_EXISTS", ignoreCase = true)
            )
    ) {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.EMAIL_ALREADY_IN_USE,
            // Anti-enumeration: never confirm whether an email address is already registered.
            userMessage = ValidationResult.GENERIC_SIGNUP_ERROR,
            isProviderUnavailable = false,
            shouldCountBruteForceFailure = false
        )
    }

    if (isRegistration && normalizedCode == "ERROR_INVALID_EMAIL") {
        return ClassifiedAuthError(
            kind = ClassifiedAuthErrorKind.INVALID_EMAIL,
            userMessage = ValidationResult.GENERIC_SIGNUP_ERROR,
            isProviderUnavailable = false,
            shouldCountBruteForceFailure = false
        )
    }

    return ClassifiedAuthError(
        kind = ClassifiedAuthErrorKind.CREDENTIALS_OR_ACCOUNT,
        userMessage = if (isRegistration) {
            ValidationResult.GENERIC_SIGNUP_ERROR
        } else {
            ValidationResult.GENERIC_AUTH_ERROR
        },
        isProviderUnavailable = false,
        shouldCountBruteForceFailure = true
    )
}

internal fun classifyAuthException(e: Exception, isRegistration: Boolean): ClassifiedAuthError {
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    return classifyFirebaseAuthError(
        errorCode = authCode,
        rawMessage = e.message.orEmpty(),
        isNetwork = isNetworkAuthError(e),
        isTooManyRequests = e is FirebaseTooManyRequestsException,
        isWeakPasswordException = e is FirebaseAuthWeakPasswordException,
        isRegistration = isRegistration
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
                onResult(EmailAuthResult.ProviderUnavailable(classified.userMessage))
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
                onResult(EmailAuthResult.ProviderUnavailable(classified.userMessage))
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
        onComplete(PasswordResetResult.Failed(ValidationResult.GENERIC_RESET_INPUT_ERROR))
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
