package com.example.features.maps

import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.SafetyAreaRecord
import com.example.data.cloud.VerifiedSafePlaceRecord
import java.util.Locale
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

enum class SafetyZoneRiskLevel(val displayLabel: String) {
    SAFER("Safer Area"),
    MODERATE_RISK("Moderate Risk"),
    HIGHER_RISK("Higher Reported Risk"),
    INSUFFICIENT_DATA("Insufficient Safety Data")
}

enum class DataConfidenceLevel(val displayLabel: String) {
    HIGH("High Confidence"),
    MEDIUM("Medium Confidence"),
    LOW("Low Confidence"),
    INSUFFICIENT("Insufficient Data")
}

data class SafetyZoneArea(
    val id: String,
    val name: String,
    val centerLat: Double,
    val centerLng: Double,
    val radiusMeters: Double,
    val safetyScore: Int?, // Strictly null when riskLevel == INSUFFICIENT_DATA (never fabricated)
    val riskLevel: SafetyZoneRiskLevel,
    val confidence: DataConfidenceLevel,
    val recentReports: List<CommunityReport>,
    val activeSosCount: Int,
    val availableServices: List<RealPlaceItem>,
    val lastUpdatedAtMs: Long?,
    val isOutdated: Boolean,
    val isOfflineCached: Boolean,
    val signalCount: Int,
    val summaryReason: String,
    val sourceLabel: String
)

data class RouteRiskPoint(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val label: String,
    val severity: String, // HIGH | MEDIUM | LOW
    val reason: String
)

data class RouteComparisonSummary(
    val safestRoute: RealRouteResult,
    val shortestRoute: RealRouteResult,
    val sameRoute: Boolean,
    val extraMinutesForSafest: Int,
    val extraKmForSafest: Double,
    val hazardsAvoided: Int,
    val headline: String
)

object MapsKeyValidator {
    private val PLACEHOLDERS = setOf(
        "",
        "YOUR_MAPS_API_KEY",
        "MAPS_API_KEY",
        "MAPS_API_KEY_DEFAULT_VALUE",
        "REPLACE_ME",
        "CHANGEME",
        "NONE",
        "NULL",
        "TODO"
    )

    fun isUsableGoogleMapsKey(rawKey: String?): Boolean {
        val clean = rawKey?.trim().orEmpty()
        if (clean.length < 20) return false
        return clean.uppercase(Locale.US) !in PLACEHOLDERS
    }
}

/**
 * Pure-Kotlin, zero-fabrication Safety Zone Classification & Route Risk Analysis Engine.
 *
 * Core Safety Integrity Guarantees:
 * 1. An area with zero reported incidents and zero verified positive safety evidence is ALWAYS
 *    classified as [SafetyZoneRiskLevel.INSUFFICIENT_DATA] (grey overlay) with `safetyScore = null`.
 *    It is NEVER classified as safe solely because no incidents were reported.
 * 2. Unverified community safe-haven claims (`status != REVIEWED`) are never counted as verified
 *    safe zones.
 * 3. Every safety score, confidence level, and freshness state is deterministically derived from
 *    genuine Firestore `safety_areas`, `verified_safe_places`, `community_reports`, active
 *    `emergency_events`, and real emergency facility lookups.
 */
object SafetyZoneEngine {

    const val STALE_CACHE_THRESHOLD_MS: Long = 24L * 60L * 60L * 1000L
    const val RECENT_REPORT_WINDOW_MS: Long = 30L * 24L * 60L * 60L * 1000L

    private val VERIFIED_SERVICE_TYPES = setOf(
        "POLICE",
        "HOSPITAL",
        "FIRE_STATION",
        "VERIFIED_SAFE_PLACE",
        "EMERGENCY_ASSISTANCE"
    )

    /**
     * Merges OpenStreetMap Overpass emergency facilities, Firestore `verified_safe_places`
     * (strictly `verified == true`), and moderator-reviewed `SAFE_HAVEN` reports into one
     * deduplicated list sorted by distance from `(originLat, originLng)`.
     */
    fun mergeNearbySafeLocations(
        originLat: Double,
        originLng: Double,
        osmPlaces: List<RealPlaceItem>,
        verifiedCloudPlaces: List<VerifiedSafePlaceRecord>,
        communityReports: List<CommunityReport>
    ): List<RealPlaceItem> {
        val hasOrigin = RealMapEngine.isUsableRealCoordinate(originLat, originLng)
        val merged = LinkedHashMap<String, RealPlaceItem>()

        fun keyFor(type: String, name: String, lat: Double, lng: Double): String {
            return "${type.uppercase(Locale.US)}_${name.trim().lowercase(Locale.US)}_${(lat * 1000).roundToInt()}_${(lng * 1000).roundToInt()}"
        }

        // 1. Firestore verified public safe places & emergency assistance centers (strictly verified == true)
        verifiedCloudPlaces.forEach { vp ->
            if (!vp.verified || !RealMapEngine.isUsableRealCoordinate(vp.latitude, vp.longitude)) return@forEach
            val dist = if (hasOrigin) RealMapEngine.haversineMeters(originLat, originLng, vp.latitude, vp.longitude) else 0.0
            val item = RealPlaceItem(
                id = "vsp_${vp.placeId.ifBlank { vp.id }}",
                name = vp.name.ifBlank { "Verified Safe Place" },
                type = vp.category.uppercase(Locale.US).ifBlank { "VERIFIED_SAFE_PLACE" },
                phone = vp.phone.trim(),
                address = vp.address.ifBlank { String.format(Locale.US, "%.4f, %.4f", vp.latitude, vp.longitude) },
                latitude = vp.latitude,
                longitude = vp.longitude,
                distanceMeters = dist,
                etaMinutes = RealMapEngine.estimateWalkingEtaMinutes(dist),
                open24x7 = vp.open24x7,
                verifiedSource = true
            )
            merged[keyFor(item.type, item.name, item.latitude, item.longitude)] = item
        }

        // 2. Moderator-reviewed SAFE_HAVEN reports (never unverified OPEN reports)
        communityReports.forEach { rep ->
            if (rep.category.equals("SAFE_HAVEN", ignoreCase = true) &&
                rep.status.equals("REVIEWED", ignoreCase = true) &&
                rep.hasRealCoordinates &&
                RealMapEngine.isUsableRealCoordinate(rep.latitude, rep.longitude)
            ) {
                val dist = if (hasOrigin) RealMapEngine.haversineMeters(originLat, originLng, rep.latitude, rep.longitude) else 0.0
                val item = RealPlaceItem(
                    id = "reviewed_haven_${rep.id}",
                    name = rep.locationLabel.ifBlank { "Verified Public Safe Place" },
                    type = "VERIFIED_SAFE_PLACE",
                    phone = "",
                    address = rep.description.take(120).ifBlank { String.format(Locale.US, "%.4f, %.4f", rep.latitude, rep.longitude) },
                    latitude = rep.latitude,
                    longitude = rep.longitude,
                    distanceMeters = dist,
                    etaMinutes = RealMapEngine.estimateWalkingEtaMinutes(dist),
                    open24x7 = true,
                    verifiedSource = true
                )
                merged.putIfAbsent(keyFor(item.type, item.name, item.latitude, item.longitude), item)
            }
        }

        // 3. Real OpenStreetMap emergency facilities (Police, Hospital, Fire, Emergency Assistance, Pharmacy)
        osmPlaces.forEach { place ->
            if (!RealMapEngine.isUsableRealCoordinate(place.latitude, place.longitude)) return@forEach
            val normalizedType = when (place.type.uppercase(Locale.US)) {
                "EMERGENCY_MEDICAL" -> "EMERGENCY_ASSISTANCE"
                else -> place.type.uppercase(Locale.US)
            }
            val dist = if (hasOrigin) RealMapEngine.haversineMeters(originLat, originLng, place.latitude, place.longitude) else place.distanceMeters
            val normalized = place.copy(
                type = normalizedType,
                distanceMeters = dist,
                etaMinutes = RealMapEngine.estimateWalkingEtaMinutes(dist),
                verifiedSource = normalizedType in VERIFIED_SERVICE_TYPES
            )
            merged.putIfAbsent(keyFor(normalized.type, normalized.name, normalized.latitude, normalized.longitude), normalized)
        }

        return merged.values.sortedBy { it.distanceMeters }
    }

    /**
     * Generates default nearby safety zone overlays around `(anchorLat, anchorLng)` so the map
     * immediately renders green / yellow-orange / red / grey safety zones without manual search.
     */
    fun computeSafetyZonesAround(
        anchorLat: Double,
        anchorLng: Double,
        safetyAreas: List<SafetyAreaRecord>,
        reports: List<CommunityReport>,
        activeEvents: List<EmergencyEventRecord>,
        safePlaces: List<RealPlaceItem>,
        placesLastUpdatedMs: Long?,
        isOfflineMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): List<SafetyZoneArea> {
        if (!RealMapEngine.isUsableRealCoordinate(anchorLat, anchorLng)) {
            return emptyList()
        }

        val zones = mutableListOf<SafetyZoneArea>()

        // 1. Include authoritative Firestore safety_areas within 8 km of current anchor
        safetyAreas.forEach { area ->
            if (!RealMapEngine.isUsableRealCoordinate(area.centerLat, area.centerLng)) return@forEach
            val dist = RealMapEngine.haversineMeters(anchorLat, anchorLng, area.centerLat, area.centerLng)
            if (dist <= 8_000.0) {
                zones += evaluateZone(
                    id = "fs_area_${area.areaId.ifBlank { area.id }}",
                    name = area.name.ifBlank { "Safety Zone" },
                    centerLat = area.centerLat,
                    centerLng = area.centerLng,
                    radiusMeters = area.radiusMeters.coerceIn(250.0, 2000.0),
                    firestoreArea = area,
                    reports = reports,
                    activeEvents = activeEvents,
                    safePlaces = safePlaces,
                    placesLastUpdatedMs = placesLastUpdatedMs,
                    isOfflineMode = isOfflineMode,
                    nowMs = nowMs
                )
            }
        }

        // 2. Build a clean 3x3 neighborhood spatial lattice around the user's location (~850m spacing)
        val latStep = 0.0076 // ~845 m
        val cosLat = cos(Math.toRadians(anchorLat)).coerceAtLeast(0.2)
        val lngStep = 0.0076 / cosLat
        val sectorNames = arrayOf(
            arrayOf("Northwest Sector", "North Sector", "Northeast Sector"),
            arrayOf("West Sector", "Your Immediate Area", "East Sector"),
            arrayOf("Southwest Sector", "South Sector", "Southeast Sector")
        )

        for (row in -1..1) {
            for (col in -1..1) {
                val zLat = anchorLat - row * latStep
                val zLng = anchorLng + col * lngStep
                if (!RealMapEngine.isUsableRealCoordinate(zLat, zLng)) continue
                val alreadyCovered = zones.any { existing ->
                    RealMapEngine.haversineMeters(existing.centerLat, existing.centerLng, zLat, zLng) < 420.0
                }
                if (alreadyCovered) continue

                val sectorLabel = sectorNames[row + 1][col + 1]
                zones += evaluateZone(
                    id = "grid_${row + 1}_${col + 1}_${(anchorLat * 100).roundToInt()}_${(anchorLng * 100).roundToInt()}",
                    name = sectorLabel,
                    centerLat = zLat,
                    centerLng = zLng,
                    radiusMeters = 410.0,
                    firestoreArea = null,
                    reports = reports,
                    activeEvents = activeEvents,
                    safePlaces = safePlaces,
                    placesLastUpdatedMs = placesLastUpdatedMs,
                    isOfflineMode = isOfflineMode,
                    nowMs = nowMs
                )
            }
        }

        // 3. Ensure any real incident or active SOS within 4 km outside existing zones gets its own zone
        val uncoveredPoints = buildList {
            activeEvents.forEach { ev ->
                if (ev.status.equals("ACTIVE", ignoreCase = true) &&
                    ev.location.available &&
                    RealMapEngine.isUsableRealCoordinate(ev.location.latitude, ev.location.longitude)
                ) {
                    add(Triple(ev.location.latitude, ev.location.longitude, ev.location.label.ifBlank { "Active SOS Area" }))
                }
            }
            reports.forEach { rep ->
                if (rep.hasRealCoordinates &&
                    !rep.status.equals("RESOLVED", ignoreCase = true) &&
                    RealMapEngine.isUsableRealCoordinate(rep.latitude, rep.longitude)
                ) {
                    add(Triple(rep.latitude, rep.longitude, rep.locationLabel.ifBlank { "Reported Area" }))
                }
            }
        }

        uncoveredPoints.forEachIndexed { idx, (lat, lng, label) ->
            if (RealMapEngine.haversineMeters(anchorLat, anchorLng, lat, lng) > 4_000.0) return@forEachIndexed
            val covered = zones.any { existing ->
                RealMapEngine.haversineMeters(existing.centerLat, existing.centerLng, lat, lng) <= existing.radiusMeters * 0.95
            }
            if (!covered) {
                zones += evaluateZone(
                    id = "event_zone_$idx",
                    name = label,
                    centerLat = lat,
                    centerLng = lng,
                    radiusMeters = 360.0,
                    firestoreArea = null,
                    reports = reports,
                    activeEvents = activeEvents,
                    safePlaces = safePlaces,
                    placesLastUpdatedMs = placesLastUpdatedMs,
                    isOfflineMode = isOfflineMode,
                    nowMs = nowMs
                )
            }
        }

        return zones
    }

    /**
     * Evaluates a tapped map coordinate: matches an existing zone if within its radius, or computes
     * an on-demand 500m area safety assessment centered at `(lat, lng)`.
     */
    fun inspectAreaAt(
        lat: Double,
        lng: Double,
        existingZones: List<SafetyZoneArea>,
        safetyAreas: List<SafetyAreaRecord>,
        reports: List<CommunityReport>,
        activeEvents: List<EmergencyEventRecord>,
        safePlaces: List<RealPlaceItem>,
        placesLastUpdatedMs: Long?,
        isOfflineMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): SafetyZoneArea {
        val matchingExisting = existingZones
            .map { zone -> zone to RealMapEngine.haversineMeters(lat, lng, zone.centerLat, zone.centerLng) }
            .filter { (zone, dist) -> dist <= zone.radiusMeters }
            .minByOrNull { it.second }
            ?.first

        if (matchingExisting != null) {
            return matchingExisting
        }

        val nearestFirestoreArea = safetyAreas
            .filter { RealMapEngine.isUsableRealCoordinate(it.centerLat, it.centerLng) }
            .map { area -> area to RealMapEngine.haversineMeters(lat, lng, area.centerLat, area.centerLng) }
            .filter { (area, dist) -> dist <= area.radiusMeters }
            .minByOrNull { it.second }
            ?.first

        return evaluateZone(
            id = "inspected_${(lat * 10000).roundToInt()}_${(lng * 10000).roundToInt()}",
            name = nearestFirestoreArea?.name?.ifBlank { null }
                ?: String.format(Locale.US, "Area %.4f, %.4f", lat, lng),
            centerLat = lat,
            centerLng = lng,
            radiusMeters = 500.0,
            firestoreArea = nearestFirestoreArea,
            reports = reports,
            activeEvents = activeEvents,
            safePlaces = safePlaces,
            placesLastUpdatedMs = placesLastUpdatedMs,
            isOfflineMode = isOfflineMode,
            nowMs = nowMs
        )
    }

    /**
     * Core deterministic evaluator for a single geographic zone.
     */
    fun evaluateZone(
        id: String,
        name: String,
        centerLat: Double,
        centerLng: Double,
        radiusMeters: Double,
        firestoreArea: SafetyAreaRecord?,
        reports: List<CommunityReport>,
        activeEvents: List<EmergencyEventRecord>,
        safePlaces: List<RealPlaceItem>,
        placesLastUpdatedMs: Long?,
        isOfflineMode: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): SafetyZoneArea {
        val reportRadius = max(radiusMeters, 500.0)
        val serviceRadius = max(radiusMeters + 350.0, 850.0)

        val zoneReports = reports.filter { rep ->
            rep.hasRealCoordinates &&
                !rep.status.equals("RESOLVED", ignoreCase = true) &&
                RealMapEngine.isUsableRealCoordinate(rep.latitude, rep.longitude) &&
                RealMapEngine.haversineMeters(centerLat, centerLng, rep.latitude, rep.longitude) <= reportRadius
        }.sortedByDescending { it.createdAt?.seconds ?: 0L }

        val riskReports = zoneReports.filter { !it.category.equals("SAFE_HAVEN", ignoreCase = true) }
        val reviewedSafeHavens = zoneReports.filter {
            it.category.equals("SAFE_HAVEN", ignoreCase = true) &&
                it.status.equals("REVIEWED", ignoreCase = true)
        }

        val activeSosList = activeEvents.filter { ev ->
            ev.status.equals("ACTIVE", ignoreCase = true) &&
                ev.location.available &&
                RealMapEngine.isUsableRealCoordinate(ev.location.latitude, ev.location.longitude) &&
                RealMapEngine.haversineMeters(centerLat, centerLng, ev.location.latitude, ev.location.longitude) <= reportRadius
        }

        val availableServices = safePlaces.filter { place ->
            place.type.uppercase(Locale.US) in VERIFIED_SERVICE_TYPES &&
                RealMapEngine.isUsableRealCoordinate(place.latitude, place.longitude) &&
                RealMapEngine.haversineMeters(centerLat, centerLng, place.latitude, place.longitude) <= serviceRadius
        }.map { place ->
            val d = RealMapEngine.haversineMeters(centerLat, centerLng, place.latitude, place.longitude)
            place.copy(distanceMeters = d, etaMinutes = RealMapEngine.estimateWalkingEtaMinutes(d))
        }.sortedBy { it.distanceMeters }

        val verifiedFirestorePositive = if (firestoreArea != null && firestoreArea.verified) {
            (firestoreArea.verifiedSafePlacesCount + firestoreArea.emergencyServicesCount).toInt().coerceAtLeast(0)
        } else {
            0
        }
        val firestoreSampleCount = if (firestoreArea != null && firestoreArea.verified) {
            firestoreArea.dataSampleCount.toInt().coerceAtLeast(0)
        } else {
            0
        }
        val firestoreRecentReports = (firestoreArea?.recentReportsCount ?: 0L).toInt().coerceAtLeast(0)
        val firestoreHighReports = (firestoreArea?.highSeverityReportsCount ?: 0L).toInt().coerceAtLeast(0)

        val positiveVerifiedSignals = availableServices.size + reviewedSafeHavens.size + verifiedFirestorePositive
        val highSeverityCount = riskReports.count {
            it.severity.equals("HIGH", ignoreCase = true) || it.category.equals("HARASSMENT", ignoreCase = true)
        } + firestoreHighReports
        val mediumSeverityCount = riskReports.count {
            it.severity.equals("MEDIUM", ignoreCase = true) && !it.category.equals("HARASSMENT", ignoreCase = true)
        }
        val lowSeverityCount = riskReports.count {
            it.severity.equals("LOW", ignoreCase = true) && !it.category.equals("HARASSMENT", ignoreCase = true)
        }
        val totalRiskReportsCount = riskReports.size + firestoreRecentReports
        val totalSignals = positiveVerifiedSignals + totalRiskReportsCount + activeSosList.size + firestoreSampleCount

        // Gather real timestamps across all contributing sources
        val timestamps = buildList {
            firestoreArea?.updatedAt?.toDate()?.time?.let { if (it > 0L) add(it) }
            zoneReports.forEach { rep -> rep.createdAt?.toDate()?.time?.let { if (it > 0L) add(it) } }
            activeSosList.forEach { ev -> ev.createdAt?.toDate()?.time?.let { if (it > 0L) add(it) } }
            if (availableServices.isNotEmpty() && placesLastUpdatedMs != null && placesLastUpdatedMs > 0L) {
                add(placesLastUpdatedMs)
            }
        }
        val latestTimestampMs = timestamps.maxOrNull()
        val isStaleTimestamp = latestTimestampMs != null && (nowMs - latestTimestampMs) > STALE_CACHE_THRESHOLD_MS
        val isOutdated = isOfflineMode || isStaleTimestamp

        val sourceLabel = buildList {
            if (firestoreArea != null) add("Supabase Area Data")
            if (zoneReports.isNotEmpty() || activeSosList.isNotEmpty()) add("Supabase Safety Reports")
            if (availableServices.isNotEmpty()) add("Verified Emergency Services")
        }.joinToString(" · ").ifBlank { "No Verified Data Sources" }

        // STRICT RULE: Never classify an area as safe simply because no incidents have been reported.
        if (totalSignals == 0) {
            return SafetyZoneArea(
                id = id,
                name = name,
                centerLat = centerLat,
                centerLng = centerLng,
                radiusMeters = radiusMeters,
                safetyScore = null,
                riskLevel = SafetyZoneRiskLevel.INSUFFICIENT_DATA,
                confidence = DataConfidenceLevel.INSUFFICIENT,
                recentReports = emptyList(),
                activeSosCount = 0,
                availableServices = emptyList(),
                lastUpdatedAtMs = null,
                isOutdated = isOfflineMode,
                isOfflineCached = isOfflineMode,
                signalCount = 0,
                summaryReason = "Insufficient safety data available. Absence of incident reports does not verify an area as safe.",
                sourceLabel = sourceLabel
            )
        }

        // Compute data confidence transparently from verified signal count & freshness
        var confidence = when {
            (firestoreArea != null && firestoreArea.verified && firestoreArea.confidenceLevel.equals("HIGH", ignoreCase = true)) ||
                totalSignals >= 5 -> DataConfidenceLevel.HIGH
            totalSignals >= 3 || (availableServices.size >= 2) -> DataConfidenceLevel.MEDIUM
            else -> DataConfidenceLevel.LOW
        }
        if (isOutdated && confidence == DataConfidenceLevel.HIGH) {
            confidence = DataConfidenceLevel.MEDIUM
        }

        // Compute honest score strictly from real signals (never fabricated baseline without evidence)
        val serviceSupportBonus = min(14, availableServices.count {
            it.type == "POLICE" || it.type == "HOSPITAL" || it.type == "FIRE_STATION" || it.type == "EMERGENCY_ASSISTANCE"
        } * 4 + availableServices.count { it.type == "VERIFIED_SAFE_PLACE" } * 3 + reviewedSafeHavens.size * 3)

        val riskPenalty = (activeSosList.size * 42) +
            (highSeverityCount * 22) +
            (mediumSeverityCount * 12) +
            (lowSeverityCount * 6)

        val baseEvidenceScore = when {
            firestoreArea != null && firestoreArea.verified && firestoreArea.baselineScore != null ->
                firestoreArea.baselineScore.toInt().coerceIn(25, 92)
            positiveVerifiedSignals >= 3 -> 84
            positiveVerifiedSignals == 2 -> 80
            positiveVerifiedSignals == 1 -> 75
            else -> 64 // Risk-report-only area without verified emergency support cannot start above moderate
        }

        val rawScore = (baseEvidenceScore + (if (firestoreArea?.baselineScore == null) serviceSupportBonus else 0) - riskPenalty)
            .coerceIn(15, 95)

        val riskLevel = when {
            activeSosList.isNotEmpty() || rawScore < 50 || (highSeverityCount >= 2) ->
                SafetyZoneRiskLevel.HIGHER_RISK
            rawScore < 75 || (totalRiskReportsCount > 0 && positiveVerifiedSignals == 0) ->
                SafetyZoneRiskLevel.MODERATE_RISK
            positiveVerifiedSignals > 0 ->
                SafetyZoneRiskLevel.SAFER
            else ->
                SafetyZoneRiskLevel.INSUFFICIENT_DATA
        }

        val finalScore = if (riskLevel == SafetyZoneRiskLevel.INSUFFICIENT_DATA) null else rawScore

        val summaryReason = when (riskLevel) {
            SafetyZoneRiskLevel.HIGHER_RISK -> buildString {
                if (activeSosList.isNotEmpty()) append("${activeSosList.size} active emergency alert(s). ")
                if (totalRiskReportsCount > 0) append("$totalRiskReportsCount recent safety report(s) ($highSeverityCount high-severity). ")
                if (availableServices.isNotEmpty()) append("${availableServices.size} emergency/safe place(s) nearby.")
                else append("No verified emergency services detected nearby.")
            }.trim()

            SafetyZoneRiskLevel.MODERATE_RISK -> buildString {
                append("$totalRiskReportsCount recent community report(s) recorded here. ")
                if (availableServices.isNotEmpty()) {
                    append("${availableServices.size} emergency service/safe place(s) nearby.")
                } else {
                    append("Limited verified emergency coverage nearby.")
                }
            }.trim()

            SafetyZoneRiskLevel.SAFER -> buildString {
                append("Backed by ${availableServices.size + reviewedSafeHavens.size + verifiedFirestorePositive} verified safety service/hub signal(s)")
                if (totalRiskReportsCount == 0) {
                    append(" with zero active risk reports.")
                } else {
                    append(" and low recent incident activity.")
                }
            }

            SafetyZoneRiskLevel.INSUFFICIENT_DATA ->
                "Insufficient safety data available. Absence of incident reports does not verify an area as safe."
        }

        return SafetyZoneArea(
            id = id,
            name = name,
            centerLat = centerLat,
            centerLng = centerLng,
            radiusMeters = radiusMeters,
            safetyScore = finalScore,
            riskLevel = riskLevel,
            confidence = confidence,
            recentReports = zoneReports,
            activeSosCount = activeSosList.size,
            availableServices = availableServices,
            lastUpdatedAtMs = latestTimestampMs,
            isOutdated = isOutdated,
            isOfflineCached = isOfflineMode,
            signalCount = totalSignals,
            summaryReason = summaryReason,
            sourceLabel = sourceLabel
        )
    }

    /**
     * Finds exact risky points along a route polyline (from open reports, active SOS, or higher/moderate risk zones).
     */
    fun findRiskyLocationsAlongRoute(
        polyline: List<RealGeoPoint>,
        reports: List<CommunityReport>,
        activeEvents: List<EmergencyEventRecord>,
        zones: List<SafetyZoneArea> = emptyList(),
        radiusMeters: Double = 250.0
    ): List<RouteRiskPoint> {
        if (polyline.size < 2) return emptyList()
        val sampled = samplePolyline(polyline, 64)
        val risks = LinkedHashMap<String, RouteRiskPoint>()

        activeEvents.forEach { ev ->
            if (ev.status.equals("ACTIVE", ignoreCase = true) &&
                ev.location.available &&
                RealMapEngine.isUsableRealCoordinate(ev.location.latitude, ev.location.longitude) &&
                sampled.any { RealMapEngine.haversineMeters(it.latitude, it.longitude, ev.location.latitude, ev.location.longitude) <= radiusMeters }
            ) {
                val id = "risk_sos_${ev.incidentId.ifBlank { ev.id }}"
                risks[id] = RouteRiskPoint(
                    id = id,
                    latitude = ev.location.latitude,
                    longitude = ev.location.longitude,
                    label = ev.location.label.ifBlank { "Active Emergency SOS" },
                    severity = "HIGH",
                    reason = "Active emergency alert near route"
                )
            }
        }

        reports.forEach { rep ->
            if (rep.hasRealCoordinates &&
                !rep.status.equals("RESOLVED", ignoreCase = true) &&
                !rep.category.equals("SAFE_HAVEN", ignoreCase = true) &&
                RealMapEngine.isUsableRealCoordinate(rep.latitude, rep.longitude) &&
                sampled.any { RealMapEngine.haversineMeters(it.latitude, it.longitude, rep.latitude, rep.longitude) <= radiusMeters }
            ) {
                val id = "risk_rep_${rep.id}"
                risks[id] = RouteRiskPoint(
                    id = id,
                    latitude = rep.latitude,
                    longitude = rep.longitude,
                    label = rep.locationLabel.ifBlank { rep.category.replace('_', ' ') },
                    severity = rep.severity.uppercase(Locale.US),
                    reason = "${rep.category.replace('_', ' ')} (${rep.severity})"
                )
            }
        }

        zones.filter { it.riskLevel == SafetyZoneRiskLevel.HIGHER_RISK }.forEach { zone ->
            val hit = sampled.any {
                RealMapEngine.haversineMeters(it.latitude, it.longitude, zone.centerLat, zone.centerLng) <= zone.radiusMeters
            }
            if (hit && risks.values.none { RealMapEngine.haversineMeters(it.latitude, it.longitude, zone.centerLat, zone.centerLng) <= 200.0 }) {
                val id = "risk_zone_${zone.id}"
                risks[id] = RouteRiskPoint(
                    id = id,
                    latitude = zone.centerLat,
                    longitude = zone.centerLng,
                    label = zone.name,
                    severity = "HIGH",
                    reason = zone.summaryReason
                )
            }
        }

        return risks.values.toList()
    }

    /**
     * Finds verified emergency assistance locations (police, hospitals, fire stations, verified safe places,
     * emergency assistance centers) within [radiusMeters] of a route polyline.
     */
    fun findEmergencyPlacesAlongRoute(
        polyline: List<RealGeoPoint>,
        places: List<RealPlaceItem>,
        radiusMeters: Double = 450.0
    ): List<RealPlaceItem> {
        if (polyline.size < 2 || places.isEmpty()) return emptyList()
        val sampled = samplePolyline(polyline, 64)
        return places.filter { place ->
            place.type.uppercase(Locale.US) in VERIFIED_SERVICE_TYPES &&
                RealMapEngine.isUsableRealCoordinate(place.latitude, place.longitude) &&
                sampled.any { pt ->
                    RealMapEngine.haversineMeters(pt.latitude, pt.longitude, place.latitude, place.longitude) <= radiusMeters
                }
        }.sortedBy { it.distanceMeters }
    }

    /**
     * Builds a transparent Safest vs. Shortest comparison summary across calculated routes.
     */
    fun buildRouteComparison(routes: List<RealRouteResult>): RouteComparisonSummary? {
        if (routes.isEmpty()) return null
        val safest = routes.firstOrNull { it.routeType == "SAFEST_LIT" }
            ?: routes.maxByOrNull { it.safetyScore }
            ?: routes.first()
        val shortest = routes.minWithOrNull(compareBy<RealRouteResult> { it.distanceKm }.thenBy { it.etaMinutes })
            ?: routes.first()

        val same = safest.id == shortest.id
        val extraMin = (safest.etaMinutes - shortest.etaMinutes).coerceAtLeast(0)
        val extraKm = ((safest.distanceKm - shortest.distanceKm) * 10.0).roundToInt() / 10.0
        val avoided = (shortest.heatmapWarnings - safest.heatmapWarnings).coerceAtLeast(0)

        val headline = when {
            same && safest.heatmapWarnings == 0 ->
                "Safest route is also the shortest (${safest.etaMinutes} min · ${safest.nearbySafePlacesCount} emergency hubs nearby)."
            same ->
                "Only one corridor available — ${safest.heatmapWarnings} risk alert(s) highlighted along route."
            avoided > 0 ->
                "Safest route avoids $avoided reported risk spot(s) (+$extraMin min vs shortest)."
            safest.nearbySafePlacesCount > shortest.nearbySafePlacesCount ->
                "Safest route passes ${safest.nearbySafePlacesCount} emergency hub(s) (+$extraMin min vs shortest)."
            else ->
                "Comparing safest (${safest.etaMinutes} min) vs shortest (${shortest.etaMinutes} min) routes."
        }

        return RouteComparisonSummary(
            safestRoute = safest,
            shortestRoute = shortest,
            sameRoute = same,
            extraMinutesForSafest = extraMin,
            extraKmForSafest = max(0.0, extraKm),
            hazardsAvoided = avoided,
            headline = headline
        )
    }

    private fun samplePolyline(polyline: List<RealGeoPoint>, maxSamples: Int): List<RealGeoPoint> {
        if (polyline.size <= maxSamples) return polyline
        val step = (polyline.size.toDouble() / maxSamples.toDouble()).coerceAtLeast(1.0)
        val result = ArrayList<RealGeoPoint>(maxSamples + 1)
        var idx = 0.0
        while (idx < polyline.size) {
            result += polyline[idx.toInt()]
            idx += step
        }
        if (result.lastOrNull() != polyline.last()) {
            result += polyline.last()
        }
        return result
    }
}
