package com.example

import java.io.File
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Phase 15–17 Regression Suite:
 * 1. Cross-platform brand asset byte-for-byte parity (Android drawables <-> iOS Assets.xcassets <-> Download Portal).
 * 2. iOS AuthViews & SplashView structural parity with Screenshot 1 (AI Studio master reference).
 * 3. Legacy unused drawable removal & zero dangling references in Android source.
 * 4. Phase 16 static download portal & release manifest integrity (zero fabricated or debug URLs).
 */
class Phase15To17ParityAndReleaseTest {

    private fun repoRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".").canonicalFile
        return if (File(cwd, "settings.gradle.kts").exists()) cwd else cwd.parentFile
    }

    @Test
    fun brandAssetsMatchByteForByteAcrossAndroidIosAndPortal() {
        val root = repoRoot()
        val androidShield = File(root, "app/src/main/res/drawable/img_safeher_shield_heart.png")
        val androidHero = File(root, "app/src/main/res/drawable/img_safeher_login_hero.png")
        val androidIcon = File(root, "app/src/main/res/drawable/ic_safeher_logo_shield.png")

        val iosShield = File(root, "ios/SafeHer/Resources/Assets.xcassets/SafeHerShieldHeart.imageset/SafeHerShieldHeart.png")
        val iosHero = File(root, "ios/SafeHer/Resources/Assets.xcassets/SafeHerLoginHero.imageset/SafeHerLoginHero.png")
        val iosIcon = File(root, "ios/SafeHer/Resources/Assets.xcassets/AppIcon.appiconset/AppIcon.png")

        val portalLogo = File(root, "docs/download/assets/safeher-logo.png")
        val portalHero = File(root, "docs/download/assets/safeher-hero.png")

        listOf(androidShield, androidHero, androidIcon, iosShield, iosHero, iosIcon, portalLogo, portalHero)
            .forEach { file ->
                assertTrue("Expected brand asset at ${file.path}", file.exists() && file.length() > 0L)
            }

        assertArrayEquals("iOS SafeHerShieldHeart must match Android drawable", androidShield.readBytes(), iosShield.readBytes())
        assertArrayEquals("iOS SafeHerLoginHero must match Android drawable", androidHero.readBytes(), iosHero.readBytes())
        assertArrayEquals("iOS AppIcon must match Android icon", androidIcon.readBytes(), iosIcon.readBytes())
        assertArrayEquals("Portal logo must match Android shield-heart", androidShield.readBytes(), portalLogo.readBytes())
        assertArrayEquals("Portal hero must match Android login hero", androidHero.readBytes(), portalHero.readBytes())
    }

    @Test
    fun iosAuthAndSplashViewsMatchMasterDesignStructure() {
        val root = repoRoot()
        val authSwift = File(root, "ios/SafeHer/Features/Authentication/AuthViews.swift").readText()
        val splashSwift = File(root, "ios/SafeHer/Features/Onboarding/OnboardingAndSplashViews.swift").readText()

        listOf(
            "SafeHerShieldHeart",
            "SafeHerLoginHero",
            "SOS 112",
            "Welcome back",
            "SignInWithAppleButton",
            "or continue with email",
            "Create Account",
            "eye.slash",
            "Forgot password?",
            "Terms & Conditions",
            "Privacy Policy"
        ).forEach { token ->
            assertTrue("AuthViews.swift must contain '$token'", authSwift.contains(token))
        }

        assertTrue(
            "SplashView must render SafeHerShieldHeart asset",
            splashSwift.contains("SafeHerShieldHeart")
        )
    }

    @Test
    fun legacyUnusedHeroDrawableRemovedAndUnreferenced() {
        val root = repoRoot()
        val legacyFile = File(root, "app/src/main/res/drawable/img_auth_hero_1796462955830.jpg")
        assertFalse("Legacy 430KB unused hero image must be removed", legacyFile.exists())

        val androidMainDir = File(root, "app/src/main")
        val offending = androidMainDir.walkTopDown()
            .filter { it.isFile && (it.extension == "kt" || it.extension == "xml") }
            .filter { it.readText().contains("img_auth_hero_1796462955830") }
            .toList()
        assertTrue("No references to deleted legacy drawable may remain: $offending", offending.isEmpty())
    }

    @Test
    fun downloadPortalAndReleaseManifestsArePresentAndSecure() {
        val root = repoRoot()
        val requiredFiles = listOf(
            "docs/download/index.html",
            "docs/download/device-detector.js",
            "docs/download/app.js",
            "docs/download/styles.css",
            "docs/setup/android-installation.md",
            "docs/setup/ios-installation.md",
            "docs/release/release-management.md",
            "releases/android/latest.json",
            "releases/android/release-notes.md",
            "releases/ios/latest.json",
            "releases/ios/release-notes.md",
            "scripts/testing/download-portal.test.js"
        )
        requiredFiles.forEach { rel ->
            val file = File(root, rel)
            assertTrue("Expected Phase 16 artifact: $rel", file.exists() && file.length() > 0L)
        }

        val androidManifest = File(root, "releases/android/latest.json").readText()
        val iosManifest = File(root, "releases/ios/latest.json").readText()
        val portalAppJs = File(root, "docs/download/app.js").readText()

        assertTrue(androidManifest.contains("\"buildType\": \"release\""))
        assertTrue(androidManifest.contains("\"signed\": true"))
        assertFalse("Android manifest must never serve a debug APK", androidManifest.contains("app-debug.apk"))
        assertFalse("iOS manifest must never serve a raw .ipa download", iosManifest.contains(".ipa"))
        assertFalse("Portal app.js must avoid innerHTML injection", portalAppJs.contains("innerHTML"))
    }
}
