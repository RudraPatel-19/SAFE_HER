package com.example

import com.example.auth.EmailAuthResult
import com.example.auth.PasswordResetResult
import com.example.core.AuthBruteForceProtector
import com.example.core.ValidationResult
import com.example.data.repository.AuthOperationState
import com.example.data.repository.AuthRepository
import com.example.data.repository.BackendLoginOutcome
import com.example.data.repository.BackendRegistrationOutcome
import com.example.data.repository.EmailPasswordAuthBackend
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class AuthRepositoryTest {

    private class FakeAuthBackend(
        var onRegister: suspend (String, String, String) -> BackendRegistrationOutcome = { _, email, _ ->
            BackendRegistrationOutcome(email = email, verificationEmailSent = true)
        },
        var onLogin: suspend (String, String) -> BackendLoginOutcome = { email, _ ->
            BackendLoginOutcome(email = email, emailVerified = true)
        },
        var onReset: suspend (String) -> Unit = {}
    ) : EmailPasswordAuthBackend {
        var registerCalls = 0
        var loginCalls = 0
        var resetCalls = 0
        var signOutCalls = 0

        override suspend fun createUserWithEmailAndPassword(
            fullName: String,
            email: String,
            password: String
        ): BackendRegistrationOutcome {
            registerCalls++
            return onRegister(fullName, email, password)
        }

        override suspend fun signInWithEmailAndPassword(
            email: String,
            password: String
        ): BackendLoginOutcome {
            loginCalls++
            return onLogin(email, password)
        }

        override suspend fun sendPasswordResetEmail(email: String) {
            resetCalls++
            onReset(email)
        }

        override fun signOut() {
            signOutCalls++
        }
    }

    private fun createRepository(backend: FakeAuthBackend): AuthRepository {
        return AuthRepository(
            backend = backend,
            bruteForceProtector = AuthBruteForceProtector(
                publicFailureMessage = ValidationResult.GENERIC_AUTH_ERROR
            )
        )
    }

    @Test
    fun register_transitionsIdleLoadingSuccess_andSavesOptionalPhone() = runTest {
        val gate = CompletableDeferred<Unit>()
        val backend = FakeAuthBackend(
            onRegister = { _, email, _ ->
                gate.await()
                BackendRegistrationOutcome(email = email, verificationEmailSent = true, userId = "uid_aanya_01")
            }
        )
        val repo = createRepository(backend)
        assertEquals(AuthOperationState.Idle, repo.authState.value)

        var savedPhone = ""
        var createdProfileUid = ""
        var createdProfileName = ""
        val deferred = async {
            repo.register(
                fullName = "Aanya Verma",
                email = "Aanya@Example.com",
                password = "SafeHer#92!RouteGuard",
                confirmPassword = "SafeHer#92!RouteGuard",
                countryCode = "+91",
                optionalMobile = "9876543210",
                onPhoneSaved = { savedPhone = it },
                onCreateProfile = { uid, name, _, _ ->
                    createdProfileUid = uid
                    createdProfileName = name
                    Result.success(Unit)
                }
            )
        }

        testScheduler.runCurrent()
        assertTrue(
            "Expected Loading state while createUserWithEmailAndPassword is in flight",
            repo.authState.value is AuthOperationState.Loading
        )

        gate.complete(Unit)
        val result = deferred.await()

        assertEquals(1, backend.registerCalls)
        assertEquals("+919876543210", savedPhone)
        assertEquals("uid_aanya_01", createdProfileUid)
        assertEquals("Aanya Verma", createdProfileName)
        assertTrue(result is EmailAuthResult.RegisteredVerificationSent)
        val state = repo.authState.value
        assertTrue(state is AuthOperationState.Success)
        assertEquals("aanya@example.com", (result as EmailAuthResult.RegisteredVerificationSent).email)
        assertEquals("uid_aanya_01", result.userId)

        repo.resetState()
        assertEquals(AuthOperationState.Idle, repo.authState.value)
    }

    @Test
    fun login_transitionsIdleLoadingSuccess_andResetsOnSignOut() = runTest {
        val gate = CompletableDeferred<Unit>()
        val backend = FakeAuthBackend(
            onLogin = { email, _ ->
                gate.await()
                BackendLoginOutcome(email = email, emailVerified = true)
            }
        )
        val repo = createRepository(backend)

        val deferred = async {
            repo.login(email = "Meera@Example.com", password = "existingPassword123")
        }

        testScheduler.runCurrent()
        assertTrue(
            "Expected Loading state while signInWithEmailAndPassword is in flight",
            repo.authState.value is AuthOperationState.Loading
        )

        gate.complete(Unit)
        val result = deferred.await()

        assertEquals(1, backend.loginCalls)
        assertTrue(result is EmailAuthResult.SignedIn)
        assertTrue(repo.authState.value is AuthOperationState.Success)

        repo.signOut()
        assertEquals(1, backend.signOutCalls)
        assertEquals(AuthOperationState.Idle, repo.authState.value)
    }

    @Test
    fun login_handlesInvalidCredentialsAndNetworkErrorsCleanly() = runTest {
        val credBackend = FakeAuthBackend(
            onLogin = { _, _ -> throw IllegalStateException("INVALID_LOGIN_CREDENTIALS") }
        )
        val credRepo = createRepository(credBackend)

        val credResult = credRepo.login("meera@example.com", "wrongPass")
        assertTrue(credResult is EmailAuthResult.Failed)
        val credState = credRepo.authState.value as AuthOperationState.Error
        assertEquals(ValidationResult.GENERIC_AUTH_ERROR, credState.message)
        assertFalse(credState.providerUnavailable)

        val networkBackend = FakeAuthBackend(
            onLogin = { _, _ -> throw IOException("Unable to resolve host") }
        )
        val networkRepo = createRepository(networkBackend)

        val netResult = networkRepo.login("meera@example.com", "anyPass")
        assertTrue(netResult is EmailAuthResult.ProviderUnavailable)
        val netState = networkRepo.authState.value as AuthOperationState.Error
        assertTrue(netState.providerUnavailable)
    }

    @Test
    fun register_rejectsInvalidInputWithoutCallingBackend() = runTest {
        val backend = FakeAuthBackend()
        val repo = createRepository(backend)

        val result = repo.register(
            fullName = "Aanya",
            email = "not-an-email",
            password = "short",
            confirmPassword = "short"
        )
        assertTrue(result is EmailAuthResult.Failed)
        assertEquals(0, backend.registerCalls)
        assertTrue(repo.authState.value is AuthOperationState.Error)
    }

    @Test
    fun sendPasswordReset_returnsUniformSuccessForValidEmailAndFailsForMalformedEmail() = runTest {
        val backend = FakeAuthBackend()
        val repo = createRepository(backend)

        val bad = repo.sendPasswordReset("invalid")
        assertTrue(bad is PasswordResetResult.Failed)
        assertEquals(0, backend.resetCalls)

        val ok = repo.sendPasswordReset("Aanya@Example.com")
        assertTrue(ok is PasswordResetResult.Sent)
        assertEquals(ValidationResult.GENERIC_RESET_MESSAGE, (ok as PasswordResetResult.Sent).message)
        assertEquals(1, backend.resetCalls)
    }
}
