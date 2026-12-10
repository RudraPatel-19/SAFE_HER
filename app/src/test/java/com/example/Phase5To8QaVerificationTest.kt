package com.example

import android.content.Context
import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.CachedCommunityReportEntity
import com.example.data.local.CachedGuardianEntity
import com.example.data.local.OfflineCommunityReportEntity
import com.example.data.local.OfflineSosPacketEntity
import com.example.data.local.SafeHerDatabase
import com.example.features.bluetooth.relay.BleRelayEngine
import com.example.features.bluetooth.relay.RelayIngestDecision
import com.example.features.bluetooth.security.BleEmergencyFrame
import com.example.features.bluetooth.security.BleEmergencyPacketCodec
import com.example.features.sos.pin.DualPinConfigValidation
import com.example.features.sos.pin.DualPinManager
import com.example.features.sos.pin.DualPinVerifyResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class Phase5To8QaVerificationTest {

    private lateinit var context: Context
    private lateinit var db: SafeHerDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, SafeHerDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun tearDown() {
        db.close()
    }

    // --- 1. Four-Digit SOS & Duress PIN Security ---

    @Test
    fun dualPinManager_enforcesWeakPinRejectionDistinctPairAndLockout() {
        val manager = DualPinManager()

        assertTrue(manager.validateSinglePin("1234") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validateSinglePin("0000") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validateSinglePin("12a4") is DualPinConfigValidation.Invalid)
        assertTrue(manager.validateSinglePin("4829") is DualPinConfigValidation.Valid)

        assertTrue(
            manager.validatePinPair("4829", "4829", "4829") is DualPinConfigValidation.Invalid
        )
        assertTrue(
            manager.validatePinPair("4829", "7391", "7390") is DualPinConfigValidation.Invalid
        )
        assertTrue(
            manager.validatePinPair("4829", "7391", "7391") is DualPinConfigValidation.Valid
        )

        val normalHash = manager.hashPin("4829")
        val duressHash = manager.hashPin("7391")
        assertFalse(normalHash.contains("4829"))
        assertFalse(duressHash.contains("7391"))

        assertEquals(
            DualPinVerifyResult.NormalPinMatched,
            manager.evaluatePin("4829", normalHash, duressHash, accountKey = "qa_pin_1")
        )
        assertEquals(
            DualPinVerifyResult.DuressPinMatched,
            manager.evaluatePin("7391", normalHash, duressHash, accountKey = "qa_pin_1")
        )

        // 5 consecutive wrong PINs trigger lockout without crashing
        var lockedOut = false
        for (attempt in 1..6) {
            val res = manager.evaluatePin("5051", normalHash, duressHash, accountKey = "qa_pin_lock")
            if (res is DualPinVerifyResult.LockedOut) {
                lockedOut = true
                assertTrue(res.retryAfterSeconds > 0)
                break
            }
        }
        assertTrue("Expected lockout after repeated wrong PIN entries", lockedOut)

        // Resetting throttle restores verification cleanly
        manager.resetThrottle("qa_pin_lock")
        assertEquals(
            DualPinVerifyResult.NormalPinMatched,
            manager.evaluatePin("4829", normalHash, duressHash, accountKey = "qa_pin_lock")
        )
    }

    // --- 2. BLE 0xFE9A Wire Protocol, Replay Protection & AES-256-GCM ---

    @Test
    fun blePacketCodecAndRelayEngine_validateSignatureExpiryReplayMaxHopsAndEncryption() {
        val nowSec = 1_760_000_000L
        val token = BleEmergencyPacketCodec.deriveIncidentToken("SOS-QA-2026-001")
        assertEquals(12, token.length)

        val frame = BleEmergencyFrame(
            incidentToken = token,
            isDuress = true,
            hopCount = 1,
            createdAtEpochSec = nowSec - 30L,
            ttlMinutes = 60
        )
        val encoded = BleEmergencyPacketCodec.encodeFrame(frame)
        assertEquals(BleEmergencyPacketCodec.FRAME_BYTES, encoded.size)

        val decoded = BleEmergencyPacketCodec.decodeAndVerifyFrame(encoded, nowEpochSec = nowSec)
        assertNotNull(decoded)
        assertEquals(token, decoded!!.incidentToken)
        assertTrue(decoded.isDuress)
        assertEquals(1, decoded.hopCount)
        assertEquals(60, decoded.ttlMinutes)

        // Tampered HMAC tag must be rejected
        val tampered = encoded.copyOf()
        tampered[17] = (tampered[17].toInt() xor 0xFF).toByte()
        assertNull(BleEmergencyPacketCodec.decodeAndVerifyFrame(tampered, nowEpochSec = nowSec))

        // Expired frame must be rejected
        assertNull(
            BleEmergencyPacketCodec.decodeAndVerifyFrame(
                encoded,
                nowEpochSec = nowSec + 4000L
            )
        )

        // Future timestamp beyond 10-min skew must be rejected
        val futureFrame = frame.copy(createdAtEpochSec = nowSec + 1200L)
        val futureEncoded = BleEmergencyPacketCodec.encodeFrame(futureFrame)
        assertNull(BleEmergencyPacketCodec.decodeAndVerifyFrame(futureEncoded, nowEpochSec = nowSec))

        // Relay engine duplicate suppression & multi-hop forwarding cap
        val engine = BleRelayEngine(clockEpochSec = { nowSec })
        val firstIngest = engine.ingestRawServiceData(encoded, rssiDbm = -64, sourceDeviceHash = "NODE-A1")
        assertTrue(firstIngest is RelayIngestDecision.AcceptedNew)

        val duplicateIngest = engine.ingestRawServiceData(encoded, rssiDbm = -62, sourceDeviceHash = "NODE-A1")
        assertEquals(RelayIngestDecision.RejectedDuplicate, duplicateIngest)

        val forwarded = engine.prepareForwardFrame(token)
        assertNotNull(forwarded)
        assertEquals(2, forwarded!!.first.hopCount)

        // At max hops (5), prepareForwardFrame returns null
        val maxHopToken = BleEmergencyPacketCodec.deriveIncidentToken("SOS-MAX-HOP")
        val maxHopBytes = BleEmergencyPacketCodec.encodeFrame(
            BleEmergencyFrame(
                incidentToken = maxHopToken,
                isDuress = false,
                hopCount = BleEmergencyPacketCodec.MAX_HOPS,
                createdAtEpochSec = nowSec - 10L,
                ttlMinutes = 30
            )
        )
        assertTrue(engine.ingestRawServiceData(maxHopBytes, -70, "NODE-B2") is RelayIngestDecision.AcceptedNew)
        assertNull(engine.prepareForwardFrame(maxHopToken))

        // AES-256-GCM store-and-forward payload round-trip + tamper rejection
        val plaintext = """{"token":"$token","lat":19.1136,"lng":72.8697}""".toByteArray()
        val encrypted = BleEmergencyPacketCodec.encryptRelayPayload(plaintext)
        assertArrayEquals(plaintext, BleEmergencyPacketCodec.decryptRelayPayload(encrypted))

        val corruptedCipher = encrypted.copyOf()
        corruptedCipher[corruptedCipher.lastIndex] = (corruptedCipher.last().toInt() xor 0x01).toByte()
        assertNull(BleEmergencyPacketCodec.decryptRelayPayload(corruptedCipher))
    }

    // --- 3. Room v4 Offline Caching, Retry Tracking & Atomic Sign-Out Wipe ---

    @Test
    fun roomV4Dao_persistsQueuesCachesTracksRetriesAndWipesAtomicallyOnSignOut() = runBlocking {
        val dao = db.safeHerDao()

        dao.upsertSosPacket(
            OfflineSosPacketEntity(
                packetId = "SOS-OFFLINE-1",
                senderLabel = "Alice",
                triggerType = "BUTTON",
                silentMode = false,
                latitude = 19.1136,
                longitude = 72.8697,
                locationLabel = "Andheri East",
                batteryPercent = 72,
                transport = "STORE_AND_FORWARD",
                hopCount = 0,
                maxHops = 5,
                deliveryStatus = "QUEUED_OFFLINE",
                relayedPeers = "",
                syncedToCloud = false
            )
        )
        dao.upsertOfflineCommunityReport(
            OfflineCommunityReportEntity(
                reportId = "OFFREP-QA-1",
                anonymous = true,
                reporterLabel = "Anonymous",
                category = "POOR_LIGHTING",
                severity = "HIGH",
                locationLabel = "Underpass",
                latitude = 19.11,
                longitude = 72.86,
                mapX = 0.5,
                mapY = 0.5,
                description = "Streetlights out near north exit",
                hasEvidencePhoto = true,
                localMediaUri = "content://media/picker/0/photo_1",
                mediaIsVideo = false
            )
        )
        dao.markCommunityReportSyncError("OFFREP-QA-1", "Network timeout", attemptAtMs = 12345L)

        val unsyncedReports = dao.getUnsyncedCommunityReports()
        assertEquals(1, unsyncedReports.size)
        assertEquals(1, unsyncedReports.first().retryCount)
        assertEquals(12345L, unsyncedReports.first().lastAttemptAtMs)
        assertEquals("content://media/picker/0/photo_1", unsyncedReports.first().localMediaUri)

        dao.replaceCachedGuardians(
            listOf(
                CachedGuardianEntity(
                    guardianId = "g_1",
                    name = "Meera",
                    phone = "+919825011223",
                    email = "meera@example.com",
                    relation = "Mother",
                    priority = 1L,
                    verified = true,
                    liveShareEnabled = true,
                    inviteStatus = "VERIFIED"
                )
            )
        )
        dao.replaceCachedCommunityReports(
            listOf(
                CachedCommunityReportEntity(
                    reportId = "rep_cached_1",
                    authorUid = "uid_1",
                    anonymous = true,
                    reporterLabel = "Anonymous",
                    category = "POOR_LIGHTING",
                    severity = "MEDIUM",
                    locationLabel = "Station Road",
                    latitude = 19.12,
                    longitude = 72.85,
                    hasRealCoordinates = true,
                    mapX = 0.5,
                    mapY = 0.5,
                    description = "Dim lighting along footpath",
                    hasEvidencePhoto = false,
                    mediaUrl = "",
                    status = "OPEN",
                    createdAtMs = 1000L
                )
            )
        )

        assertEquals(1, dao.observeCachedGuardians().first().size)
        assertEquals(1, dao.observeCachedCommunityReports().first().size)
        assertEquals(1, dao.getUnsyncedSosPackets().size)

        // Sign-out / account deletion atomic wipe must clear all operational & cached user tables
        dao.clearAllTablesInTransaction()
        assertTrue(dao.getUnsyncedSosPackets().isEmpty())
        assertTrue(dao.getUnsyncedCommunityReports().isEmpty())
        assertTrue(dao.observeCachedGuardians().first().isEmpty())
        assertTrue(dao.observeCachedCommunityReports().first().isEmpty())
    }

    // --- 4. Non-Destructive Room Migration v3 -> v4 Verification ---

    @Test
    fun migration3To4_upgradesExistingV3SchemaWithoutDataLoss() {
        val dbName = "safeher_migration_test.db"
        context.deleteDatabase(dbName)

        val openHelperConfig = SupportSQLiteOpenHelper.Configuration.builder(context)
            .name(dbName)
            .callback(object : SupportSQLiteOpenHelper.Callback(3) {
                override fun onCreate(db: SupportSQLiteDatabase) {
                    db.execSQL(
                        """
                        CREATE TABLE IF NOT EXISTS `offline_community_reports` (
                            `reportId` TEXT NOT NULL,
                            `anonymous` INTEGER NOT NULL,
                            `reporterLabel` TEXT NOT NULL,
                            `category` TEXT NOT NULL,
                            `severity` TEXT NOT NULL,
                            `locationLabel` TEXT NOT NULL,
                            `latitude` REAL NOT NULL,
                            `longitude` REAL NOT NULL,
                            `mapX` REAL NOT NULL,
                            `mapY` REAL NOT NULL,
                            `description` TEXT NOT NULL,
                            `hasEvidencePhoto` INTEGER NOT NULL,
                            `syncedToCloud` INTEGER NOT NULL,
                            `syncError` TEXT,
                            `createdAtMs` INTEGER NOT NULL,
                            PRIMARY KEY(`reportId`)
                        )
                        """.trimIndent()
                    )
                    db.execSQL(
                        """
                        INSERT INTO `offline_community_reports`
                        VALUES ('OFFREP-V3-1', 1, 'Anonymous', 'POOR_LIGHTING', 'HIGH', 'Gate 2',
                                19.11, 72.86, 0.5, 0.5, 'Dark alleyway', 0, 0, NULL, 99999)
                        """.trimIndent()
                    )
                }

                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
            })
            .build()

        val helper = FrameworkSQLiteOpenHelperFactory().create(openHelperConfig)
        val sqliteDb = helper.writableDatabase
        try {
            SafeHerDatabase.MIGRATION_3_4.migrate(sqliteDb)

            sqliteDb.query("SELECT reportId, localMediaUri, mediaIsVideo, retryCount, lastAttemptAtMs FROM offline_community_reports").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals("OFFREP-V3-1", cursor.getString(0))
                assertEquals("", cursor.getString(1))
                assertEquals(0, cursor.getInt(2))
                assertEquals(0, cursor.getInt(3))
                assertEquals(0L, cursor.getLong(4))
            }

            // Verify new v4 tables exist and accept writes
            sqliteDb.execSQL(
                "INSERT INTO cached_guardians VALUES ('g1','Meera','+919825011223','m@e.com','Mother',1,1,1,'VERIFIED',1000)"
            )
            sqliteDb.query("SELECT COUNT(*) FROM cached_guardians").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(1, cursor.getInt(0))
            }
            sqliteDb.query("SELECT COUNT(*) FROM cached_community_reports").use { cursor ->
                assertTrue(cursor.moveToFirst())
                assertEquals(0, cursor.getInt(0))
            }
        } finally {
            sqliteDb.close()
            helper.close()
            context.deleteDatabase(dbName)
        }
    }
}
