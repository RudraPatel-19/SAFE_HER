package com.example.core

import android.content.Intent
import java.net.URI

enum class SafeDeepLinkTarget {
    HOME,
    MAP,
    ALERTS,
    PROFILE,
    GUARDIANS
}

sealed interface DeepLinkValidationResult {
    data object None : DeepLinkValidationResult
    data class Allowed(val target: SafeDeepLinkTarget) : DeepLinkValidationResult
    data class Rejected(val reason: String) : DeepLinkValidationResult
}

/**
 * Validates incoming deep links before routing.
 *
 * Security guarantees:
 * - Only accepts allowlisted schemes (`https` on `safeher.app` or `safeher://app`).
 * - Rejects unknown hosts, path traversal (`..`), markup/script payloads, and sensitive action URLs.
 * - Never executes sensitive mutations (SOS cancellation, vault decryption, account/guardian changes)
 *   directly from a deep link — only maps to safe read-only navigation targets after auth verification.
 */
object DeepLinkValidator {

    private val ALLOWED_HTTPS_HOSTS = setOf("safeher.app", "www.safeher.app")
    private val ALLOWED_CUSTOM_HOSTS = setOf("app", "open")

    private val SAFE_ROUTE_MAP = mapOf(
        "/home" to SafeDeepLinkTarget.HOME,
        "/map" to SafeDeepLinkTarget.MAP,
        "/journey" to SafeDeepLinkTarget.MAP,
        "/alerts" to SafeDeepLinkTarget.ALERTS,
        "/reports" to SafeDeepLinkTarget.ALERTS,
        "/profile" to SafeDeepLinkTarget.PROFILE,
        "/guardians" to SafeDeepLinkTarget.GUARDIANS
    )

    // Sensitive paths are NEVER allowed to auto-execute from an external intent
    private val BLOCKED_SENSITIVE_KEYWORDS = listOf(
        "cancel-sos", "cancelsos", "delete", "vault", "export", "reset", "token", "admin", "verify-pin"
    )

    fun parseAndValidate(intent: Intent?): DeepLinkValidationResult {
        if (intent == null) return DeepLinkValidationResult.None
        if (intent.action != Intent.ACTION_VIEW) return DeepLinkValidationResult.None
        val uriString = intent.dataString ?: return DeepLinkValidationResult.None
        return validateUriString(uriString)
    }

    fun validateUriString(rawUri: String?): DeepLinkValidationResult {
        val trimmed = rawUri?.trim().orEmpty()
        if (trimmed.isEmpty()) return DeepLinkValidationResult.None

        if (trimmed.length > 256 || SecurityInputValidator.containsHtmlOrScript(trimmed) || trimmed.contains("..")) {
            SafeHerSecurityLogger.logEvent(
                category = "DEEP_LINK",
                message = "Rejected malformed or unsafe deep link",
                severity = "WARN"
            )
            return DeepLinkValidationResult.Rejected("malformed_or_unsafe_uri")
        }

        val parsed = try {
            URI(trimmed)
        } catch (_: Exception) {
            SafeHerSecurityLogger.logEvent("DEEP_LINK", "Rejected unparseable deep link", "WARN")
            return DeepLinkValidationResult.Rejected("unparseable_uri")
        }

        val scheme = parsed.scheme?.lowercase().orEmpty()
        val host = parsed.host?.lowercase().orEmpty()
        val path = (parsed.path ?: "").trimEnd('/').lowercase().ifEmpty { "/home" }

        val hostValid = when (scheme) {
            "https" -> host in ALLOWED_HTTPS_HOSTS
            "safeher" -> host in ALLOWED_CUSTOM_HOSTS
            else -> false
        }

        if (!hostValid) {
            SafeHerSecurityLogger.logEvent(
                category = "DEEP_LINK",
                message = "Rejected deep link with untrusted scheme or host",
                severity = "WARN",
                metadata = mapOf("scheme" to scheme, "host" to host)
            )
            return DeepLinkValidationResult.Rejected("untrusted_scheme_or_host")
        }

        val loweredFull = "$path?${parsed.rawQuery.orEmpty()}".lowercase()
        if (BLOCKED_SENSITIVE_KEYWORDS.any { it in loweredFull }) {
            SafeHerSecurityLogger.logEvent(
                category = "DEEP_LINK",
                message = "Blocked sensitive action trigger from external deep link",
                severity = "WARN",
                metadata = mapOf("path" to path)
            )
            return DeepLinkValidationResult.Rejected("sensitive_action_disallowed")
        }

        val target = SAFE_ROUTE_MAP[path]
        if (target == null) {
            SafeHerSecurityLogger.logEvent(
                category = "DEEP_LINK",
                message = "Rejected unknown deep link route",
                severity = "WARN",
                metadata = mapOf("path" to path)
            )
            return DeepLinkValidationResult.Rejected("unknown_route")
        }

        return DeepLinkValidationResult.Allowed(target)
    }
}
