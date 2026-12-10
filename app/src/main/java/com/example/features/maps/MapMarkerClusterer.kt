package com.example.features.maps

import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.VolunteerProfile
import kotlin.math.PI
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.sinh
import kotlin.math.tan

sealed interface MapItemPayload {
    val id: String
    val latitude: Double
    val longitude: Double
    val urgencyRank: Int

    data class ActiveSos(val event: EmergencyEventRecord) : MapItemPayload {
        override val id: String = "sos_${event.incidentId.ifBlank { event.id }}"
        override val latitude: Double = event.location.latitude
        override val longitude: Double = event.location.longitude
        override val urgencyRank: Int = 5
    }

    data class Incident(val report: CommunityReport) : MapItemPayload {
        override val id: String = "rep_${report.id}"
        override val latitude: Double = report.latitude
        override val longitude: Double = report.longitude
        override val urgencyRank: Int = when {
            report.category.equals("SAFE_HAVEN", ignoreCase = true) -> 2
            report.status.equals("REVIEWED", ignoreCase = true) -> 3
            else -> 4
        }
    }

    data class Place(val item: RealPlaceItem) : MapItemPayload {
        override val id: String = "place_${item.id}"
        override val latitude: Double = item.latitude
        override val longitude: Double = item.longitude
        override val urgencyRank: Int = 1
    }

    data class LiveShare(val share: LiveLocationShare) : MapItemPayload {
        override val id: String = "share_${share.id}"
        override val latitude: Double = share.latitude
        override val longitude: Double = share.longitude
        override val urgencyRank: Int = 3
    }

    data class Volunteer(val profile: VolunteerProfile) : MapItemPayload {
        override val id: String = "vol_${profile.id}"
        override val latitude: Double = profile.latitude
        override val longitude: Double = profile.longitude
        override val urgencyRank: Int = 1
    }
}

data class MapCluster(
    val id: String,
    val centerLat: Double,
    val centerLng: Double,
    val items: List<MapItemPayload>
) {
    val isCluster: Boolean get() = items.size > 1
    val count: Int get() = items.size
    val dominantUrgency: Int get() = items.maxOfOrNull { it.urgencyRank } ?: 1
}

/**
 * Pure deterministic Web Mercator marker clusterer.
 * Groups nearby markers into screen-space clusters based on the active zoom level,
 * expands clusters naturally as the user zooms in, and prevents overlapping pins
 * even when multiple incidents share identical coordinates.
 */
object MapMarkerClusterer {

    fun clusterItems(
        items: List<MapItemPayload>,
        zoom: Float,
        tileSizePx: Float = 512f,
        clusterRadiusPx: Float = 54f
    ): List<MapCluster> {
        if (items.isEmpty()) return emptyList()

        // Even at max zoom, keep a tight 18px radius so identical-coordinate incidents bundle cleanly
        val effectiveRadius = if (zoom >= 17.0f) 18f else clusterRadiusPx
        val totalWorldPx = tileSizePx * 2.0.pow(zoom.toDouble())
        val radiusSq = (effectiveRadius * effectiveRadius).toDouble()

        val projected = items.mapNotNull { item ->
            if (!RealMapEngine.isUsableRealCoordinate(item.latitude, item.longitude)) {
                null
            } else {
                val wx = lngToWorldX(item.longitude, totalWorldPx)
                val wy = latToWorldY(item.latitude, totalWorldPx)
                ProjectedItem(item, wx, wy)
            }
        }

        // Prioritize higher-urgency items as cluster anchors
        val sorted = projected.sortedByDescending { it.item.urgencyRank }
        val visited = BooleanArray(sorted.size)
        val clusters = ArrayList<MapCluster>(sorted.size)

        for (i in sorted.indices) {
            if (visited[i]) continue
            visited[i] = true
            val anchor = sorted[i]
            val members = ArrayList<MapItemPayload>()
            members += anchor.item
            var sumLat = anchor.item.latitude
            var sumLng = anchor.item.longitude

            for (j in (i + 1) until sorted.size) {
                if (visited[j]) continue
                val candidate = sorted[j]
                val dx = candidate.worldX - anchor.worldX
                val dy = candidate.worldY - anchor.worldY
                if ((dx * dx + dy * dy) <= radiusSq) {
                    visited[j] = true
                    members += candidate.item
                    sumLat += candidate.item.latitude
                    sumLng += candidate.item.longitude
                }
            }

            val avgLat = sumLat / members.size
            val avgLng = sumLng / members.size
            val clusterId = if (members.size == 1) {
                members.first().id
            } else {
                "cluster_${anchor.item.id}_${members.size}_${floor(zoom).toInt()}"
            }
            clusters += MapCluster(
                id = clusterId,
                centerLat = avgLat,
                centerLng = avgLng,
                items = members
            )
        }
        return clusters
    }

    /**
     * Checks whether at least one heat point falls inside or near the visible viewport bounds.
     */
    fun countVisibleHeatPoints(
        heatPoints: List<CrimeHeatPoint>,
        centerLat: Double,
        centerLng: Double,
        zoom: Float,
        viewportWidthPx: Float,
        viewportHeightPx: Float,
        tileSizePx: Float = 512f
    ): Int {
        if (heatPoints.isEmpty()) return 0
        if (viewportWidthPx <= 0f || viewportHeightPx <= 0f) return heatPoints.size
        val totalWorldPx = tileSizePx * 2.0.pow(zoom.toDouble())
        val cx = lngToWorldX(centerLng, totalWorldPx)
        val cy = latToWorldY(centerLat, totalWorldPx)
        val halfW = viewportWidthPx / 2.0 + 80.0
        val halfH = viewportHeightPx / 2.0 + 80.0
        return heatPoints.count { pt ->
            val px = lngToWorldX(pt.longitude, totalWorldPx)
            val py = latToWorldY(pt.latitude, totalWorldPx)
            kotlin.math.abs(px - cx) <= halfW && kotlin.math.abs(py - cy) <= halfH
        }
    }

    private fun lngToWorldX(lng: Double, totalWorldPx: Double): Double {
        return ((lng + 180.0) / 360.0) * totalWorldPx
    }

    private fun latToWorldY(lat: Double, totalWorldPx: Double): Double {
        val clamped = lat.coerceIn(-85.05112878, 85.05112878)
        val rad = Math.toRadians(clamped)
        val merc = ln(tan(PI / 4.0 + rad / 2.0))
        return (1.0 - merc / PI) / 2.0 * totalWorldPx
    }

    private data class ProjectedItem(
        val item: MapItemPayload,
        val worldX: Double,
        val worldY: Double
    )
}
