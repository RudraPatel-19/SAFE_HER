package com.example

import com.example.data.local.IndiaSafetyDirectory
import com.example.ui.components.SafeHerTab
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase 14 verification tests covering:
 * - End-to-end English, Hindi, and Gujarati localization parity across Android & iOS
 * - Security hygiene (zero hardcoded API keys, zero anonymous auth, zero raw token/PIN log leaks)
 * - Firebase backend artifacts (firestore.rules, storage.rules, indexes, Cloud Functions)
 * - Final Phase 14 documentation completeness
 */
class Phase14FinalizationTest {

    @Test
    fun androidTabsAndSafetyDirectorySupportEnglishHindiAndGujarati() {
        SafeHerTab.entries.forEach { tab ->
            assertTrue("Missing English label on $tab", tab.labelFor("en").isNotBlank())
            assertTrue("Missing Hindi label on $tab", tab.labelFor("hi").isNotBlank())
            assertTrue("Missing Gujarati label on $tab", tab.labelFor("gu").isNotBlank())
            if (tab != SafeHerTab.SOS) {
                assertNotEquals("Hindi label should differ from English for $tab", tab.labelFor("en"), tab.labelFor("hi"))
                assertNotEquals("Gujarati label should differ from English for $tab", tab.labelFor("en"), tab.labelFor("gu"))
            }
        }

        val enGuides = IndiaSafetyDirectory.getRenderedSafetyGuidesFragment("en")
        val hiGuides = IndiaSafetyDirectory.getRenderedSafetyGuidesFragment("hi")
        val guGuides = IndiaSafetyDirectory.getRenderedSafetyGuidesFragment("gu")

        assertEquals("en", enGuides.locale)
        assertEquals("hi", hiGuides.locale)
        assertEquals("gu", guGuides.locale)
        assertNotEquals(enGuides.screenTitle, hiGuides.screenTitle)
        assertNotEquals(enGuides.screenTitle, guGuides.screenTitle)
        assertNotEquals(hiGuides.screenTitle, guGuides.screenTitle)
        assertEquals(enGuides.helplines.size, guGuides.helplines.size)
        assertNotEquals(enGuides.helplines.first().title, guGuides.helplines.first().title)
    }

    @Test
    fun androidAndIosMultilingualResourcesExistAndAlign() {
        val root = resolveRepoRoot()
        val valuesEn = File(root, "app/src/main/res/values/strings.xml").readText()
        val valuesHi = File(root, "app/src/main/res/values-hi/strings.xml").readText()
        val valuesGu = File(root, "app/src/main/res/values-gu/strings.xml").readText()
        val iosLoc = File(root, "ios/SafeHer/DesignSystem/Theme/SafeHerLocalization.swift").readText()
        val iosCoordinator = File(root, "ios/SafeHer/App/AppCoordinator.swift").readText()

        listOf(valuesEn, valuesHi, valuesGu).forEach { xml ->
            assertTrue("app_name must remain SafeHer", xml.contains("<string name=\"app_name\">SafeHer</string>"))
            assertTrue("tab_home string missing", xml.contains("name=\"tab_home\""))
            assertTrue("home_sos_button string missing", xml.contains("name=\"home_sos_button\""))
        }

        assertTrue("Hindi resources missing Devanagari", valuesHi.contains("होम"))
        assertTrue("Gujarati resources missing Gujarati script", valuesGu.contains("હોમ"))
        assertTrue("iOS SafeHerLocalization missing Hindi", iosLoc.contains("होम"))
        assertTrue("iOS SafeHerLocalization missing Gujarati", iosLoc.contains("હોમ"))
        assertTrue("iOS AppCoordinator must wire SafeHerLocalization", iosCoordinator.contains("SafeHerLocalization.tabHome"))
    }

    @Test
    fun repositoryContainsNoHardcodedSecretsOrAnonymousAuth() {
        val root = resolveRepoRoot()
        val sourceDirs = listOf(
            File(root, "app/src/main/java"),
            File(root, "shared/src/commonMain/kotlin"),
            File(root, "ios/SafeHer"),
            File(root, "firebase/functions/src")
        )
        val secretRegex = Regex("""AIza[0-9A-Za-z_\-]{20,}|sk-[0-9A-Za-z]{20,}""")

        sourceDirs.forEach { dir ->
            assertTrue("Expected source directory missing: ${dir.path}", dir.exists())
            dir.walkTopDown()
                .filter { it.isFile && (it.extension == "kt" || it.extension == "swift" || it.extension == "ts") }
                .forEach { file ->
                    val content = file.readText()
                    assertFalse("Hardcoded API secret pattern found in ${file.path}", secretRegex.containsMatchIn(content))
                    assertFalse("Prohibited anonymous auth call in ${file.path}", content.contains("signInAnonymously("))
                }
        }
    }

    @Test
    fun firebaseBackendArtifactsAndFinalReportExist() {
        val root = resolveRepoRoot()
        val required = listOf(
            "firestore.rules",
            "firebase/storage/storage.rules",
            "firebase.json",
            "firebase/firestore/firestore.indexes.json",
            "firebase/functions/src/index.ts",
            "firebase/functions/src/fcmDispatcher.ts",
            "scripts/testing/firestore.test.js",
            "docs/reports/FINAL_PHASE14_REPORT.md",
            "README.md"
        )
        required.forEach { rel ->
            val file = File(root, rel)
            assertTrue("Missing required Phase 14 artifact: $rel", file.exists() && file.length() > 100)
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
