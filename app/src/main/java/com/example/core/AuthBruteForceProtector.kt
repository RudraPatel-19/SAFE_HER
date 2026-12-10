package com.example.core

import android.content.Context
import java.io.File
import java.security.MessageDigest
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

data class PersistedThrottleAccountState(
    val failureTimestamps: MutableList<Long> = mutableListOf(),
    var cooldownUntilMs: Long = 0L,
    var lockedUntilMs: Long = 0L
)

data class PersistedThrottleSnapshot(
    val globalFailureTimestamps: MutableList<Long> = mutableListOf(),
    val perAccountState: MutableMap<String, PersistedThrottleAccountState> = mutableMapOf()
)

interface ThrottlePersistenceStore {
    fun load(): PersistedThrottleSnapshot
    fun save(snapshot: PersistedThrottleSnapshot)
}

/**
 * Persists brute-force throttling and lockout state in an AES-256-GCM encrypted file
 * inside `noBackupFilesDir` so force-closing or rebooting the device never resets PIN/login lockouts.
 */
class EncryptedFileThrottleStore(
    private val targetFile: File
) : ThrottlePersistenceStore {

    constructor(context: Context, fileName: String) : this(
        File(context.applicationContext.noBackupFilesDir, fileName)
    )

    override fun load(): PersistedThrottleSnapshot {
        return runCatching {
            if (!targetFile.exists()) return PersistedThrottleSnapshot()
            val rawCipher = targetFile.readText(Charsets.UTF_8).trim()
            if (rawCipher.isEmpty()) return PersistedThrottleSnapshot()
            val serialized = KeystoreFieldEncryptor.decryptOrLegacy(rawCipher, fallback = "")
            if (serialized.isBlank()) return PersistedThrottleSnapshot()

            val globalList = mutableListOf<Long>()
            val acctMap = mutableMapOf<String, PersistedThrottleAccountState>()

            serialized.lineSequence().forEach { rawLine ->
                val line = rawLine.trim()
                when {
                    line.startsWith("G:") -> {
                        val payload = line.removePrefix("G:")
                        if (payload.isNotBlank()) {
                            payload.split(',').forEach { token ->
                                token.toLongOrNull()?.takeIf { it > 0L }?.let { globalList.add(it) }
                            }
                        }
                    }
                    line.startsWith("A:") -> {
                        val parts = line.removePrefix("A:").split(':', limit = 4)
                        if (parts.size == 4 && parts[0].isNotBlank()) {
                            val key = parts[0]
                            val cooldown = parts[1].toLongOrNull() ?: 0L
                            val locked = parts[2].toLongOrNull() ?: 0L
                            val failures = mutableListOf<Long>()
                            if (parts[3].isNotBlank()) {
                                parts[3].split(',').forEach { token ->
                                    token.toLongOrNull()?.takeIf { it > 0L }?.let { failures.add(it) }
                                }
                            }
                            acctMap[key] = PersistedThrottleAccountState(
                                failureTimestamps = failures,
                                cooldownUntilMs = cooldown,
                                lockedUntilMs = locked
                            )
                        }
                    }
                }
            }

            PersistedThrottleSnapshot(
                globalFailureTimestamps = globalList,
                perAccountState = acctMap
            )
        }.getOrDefault(PersistedThrottleSnapshot())
    }

    override fun save(snapshot: PersistedThrottleSnapshot) {
        runCatching {
            targetFile.parentFile?.mkdirs()
            val sb = StringBuilder()
            sb.append("G:").append(snapshot.globalFailureTimestamps.joinToString(",")).append('\n')
            snapshot.perAccountState.forEach { (key, state) ->
                val safeKey = key.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
                if (safeKey.isNotBlank()) {
                    sb.append("A:")
                        .append(safeKey).append(':')
                        .append(state.cooldownUntilMs).append(':')
                        .append(state.lockedUntilMs).append(':')
                        .append(state.failureTimestamps.joinToString(","))
                        .append('\n')
                }
            }
            val encrypted = KeystoreFieldEncryptor.encrypt(sb.toString())
            val tmpFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
            tmpFile.writeText(encrypted, Charsets.UTF_8)
            if (!tmpFile.renameTo(targetFile)) {
                targetFile.writeText(encrypted, Charsets.UTF_8)
                tmpFile.delete()
            }
        }
    }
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
    private val onAccountLocked: ((accountKey: String, lockedUntilMs: Long) -> Unit)? = null,
    @Volatile private var persistenceStore: ThrottlePersistenceStore? = null
) {
    private val lock = Any()
    private var initializedFromStore = false
    private val globalFailureTimestamps = mutableListOf<Long>()
    private val perAccountState = mutableMapOf<String, PersistedThrottleAccountState>()

    fun attachPersistenceStore(store: ThrottlePersistenceStore) {
        synchronized(lock) {
            persistenceStore = store
            initializedFromStore = false
            ensureLoadedLocked()
        }
    }

    private fun ensureLoadedLocked() {
        val store = persistenceStore ?: return
        if (initializedFromStore) return
        val loaded = store.load()
        // Merge any in-memory events recorded prior to attaching persistent store
        val mergedGlobal = (globalFailureTimestamps + loaded.globalFailureTimestamps)
            .distinct()
            .sorted()
        globalFailureTimestamps.clear()
        globalFailureTimestamps.addAll(mergedGlobal)

        loaded.perAccountState.forEach { (key, loadedAcct) ->
            val current = perAccountState[key]
            if (current == null) {
                perAccountState[key] = loadedAcct
            } else {
                val mergedFailures = (current.failureTimestamps + loadedAcct.failureTimestamps)
                    .distinct()
                    .sorted()
                    .toMutableList()
                current.failureTimestamps.clear()
                current.failureTimestamps.addAll(mergedFailures)
                current.cooldownUntilMs = maxOf(current.cooldownUntilMs, loadedAcct.cooldownUntilMs)
                current.lockedUntilMs = maxOf(current.lockedUntilMs, loadedAcct.lockedUntilMs)
            }
        }
        initializedFromStore = true
        persistLocked()
    }

    private fun persistLocked() {
        val store = persistenceStore ?: return
        store.save(
            PersistedThrottleSnapshot(
                globalFailureTimestamps = globalFailureTimestamps.toMutableList(),
                perAccountState = perAccountState.mapValues { (_, v) ->
                    PersistedThrottleAccountState(
                        failureTimestamps = v.failureTimestamps.toMutableList(),
                        cooldownUntilMs = v.cooldownUntilMs,
                        lockedUntilMs = v.lockedUntilMs
                    )
                }.toMutableMap()
            )
        )
    }

    fun checkAllowed(accountKey: String): ThrottleDecision = synchronized(lock) {
        ensureLoadedLocked()
        val now = clockMs()
        val normalized = normalizeKey(accountKey)

        // Prune expired Layer 1 global window
        val globalChanged = globalFailureTimestamps.removeAll { (now - it) > layer1WindowMs }
        if (globalFailureTimestamps.size >= layer1MaxAttempts) {
            if (globalChanged) persistLocked()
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
        val acct = perAccountState[normalized]
        if (acct == null) {
            if (globalChanged) persistLocked()
            return ThrottleDecision.Allowed
        }
        val acctChanged = acct.failureTimestamps.removeAll { (now - it) > layer1WindowMs }
        if (globalChanged || acctChanged) {
            persistLocked()
        }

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
        ensureLoadedLocked()
        val now = clockMs()
        val normalized = normalizeKey(accountKey)

        globalFailureTimestamps.removeAll { (now - it) > layer1WindowMs }
        globalFailureTimestamps.add(now)

        val acct = perAccountState.getOrPut(normalized) { PersistedThrottleAccountState() }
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

        persistLocked()

        if (justLocked) {
            onAccountLocked?.invoke(accountKey.trim().lowercase(Locale.ROOT), acct.lockedUntilMs)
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
            ensureLoadedLocked()
            if (perAccountState.remove(normalizeKey(accountKey)) != null) {
                persistLocked()
            }
        }
    }

    fun failureCount(accountKey: String): Int = synchronized(lock) {
        ensureLoadedLocked()
        val now = clockMs()
        val acct = perAccountState[normalizeKey(accountKey)] ?: return 0
        val changed = acct.failureTimestamps.removeAll { (now - it) > layer1WindowMs }
        if (changed) persistLocked()
        acct.failureTimestamps.size
    }

    private fun normalizeKey(raw: String): String {
        val clean = raw.trim().lowercase(Locale.ROOT).ifBlank { "default_account" }
        // Hash identifiers before persisting as map keys so encrypted snapshot doesn't retain plaintext emails
        val digest = MessageDigest.getInstance("SHA-256").digest(clean.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    companion object {
        const val LAYER1_MAX_ATTEMPTS: Int = 15
        const val LAYER2_LOCKOUT_THRESHOLD: Int = 5
        const val WINDOW_MS: Long = 15 * 60 * 1000L // 15 minutes
        const val LOCKOUT_DURATION_MS: Long = 15 * 60 * 1000L // 15 minutes
    }
}
