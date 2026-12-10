package com.example

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.example.ui.theme.ActivePurpleBorder
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandEmergencyDark
import com.example.ui.theme.BrandEmergencySoft
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.LavenderBorderStrong
import com.example.ui.theme.LavenderCardBg
import com.example.ui.theme.LavenderHoverBg
import com.example.ui.theme.LightLavenderBg
import com.example.ui.theme.LightLavenderBorder
import com.example.ui.theme.LightPurple
import com.example.ui.theme.MainLavender
import com.example.ui.theme.MutedLavenderText
import com.example.ui.theme.PrimaryBorder
import com.example.ui.theme.PrimaryNavyText
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.PureWhite
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RoyalPurpleDark
import com.example.ui.theme.SafeHerDeepGradient
import com.example.ui.theme.SafeHerLavenderAmbientGradient
import com.example.ui.theme.SafeHerPrimaryGradient
import com.example.ui.theme.SafeHerSoftCardGradient
import com.example.ui.theme.SecondaryGrayText
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.VividPurple
import com.safeher.shared.design.SafeHerDesignTokens
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * Phase 9 automated verification suite:
 * 1. Verifies Android Color.kt binds 1:1 to shared SafeHerDesignTokens (Official Purple-Lavender-White palette).
 * 2. Programmatically parses ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift and verifies every
 *    single HEX constant in SafeHerTheme.Hex matches SafeHerDesignTokens.canonicalHexMap 1:1.
 * 3. Verifies every required Android and iOS screen file across Sections A–I exists and that
 *    MainActivity.kt wires LegalAndPrivacyScreen and LiveTrackingScreen journey history.
 */
class Phase9AuditAndNavigationTest {

    private fun resolveRepoRoot(): File {
        var current = File(System.getProperty("user.dir") ?: ".").canonicalFile
        repeat(4) {
            if (File(current, "ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift").exists()) {
                return current
            }
            current = current.parentFile ?: return current
        }
        return current
    }

    private fun Color.toRgbHex(): String {
        val rgb = toArgb() and 0xFFFFFF
        return "#" + rgb.toString(16).uppercase().padStart(6, '0')
    }

    @Test
    fun androidColorPaletteMatchesSharedDesignTokensBitForBit() {
        val androidPalette = mapOf(
            "primaryPurple" to PrimaryPurple,
            "lightPurple" to LightPurple,
            "deepPurple" to DeepPurple,
            "purpleAccent" to PurpleAccent,
            "vividPurple" to VividPurple,
            "royalPurpleDark" to RoyalPurpleDark,
            "mainLavender" to MainLavender,
            "lightLavender" to LightLavenderBg,
            "softLavender" to SoftLavender,
            "lavenderCard" to LavenderCardBg,
            "lavenderMist" to LavenderHoverBg,
            "pureWhite" to PureWhite,
            "primaryText" to PrimaryNavyText,
            "secondaryText" to SecondaryGrayText,
            "mutedText" to MutedLavenderText,
            "primaryBorder" to PrimaryBorder,
            "lightLavenderBorder" to LightLavenderBorder,
            "lavenderBorderStrong" to LavenderBorderStrong,
            "activePurpleBorder" to ActivePurpleBorder,
            "emergencySos" to BrandEmergency,
            "emergencySosDark" to BrandEmergencyDark,
            "emergencySosSoft" to BrandEmergencySoft
        )

        assertEquals(listOf(LightPurple, PrimaryPurple), SafeHerPrimaryGradient)
        assertEquals(listOf(PurpleAccent, DeepPurple), SafeHerDeepGradient)
        assertEquals(listOf(MainLavender, LightLavenderBg), SafeHerLavenderAmbientGradient)
        assertEquals(listOf(PureWhite, LavenderCardBg), SafeHerSoftCardGradient)
        assertEquals(SafeHerDesignTokens.canonicalHexMap.size, androidPalette.size)
        for ((token, color) in androidPalette) {
            val expectedHex = SafeHerDesignTokens.canonicalHexMap[token]
            assertEquals("Android color drift for '$token'", expectedHex, color.toRgbHex())
        }
    }

    @Test
    fun iosSafeHerThemeHexTokensAndJsonSpecMatchSharedTokensExactly() {
        val root = resolveRepoRoot()
        val iosThemeFile = File(root, "ios/SafeHer/DesignSystem/Theme/SafeHerTheme.swift")
        assertTrue("Expected iOS theme file at ${iosThemeFile.absolutePath}", iosThemeFile.exists())

        val source = iosThemeFile.readText()
        val hexRegex = Regex("""static let (\w+): UInt = 0x([0-9A-Fa-f]{6})""")
        val iosHexMap = hexRegex.findAll(source).associate { match ->
            match.groupValues[1] to ("#" + match.groupValues[2].uppercase())
        }

        val tokensJsonFile = File(root, "shared/design-system/tokens.json")
        assertTrue("Expected shared design token JSON manifest at ${tokensJsonFile.absolutePath}", tokensJsonFile.exists())
        val jsonText = tokensJsonFile.readText()

        for ((token, expectedHex) in SafeHerDesignTokens.canonicalHexMap) {
            assertEquals(
                "iOS SafeHerTheme.Hex.$token drifted from shared reference!",
                expectedHex,
                iosHexMap[token]
            )
            assertTrue(
                "tokens.json missing $token / $expectedHex",
                jsonText.contains("\"$token\"") && jsonText.contains(expectedHex, ignoreCase = true)
            )
        }
    }

    @Test
    fun allRequiredAndroidAndIosFeatureScreensExistAndAreWired() {
        val root = resolveRepoRoot()

        val requiredAndroidScreens = listOf(
            "app/src/main/java/com/example/ui/screens/SplashScreen.kt",
            "app/src/main/java/com/example/ui/screens/OnboardingScreen.kt",
            "app/src/main/java/com/example/ui/screens/AuthAndPinScreens.kt",
            "app/src/main/java/com/example/ui/screens/HomeDashboardScreen.kt",
            "app/src/main/java/com/example/ui/screens/SosCommandScreen.kt",
            "app/src/main/java/com/example/ui/screens/LiveTrackingScreen.kt",
            "app/src/main/java/com/example/ui/screens/SafeMapNavigatorScreen.kt",
            "app/src/main/java/com/example/ui/screens/SafePlacesScreen.kt",
            "app/src/main/java/com/example/ui/screens/TrustedGuardiansScreen.kt",
            "app/src/main/java/com/example/ui/screens/AlertsCommunityScreen.kt",
            "app/src/main/java/com/example/ui/screens/ProfileScreen.kt",
            "app/src/main/java/com/example/ui/screens/SafetyGuidesScreen.kt",
            "app/src/main/java/com/example/ui/screens/SafetyScoreScreen.kt",
            "app/src/main/java/com/example/ui/screens/OtpVerificationScreen.kt",
            "app/src/main/java/com/example/ui/screens/AiSafetyAssistantScreen.kt",
            "app/src/main/java/com/example/ui/screens/LegalAndPrivacyScreen.kt",
            "app/src/main/java/com/example/ui/screens/OfflineEmergencyScreen.kt",
            "app/src/main/java/com/example/ui/screens/OfflineMapsScreen.kt",
            "app/src/main/java/com/example/ui/screens/EvidenceVaultScreen.kt"
        )

        val requiredIosScreens = listOf(
            "ios/SafeHer/Features/Onboarding/OnboardingAndSplashViews.swift",
            "ios/SafeHer/Features/Authentication/AuthViews.swift",
            "ios/SafeHer/Features/Dashboard/DashboardView.swift",
            "ios/SafeHer/Features/SOS/SosView.swift",
            "ios/SafeHer/DesignSystem/Components/SafeHerComponents.swift",
            "ios/SafeHer/Features/SafeRoutes/SafeRoutesAndPlacesView.swift",
            "ios/SafeHer/Features/Tracking/LiveTrackingView.swift",
            "ios/SafeHer/Features/Contacts/EmergencyContactsView.swift",
            "ios/SafeHer/Features/CommunityReports/CommunityReportsView.swift",
            "ios/SafeHer/Features/Notifications/NotificationsView.swift",
            "ios/SafeHer/Features/Profile/ProfileAndSettingsView.swift",
            "ios/SafeHer/Features/Settings/SupportAndLegalViews.swift"
        )

        for (rel in requiredAndroidScreens + requiredIosScreens) {
            assertTrue("Missing required screen file: $rel", File(root, rel).exists())
        }

        val mainActivity = File(root, "app/src/main/java/com/example/MainActivity.kt").readText()
        assertTrue(mainActivity.contains("SubOverlayScreen.PRIVACY_POLICY"))
        assertTrue(mainActivity.contains("SubOverlayScreen.TERMS_AND_CONDITIONS"))
        assertTrue(mainActivity.contains("LegalAndPrivacyScreen("))
        assertTrue(mainActivity.contains("journeyHistory = journeys"))
        assertTrue(mainActivity.contains("onOpenEmergencyContacts = { pushOverlay(SubOverlayScreen.GUARDIANS) }"))
        assertTrue(
            "MainActivity must wire shell-level BackHandler backed by navState.canNavigateBack",
            mainActivity.contains("enabled = navState.canNavigateBack")
        )
        assertTrue(mainActivity.contains("SafeHerSplashScreen("))
        assertTrue(mainActivity.contains("SafeHerOnboardingScreen("))
        assertTrue(mainActivity.contains("SafeHerAuthScreen("))
        assertTrue(mainActivity.contains("EmailVerificationRequiredScreen("))
    }

    @Test
    fun navigationGraphHasNoOrphanedAndroidOverlaysOrIosViews() {
        val root = resolveRepoRoot()
        val mainActivity = File(root, "app/src/main/java/com/example/MainActivity.kt").readText()

        val overlays = com.example.ui.navigation.SubOverlayScreen.entries
            .filter { it != com.example.ui.navigation.SubOverlayScreen.NONE }

        assertTrue("Expected at least 13 Android overlay routes", overlays.size >= 13)
        for (overlay in overlays) {
            assertTrue(
                "Android SubOverlayScreen.$overlay has no when() renderer in MainActivity.kt",
                mainActivity.contains("SubOverlayScreen.$overlay ->")
            )
            val hasTrigger = mainActivity.contains("pushOverlay(SubOverlayScreen.$overlay)") ||
                (overlay == com.example.ui.navigation.SubOverlayScreen.INCIDENT_REPORTING &&
                    mainActivity.contains("pushAlertsOverlay("))
            assertTrue(
                "Android SubOverlayScreen.$overlay is ORPHANED (no live push trigger in MainActivity.kt)",
                hasTrigger
            )
        }

        // Verify every iOS feature View struct has at least one instantiation site
        val iosSourceDir = File(root, "ios/SafeHer")
        val allSwiftSources = iosSourceDir.walkTopDown()
            .filter { it.isFile && it.extension == "swift" }
            .joinToString("\n") { it.readText() }

        val iosFeatureDir = File(root, "ios/SafeHer/Features")
        val structRegex = Regex("""(?m)^struct (\w+View): View""")
        val featureViews = iosFeatureDir.walkTopDown()
            .filter { it.isFile && it.extension == "swift" }
            .flatMap { file -> structRegex.findAll(file.readText()).map { it.groupValues[1] } }
            .toList()

        assertTrue("Expected at least 15 iOS feature views", featureViews.size >= 15)
        for (viewName in featureViews) {
            val isInstantiated = allSwiftSources.contains("$viewName(") ||
                allSwiftSources.contains("$viewName {")
            assertTrue(
                "iOS view '$viewName' is ORPHANED (never instantiated in navigation graph)",
                isInstantiated
            )
        }
    }
}
