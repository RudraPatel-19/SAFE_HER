package com.example

import com.example.ui.navigation.SafeHerNavState
import com.example.ui.navigation.SubOverlayScreen
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class Phase11To13ReleaseAndMaintenanceTest {

    @Test
    fun navigationGraphSupportsFeedbackAndSupportOverlayTransitionAndBack() {
        val initial = SafeHerNavState()
        val opened = initial.openOverlay(SubOverlayScreen.FEEDBACK_AND_SUPPORT)
        assertEquals(SubOverlayScreen.FEEDBACK_AND_SUPPORT, opened.currentOverlay)
        assertTrue(opened.canNavigateBack)

        val (afterBack, consumed) = opened.navigateBack()
        assertTrue(consumed)
        assertEquals(SubOverlayScreen.NONE, afterBack.currentOverlay)
    }

    @Test
    fun androidManifestAndStringsComplyWithPlayPolicyAndSecurityBaseline() {
        val root = resolveRepoRoot()
        val manifest = File(root, "app/src/main/AndroidManifest.xml").readText()
        assertFalse("Broad READ_EXTERNAL_STORAGE must not be requested", manifest.contains("READ_EXTERNAL_STORAGE"))
        assertFalse("Broad READ_MEDIA_IMAGES must not be requested", manifest.contains("READ_MEDIA_IMAGES"))
        assertFalse("Broad READ_MEDIA_VIDEO must not be requested", manifest.contains("READ_MEDIA_VIDEO"))
        assertTrue(manifest.contains("android:usesCleartextTraffic=\"false\""))
        assertTrue(manifest.contains("android:allowBackup=\"false\""))
        assertTrue(manifest.contains("android:foregroundServiceType=\"location|connectedDevice\""))

        val stringsXml = File(root, "app/src/main/res/values/strings.xml").readText()
        assertTrue(stringsXml.contains("<string name=\"app_name\">SafeHer</string>"))
    }

    @Test
    fun iosPrivacyManifestStorageRulesReleaseDocsAndMaintenanceSuiteAreCompleteAndValid() {
        val root = resolveRepoRoot()

        // 1. Validate PrivacyInfo.xcprivacy parses as valid XML and declares required keys
        val privacyFile = File(root, "ios/SafeHer/Resources/PrivacyInfo.xcprivacy")
        assertTrue("PrivacyInfo.xcprivacy must exist", privacyFile.exists())
        val dbf = DocumentBuilderFactory.newInstance()
        dbf.setFeature("http://apache.org/xml/features/nonvalidating/load-external-dtd", false)
        dbf.newDocumentBuilder().parse(privacyFile)
        val privacyContent = privacyFile.readText()
        assertTrue(privacyContent.contains("NSPrivacyTracking"))
        assertTrue(privacyContent.contains("CA92.1"))
        assertTrue(privacyContent.contains("C617.1"))

        // 2. Validate storage.rules default-deny and owner isolation
        val storageRules = File(root, "firebase/storage/storage.rules").readText()
        assertTrue(storageRules.contains("allow read, write: if false;"))
        assertTrue(storageRules.contains("match /evidence_vault/{uid}/{evidenceId}/{fileName}"))

        // 3. Validate all Phase 11-13 release, CI, issue template & maintenance docs exist
        val requiredFiles = listOf(
            "docs/release/APP_STORE_ASSETS.md",
            "docs/release/FINAL_RELEASE_AND_DEPLOYMENT_REPORT.md",
            "docs/maintenance/monitoring-guide.md",
            "docs/maintenance/incident-response.md",
            "docs/maintenance/bug-reporting.md",
            "docs/maintenance/release-management.md",
            "docs/maintenance/firebase-maintenance.md",
            "docs/maintenance/security-maintenance.md",
            "docs/maintenance/backup-recovery.md",
            "docs/maintenance/FINAL_MAINTENANCE_REPORT.md",
            ".github/workflows/ios-release.yml",
            ".github/ISSUE_TEMPLATE/sos_critical_incident.md",
            ".github/LABELS.md"
        )
        requiredFiles.forEach { rel ->
            val f = File(root, rel)
            assertTrue("Missing required Phase 11-13 file: $rel", f.exists() && f.length() > 100)
        }
    }

    private fun resolveRepoRoot(): File {
        var dir = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(4) {
            if (File(dir, "settings.gradle.kts").exists() && File(dir, "ios").exists()) {
                return dir
            }
            dir = dir.parentFile ?: return dir
        }
        return File(System.getProperty("user.dir") ?: ".").absoluteFile
    }
}
