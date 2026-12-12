package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.auth.EmailAuthResult
import com.example.core.AllowedMediaKind
import com.example.core.MediaUploadValidator
import com.example.core.StreamingMediaValidationResult
import com.example.data.cloud.SafeHerStorageRepository
import com.example.data.cloud.SavedRouteRecord
import com.example.data.cloud.UserSettingsRecord
import com.example.data.local.OfflineCommunityReportEntity
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.PendingSyncOperationEntity
import com.example.data.local.SafeHerDatabase
import com.example.data.repository.AuthRepository
import com.example.data.repository.BackendLoginOutcome
import com.example.data.repository.BackendRegistrationOutcome
import com.example.data.repository.EmailPasswordAuthBackend
import com.example.data.supabase.AuditLogRow
import com.example.data.supabase.DangerReportRow
import com.example.data.supabase.DeviceTokenRow
import com.example.data.supabase.EmergencyRecipientRow
import com.example.data.supabase.IncidentMediaRow
import com.example.data.supabase.IncidentReportRow
import com.example.data.supabase.JourneyLocationRow
import com.example.data.supabase.JourneyRow
import com.example.data.supabase.MediaMetadataRow
import com.example.data.supabase.NotificationRow
import com.example.data.supabase.SafeHerSupabaseClient
import com.example.data.supabase.SafePlaceRow
import com.example.data.supabase.SavedRouteRow
import com.example.data.supabase.UserConsentRow
import com.example.data.supabase.UserSettingsRow
import com.example.data.supabase.toDomain
import com.example.data.supabase.toSupabaseRow
import com.example.data.supabase.toVerifiedSafePlaceRecord
import com.example.workers.OfflineSyncCoordinator
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupabaseCompleteBackendVerificationTest {

    private lateinit var context: Context
    private lateinit var db: SafeHerDatabase
    private lateinit var tempCacheDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SafeHerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tempCacheDir = File(context.cacheDir, "media_validator_test_${System.nanoTime()}").apply { mkdirs() }
    }

    @After
    fun tearDown() {
        db.close()
        tempCacheDir.deleteRecursively()
    }

    private fun repoRoot(): File {
        val cwd = File(System.getProperty("user.dir") ?: ".").canonicalFile
        return if (File(cwd, "settings.gradle.kts").exists()) cwd else cwd.parentFile
    }

    @Test
    fun sqlSchemaDefinesAll17TablesAnd5PrivateStorageBucketsWithoutUnrestrictedPolicies() {
        val root = repoRoot()
        val m1 = File(root, "supabase/migrations/20261211000001_safeher_firebase_auth_schema_and_rls.sql").readText()
        val m2 = File(root, "supabase/migrations/20261211000002_complete_safeher_tables_and_storage.sql").readText()
        val rls = File(root, "supabase/policies/rls_policies.sql").readText()
        val seed = File(root, "supabase/seed/safe_places_seed.sql").readText()

        val combinedSchema = m1 + "\n" + m2

        val required17Tables = listOf(
            "user_profiles",
            "user_settings",
            "guardians",
            "emergency_events",
            "emergency_recipients",
            "incident_reports",
            "incident_media",
            "safe_places",
            "danger_reports",
            "journeys",
            "journey_locations",
            "saved_routes",
            "notifications",
            "device_tokens",
            "media_metadata",
            "user_consents",
            "audit_logs"
        )
        required17Tables.forEach { table ->
            assertTrue(
                "Schema must create public.$table",
                combinedSchema.contains("create table if not exists public.$table", ignoreCase = true)
            )
            assertTrue(
                "RLS must be enabled on public.$table",
                rls.contains("alter table if exists public.$table enable row level security", ignoreCase = true)
            )
        }

        // Default user_settings provisioning trigger on user_profiles insert
        assertTrue(m2.contains("ensure_default_user_settings"))
        assertTrue(m2.contains("trg_user_profiles_create_settings"))

        // Verify all 5 private Storage buckets and folder-1 Firebase UID policy
        val required5Buckets = listOf(
            "profile-photos",
            "incident-images",
            "incident-videos",
            "voice-recordings",
            "sos-evidence"
        )
        required5Buckets.forEach { bucket ->
            assertTrue("Migration 002 must provision bucket $bucket", m2.contains("'$bucket'"))
            assertTrue("Storage bucket list must contain $bucket", bucket in SafeHerStorageRepository.ALL_PRIVATE_BUCKETS)
        }
        assertTrue(m2.contains("(storage.foldername(name))[1] = public.firebase_uid()"))
        assertTrue(rls.contains("set public = false"))

        // Ensure zero USING (true) or auth.uid() in active SQL statements of migration 002 and rls_policies.sql
        val activeM2Sql = m2.lines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n")
        val activeRlsSql = rls.lines().filterNot { it.trimStart().startsWith("--") }.joinToString("\n")
        assertFalse("Migration 002 must never use USING (true)", activeM2Sql.contains(Regex("using\\s*\\(\\s*true\\s*\\)", RegexOption.IGNORE_CASE)))
        assertFalse("RLS policies file must never use USING (true)", activeRlsSql.contains(Regex("using\\s*\\(\\s*true\\s*\\)", RegexOption.IGNORE_CASE)))
        assertFalse("Migration 002 must never use auth.uid()", activeM2Sql.contains(Regex("auth\\.uid\\(\\)", RegexOption.IGNORE_CASE)))

        // Safe places seed exists
        assertTrue("Safe places seed must populate public.safe_places", seed.contains("insert into public.safe_places"))
    }

    @Test
    fun ownerStoragePathsEnforceCanonicalFormatAndRejectTraversal() {
        val path = SafeHerSupabaseClient.buildOwnerStoragePath(
            uid = "fb_uid_abc123",
            recordId = "INC-2026-01",
            uniqueFileName = "evidence_clip.mp4"
        )
        assertEquals("fb_uid_abc123/INC-2026-01/evidence_clip.mp4", path)

        val traversalRejected = runCatching {
            SafeHerSupabaseClient.buildOwnerStoragePath("../other_uid", "rec1", "photo.jpg")
        }.isFailure
        assertTrue("UID traversal must be rejected", traversalRejected)

        val fileTraversalRejected = runCatching {
            SafeHerSupabaseClient.buildOwnerStoragePath("fb_uid_abc123", "rec1", "../../secret.txt")
        }.isFailure
        assertTrue("Filename traversal must be rejected", fileTraversalRejected)
    }

    @Test
    fun streamingMediaValidatorDetectsMagicBytesAndBlocksSpoofedOrOversizedFiles() {
        // 1. JPEG
        val jpegBytes = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        val jpegRes = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(jpegBytes),
            AllowedMediaKind.PHOTO,
            tempCacheDir
        )
        assertTrue(jpegRes is StreamingMediaValidationResult.Accepted)
        val jpegAccepted = jpegRes as StreamingMediaValidationResult.Accepted
        assertEquals("image/jpeg", jpegAccepted.detectedMimeType)
        assertEquals("jpg", jpegAccepted.fileExtension)
        assertEquals(64, jpegAccepted.sha256Hex.length)

        // 2. WebP (RIFF....WEBP)
        val webpBytes = "RIFF\u0024\u0000\u0000\u0000WEBP".toByteArray(Charsets.US_ASCII)
        val webpRes = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(webpBytes),
            AllowedMediaKind.PHOTO,
            tempCacheDir
        )
        assertTrue(webpRes is StreamingMediaValidationResult.Accepted)
        assertEquals("image/webp", (webpRes as StreamingMediaValidationResult.Accepted).detectedMimeType)

        // 3. MP4 video (...ftypisom)
        val mp4Bytes = byteArrayOf(0, 0, 0, 0x18) + "ftypisom".toByteArray(Charsets.US_ASCII) + byteArrayOf(0, 0, 2, 0)
        val mp4Res = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(mp4Bytes),
            AllowedMediaKind.VIDEO,
            tempCacheDir
        )
        assertTrue(mp4Res is StreamingMediaValidationResult.Accepted)
        assertEquals("video/mp4", (mp4Res as StreamingMediaValidationResult.Accepted).detectedMimeType)

        // 4. AAC ADTS audio (FF F1 ...)
        val aacBytes = byteArrayOf(0xFF.toByte(), 0xF1.toByte(), 0x50, 0x80.toByte(), 0x02, 0x1F, 0xFC.toByte())
        val aacRes = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(aacBytes),
            AllowedMediaKind.AUDIO,
            tempCacheDir
        )
        assertTrue(aacRes is StreamingMediaValidationResult.Accepted)
        assertEquals("audio/aac", (aacRes as StreamingMediaValidationResult.Accepted).detectedMimeType)

        // 5. Reject HTML/XSS polyglot spoofed as photo
        val htmlSpoof = "<html><script>alert(1)</script></html>".toByteArray()
        val spoofRes = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(htmlSpoof),
            AllowedMediaKind.PHOTO,
            tempCacheDir
        )
        assertTrue("HTML/script spoof must be rejected", spoofRes is StreamingMediaValidationResult.Rejected)

        // 6. Reject ELF binary spoofed as video
        val elfSpoof = byteArrayOf(0x7F, 'E'.code.toByte(), 'L'.code.toByte(), 'F'.code.toByte(), 2, 1, 1, 0)
        val elfRes = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(elfSpoof),
            AllowedMediaKind.VIDEO,
            tempCacheDir
        )
        assertTrue("ELF executable must be rejected", elfRes is StreamingMediaValidationResult.Rejected)

        // 7. Reject oversized stream exceeding cap without buffering past limit
        val largeJpeg = jpegBytes + ByteArray(2048)
        val oversizedRes = MediaUploadValidator.spoolAndValidateStream(
            ByteArrayInputStream(largeJpeg),
            AllowedMediaKind.PHOTO,
            tempCacheDir,
            maxBytesOverride = 1024
        )
        assertTrue("Oversized stream must be rejected", oversizedRes is StreamingMediaValidationResult.Rejected)
    }

    @Test
    fun authRepositoryRegistrationTriggersProfileBootstrapWithFirebaseUid() = runTest {
        var createdUid = ""
        var createdEmail = ""
        val fakeBackend = object : EmailPasswordAuthBackend {
            override suspend fun createUserWithEmailAndPassword(
                fullName: String,
                email: String,
                password: String
            ) = BackendRegistrationOutcome(
                email = email,
                verificationEmailSent = true,
                userId = "firebase_uid_reg_99"
            )

            override suspend fun signInWithEmailAndPassword(email: String, password: String) =
                BackendLoginOutcome(email = email, emailVerified = true, userId = "firebase_uid_reg_99")

            override suspend fun sendPasswordResetEmail(email: String) {}
            override fun signOut() {}
        }

        val repo = AuthRepository(backend = fakeBackend)
        val result = repo.register(
            fullName = "Kavya Nair",
            email = "kavya@example.com",
            password = "StrongPassword#2026",
            confirmPassword = "StrongPassword#2026",
            onCreateProfile = { uid, _, email, _ ->
                createdUid = uid
                createdEmail = email
                Result.success(Unit)
            }
        )

        assertTrue(result is EmailAuthResult.RegisteredVerificationSent)
        assertEquals("firebase_uid_reg_99", createdUid)
        assertEquals("kavya@example.com", createdEmail)
    }

    @Test
    fun dtoRoundTripsWorkForAllNewRelationalTables() {
        val uid = "fb_uid_relational_01"

        val settings = UserSettingsRecord(
            userId = uid,
            language = "hi",
            notificationsEnabled = true,
            sosCountdownSeconds = 5,
            darkModeEnabled = true,
            homeLocation = "Navrangpura",
            workLocation = "SG Highway",
            favoriteRoutes = listOf("IIM Road", "Law Garden")
        ).toSupabaseRow().toDomain()
        assertEquals(uid, settings.userId)
        assertEquals("hi", settings.language)
        assertEquals(5, settings.sosCountdownSeconds)
        assertEquals(listOf("IIM Road", "Law Garden"), settings.favoriteRoutes)

        val recipient = EmergencyRecipientRow(
            id = "rec_1",
            emergencyEventId = "INC-1",
            ownerUid = uid,
            guardianId = "g_1",
            recipientUid = "fb_guard_2",
            recipientName = "Meera",
            deliveryStatus = "ACKNOWLEDGED"
        ).toDomain()
        assertEquals("INC-1", recipient.emergencyEventId)
        assertEquals("ACKNOWLEDGED", recipient.deliveryStatus)

        val incidentReport = IncidentReportRow(
            id = "inc_rep_1",
            userId = uid,
            reportType = "UNSAFE_AREA",
            category = "POOR_LIGHTING",
            severity = "HIGH",
            title = "Dark alley",
            latitude = 23.03,
            longitude = 72.55,
            visibility = "COMMUNITY"
        ).toDomain()
        assertEquals("inc_rep_1", incidentReport.id)
        assertEquals("COMMUNITY", incidentReport.visibility)

        val incidentMedia = IncidentMediaRow(
            id = "imed_1",
            userId = uid,
            incidentReportId = "inc_rep_1",
            mediaKind = "VIDEO",
            bucketId = SafeHerStorageRepository.BUCKET_INCIDENT_VIDEOS,
            storagePath = "$uid/inc_rep_1/clip.mp4",
            mimeType = "video/mp4",
            fileSizeBytes = 1024L
        ).toDomain()
        assertEquals(SafeHerStorageRepository.BUCKET_INCIDENT_VIDEOS, incidentMedia.bucketId)

        val mediaMeta = MediaMetadataRow(
            id = "med_1",
            userId = uid,
            bucketId = SafeHerStorageRepository.BUCKET_SOS_EVIDENCE,
            storagePath = "$uid/ev_1/audio.enc",
            sanitizedFilename = "audio.enc",
            mimeType = "application/octet-stream",
            fileExtension = "enc",
            fileSizeBytes = 2048L,
            mediaKind = "ENCRYPTED_EVIDENCE",
            encrypted = true
        ).toDomain()
        assertTrue(mediaMeta.encrypted)
        assertEquals(2048L, mediaMeta.fileSizeBytes)

        val safePlaceRow = SafePlaceRow(
            id = "sp_1",
            externalPlaceId = "osm_1",
            name = "Women Police Station",
            category = "POLICE",
            latitude = 23.0225,
            longitude = 72.5714,
            open24x7 = true,
            verified = true
        )
        assertEquals("Women Police Station", safePlaceRow.toDomain().name)
        assertEquals("osm_1", safePlaceRow.toVerifiedSafePlaceRecord().placeId)

        val danger = DangerReportRow(
            id = "dng_1",
            userId = uid,
            category = "HARASSMENT",
            severity = "CRITICAL",
            confirmationsCount = 3
        ).toDomain()
        assertEquals(3, danger.confirmationsCount)

        val journey = JourneyRow(
            id = "jrn_1",
            userId = uid,
            originLabel = "Campus",
            destinationLabel = "Hostel",
            etaMinutes = 18
        ).toDomain()
        assertEquals("Hostel", journey.destinationLabel)

        val jLoc = JourneyLocationRow(
            id = "jloc_1",
            journeyId = "jrn_1",
            userId = uid,
            latitude = 23.04,
            longitude = 72.56,
            source = "JOURNEY"
        ).toDomain()
        assertEquals("jrn_1", jLoc.journeyId)

        val route = SavedRouteRecord(
            id = "rte_1",
            userId = uid,
            name = "College Route",
            originLabel = "Home",
            destinationLabel = "College",
            safetyScore = 91
        ).toSupabaseRow(uid).toDomain()
        assertEquals(91, route.safetyScore)

        val notif = NotificationRow(
            id = "ntf_1",
            userId = uid,
            title = "SOS Alert",
            body = "Synced",
            category = "SOS"
        ).toDomain()
        assertEquals("SOS Alert", notif.title)

        val token = DeviceTokenRow(
            id = "${uid}_dev1",
            userId = uid,
            deviceId = "dev1",
            fcmToken = "fcm_token_sample_value_1234567890",
            platform = "ANDROID"
        ).toDomain()
        assertEquals("ANDROID", token.platform)

        val consent = UserConsentRow(
            id = "${uid}_AUTO_AUDIO_RECORDING",
            userId = uid,
            consentType = "AUTO_AUDIO_RECORDING",
            granted = true
        ).toDomain()
        assertTrue(consent.granted)

        val audit = AuditLogRow(
            id = "aud_1",
            userId = uid,
            action = "PROFILE_CREATED",
            resourceType = "user_profiles",
            resourceId = uid,
            metadata = buildJsonObject { put("platform", "ANDROID") }
        ).toDomain()
        assertEquals("PROFILE_CREATED", audit.action)
    }

    @Test
    fun offlineSyncCoordinatorIsolatesOwnersAndRoomPendingOpsQueueWorks() = runTest {
        // Cross-user isolation checks
        assertTrue(OfflineSyncCoordinator.belongsToActiveUser("user_A", "user_A"))
        assertTrue(OfflineSyncCoordinator.belongsToActiveUser("", "user_A"))
        assertFalse("User A's offline record must NOT sync into User B's session", OfflineSyncCoordinator.belongsToActiveUser("user_A", "user_B"))
        assertFalse("Blank active UID must never sync", OfflineSyncCoordinator.belongsToActiveUser("user_A", ""))

        val dao = db.safeHerDao()
        dao.upsertSosPacket(
            OfflineSosPacketEntity(
                packetId = "PKT-A",
                senderLabel = "User A",
                triggerType = "BUTTON",
                silentMode = false,
                latitude = 23.0,
                longitude = 72.5,
                locationLabel = "Test",
                batteryPercent = 80,
                transport = "STORE_AND_FORWARD",
                hopCount = 0,
                maxHops = 5,
                deliveryStatus = "QUEUED_OFFLINE",
                relayedPeers = "",
                syncedToCloud = false,
                ownerUid = "user_A"
            )
        )
        dao.upsertOfflineCommunityReport(
            OfflineCommunityReportEntity(
                reportId = "REP-A",
                anonymous = false,
                reporterLabel = "User A",
                category = "UNSAFE_LOCATION",
                severity = "HIGH",
                locationLabel = "Lane 2",
                latitude = 23.0,
                longitude = 72.5,
                mapX = 0.5,
                mapY = 0.5,
                description = "No street light",
                hasEvidencePhoto = false,
                ownerUid = "user_A"
            )
        )

        val activeBPackets = dao.getUnsyncedSosPackets().filter {
            OfflineSyncCoordinator.belongsToActiveUser(it.ownerUid, "user_B")
        }
        assertTrue(activeBPackets.isEmpty())

        // PendingSyncOperationEntity lifecycle
        dao.upsertPendingSyncOperation(
            PendingSyncOperationEntity(
                id = "op_user_a_settings",
                ownerUid = "user_A",
                operationType = OfflineSyncCoordinator.OP_USER_SETTINGS,
                targetRecordId = "user_A",
                payloadJson = """{"user_id":"user_A"}"""
            )
        )
        assertEquals(1, dao.getPendingSyncOperationsForUser("user_A").size)
        assertEquals(0, dao.getPendingSyncOperationsForUser("user_B").size)

        dao.markPendingSyncOperationError("op_user_a_settings", "Transient timeout")
        val updated = dao.getPendingSyncOperationsForUser("user_A").first()
        assertEquals(1, updated.retryCount)
        assertEquals("Transient timeout", updated.lastError)

        dao.deletePendingSyncOperation("op_user_a_settings")
        assertTrue(dao.getPendingSyncOperationsForUser("user_A").isEmpty())
    }

    @Test
    fun roomMigration6To7AddsOwnerUidColumnsAndPendingSyncOperationsTable() {
        val helperFactory = FrameworkSQLiteOpenHelperFactory()
        val dbName = "migration_6_7_test_${System.nanoTime()}.db"
        val callback = object : SupportSQLiteOpenHelper.Callback(6) {
            override fun onCreate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS offline_sos_packets (packetId TEXT NOT NULL PRIMARY KEY, senderLabel TEXT NOT NULL, triggerType TEXT NOT NULL, silentMode INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, locationLabel TEXT NOT NULL, batteryPercent INTEGER NOT NULL, transport TEXT NOT NULL, hopCount INTEGER NOT NULL, maxHops INTEGER NOT NULL, deliveryStatus TEXT NOT NULL, relayedPeers TEXT NOT NULL, syncedToCloud INTEGER NOT NULL, createdAtMs INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE IF NOT EXISTS local_evidence_items (evidenceId TEXT NOT NULL PRIMARY KEY, mediaType TEXT NOT NULL, title TEXT NOT NULL, filePath TEXT NOT NULL, fileName TEXT NOT NULL, checksumSha256 TEXT NOT NULL, encrypted INTEGER NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, locationLabel TEXT NOT NULL, durationSec INTEGER NOT NULL, incidentId TEXT, syncedToCloud INTEGER NOT NULL, createdAtMs INTEGER NOT NULL, storageUrl TEXT NOT NULL DEFAULT '', fileSizeBytes INTEGER NOT NULL DEFAULT 0, encryptionMode TEXT NOT NULL DEFAULT 'DEVICE_KEYSTORE_AES256_GCM', pointCount INTEGER NOT NULL DEFAULT 0)")
                db.execSQL("CREATE TABLE IF NOT EXISTS offline_community_reports (reportId TEXT NOT NULL PRIMARY KEY, anonymous INTEGER NOT NULL, reporterLabel TEXT NOT NULL, category TEXT NOT NULL, severity TEXT NOT NULL, locationLabel TEXT NOT NULL, latitude REAL NOT NULL, longitude REAL NOT NULL, mapX REAL NOT NULL, mapY REAL NOT NULL, description TEXT NOT NULL, hasEvidencePhoto INTEGER NOT NULL, localMediaUri TEXT NOT NULL DEFAULT '', mediaIsVideo INTEGER NOT NULL DEFAULT 0, retryCount INTEGER NOT NULL DEFAULT 0, lastAttemptAtMs INTEGER NOT NULL DEFAULT 0, syncedToCloud INTEGER NOT NULL, syncError TEXT, createdAtMs INTEGER NOT NULL)")
            }

            override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) {}
        }
        val helper = helperFactory.create(
            SupportSQLiteOpenHelper.Configuration.builder(context)
                .name(dbName)
                .callback(callback)
                .build()
        )
        try {
            val writable = helper.writableDatabase
            SafeHerDatabase.MIGRATION_6_7.migrate(writable)
            writable.query("SELECT ownerUid FROM offline_sos_packets LIMIT 1").use { assertNotNull(it) }
            writable.query("SELECT ownerUid FROM local_evidence_items LIMIT 1").use { assertNotNull(it) }
            writable.query("SELECT ownerUid FROM offline_community_reports LIMIT 1").use { assertNotNull(it) }
            writable.query("SELECT id, ownerUid, operationType, targetRecordId, payloadJson FROM pending_sync_operations LIMIT 1").use { assertNotNull(it) }
        } finally {
            helper.close()
            context.deleteDatabase(dbName)
        }
    }

    @Test
    fun realtimePublicationMigrationEnablesReplicaIdentityAndRealtimeTables() {
        val root = repoRoot()
        val m3 = File(root, "supabase/migrations/20261211000003_realtime_publication_and_health.sql").readText()
        assertTrue(m3.contains("supabase_realtime"))
        assertTrue(m3.contains("replica identity full", ignoreCase = true))
        assertTrue(m3.contains("alter publication supabase_realtime add table public.%I", ignoreCase = true))
        listOf(
            "sos_incidents",
            "emergency_events",
            "emergency_recipients",
            "notifications",
            "journeys",
            "journey_locations",
            "danger_reports",
            "live_location_shares"
        ).forEach { table ->
            assertTrue("Migration 003 must publish '$table' to supabase_realtime", m3.contains("'$table'"))
        }
    }

    @Test
    fun repositoryVerifyConnectionFailsGracefullyWithoutCrashing() = runTest {
        val repo = com.example.data.cloud.SafeHerCloudRepository(context)
        val offlineResult = repo.verifyConnection(isDeviceOnline = false)
        assertFalse("verifyConnection must never report reachable when offline or unconfigured", offlineResult.databaseReachable)
        assertTrue("Status message must be user-friendly", offlineResult.statusMessage.isNotBlank())
    }

    @Test
    fun observePendingSyncOperationsCountReflectsActiveUserQueueLifecycle() = runTest {
        val dao = db.safeHerDao()
        assertEquals(0, dao.observePendingSyncOperationsCount("user_rt_1").first())

        dao.upsertPendingSyncOperation(
            PendingSyncOperationEntity(
                id = "op_rt_1",
                ownerUid = "user_rt_1",
                operationType = OfflineSyncCoordinator.OP_USER_SETTINGS,
                targetRecordId = "user_rt_1",
                payloadJson = """{"user_id":"user_rt_1"}"""
            )
        )
        assertEquals(1, dao.observePendingSyncOperationsCount("user_rt_1").first())
        assertEquals(0, dao.observePendingSyncOperationsCount("user_rt_2").first())

        dao.deletePendingSyncOperation("op_rt_1")
        assertEquals(0, dao.observePendingSyncOperationsCount("user_rt_1").first())
    }
}

