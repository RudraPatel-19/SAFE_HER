package com.example

import com.example.core.EvidenceEncryptionMode
import com.example.core.EvidenceLocationTrailCodec
import com.example.core.EvidenceVaultCrypto
import com.example.core.EvidenceVaultItem
import com.example.data.cloud.EvidenceMetadata
import com.example.data.local.LocalEvidenceEntity
import com.example.data.local.LocationBreadcrumbEntity
import com.google.firebase.Timestamp
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import javax.crypto.AEADBadTagException

class EvidenceVaultFeatureTest {

    @Test
    fun passphraseE2ee_roundTripUniqueSaltAndRejectsWrongPassphraseOrTampering() {
        val plaintext = "Emergency audio header + photo + GPS trail".toByteArray()
        val passphrase = "SafeHer-Recovery-2026!".toCharArray()

        val cipher1 = EvidenceVaultCrypto.encryptWithPassphrase(passphrase, plaintext)
        val cipher2 = EvidenceVaultCrypto.encryptWithPassphrase(passphrase, plaintext)

        assertTrue(EvidenceVaultCrypto.isPassphraseEncryptedPayload(cipher1))
        assertTrue(EvidenceVaultCrypto.isPassphraseEncryptedPayload(cipher2))
        assertFalse("Fresh random salt+IV must produce distinct ciphertexts", cipher1.contentEquals(cipher2))

        assertArrayEquals(plaintext, EvidenceVaultCrypto.decryptWithPassphrase(passphrase, cipher1))
        assertArrayEquals(plaintext, EvidenceVaultCrypto.decryptWithPassphrase(passphrase, cipher2))

        var wrongPassCaught = false
        try {
            EvidenceVaultCrypto.decryptWithPassphrase("Wrong-Passphrase-99".toCharArray(), cipher1)
        } catch (_: AEADBadTagException) {
            wrongPassCaught = true
        }
        assertTrue("Wrong recovery passphrase must fail GCM authentication", wrongPassCaught)

        val tampered = cipher1.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0x5A).toByte()
        var tamperCaught = false
        try {
            EvidenceVaultCrypto.decryptWithPassphrase(passphrase, tampered)
        } catch (_: AEADBadTagException) {
            tamperCaught = true
        }
        assertTrue("Tampered passphrase ciphertext must fail GCM authentication", tamperCaught)
    }

    @Test(expected = IllegalArgumentException::class)
    fun passphraseE2ee_rejectsShortPassphrase() {
        EvidenceVaultCrypto.encryptWithPassphrase("short".toCharArray(), "secret".toByteArray())
    }

    @Test
    fun locationTrailCodec_filtersInvalidCoordsEscapesJsonAndSurvivesEncryptedRoundTrip() {
        val breadcrumbs = listOf(
            LocationBreadcrumbEntity(
                latitude = 0.0,
                longitude = 0.0,
                accuracyMeters = 50f,
                locationLabel = "Invalid Null Island",
                source = "NONE",
                timestampMs = 1_700_000_000_000L
            ),
            LocationBreadcrumbEntity(
                latitude = 23.2201,
                longitude = 72.6410,
                accuracyMeters = 12.5f,
                locationLabel = "Sector 7 \"Main Road\" & Gate",
                source = "SOS_LIVE",
                timestampMs = 1_700_000_060_000L
            ),
            LocationBreadcrumbEntity(
                latitude = 23.2156,
                longitude = 72.6369,
                accuracyMeters = 8.0f,
                locationLabel = "<b>Sector 6</b> Bus Stop",
                source = "SOS_START",
                timestampMs = 1_700_000_010_000L
            )
        )

        val snapshot = EvidenceLocationTrailCodec.fromBreadcrumbs(
            breadcrumbs = breadcrumbs,
            incidentId = "INC-9001",
            capturedAtMs = 1_700_000_090_000L
        )
        assertEquals(2, snapshot.points.size)
        assertEquals("SOS_START", snapshot.points.first().source)
        assertEquals("SOS_LIVE", snapshot.points.last().source)
        assertFalse("HTML tags must be stripped from location labels", snapshot.points.first().locationLabel.contains("<b>"))

        val jsonBytes = EvidenceLocationTrailCodec.encodeToUtf8Bytes(snapshot)
        val pass = "Emergency-Vault-Key-77".toCharArray()
        val encrypted = EvidenceVaultCrypto.encryptWithPassphrase(pass, jsonBytes)
        val decrypted = EvidenceVaultCrypto.decryptWithPassphrase(pass, encrypted)
        val decoded = EvidenceLocationTrailCodec.decodeFromUtf8Bytes(decrypted)

        assertNotNull(decoded)
        assertEquals("INC-9001", decoded!!.incidentId)
        assertEquals(2, decoded.points.size)
        assertEquals(23.2156, decoded.points[0].latitude, 0.00001)
        assertEquals("Sector 7 \"Main Road\" & Gate", decoded.points[1].locationLabel)
        assertEquals(EvidenceVaultCrypto.sha256Hex(jsonBytes), EvidenceVaultCrypto.sha256Hex(decrypted))
    }

    @Test
    fun unifiedEvidenceMerge_combinesLocalAndCloudRecordsAndFlagsCloudOnlyRestore() {
        val localTemp = File.createTempFile("safeher_ev_test", ".enc").apply {
            writeBytes(ByteArray(64) { 1 })
            deleteOnExit()
        }
        val localItem = LocalEvidenceEntity(
            evidenceId = "EV-LOCAL1",
            mediaType = "AUDIO",
            title = "SOS Audio",
            filePath = localTemp.absolutePath,
            fileName = localTemp.name,
            checksumSha256 = "abcdef1234567890",
            encrypted = true,
            latitude = 23.2156,
            longitude = 72.6369,
            locationLabel = "Sector 7",
            durationSec = 24L,
            incidentId = "INC-101",
            syncedToCloud = false,
            createdAtMs = 2_000_000L,
            storageUrl = "",
            fileSizeBytes = 64L,
            encryptionMode = EvidenceEncryptionMode.DEVICE_KEYSTORE_AES256_GCM,
            pointCount = 0
        )

        val cloudMirror = EvidenceMetadata(
            id = "EV-LOCAL1",
            mediaType = "AUDIO",
            title = "SOS Audio",
            encrypted = true,
            checksum = "abcdef1234567890",
            latitude = 23.2156,
            longitude = 72.6369,
            locationLabel = "Sector 7",
            localFileName = localTemp.name,
            storageUrl = "https://firebasestorage.googleapis.com/v0/b/safeher/o/evidence_vault%2Fuid%2FEV-LOCAL1%2Fblob.enc",
            incidentId = "INC-101",
            durationSec = 24L,
            fileSizeBytes = 64L,
            encryptionMode = EvidenceEncryptionMode.DEVICE_KEYSTORE_AES256_GCM,
            createdAt = Timestamp(2000L, 0)
        )

        val cloudOnlyTrail = EvidenceMetadata(
            id = "EV-CLOUD2",
            mediaType = "LOCATION_HISTORY",
            title = "SOS Location Trail (8 pts)",
            encrypted = true,
            checksum = "0987654321fedcba",
            latitude = 23.2200,
            longitude = 72.6400,
            locationLabel = "Sector 9",
            localFileName = "vault_loc_2.enc",
            storageUrl = "https://firebasestorage.googleapis.com/v0/b/safeher/o/evidence_vault%2Fuid%2FEV-CLOUD2%2Fvault_loc_2.enc",
            incidentId = "INC-102",
            durationSec = 180L,
            fileSizeBytes = 1024L,
            encryptionMode = EvidenceEncryptionMode.PASSPHRASE_AES256_GCM,
            pointCount = 8L,
            createdAt = Timestamp(3000L, 0)
        )

        val merged = EvidenceVaultItem.mergeLocalAndCloud(
            localItems = listOf(localItem),
            cloudItems = listOf(cloudMirror, cloudOnlyTrail)
        )

        assertEquals(2, merged.size)
        // Newest first (3000s > 2000s)
        assertEquals("EV-CLOUD2", merged[0].evidenceId)
        assertTrue(merged[0].isCloudOnly)
        assertTrue(merged[0].canRestoreFromCloud)
        assertEquals(8, merged[0].pointCount)
        assertEquals(EvidenceEncryptionMode.PASSPHRASE_AES256_GCM, merged[0].encryptionMode)

        assertEquals("EV-LOCAL1", merged[1].evidenceId)
        assertTrue(merged[1].localFileExists)
        assertTrue(merged[1].hasCloudBlobBackup)
        assertFalse(merged[1].isCloudOnly)
    }
}
