package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.auth.ClassifiedAuthErrorKind
import com.example.auth.EmailAuthResult
import com.example.auth.EmailLoginValidation
import com.example.auth.EmailRegistrationValidation
import com.example.auth.EmailVerificationRefreshResult
import com.example.auth.EmailVerificationResendResult
import com.example.auth.GoogleAuthResult
import com.example.auth.PasswordResetResult
import com.example.auth.classifyAuthException
import com.example.auth.clearGoogleCredentialState
import com.example.auth.emailAuthBruteForceProtector
import com.example.auth.performInteractiveGoogleSignIn
import com.example.auth.refreshEmailVerificationStatus
import com.example.auth.resendEmailVerificationSafe
import com.example.auth.validateEmailLoginInput
import com.example.auth.validateEmailRegistrationInput
import com.example.core.AuthBruteForceProtector
import com.example.core.SecurityInputValidator
import com.example.core.ThrottleDecision
import com.example.core.ValidationResult
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val AUTH_REPO_TAG = "SafeHerAuthRepository"

/**
 * Reactive UI/operation state exposed by [AuthRepository] for login and registration flows.
 */
sealed interface AuthOperationState {
    data object Idle : AuthOperationState
    data class Loading(val message: String) : AuthOperationState
    data class Success(val result: EmailAuthResult, val message: String) : AuthOperationState
    data class Error(val message: String, val providerUnavailable: Boolean = false) : AuthOperationState
}

/**
 * Low-level authentication transport abstraction backed by Firebase Auth in production
 * and replaceable with fakes in JVM unit tests.
 */
interface EmailPasswordAuthBackend {
    suspend fun createUserWithEmailAndPassword(
        fullName: String,
        email: String,
        password: String
    ): BackendRegistrationOutcome

    suspend fun signInWithEmailAndPassword(
        email: String,
        password: String
    ): BackendLoginOutcome

    suspend fun sendPasswordResetEmail(email: String)

    fun signOut()
}

/**
 * Testable abstraction for Android Google Sign-In backed by Jetpack Credential Manager + Firebase Auth.
 */
interface GoogleAuthBackend {
    suspend fun signInInteractive(context: Context?): GoogleAuthResult
    suspend fun clearCredentialState(context: Context?) {}
}

class CredentialManagerGoogleAuthBackend : GoogleAuthBackend {
    override suspend fun signInInteractive(context: Context?): GoogleAuthResult {
        val hostContext = context
            ?: return GoogleAuthResult.Failed("Activity context required for Google Sign-In.")
        return performInteractiveGoogleSignIn(hostContext)
    }

    override suspend fun clearCredentialState(context: Context?) {
        if (context != null) {
            clearGoogleCredentialState(context)
        }
    }
}

data class BackendRegistrationOutcome(
    val email: String,
    val verificationEmailSent: Boolean,
    val userId: String = ""
)

data class BackendLoginOutcome(
    val email: String,
    val emailVerified: Boolean,
    val userId: String = ""
)

/**
 * Default Firebase Auth implementation using `createUserWithEmailAndPassword()`
 * and `signInWithEmailAndPassword()`.
 */
class FirebaseEmailPasswordAuthBackend(
    private val authProvider: () -> FirebaseAuth = { Firebase.auth }
) : EmailPasswordAuthBackend {

    override suspend fun createUserWithEmailAndPassword(
        fullName: String,
        email: String,
        password: String
    ): BackendRegistrationOutcome {
        val authResult = authProvider()
            .createUserWithEmailAndPassword(email, password)
            .await()
        val user = authResult.user
        return withContext(NonCancellable) {
            var verificationSent = false
            if (user != null) {
                runCatching {
                    val profileUpdate = UserProfileChangeRequest.Builder()
                        .setDisplayName(fullName)
                        .build()
                    user.updateProfile(profileUpdate).await()
                }.onFailure { err ->
                    Log.w(AUTH_REPO_TAG, "Display name update warning: ${err::class.java.simpleName}")
                }
                verificationSent = runCatching {
                    user.sendEmailVerification().await()
                }.onFailure { err ->
                    Log.w(AUTH_REPO_TAG, "Verification email warning: ${err::class.java.simpleName}")
                }.isSuccess
            }
            BackendRegistrationOutcome(
                email = user?.email.orEmpty().ifBlank { email },
                verificationEmailSent = verificationSent,
                userId = user?.uid.orEmpty()
            )
        }
    }

    override suspend fun signInWithEmailAndPassword(
        email: String,
        password: String
    ): BackendLoginOutcome {
        val authResult = authProvider()
            .signInWithEmailAndPassword(email, password)
            .await()
        val user = authResult.user
        return BackendLoginOutcome(
            email = user?.email.orEmpty().ifBlank { email },
            emailVerified = user?.isEmailVerified == true,
            userId = user?.uid.orEmpty()
        )
    }

    override suspend fun sendPasswordResetEmail(email: String) {
        authProvider().sendPasswordResetEmail(email).await()
    }

    override fun signOut() {
        authProvider().signOut()
    }
}

/**
 * Repository managing Firebase Email/Password registration, login, password reset,
 * verification refresh, and reactive loading/success/error states.
 */
class AuthRepository(
    private val backend: EmailPasswordAuthBackend = FirebaseEmailPasswordAuthBackend(),
    private val googleBackend: GoogleAuthBackend = CredentialManagerGoogleAuthBackend(),
    private val authProvider: () -> FirebaseAuth = { Firebase.auth },
    private val bruteForceProtector: AuthBruteForceProtector = emailAuthBruteForceProtector
) {
    private val _authState = MutableStateFlow<AuthOperationState>(AuthOperationState.Idle)
    val authState: StateFlow<AuthOperationState> = _authState.asStateFlow()

    fun resetState() {
        _authState.value = AuthOperationState.Idle
    }

    /**
     * Checks whether a valid Firebase user session is already active to avoid unnecessary login calls.
     */
    fun hasActiveSession(): Boolean = runCatching { authProvider().currentUser != null }.getOrDefault(false)

    /**
     * Registers a new account using `createUserWithEmailAndPassword()` with full validation,
     * brute-force protection, Firestore profile creation via [onCreateProfile], and [authState] updates.
     */
    suspend fun register(
        fullName: String,
        email: String,
        password: String,
        confirmPassword: String,
        countryCode: String = "+91",
        optionalMobile: String = "",
        onPhoneSaved: (suspend (String) -> Unit)? = null,
        onCreateProfile: (suspend (uid: String, fullName: String, email: String, phone: String) -> Result<Unit>)? = null
    ): EmailAuthResult {
        if (_authState.value is AuthOperationState.Loading) {
            return EmailAuthResult.Failed("An authentication request is already in progress.")
        }

        val validated = validateEmailRegistrationInput(
            rawFullName = fullName,
            rawEmail = email,
            rawPassword = password,
            rawConfirmPassword = confirmPassword,
            countryCode = countryCode,
            rawOptionalMobile = optionalMobile
        )
        if (validated is EmailRegistrationValidation.Invalid) {
            _authState.value = AuthOperationState.Error(validated.publicMessage)
            return EmailAuthResult.Failed(validated.publicMessage)
        }
        val input = validated as EmailRegistrationValidation.Valid

        when (val throttle = bruteForceProtector.checkAllowed(input.normalizedEmail)) {
            is ThrottleDecision.Blocked -> {
                _authState.value = AuthOperationState.Error(throttle.publicMessage)
                return EmailAuthResult.Failed(throttle.publicMessage)
            }
            ThrottleDecision.Allowed -> Unit
        }

        _authState.value = AuthOperationState.Loading("Creating your account...")

        return try {
            val outcome = backend.createUserWithEmailAndPassword(
                fullName = input.fullName,
                email = input.normalizedEmail,
                password = input.password
            )
            withContext(NonCancellable) {
                if (input.optionalE164Phone.isNotBlank() && onPhoneSaved != null) {
                    runCatching { onPhoneSaved(input.optionalE164Phone) }
                }
                if (onCreateProfile != null) {
                    val profileResult = runCatching {
                        onCreateProfile(
                            outcome.userId,
                            input.fullName,
                            outcome.email,
                            input.optionalE164Phone
                        )
                    }.getOrElse { Result.failure(it) }
                    if (profileResult.isFailure) {
                        logAuthFailure(
                            "Firestore profile sync warning",
                            profileResult.exceptionOrNull() as? Exception
                                ?: IllegalStateException("Profile creation failed")
                        )
                    }
                }
                bruteForceProtector.recordSuccess(input.normalizedEmail)
                val result = EmailAuthResult.RegisteredVerificationSent(
                    email = outcome.email,
                    optionalE164Phone = input.optionalE164Phone,
                    verificationEmailSent = outcome.verificationEmailSent,
                    userId = outcome.userId
                )
                val successMsg = if (outcome.verificationEmailSent) {
                    "Account created! Welcome to SafeHer (verification link sent to ${outcome.email})."
                } else {
                    "Account created! Welcome to SafeHer."
                }
                _authState.value = AuthOperationState.Success(result, successMsg)
                result
            }
        } catch (e: CancellationException) {
            if (_authState.value is AuthOperationState.Loading) {
                _authState.value = AuthOperationState.Idle
            }
            throw e
        } catch (e: Exception) {
            logAuthFailure("Registration", e)
            val classified = classifyAuthException(e, isRegistration = true)
            if (classified.isProviderUnavailable) {
                _authState.value = AuthOperationState.Error(
                    message = classified.userMessage,
                    providerUnavailable = true
                )
                EmailAuthResult.ProviderUnavailable(classified.userMessage)
            } else {
                if (classified.shouldCountBruteForceFailure) {
                    bruteForceProtector.recordFailure(input.normalizedEmail)
                }
                _authState.value = AuthOperationState.Error(classified.userMessage)
                EmailAuthResult.Failed(classified.userMessage)
            }
        }
    }

    /**
     * Signs in an existing account using `signInWithEmailAndPassword()` with validation,
     * brute-force throttling, generic anti-enumeration errors, and [authState] updates.
     */
    suspend fun login(
        email: String,
        password: String
    ): EmailAuthResult {
        if (_authState.value is AuthOperationState.Loading) {
            return EmailAuthResult.Failed("An authentication request is already in progress.")
        }

        val validated = validateEmailLoginInput(email, password)
        if (validated is EmailLoginValidation.Invalid) {
            _authState.value = AuthOperationState.Error(validated.publicMessage)
            return EmailAuthResult.Failed(validated.publicMessage)
        }
        val input = validated as EmailLoginValidation.Valid

        when (val throttle = bruteForceProtector.checkAllowed(input.normalizedEmail)) {
            is ThrottleDecision.Blocked -> {
                _authState.value = AuthOperationState.Error(throttle.publicMessage)
                return EmailAuthResult.Failed(throttle.publicMessage)
            }
            ThrottleDecision.Allowed -> Unit
        }

        _authState.value = AuthOperationState.Loading("Signing you in...")

        return try {
            val outcome = backend.signInWithEmailAndPassword(
                email = input.normalizedEmail,
                password = input.password
            )
            withContext(NonCancellable) {
                bruteForceProtector.recordSuccess(input.normalizedEmail)
                val result = EmailAuthResult.SignedIn(
                    email = outcome.email,
                    emailVerified = outcome.emailVerified,
                    userId = outcome.userId
                )
                val successMsg = "Signed in successfully."
                _authState.value = AuthOperationState.Success(result, successMsg)
                result
            }
        } catch (e: CancellationException) {
            if (_authState.value is AuthOperationState.Loading) {
                _authState.value = AuthOperationState.Idle
            }
            throw e
        } catch (e: Exception) {
            logAuthFailure("Sign-in", e)
            val classified = classifyAuthException(e, isRegistration = false)
            if (classified.isProviderUnavailable) {
                _authState.value = AuthOperationState.Error(
                    message = classified.userMessage,
                    providerUnavailable = true
                )
                EmailAuthResult.ProviderUnavailable(classified.userMessage)
            } else if (classified.shouldCountBruteForceFailure) {
                val blocked = bruteForceProtector.recordFailure(input.normalizedEmail)
                _authState.value = AuthOperationState.Error(blocked.publicMessage)
                EmailAuthResult.Failed(blocked.publicMessage)
            } else {
                _authState.value = AuthOperationState.Error(classified.userMessage)
                EmailAuthResult.Failed(classified.userMessage)
            }
        }
    }

    /**
     * Dispatches a password reset email while preventing registered-account enumeration.
     */
    suspend fun sendPasswordReset(rawEmail: String): PasswordResetResult {
        val emailCheck = SecurityInputValidator.validateEmail(rawEmail, context = "password_reset")
        if (emailCheck is ValidationResult.Invalid) {
            return PasswordResetResult.Failed(ValidationResult.GENERIC_RESET_INPUT_ERROR)
        }
        val cleanEmail = (emailCheck as ValidationResult.Valid).sanitizedValue
        if (bruteForceProtector.checkAllowed("reset:$cleanEmail") is ThrottleDecision.Blocked) {
            return PasswordResetResult.Sent(ValidationResult.GENERIC_RESET_MESSAGE)
        }
        return try {
            backend.sendPasswordResetEmail(cleanEmail)
            PasswordResetResult.Sent(ValidationResult.GENERIC_RESET_MESSAGE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            logAuthFailure("Password reset", e)
            val classified = classifyAuthException(e, isRegistration = false)
            when (classified.kind) {
                ClassifiedAuthErrorKind.NETWORK,
                ClassifiedAuthErrorKind.PROVIDER_DISABLED,
                ClassifiedAuthErrorKind.RECAPTCHA_OR_APP_CHECK,
                ClassifiedAuthErrorKind.TOO_MANY_REQUESTS -> PasswordResetResult.Failed(classified.userMessage)
                else -> PasswordResetResult.Sent(ValidationResult.GENERIC_RESET_MESSAGE)
            }
        }
    }

    suspend fun refreshEmailVerification(): EmailVerificationRefreshResult {
        val user = authProvider().currentUser
            ?: return EmailVerificationRefreshResult.Failed("Authentication session required.")
        return refreshEmailVerificationStatus(user)
    }

    suspend fun resendEmailVerification(): EmailVerificationResendResult {
        val user = authProvider().currentUser
            ?: return EmailVerificationResendResult.Failed("Authentication session required.")
        return resendEmailVerificationSafe(user)
    }

    /**
     * Authenticates on Android via Jetpack Credential Manager + Firebase GoogleAuthProvider,
     * synchronizes `users/{uid}` in Firestore non-destructively, and maps cancellation,
     * missing Google account, network errors, invalid credentials, and duplicate-account collisions.
     */
    suspend fun signInWithGoogle(
        context: Context?,
        onSyncProfile: (suspend (uid: String, displayName: String, email: String, photoUrl: String) -> Result<Unit>)? = null
    ): GoogleAuthResult {
        if (_authState.value is AuthOperationState.Loading) {
            return GoogleAuthResult.Failed("An authentication request is already in progress.")
        }

        _authState.value = AuthOperationState.Loading("Connecting to Google...")

        return try {
            when (val result = googleBackend.signInInteractive(context)) {
                is GoogleAuthResult.SignedIn -> {
                    withContext(NonCancellable) {
                        if (onSyncProfile != null) {
                            val syncRes = runCatching {
                                onSyncProfile(
                                    result.uid,
                                    result.displayName,
                                    result.email,
                                    result.photoUrl
                                )
                            }.getOrElse { Result.failure(it) }
                            if (syncRes.isFailure) {
                                logAuthFailure(
                                    "Google Firestore profile sync warning",
                                    syncRes.exceptionOrNull() as? Exception
                                        ?: IllegalStateException("Profile sync failed")
                                )
                            }
                        }
                        val mappedEmailResult = EmailAuthResult.SignedIn(
                            email = result.email,
                            emailVerified = true,
                            userId = result.uid
                        )
                        _authState.value = AuthOperationState.Success(
                            result = mappedEmailResult,
                            message = "Signed in with Google."
                        )
                        result
                    }
                }

                GoogleAuthResult.Cancelled -> {
                    _authState.value = AuthOperationState.Idle
                    result
                }

                is GoogleAuthResult.NoGoogleAccount -> {
                    _authState.value = AuthOperationState.Error(result.userMessage)
                    result
                }

                is GoogleAuthResult.NetworkUnavailable -> {
                    _authState.value = AuthOperationState.Error(
                        message = result.userMessage,
                        providerUnavailable = true
                    )
                    result
                }

                is GoogleAuthResult.DuplicateAccountRequiresLinking -> {
                    _authState.value = AuthOperationState.Error(result.userMessage)
                    result
                }

                is GoogleAuthResult.InvalidCredentials -> {
                    _authState.value = AuthOperationState.Error(result.userMessage)
                    result
                }

                is GoogleAuthResult.Misconfigured -> {
                    _authState.value = AuthOperationState.Error(
                        message = result.userMessage,
                        providerUnavailable = true
                    )
                    result
                }

                is GoogleAuthResult.Failed -> {
                    _authState.value = AuthOperationState.Error(result.userMessage)
                    result
                }
            }
        } catch (e: CancellationException) {
            if (_authState.value is AuthOperationState.Loading) {
                _authState.value = AuthOperationState.Idle
            }
            throw e
        } catch (e: Exception) {
            logAuthFailure("Google Sign-In", e)
            val fallbackMsg = "Could not complete Google Sign-In right now. Please try again."
            _authState.value = AuthOperationState.Error(fallbackMsg)
            GoogleAuthResult.Failed(fallbackMsg)
        }
    }

    suspend fun signOut(context: Context? = null, beforeSignOut: suspend () -> Unit = {}) {
        withContext(NonCancellable) {
            try {
                beforeSignOut()
            } catch (e: Exception) {
                logAuthFailure("Sign-out pre-cleanup", e)
            }
            runCatching { googleBackend.clearCredentialState(context) }
            backend.signOut()
            _authState.value = AuthOperationState.Idle
        }
    }

    private fun logAuthFailure(action: String, e: Exception) {
        val errorCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
        try {
            Log.w(AUTH_REPO_TAG, "$action failed [${e::class.java.simpleName}, code=$errorCode]")
        } catch (_: RuntimeException) {
            // Pure-JVM unit tests without android.util.Log stub
        }
    }
}
