package com.example.core

import android.util.Log
import java.util.Locale

sealed interface ValidationResult {
    data class Valid(val sanitizedValue: String) : ValidationResult
    data class Invalid(
        val fieldName: String,
        val internalReason: String,
        val publicMessage: String = GENERIC_VALIDATION_ERROR
    ) : ValidationResult

    companion object {
        const val GENERIC_VALIDATION_ERROR = "Please check your details and try again."
        const val GENERIC_AUTH_ERROR = "Incorrect email or password"
        const val GENERIC_RESET_MESSAGE = "If that email is registered, you'll receive a reset link"
        const val GENERIC_SIGNUP_ERROR = "Unable to complete sign-up with the provided details."
        const val GENERIC_RESET_INPUT_ERROR = "Unable to process request with the provided details."
        const val GENERIC_PIN_ERROR = "Verification failed. Please check your code and try again."
    }
}

data class RejectedSubmissionEvent(
    val timestampMs: Long,
    val context: String,
    val fieldName: String,
    val reason: String
)

/**
 * Field-by-field input validation & attack-attempt logger mirroring server-side firestore.rules.
 *
 * - Rejects malformed inputs and HTML/script payloads instead of silently mutating them.
 * - Keeps user-facing error responses generic for auth flows to prevent field/account enumeration.
 * - Never logs raw passwords, PINs, or session tokens.
 */
object SecurityInputValidator {

    private const val TAG = "SafeHerSecurityAudit"

    private val EMAIL_REGEX = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,24}$")
    private val NAME_REGEX = Regex("^[\\p{L}0-9 .,'()\\-]{1,80}$")
    private val PHONE_REGEX = Regex("^\\+?[0-9][0-9 \\-()]{2,23}$")
    private val HTML_TAG_REGEX = Regex("<\\s*/?\\s*[a-zA-Z!][^>]*>", RegexOption.IGNORE_CASE)
    private val DANGEROUS_URI_REGEX = Regex("(?i)(javascript:|vbscript:|data:text/html|on\\w+\\s*=)")
    private val SAFE_PHOTO_URI_REGEX = Regex("^(https://[^\\s<>\"']{4,492}|content://[^\\s<>\"']{4,490})$")

    // Common weak/leaked 6-digit Safety PINs blocked on setup
    private val COMPROMISED_PINS = setOf(
        "000000", "111111", "222222", "333333", "444444", "555555",
        "666666", "777777", "888888", "999999", "123456", "654321",
        "123123", "112233", "121212", "102030", "010203", "159753",
        "789456", "456789", "000111", "111222", "123321", "987654"
    )

    // Common breached passwords (checked when evaluating password strength policy)
    private val COMPROMISED_PASSWORDS = setOf(
        "password1234", "123456789012", "qwertyuiop12", "safeher12345",
        "letmein12345", "welcome12345", "admin1234567", "iloveyou1234",
        "password123!", "Passw0rd123!", "Qwerty123456!"
    )

    private val auditLock = Any()
    private val rejectedSubmissions = ArrayDeque<RejectedSubmissionEvent>()

    fun recordRejectedSubmission(context: String, fieldName: String, reason: String) {
        val event = RejectedSubmissionEvent(
            timestampMs = System.currentTimeMillis(),
            context = context,
            fieldName = fieldName,
            reason = reason
        )
        synchronized(auditLock) {
            if (rejectedSubmissions.size >= 200) {
                rejectedSubmissions.removeFirst()
            }
            rejectedSubmissions.addLast(event)
        }
        try {
            // Log only structural metadata (never raw passwords, PINs, or PII values)
            Log.w(TAG, "Rejected input [context=$context, field=$fieldName, reason=$reason]")
        } catch (_: RuntimeException) {
            // Unit test JVM without android.util.Log stub
        }
    }

    fun recentRejections(): List<RejectedSubmissionEvent> = synchronized(auditLock) {
        rejectedSubmissions.toList()
    }

    fun clearRejectionsForTest() = synchronized(auditLock) {
        rejectedSubmissions.clear()
    }

    fun containsHtmlOrScript(raw: String): Boolean {
        return raw.any { it.isISOControl() && it != '\n' && it != '\t' } ||
            HTML_TAG_REGEX.containsMatchIn(raw) ||
            DANGEROUS_URI_REGEX.containsMatchIn(raw)
    }

    /**
     * Strips any HTML/script tags for display-only sanitization, while write paths reject raw markup.
     */
    fun stripHtmlTags(raw: String): String {
        return raw
            .replace(Regex("(?is)<script[^>]*>.*?</script>"), "")
            .replace(HTML_TAG_REGEX, "")
            .replace(DANGEROUS_URI_REGEX, "")
            .trim()
    }

    fun validateEmail(raw: String, context: String = "auth"): ValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 120 || containsHtmlOrScript(trimmed) || !EMAIL_REGEX.matches(trimmed)) {
            recordRejectedSubmission(context, "email", "malformed_or_unsafe_email")
            return ValidationResult.Invalid("email", "malformed_or_unsafe_email", ValidationResult.GENERIC_AUTH_ERROR)
        }
        return ValidationResult.Valid(trimmed.lowercase(Locale.ROOT))
    }

    fun validateName(raw: String, fieldName: String = "fullName", context: String = "profile"): ValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.length > 80) {
            recordRejectedSubmission(context, fieldName, "length_out_of_bounds")
            return ValidationResult.Invalid(fieldName, "length_out_of_bounds")
        }
        if (containsHtmlOrScript(trimmed) || !NAME_REGEX.matches(trimmed)) {
            recordRejectedSubmission(context, fieldName, "html_or_malformed_characters")
            return ValidationResult.Invalid(fieldName, "html_or_malformed_characters")
        }
        return ValidationResult.Valid(trimmed)
    }

    fun validatePhone(raw: String, fieldName: String = "phone", context: String = "profile"): ValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ValidationResult.Valid("")
        if (containsHtmlOrScript(trimmed) || !PHONE_REGEX.matches(trimmed)) {
            recordRejectedSubmission(context, fieldName, "malformed_phone")
            return ValidationResult.Invalid(fieldName, "malformed_phone")
        }
        return ValidationResult.Valid(trimmed)
    }

    fun validateRequiredPhone(raw: String, fieldName: String = "phone", context: String = "guardian"): ValidationResult {
        val trimmed = raw.trim()
        val digitCount = trimmed.count { it.isDigit() }
        if (trimmed.isEmpty() || digitCount < 3 || digitCount > 15 || containsHtmlOrScript(trimmed) || !PHONE_REGEX.matches(trimmed)) {
            recordRejectedSubmission(context, fieldName, "malformed_required_phone")
            return ValidationResult.Invalid(fieldName, "malformed_required_phone")
        }
        return ValidationResult.Valid(trimmed)
    }

    /**
     * Validates mobile number input on the SafeHer Login screen and returns normalized E.164 string.
     * Enforces 10 digits for +91 (India) and 7–15 digits for international country codes.
     */
    fun validateLoginMobileNumber(
        countryCode: String,
        rawLocalNumber: String,
        context: String = "login_mobile"
    ): ValidationResult {
        val cleanCode = countryCode.trim()
        if (!Regex("^\\+[0-9]{1,4}$").matches(cleanCode)) {
            recordRejectedSubmission(context, "countryCode", "invalid_country_code")
            return ValidationResult.Invalid(
                fieldName = "countryCode",
                internalReason = "invalid_country_code",
                publicMessage = "Please select a valid country code."
            )
        }
        val trimmed = rawLocalNumber.trim()
        if (trimmed.isEmpty()) {
            recordRejectedSubmission(context, "mobileNumber", "empty_mobile_number")
            return ValidationResult.Invalid(
                fieldName = "mobileNumber",
                internalReason = "empty_mobile_number",
                publicMessage = "Please enter your mobile number to continue."
            )
        }
        if (containsHtmlOrScript(trimmed) || !trimmed.all { it.isDigit() || it == ' ' || it == '-' }) {
            recordRejectedSubmission(context, "mobileNumber", "non_numeric_mobile")
            return ValidationResult.Invalid(
                fieldName = "mobileNumber",
                internalReason = "non_numeric_mobile",
                publicMessage = "Mobile number must contain digits only."
            )
        }
        val digits = trimmed.filter { it.isDigit() }
        val validLength = if (cleanCode == "+91") {
            digits.length == 10 && digits.first() in '6'..'9'
        } else {
            digits.length in 7..15
        }
        if (!validLength) {
            recordRejectedSubmission(context, "mobileNumber", "invalid_mobile_length")
            return ValidationResult.Invalid(
                fieldName = "mobileNumber",
                internalReason = "invalid_mobile_length",
                publicMessage = if (cleanCode == "+91") {
                    "Enter a valid 10-digit Indian mobile number."
                } else {
                    "Enter a valid mobile number (7–15 digits)."
                }
            )
        }
        return ValidationResult.Valid("$cleanCode$digits")
    }

    fun validateOtpCode(rawOtp: String, context: String = "otp_verify"): ValidationResult {
        val trimmed = rawOtp.trim()
        if (trimmed.length != 6 || !trimmed.all { it.isDigit() }) {
            recordRejectedSubmission(context, "otp", "invalid_otp_format")
            return ValidationResult.Invalid(
                fieldName = "otp",
                internalReason = "invalid_otp_format",
                publicMessage = "Please enter the complete 6-digit verification code."
            )
        }
        return ValidationResult.Valid(trimmed)
    }

    fun validateFreeText(
        raw: String,
        fieldName: String,
        minLen: Int = 0,
        maxLen: Int = 300,
        context: String = "form"
    ): ValidationResult {
        val trimmed = raw.trim()
        if (trimmed.length < minLen || trimmed.length > maxLen) {
            recordRejectedSubmission(context, fieldName, "length_out_of_bounds")
            return ValidationResult.Invalid(fieldName, "length_out_of_bounds")
        }
        if (containsHtmlOrScript(trimmed)) {
            recordRejectedSubmission(context, fieldName, "script_or_html_rejected")
            return ValidationResult.Invalid(fieldName, "script_or_html_rejected")
        }
        return ValidationResult.Valid(trimmed)
    }

    fun validatePhotoUri(raw: String, context: String = "profile"): ValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ValidationResult.Valid("")
        if (containsHtmlOrScript(trimmed) || !SAFE_PHOTO_URI_REGEX.matches(trimmed)) {
            recordRejectedSubmission(context, "photoUri", "disallowed_uri_scheme")
            return ValidationResult.Invalid("photoUri", "disallowed_uri_scheme")
        }
        return ValidationResult.Valid(trimmed)
    }

    /**
     * Password strength policy: minimum 8 characters (max 128), at least one letter and one number,
     * and blocks known-breached passwords.
     */
    fun validateStrongPassword(password: String, context: String = "signup"): ValidationResult {
        if (password.length < 8) {
            recordRejectedSubmission(context, "password", "below_min_length_8")
            return ValidationResult.Invalid(
                fieldName = "password",
                internalReason = "below_min_length_8",
                publicMessage = "Password must be at least 8 characters long and include both letters and numbers."
            )
        }
        if (password.length > 128) {
            recordRejectedSubmission(context, "password", "exceeds_max_length_128")
            return ValidationResult.Invalid(
                fieldName = "password",
                internalReason = "exceeds_max_length_128",
                publicMessage = "Password is too long (maximum 128 characters)."
            )
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        if (!hasLetter || !hasDigit) {
            recordRejectedSubmission(context, "password", "insufficient_complexity")
            return ValidationResult.Invalid(
                fieldName = "password",
                internalReason = "insufficient_complexity",
                publicMessage = "Password must include at least one letter and one number."
            )
        }
        if (COMPROMISED_PASSWORDS.any { it.equals(password, ignoreCase = true) }) {
            recordRejectedSubmission(context, "password", "compromised_password_blocked")
            return ValidationResult.Invalid(
                fieldName = "password",
                internalReason = "compromised_password_blocked",
                publicMessage = "This password is too common. Please choose a stronger, unique password."
            )
        }
        return ValidationResult.Valid(password)
    }

    /**
     * Strong 6-digit Safety PIN policy: requires 6 digits and blocks trivial/leaked sequences.
     */
    fun validateSafetyPinStrength(pin: String, context: String = "pin_setup"): ValidationResult {
        if (pin.length != 6 || !pin.all { it.isDigit() }) {
            recordRejectedSubmission(context, "pin", "invalid_pin_format")
            return ValidationResult.Invalid(
                fieldName = "pin",
                internalReason = "invalid_pin_format",
                publicMessage = "Safety PIN must be exactly 6 digits."
            )
        }
        if (pin in COMPROMISED_PINS || pin.toSet().size <= 2) {
            recordRejectedSubmission(context, "pin", "weak_or_common_pin_blocked")
            return ValidationResult.Invalid(
                fieldName = "pin",
                internalReason = "weak_or_common_pin_blocked",
                publicMessage = "Choose a stronger 6-digit PIN (avoid repeating or sequential numbers like 123456)."
            )
        }
        return ValidationResult.Valid(pin)
    }
}
