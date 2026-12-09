package com.example.features.maps

import java.util.Locale
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

data class MapBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
) {
    val centerLat: Double get() = (minLat + maxLat) / 2.0
    val centerLng: Double get() = (minLng + maxLng) / 2.0

    fun contains(lat: Double, lng: Double): Boolean {
        return lat in minLat..maxLat && lng in minLng..maxLng
    }
}

data class TileCoordinate(
    val z: Int,
    val x: Int,
    val y: Int
)

data class TileDownloadPlan(
    val tiles: List<TileCoordinate>,
    val effectiveMinZoom: Int,
    val effectiveMaxZoom: Int,
    val estimatedBytes: Long,
    val capped: Boolean
)

data class OfflineMapCandidate(
    val regionId: String,
    val name: String,
    val stateOrDistrict: String,
    val bounds: MapBounds,
    val minZoom: Int = 11,
    val maxZoom: Int = 14,
    val sourceLabel: String = "Offline Catalog"
)

/**
 * Pure-Kotlin Web Mercator (EPSG:3857) Slippy Map tile math & download size estimator.
 * Deterministic and directly unit-testable on the JVM without Android dependencies.
 */
object OfflineMapTileMath {
    const val MAX_TILES_PER_REGION = 420
    const val AVG_RASTER_TILE_BYTES = 22_500L // ~22 KB average CARTO/OSM PNG tile
    const val MIN_VALID_LAT = -85.0511
    const val MAX_VALID_LAT = 85.0511

    fun clampLat(lat: Double): Double = lat.coerceIn(MIN_VALID_LAT, MAX_VALID_LAT)
    fun clampLng(lng: Double): Double = lng.coerceIn(-180.0, 180.0)

    fun latLngToTileX(lng: Double, zoom: Int): Int {
        val n = 1 shl zoom
        val clamped = clampLng(lng)
        val raw = floor((clamped + 180.0) / 360.0 * n).toInt()
        return raw.coerceIn(0, n - 1)
    }

    fun latLngToTileY(lat: Double, zoom: Int): Int {
        val n = 1 shl zoom
        val latRad = Math.toRadians(clampLat(lat))
        val raw = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
        return raw.coerceIn(0, n - 1)
    }

    fun latLngToTileXFraction(lng: Double, zoom: Int): Double {
        val n = 1 shl zoom
        return (clampLng(lng) + 180.0) / 360.0 * n
    }

    fun latLngToTileYFraction(lat: Double, zoom: Int): Double {
        val n = 1 shl zoom
        val latRad = Math.toRadians(clampLat(lat))
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    }

    fun tileXToLng(x: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        return x / n * 360.0 - 180.0
    }

    fun tileYToLat(y: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        val rad = atan(sinh(PI * (1.0 - 2.0 * y / n)))
        return Math.toDegrees(rad)
    }

    /**
     * Builds a geographic bounding box of [radiusKm] around a center coordinate.
     */
    fun boundsAroundPoint(centerLat: Double, centerLng: Double, radiusKm: Double): MapBounds {
        val safeRadius = radiusKm.coerceIn(1.0, 45.0)
        val safeLat = clampLat(centerLat)
        val latDelta = safeRadius / 111.32
        val cosLat = max(0.2, cos(Math.toRadians(safeLat)))
        val lngDelta = safeRadius / (111.32 * cosLat)
        return MapBounds(
            minLat = clampLat(safeLat - latDelta),
            maxLat = clampLat(safeLat + latDelta),
            minLng = clampLng(centerLng - lngDelta),
            maxLng = clampLng(centerLng + lngDelta)
        )
    }

    /**
     * Enumerates Slippy Map tiles covering [bounds] across zoom levels while respecting
     * tile server usage etiquette via [maxTileCap]. Automatically scales down maxZoom
     * if the requested box is wide (e.g. a full district/state) so downloads remain fast
     * and polite to public tile servers.
     */
    fun planTileDownload(
        bounds: MapBounds,
        requestedMinZoom: Int = 11,
        requestedMaxZoom: Int = 14,
        maxTileCap: Int = MAX_TILES_PER_REGION
    ): TileDownloadPlan {
        val minZ = requestedMinZoom.coerceIn(6, 15)
        var maxZ = requestedMaxZoom.coerceIn(minZ, 15)
        val normalizedBounds = MapBounds(
            minLat = min(bounds.minLat, bounds.maxLat),
            maxLat = max(bounds.minLat, bounds.maxLat),
            minLng = min(bounds.minLng, bounds.maxLng),
            maxLng = max(bounds.minLng, bounds.maxLng)
        )

        var capped = false
        while (maxZ > minZ && countTiles(normalizedBounds, minZ, maxZ) > maxTileCap) {
            maxZ--
            capped = true
        }

        val tiles = ArrayList<TileCoordinate>()
        for (z in minZ..maxZ) {
            val xStart = latLngToTileX(normalizedBounds.minLng, z)
            val xEnd = latLngToTileX(normalizedBounds.maxLng, z)
            val yStart = latLngToTileY(normalizedBounds.maxLat, z)
            val yEnd = latLngToTileY(normalizedBounds.minLat, z)
            for (x in min(xStart, xEnd)..max(xStart, xEnd)) {
                for (y in min(yStart, yEnd)..max(yStart, yEnd)) {
                    if (tiles.size >= maxTileCap) {
                        capped = true
                        break
                    }
                    tiles.add(TileCoordinate(z, x, y))
                }
                if (tiles.size >= maxTileCap) break
            }
            if (tiles.size >= maxTileCap) break
        }

        return TileDownloadPlan(
            tiles = tiles,
            effectiveMinZoom = minZ,
            effectiveMaxZoom = maxZ,
            estimatedBytes = tiles.size * AVG_RASTER_TILE_BYTES,
            capped = capped
        )
    }

    fun countTiles(bounds: MapBounds, minZoom: Int, maxZoom: Int): Long {
        var total = 0L
        for (z in minZoom..maxZoom) {
            val xStart = latLngToTileX(bounds.minLng, z)
            val xEnd = latLngToTileX(bounds.maxLng, z)
            val yStart = latLngToTileY(bounds.maxLat, z)
            val yEnd = latLngToTileY(bounds.minLat, z)
            val width = (max(xStart, xEnd) - min(xStart, xEnd) + 1).toLong()
            val height = (max(yStart, yEnd) - min(yStart, yEnd) + 1).toLong()
            total += width * height
        }
        return total
    }

    fun formatBytes(bytes: Long): String {
        val safe = max(0L, bytes)
        return when {
            safe >= 1_073_741_824L -> String.format(Locale.US, "%.2f GB", safe / 1_073_741_824.0)
            safe >= 1_048_576L -> String.format(Locale.US, "%.1f MB", safe / 1_048_576.0)
            safe >= 1024L -> String.format(Locale.US, "%.0f KB", safe / 1024.0)
            else -> "$safe B"
        }
    }

    fun slugRegionId(rawName: String, lat: Double, lng: Double): String {
        val clean = rawName.lowercase(Locale.US)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "region" }
        val latCode = ((lat * 100).toInt()).toString().replace("-", "m")
        val lngCode = ((lng * 100).toInt()).toString().replace("-", "m")
        return "${clean}_${latCode}_${lngCode}"
    }
}

/**
 * Curated offline-searchable directory of Indian cities, districts, and metropolitan corridors.
 * Works immediately without internet; supplemented by live OpenStreetMap Nominatim search when online.
 */
object OfflineMapCatalog {
    val presetRegions: List<OfflineMapCandidate> = listOf(
        OfflineMapCandidate(
            regionId = "gandhinagar_gujarat",
            name = "Gandhinagar Core & Infocity",
            stateOrDistrict = "Gujarat · Gandhinagar District",
            bounds = OfflineMapTileMath.boundsAroundPoint(23.2156, 72.6369, 6.0)
        ),
        OfflineMapCandidate(
            regionId = "ahmedabad_gujarat",
            name = "Ahmedabad Central & SG Highway",
            stateOrDistrict = "Gujarat · Ahmedabad District",
            bounds = OfflineMapTileMath.boundsAroundPoint(23.0225, 72.5714, 7.5)
        ),
        OfflineMapCandidate(
            regionId = "new_delhi_ncr",
            name = "New Delhi & Connaught Place",
            stateOrDistrict = "Delhi · National Capital Territory",
            bounds = OfflineMapTileMath.boundsAroundPoint(28.6139, 77.2090, 7.0)
        ),
        OfflineMapCandidate(
            regionId = "mumbai_maharashtra",
            name = "Mumbai South & Bandra Corridor",
            stateOrDistrict = "Maharashtra · Mumbai District",
            bounds = OfflineMapTileMath.boundsAroundPoint(19.0760, 72.8777, 7.0)
        ),
        OfflineMapCandidate(
            regionId = "bengaluru_karnataka",
            name = "Bengaluru MG Road & Koramangala",
            stateOrDistrict = "Karnataka · Bengaluru Urban",
            bounds = OfflineMapTileMath.boundsAroundPoint(12.9716, 77.5946, 7.0)
        ),
        OfflineMapCandidate(
            regionId = "pune_maharashtra",
            name = "Pune Shivajinagar & Hinjewadi",
            stateOrDistrict = "Maharashtra · Pune District",
            bounds = OfflineMapTileMath.boundsAroundPoint(18.5204, 73.8567, 6.5)
        ),
        OfflineMapCandidate(
            regionId = "hyderabad_telangana",
            name = "Hyderabad HITEC City & Banjara Hills",
            stateOrDistrict = "Telangana · Hyderabad District",
            bounds = OfflineMapTileMath.boundsAroundPoint(17.3850, 78.4867, 7.0)
        ),
        OfflineMapCandidate(
            regionId = "chennai_tamilnadu",
            name = "Chennai Central & Adyar",
            stateOrDistrict = "Tamil Nadu · Chennai District",
            bounds = OfflineMapTileMath.boundsAroundPoint(13.0827, 80.2707, 6.5)
        ),
        OfflineMapCandidate(
            regionId = "kolkata_westbengal",
            name = "Kolkata Park Street & Salt Lake",
            stateOrDistrict = "West Bengal · Kolkata District",
            bounds = OfflineMapTileMath.boundsAroundPoint(22.5726, 88.3639, 6.5)
        ),
        OfflineMapCandidate(
            regionId = "jaipur_rajasthan",
            name = "Jaipur Pink City & Malviya Nagar",
            stateOrDistrict = "Rajasthan · Jaipur District",
            bounds = OfflineMapTileMath.boundsAroundPoint(26.9124, 75.7873, 6.5)
        ),
        OfflineMapCandidate(
            regionId = "surat_gujarat",
            name = "Surat Vesu & Adajan",
            stateOrDistrict = "Gujarat · Surat District",
            bounds = OfflineMapTileMath.boundsAroundPoint(21.1702, 72.8311, 6.0)
        ),
        OfflineMapCandidate(
            regionId = "vadodara_gujarat",
            name = "Vadodara Alkapuri & Sayajigunj",
            stateOrDistrict = "Gujarat · Vadodara District",
            bounds = OfflineMapTileMath.boundsAroundPoint(22.3072, 73.1812, 6.0)
        ),
        OfflineMapCandidate(
            regionId = "chandigarh_ut",
            name = "Chandigarh Sector 17 & Mohali",
            stateOrDistrict = "Chandigarh · Union Territory",
            bounds = OfflineMapTileMath.boundsAroundPoint(30.7333, 76.7794, 6.0)
        ),
        OfflineMapCandidate(
            regionId = "lucknow_up",
            name = "Lucknow Hazratganj & Gomti Nagar",
            stateOrDistrict = "Uttar Pradesh · Lucknow District",
            bounds = OfflineMapTileMath.boundsAroundPoint(26.8467, 80.9462, 6.0)
        ),
        OfflineMapCandidate(
            regionId = "kochi_kerala",
            name = "Kochi Ernakulam & Infopark",
            stateOrDistrict = "Kerala · Ernakulam District",
            bounds = OfflineMapTileMath.boundsAroundPoint(9.9312, 76.2673, 6.0)
        )
    )

    fun searchOffline(query: String): List<OfflineMapCandidate> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return presetRegions
        return presetRegions.filter { candidate ->
            candidate.name.contains(trimmed, ignoreCase = true) ||
                candidate.stateOrDistrict.contains(trimmed, ignoreCase = true) ||
                candidate.regionId.contains(trimmed, ignoreCase = true)
        }
    }
}
