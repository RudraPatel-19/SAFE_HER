package com.example.core

import android.util.Log
import com.google.firebase.firestore.FirebaseFirestoreException

data class SecurityAuditEvent(
    val timestampMs: Long,
    val severity: String,
    val category: String,
    val message: String,
    val metadata: Map<String, String> = emptyMap()
)

/**
 * Centralized secret-safe structured security & error logger.
 *
 * - Redacts credentials, tokens, emails, and API keys before emitting any log entry.
 * - Maps internal exceptions to generic production user-facing messages so stack traces,
 *   collection paths, and internal system details are never exposed to the UI.
 */
object SafeHerSecurityLogger {

    private const val TAG = "SafeHerSecurity"
    private const val MAX_EVENTS = 250

    private val REDACT_PATTERNS = listOf(
        Regex("(?i)(bearer\\s+)[A-Za-z0-9._\\-]+") to "$1[REDACTED]",
        Regex("(?i)(password|passwd|pin|secret|token|apikey|api_key|authorization)\\s*[:=]\\s*\\S+") to "$1=[REDACTED]",
        Regex("\\bAIza[0-9A-Za-z\\-_]{20,}\\b") to "[REDACTED_KEY]",
        Regex("\\bsk-[A-Za-z0-9]{16,}\\b") to "[REDACTED_KEY]",
        Regex("\\bghp_[A-Za-z0-9]{20,}\\b") to "[REDACTED_KEY]",
        Regex("\\beyJ[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\.[A-Za-z0-9_\\-]+\\b") to "[REDACTED_JWT]",
        Regex("([A-Za-z0-9+_.-])[A-Za-z0-9+_.-]*@([A-Za-z0-9.-]+\\.[A-Za-z]{2,24})") to "$1***@$2"
    )

    private val SENSITIVE_META_KEYS = setOf(
        "password", "pin", "token", "idtoken", "accesstoken", "refreshtoken",
        "secret", "apikey", "authorization", "cookie", "session"
    )

    private val lock = Any()
    private val events = ArrayDeque<SecurityAuditEvent>()

    fun redactSecrets(raw: String): String {
        var cleaned = raw.replace('\n', ' ').replace('\r', ' ')
        for ((pattern, replacement) in REDACT_PATTERNS) {
            cleaned = pattern.replace(cleaned, replacement)
        }
        return cleaned.take(400)
    }

    fun maskEmail(email: String?): String {
        val trimmed = email?.trim().orEmpty()
        if (trimmed.isEmpty() || !trimmed.contains("@")) return ""
        val parts = trimmed.split("@", limit = 2)
        val local = parts[0]
        val domain = parts[1]
        val visible = local.take(1)
        return "$visible***@$domain"
    }

    fun logEvent(
        category: String,
        message: String,
        severity: String = "INFO",
        metadata: Map<String, String> = emptyMap()
    ) {
        val safeMessage = redactSecrets(message)
        val safeMetadata = metadata.mapValues { (k, v) ->
            if (k.lowercase() in SENSITIVE_META_KEYS) "[REDACTED]" else redactSecrets(v)
        }
        val event = SecurityAuditEvent(
            timestampMs = System.currentTimeMillis(),
            severity = severity,
            category = category,
            message = safeMessage,
            metadata = safeMetadata
        )
        synchronized(lock) {
            if (events.size >= MAX_EVENTS) {
                events.removeFirst()
            }
            events.addLast(event)
        }
        val metaSummary = if (safeMetadata.isEmpty()) {
            ""
        } else {
            " " + safeMetadata.entries.joinToString(", ") { "${it.key}=${it.value}" }
        }
        try {
            when (severity) {
                "ERROR" -> Log.e(TAG, "[$category] $safeMessage$metaSummary")
                "WARN" -> Log.w(TAG, "[$category] $safeMessage$metaSummary")
                else -> Log.i(TAG, "[$category] $safeMessage$metaSummary")
            }
        } catch (_: RuntimeException) {
            // Unit test JVM without android.util.Log stub
        }
    }

    fun logInternalError(category: String, context: String, error: Throwable) {
        val errorClass = error::class.java.simpleName
        val safeReason = redactSecrets(error.message.orEmpty())
        logEvent(
            category = category,
            message = "$context ($errorClass: $safeReason)",
            severity = "ERROR"
        )
    }

    /**
     * Converts any internal exception into a safe, generic user-facing message
     * so production users never see stack traces, Firestore paths, or raw exception details.
     */
    fun toPublicErrorMessage(error: Throwable?, fallback: String = "Something went wrong. Please try again."): String {
        if (error == null) return fallback
        if (error is AiQuotaExceededException) {
            return error.publicMessage
        }
        if (error is FirebaseFirestoreException) {
            return when (error.code) {
                FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                    "You don't have permission to complete this action. Please verify your account and try again."
                FirebaseFirestoreException.Code.UNAUTHENTICATED ->
                    "Please sign in again to continue."
                FirebaseFirestoreException.Code.UNAVAILABLE,
                FirebaseFirestoreException.Code.DEADLINE_EXCEEDED ->
                    "Service is temporarily unavailable. Your changes will retry when connection improves."
                FirebaseFirestoreException.Code.RESOURCE_EXHAUSTED ->
                    "Usage limit reached. Please wait a moment and try again."
                else -> fallback
            }
        }
        return fallback
    }

    fun recentEvents(): List<SecurityAuditEvent> = synchronized(lock) {
        events.toList()
    }

    fun clearEventsForTest() = synchronized(lock) {
        events.clear()
    }
}

/**
 * Thrown when a user reaches their server-enforced daily AI safety request cap or burst cooldown.
 */
class AiQuotaExceededException(
    val publicMessage: String
) : IllegalStateException(publicMessage)
