package com.example.auth

import android.util.Log
import com.example.core.AuthBruteForceProtector
import com.example.core.SecurityInputValidator
import com.example.core.ThrottleDecision
import com.example.core.ValidationResult
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

private const val EMAIL_AUTH_TAG = "SafeHerEmailAuth"

/**
 * Initializes Firebase Auth strictly for Email/Password authentication
 * and configures localized verification/reset emails using the device language.
 */
fun initializeEmailPasswordAuth(): FirebaseAuth {
    val auth = Firebase.auth
    runCatching { auth.useAppLanguage() }
    return auth
}

/**
 * Shared two-layer brute-force protector for email/password authentication.
 * Returns uniform generic error messages so attackers cannot distinguish invalid
 * accounts, wrong passwords, rate limits, or temporary lockouts.
 */
internal val emailAuthBruteForceProtector = AuthBruteForceProtector(
    publicFailureMessage = ValidationResult.GENERIC_AUTH_ERROR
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
    data class SignedIn(val email: String, val emailVerified: Boolean) : EmailAuthResult
    data class RegisteredVerificationSent(val email: String, val optionalE164Phone: String) : EmailAuthResult
    data class ProviderUnavailable(val userMessage: String) : EmailAuthResult
    data class Failed(val userMessage: String) : EmailAuthResult
}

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
        return EmailRegistrationValidation.Invalid("Please enter a valid full name (letters and spaces only).")
    }

    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "email_register")
    if (emailCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid("Please enter a valid email address.")
    }

    var sanitizedPhone = ""
    if (rawOptionalMobile.isNotBlank()) {
        val phoneCheck = SecurityInputValidator.validateLoginMobileNumber(
            countryCode = countryCode,
            rawLocalNumber = rawOptionalMobile,
            context = "email_register"
        )
        if (phoneCheck is ValidationResult.Invalid) {
            return EmailRegistrationValidation.Invalid(phoneCheck.publicMessage)
        }
        sanitizedPhone = (phoneCheck as ValidationResult.Valid).sanitizedValue
    }

    val passwordCheck = SecurityInputValidator.validateStrongPassword(rawPassword, context = "email_register")
    if (passwordCheck is ValidationResult.Invalid) {
        return EmailRegistrationValidation.Invalid(passwordCheck.publicMessage)
    }

    if (rawPassword != rawConfirmPassword) {
        SecurityInputValidator.recordRejectedSubmission("email_register", "confirmPassword", "password_mismatch")
        return EmailRegistrationValidation.Invalid("Passwords do not match.")
    }

    return EmailRegistrationValidation.Valid(
        fullName = (nameCheck as ValidationResult.Valid).sanitizedValue,
        normalizedEmail = (emailCheck as ValidationResult.Valid).sanitizedValue,
        password = rawPassword,
        optionalE164Phone = sanitizedPhone
    )
}

private fun isNetworkAuthError(e: Exception): Boolean {
    val causes = generateSequence<Throwable>(e) { it.cause }
    return causes.any { cause ->
        cause is FirebaseNetworkException ||
            cause is IOException ||
            cause.message.orEmpty().let { msg ->
                msg.contains("network", ignoreCase = true) ||
                    msg.contains("Unable to resolve host", ignoreCase = true) ||
                    msg.contains("timeout", ignoreCase = true) ||
                    msg.contains("interrupted connection", ignoreCase = true)
            }
    }
}

private fun isEmailProviderUnavailableError(e: Exception): Boolean {
    if (isNetworkAuthError(e)) return true
    val code = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val msg = e.message.orEmpty()
    return code == "ERROR_OPERATION_NOT_ALLOWED" ||
        msg.contains("17006") ||
        msg.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) ||
        msg.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
        msg.contains("PASSWORD_LOGIN_DISABLED", ignoreCase = true) ||
        msg.contains("recaptcha", ignoreCase = true)
}

/**
 * Signs in an existing user using Firebase Email/Password authentication.
 * Enforces input validation, two-layer brute-force throttling, and generic error messages.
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
            emailAuthBruteForceProtector.recordSuccess(input.normalizedEmail)
            onResult(
                EmailAuthResult.SignedIn(
                    email = user?.email.orEmpty().ifBlank { input.normalizedEmail },
                    emailVerified = user?.isEmailVerified == true
                )
            )
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email sign-in failed: ${e::class.java.simpleName}")
            if (isEmailProviderUnavailableError(e)) {
                val msg = if (isNetworkAuthError(e)) {
                    "No internet connection detected. Check your network or tap below to use Local Offline Safety Mode."
                } else {
                    "Email/Password Sign-In must be enabled in Firebase Console (Authentication → Sign-in method). You can continue now in Local Offline Safety Mode."
                }
                onResult(EmailAuthResult.ProviderUnavailable(msg))
            } else {
                val blocked = emailAuthBruteForceProtector.recordFailure(input.normalizedEmail)
                onResult(EmailAuthResult.Failed(blocked.publicMessage))
            }
        }
    }
}

/**
 * Registers a new user with Firebase Email/Password authentication, sets display name,
 * and dispatches an email verification link before granting Firestore access.
 */
fun registerWithEmailPassword(
    fullName: String,
    email: String,
    password: String,
    confirmPassword: String,
    countryCode: String = "+91",
    optionalMobile: String = "",
    scope: CoroutineScope,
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
            if (user != null) {
                runCatching {
                    val profileUpdate = UserProfileChangeRequest.Builder()
                        .setDisplayName(input.fullName)
                        .build()
                    user.updateProfile(profileUpdate).await()
                }
                runCatching {
                    user.sendEmailVerification().await()
                }
            }
            emailAuthBruteForceProtector.recordSuccess(input.normalizedEmail)
            onResult(
                EmailAuthResult.RegisteredVerificationSent(
                    email = input.normalizedEmail,
                    optionalE164Phone = input.optionalE164Phone
                )
            )
        } catch (e: Exception) {
            Log.w(EMAIL_AUTH_TAG, "Email registration failed: ${e::class.java.simpleName}")
            if (isEmailProviderUnavailableError(e)) {
                val msg = if (isNetworkAuthError(e)) {
                    "No internet connection detected. Check your network or tap below to use Local Offline Safety Mode."
                } else {
                    "Email/Password Sign-In must be enabled in Firebase Console (Authentication → Sign-in method). You can continue now in Local Offline Safety Mode."
                }
                onResult(EmailAuthResult.ProviderUnavailable(msg))
            } else {
                // Keep sign-up errors generic to prevent registered-email enumeration
                emailAuthBruteForceProtector.recordFailure(input.normalizedEmail)
                onResult(EmailAuthResult.Failed(ValidationResult.GENERIC_SIGNUP_ERROR))
            }
        }
    }
}

/**
 * Triggers Firebase password reset email while always returning a uniform non-enumerating message.
 */
fun sendPasswordResetEmailSafe(
    rawEmail: String,
    scope: CoroutineScope,
    onComplete: (String) -> Unit
) {
    val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "password_reset")
    if (emailCheck is ValidationResult.Invalid) {
        onComplete("Please enter a valid email address.")
        return
    }
    val cleanEmail = (emailCheck as ValidationResult.Valid).sanitizedValue
    if (emailAuthBruteForceProtector.checkAllowed("reset:$cleanEmail") is ThrottleDecision.Blocked) {
        onComplete(ValidationResult.GENERIC_RESET_MESSAGE)
        return
    }
    scope.launch {
        runCatching {
            Firebase.auth.sendPasswordResetEmail(cleanEmail).await()
        }.onFailure { e ->
            Log.w(EMAIL_AUTH_TAG, "Password reset request returned error: ${e::class.java.simpleName}")
        }
        onComplete(ValidationResult.GENERIC_RESET_MESSAGE)
    }
}

/**
 * Signs out of Firebase Email/Password Auth and clears local offline session state cleanly inside [NonCancellable].
 */
fun performSafeSignOut(
    scope: CoroutineScope,
    beforeSignOut: suspend () -> Unit = {},
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                beforeSignOut()
            } catch (e: Exception) {
                Log.w(EMAIL_AUTH_TAG, "Sign-out pre-cleanup warning: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
