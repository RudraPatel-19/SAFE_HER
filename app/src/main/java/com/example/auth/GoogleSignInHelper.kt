package com.example.auth

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.core.FirebaseErrorMapper
import com.example.core.SafeHerSecurityLogger
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.Firebase
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.io.IOException

private const val GOOGLE_AUTH_TAG = "Auth"

/**
 * Exhaustive outcome contract for Android Google Sign-In via Jetpack Credential Manager.
 */
sealed interface GoogleAuthResult {
    data class SignedIn(
        val uid: String,
        val displayName: String,
        val email: String,
        val photoUrl: String,
        val isNewUser: Boolean = false
    ) : GoogleAuthResult

    data object Cancelled : GoogleAuthResult
    data class NoGoogleAccount(val userMessage: String) : GoogleAuthResult
    data class NetworkUnavailable(val userMessage: String) : GoogleAuthResult
    data class DuplicateAccountRequiresLinking(val userMessage: String) : GoogleAuthResult
    data class InvalidCredentials(val userMessage: String) : GoogleAuthResult
    data class Misconfigured(val userMessage: String) : GoogleAuthResult
    data class Failed(val userMessage: String) : GoogleAuthResult
}

/**
 * Outcome for explicit authenticated account linking (`currentUser.linkWithCredential`).
 */
sealed interface AccountLinkResult {
    data class Linked(val providerId: String, val email: String) : AccountLinkResult
    data object AlreadyLinked : AccountLinkResult
    data object Cancelled : AccountLinkResult
    data class Failed(val userMessage: String) : AccountLinkResult
}

internal enum class GoogleAuthErrorKind {
    CANCELLED,
    NO_GOOGLE_ACCOUNT,
    NETWORK_UNAVAILABLE,
    DUPLICATE_ACCOUNT,
    INVALID_CREDENTIALS,
    MISCONFIGURED,
    GENERIC_FAILURE
}

internal data class ClassifiedGoogleError(
    val kind: GoogleAuthErrorKind,
    val userMessage: String
)

/**
 * Pure deterministic classifier for Credential Manager and Firebase Google Auth failures.
 */
internal fun classifyGoogleAuthError(
    exceptionTypeName: String,
    errorCode: String,
    rawMessage: String,
    isCancelled: Boolean = false,
    isNoCredential: Boolean = false,
    isNetwork: Boolean = false,
    isCollision: Boolean = false,
    isInvalidCredential: Boolean = false
): ClassifiedGoogleError {
    if (isCancelled) {
        return ClassifiedGoogleError(
            kind = GoogleAuthErrorKind.CANCELLED,
            userMessage = "Google Sign-In was cancelled."
        )
    }
    if (isNoCredential ||
        rawMessage.contains("No credentials available", ignoreCase = true) ||
        rawMessage.contains("cannot find a matching credential", ignoreCase = true)
    ) {
        return ClassifiedGoogleError(
            kind = GoogleAuthErrorKind.NO_GOOGLE_ACCOUNT,
            userMessage = "No Google account found on this device. Add a Google account in device Settings or sign in with Email."
        )
    }
    if (isNetwork ||
        rawMessage.contains("network", ignoreCase = true) ||
        rawMessage.contains("Unable to resolve host", ignoreCase = true) ||
        rawMessage.contains("timeout", ignoreCase = true)
    ) {
        return ClassifiedGoogleError(
            kind = GoogleAuthErrorKind.NETWORK_UNAVAILABLE,
            userMessage = FirebaseErrorMapper.MSG_NETWORK_OFFLINE
        )
    }
    val code = errorCode.trim().uppercase()
    if (isCollision ||
        code == "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" ||
        code == "ERROR_CREDENTIAL_ALREADY_IN_USE" ||
        code == "ERROR_EMAIL_ALREADY_IN_USE"
    ) {
        return ClassifiedGoogleError(
            kind = GoogleAuthErrorKind.DUPLICATE_ACCOUNT,
            userMessage = "An account already exists with a different sign-in method. Sign in with your original method first, then link Google from Profile."
        )
    }
    if (isInvalidCredential ||
        code == "ERROR_INVALID_CREDENTIAL" ||
        exceptionTypeName.contains("GoogleIdTokenParsingException")
    ) {
        return ClassifiedGoogleError(
            kind = GoogleAuthErrorKind.INVALID_CREDENTIALS,
            userMessage = "Google identity verification failed. Please try selecting your Google account again."
        )
    }
    if (code == "ERROR_OPERATION_NOT_ALLOWED" ||
        rawMessage.contains("default_web_client_id", ignoreCase = true) ||
        rawMessage.contains("Developer console is not set up correctly", ignoreCase = true) ||
        rawMessage.contains("SHA-1", ignoreCase = true) ||
        rawMessage.contains("10:", ignoreCase = true)
    ) {
        return ClassifiedGoogleError(
            kind = GoogleAuthErrorKind.MISCONFIGURED,
            userMessage = "Google Sign-In is not fully configured for this build (check Firebase SHA-1 fingerprint and Google Sign-In provider)."
        )
    }
    return ClassifiedGoogleError(
        kind = GoogleAuthErrorKind.GENERIC_FAILURE,
        userMessage = "Could not complete Google Sign-In right now. Please try again."
    )
}

internal fun classifyGoogleException(e: Throwable): GoogleAuthResult {
    val causes = generateSequence(e) { it.cause }
    val isNetwork = causes.any { it is FirebaseNetworkException || it is IOException }
    val authCode = (e as? FirebaseAuthException)?.errorCode.orEmpty()
    val classified = classifyGoogleAuthError(
        exceptionTypeName = e::class.java.simpleName,
        errorCode = authCode,
        rawMessage = e.message.orEmpty(),
        isCancelled = e is GetCredentialCancellationException,
        isNoCredential = e is NoCredentialException,
        isNetwork = isNetwork,
        isCollision = e is FirebaseAuthUserCollisionException,
        isInvalidCredential = e is FirebaseAuthInvalidCredentialsException || e is GoogleIdTokenParsingException
    )
    return when (classified.kind) {
        GoogleAuthErrorKind.CANCELLED -> GoogleAuthResult.Cancelled
        GoogleAuthErrorKind.NO_GOOGLE_ACCOUNT -> GoogleAuthResult.NoGoogleAccount(classified.userMessage)
        GoogleAuthErrorKind.NETWORK_UNAVAILABLE -> GoogleAuthResult.NetworkUnavailable(classified.userMessage)
        GoogleAuthErrorKind.DUPLICATE_ACCOUNT -> GoogleAuthResult.DuplicateAccountRequiresLinking(classified.userMessage)
        GoogleAuthErrorKind.INVALID_CREDENTIALS -> GoogleAuthResult.InvalidCredentials(classified.userMessage)
        GoogleAuthErrorKind.MISCONFIGURED -> GoogleAuthResult.Misconfigured(classified.userMessage)
        GoogleAuthErrorKind.GENERIC_FAILURE -> GoogleAuthResult.Failed(classified.userMessage)
    }
}

@SuppressLint("DiscouragedApi")
private fun resolveDefaultWebClientId(context: Context): String? {
    return runCatching {
        val resId = context.resources.getIdentifier(
            "default_web_client_id",
            "string",
            context.packageName
        )
        if (resId == 0) {
            null
        } else {
            context.getString(resId).trim().takeIf { it.isNotBlank() }
        }
    }.getOrNull()
}

private fun logGoogleWarning(message: String, err: Throwable? = null) {
    if (err != null) {
        SafeHerSecurityLogger.logInternalError("AUTH_GOOGLE", message, err)
    } else {
        SafeHerSecurityLogger.logEvent(
            category = "AUTH_GOOGLE",
            message = message,
            severity = "WARN"
        )
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Interactive "Continue with Google" flow using Jetpack Credential Manager's
 * [GetSignInWithGoogleOption] (exactly one option per [GetCredentialRequest] for API 36 safety).
 */
suspend fun performInteractiveGoogleSignIn(
    context: Context,
    credentialManager: CredentialManager = CredentialManager.create(context)
): GoogleAuthResult {
    val webClientId = resolveDefaultWebClientId(context)
        ?: return GoogleAuthResult.Misconfigured(
            "Google Sign-In configuration missing: default_web_client_id not found."
        )
    val activityContext = context.findActivity() ?: context

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return try {
        val response = credentialManager.getCredential(
            context = activityContext,
            request = request
        )
        val credential = response.credential
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
            val firebaseCred = GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
            val user = authResult.user
                ?: return GoogleAuthResult.Failed("Firebase did not return an authenticated user.")
            GoogleAuthResult.SignedIn(
                uid = user.uid,
                displayName = user.displayName.orEmpty().ifBlank {
                    googleIdTokenCredential.displayName.orEmpty()
                },
                email = user.email.orEmpty().ifBlank { googleIdTokenCredential.id },
                photoUrl = user.photoUrl?.toString().orEmpty().ifBlank {
                    googleIdTokenCredential.profilePictureUri?.toString().orEmpty()
                },
                isNewUser = authResult.additionalUserInfo?.isNewUser == true
            )
        } else {
            GoogleAuthResult.InvalidCredentials("Unexpected credential type returned by Credential Manager.")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        logGoogleWarning("Google Sign-In flow cancelled or dismissed")
        GoogleAuthResult.Cancelled
    } catch (e: NoCredentialException) {
        logGoogleWarning("No Google account available in Credential Manager", e)
        classifyGoogleException(e)
    } catch (e: GetCredentialException) {
        logGoogleWarning("Google Credential Manager error", e)
        classifyGoogleException(e)
    } catch (e: Exception) {
        logGoogleWarning("Google Firebase sign-in error [${e::class.java.simpleName}]", e)
        classifyGoogleException(e)
    }
}

/**
 * Silent startup Google auto-sign-in using [GetGoogleIdOption] with authorized-account filter
 * (exactly one option per [GetCredentialRequest]). Returns null quietly if no authorized session exists.
 */
suspend fun attemptSilentGoogleAutoSignIn(
    context: Context,
    credentialManager: CredentialManager = CredentialManager.create(context)
): GoogleAuthResult.SignedIn? {
    if (runCatching { Firebase.auth.currentUser != null }.getOrDefault(false)) {
        return null
    }
    val webClientId = resolveDefaultWebClientId(context) ?: return null
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(webClientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val response = credentialManager.getCredential(context = context, request = request)
        val cred = response.credential
        if (cred is CustomCredential &&
            cred.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
            val firebaseCred = GoogleAuthProvider.getCredential(tokenCred.idToken, null)
            val authResult = Firebase.auth.signInWithCredential(firebaseCred).await()
            val user = authResult.user ?: return null
            GoogleAuthResult.SignedIn(
                uid = user.uid,
                displayName = user.displayName.orEmpty().ifBlank { tokenCred.displayName.orEmpty() },
                email = user.email.orEmpty().ifBlank { tokenCred.id },
                photoUrl = user.photoUrl?.toString().orEmpty().ifBlank {
                    tokenCred.profilePictureUri?.toString().orEmpty()
                },
                isNewUser = authResult.additionalUserInfo?.isNewUser == true
            )
        } else {
            null
        }
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }
}

/**
 * Explicitly links a Google account to the currently signed-in Firebase user using `linkWithCredential`.
 * Never auto-merges separate accounts without active authenticated ownership.
 */
suspend fun linkGoogleAccountToCurrentUser(
    context: Context,
    credentialManager: CredentialManager = CredentialManager.create(context)
): AccountLinkResult {
    val currentUser = runCatching { Firebase.auth.currentUser }.getOrNull()
        ?: return AccountLinkResult.Failed("Sign in first before linking a Google account.")
    if (currentUser.providerData.any { it.providerId == GoogleAuthProvider.PROVIDER_ID }) {
        return AccountLinkResult.AlreadyLinked
    }
    val webClientId = resolveDefaultWebClientId(context)
        ?: return AccountLinkResult.Failed("Google Sign-In configuration missing.")

    val activityContext = context.findActivity() ?: context
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = webClientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return try {
        val response = credentialManager.getCredential(context = activityContext, request = request)
        val cred = response.credential
        if (cred !is CustomCredential ||
            cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return AccountLinkResult.Failed("Unexpected credential returned while linking Google.")
        }
        val tokenCred = GoogleIdTokenCredential.createFrom(cred.data)
        val firebaseCred = GoogleAuthProvider.getCredential(tokenCred.idToken, null)
        currentUser.linkWithCredential(firebaseCred).await()
        AccountLinkResult.Linked(
            providerId = GoogleAuthProvider.PROVIDER_ID,
            email = tokenCred.id
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: GetCredentialCancellationException) {
        logGoogleWarning("Google account linking cancelled")
        AccountLinkResult.Cancelled
    } catch (e: FirebaseAuthUserCollisionException) {
        AccountLinkResult.Failed(
            "This Google account is already linked to a different SafeHer user and cannot be automatically merged."
        )
    } catch (e: Exception) {
        logGoogleWarning("Google account linking failed [${e::class.java.simpleName}]", e)
        AccountLinkResult.Failed("Could not link Google account right now. Please try again.")
    }
}

/**
 * Clears cached Credential Manager auto-select state cleanly inside [NonCancellable] on logout.
 */
suspend fun clearGoogleCredentialState(context: Context) {
    withContext(NonCancellable) {
        try {
            CredentialManager.create(context.applicationContext)
                .clearCredentialState(ClearCredentialStateRequest())
        } catch (e: Exception) {
            logGoogleWarning("Failed to clear Credential Manager state", e)
        }
    }
}
