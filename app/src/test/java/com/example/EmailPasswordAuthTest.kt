package com.example

import com.example.auth.ClassifiedAuthErrorKind
import com.example.auth.EmailLoginValidation
import com.example.auth.EmailRegistrationValidation
import com.example.auth.classifyFirebaseAuthError
import com.example.auth.validateEmailLoginInput
import com.example.auth.validateEmailRegistrationInput
import com.example.core.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EmailPasswordAuthTest {

    @Test
    fun classifyError_identifiesDisabledEmailPasswordProvider() {
        val codes = listOf(
            "ERROR_OPERATION_NOT_ALLOWED" to "Operation not allowed",
            "" to "CONFIGURATION_NOT_FOUND",
            "" to "PASSWORD_LOGIN_DISABLED",
            "" to "unknown status code: 17006"
        )
        codes.forEach { (code, msg) ->
            val result = classifyFirebaseAuthError(
                errorCode = code,
                rawMessage = msg,
                isNetwork = false,
                isTooManyRequests = false,
                isWeakPasswordException = false,
                isRegistration = false
            )
            assertEquals(ClassifiedAuthErrorKind.PROVIDER_DISABLED, result.kind)
            assertTrue(result.isProviderUnavailable)
            assertFalse(result.shouldCountBruteForceFailure)
            assertTrue(result.userMessage.contains("Firebase Console"))
        }
    }

    @Test
    fun classifyError_identifiesNetworkAndRecaptchaSeparately() {
        val net = classifyFirebaseAuthError(
            errorCode = "ERROR_NETWORK_REQUEST_FAILED",
            rawMessage = "A network error has occurred",
            isNetwork = true,
            isTooManyRequests = false,
            isWeakPasswordException = false,
            isRegistration = true
        )
        assertEquals(ClassifiedAuthErrorKind.NETWORK, net.kind)
        assertTrue(net.isProviderUnavailable)
        assertFalse(net.shouldCountBruteForceFailure)

        val recaptcha = classifyFirebaseAuthError(
            errorCode = "",
            rawMessage = "Failed to initialize reCAPTCHA config: No Recaptcha Enterprise siteKey configured",
            isNetwork = false,
            isTooManyRequests = false,
            isWeakPasswordException = false,
            isRegistration = false
        )
        assertEquals(ClassifiedAuthErrorKind.RECAPTCHA_OR_APP_CHECK, recaptcha.kind)
        assertTrue(recaptcha.isProviderUnavailable)
        assertFalse(recaptcha.shouldCountBruteForceFailure)
    }

    @Test
    fun classifyError_handlesRateLimitAndRegistrationValidationCleanly() {
        val rateLimited = classifyFirebaseAuthError(
            errorCode = "ERROR_TOO_MANY_REQUESTS",
            rawMessage = "TOO_MANY_ATTEMPTS_TRY_LATER",
            isNetwork = false,
            isTooManyRequests = true,
            isWeakPasswordException = false,
            isRegistration = false
        )
        assertEquals(ClassifiedAuthErrorKind.TOO_MANY_REQUESTS, rateLimited.kind)
        assertFalse(rateLimited.isProviderUnavailable)
        assertFalse(rateLimited.shouldCountBruteForceFailure)
        assertTrue(rateLimited.userMessage.contains("wait", ignoreCase = true))

        val weakPass = classifyFirebaseAuthError(
            errorCode = "ERROR_WEAK_PASSWORD",
            rawMessage = "The given password is invalid.",
            isNetwork = false,
            isTooManyRequests = false,
            isWeakPasswordException = true,
            isRegistration = true
        )
        assertEquals(ClassifiedAuthErrorKind.WEAK_PASSWORD, weakPass.kind)
        assertFalse(weakPass.shouldCountBruteForceFailure)

        val invalidEmail = classifyFirebaseAuthError(
            errorCode = "ERROR_INVALID_EMAIL",
            rawMessage = "The email address is badly formatted.",
            isNetwork = false,
            isTooManyRequests = false,
            isWeakPasswordException = false,
            isRegistration = true
        )
        assertEquals(ClassifiedAuthErrorKind.INVALID_EMAIL, invalidEmail.kind)
        assertFalse(invalidEmail.shouldCountBruteForceFailure)
    }

    @Test
    fun classifyError_preservesAntiEnumerationOnLoginAndSignupCollision() {
        val loginCodes = listOf(
            "ERROR_INVALID_CREDENTIAL",
            "ERROR_WRONG_PASSWORD",
            "ERROR_USER_NOT_FOUND",
            "ERROR_USER_DISABLED"
        )
        loginCodes.forEach { code ->
            val res = classifyFirebaseAuthError(
                errorCode = code,
                rawMessage = "Auth failed",
                isNetwork = false,
                isTooManyRequests = false,
                isWeakPasswordException = false,
                isRegistration = false
            )
            assertEquals(ClassifiedAuthErrorKind.CREDENTIALS_OR_ACCOUNT, res.kind)
            assertEquals(ValidationResult.GENERIC_AUTH_ERROR, res.userMessage)
            assertTrue(res.shouldCountBruteForceFailure)
        }

        val collision = classifyFirebaseAuthError(
            errorCode = "ERROR_EMAIL_ALREADY_IN_USE",
            rawMessage = "The email address is already in use by another account.",
            isNetwork = false,
            isTooManyRequests = false,
            isWeakPasswordException = false,
            isRegistration = true
        )
        assertEquals(ClassifiedAuthErrorKind.EMAIL_ALREADY_IN_USE, collision.kind)
        assertEquals(ValidationResult.GENERIC_SIGNUP_ERROR, collision.userMessage)
        assertFalse(collision.userMessage.contains("already registered", ignoreCase = true))
        assertFalse(collision.userMessage.contains("already in use", ignoreCase = true))
        assertFalse(collision.shouldCountBruteForceFailure)
    }

    @Test
    fun validation_normalizesEmailAndHandlesOptionalPhone() {
        val loginOk = validateEmailLoginInput("  Meera.Patel@Example.COM ", "existingShortPass")
        assertTrue(loginOk is EmailLoginValidation.Valid)
        assertEquals("meera.patel@example.com", (loginOk as EmailLoginValidation.Valid).normalizedEmail)

        val regWithoutPhone = validateEmailRegistrationInput(
            rawFullName = "Meera Patel",
            rawEmail = "  Meera.Patel@Example.COM ",
            rawPassword = "SafeHer#92!RouteGuard",
            rawConfirmPassword = "SafeHer#92!RouteGuard",
            rawOptionalMobile = ""
        )
        assertTrue(regWithoutPhone is EmailRegistrationValidation.Valid)
        val validReg = regWithoutPhone as EmailRegistrationValidation.Valid
        assertEquals("meera.patel@example.com", validReg.normalizedEmail)
        assertEquals("", validReg.optionalE164Phone)

        val regInvalidPhone = validateEmailRegistrationInput(
            rawFullName = "Meera Patel",
            rawEmail = "meera@example.com",
            rawPassword = "SafeHer#92!RouteGuard",
            rawConfirmPassword = "SafeHer#92!RouteGuard",
            countryCode = "+91",
            rawOptionalMobile = "123"
        )
        assertTrue(regInvalidPhone is EmailRegistrationValidation.Invalid)
        assertEquals(
            ValidationResult.GENERIC_SIGNUP_ERROR,
            (regInvalidPhone as EmailRegistrationValidation.Invalid).publicMessage
        )

        val regBadEmail = validateEmailRegistrationInput(
            rawFullName = "Meera Patel",
            rawEmail = "not-an-email",
            rawPassword = "SafeHer#92!RouteGuard",
            rawConfirmPassword = "SafeHer#92!RouteGuard"
        )
        val regHtmlName = validateEmailRegistrationInput(
            rawFullName = "<script>alert(1)</script>",
            rawEmail = "meera@example.com",
            rawPassword = "SafeHer#92!RouteGuard",
            rawConfirmPassword = "SafeHer#92!RouteGuard"
        )
        assertTrue(regBadEmail is EmailRegistrationValidation.Invalid)
        assertTrue(regHtmlName is EmailRegistrationValidation.Invalid)
        assertEquals(
            (regBadEmail as EmailRegistrationValidation.Invalid).publicMessage,
            (regHtmlName as EmailRegistrationValidation.Invalid).publicMessage
        )
    }
}
