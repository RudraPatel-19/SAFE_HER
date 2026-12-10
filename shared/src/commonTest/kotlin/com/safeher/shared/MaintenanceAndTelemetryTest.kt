package com.safeher.shared

import com.safeher.shared.maintenance.AppVersionPolicy
import com.safeher.shared.maintenance.FeedbackCategory
import com.safeher.shared.maintenance.FeedbackType
import com.safeher.shared.maintenance.FeedbackValidationResult
import com.safeher.shared.maintenance.FeedbackValidator
import com.safeher.shared.maintenance.SemanticVersion
import com.safeher.shared.maintenance.UpdatePolicyDecision
import com.safeher.shared.monitoring.HealthEventCategory
import com.safeher.shared.monitoring.SosLifecycleStage
import com.safeher.shared.monitoring.TelemetrySanitizer
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MaintenanceAndTelemetryTest {

    @Test
    fun semanticVersionComparisonAndUpdatePolicyNeverForceUnnecessaryUpdates() {
        val v100 = SemanticVersion.parse("1.0.0")!!
        val v101 = SemanticVersion.parse("1.0.1")!!
        val v110 = SemanticVersion.parse("1.1.0")!!
        assertTrue(v100 < v101)
        assertTrue(v101 < v110)

        // Same version -> UpToDate
        assertIs<UpdatePolicyDecision.UpToDate>(
            AppVersionPolicy.evaluate("1.0.0", "1.0.0", "1.0.0")
        )

        // Newer minor version without critical flag -> Optional only
        val optional = AppVersionPolicy.evaluate(
            currentVersionRaw = "1.0.0",
            latestVersionRaw = "1.1.0",
            minSupportedVersionRaw = "1.0.0",
            criticalSecurityOrSosUpdate = false
        )
        assertIs<UpdatePolicyDecision.OptionalUpdateAvailable>(optional)

        // Critical SOS/security patch -> CriticalUpdateRequired
        val critical = AppVersionPolicy.evaluate(
            currentVersionRaw = "1.0.0",
            latestVersionRaw = "1.0.1",
            minSupportedVersionRaw = "1.0.0",
            criticalSecurityOrSosUpdate = true
        )
        assertIs<UpdatePolicyDecision.CriticalUpdateRequired>(critical)

        // Below minimum supported version -> CriticalUpdateRequired
        val belowMin = AppVersionPolicy.evaluate(
            currentVersionRaw = "0.9.5",
            latestVersionRaw = "1.0.0",
            minSupportedVersionRaw = "1.0.0",
            criticalSecurityOrSosUpdate = false
        )
        assertIs<UpdatePolicyDecision.CriticalUpdateRequired>(belowMin)
    }

    @Test
    fun feedbackValidatorEnforcesAllSevenCategoriesRatingBoundsAndMarkupSanitization() {
        assertEquals(7, FeedbackCategory.entries.size)
        assertEquals(3, FeedbackType.entries.size)

        val valid = FeedbackValidator.validate(
            type = FeedbackType.BUG_REPORT,
            category = FeedbackCategory.SOS,
            rating = 4,
            rawMessage = "  <b>Countdown</b> froze briefly after toggling airplane mode.  ",
            platform = "android",
            appVersion = "1.0.0"
        )
        assertIs<FeedbackValidationResult.Valid>(valid)
        assertEquals("Countdown froze briefly after toggling airplane mode.", valid.message)
        assertEquals("ANDROID", valid.platform)

        assertIs<FeedbackValidationResult.Invalid>(
            FeedbackValidator.validate(FeedbackType.FEEDBACK, FeedbackCategory.UI_UX, 6, "Valid message length here", "ANDROID", "1.0.0")
        )
        assertIs<FeedbackValidationResult.Invalid>(
            FeedbackValidator.validate(FeedbackType.FEEDBACK, FeedbackCategory.UI_UX, 3, "short", "ANDROID", "1.0.0")
        )
    }

    @Test
    fun telemetrySanitizerRedactsSecretsEmailsPhonesAndPreciseCoordinates() {
        val raw = "Auth failed for user riya@example.com phone +91 98765 43210 at 19.11365, 72.86971 " +
            "token=eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NSJ9.sig12345 pin=9876"
        val scrubbed = TelemetrySanitizer.scrub(raw)

        assertFalse(scrubbed.contains("riya@example.com"))
        assertFalse(scrubbed.contains("98765"))
        assertFalse(scrubbed.contains("19.11365"))
        assertFalse(scrubbed.contains("eyJhbGciOiJSUzI1NiJ9"))
        assertFalse(scrubbed.contains("9876"))
        assertTrue(scrubbed.contains("[REDACTED_EMAIL]"))
        assertTrue(scrubbed.contains("[REDACTED_COORDS]"))

        val event = TelemetrySanitizer.buildSafeEvent(
            category = HealthEventCategory.SOS_LIFECYCLE,
            code = "sos_queued",
            rawSummary = raw,
            sosStage = SosLifecycleStage.SOS_EVENT_RECORDED,
            platform = "android",
            appVersion = "1.0.0",
            timestampEpochMs = 1_765_000_000_000L
        )
        assertEquals(6, SosLifecycleStage.entries.size)
        assertEquals(2, event.sosStage?.stepOrder)
        assertEquals("SOS_QUEUED", event.code)
    }
}
