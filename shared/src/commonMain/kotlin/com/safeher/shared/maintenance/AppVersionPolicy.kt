package com.safeher.shared.maintenance

/**
 * Semantic Version (`MAJOR.MINOR.PATCH`) used across Android and iOS update checks.
 */
data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int
) : Comparable<SemanticVersion> {

    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        return patch.compareTo(other.patch)
    }

    override fun toString(): String = "$major.$minor.$patch"

    companion object {
        fun parse(raw: String?): SemanticVersion? {
            val clean = raw?.trim()?.removePrefix("v")?.substringBefore("-")?.substringBefore("+")
                ?: return null
            val parts = clean.split(".")
            if (parts.size != 3) return null
            val maj = parts[0].toIntOrNull() ?: return null
            val min = parts[1].toIntOrNull() ?: return null
            val pat = parts[2].toIntOrNull() ?: return null
            if (maj < 0 || min < 0 || pat < 0) return null
            return SemanticVersion(maj, min, pat)
        }
    }
}

sealed interface UpdatePolicyDecision {
    data class UpToDate(val currentVersion: String) : UpdatePolicyDecision
    data class OptionalUpdateAvailable(
        val currentVersion: String,
        val latestVersion: String,
        val releaseNotes: String
    ) : UpdatePolicyDecision

    data class CriticalUpdateRequired(
        val currentVersion: String,
        val latestVersion: String,
        val minSupportedVersion: String,
        val reason: String
    ) : UpdatePolicyDecision
}

/**
 * Shared update policy evaluator. Never forces unnecessary updates; escalates to required update
 * only when running below [minSupportedVersion] or when a critical security/SOS fix is flagged.
 */
object AppVersionPolicy {

    const val CURRENT_RELEASE_VERSION = "1.0.0"
    const val MIN_SUPPORTED_VERSION = "1.0.0"

    fun evaluate(
        currentVersionRaw: String,
        latestVersionRaw: String,
        minSupportedVersionRaw: String = MIN_SUPPORTED_VERSION,
        criticalSecurityOrSosUpdate: Boolean = false,
        releaseNotes: String = ""
    ): UpdatePolicyDecision {
        val current = SemanticVersion.parse(currentVersionRaw)
            ?: return UpdatePolicyDecision.UpToDate(currentVersionRaw)
        val latest = SemanticVersion.parse(latestVersionRaw)
            ?: return UpdatePolicyDecision.UpToDate(current.toString())
        val minSupported = SemanticVersion.parse(minSupportedVersionRaw) ?: current

        if (current < minSupported) {
            return UpdatePolicyDecision.CriticalUpdateRequired(
                currentVersion = current.toString(),
                latestVersion = latest.toString(),
                minSupportedVersion = minSupported.toString(),
                reason = releaseNotes.ifBlank {
                    "This version of SafeHer is below the minimum supported version ($minSupported) for SOS & security reliability."
                }
            )
        }

        if (current < latest) {
            if (criticalSecurityOrSosUpdate) {
                return UpdatePolicyDecision.CriticalUpdateRequired(
                    currentVersion = current.toString(),
                    latestVersion = latest.toString(),
                    minSupportedVersion = minSupported.toString(),
                    reason = releaseNotes.ifBlank {
                        "A critical SOS or security update ($latest) is available. Please update SafeHer."
                    }
                )
            }
            return UpdatePolicyDecision.OptionalUpdateAvailable(
                currentVersion = current.toString(),
                latestVersion = latest.toString(),
                releaseNotes = releaseNotes.ifBlank {
                    "SafeHer $latest is available with stability and safety improvements."
                }
            )
        }

        return UpdatePolicyDecision.UpToDate(current.toString())
    }
}

/**
 * Feedback submission types matching Phase 13 User Feedback System requirements.
 */
enum class FeedbackType(val wireValue: String, val displayLabel: String) {
    FEEDBACK("FEEDBACK", "General Feedback"),
    BUG_REPORT("BUG_REPORT", "Report a Bug"),
    FEATURE_REQUEST("FEATURE_REQUEST", "Suggest a Feature")
}

/**
 * Exact 7 feedback categories required across Android, iOS, and Firestore security rules.
 */
enum class FeedbackCategory(val wireValue: String, val displayLabel: String) {
    UI_UX("UI_UX", "UI/UX issue"),
    LOGIN("LOGIN", "Login issue"),
    SOS("SOS", "SOS issue"),
    LOCATION("LOCATION", "Location issue"),
    NOTIFICATION("NOTIFICATION", "Notification issue"),
    PERFORMANCE("PERFORMANCE", "Performance issue"),
    OTHER("OTHER", "Other")
}

sealed interface FeedbackValidationResult {
    data class Valid(
        val type: FeedbackType,
        val category: FeedbackCategory,
        val rating: Int,
        val message: String,
        val platform: String,
        val appVersion: String
    ) : FeedbackValidationResult

    data class Invalid(val reason: String) : FeedbackValidationResult
}

object FeedbackValidator {

    private val markupRegex = Regex("<[^>]*>")

    fun validate(
        type: FeedbackType,
        category: FeedbackCategory,
        rating: Int,
        rawMessage: String,
        platform: String,
        appVersion: String
    ): FeedbackValidationResult {
        if (rating !in 0..5) {
            return FeedbackValidationResult.Invalid("Rating must be between 0 (unrated) and 5 stars.")
        }
        val cleanMessage = markupRegex.replace(rawMessage, "").trim()
        if (cleanMessage.length < 10) {
            return FeedbackValidationResult.Invalid("Please provide at least 10 characters so our team can investigate.")
        }
        if (cleanMessage.length > 1200) {
            return FeedbackValidationResult.Invalid("Feedback message must be 1200 characters or fewer.")
        }
        val normalizedPlatform = platform.trim().uppercase()
        if (normalizedPlatform !in setOf("ANDROID", "IOS")) {
            return FeedbackValidationResult.Invalid("Invalid platform identifier.")
        }
        val cleanVersion = appVersion.trim().take(24).ifBlank { AppVersionPolicy.CURRENT_RELEASE_VERSION }
        return FeedbackValidationResult.Valid(
            type = type,
            category = category,
            rating = rating,
            message = cleanMessage,
            platform = normalizedPlatform,
            appVersion = cleanVersion
        )
    }
}
