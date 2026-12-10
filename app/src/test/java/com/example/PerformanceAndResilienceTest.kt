package com.example

import com.example.core.CircuitOpenException
import com.example.core.CircuitState
import com.example.core.ConcurrencyLimitExceededException
import com.example.core.DependencyCircuitBreaker
import com.example.core.FragmentCacheKey
import com.example.core.RenderedFragmentCache
import com.example.core.TransportCompression
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.SafeHerCloudRepository
import com.example.data.cloud.TrustedGuardian
import com.example.data.cloud.UserProfile
import com.example.data.cloud.VolunteerProfile
import com.example.data.local.IndiaSafetyDirectory
import com.example.data.local.SafeHerDao
import com.example.viewmodel.OptimisticGuardianUpdate
import com.example.viewmodel.OptimisticGuardiansOverlay
import com.example.viewmodel.OptimisticProfileOverlay
import com.example.viewmodel.OptimisticProfilePatch
import com.example.viewmodel.OptimisticReportsOverlay
import com.example.viewmodel.OptimisticVolunteersOverlay
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicInteger

class PerformanceAndResilienceTest {

    // -------------------------------------------------------------------------
    // 01. Transit Compression Tests
    // -------------------------------------------------------------------------

    @Test
    fun compression_reducesLargeJsonAndRoundTripsIdentically() {
        val repeatedRoutes = buildString {
            append("""{"region":"Gandhinagar","status":"OK","routes":[""")
            repeat(30) { idx ->
                if (idx > 0) append(",")
                append(
                    """{"id":"route_$idx","name":"Main Well-Lit Corridor $idx","safetyScore":94,""" +
                        """"lighting":"Excellent LED streetlamps","policeNearby":2,"notes":"Safe pedestrian walkway"}"""
                )
            }
            append("]}")
        }
        val rawBytes = repeatedRoutes.toByteArray(Charsets.UTF_8)
        assertTrue("Payload should exceed 1KB threshold", rawBytes.size >= TransportCompression.DEFAULT_MIN_THRESHOLD_BYTES)

        val result = TransportCompression.compressIfBeneficial(rawBytes, contentType = "application/json; charset=utf-8")

        assertTrue("Expected gzip compression for >1KB JSON", result.compressed)
        assertEquals("gzip", result.contentEncoding)
        assertTrue(
            "Expected significant size drop (>50% savings), got ratio=${result.compressionRatio}",
            result.compressionRatio < 0.5
        )

        val decoded = TransportCompression.decompressIfGzipped(result.bytes).toString(Charsets.UTF_8)
        assertEquals(repeatedRoutes, decoded)
    }

    @Test
    fun compression_skipsSmallPayloadsBelowThreshold() {
        val smallJson = """{"ok":true,"score":95}""".toByteArray(Charsets.UTF_8)
        val result = TransportCompression.compressIfBeneficial(smallJson, contentType = "application/json")

        assertFalse("Payloads under 1KB should not be compressed", result.compressed)
        assertNull(result.contentEncoding)
        assertArrayEquals(smallJson, result.bytes)
    }

    @Test
    fun compression_avoidsDoubleCompressingAlreadyCompressedFormats() {
        val largeJson = ("{\"msg\":\"safe route telemetry entry\"},".repeat(60)).toByteArray(Charsets.UTF_8)
        val firstPass = TransportCompression.compressIfBeneficial(largeJson, "application/json")
        assertTrue(firstPass.compressed)

        // 1. Already-gzipped bytes should NEVER be double-compressed even if mislabeled as JSON
        val secondPass = TransportCompression.compressIfBeneficial(firstPass.bytes, "application/json")
        assertFalse("Must not double-compress gzip magic bytes", secondPass.compressed)
        assertEquals(firstPass.bytes.size, secondPass.bytes.size)

        // 2. PNG magic bytes
        val fakePng = ByteArray(2048).apply {
            this[0] = 0x89.toByte(); this[1] = 0x50; this[2] = 0x4E; this[3] = 0x47
        }
        assertFalse(TransportCompression.compressIfBeneficial(fakePng, "application/json").compressed)
        assertFalse(TransportCompression.compressIfBeneficial(fakePng, "image/png").compressed)

        // 3. MP4/M4A container magic bytes ("ftyp" at offset 4..7)
        val fakeMp4 = ByteArray(2048).apply {
            this[4] = 'f'.code.toByte(); this[5] = 't'.code.toByte()
            this[6] = 'y'.code.toByte(); this[7] = 'p'.code.toByte()
        }
        assertFalse(TransportCompression.compressIfBeneficial(fakeMp4, "audio/mp4").compressed)
        assertFalse(TransportCompression.compressIfBeneficial(fakeMp4, "application/json").compressed)
    }

    @Test
    fun compression_negotiatesAcceptEncodingAndDecodesGzipStream() {
        val payload = """{"safeher":"protected","items":[${(1..140).joinToString(",") { "\"safe_zone_corridor_$it\"" }}]}"""
        val gzipped = TransportCompression.compressIfBeneficial(payload.toByteArray(), "application/json")
        assertTrue(gzipped.compressed)

        val fakeConn = object : HttpURLConnection(URL("https://example.invalid/api")) {
            private val reqHeaders = mutableMapOf<String, String>()
            override fun setRequestProperty(key: String, value: String) {
                reqHeaders[key] = value
            }
            override fun getRequestProperty(key: String): String? = reqHeaders[key]
            override fun getResponseCode(): Int = 200
            override fun getHeaderField(name: String): String? =
                if (name.equals("Content-Encoding", ignoreCase = true)) "gzip" else null
            override fun getInputStream(): InputStream = ByteArrayInputStream(gzipped.bytes)
            override fun disconnect() {}
            override fun usingProxy(): Boolean = false
            override fun connect() {}
        }

        TransportCompression.applyAcceptEncoding(fakeConn)
        assertEquals("gzip", fakeConn.getRequestProperty("Accept-Encoding"))

        val decoded = TransportCompression.openDecodedResponseStream(fakeConn)
            .bufferedReader(Charsets.UTF_8)
            .use { it.readText() }
        assertEquals(payload, decoded)

        // Direct OkHttp Accept-Encoding: gzip response body decoder works for both gzip and plain JSON
        assertEquals(payload, TransportCompression.decodeResponseBody(gzipped.bytes, "gzip"))
        assertEquals(payload, TransportCompression.decodeResponseBody(payload.toByteArray(Charsets.UTF_8), null))
    }

    // -------------------------------------------------------------------------
    // 02. Batched Inserts & Updates Chunking Tests
    // -------------------------------------------------------------------------

    @Test
    fun batching_chunksLargeWritesBelowFirestoreAndSqliteLimits() {
        val totalRecords = 1_000
        val ids = (1..totalRecords).map { "id_$it" }

        val firestoreChunks = ids.chunked(SafeHerCloudRepository.FIRESTORE_BATCH_CHUNK_SIZE)
        assertEquals(3, firestoreChunks.size)
        assertTrue(firestoreChunks.all { it.size <= 500 })
        assertEquals(totalRecords, firestoreChunks.sumOf { it.size })

        val sqliteChunks = ids.chunked(SafeHerDao.SQLITE_BIND_CHUNK_SIZE)
        assertEquals(3, sqliteChunks.size)
        assertTrue(sqliteChunks.all { it.size < 999 })
        assertEquals(totalRecords, sqliteChunks.sumOf { it.size })
    }

    // -------------------------------------------------------------------------
    // 03. Circuit Breaker Tests
    // -------------------------------------------------------------------------

    @Test
    fun circuitBreaker_tripsOnConsecutiveFailures_fastFails_andRecoversInHalfOpen() = runBlocking {
        var nowMs = 10_000L
        val callsToDependency = AtomicInteger(0)
        val breaker = DependencyCircuitBreaker(
            dependencyName = "TestGemini",
            failureThreshold = 3,
            slowCallDurationMs = 5_000L,
            callTimeoutMs = 10_000L,
            openCooldownMs = 30_000L,
            maxConcurrentCalls = 2,
            halfOpenMaxProbes = 1,
            clockMs = { nowMs }
        )

        // 3 consecutive failures trip the circuit OPEN
        repeat(3) {
            val res = breaker.execute(
                operation = {
                    callsToDependency.incrementAndGet()
                    throw RuntimeException("503 Service Unavailable")
                },
                fallback = { "FALLBACK" }
            )
            assertEquals("FALLBACK", res)
        }
        assertEquals(CircuitState.OPEN, breaker.currentState())
        assertEquals(3, callsToDependency.get())

        // While OPEN, calls fast-fail immediately without invoking the degraded dependency
        var fastFailCause: Throwable? = null
        val fastFailResult = breaker.execute(
            operation = {
                callsToDependency.incrementAndGet()
                "SHOULD_NOT_RUN"
            },
            fallback = { err ->
                fastFailCause = err
                "FAST_FALLBACK"
            }
        )
        assertEquals("FAST_FALLBACK", fastFailResult)
        assertTrue(fastFailCause is CircuitOpenException)
        assertEquals("Degraded dependency must NOT be called while OPEN", 3, callsToDependency.get())
        assertEquals(1, breaker.health.value.totalFastFails)

        // Advance past cooldown -> HALF_OPEN -> successful probe closes circuit cleanly
        nowMs += 35_000L
        assertEquals(CircuitState.HALF_OPEN, breaker.currentState())

        val recovered = breaker.execute(
            operation = {
                callsToDependency.incrementAndGet()
                "HEALTHY_RESPONSE"
            },
            fallback = { "FALLBACK" }
        )
        assertEquals("HEALTHY_RESPONSE", recovered)
        assertEquals(CircuitState.CLOSED, breaker.currentState())
        assertEquals(0, breaker.health.value.consecutiveFailures)
        assertEquals(1, breaker.health.value.totalSuccesses)
    }

    @Test
    fun circuitBreaker_tripsOnSlowCallsAndEnforcesBoundedConcurrency() = runBlocking {
        var nowMs = 1_000L
        val breaker = DependencyCircuitBreaker(
            dependencyName = "SlowFirestore",
            failureThreshold = 2,
            slowCallDurationMs = 2_000L,
            callTimeoutMs = 10_000L,
            openCooldownMs = 15_000L,
            maxConcurrentCalls = 1,
            clockMs = { nowMs }
        )

        // Two slow calls trip the circuit even if they eventually return
        repeat(2) {
            val out = breaker.execute(
                operation = {
                    nowMs += 3_500L
                    "SLOW_OK"
                }
            )
            assertEquals("SLOW_OK", out)
        }
        assertEquals(CircuitState.OPEN, breaker.currentState())

        // Reset and test bounded concurrency limit (maxConcurrentCalls = 1)
        breaker.reset()
        val gate = CompletableDeferred<Unit>()
        val inFlight = async {
            breaker.execute(
                operation = {
                    gate.await()
                    "FIRST_DONE"
                }
            )
        }
        delay(50L)

        var rejectedCause: Throwable? = null
        val second = breaker.execute(
            operation = { "SECOND" },
            fallback = { err ->
                rejectedCause = err
                "CONCURRENCY_FALLBACK"
            }
        )
        assertEquals("CONCURRENCY_FALLBACK", second)
        assertTrue(rejectedCause is ConcurrencyLimitExceededException)

        gate.complete(Unit)
        assertEquals("FIRST_DONE", inFlight.await())
    }

    // -------------------------------------------------------------------------
    // 04. Optimistic UI Updates & Rollback Tests
    // -------------------------------------------------------------------------

    @Test
    fun optimisticGuardians_appliesImmediately_reconcilesWithoutDuplicates_andRollsBackOnFailure() {
        val server = listOf(
            TrustedGuardian(id = "g1", name = "Meera", phone = "+919800000001", relation = "Mother", priority = 1L, verified = false),
            TrustedGuardian(id = "g2", name = "Ananya", phone = "+919800000002", relation = "Sister", priority = 2L, verified = true)
        )

        // 1. Optimistic Add + Optimistic Toggle + Optimistic Delete
        var overlay = OptimisticGuardiansOverlay()
            .addOptimistic(
                opId = "op_add",
                guardian = TrustedGuardian(id = "pending_1", name = "Kiran", phone = "+919800000003", relation = "Friend", priority = 3L)
            )
            .addUpdate(
                OptimisticGuardianUpdate(opId = "op_verify", guardianId = "g1", verified = true, inviteStatus = "VERIFIED")
            )
            .addDelete(opId = "op_del", guardianId = "g2")

        val optimisticView = overlay.merge(server)
        assertEquals(2, optimisticView.size)
        assertEquals("Meera", optimisticView[0].name)
        assertTrue("Meera should appear verified immediately", optimisticView[0].verified)
        assertEquals("Kiran", optimisticView[1].name)

        // 2. Server confirms add ("g3") -> deduplicates cleanly when server list emits g3
        overlay = overlay.confirmAdd("op_add", "g3")
        val serverAfterAdd = server + TrustedGuardian(id = "g3", name = "Kiran", phone = "+919800000003", relation = "Friend", priority = 3L)
        val deduplicated = overlay.merge(serverAfterAdd)
        assertEquals("Must not duplicate Kiran after server echo", 1, deduplicated.count { it.name == "Kiran" })

        // 3. Delete fails -> rollback ONLY op_del restores Ananya without reverting Meera's verification
        overlay = overlay.clearOperation("op_del")
        val afterDeleteRollback = overlay.merge(serverAfterAdd)
        assertTrue("Ananya must be restored on delete failure", afterDeleteRollback.any { it.id == "g2" })
        assertTrue("Concurrent Meera verification must remain intact", afterDeleteRollback.first { it.id == "g1" }.verified)
    }

    @Test
    fun optimisticProfileReportsAndVolunteers_updateImmediatelyAndRollbackCleanly() {
        val baseProfile = UserProfile(id = "u1", fullName = "Riya", phone = "9999999999", bloodGroup = "O+")
        val patchedProfile = OptimisticProfileOverlay()
            .addPatch(OptimisticProfilePatch(opId = "op_p1", fullName = "Riya Sharma", bloodGroup = "B+"))
        val mergedProfile = patchedProfile.merge(baseProfile)
        assertEquals("Riya Sharma", mergedProfile?.fullName)
        assertEquals("B+", mergedProfile?.bloodGroup)
        // Rollback on failure restores exact pre-edit profile
        assertEquals(baseProfile, patchedProfile.clearPatch("op_p1").merge(baseProfile))

        // Optimistic community report add, status resolve, delete, and individual rollback
        val existingServerReports = listOf(
            CommunityReport(id = "srv_1", locationLabel = "Sector 7", description = "Dim lighting", status = "OPEN"),
            CommunityReport(id = "srv_2", locationLabel = "Gate 3", description = "Blocked alley", status = "OPEN")
        )
        var reportOverlay = OptimisticReportsOverlay()
            .addOptimistic(
                opId = "op_r1",
                report = CommunityReport(id = "pending_r1", locationLabel = "Sector 11", description = "Broken streetlight")
            )
            .addStatusUpdate(opId = "op_res1", reportId = "srv_1", status = "RESOLVED")
            .addDelete(opId = "op_del2", reportId = "srv_2")

        val mergedReports = reportOverlay.merge(existingServerReports)
        assertEquals(2, mergedReports.size)
        assertEquals("pending_r1", mergedReports[0].id)
        assertEquals("RESOLVED", mergedReports.first { it.id == "srv_1" }.status)
        assertFalse(mergedReports.any { it.id == "srv_2" })

        // Rolling back delete restores srv_2 while keeping op_res1 & op_r1 intact
        reportOverlay = reportOverlay.clearOperation("op_del2")
        val afterDelRollback = reportOverlay.merge(existingServerReports)
        assertEquals(3, afterDelRollback.size)
        assertTrue(afterDelRollback.any { it.id == "srv_2" && it.status == "OPEN" })

        // Rolling back resolve restores srv_1 to OPEN
        reportOverlay = reportOverlay.clearOperation("op_res1")
        assertEquals("OPEN", reportOverlay.merge(existingServerReports).first { it.id == "srv_1" }.status)

        assertTrue(reportOverlay.clearOperation("op_r1").merge(emptyList()).isEmpty())

        // Optimistic volunteer upsert reflects immediately and rolls back on failure
        val volOverlay = OptimisticVolunteersOverlay().addUpsert(
            opId = "op_v1",
            profile = VolunteerProfile(id = "u1", userId = "u1", displayName = "Riya", areaLabel = "Infocity", available = true)
        )
        assertEquals(1, volOverlay.merge(emptyList()).size)
        assertTrue(volOverlay.clearOperation("op_v1").merge(emptyList()).isEmpty())
    }

    // -------------------------------------------------------------------------
    // 05. Rendered Fragment & Route Caching Tests
    // -------------------------------------------------------------------------

    @Test
    fun fragmentCache_servesLocaleKeyedHits_expiresByTtl_evictsLru_andInvalidatesOnChange() {
        var nowMs = 1_000L
        val cache = RenderedFragmentCache(maxEntries = 2, clockMs = { nowMs })

        // 1. Locale-keyed Safety Guides fragment caches hits & separates English vs Hindi
        val en1 = IndiaSafetyDirectory.getRenderedSafetyGuidesFragment(locale = "en", cache = cache)
        val en2 = IndiaSafetyDirectory.getRenderedSafetyGuidesFragment(locale = "en", cache = cache)
        val hi1 = IndiaSafetyDirectory.getRenderedSafetyGuidesFragment(locale = "hi", cache = cache)

        assertEquals(en1, en2)
        assertNotEquals(en1.screenTitle, hi1.screenTitle)
        assertEquals(1L, cache.metrics().hits)
        assertEquals(2L, cache.metrics().misses)

        // 2. TTL expiry triggers fresh render
        var renderCalls = 0
        val ttlCache = RenderedFragmentCache(maxEntries = 4, clockMs = { nowMs })
        val key = FragmentCacheKey(RenderedFragmentCache.FRAGMENT_VECTOR_ROUTES, "en", "infocity")
        val v1 = ttlCache.getOrRender(key, ttlMs = 5_000L) { renderCalls++; "render_$renderCalls" }
        val v2 = ttlCache.getOrRender(key, ttlMs = 5_000L) { renderCalls++; "render_$renderCalls" }
        assertEquals("render_1", v1)
        assertEquals("render_1", v2)
        assertEquals(1, renderCalls)

        nowMs += 6_000L
        val v3 = ttlCache.getOrRender(key, ttlMs = 5_000L) { renderCalls++; "render_$renderCalls" }
        assertEquals("render_2", v3)
        assertEquals(2, renderCalls)

        // 3. Invalidation on content change clears matching fragment entries immediately
        ttlCache.invalidateFragment(RenderedFragmentCache.FRAGMENT_VECTOR_ROUTES)
        assertNull(ttlCache.getIfFresh<String>(key))
        assertTrue(ttlCache.metrics().invalidations >= 1L)

        // 4. LRU eviction keeps entry count <= maxEntries
        val lruCache = RenderedFragmentCache(maxEntries = 2, clockMs = { nowMs })
        lruCache.put(FragmentCacheKey("f", "en", "a"), "A", 60_000L)
        lruCache.put(FragmentCacheKey("f", "en", "b"), "B", 60_000L)
        // Access 'a' so 'b' becomes least-recently-used
        assertEquals("A", lruCache.getIfFresh<String>(FragmentCacheKey("f", "en", "a")))
        lruCache.put(FragmentCacheKey("f", "en", "c"), "C", 60_000L)
        assertEquals(2, lruCache.metrics().currentEntries)
        assertNull("LRU entry 'b' should be evicted", lruCache.getIfFresh<String>(FragmentCacheKey("f", "en", "b")))
        assertEquals("A", lruCache.getIfFresh<String>(FragmentCacheKey("f", "en", "a")))
    }
}
