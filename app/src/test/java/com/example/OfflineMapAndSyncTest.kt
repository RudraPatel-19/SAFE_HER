package com.example

import com.example.features.maps.MapBounds
import com.example.features.maps.OfflineMapCatalog
import com.example.features.maps.OfflineMapTileMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.withLock
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineMapAndSyncTest {

    @Test
    fun tileProjection_mapsGandhinagarCoordinatesDeterministically() {
        val lat = 23.2156
        val lng = 72.6369
        val z = 12
        val tx = OfflineMapTileMath.latLngToTileX(lng, z)
        val ty = OfflineMapTileMath.latLngToTileY(lat, z)

        // Expected Web Mercator tile indices for Gandhinagar at zoom 12
        assertEquals(2874, tx)
        assertEquals(1776, ty)

        // Inverse projection should land back near the original coordinate
        val reconstructedLng = OfflineMapTileMath.tileXToLng(tx + 0.5, z)
        val reconstructedLat = OfflineMapTileMath.tileYToLat(ty + 0.5, z)
        assertTrue(kotlin.math.abs(reconstructedLng - lng) < 0.1)
        assertTrue(kotlin.math.abs(reconstructedLat - lat) < 0.1)
    }

    @Test
    fun boundsAroundPoint_containsCenterAndExcludesFarCities() {
        val bounds = OfflineMapTileMath.boundsAroundPoint(23.2156, 72.6369, radiusKm = 6.0)
        assertTrue(bounds.contains(23.2156, 72.6369))
        assertTrue(bounds.contains(23.23, 72.65))
        // Mumbai is far outside a 6km Gandhinagar box
        assertFalse(bounds.contains(19.0760, 72.8777))
    }

    @Test
    fun planTileDownload_respectsTileCapAndComputesPositiveEstimate() {
        val smallBounds = OfflineMapTileMath.boundsAroundPoint(23.2156, 72.6369, radiusKm = 4.0)
        val smallPlan = OfflineMapTileMath.planTileDownload(smallBounds, requestedMinZoom = 11, requestedMaxZoom = 14)
        assertTrue(smallPlan.tiles.isNotEmpty())
        assertTrue(smallPlan.tiles.size <= OfflineMapTileMath.MAX_TILES_PER_REGION)
        assertEquals(smallPlan.tiles.size * OfflineMapTileMath.AVG_RASTER_TILE_BYTES, smallPlan.estimatedBytes)

        // Very large state-sized bounding box must auto-scale/cap below MAX_TILES_PER_REGION
        val hugeBounds = MapBounds(minLat = 20.0, maxLat = 24.5, minLng = 69.0, maxLng = 74.0)
        val hugePlan = OfflineMapTileMath.planTileDownload(hugeBounds, requestedMinZoom = 11, requestedMaxZoom = 14)
        assertTrue(hugePlan.capped)
        assertTrue(hugePlan.tiles.size <= OfflineMapTileMath.MAX_TILES_PER_REGION)
    }

    @Test
    fun offlineCatalogSearch_matchesCityStateAndDistrictOffline() {
        val all = OfflineMapCatalog.searchOffline("")
        assertTrue(all.size >= 10)

        val gujarat = OfflineMapCatalog.searchOffline("Gujarat")
        assertTrue(gujarat.any { it.name.contains("Gandhinagar") })
        assertTrue(gujarat.any { it.name.contains("Ahmedabad") })

        val bengaluru = OfflineMapCatalog.searchOffline("bengaluru")
        assertEquals(1, bengaluru.size)
        assertTrue(bengaluru.first().stateOrDistrict.contains("Karnataka"))
    }

    @Test
    fun slugRegionId_andFormatBytes_areSafeAndReadable() {
        val slug = OfflineMapTileMath.slugRegionId("../../etc/passwd <script>", 23.2156, 72.6369)
        assertFalse(slug.contains(".."))
        assertFalse(slug.contains("/"))
        assertFalse(slug.contains("<"))
        assertTrue(slug.matches(Regex("^[a-z0-9_]+$")))

        assertEquals("512 B", OfflineMapTileMath.formatBytes(512L))
        assertEquals("48 KB", OfflineMapTileMath.formatBytes(48L * 1024L))
        assertEquals("2.5 MB", OfflineMapTileMath.formatBytes((2.5 * 1_048_576).toLong()))
    }

    @Test
    fun syncCoordinator_serializesConcurrentSyncAttemptsWithoutOverlap() {
        val overlapDetected = java.util.concurrent.atomic.AtomicBoolean(false)
        val inCriticalSection = java.util.concurrent.atomic.AtomicBoolean(false)
        val completed = java.util.concurrent.atomic.AtomicInteger(0)

        runBlocking {
            val jobs = (1..4).map {
                launch(Dispatchers.Default) {
                    com.example.workers.OfflineSyncCoordinator.syncMutex.withLock {
                        if (!inCriticalSection.compareAndSet(false, true)) {
                            overlapDetected.set(true)
                        }
                        delay(15L)
                        completed.incrementAndGet()
                        inCriticalSection.set(false)
                    }
                }
            }
            jobs.forEach { it.join() }
        }

        assertFalse(overlapDetected.get())
        assertEquals(4, completed.get())
    }
}
