package com.example

import com.example.auth.EmailAuthResult
import com.example.auth.EmailRegistrationValidation
import com.example.auth.PasswordResetResult
import com.example.auth.validateEmailRegistrationInput
import com.example.core.AuthBruteForceProtector
import com.example.core.FirebaseErrorCategory
import com.example.core.FirebaseErrorMapper
import com.example.core.SafeHerSecurityLogger
import com.example.core.ValidationResult
import com.safeher.shared.sync.ConflictResolutionOutcome
import com.safeher.shared.sync.OfflineSyncConflictPolicy
import com.example.data.repository.AuthOperationState
import com.example.data.repository.AuthRepository
import com.example.data.repository.BackendLoginOutcome
import com.example.data.repository.BackendRegistrationOutcome
import com.example.data.repository.EmailPasswordAuthBackend
import com.example.viewmodel.resolveDisplayName
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/**
 * End-to-end regression suite covering all 14 required Firebase Auth, Cloud Sync,
 * Offline Safety Mode, Error Handling, and Session Persistence scenarios.
 */
class FirebaseAuthAndSyncRegressionTest {

    private class FakeBackend(
        var onRegister: suspend (String, String, String) -> BackendRegistrationOutcome = { _, email, _ ->
            BackendRegistrationOutcome(email = email, verificationEmailSent = true, userId = "uid_new_01")
        },
        var onLogin: suspend (String, String) -> BackendLoginOutcome = { email, _ ->
            BackendLoginOutcome(email = email, emailVerified = true, userId = "uid_existing_01")
        },
        var onReset: suspend (String) -> Unit = {}
    ) : EmailPasswordAuthBackend {
        var registerCount = 0
        var loginCount = 0
        var resetCount = 0
        var signOutCount = 0

        override suspend fun createUserWithEmailAndPassword(
            fullName: String,
            email: String,
            password: String
        ): BackendRegistrationOutcome {
            registerCount++
            return onRegister(fullName, email, password)
        }

        override suspend fun signInWithEmailAndPassword(
            email: String,
            password: String
        ): BackendLoginOutcome {
            loginCount++
            return onLogin(email, password)
        }

        override suspend fun sendPasswordResetEmail(email: String) {
            resetCount++
            onReset(email)
        }

        override fun signOut() {
            signOutCount++
        }
    }

    private fun newRepo(backend: FakeBackend): AuthRepository {
        return AuthRepository(
            backend = backend,
            bruteForceProtector = AuthBruteForceProtector(
                publicFailureMessage = FirebaseErrorMapper.MSG_WRONG_PASSWORD
            )
        )
    }

    // Scenario 1: New user registration + Firestore profile creation
    @Test
    fun scenario01_newUserRegistration_createsAccountAndProfile() = runTest {
        val backend = FakeBackend()
        val repo = newRepo(backend)
        var syncedUid = ""
        var syncedName = ""
        var syncedEmail = ""

        val result = repo.register(
            fullName = "Priya Nair",
            email = "Priya.Nair@Example.com",
            password = "SafeHer#2026!Secure",
            confirmPassword = "SafeHer#2026!Secure",
            onCreateProfile = { uid, name, mail, _ ->
                syncedUid = uid
                syncedName = name
                syncedEmail = mail
                Result.success(Unit)
            }
        )

        assertTrue(result is EmailAuthResult.RegisteredVerificationSent)
        assertEquals(1, backend.registerCount)
        assertEquals("uid_new_01", syncedUid)
        assertEquals("Priya Nair", syncedName)
        assertEquals("priya.nair@example.com", syncedEmail)
        assertTrue(repo.authState.value is AuthOperationState.Success)
    }

    // Scenario 2: Existing user login + profile sync
    @Test
    fun scenario02_existingUserLogin_succeedsAndEnsuresProfile() = runTest {
        val backend = FakeBackend()
        val repo = newRepo(backend)
        var ensuredUid = ""
        var ensuredEmail = ""

        val result = repo.login(
            email = "Riya@Example.com",
            password = "SafeHer#2026!Secure",
            onEnsureProfile = { uid, mail, _ ->
                ensuredUid = uid
                ensuredEmail = mail
                Result.success(Unit)
            }
        )

        assertTrue(result is EmailAuthResult.SignedIn)
        assertEquals(1, backend.loginCount)
        assertEquals("uid_existing_01", ensuredUid)
        assertEquals("riya@example.com", ensuredEmail)
        assertTrue(repo.authState.value is AuthOperationState.Success)
    }

    // Scenario 3: Incorrect password
    @Test
    fun scenario03_incorrectPassword_returnsClearMessageWithoutLeakingDetails() = runTest {
        val backend = FakeBackend(
            onLogin = { _, _ -> throw IllegalStateException("INVALID_LOGIN_CREDENTIALS") }
        )
        val repo = newRepo(backend)

        val result = repo.login("riya@example.com", "WrongPassword123!")
        assertTrue(result is EmailAuthResult.Failed)
        assertEquals(FirebaseErrorMapper.MSG_WRONG_PASSWORD, (result as EmailAuthResult.Failed).userMessage)
    }

    // Scenario 4: Invalid email across login, registration, and password reset
    @Test
    fun scenario04_invalidEmail_rejectedWithActionableMessage() = runTest {
        val backend = FakeBackend()
        val repo = newRepo(backend)

        val loginRes = repo.login("not-a-valid-email", "SafeHer#2026!")
        assertTrue(loginRes is EmailAuthResult.Failed)
        assertEquals(FirebaseErrorMapper.MSG_INVALID_EMAIL, (loginRes as EmailAuthResult.Failed).userMessage)

        val regRes = repo.register("Priya", "bad@@email", "SafeHer#2026!", "SafeHer#2026!")
        assertTrue(regRes is EmailAuthResult.Failed)
        assertEquals(FirebaseErrorMapper.MSG_INVALID_EMAIL, (regRes as EmailAuthResult.Failed).userMessage)

        val resetRes = repo.sendPasswordReset("invalid-email")
        assertTrue(resetRes is PasswordResetResult.Failed)
        assertEquals(FirebaseErrorMapper.MSG_INVALID_EMAIL, (resetRes as PasswordResetResult.Failed).message)
        assertEquals(0, backend.loginCount + backend.registerCount + backend.resetCount)
    }

    // Scenario 5: Duplicate registration (email already exists) + password confirmation mismatch
    @Test
    fun scenario05_duplicateRegistration_andPasswordMismatchHandledClearly() = runTest {
        val mismatch = validateEmailRegistrationInput(
            rawFullName = "Priya Nair",
            rawEmail = "priya@example.com",
            rawPassword = "SafeHer#2026!Secure",
            rawConfirmPassword = "Different#2026!Secure"
        )
        assertTrue(mismatch is EmailRegistrationValidation.Invalid)
        assertEquals(
            FirebaseErrorMapper.MSG_PASSWORD_MISMATCH,
            (mismatch as EmailRegistrationValidation.Invalid).publicMessage
        )

        val backend = FakeBackend(
            onRegister = { _, _, _ -> throw IllegalStateException("EMAIL_EXISTS") }
        )
        val repo = newRepo(backend)
        val dup = repo.register(
            fullName = "Priya Nair",
            email = "priya@example.com",
            password = "SafeHer#2026!Secure",
            confirmPassword = "SafeHer#2026!Secure"
        )
        assertTrue(dup is EmailAuthResult.Failed)
        assertEquals(FirebaseErrorMapper.MSG_ACCOUNT_EXISTS, (dup as EmailAuthResult.Failed).userMessage)
    }

    // Scenario 6: Password reset (success + offline failure)
    @Test
    fun scenario06_passwordReset_handlesSuccessAndNetworkFailure() = runTest {
        val okBackend = FakeBackend()
        val okRepo = newRepo(okBackend)
        val okRes = okRepo.sendPasswordReset("priya@example.com")
        assertTrue(okRes is PasswordResetResult.Sent)
        assertEquals(ValidationResult.GENERIC_RESET_MESSAGE, (okRes as PasswordResetResult.Sent).message)
        assertEquals(1, okBackend.resetCount)

        val netBackend = FakeBackend(onReset = { throw IOException("Unable to resolve host") })
        val netRepo = newRepo(netBackend)
        val netRes = netRepo.sendPasswordReset("priya@example.com")
        assertTrue(netRes is PasswordResetResult.Failed)
        assertEquals(FirebaseErrorMapper.MSG_NETWORK_OFFLINE, (netRes as PasswordResetResult.Failed).message)
    }

    // Scenario 7: Logout and login again
    @Test
    fun scenario07_logoutAndRelogin_clearsStateAndReauthenticatesCleanly() = runTest {
        val backend = FakeBackend()
        val repo = newRepo(backend)

        val firstLogin = repo.login("riya@example.com", "SafeHer#2026!")
        assertTrue(firstLogin is EmailAuthResult.SignedIn)
        assertTrue(repo.authState.value is AuthOperationState.Success)

        var cleanedUp = false
        repo.signOut(beforeSignOut = { cleanedUp = true })
        assertTrue(cleanedUp)
        assertEquals(1, backend.signOutCount)
        assertEquals(AuthOperationState.Idle, repo.authState.value)

        val secondLogin = repo.login("riya@example.com", "SafeHer#2026!")
        assertTrue(secondLogin is EmailAuthResult.SignedIn)
        assertEquals(2, backend.loginCount)
        assertTrue(repo.authState.value is AuthOperationState.Success)
    }

    // Scenario 8: App restart with existing session & real user profile display name
    @Test
    fun scenario08_existingSessionPreservesDisplayNameAndNeverShowsFriend() {
        assertEquals("Don", resolveDisplayName(explicitName = "", email = "don@gmail.com", isCloudSignedIn = true))
        assertEquals(
            "Priya Nair",
            resolveDisplayName(explicitName = "Priya Nair", email = "priya@gmail.com", isCloudSignedIn = true)
        )
        assertEquals(
            "Riya Sharma",
            resolveDisplayName(explicitName = "Friend", email = "riya.sharma@gmail.com", isCloudSignedIn = true)
        )
        assertFalse(
            resolveDisplayName(explicitName = "", email = "don@gmail.com", isCloudSignedIn = true)
                .equals("Friend", ignoreCase = true)
        )
    }

    // Scenario 9: Internet unavailable during login
    @Test
    fun scenario09_networkUnavailableDuringLogin_offersOfflineSafetyMode() = runTest {
        val backend = FakeBackend(
            onLogin = { _, _ -> throw IOException("Unable to resolve host identitytoolkit.googleapis.com") }
        )
        val repo = newRepo(backend)

        val res = repo.login("don@gmail.com", "Dondon@6969")
        assertTrue(res is EmailAuthResult.ProviderUnavailable)
        assertEquals(
            FirebaseErrorMapper.MSG_NETWORK_OFFLINE,
            (res as EmailAuthResult.ProviderUnavailable).userMessage
        )
        val state = repo.authState.value as AuthOperationState.Error
        assertTrue(state.providerUnavailable)
        assertFalse(state.isProviderDisabled)
    }

    // Scenario 10: Internet unavailable after login -> mapped as NETWORK_OFFLINE, NOT permission denied
    @Test
    fun scenario10_offlineAfterLogin_neverProducesPermissionDeniedMessage() {
        val mappedOffline = FirebaseErrorMapper.mapFirestoreError(
            error = IOException("Network unreachable"),
            isDeviceOnline = false
        )
        assertEquals(FirebaseErrorCategory.NETWORK_OFFLINE, mappedOffline.category)
        assertTrue(mappedOffline.isOfflineOrTransient)
        assertEquals(FirebaseErrorMapper.MSG_NETWORK_OFFLINE, mappedOffline.userMessage)
        assertFalse(mappedOffline.userMessage.contains("permission", ignoreCase = true))

        val unavailableCode = FirebaseErrorMapper.mapFirestoreCodeName("UNAVAILABLE")
        assertEquals(FirebaseErrorCategory.NETWORK_OFFLINE, unavailableCode.category)
        assertTrue(unavailableCode.isOfflineOrTransient)
    }

    // Scenario 11: Cloud sync after internet returns (server-authoritative conflict resolution)
    @Test
    fun scenario11_cloudSyncAfterInternetReturns_resolvesConflictsDeterministically() {
        assertEquals(
            ConflictResolutionOutcome.KEEP_SERVER_AUTHORITATIVE,
            OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = "RESOLVED",
                localProposedStatus = "ACTIVE"
            )
        )
        assertEquals(
            ConflictResolutionOutcome.APPLY_LOCAL_MUTATION,
            OfflineSyncConflictPolicy.resolveEmergencyStatusConflict(
                serverStatus = null,
                localProposedStatus = "ACTIVE"
            )
        )
    }

    // Scenario 12: Firestore permission denied -> exact clear message without stack trace
    @Test
    fun scenario12_firestorePermissionDenied_mapsToExactClearMessage() {
        val mapped = FirebaseErrorMapper.mapFirestoreCodeName("PERMISSION_DENIED")
        assertEquals(FirebaseErrorCategory.PERMISSION_DENIED, mapped.category)
        assertEquals(FirebaseErrorMapper.MSG_PERMISSION_DENIED, mapped.userMessage)
        assertFalse(mapped.isOfflineOrTransient)

        val unauth = FirebaseErrorMapper.mapFirestoreCodeName("UNAUTHENTICATED")
        assertEquals(FirebaseErrorCategory.UNAUTHENTICATED, unauth.category)
        assertEquals(FirebaseErrorMapper.MSG_UNAUTHENTICATED, unauth.userMessage)

        val loggerFallback = SafeHerSecurityLogger.toPublicErrorMessage(
            RuntimeException("firestore path users/secret/token=abc123")
        )
        assertFalse(loggerFallback.contains("users/"))
        assertFalse(loggerFallback.contains("abc123"))
    }

    // Scenario 13: Provider disabled in Firebase Console gives clear manual Console instructions & Google fallback flag
    @Test
    fun scenario13_providerDisabled_givesClearFirebaseConsoleInstructions() = runTest {
        val mapped = FirebaseErrorMapper.mapAuthError(
            errorCode = "ERROR_OPERATION_NOT_ALLOWED",
            rawMessage = "CONFIGURATION_NOT_FOUND",
            isNetwork = false,
            isTooManyRequests = false,
            isWeakPasswordException = false,
            isRegistration = true
        )
        assertEquals(FirebaseErrorCategory.PROVIDER_DISABLED, mapped.category)
        assertTrue(mapped.isProviderUnavailable)
        assertTrue(mapped.isProviderDisabled)
        assertTrue(mapped.userMessage.contains("Firebase Console"))
        assertTrue(mapped.userMessage.contains("Authentication → Sign-in method"))

        // Verify nested cause unwrapping and AuthRepository state propagation for Google Sign-In recovery
        val nestedCause = IllegalStateException(
            "An internal error has occurred",
            RuntimeException("CONFIGURATION_NOT_FOUND: SIGN_IN_METHOD_NOT_ENABLED")
        )
        val backend = FakeBackend(onRegister = { _, _, _ -> throw nestedCause })
        val repo = newRepo(backend)
        val regResult = repo.register(
            fullName = "Priya Nair",
            email = "priya@example.com",
            password = "SafeHer#2026!Secure",
            confirmPassword = "SafeHer#2026!Secure"
        )
        assertTrue(regResult is EmailAuthResult.ProviderUnavailable)
        val unavailable = regResult as EmailAuthResult.ProviderUnavailable
        assertTrue(unavailable.isProviderDisabled)
        val state = repo.authState.value as AuthOperationState.Error
        assertTrue(state.providerUnavailable)
        assertTrue(state.isProviderDisabled)
    }

    // Scenario 14: Local Offline Safety Mode without Firebase account
    @Test
    fun scenario14_localOfflineSafetyMode_worksWithoutFirebaseAccount() {
        val offlineDisplayName = resolveDisplayName(
            explicitName = "",
            email = "",
            isCloudSignedIn = false
        )
        assertEquals("Offline Safety Mode", offlineDisplayName)
        assertFalse(offlineDisplayName.equals("Friend", ignoreCase = true))
    }
}
