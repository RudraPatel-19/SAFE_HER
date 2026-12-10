package com.example

import android.content.Context
import com.example.auth.GoogleAuthErrorKind
import com.example.auth.GoogleAuthResult
import com.example.auth.classifyGoogleAuthError
import com.example.core.AuthBruteForceProtector
import com.example.data.repository.AuthOperationState
import com.example.data.repository.AuthRepository
import com.example.data.repository.BackendLoginOutcome
import com.example.data.repository.BackendRegistrationOutcome
import com.example.data.repository.EmailPasswordAuthBackend
import com.example.data.repository.GoogleAuthBackend
import com.safeher.shared.authentication.AuthProviderType
import com.safeher.shared.authentication.UnifiedAuthRules
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class Phase10AuthenticationTest {

    private class FakeEmailBackend : EmailPasswordAuthBackend {
        var signOutCount = 0
        override suspend fun createUserWithEmailAndPassword(
            fullName: String,
            email: String,
            password: String
        ) = BackendRegistrationOutcome(email = email, verificationEmailSent = true, userId = "uid_email")

        override suspend fun signInWithEmailAndPassword(email: String, password: String) =
            BackendLoginOutcome(email = email, emailVerified = true, userId = "uid_email")

        override suspend fun sendPasswordResetEmail(email: String) = Unit
        override fun signOut() {
            signOutCount += 1
        }
    }

    private class FakeGoogleBackend(
        var nextResult: GoogleAuthResult
    ) : GoogleAuthBackend {
        var interactiveCalls = 0
        var clearCredentialCalls = 0

        override suspend fun signInInteractive(context: Context?): GoogleAuthResult {
            interactiveCalls += 1
            return nextResult
        }

        override suspend fun clearCredentialState(context: Context?) {
            clearCredentialCalls += 1
        }
    }

    private fun newRepo(
        googleBackend: GoogleAuthBackend,
        emailBackend: FakeEmailBackend = FakeEmailBackend()
    ): AuthRepository = AuthRepository(
        backend = emailBackend,
        googleBackend = googleBackend,
        bruteForceProtector = AuthBruteForceProtector(clockMs = { 1_765_000_000_000L })
    )

    @Test
    fun googleSignInSuccessSyncsFirestoreProfileAndEntersSuccessState() = runTest {
        val googleBackend = FakeGoogleBackend(
            GoogleAuthResult.SignedIn(
                uid = "uid_google_101",
                displayName = "Riya Sharma",
                email = "riya.sharma@gmail.com",
                photoUrl = "https://lh3.googleusercontent.com/riya.png",
                isNewUser = true
            )
        )
        val repo = newRepo(googleBackend)
        var syncedUid = ""
        var syncedName = ""
        var syncedEmail = ""
        var syncedPhoto = ""

        val result = repo.signInWithGoogle(context = null) { uid, name, email, photo ->
            syncedUid = uid
            syncedName = name
            syncedEmail = email
            syncedPhoto = photo
            Result.success(Unit)
        }

        assertTrue(result is GoogleAuthResult.SignedIn)
        assertEquals(1, googleBackend.interactiveCalls)
        assertEquals("uid_google_101", syncedUid)
        assertEquals("Riya Sharma", syncedName)
        assertEquals("riya.sharma@gmail.com", syncedEmail)
        assertEquals("https://lh3.googleusercontent.com/riya.png", syncedPhoto)
        assertTrue(repo.authState.value is AuthOperationState.Success)
    }

    @Test
    fun googleSignInCancelledReturnsToIdleWithoutErrorBanner() = runTest {
        val googleBackend = FakeGoogleBackend(GoogleAuthResult.Cancelled)
        val repo = newRepo(googleBackend)
        var syncCalled = false

        val result = repo.signInWithGoogle(context = null) { _, _, _, _ ->
            syncCalled = true
            Result.success(Unit)
        }

        assertEquals(GoogleAuthResult.Cancelled, result)
        assertFalse(syncCalled)
        assertEquals(AuthOperationState.Idle, repo.authState.value)
    }

    @Test
    fun googleSignInNoAccountSetsActionableErrorState() = runTest {
        val msg = "No Google account found on this device."
        val repo = newRepo(FakeGoogleBackend(GoogleAuthResult.NoGoogleAccount(msg)))

        val result = repo.signInWithGoogle(context = null)

        assertTrue(result is GoogleAuthResult.NoGoogleAccount)
        val state = repo.authState.value as AuthOperationState.Error
        assertEquals(msg, state.message)
        assertFalse(state.providerUnavailable)
    }

    @Test
    fun googleSignInNetworkUnavailableMarksProviderUnavailable() = runTest {
        val msg = "No internet connection detected."
        val repo = newRepo(FakeGoogleBackend(GoogleAuthResult.NetworkUnavailable(msg)))

        val result = repo.signInWithGoogle(context = null)

        assertTrue(result is GoogleAuthResult.NetworkUnavailable)
        val state = repo.authState.value as AuthOperationState.Error
        assertEquals(msg, state.message)
        assertTrue(state.providerUnavailable)
    }

    @Test
    fun googleSignInInvalidCredentialsAndDuplicateAccountRequireSafeHandling() = runTest {
        val invalidRepo = newRepo(
            FakeGoogleBackend(GoogleAuthResult.InvalidCredentials("Google identity verification failed."))
        )
        val invalidResult = invalidRepo.signInWithGoogle(context = null)
        assertTrue(invalidResult is GoogleAuthResult.InvalidCredentials)
        assertTrue(invalidRepo.authState.value is AuthOperationState.Error)

        val duplicateMsg = "An account already exists with a different sign-in method."
        val collisionRepo = newRepo(
            FakeGoogleBackend(GoogleAuthResult.DuplicateAccountRequiresLinking(duplicateMsg))
        )
        val collisionResult = collisionRepo.signInWithGoogle(context = null)
        assertTrue(collisionResult is GoogleAuthResult.DuplicateAccountRequiresLinking)
        val state = collisionRepo.authState.value as AuthOperationState.Error
        assertEquals(duplicateMsg, state.message)
    }

    @Test
    fun returningGoogleUserLoginPreservesExistingCustomProfileNonDestructively() = runTest {
        val existingProfile = UnifiedAuthRules.mergeProfileNonDestructively(
            existing = null,
            uid = "uid_google_returning",
            incomingDisplayName = "Riya S. (Custom Name)",
            incomingEmail = "riya@gmail.com",
            incomingPhoneNumber = "+919999900000",
            provider = AuthProviderType.GOOGLE
        )

        val returningResult = GoogleAuthResult.SignedIn(
            uid = "uid_google_returning",
            displayName = "Riya",
            email = "riya@gmail.com",
            photoUrl = "https://lh3.googleusercontent.com/new-avatar.png",
            isNewUser = false
        )
        val repo = newRepo(FakeGoogleBackend(returningResult))
        var mergedName = ""
        var mergedPhone = ""
        var mergedPhoto = ""

        val outcome = repo.signInWithGoogle(context = null) { uid, name, email, photo ->
            val merged = UnifiedAuthRules.mergeProfileNonDestructively(
                existing = existingProfile,
                uid = uid,
                incomingDisplayName = name,
                incomingEmail = email,
                incomingPhotoUrl = photo,
                provider = AuthProviderType.GOOGLE
            )
            mergedName = merged.displayName
            mergedPhone = merged.phoneNumber
            mergedPhoto = merged.photoUrl
            Result.success(Unit)
        }

        assertTrue(outcome is GoogleAuthResult.SignedIn)
        assertEquals("Riya S. (Custom Name)", mergedName)
        assertEquals("+919999900000", mergedPhone)
        assertEquals("https://lh3.googleusercontent.com/new-avatar.png", mergedPhoto)
    }

    @Test
    fun logoutClearsCredentialManagerStateRunsPreCleanupAndSignsOutFirebase() = runTest {
        val emailBackend = FakeEmailBackend()
        val googleBackend = FakeGoogleBackend(GoogleAuthResult.Cancelled)
        val repo = newRepo(googleBackend, emailBackend)
        var cleanupOrder = mutableListOf<String>()

        repo.signOut(context = null) {
            cleanupOrder.add("beforeSignOut")
        }

        assertEquals(listOf("beforeSignOut"), cleanupOrder)
        assertEquals(1, googleBackend.clearCredentialCalls)
        assertEquals(1, emailBackend.signOutCount)
        assertEquals(AuthOperationState.Idle, repo.authState.value)
    }

    @Test
    fun googleErrorClassifierCoversAllErrorKinds() {
        assertEquals(
            GoogleAuthErrorKind.CANCELLED,
            classifyGoogleAuthError("GetCredentialCancellationException", "", "", isCancelled = true).kind
        )
        assertEquals(
            GoogleAuthErrorKind.NO_GOOGLE_ACCOUNT,
            classifyGoogleAuthError("NoCredentialException", "", "No credentials available", isNoCredential = true).kind
        )
        assertEquals(
            GoogleAuthErrorKind.NETWORK_UNAVAILABLE,
            classifyGoogleAuthError("FirebaseNetworkException", "", "Unable to resolve host", isNetwork = true).kind
        )
        assertEquals(
            GoogleAuthErrorKind.DUPLICATE_ACCOUNT,
            classifyGoogleAuthError("FirebaseAuthUserCollisionException", "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL", "", isCollision = true).kind
        )
        assertEquals(
            GoogleAuthErrorKind.INVALID_CREDENTIALS,
            classifyGoogleAuthError("GoogleIdTokenParsingException", "", "malformed jwt", isInvalidCredential = true).kind
        )
        assertEquals(
            GoogleAuthErrorKind.MISCONFIGURED,
            classifyGoogleAuthError("ApiException", "", "10: Developer console is not set up correctly").kind
        )
        assertEquals(
            GoogleAuthErrorKind.GENERIC_FAILURE,
            classifyGoogleAuthError("RuntimeException", "", "unexpected failure").kind
        )
    }

    @Test
    fun repositoryMaintainsZeroDeprecatedGoogleSignInZeroAnonymousAuthAndCrossPlatformParity() {
        val repoRoot = resolveRepoRoot()

        val androidSrcDir = File(repoRoot, "app/src/main/java")
        val androidFiles = androidSrcDir.walkTopDown().filter { it.isFile && it.extension == "kt" }.toList()
        assertTrue("Expected Android source files under app/src/main/java", androidFiles.isNotEmpty())

        androidFiles.forEach { file ->
            val content = file.readText()
            assertFalse(
                "Deprecated GoogleSignIn API found in ${file.name}",
                content.contains("com.google.android.gms.auth.api.signin") || content.contains("GoogleSignInClient")
            )
            assertFalse(
                "Prohibited anonymous auth found in ${file.name}",
                content.contains("signInAnonymously")
            )
            assertFalse(
                "Hardcoded OAuth web client ID found in ${file.name}",
                content.contains(".apps.googleusercontent.com")
            )
        }

        // Verify Android login UI wires Continue with Google & legal links
        val androidLoginFile = File(repoRoot, "app/src/main/java/com/example/ui/screens/AuthAndPinScreens.kt")
        val androidLoginSource = androidLoginFile.readText()
        assertTrue(androidLoginSource.contains("continue_with_google_button"))
        assertTrue(androidLoginSource.contains("Continue with Google"))
        assertTrue(androidLoginSource.contains("login_privacy_policy_link"))
        assertTrue(androidLoginSource.contains("login_terms_link"))

        // Verify iOS Sign in with Apple HIG compliance & entitlement
        val iosEntitlements = File(repoRoot, "ios/SafeHer/Resources/SafeHer.entitlements").readText()
        assertTrue(iosEntitlements.contains("com.apple.developer.applesignin"))

        val iosAuthViews = File(repoRoot, "ios/SafeHer/Features/Authentication/AuthViews.swift").readText()
        assertTrue(iosAuthViews.contains("SignInWithAppleButton(.continue"))
        assertTrue(iosAuthViews.contains("colorScheme == .dark ? .white : .black"))

        val iosAuthFiles = File(repoRoot, "ios/SafeHer").walkTopDown().filter { it.isFile && it.extension == "swift" }.toList()
        iosAuthFiles.forEach { file ->
            assertFalse(
                "Prohibited anonymous auth found in iOS ${file.name}",
                file.readText().contains("signInAnonymously")
            )
        }

        // Verify Official SafeHer Purple-Lavender-White HEX parity across KMP, Android, and iOS
        val sharedTokens = File(repoRoot, "shared/src/commonMain/kotlin/com/safeher/shared/design/SafeHerDesignTokens.kt").readText()
        val androidTheme = File(repoRoot, "app/src/main/java/com/example/ui/theme/Theme.kt").readText()
        val iosTheme = File(repoRoot, "ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift").readText()
        val iosApp = File(repoRoot, "ios/SafeHer/App/SafeHerApp.swift").readText()

        listOf(
            "8B45D8", "A855E8", "673AB7", "9654D8",
            "F7F2FF", "F0E6FF", "F5EEFF", "F3EAFF",
            "FFFFFF", "241B4B", "777783", "A09BAA",
            "E5E1EA", "DCC9F4", "E53935"
        ).forEach { hex ->
            assertTrue("Missing $hex in SafeHerDesignTokens.kt", sharedTokens.contains(hex, ignoreCase = true))
            assertTrue("Missing $hex in SafeHerTheme.swift", iosTheme.contains(hex, ignoreCase = true))
        }

        // Verify deprecated legacy colors and black dark-mode backgrounds were removed
        listOf("B57EDC", "8E5BBE", "130E1F", "4CAF50", "F59E0B").forEach { oldHex ->
            assertFalse("Legacy color $oldHex still present in SafeHerDesignTokens.kt", sharedTokens.contains(oldHex, ignoreCase = true))
            assertFalse("Legacy color $oldHex still present in Theme.kt", androidTheme.contains(oldHex, ignoreCase = true))
            assertFalse("Legacy color $oldHex still present in SafeHerTheme.swift", iosTheme.contains(oldHex, ignoreCase = true))
        }

        assertFalse("Theme.kt must not switch to darkColorScheme", androidTheme.contains("darkColorScheme("))
        assertTrue("SafeHerApp.swift must enforce light mode", iosApp.contains(".preferredColorScheme(.light)"))
        assertTrue("SafeHerApp.swift must enforce primaryPurple tint", iosApp.contains(".tint(SafeHerTheme.primaryPurple)"))
    }

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(4) {
            if (File(dir, "settings.gradle.kts").exists() && File(dir, "ios").exists()) {
                return dir
            }
            dir = dir.parentFile ?: return dir
        }
        return File(System.getProperty("user.dir") ?: ".").absoluteFile
    }
}
