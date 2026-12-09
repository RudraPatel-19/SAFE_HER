package com.example.features.maps

import com.safeher.shared.tracking.SharedMapBounds
import com.safeher.shared.tracking.SharedOfflineMapCatalog
import com.safeher.shared.tracking.SharedOfflineMapCandidate
import com.safeher.shared.tracking.SharedOfflineMapMath
import com.safeher.shared.tracking.SharedTileCoordinate
import com.safeher.shared.tracking.SharedTileDownloadPlan

typealias MapBounds = SharedMapBounds
typealias TileCoordinate = SharedTileCoordinate
typealias TileDownloadPlan = SharedTileDownloadPlan
typealias OfflineMapCandidate = SharedOfflineMapCandidate

/**
 * Android facade delegating Web Mercator tile math & download planning to the KMP :shared module.
 */
object OfflineMapTileMath {
    const val MAX_TILES_PER_REGION = SharedOfflineMapMath.MAX_TILES_PER_REGION
    const val AVG_RASTER_TILE_BYTES = SharedOfflineMapMath.AVG_RASTER_TILE_BYTES
    const val MIN_VALID_LAT = SharedOfflineMapMath.MIN_VALID_LAT
    const val MAX_VALID_LAT = SharedOfflineMapMath.MAX_VALID_LAT

    fun clampLat(lat: Double): Double = SharedOfflineMapMath.clampLat(lat)
    fun clampLng(lng: Double): Double = SharedOfflineMapMath.clampLng(lng)
    fun latLngToTileX(lng: Double, zoom: Int): Int = SharedOfflineMapMath.latLngToTileX(lng, zoom)
    fun latLngToTileY(lat: Double, zoom: Int): Int = SharedOfflineMapMath.latLngToTileY(lat, zoom)
    fun latLngToTileXFraction(lng: Double, zoom: Int): Double = SharedOfflineMapMath.latLngToTileXFraction(lng, zoom)
    fun latLngToTileYFraction(lat: Double, zoom: Int): Double = SharedOfflineMapMath.latLngToTileYFraction(lat, zoom)
    fun tileXToLng(x: Double, zoom: Int): Double = SharedOfflineMapMath.tileXToLng(x, zoom)
    fun tileYToLat(y: Double, zoom: Int): Double = SharedOfflineMapMath.tileYToLat(y, zoom)

    fun boundsAroundPoint(centerLat: Double, centerLng: Double, radiusKm: Double): MapBounds =
        SharedOfflineMapMath.boundsAroundPoint(centerLat, centerLng, radiusKm)

    fun planTileDownload(
        bounds: MapBounds,
        requestedMinZoom: Int = 11,
        requestedMaxZoom: Int = 14,
        maxTileCap: Int = MAX_TILES_PER_REGION
    ): TileDownloadPlan =
        SharedOfflineMapMath.planTileDownload(bounds, requestedMinZoom, requestedMaxZoom, maxTileCap)

    fun countTiles(bounds: MapBounds, minZoom: Int, maxZoom: Int): Long =
        SharedOfflineMapMath.countTiles(bounds, minZoom, maxZoom)

    fun formatBytes(bytes: Long): String = SharedOfflineMapMath.formatBytes(bytes)

    fun slugRegionId(rawName: String, lat: Double, lng: Double): String =
        SharedOfflineMapMath.slugRegionId(rawName, lat, lng)
}

/**
 * Android facade delegating curated offline region search to the KMP :shared catalog.
 */
object OfflineMapCatalog {
    val presetRegions: List<OfflineMapCandidate>
        get() = SharedOfflineMapCatalog.presetRegions

    fun searchOffline(query: String): List<OfflineMapCandidate> =
        SharedOfflineMapCatalog.searchOffline(query)
}
