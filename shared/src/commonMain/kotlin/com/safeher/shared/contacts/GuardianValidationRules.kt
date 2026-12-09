package com.safeher.shared.contacts

/**
 * Shared trusted emergency contact rules (max-5 limit, E.164 digit normalization, duplicate guard).
 */
object GuardianValidationRules {
    const val MAX_TRUSTED_GUARDIANS = 5

    fun normalizePhoneDigits(phone: String): String = phone.filter { it.isDigit() }

    fun sanitizeDialNumber(raw: String): String? {
        val cleaned = raw.trim().filter { it.isDigit() || it == '+' || it == '*' || it == '#' }.take(24)
        return cleaned.ifBlank { null }
    }

    fun isDuplicateGuardianPhone(candidatePhone: String, existingPhones: List<String>): Boolean {
        val candidateDigits = normalizePhoneDigits(candidatePhone)
        if (candidateDigits.length < 3) return false
        val candidateTail = candidateDigits.takeLast(10)
        return existingPhones.any { existing ->
            val existingDigits = normalizePhoneDigits(existing)
            existingDigits.isNotEmpty() &&
                (existingDigits == candidateDigits ||
                    (candidateTail.length >= 7 && existingDigits.takeLast(10) == candidateTail))
        }
    }

    fun canAddGuardian(currentCount: Int, candidatePhone: String, existingPhones: List<String>): String? {
        if (currentCount >= MAX_TRUSTED_GUARDIANS) {
            return "You can add up to $MAX_TRUSTED_GUARDIANS trusted guardians."
        }
        if (normalizePhoneDigits(candidatePhone).length < 7) {
            return "Enter a valid phone number."
        }
        if (isDuplicateGuardianPhone(candidatePhone, existingPhones)) {
            return "This phone number is already in your trusted contacts."
        }
        return null
    }
}
