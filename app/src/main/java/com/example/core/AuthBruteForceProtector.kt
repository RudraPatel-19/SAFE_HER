package com.example.core

import java.util.Locale

sealed interface ThrottleDecision {
    data object Allowed : ThrottleDecision
    data class Blocked(
        val retryAfterMs: Long,
        val reasonInternal: String,
        val accountJustLocked: Boolean = false,
        // Identical generic message for rate-limit, lockout, or wrong credential to prevent leaks
        val publicMessage: String
    ) : ThrottleDecision
}

/**
 * Two-layer brute-force protector for authentication & Safety PIN verification.
 *
 * Layer 1 (Device/IP-level sliding window):
 *   - 15 failed attempts per 15 minutes across all identifiers.
 *   - High enough that legitimate users never notice, strict enough to stop automated spray scripts.
 *
 * Layer 2 (Per-account / per-target progressive backoff + temporary lockout):
 *   - Attempts 1-2: 0ms delay (normal typo tolerance).
 *   - Attempt 3: 2s cooldown delay.
 *   - Attempt 4: 5s cooldown delay.
 *   - Attempt 5 (within 15 min): 15-minute temporary lockout + account-lock notification hook.
 *
 * All blocked responses return the exact same generic message as a normal wrong credential
 * so attackers cannot distinguish rate-limiting, lockout, or invalid account state.
 */
class AuthBruteForceProtector(
    private val layer1MaxAttempts: Int = LAYER1_MAX_ATTEMPTS,
    private val layer1WindowMs: Long = WINDOW_MS,
    private val layer2LockoutThreshold: Int = LAYER2_LOCKOUT_THRESHOLD,
    private val layer2LockoutDurationMs: Long = LOCKOUT_DURATION_MS,
    private val publicFailureMessage: String = ValidationResult.GENERIC_AUTH_ERROR,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val onAccountLocked: ((accountKey: String, lockedUntilMs: Long) -> Unit)? = null
) {
    private data class AccountState(
        val failureTimestamps: MutableList<Long> = mutableListOf(),
        var cooldownUntilMs: Long = 0L,
        var lockedUntilMs: Long = 0L
    )

    private val lock = Any()
    private val globalFailureTimestamps = mutableListOf<Long>()
    private val perAccountState = mutableMapOf<String, AccountState>()

    fun checkAllowed(accountKey: String): ThrottleDecision = synchronized(lock) {
        val now = clockMs()
        val normalized = normalizeKey(accountKey)

        // Prune expired Layer 1 global window
        globalFailureTimestamps.removeAll { (now - it) > layer1WindowMs }
        if (globalFailureTimestamps.size >= layer1MaxAttempts) {
            val oldest = globalFailureTimestamps.firstOrNull() ?: now
            val retryAfter = (layer1WindowMs - (now - oldest)).coerceAtLeast(1_000L)
            SecurityInputValidator.recordRejectedSubmission("auth_throttle", "layer1_ip_device", "rate_limit_exceeded")
            return ThrottleDecision.Blocked(
                retryAfterMs = retryAfter,
                reasonInternal = "layer1_rate_limit",
                publicMessage = publicFailureMessage
            )
        }

        // Check Layer 2 per-account lockout and progressive backoff
        val acct = perAccountState[normalized] ?: return ThrottleDecision.Allowed
        acct.failureTimestamps.removeAll { (now - it) > layer1WindowMs }

        if (now < acct.lockedUntilMs) {
            return ThrottleDecision.Blocked(
                retryAfterMs = (acct.lockedUntilMs - now).coerceAtLeast(1_000L),
                reasonInternal = "layer2_account_locked",
                publicMessage = publicFailureMessage
            )
        }
        if (now < acct.cooldownUntilMs) {
            return ThrottleDecision.Blocked(
                retryAfterMs = (acct.cooldownUntilMs - now).coerceAtLeast(500L),
                reasonInternal = "layer2_progressive_delay",
                publicMessage = publicFailureMessage
            )
        }
        return ThrottleDecision.Allowed
    }

    /**
     * Records a failed login or PIN attempt, updates progressive backoff / lockout,
     * and returns the uniform generic failure response.
     */
    fun recordFailure(accountKey: String): ThrottleDecision.Blocked = synchronized(lock) {
        val now = clockMs()
        val normalized = normalizeKey(accountKey)

        globalFailureTimestamps.removeAll { (now - it) > layer1WindowMs }
        globalFailureTimestamps.add(now)

        val acct = perAccountState.getOrPut(normalized) { AccountState() }
        acct.failureTimestamps.removeAll { (now - it) > layer1WindowMs }
        acct.failureTimestamps.add(now)

        val count = acct.failureTimestamps.size
        var justLocked = false
        val retryAfterMs = when {
            count >= layer2LockoutThreshold -> {
                acct.lockedUntilMs = now + layer2LockoutDurationMs
                justLocked = true
                SecurityInputValidator.recordRejectedSubmission("auth_throttle", "layer2_account", "account_locked_15m")
                layer2LockoutDurationMs
            }
            count == 4 -> {
                acct.cooldownUntilMs = now + 5_000L
                5_000L
            }
            count == 3 -> {
                acct.cooldownUntilMs = now + 2_000L
                2_000L
            }
            else -> 0L
        }

        if (justLocked) {
            onAccountLocked?.invoke(normalized, acct.lockedUntilMs)
        }

        ThrottleDecision.Blocked(
            retryAfterMs = retryAfterMs,
            reasonInternal = if (justLocked) "layer2_account_locked" else "invalid_credentials",
            accountJustLocked = justLocked,
            publicMessage = publicFailureMessage
        )
    }

    fun recordSuccess(accountKey: String) {
        synchronized(lock) {
            perAccountState.remove(normalizeKey(accountKey))
        }
    }

    fun failureCount(accountKey: String): Int = synchronized(lock) {
        val now = clockMs()
        val acct = perAccountState[normalizeKey(accountKey)] ?: return 0
        acct.failureTimestamps.removeAll { (now - it) > layer1WindowMs }
        acct.failureTimestamps.size
    }

    private fun normalizeKey(raw: String): String =
        raw.trim().lowercase(Locale.ROOT).ifBlank { "default_account" }

    companion object {
        const val LAYER1_MAX_ATTEMPTS: Int = 15
        const val LAYER2_LOCKOUT_THRESHOLD: Int = 5
        const val WINDOW_MS: Long = 15 * 60 * 1000L // 15 minutes
        const val LOCKOUT_DURATION_MS: Long = 15 * 60 * 1000L // 15 minutes
    }
}
