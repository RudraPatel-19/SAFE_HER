package com.safeher.shared.authentication

/**
 * Shared authentication input validation rules across Android and iOS.
 */
object AuthValidationRules {
    const val MIN_PASSWORD_LENGTH = 8
    const val PIN_LENGTH = 4

    private val EMAIL_REGEX =
        Regex("^[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}$")

    private val WEAK_PASSWORDS = setOf(
        "password",
        "password1",
        "password123",
        "12345678",
        "qwerty123",
        "letmein1",
        "admin123",
        "safeher1"
    )

    fun isValidEmail(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.length in 5..120 && EMAIL_REGEX.matches(trimmed)
    }

    fun validatePassword(raw: String): String? {
        if (raw.length < MIN_PASSWORD_LENGTH) {
            return "Password must be at least $MIN_PASSWORD_LENGTH characters."
        }
        if (raw.lowercase() in WEAK_PASSWORDS) {
            return "Choose a stronger password that is not commonly breached."
        }
        val hasLetter = raw.any { it.isLetter() }
        val hasDigit = raw.any { it.isDigit() }
        if (!hasLetter || !hasDigit) {
            return "Password must include at least one letter and one number."
        }
        return null
    }

    fun isValidFourDigitPin(pin: String): Boolean =
        pin.length == PIN_LENGTH && pin.all { it.isDigit() }

    fun validateDualPins(normalPin: String, duressPin: String): String? {
        if (!isValidFourDigitPin(normalPin)) return "Normal PIN must be exactly 4 digits."
        if (!isValidFourDigitPin(duressPin)) return "Duress PIN must be exactly 4 digits."
        if (normalPin == duressPin) return "Duress PIN must be different from Normal PIN."
        return null
    }
}
