package com.example.features.sos.pin

import com.example.core.AuthBruteForceProtector
import com.example.core.CredentialHasher
import com.example.core.ThrottleDecision

/**
 * Result of validating a user's proposed 4-digit Normal PIN and Duress PIN configuration.
 */
sealed class DualPinConfigValidation {
    data object Valid : DualPinConfigValidation()
    data class Invalid(val message: String) : DualPinConfigValidation()
}

/**
 * Outcome of evaluating a 4-digit PIN entry during SOS cancellation or verification.
 */
sealed class DualPinVerifyResult {
    data object NormalPinMatched : DualPinVerifyResult()
    data object DuressPinMatched : DualPinVerifyResult()
    data class Incorrect(val message: String, val attemptsRemaining: Int) : DualPinVerifyResult()
    data class LockedOut(val retryAfterSeconds: Long, val message: String) : DualPinVerifyResult()
    data object NotConfigured : DualPinVerifyResult()
}

data class DualPinEvaluationWithUpgrade(
    val result: DualPinVerifyResult,
    val upgradedNormalHash: String? = null,
    val upgradedDuressHash: String? = null
)

/**
 * Secure 4-digit Dual PIN verification engine supporting:
 * 1. NORMAL PIN (4 digits): verifies safely and cancels active SOS / exits verification normally.
 * 2. DURESS PIN (4 digits, must differ from Normal PIN): triggers discreet background SOS while
 *    displaying a neutral, non-alarming UI state.
 * 3. OTHER INCORRECT PIN: displays generic error with rate-limiting / lockout without triggering SOS.
 *
 * All hashes use PBKDF2-HMAC-SHA256 (120,000 iterations, 16-byte random salt, constant-time compare).
 * Plaintext PINs are never persisted or uploaded to Firebase.
 */
class DualPinManager(
    private val bruteForceProtector: AuthBruteForceProtector = AuthBruteForceProtector(
        layer2LockoutThreshold = 5,
        layer2LockoutDurationMs = 15L * 60L * 1000L,
        publicFailureMessage = "Incorrect 4-digit PIN. Please try again."
    )
) {
    companion object {
        private val FOUR_DIGIT_REGEX = Regex("^\\d{4}$")
        private val WEAK_PINS = setOf(
            "0000", "1111", "2222", "3333", "4444", "5555", "6666", "7777", "8888", "9999",
            "1234", "4321", "0123", "3210", "2580", "1122", "1212"
        )
        const val ACCOUNT_KEY = "safeher_dual_pin_4digit"
    }

    fun validateSinglePin(pin: String, label: String = "PIN"): DualPinConfigValidation {
        val clean = pin.trim()
        if (!FOUR_DIGIT_REGEX.matches(clean)) {
            return DualPinConfigValidation.Invalid("$label must be exactly 4 digits.")
        }
        if (clean in WEAK_PINS) {
            return DualPinConfigValidation.Invalid(
                "Choose a stronger 4-digit $label (avoid repeated or sequential digits like 1234 or 0000)."
            )
        }
        return DualPinConfigValidation.Valid
    }

    fun validatePinPair(
        normalPin: String,
        duressPin: String,
        confirmDuressPin: String
    ): DualPinConfigValidation {
        val normalCheck = validateSinglePin(normalPin, "Normal PIN")
        if (normalCheck is DualPinConfigValidation.Invalid) return normalCheck

        val duressCheck = validateSinglePin(duressPin, "Duress PIN")
        if (duressCheck is DualPinConfigValidation.Invalid) return duressCheck

        if (duressPin.trim() != confirmDuressPin.trim()) {
            return DualPinConfigValidation.Invalid("Duress PIN confirmation does not match.")
        }
        if (normalPin.trim() == duressPin.trim()) {
            return DualPinConfigValidation.Invalid("Duress PIN must be different from your Normal PIN.")
        }
        return DualPinConfigValidation.Valid
    }

    fun hashPin(pin: String): String = CredentialHasher.hash(pin.trim())

    /**
     * Evaluates [enteredPin] in constant time against BOTH stored hashes (always checking both
     * when configured to avoid timing side-channels between Normal and Duress PINs).
     */
    fun evaluatePin(
        enteredPin: String,
        storedNormalHash: String,
        storedDuressHash: String,
        accountKey: String = ACCOUNT_KEY
    ): DualPinVerifyResult {
        return evaluatePinWithMigration(
            enteredPin = enteredPin,
            storedNormalHash = storedNormalHash,
            storedDuressHash = storedDuressHash,
            accountKey = accountKey
        ).result
    }

    /**
     * Evaluates [enteredPin] in constant time against BOTH stored hashes and returns any
     * upgraded PBKDF2 hash when a legacy or lower-iteration hash matches.
     */
    fun evaluatePinWithMigration(
        enteredPin: String,
        storedNormalHash: String,
        storedDuressHash: String,
        accountKey: String = ACCOUNT_KEY
    ): DualPinEvaluationWithUpgrade {
        if (storedNormalHash.isBlank()) {
            return DualPinEvaluationWithUpgrade(DualPinVerifyResult.NotConfigured)
        }

        val clean = enteredPin.trim()
        if (!FOUR_DIGIT_REGEX.matches(clean)) {
            return DualPinEvaluationWithUpgrade(
                DualPinVerifyResult.Incorrect(
                    message = "Enter a 4-digit PIN.",
                    attemptsRemaining = 5
                )
            )
        }

        when (val preCheck = bruteForceProtector.checkAllowed(accountKey)) {
            is ThrottleDecision.Blocked -> {
                val retrySec = ((preCheck.retryAfterMs + 999L) / 1000L).coerceAtLeast(1L)
                val msg = if (preCheck.retryAfterMs >= 60_000L) {
                    val mins = ((retrySec + 59L) / 60L).coerceAtLeast(1L)
                    "Too many incorrect PIN attempts. Try again in $mins minute(s)."
                } else {
                    "Please wait ${retrySec}s before trying again."
                }
                return DualPinEvaluationWithUpgrade(
                    DualPinVerifyResult.LockedOut(
                        retryAfterSeconds = retrySec,
                        message = msg
                    )
                )
            }
            ThrottleDecision.Allowed -> Unit
        }

        // Always evaluate both hashes to keep verification timing uniform
        val normalOutcome = CredentialHasher.verify(clean, storedNormalHash)
        val duressOutcome = if (storedDuressHash.isNotBlank()) {
            CredentialHasher.verify(clean, storedDuressHash)
        } else {
            CredentialHasher.verify(clean, storedNormalHash).copy(valid = false)
        }

        return when {
            normalOutcome.valid -> {
                bruteForceProtector.recordSuccess(accountKey)
                DualPinEvaluationWithUpgrade(
                    result = DualPinVerifyResult.NormalPinMatched,
                    upgradedNormalHash = normalOutcome.upgradedHash
                )
            }
            duressOutcome.valid -> {
                bruteForceProtector.recordSuccess(accountKey)
                DualPinEvaluationWithUpgrade(
                    result = DualPinVerifyResult.DuressPinMatched,
                    upgradedDuressHash = duressOutcome.upgradedHash
                )
            }
            else -> {
                val failure = bruteForceProtector.recordFailure(accountKey)
                val res = if (failure.accountJustLocked) {
                    val retrySec = ((failure.retryAfterMs + 999L) / 1000L).coerceAtLeast(1L)
                    val mins = ((retrySec + 59L) / 60L).coerceAtLeast(1L)
                    DualPinVerifyResult.LockedOut(
                        retryAfterSeconds = retrySec,
                        message = "PIN temporarily locked after repeated failures. Try again in $mins minute(s)."
                    )
                } else {
                    val remaining = (5 - bruteForceProtector.failureCount(accountKey)).coerceAtLeast(1)
                    DualPinVerifyResult.Incorrect(
                        message = "Incorrect PIN. Please check and try again.",
                        attemptsRemaining = remaining
                    )
                }
                DualPinEvaluationWithUpgrade(res)
            }
        }
    }

    fun resetThrottle(accountKey: String = ACCOUNT_KEY) {
        bruteForceProtector.recordSuccess(accountKey)
    }
}
