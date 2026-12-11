package com.example

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Cross-platform Firebase Authentication + Supabase PostgreSQL architecture contract verification:
 * - Ensures Android and iOS authenticate against the exact same Firebase project.
 * - Ensures Cloud Firestore & Firebase Storage SDKs are NOT used on Android or iOS.
 * - Ensures Supabase SQL schema, RLS policies, and Firebase role-claim blocking function exist.
 * - Ensures no Supabase secret keys or hardcoded publishable keys are committed in source or templates.
 */
class FirebaseCrossPlatformContractTest {

    private fun repoRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".").canonicalFile
        return if (File(cwd, "settings.gradle.kts").exists()) cwd else cwd.parentFile
    }

    @Test
    fun androidAndIosAlignOnFirebaseAuthPlusSupabaseArchitecture() {
        val root = repoRoot()

        val androidGoogleServices = File(root, "app/google-services.json").readText()
        val androidProjectId = Regex(""""project_id"\s*:\s*"([^"]+)"""")
            .find(androidGoogleServices)?.groupValues?.get(1)
        assertEquals("gen-lang-client-0178664543", androidProjectId)

        val iosFirebaseConfig = File(root, "ios/SafeHer/Core/Firebase/SafeHerFirebaseConfig.swift").readText()
        assertTrue(
            "iOS SafeHerFirebaseConfig must target Firebase project $androidProjectId",
            iosFirebaseConfig.contains("\"$androidProjectId\"")
        )
        assertFalse(
            "iOS SafeHerFirebaseConfig must not import FirebaseFirestore",
            iosFirebaseConfig.contains("import FirebaseFirestore")
        )

        val iosProjectYml = File(root, "ios/project.yml").readText()
        assertTrue("iOS project.yml must declare Supabase SPM package", iosProjectYml.contains("supabase-swift"))
        assertFalse("iOS project.yml must not include FirebaseFirestore", iosProjectYml.contains("product: FirebaseFirestore"))
        assertFalse("iOS project.yml must not include FirebaseStorage", iosProjectYml.contains("product: FirebaseStorage"))

        val iosPlist = File(root, "ios/SafeHer/Resources/Info.plist").readText()
        assertTrue("iOS Info.plist must declare SafeHerSupabaseURL", iosPlist.contains("SafeHerSupabaseURL"))
        assertTrue("iOS Info.plist must declare SafeHerSupabasePublishableKey", iosPlist.contains("SafeHerSupabasePublishableKey"))
        assertFalse("iOS Info.plist must not declare SafeHerFirestoreDatabaseID", iosPlist.contains("SafeHerFirestoreDatabaseID"))

        val sqlMigration = File(
            root,
            "supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql"
        ).readText()
        assertTrue("SQL migration must define public.firebase_uid()", sqlMigration.contains("function public.firebase_uid()"))
        assertTrue("SQL migration must verify JWT sub claim", sqlMigration.contains("auth.jwt() ->> 'sub'"))
        assertTrue("SQL migration must enable RLS on user_profiles", sqlMigration.contains("alter table public.user_profiles enable row level security"))
        assertTrue("SQL migration must configure evidence-vault storage bucket", sqlMigration.contains("'evidence-vault'"))
        assertTrue("SQL migration must configure safeher-media storage bucket", sqlMigration.contains("'safeher-media'"))

        val roleClaimFn = File(root, "firebase/functions/supabase_role_claim.js").readText()
        assertTrue("Firebase blocking function must inject role: authenticated", roleClaimFn.contains("role: \"authenticated\""))
    }

    @Test
    fun noFirestoreOrSupabaseSecretsExistInClientSourcesOrTemplates() {
        val root = repoRoot()

        val envExample = File(root, ".env.example").readText()
        assertTrue(".env.example must declare SUPABASE_URL placeholder", envExample.contains("SUPABASE_URL="))
        assertTrue(".env.example must declare SUPABASE_PUBLISHABLE_KEY placeholder", envExample.contains("SUPABASE_PUBLISHABLE_KEY="))
        assertFalse(".env.example must never contain a live sb_secret_ key", envExample.contains("sb_secret_"))
        assertFalse(".env.example must never hardcode a live sb_publishable_ value", envExample.contains("sb_publishable_"))

        val androidMainDir = File(root, "app/src/main/java")
        androidMainDir.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                assertFalse("Firestore SDK import forbidden in ${file.name}", text.contains("com.google.firebase.firestore."))
                assertFalse("Firebase Storage SDK import forbidden in ${file.name}", text.contains("com.google.firebase.storage."))
                assertFalse("Supabase secret key forbidden in ${file.name}", text.contains("sb_secret_ln1dk"))
            }

        val iosSrcDir = File(root, "ios/SafeHer")
        iosSrcDir.walkTopDown()
            .filter { it.isFile && it.extension == "swift" }
            .forEach { file ->
                val text = file.readText()
                assertFalse("FirebaseFirestore import forbidden in ${file.name}", text.contains("import FirebaseFirestore"))
                assertFalse("FirebaseStorage import forbidden in ${file.name}", text.contains("import FirebaseStorage"))
                assertFalse("Supabase secret key forbidden in ${file.name}", text.contains("sb_secret_ln1dk"))
            }
    }

    @Test
    fun publicReadmeDoesNotLeakInternalFirebaseIds() {
        val root = repoRoot()
        val readme = File(root, "README.md").readText()
        assertFalse("README.md must not contain raw internal project IDs", readme.contains("gen-lang-client"))
        assertFalse("README.md must not contain raw internal database IDs", readme.contains("ai-studio-android-safeher-"))
        assertTrue("README.md must document Firebase configuration", readme.contains("Firebase Configuration"))
        assertTrue("README.md must document GitHub Secrets", readme.contains("Required GitHub Secrets"))
    }
}
