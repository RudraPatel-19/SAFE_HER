package com.example

import com.example.auth.EmailLoginValidation
import com.example.auth.EmailRegistrationValidation
import com.example.auth.validateEmailLoginInput
import com.example.auth.validateEmailRegistrationInput
import com.example.core.AuthBruteForceProtector
import com.example.core.EvidenceVaultCrypto
import com.example.core.LocationValidator
import com.example.core.MediaUploadValidator
import com.example.core.MediaValidationResult
import com.example.core.AllowedMediaKind
import com.example.core.OfflineSosMeshProtocol
import com.example.core.SafeHerDomainRules
import com.example.core.SecurityInputValidator
import com.example.core.ThrottleDecision
import com.example.core.ValidationResult
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.TrustedGuardian
import com.example.data.local.IndiaSafetyDirectory
import com.example.features.maps.RealMapEngine
import com.example.viewmodel.OptimisticGuardianUpdate
import com.example.viewmodel.OptimisticGuardiansOverlay
import com.example.viewmodel.OptimisticReportsOverlay
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File
import java.nio.file.Files
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator

/**
 * Comprehensive QA unit test suite covering all 8 SafeHer functional modules:
 * 1. Authentication & Input Validation
 * 2. Emergency SOS Packet Logic
 * 3. Location Coordinate Validation & Fallback
 * 4. Safe Journey & Route Scoring
 * 5. Trusted Contacts Rules & Optimistic State
 * 6. Community Reports & Firestore Rules Parity
 * 7. Evidence Vault AES-256-GCM Encryption & Path Confinement
 * 8. Offline Store-and-Forward Mesh Protocol
 */
class SafeHerQaSuiteTest {

    @Before
    fun resetAuditLog() {
        SecurityInputValidator.clearRejectionsForTest()
    }

    // =========================================================================
    // 1. AUTHENTICATION & INPUT VALIDATION
    // =========================================================================

    @Test
    fun auth_loginMobileValidation_acceptsValidIndianAndInternationalNumbers() {
        val india = SecurityInputValidator.validateLoginMobileNumber("+91", "9876543210")
        assertTrue(india is ValidationResult.Valid)
        assertEquals("+919876543210", (india as ValidationResult.Valid).sanitizedValue)

        val us = SecurityInputValidator.validateLoginMobileNumber("+1", "415 555 0199")
        assertTrue(us is ValidationResult.Valid)
        assertEquals("+14155550199", (us as ValidationResult.Valid).sanitizedValue)
    }

    @Test
    fun auth_loginMobileValidation_rejectsEmptyShortInvalidPrefixAndScriptPayloads() {
        assertTrue(SecurityInputValidator.validateLoginMobileNumber("+91", "") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateLoginMobileNumber("+91", "98765") is ValidationResult.Invalid)
        // Indian mobile numbers must start with 6-9
        assertTrue(SecurityInputValidator.validateLoginMobileNumber("+91", "1234567890") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateLoginMobileNumber("+91", "<script>9876543210</script>") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateLoginMobileNumber("invalid", "9876543210") is ValidationResult.Invalid)
    }

    @Test
    fun auth_otpValidation_acceptsSixDigitsAndRejectsMalformedCodes() {
        val valid = SecurityInputValidator.validateOtpCode("482910")
        assertTrue(valid is ValidationResult.Valid)
        assertEquals("482910", (valid as ValidationResult.Valid).sanitizedValue)

        assertTrue(SecurityInputValidator.validateOtpCode("") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateOtpCode("12345") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateOtpCode("1234567") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateOtpCode("12ab56") is ValidationResult.Invalid)
    }

    @Test
    fun auth_safetyPinStrengthAndBruteForceLockout_enforcedProperly() {
        assertTrue(SecurityInputValidator.validateSafetyPinStrength("123456") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateSafetyPinStrength("000000") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateSafetyPinStrength("121212") is ValidationResult.Invalid)
        assertTrue(SecurityInputValidator.validateSafetyPinStrength("492817") is ValidationResult.Valid)

        var now = 1_000_000L
        val protector = AuthBruteForceProtector(clockMs = { now })
        repeat(5) {
            now += 60_000L // advance past progressive delay to trigger account lockout threshold
            protector.recordFailure("+919876543210")
        }
        val locked = protector.checkAllowed("+919876543210")
        assertTrue("Expected account to lock after 5 consecutive failures", locked is ThrottleDecision.Blocked)

        protector.recordSuccess("+919876543210")
        assertTrue(protector.checkAllowed("+919876543210") is ThrottleDecision.Allowed)
    }

    @Test
    fun auth_emailLoginValidation_enforcesGenericErrorsWithoutLeakingField() {
        val valid = validateEmailLoginInput("Aanya.Verma@Example.com", "SafeHer#2026!Strong")
        assertTrue(valid is EmailLoginValidation.Valid)
        assertEquals("aanya.verma@example.com", (valid as EmailLoginValidation.Valid).normalizedEmail)

        val badEmail = validateEmailLoginInput("not-an-email", "SafeHer#2026!Strong")
        val emptyPass = validateEmailLoginInput("aanya@example.com", "")
        val scriptEmail = validateEmailLoginInput("<script>@evil.com", "SafeHer#2026!Strong")

        assertTrue(badEmail is EmailLoginValidation.Invalid)
        assertTrue(emptyPass is EmailLoginValidation.Invalid)
        assertTrue(scriptEmail is EmailLoginValidation.Invalid)
        assertEquals(com.example.core.FirebaseErrorMapper.MSG_INVALID_EMAIL, (badEmail as EmailLoginValidation.Invalid).publicMessage)
        assertEquals(com.example.core.FirebaseErrorMapper.MSG_EMPTY_PASSWORD, (emptyPass as EmailLoginValidation.Invalid).publicMessage)
        assertEquals(com.example.core.FirebaseErrorMapper.MSG_INVALID_EMAIL, (scriptEmail as EmailLoginValidation.Invalid).publicMessage)
    }

    @Test
    fun auth_emailRegistrationValidation_rejectsWeakPasswordsMismatchesAndHtml() {
        val ok = validateEmailRegistrationInput(
            rawFullName = "Aanya Verma",
            rawEmail = "aanya@example.com",
            rawPassword = "Shield#SafeHer2026!",
            rawConfirmPassword = "Shield#SafeHer2026!",
            countryCode = "+91",
            rawOptionalMobile = "9876543210"
        )
        assertTrue(ok is EmailRegistrationValidation.Valid)
        val validReg = ok as EmailRegistrationValidation.Valid
        assertEquals("Aanya Verma", validReg.fullName)
        assertEquals("+919876543210", validReg.optionalE164Phone)

        // HTML injection in name rejected
        assertTrue(
            validateEmailRegistrationInput(
                rawFullName = "<b>Admin</b>",
                rawEmail = "aanya@example.com",
                rawPassword = "Shield#SafeHer2026!",
                rawConfirmPassword = "Shield#SafeHer2026!"
            ) is EmailRegistrationValidation.Invalid
        )
        // Weak / short password rejected
        assertTrue(
            validateEmailRegistrationInput(
                rawFullName = "Aanya Verma",
                rawEmail = "aanya@example.com",
                rawPassword = "short",
                rawConfirmPassword = "short"
            ) is EmailRegistrationValidation.Invalid
        )
        // Mismatched confirm password rejected
        assertTrue(
            validateEmailRegistrationInput(
                rawFullName = "Aanya Verma",
                rawEmail = "aanya@example.com",
                rawPassword = "Shield#SafeHer2026!",
                rawConfirmPassword = "Different#Password1!"
            ) is EmailRegistrationValidation.Invalid
        )
    }

    // =========================================================================
    // 2. EMERGENCY SOS LOGIC
    // =========================================================================

    @Test
    fun sos_offlinePacketCreation_clampsBatteryAndHopsAndPreservesSilentMode() {
        val protocol = OfflineSosMeshProtocol(clockMs = { 10_000L })
        val packet = protocol.createOfflinePacket(
            senderLabel = "Riya Sharma",
            triggerType = "SHAKE",
            silentMode = true,
            latitude = 23.2156,
            longitude = 72.6369,
            locationLabel = "Sector 7, Gandhinagar",
            batteryPercent = 140,
            hops = 99,
            relayedPeers = listOf("Peer-A", "Peer-B"),
            initialDeliveryStatus = "RELAYED_MESH"
        )

        assertTrue(packet.packetId.startsWith("SOS-"))
        assertTrue(packet.silentMode)
        assertEquals("SHAKE", packet.triggerType)
        assertEquals(100, packet.batteryPercent)
        assertEquals(OfflineSosMeshProtocol.DEFAULT_MAX_HOPS, packet.hopCount)
        assertEquals("BLE+WIFI_DIRECT", packet.transport)
        assertFalse(packet.syncedToCloud)
        assertTrue(protocol.hasSeenPacket(packet.packetId))
    }

    @Test
    fun sos_packetCreation_sanitizesInvalidCoordinatesToSafeFallback() {
        val protocol = OfflineSosMeshProtocol(clockMs = { 20_000L })
        val packet = protocol.createOfflinePacket(
            senderLabel = "Tester",
            triggerType = "BUTTON",
            silentMode = false,
            latitude = Double.NaN,
            longitude = 0.0,
            locationLabel = "Unknown",
            batteryPercent = -10
        )

        assertEquals(0.0, packet.latitude, 0.0001)
        assertEquals(0.0, packet.longitude, 0.0001)
        assertFalse(LocationValidator.isValidCoordinate(packet.latitude, packet.longitude))
        assertEquals(0, packet.batteryPercent)
    }

    @Test
    fun sos_allUiTriggerTypesMapStrictlyToFirestoreRulesAllowlist() {
        val allowedByFirestoreRules = setOf(
            "BUTTON",
            "SHAKE",
            "SILENT",
            "DURESS_PIN",
            "JOURNEY_ESCALATION",
            "VOICE",
            "VOICE_DISTRESS",
            "POWER_SHORTCUT",
            "TEST_MODE"
        )
        val uiAndDomainTriggers = listOf(
            "HOME_BUTTON",
            "COUNTDOWN_SOS",
            "LONG_PRESS",
            "IMMEDIATE_OVERRIDE",
            "SOS_BUTTON",
            "SILENT_SOS",
            "DURESS",
            "BUTTON",
            "SHAKE",
            "SILENT",
            "DURESS_PIN",
            "JOURNEY_ESCALATION",
            "VOICE",
            "VOICE_DISTRESS",
            "POWER_SHORTCUT",
            "TEST_MODE",
            "unknown_trigger",
            ""
        )

        uiAndDomainTriggers.forEach { trigger ->
            val mapped = SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore(trigger)
            assertTrue(
                "SOS trigger '$trigger' mapped to '$mapped' which violates firestore.rules isValidIncident() allowlist",
                mapped in allowedByFirestoreRules
            )
        }
        assertEquals("BUTTON", SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore("HOME_BUTTON"))
        assertEquals("BUTTON", SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore("COUNTDOWN_SOS"))
        assertEquals("BUTTON", SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore("LONG_PRESS"))
        assertEquals("BUTTON", SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore("IMMEDIATE_OVERRIDE"))
        assertEquals("DURESS_PIN", SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore("DURESS"))
        assertEquals("SILENT", SafeHerDomainRules.normalizeIncidentTriggerTypeForFirestore("SILENT_SOS"))
    }

    @Test
    fun sos_deliveryStatusNormalizationMatchesFirestoreRulesAndDefaultsSafely() {
        assertEquals("QUEUED_OFFLINE", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore("QUEUED_OFFLINE"))
        assertEquals("RELAYED_MESH", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore("relayed_mesh"))
        assertEquals("SYNCED_CLOUD", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore("SYNCED_CLOUD"))
        assertEquals("DELIVERED", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore("DELIVERED"))
        assertEquals("QUEUED_OFFLINE", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore("UNKNOWN_STATUS"))
        assertEquals("QUEUED_OFFLINE", SafeHerDomainRules.normalizeIncidentDeliveryStatusForFirestore(""))
    }

    // =========================================================================
    // 3. LOCATION VALIDATION & FALLBACK
    // =========================================================================

    @Test
    fun location_validator_acceptsValidCoordinatesAndRejectsCorruptValues() {
        assertTrue(LocationValidator.isValidCoordinate(23.2156, 72.6369))
        assertTrue(LocationValidator.isValidCoordinate(-33.8688, 151.2093))

        assertFalse(LocationValidator.isValidCoordinate(0.0, 0.0))
        assertFalse(LocationValidator.isValidCoordinate(Double.NaN, 72.6369))
        assertFalse(LocationValidator.isValidCoordinate(23.2156, Double.POSITIVE_INFINITY))
        assertFalse(LocationValidator.isValidCoordinate(91.0, 72.6369))
        assertFalse(LocationValidator.isValidCoordinate(23.2156, -181.0))
    }

    @Test
    fun location_resolveSafeCoordinates_fallsBackToLastKnownThenDefault() {
        val live = LocationValidator.resolveSafeCoordinates(28.6139, 77.2090, 23.2156, 72.6369)
        assertEquals(28.6139, live.first, 0.0001)
        assertEquals(77.2090, live.second, 0.0001)

        val fallback = LocationValidator.resolveSafeCoordinates(0.0, 0.0, 19.0760, 72.8777)
        assertEquals(19.0760, fallback.first, 0.0001)
        assertEquals(72.8777, fallback.second, 0.0001)

        val defaultCoords = LocationValidator.resolveSafeCoordinates(Double.NaN, Double.NaN, 999.0, 0.0)
        assertEquals(0.0, defaultCoords.first, 0.0001)
        assertEquals(0.0, defaultCoords.second, 0.0001)
        assertFalse(LocationValidator.isValidCoordinate(defaultCoords.first, defaultCoords.second))
    }

    // =========================================================================
    // 4. SAFE JOURNEY & ROUTE GENERATION
    // =========================================================================

    @Test
    fun safeJourney_destinationValidation_blocksBlankAndHtmlInjection() {
        assertTrue(
            SecurityInputValidator.validateFreeText("Central Metro Station", "destination", 2, 120) is ValidationResult.Valid
        )
        assertTrue(
            SecurityInputValidator.validateFreeText("   ", "destination", 2, 120) is ValidationResult.Invalid
        )
        assertTrue(
            SecurityInputValidator.validateFreeText("<img src=x onerror=alert(1)>", "destination", 2, 120) is ValidationResult.Invalid
        )
    }

    @Test
    fun safeJourney_osrmRouteParser_buildsRealRoutesWithPolylineStepsAndSafetyScoring() {
        val sampleOsrm = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 1450.0,
                  "duration": 1080.0,
                  "geometry": { "type": "LineString", "coordinates": [[72.8697, 19.1136], [72.8740, 19.1162], [72.8790, 19.1190]] },
                  "legs": [{ "summary": "Western Express Hwy", "steps": [{ "name": "Andheri Kurla Rd", "distance": 450, "maneuver": { "type": "depart", "modifier": "right" } }] }]
                },
                {
                  "distance": 1820.0,
                  "duration": 1320.0,
                  "geometry": { "type": "LineString", "coordinates": [[72.8697, 19.1136], [72.8710, 19.1200], [72.8790, 19.1190]] },
                  "legs": [{ "summary": "JVLR Main Road", "steps": [{ "name": "JVLR", "distance": 900, "maneuver": { "type": "turn", "modifier": "left" } }] }]
                }
              ]
            }
        """.trimIndent()
        val routes = RealMapEngine.parseOsrmRoutesJson(
            json = sampleOsrm,
            destinationName = "Central Metro Station",
            heatPoints = emptyList(),
            nearbyPlaces = emptyList()
        )
        assertEquals(2, routes.size)
        routes.forEach { route ->
            assertTrue("Safety score must be 0..100", route.safetyScore in 0..100)
            assertTrue("ETA must be positive", route.etaMinutes > 0)
            assertTrue("Route must contain real GeoJSON waypoints", route.polyline.size >= 2)
        }
    }

    // =========================================================================
    // 5. TRUSTED CONTACTS RULES & OPTIMISTIC CRUD
    // =========================================================================

    @Test
    fun trustedContacts_duplicatePhoneDetection_normalizesCountryCodeAndFormatting() {
        val existing = listOf("+91 98765 43210", "+91-9123456789")
        assertTrue(SafeHerDomainRules.isDuplicateGuardianPhone("9876543210", existing))
        assertTrue(SafeHerDomainRules.isDuplicateGuardianPhone("+919876543210", existing))
        assertTrue(SafeHerDomainRules.isDuplicateGuardianPhone("91234-56789", existing))
        assertFalse(SafeHerDomainRules.isDuplicateGuardianPhone("+91 99887 76655", existing))
    }

    @Test
    fun trustedContacts_maxLimitIsFiveAndOptimisticOverlaySupportsLocalCrudAndRollback() {
        assertEquals(5, SafeHerDomainRules.MAX_TRUSTED_GUARDIANS)

        var overlay = OptimisticGuardiansOverlay()
        val g1 = TrustedGuardian(id = "pending_1", name = "Meera", phone = "+919876543210", relation = "Mother", priority = 1L)
        overlay = overlay.addOptimistic("op_add", g1)
        assertEquals(1, overlay.merge(emptyList()).size)

        // Verify updating a locally-added guardian applies cleanly in offline mode
        overlay = overlay.addUpdate(
            OptimisticGuardianUpdate(
                opId = "op_upd",
                guardianId = "pending_1",
                verified = true,
                inviteStatus = "VERIFIED"
            )
        )
        val mergedAfterUpdate = overlay.merge(emptyList())
        assertTrue(mergedAfterUpdate.first().verified)
        assertEquals("VERIFIED", mergedAfterUpdate.first().inviteStatus)

        // Delete removes guardian immediately
        overlay = overlay.addDelete("op_del", "pending_1")
        assertTrue(overlay.merge(emptyList()).isEmpty())

        // Rollback of delete restores guardian
        overlay = overlay.clearOperation("op_del")
        assertEquals(1, overlay.merge(emptyList()).size)
    }

    // =========================================================================
    // 6. COMMUNITY REPORTING & FIRESTORE RULES PARITY
    // =========================================================================

    @Test
    fun community_allNineUiCategoriesMapStrictlyToFirestoreRulesAllowlist() {
        val allowedByFirestoreRules = setOf(
            "HARASSMENT",
            "UNSAFE_LOCATION",
            "POOR_LIGHTING",
            "SUSPICIOUS_ACTIVITY",
            "SAFE_HAVEN"
        )
        val allUiCategories = listOf(
            "HARASSMENT",
            "STALKING",
            "EYE_TEASING",
            "UNSAFE_TAXI",
            "POOR_LIGHTING",
            "SUSPICIOUS_ACTIVITY",
            "UNSAFE_LOCATION",
            "MISSING_PERSON",
            "OTHER",
            "unknown_value"
        )

        allUiCategories.forEach { uiCategory ->
            val mapped = SafeHerDomainRules.normalizeCommunityCategoryForFirestore(uiCategory)
            assertTrue(
                "UI category '$uiCategory' mapped to '$mapped' which violates firestore.rules allowlist",
                mapped in allowedByFirestoreRules
            )
        }
    }

    @Test
    fun community_severityNormalizationAndOptimisticReportRollback() {
        assertEquals("HIGH", SafeHerDomainRules.normalizeSeverity("high"))
        assertEquals("LOW", SafeHerDomainRules.normalizeSeverity("LOW"))
        assertEquals("MEDIUM", SafeHerDomainRules.normalizeSeverity("CRITICAL_INVALID"))

        val report = CommunityReport(
            id = "pending_r1",
            category = "POOR_LIGHTING",
            severity = "HIGH",
            locationLabel = "Sector 7 Bus Stop",
            description = "Streetlights out near lane 3"
        )
        var overlay = OptimisticReportsOverlay().addOptimistic("op_r1", report)
        assertEquals(1, overlay.merge(emptyList()).size)

        // Rollback on failure
        overlay = overlay.clearOperation("op_r1")
        assertTrue(overlay.merge(emptyList()).isEmpty())
    }

    // =========================================================================
    // 7. EVIDENCE VAULT ENCRYPTION & PATH CONFINEMENT
    // =========================================================================

    @Test
    fun evidenceVault_aes256GcmRoundTripProducesUniqueIvAndDetectsTampering() {
        val keyGen = KeyGenerator.getInstance("AES").apply { init(256) }
        val key = keyGen.generateKey()
        val plaintext = "SafeHer SOS Audio Header + GPS 23.2156,72.6369".toByteArray()

        val encrypted1 = EvidenceVaultCrypto.encryptWithKey(key, plaintext)
        val encrypted2 = EvidenceVaultCrypto.encryptWithKey(key, plaintext)

        // Randomized 12-byte GCM IV must make ciphertexts differ for identical plaintext
        assertFalse(encrypted1.contentEquals(encrypted2))
        assertArrayEquals(plaintext, EvidenceVaultCrypto.decryptWithKey(key, encrypted1))
        assertArrayEquals(plaintext, EvidenceVaultCrypto.decryptWithKey(key, encrypted2))

        // Bit-flip tamper detection via GCM authentication tag
        val tampered = encrypted1.copyOf()
        tampered[tampered.lastIndex] = (tampered[tampered.lastIndex].toInt() xor 0xFF).toByte()
        var tamperCaught = false
        try {
            EvidenceVaultCrypto.decryptWithKey(key, tampered)
        } catch (_: AEADBadTagException) {
            tamperCaught = true
        }
        assertTrue("Tampered ciphertext must fail GCM authentication", tamperCaught)
    }

    @Test
    fun evidenceVault_sha256ChecksumAndPathTraversalConfinementAndMediaMagicBytes() {
        val sample = "evidence-frame-001".toByteArray()
        val hash1 = EvidenceVaultCrypto.sha256Hex(sample)
        val hash2 = EvidenceVaultCrypto.sha256Hex(sample)
        assertEquals(32, hash1.length)
        assertEquals(hash1, hash2)
        assertNotEquals(hash1, EvidenceVaultCrypto.sha256Hex("evidence-frame-002".toByteArray()))

        val tempVault = Files.createTempDirectory("safeher_vault_test").toFile()
        try {
            var traversalBlocked = false
            try {
                EvidenceVaultCrypto.resolveConfinedFile(tempVault, "../../etc/passwd")
            } catch (_: IllegalArgumentException) {
                traversalBlocked = true
            }
            assertTrue("Path traversal filename must be rejected", traversalBlocked)

            val confined = EvidenceVaultCrypto.resolveConfinedFile(tempVault, "vault_audio_001.enc")
            assertTrue(
                "Valid vault file must stay strictly inside vault directory",
                confined.canonicalPath.startsWith(tempVault.canonicalPath + File.separator)
            )
        } finally {
            tempVault.deleteRecursively()
        }

        // Valid JPEG magic header passes; fake text masquerading as JPEG is rejected
        val validJpeg = byteArrayOf(0xFF.toByte(), 0xD8.toByte(), 0xFF.toByte(), 0xE0.toByte(), 0x00, 0x10)
        assertTrue(MediaUploadValidator.validateBytes(validJpeg, AllowedMediaKind.PHOTO) is MediaValidationResult.Accepted)
        assertTrue(MediaUploadValidator.validateBytes("not a jpeg".toByteArray(), AllowedMediaKind.PHOTO) is MediaValidationResult.Rejected)
    }

    // =========================================================================
    // 8. OFFLINE MESH COMMUNICATION & STORE-AND-FORWARD PROTOCOL
    // =========================================================================

    @Test
    fun offlineMesh_generatesUniquePacketIdsAcrossBatch() {
        val protocol = OfflineSosMeshProtocol()
        val ids = (1..200).map { protocol.generateUniquePacketId() }.toSet()
        assertEquals(200, ids.size)
    }

    @Test
    fun offlineMesh_relayEnforcesDeduplicationMaxHopsAndTtlExpiration() {
        var now = 1_000_000L
        val protocol = OfflineSosMeshProtocol(
            packetTtlMs = 60_000L,
            defaultMaxHops = 3,
            clockMs = { now }
        )

        val incoming = com.example.data.local.OfflineSosPacketEntity(
            packetId = "SOS-INCOMING01",
            senderLabel = "Peer User",
            triggerType = "BUTTON",
            silentMode = false,
            latitude = 23.2156,
            longitude = 72.6369,
            locationLabel = "Sector 7",
            batteryPercent = 40,
            transport = "BLE+WIFI_DIRECT",
            hopCount = 1,
            maxHops = 3,
            deliveryStatus = "RELAYED_MESH",
            relayedPeers = "",
            syncedToCloud = false,
            createdAtMs = now
        )

        // First receipt accepted
        assertTrue(protocol.acceptForRelay(incoming, now))
        // Duplicate receipt rejected
        assertFalse(protocol.acceptForRelay(incoming, now))

        // Packet at maxHops rejected
        val maxedHop = incoming.copy(packetId = "SOS-MAXHOP02", hopCount = 3, maxHops = 3)
        assertFalse(protocol.acceptForRelay(maxedHop, now))

        // Packet older than TTL rejected
        val expired = incoming.copy(packetId = "SOS-EXPIRED03", createdAtMs = now - 65_000L)
        assertTrue(protocol.isExpired(expired, now))
        assertFalse(protocol.acceptForRelay(expired, now))
    }

    @Test
    fun offlineMesh_cloudSyncQueueFiltersSyncedExpiredAndDuplicatePackets() {
        val now = 10_000_000L
        val protocol = OfflineSosMeshProtocol(packetTtlMs = 60_000L, clockMs = { now })

        val freshOlder = protocol.createOfflinePacket(
            senderLabel = "User",
            triggerType = "BUTTON",
            silentMode = false,
            latitude = 23.21,
            longitude = 72.63,
            locationLabel = "Point A",
            batteryPercent = 80,
            packetId = "SOS-FRESH1"
        ).copy(createdAtMs = now - 20_000L, syncedToCloud = false)

        val freshNewer = freshOlder.copy(packetId = "SOS-FRESH2", createdAtMs = now - 5_000L)
        val duplicateOfOlder = freshOlder.copy(createdAtMs = now - 10_000L)
        val alreadySynced = freshOlder.copy(packetId = "SOS-SYNCED3", syncedToCloud = true)
        val expired = freshOlder.copy(packetId = "SOS-EXPIRED4", createdAtMs = now - 120_000L)

        val queued = protocol.selectPacketsForCloudSync(
            listOf(freshNewer, alreadySynced, duplicateOfOlder, expired, freshOlder),
            nowMs = now
        )

        assertEquals(listOf("SOS-FRESH1", "SOS-FRESH2"), queued.map { it.packetId })
    }
}
