package com.safeher.shared.tracking

import com.safeher.shared.core.formatFixedDecimal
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

data class SharedMapBounds(
    val minLat: Double,
    val maxLat: Double,
    val minLng: Double,
    val maxLng: Double
) {
    val centerLat: Double get() = (minLat + maxLat) / 2.0
    val centerLng: Double get() = (minLng + maxLng) / 2.0

    fun contains(lat: Double, lng: Double): Boolean =
        lat in minLat..maxLat && lng in minLng..maxLng
}

data class SharedTileCoordinate(
    val z: Int,
    val x: Int,
    val y: Int
)

data class SharedTileDownloadPlan(
    val tiles: List<SharedTileCoordinate>,
    val effectiveMinZoom: Int,
    val effectiveMaxZoom: Int,
    val estimatedBytes: Long,
    val capped: Boolean
)

data class SharedOfflineMapCandidate(
    val regionId: String,
    val name: String,
    val stateOrDistrict: String,
    val bounds: SharedMapBounds,
    val minZoom: Int = 11,
    val maxZoom: Int = 14,
    val sourceLabel: String = "Offline Catalog"
)

/**
 * Pure Kotlin Multiplatform Web Mercator (EPSG:3857) tile math & download planner.
 */
object SharedOfflineMapMath {
    const val MAX_TILES_PER_REGION = 420
    const val AVG_RASTER_TILE_BYTES = 22_500L
    const val MIN_VALID_LAT = -85.0511
    const val MAX_VALID_LAT = 85.0511

    private fun degreesToRadians(deg: Double): Double = deg * PI / 180.0
    private fun radiansToDegrees(rad: Double): Double = rad * 180.0 / PI

    fun clampLat(lat: Double): Double = lat.coerceIn(MIN_VALID_LAT, MAX_VALID_LAT)
    fun clampLng(lng: Double): Double = lng.coerceIn(-180.0, 180.0)

    fun latLngToTileX(lng: Double, zoom: Int): Int {
        val n = 1 shl zoom
        val raw = floor((clampLng(lng) + 180.0) / 360.0 * n).toInt()
        return raw.coerceIn(0, n - 1)
    }

    fun latLngToTileY(lat: Double, zoom: Int): Int {
        val n = 1 shl zoom
        val latRad = degreesToRadians(clampLat(lat))
        val raw = floor((1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n).toInt()
        return raw.coerceIn(0, n - 1)
    }

    fun latLngToTileXFraction(lng: Double, zoom: Int): Double {
        val n = 1 shl zoom
        return (clampLng(lng) + 180.0) / 360.0 * n
    }

    fun latLngToTileYFraction(lat: Double, zoom: Int): Double {
        val n = 1 shl zoom
        val latRad = degreesToRadians(clampLat(lat))
        return (1.0 - ln(tan(latRad) + 1.0 / cos(latRad)) / PI) / 2.0 * n
    }

    fun tileXToLng(x: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        return x / n * 360.0 - 180.0
    }

    fun tileYToLat(y: Double, zoom: Int): Double {
        val n = 2.0.pow(zoom.toDouble())
        val rad = atan(sinh(PI * (1.0 - 2.0 * y / n)))
        return radiansToDegrees(rad)
    }

    fun boundsAroundPoint(centerLat: Double, centerLng: Double, radiusKm: Double): SharedMapBounds {
        val safeRadius = radiusKm.coerceIn(1.0, 45.0)
        val safeLat = clampLat(centerLat)
        val latDelta = safeRadius / 111.32
        val cosLat = max(0.2, cos(degreesToRadians(safeLat)))
        val lngDelta = safeRadius / (111.32 * cosLat)
        return SharedMapBounds(
            minLat = clampLat(safeLat - latDelta),
            maxLat = clampLat(safeLat + latDelta),
            minLng = clampLng(centerLng - lngDelta),
            maxLng = clampLng(centerLng + lngDelta)
        )
    }

    fun countTiles(bounds: SharedMapBounds, minZoom: Int, maxZoom: Int): Long {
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

    fun planTileDownload(
        bounds: SharedMapBounds,
        requestedMinZoom: Int = 11,
        requestedMaxZoom: Int = 14,
        maxTileCap: Int = MAX_TILES_PER_REGION
    ): SharedTileDownloadPlan {
        val minZ = requestedMinZoom.coerceIn(6, 15)
        var maxZ = requestedMaxZoom.coerceIn(minZ, 15)
        val normalizedBounds = SharedMapBounds(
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

        val tiles = ArrayList<SharedTileCoordinate>()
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
                    tiles.add(SharedTileCoordinate(z, x, y))
                }
                if (tiles.size >= maxTileCap) break
            }
            if (tiles.size >= maxTileCap) break
        }

        return SharedTileDownloadPlan(
            tiles = tiles,
            effectiveMinZoom = minZ,
            effectiveMaxZoom = maxZ,
            estimatedBytes = tiles.size * AVG_RASTER_TILE_BYTES,
            capped = capped
        )
    }

    fun formatBytes(bytes: Long): String {
        val safe = max(0L, bytes)
        return when {
            safe >= 1_073_741_824L -> "${formatFixedDecimal(safe / 1_073_741_824.0, 2)} GB"
            safe >= 1_048_576L -> "${formatFixedDecimal(safe / 1_048_576.0, 1)} MB"
            safe >= 1024L -> "${formatFixedDecimal(safe / 1024.0, 0)} KB"
            else -> "$safe B"
        }
    }

    fun slugRegionId(rawName: String, lat: Double, lng: Double): String {
        val clean = rawName.lowercase()
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(36)
            .ifBlank { "region" }
        val latCode = ((lat * 100).toInt()).toString().replace("-", "m")
        val lngCode = ((lng * 100).toInt()).toString().replace("-", "m")
        return "${clean}_${latCode}_${lngCode}"
    }

    /**
     * Real Haversine great-circle distance in meters between two WGS84 coordinates.
     */
    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val earthRadiusMeters = 6_371_000.0
        val dLat = degreesToRadians(lat2 - lat1)
        val dLng = degreesToRadians(lng2 - lng1)
        val a = kotlin.math.sin(dLat / 2.0) * kotlin.math.sin(dLat / 2.0) +
            cos(degreesToRadians(lat1)) * cos(degreesToRadians(lat2)) *
            kotlin.math.sin(dLng / 2.0) * kotlin.math.sin(dLng / 2.0)
        val c = 2.0 * kotlin.math.atan2(kotlin.math.sqrt(a), kotlin.math.sqrt(max(0.0, 1.0 - a)))
        return earthRadiusMeters * c
    }

    /**
     * Computes minimum distance (in meters) from a GPS point to a polyline of (lat, lng) pairs,
     * plus approximate route progress fraction (0.0..1.0) along the polyline.
     */
    fun routeProgressAndDeviation(
        currentLat: Double,
        currentLng: Double,
        polyline: List<Pair<Double, Double>>
    ): Pair<Double, Double> {
        if (polyline.isEmpty()) return 0.0 to 0.0
        if (polyline.size == 1) {
            return 0.0 to haversineMeters(currentLat, currentLng, polyline[0].first, polyline[0].second)
        }
        var totalMeters = 0.0
        val cumulative = DoubleArray(polyline.size)
        for (i in 1 until polyline.size) {
            totalMeters += haversineMeters(
                polyline[i - 1].first, polyline[i - 1].second,
                polyline[i].first, polyline[i].second
            )
            cumulative[i] = totalMeters
        }
        var minDist = Double.POSITIVE_INFINITY
        var closestIndex = 0
        for (i in polyline.indices) {
            val d = haversineMeters(currentLat, currentLng, polyline[i].first, polyline[i].second)
            if (d < minDist) {
                minDist = d
                closestIndex = i
            }
        }
        val progress = if (totalMeters > 1.0) (cumulative[closestIndex] / totalMeters).coerceIn(0.0, 1.0) else 0.0
        return progress to minDist
    }
}

object SharedOfflineMapCatalog {
    val presetRegions: List<SharedOfflineMapCandidate> = listOf(
        SharedOfflineMapCandidate(
            regionId = "gandhinagar_gujarat",
            name = "Gandhinagar Core & Infocity",
            stateOrDistrict = "Gujarat · Gandhinagar District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(23.2156, 72.6369, 6.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "ahmedabad_gujarat",
            name = "Ahmedabad Central & SG Highway",
            stateOrDistrict = "Gujarat · Ahmedabad District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(23.0225, 72.5714, 7.5)
        ),
        SharedOfflineMapCandidate(
            regionId = "new_delhi_ncr",
            name = "New Delhi & Connaught Place",
            stateOrDistrict = "Delhi · National Capital Territory",
            bounds = SharedOfflineMapMath.boundsAroundPoint(28.6139, 77.2090, 7.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "mumbai_maharashtra",
            name = "Mumbai South & Bandra Corridor",
            stateOrDistrict = "Maharashtra · Mumbai District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(19.0760, 72.8777, 7.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "bengaluru_karnataka",
            name = "Bengaluru MG Road & Koramangala",
            stateOrDistrict = "Karnataka · Bengaluru Urban",
            bounds = SharedOfflineMapMath.boundsAroundPoint(12.9716, 77.5946, 7.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "pune_maharashtra",
            name = "Pune Shivajinagar & Hinjewadi",
            stateOrDistrict = "Maharashtra · Pune District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(18.5204, 73.8567, 6.5)
        ),
        SharedOfflineMapCandidate(
            regionId = "hyderabad_telangana",
            name = "Hyderabad HITEC City & Banjara Hills",
            stateOrDistrict = "Telangana · Hyderabad District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(17.3850, 78.4867, 7.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "chennai_tamilnadu",
            name = "Chennai Central & Adyar",
            stateOrDistrict = "Tamil Nadu · Chennai District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(13.0827, 80.2707, 6.5)
        ),
        SharedOfflineMapCandidate(
            regionId = "kolkata_westbengal",
            name = "Kolkata Park Street & Salt Lake",
            stateOrDistrict = "West Bengal · Kolkata District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(22.5726, 88.3639, 6.5)
        ),
        SharedOfflineMapCandidate(
            regionId = "jaipur_rajasthan",
            name = "Jaipur Pink City & Malviya Nagar",
            stateOrDistrict = "Rajasthan · Jaipur District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(26.9124, 75.7873, 6.5)
        ),
        SharedOfflineMapCandidate(
            regionId = "surat_gujarat",
            name = "Surat Vesu & Adajan",
            stateOrDistrict = "Gujarat · Surat District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(21.1702, 72.8311, 6.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "vadodara_gujarat",
            name = "Vadodara Alkapuri & Sayajigunj",
            stateOrDistrict = "Gujarat · Vadodara District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(22.3072, 73.1812, 6.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "chandigarh_ut",
            name = "Chandigarh Sector 17 & Mohali",
            stateOrDistrict = "Chandigarh · Union Territory",
            bounds = SharedOfflineMapMath.boundsAroundPoint(30.7333, 76.7794, 6.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "lucknow_up",
            name = "Lucknow Hazratganj & Gomti Nagar",
            stateOrDistrict = "Uttar Pradesh · Lucknow District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(26.8467, 80.9462, 6.0)
        ),
        SharedOfflineMapCandidate(
            regionId = "kochi_kerala",
            name = "Kochi Ernakulam & Infopark",
            stateOrDistrict = "Kerala · Ernakulam District",
            bounds = SharedOfflineMapMath.boundsAroundPoint(9.9312, 76.2673, 6.0)
        )
    )

    fun searchOffline(query: String): List<SharedOfflineMapCandidate> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return presetRegions
        return presetRegions.filter { candidate ->
            candidate.name.contains(trimmed, ignoreCase = true) ||
                candidate.stateOrDistrict.contains(trimmed, ignoreCase = true) ||
                candidate.regionId.contains(trimmed, ignoreCase = true)
        }
    }
}
