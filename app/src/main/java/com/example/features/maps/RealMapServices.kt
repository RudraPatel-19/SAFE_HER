package com.example.features.maps

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.location.Geocoder
import android.os.Build
import android.util.Log
import android.util.LruCache
import com.example.core.CircuitHealthSnapshot
import com.example.core.DependencyCircuitBreaker
import com.example.core.LocationValidator
import com.example.core.TransportCompression
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.safeher.shared.domain.HeatmapSourceType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.resume
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

private const val MAP_SVC_TAG = "RealMapServices"
private const val SAFEHER_USER_AGENT = "SafeHer-Android/1.0 (https://safeher.app; women-safety-navigation)"

data class RealGeoPoint(
    val latitude: Double,
    val longitude: Double
)

data class RealPlaceItem(
    val id: String,
    val name: String,
    val type: String, // POLICE, HOSPITAL, PHARMACY, FIRE_STATION, TRANSIT, VERIFIED_SAFE_PLACE, EMERGENCY_ASSISTANCE
    val phone: String,
    val address: String,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Double,
    val etaMinutes: Int,
    val open24x7: Boolean,
    val verifiedSource: Boolean = false
) {
    val distanceLabel: String
        get() = "${RealMapEngine.formatDistance(distanceMeters)} • $etaMinutes min walk"
}

data class RealSearchResult(
    val id: String,
    val shortName: String,
    val displayName: String,
    val latitude: Double,
    val longitude: Double,
    val category: String = ""
)

data class MapProviderConfig(
    val nominatimBaseUrl: String = "https://nominatim.openstreetmap.org",
    val overpassEndpoints: List<String> = listOf(
        "https://overpass-api.de/api/interpreter",
        "https://overpass.kumi.systems/api/interpreter"
    ),
    val osrmFootBaseUrl: String = "https://routing.openstreetmap.de/routed-foot/route/v1/foot",
    val osrmFallbackDrivingBaseUrl: String = "https://router.project-osrm.org/route/v1/driving"
)

data class CrimeHeatPoint(
    val id: String,
    val latitude: Double,
    val longitude: Double,
    val weight: Float, // 0.25f .. 1.0f
    val category: String,
    val severity: String,
    val isSafeHaven: Boolean,
    val label: String,
    val sourceType: HeatmapSourceType = HeatmapSourceType.COMMUNITY_UNVERIFIED
)

data class RealRouteResult(
    val id: String,
    val routeType: String, // SAFEST_LIT | BALANCED | FASTEST
    val label: String,
    val distanceKm: Double,
    val etaMinutes: Int,
    val polyline: List<RealGeoPoint>,
    val steps: List<String>,
    val heatmapWarnings: Int,
    val nearbySafePlacesCount: Int,
    val safetyScore: Int,
    val explanation: String,
    val travelMode: String = "Walking",
    val routeProvider: String = "OSRM Foot Routing",
    val isShortest: Boolean = false,
    val riskyLocations: List<RouteRiskPoint> = emptyList(),
    val nearbyEmergencyPlaces: List<RealPlaceItem> = emptyList(),
    val safetyConfidence: DataConfidenceLevel = DataConfidenceLevel.INSUFFICIENT
)

/**
 * Pure Kotlin GIS math, JSON parsing, crime-heatmap aggregation, and route risk scoring.
 * Deterministic and fully unit-testable on JVM without network or Android framework dependencies.
 */
object RealMapEngine {

    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun haversineMeters(lat1: Double, lng1: Double, lat2: Double, lng2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLng = Math.toRadians(lng2 - lng1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLng / 2) * sin(dLng / 2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_METERS * c
    }

    fun formatDistance(meters: Double): String {
        val clamped = max(0.0, meters)
        return if (clamped < 1000.0) {
            "${clamped.roundToInt()} m"
        } else {
            String.format(Locale.US, "%.1f km", clamped / 1000.0)
        }
    }

    fun estimateWalkingEtaMinutes(meters: Double): Int {
        // ~75 meters/minute walking pace
        return max(1, (meters / 75.0).roundToInt())
    }

    fun isUsableRealCoordinate(lat: Double, lng: Double): Boolean {
        return LocationValidator.isValidCoordinate(lat, lng) && !(lat == 0.0 && lng == 0.0)
    }

    /**
     * Converts genuine Firestore community_reports (with real coordinates) + active emergency_events
     * into weighted thermal points for the crime/safety density heatmap.
     * Returns an empty list if zero real geo-tagged reports exist (never fabricates hotspots).
     */
    fun computeCrimeHeatmapPoints(
        reports: List<CommunityReport>,
        activeEvents: List<EmergencyEventRecord> = emptyList()
    ): List<CrimeHeatPoint> {
        val points = mutableListOf<CrimeHeatPoint>()

        reports.forEach { report ->
            if (!report.hasRealCoordinates || !isUsableRealCoordinate(report.latitude, report.longitude)) {
                return@forEach
            }
            if (report.status.equals("RESOLVED", ignoreCase = true)) {
                return@forEach
            }
            val isSafe = report.category.equals("SAFE_HAVEN", ignoreCase = true)
            val categoryBoost = when (report.category.uppercase(Locale.US)) {
                "HARASSMENT" -> 0.25f
                "SUSPICIOUS_ACTIVITY" -> 0.15f
                "UNSAFE_LOCATION" -> 0.15f
                "POOR_LIGHTING" -> 0.05f
                else -> 0.0f
            }
            val severityBase = when (report.severity.uppercase(Locale.US)) {
                "HIGH" -> 0.80f
                "MEDIUM" -> 0.55f
                else -> 0.32f
            }
            val weight = if (isSafe) 0.55f else min(1.0f, severityBase + categoryBoost)
            val sourceType = when {
                isSafe -> HeatmapSourceType.SAFE_HAVEN
                report.status.equals("REVIEWED", ignoreCase = true) -> HeatmapSourceType.COMMUNITY_REVIEWED
                else -> HeatmapSourceType.COMMUNITY_UNVERIFIED
            }
            points += CrimeHeatPoint(
                id = "report_${report.id}",
                latitude = report.latitude,
                longitude = report.longitude,
                weight = weight,
                category = report.category,
                severity = report.severity,
                isSafeHaven = isSafe,
                label = report.locationLabel.ifBlank { report.category.replace("_", " ") },
                sourceType = sourceType
            )
        }

        activeEvents.forEach { event ->
            val loc = event.location
            if (event.status.equals("ACTIVE", ignoreCase = true) &&
                loc.available &&
                isUsableRealCoordinate(loc.latitude, loc.longitude)
            ) {
                points += CrimeHeatPoint(
                    id = "sos_${event.incidentId.ifBlank { event.id }}",
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    weight = 1.0f,
                    category = "ACTIVE_SOS",
                    severity = "HIGH",
                    isSafeHaven = false,
                    label = loc.label.ifBlank { "Active SOS Alert" },
                    sourceType = HeatmapSourceType.ACTIVE_EMERGENCY
                )
            }
        }

        return points
    }

    fun countWarningsNearPolyline(
        polyline: List<RealGeoPoint>,
        heatPoints: List<CrimeHeatPoint>,
        radiusMeters: Double = 250.0
    ): Int {
        if (polyline.isEmpty() || heatPoints.isEmpty()) return 0
        val sampled = samplePolyline(polyline, maxSamples = 60)
        return heatPoints.count { hp ->
            !hp.isSafeHaven && sampled.any { pt ->
                haversineMeters(pt.latitude, pt.longitude, hp.latitude, hp.longitude) <= radiusMeters
            }
        }
    }

    fun countSafePlacesNearPolyline(
        polyline: List<RealGeoPoint>,
        places: List<RealPlaceItem>,
        radiusMeters: Double = 350.0
    ): Int {
        if (polyline.isEmpty() || places.isEmpty()) return 0
        val sampled = samplePolyline(polyline, maxSamples = 60)
        return places.count { place ->
            val t = place.type.uppercase(Locale.US)
            (t == "POLICE" || t == "HOSPITAL" || t == "FIRE_STATION" || t == "VERIFIED_SAFE_PLACE" || t == "EMERGENCY_ASSISTANCE") &&
                sampled.any { pt ->
                    haversineMeters(pt.latitude, pt.longitude, place.latitude, place.longitude) <= radiusMeters
                }
        }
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

    /**
     * Compact RFC-8259 JSON parser in pure Kotlin (no android.jar org.json stub dependency),
     * ensuring Nominatim, Overpass, and OSRM parsing works identically on Android and pure JVM.
     */
    private class LightweightJsonParser(private val s: String) {
        private var pos = 0

        fun parse(): Any? {
            skipWs()
            return parseValue()
        }

        private fun skipWs() {
            while (pos < s.length && s[pos].isWhitespace()) pos++
        }

        private fun parseValue(): Any? {
            skipWs()
            if (pos >= s.length) return null
            return when (s[pos]) {
                '{' -> parseObject()
                '[' -> parseArray()
                '"' -> parseString()
                't' -> { pos += 4; true }
                'f' -> { pos += 5; false }
                'n' -> { pos += 4; null }
                else -> parseNumber()
            }
        }

        private fun parseObject(): Map<String, Any?> {
            pos++ // '{'
            val map = LinkedHashMap<String, Any?>()
            skipWs()
            if (pos < s.length && s[pos] == '}') { pos++; return map }
            while (pos < s.length) {
                skipWs()
                val key = parseString()
                skipWs()
                if (pos < s.length && s[pos] == ':') pos++
                map[key] = parseValue()
                skipWs()
                if (pos < s.length && s[pos] == ',') { pos++; continue }
                if (pos < s.length && s[pos] == '}') { pos++; break }
                break
            }
            return map
        }

        private fun parseArray(): List<Any?> {
            pos++ // '['
            val list = ArrayList<Any?>()
            skipWs()
            if (pos < s.length && s[pos] == ']') { pos++; return list }
            while (pos < s.length) {
                list += parseValue()
                skipWs()
                if (pos < s.length && s[pos] == ',') { pos++; continue }
                if (pos < s.length && s[pos] == ']') { pos++; break }
                break
            }
            return list
        }

        private fun parseString(): String {
            if (pos < s.length && s[pos] == '"') pos++
            val sb = StringBuilder()
            while (pos < s.length) {
                val c = s[pos++]
                if (c == '"') break
                if (c == '\\' && pos < s.length) {
                    when (val esc = s[pos++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> if (pos + 4 <= s.length) {
                            val code = s.substring(pos, pos + 4).toIntOrNull(16)
                            if (code != null) sb.append(code.toChar())
                            pos += 4
                        }
                        else -> sb.append(esc)
                    }
                } else {
                    sb.append(c)
                }
            }
            return sb.toString()
        }

        private fun parseNumber(): Number? {
            val start = pos
            while (pos < s.length && s[pos] in "-+0123456789.eE") pos++
            val raw = s.substring(start, pos)
            return raw.toLongOrNull() ?: raw.toDoubleOrNull()
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.str(key: String): String =
        when (val v = this[key]) {
            is String -> v.trim()
            is Number -> v.toString()
            else -> ""
        }

    private fun Map<String, Any?>.dbl(key: String, default: Double = Double.NaN): Double =
        when (val v = this[key]) {
            is Number -> v.toDouble()
            is String -> v.trim().toDoubleOrNull() ?: default
            else -> default
        }

    private fun Map<String, Any?>.lngVal(key: String, default: Long = 0L): Long =
        when (val v = this[key]) {
            is Number -> v.toLong()
            is String -> v.trim().toLongOrNull() ?: default
            else -> default
        }

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, Any?>.obj(key: String): Map<String, Any?>? =
        this[key] as? Map<String, Any?>

    private fun Map<String, Any?>.arr(key: String): List<Any?>? =
        this[key] as? List<Any?>

    @Suppress("UNCHECKED_CAST")
    fun parseNominatimSearchJson(json: String): List<RealSearchResult> {
        val array = runCatching { LightweightJsonParser(json).parse() as? List<Any?> }.getOrNull() ?: return emptyList()
        val results = mutableListOf<RealSearchResult>()
        for (i in array.indices) {
            val obj = array[i] as? Map<String, Any?> ?: continue
            val lat = obj.dbl("lat")
            val lng = obj.dbl("lon")
            if (lat.isNaN() || lng.isNaN() || !isUsableRealCoordinate(lat, lng)) continue
            val display = obj.str("display_name")
            val short = obj.str("name").ifBlank {
                display.substringBefore(",").trim().ifBlank { "Selected Location" }
            }
            val placeId = obj.str("place_id").ifBlank { "nom_$i" }
            val category = obj.str("type").ifBlank { obj.str("class") }
            results += RealSearchResult(
                id = placeId,
                shortName = short,
                displayName = display.ifBlank { short },
                latitude = lat,
                longitude = lng,
                category = category
            )
        }
        return results
    }

    @Suppress("UNCHECKED_CAST")
    fun parseNominatimReverseJson(json: String): String? {
        val obj = runCatching { LightweightJsonParser(json).parse() as? Map<String, Any?> }.getOrNull() ?: return null
        val addr = obj.obj("address")
        if (addr != null) {
            val parts = listOfNotNull(
                addr.str("road").takeIf { it.isNotBlank() },
                addr.str("suburb").takeIf { it.isNotBlank() }
                    ?: addr.str("neighbourhood").takeIf { it.isNotBlank() },
                addr.str("city").takeIf { it.isNotBlank() }
                    ?: addr.str("town").takeIf { it.isNotBlank() }
                    ?: addr.str("state_district").takeIf { it.isNotBlank() },
                addr.str("state").takeIf { it.isNotBlank() }
            ).distinct()
            if (parts.isNotEmpty()) {
                return parts.joinToString(", ")
            }
        }
        return obj.str("display_name").takeIf { it.isNotBlank() }
    }

    @Suppress("UNCHECKED_CAST")
    fun parseOverpassPlacesJson(
        json: String,
        originLat: Double,
        originLng: Double
    ): List<RealPlaceItem> {
        val root = runCatching { LightweightJsonParser(json).parse() as? Map<String, Any?> }.getOrNull() ?: return emptyList()
        val elements = root.arr("elements") ?: return emptyList()
        val seenKeys = HashSet<String>()
        val items = mutableListOf<RealPlaceItem>()

        for (i in elements.indices) {
            val el = elements[i] as? Map<String, Any?> ?: continue
            val tags = el.obj("tags") ?: continue
            val center = el.obj("center")
            val lat = el.dbl("lat", center?.dbl("lat") ?: Double.NaN)
            val lng = el.dbl("lon", center?.dbl("lon") ?: Double.NaN)
            if (lat.isNaN() || lng.isNaN() || !isUsableRealCoordinate(lat, lng)) continue

            val amenity = tags.str("amenity").lowercase(Locale.US)
            val healthcare = tags.str("healthcare").lowercase(Locale.US)
            val emergency = tags.str("emergency").lowercase(Locale.US)
            val socialFacility = tags.str("social_facility").lowercase(Locale.US)
            val railway = tags.str("railway").lowercase(Locale.US)
            val type = when {
                amenity == "police" -> "POLICE"
                amenity == "hospital" -> "HOSPITAL"
                amenity == "fire_station" -> "FIRE_STATION"
                emergency == "ambulance_station" ||
                    amenity == "rescue_station" ||
                    (amenity == "social_facility" && (socialFacility == "shelter" || socialFacility == "outreach" || socialFacility == "crisis_center")) ->
                    "EMERGENCY_ASSISTANCE"
                amenity == "clinic" || healthcare == "clinic" || emergency == "yes" -> "EMERGENCY_MEDICAL"
                amenity == "pharmacy" -> "PHARMACY"
                amenity == "bus_station" || railway == "station" || railway == "subway_entrance" -> "TRANSIT"
                else -> continue
            }

            val fallbackName = when (type) {
                "POLICE" -> "Police Station"
                "HOSPITAL" -> "Hospital"
                "FIRE_STATION" -> "Fire Station"
                "EMERGENCY_ASSISTANCE" -> "Emergency Assistance Center"
                "EMERGENCY_MEDICAL" -> "Medical Clinic / Emergency Care"
                "PHARMACY" -> "Pharmacy"
                else -> "Transit Station"
            }
            val name = tags.str("name").ifBlank { fallbackName }
            val dedupeKey = "${type}_${name.lowercase(Locale.US)}_${(lat * 1000).roundToInt()}_${(lng * 1000).roundToInt()}"
            if (!seenKeys.add(dedupeKey)) continue

            // Never invent region-specific fallback phone numbers when OpenStreetMap omits a phone tag.
            val phone = tags.str("phone")
                .ifBlank { tags.str("contact:phone") }
                .ifBlank { tags.str("emergency:phone") }
                .trim()

            val addressParts = listOfNotNull(
                tags.str("addr:street").takeIf { it.isNotBlank() },
                tags.str("addr:suburb").takeIf { it.isNotBlank() },
                tags.str("addr:city").takeIf { it.isNotBlank() }
            )
            val address = if (addressParts.isNotEmpty()) {
                addressParts.joinToString(", ")
            } else {
                String.format(Locale.US, "%.4f, %.4f", lat, lng)
            }

            val openingHours = tags.str("opening_hours")
            val open24x7 = openingHours.contains("24/7") ||
                type == "POLICE" || type == "HOSPITAL" || type == "FIRE_STATION" || type == "EMERGENCY_ASSISTANCE"
            val distance = haversineMeters(originLat, originLng, lat, lng)
            val eta = estimateWalkingEtaMinutes(distance)
            val id = "${el.str("type").ifBlank { "node" }}_${el.lngVal("id", i.toLong())}"
            val verified = type == "POLICE" || type == "HOSPITAL" || type == "FIRE_STATION" || type == "EMERGENCY_ASSISTANCE"

            items += RealPlaceItem(
                id = id,
                name = name,
                type = type,
                phone = phone,
                address = address,
                latitude = lat,
                longitude = lng,
                distanceMeters = distance,
                etaMinutes = eta,
                open24x7 = open24x7,
                verifiedSource = verified
            )
        }

        return items.sortedBy { it.distanceMeters }.take(50)
    }

    @Suppress("UNCHECKED_CAST")
    fun parseOsrmRoutesJson(
        json: String,
        destinationName: String,
        heatPoints: List<CrimeHeatPoint>,
        nearbyPlaces: List<RealPlaceItem>,
        reports: List<CommunityReport> = emptyList(),
        activeEvents: List<EmergencyEventRecord> = emptyList(),
        safetyZones: List<SafetyZoneArea> = emptyList()
    ): List<RealRouteResult> {
        val root = runCatching { LightweightJsonParser(json).parse() as? Map<String, Any?> }.getOrNull() ?: return emptyList()
        if (!root.str("code").equals("Ok", ignoreCase = true)) return emptyList()
        val routesArr = root.arr("routes") ?: return emptyList()
        val parsed = mutableListOf<RealRouteResult>()

        for (i in routesArr.indices) {
            val route = routesArr[i] as? Map<String, Any?> ?: continue
            val distanceMeters = route.dbl("distance", 0.0)
            val durationSec = route.dbl("duration", 0.0)
            val geom = route.obj("geometry")
            val coords = geom?.arr("coordinates") ?: continue

            val polyline = ArrayList<RealGeoPoint>(coords.size)
            for (c in coords.indices) {
                val pair = coords[c] as? List<Any?> ?: continue
                if (pair.size < 2) continue
                val lng = (pair[0] as? Number)?.toDouble() ?: Double.NaN
                val lat = (pair[1] as? Number)?.toDouble() ?: Double.NaN
                if (!lat.isNaN() && !lng.isNaN() && isUsableRealCoordinate(lat, lng)) {
                    polyline += RealGeoPoint(latitude = lat, longitude = lng)
                }
            }
            if (polyline.size < 2) continue

            val steps = mutableListOf<String>()
            val legs = route.arr("legs")
            if (legs != null && legs.isNotEmpty()) {
                val legSteps = (legs[0] as? Map<String, Any?>)?.arr("steps")
                if (legSteps != null) {
                    for (s in legSteps.indices) {
                        val st = legSteps[s] as? Map<String, Any?> ?: continue
                        val maneuver = st.obj("maneuver")
                        val mType = maneuver?.str("type").orEmpty()
                        val modifier = maneuver?.str("modifier").orEmpty()
                        val roadName = st.str("name")
                        val distM = st.dbl("distance", 0.0)
                        val action = when (mType) {
                            "depart" -> "Start"
                            "arrive" -> "Arrive at $destinationName"
                            "turn" -> "Turn $modifier".trim()
                            "roundabout", "rotary" -> "Enter roundabout"
                            "merge" -> "Merge $modifier".trim()
                            "fork" -> "Keep $modifier".trim()
                            else -> "Continue"
                        }
                        val stepText = if (mType == "arrive") {
                            action
                        } else if (roadName.isNotBlank()) {
                            "$action onto $roadName (${formatDistance(distM)})"
                        } else {
                            "$action (${formatDistance(distM)})"
                        }
                        steps += stepText
                    }
                }
            }

            val warnings = countWarningsNearPolyline(polyline, heatPoints)
            val safeSupportCount = countSafePlacesNearPolyline(polyline, nearbyPlaces)
            val emergencyPlacesAlongRoute = SafetyZoneEngine.findEmergencyPlacesAlongRoute(polyline, nearbyPlaces)
            val riskyPoints = if (reports.isNotEmpty() || activeEvents.isNotEmpty() || safetyZones.isNotEmpty()) {
                SafetyZoneEngine.findRiskyLocationsAlongRoute(
                    polyline = polyline,
                    reports = reports,
                    activeEvents = activeEvents,
                    zones = safetyZones
                )
            } else {
                val sampled = samplePolyline(polyline, maxSamples = 60)
                heatPoints.filter { hp ->
                    !hp.isSafeHaven && sampled.any { pt ->
                        haversineMeters(pt.latitude, pt.longitude, hp.latitude, hp.longitude) <= 250.0
                    }
                }.map { hp ->
                    RouteRiskPoint(
                        id = "risk_${hp.id}",
                        latitude = hp.latitude,
                        longitude = hp.longitude,
                        label = hp.label,
                        severity = hp.severity,
                        reason = "${hp.category.replace('_', ' ')} (${hp.severity})"
                    )
                }
            }

            val effectiveWarnings = max(warnings, riskyPoints.size)
            val signalTotal = effectiveWarnings + emergencyPlacesAlongRoute.size
            val confidence = when {
                signalTotal >= 4 -> DataConfidenceLevel.HIGH
                signalTotal >= 2 -> DataConfidenceLevel.MEDIUM
                signalTotal == 1 -> DataConfidenceLevel.LOW
                else -> DataConfidenceLevel.INSUFFICIENT
            }
            val score = (88 - (effectiveWarnings * 14) + min(10, safeSupportCount * 3)).coerceIn(30, 98)
            val etaMinutes = max(1, (durationSec / 60.0).roundToInt())
            val distanceKm = (distanceMeters / 100.0).roundToInt() / 10.0

            val explanation = buildString {
                if (effectiveWarnings == 0 && emergencyPlacesAlongRoute.isEmpty()) {
                    append("Limited verified safety data along this corridor. Stay on well-lit main roads.")
                } else if (effectiveWarnings == 0) {
                    append("Zero active risk reports within 250m of this route.")
                } else {
                    append("$effectiveWarnings reported risk location(s) highlighted along this route.")
                }
                if (emergencyPlacesAlongRoute.isNotEmpty()) {
                    append(" Passes near ${emergencyPlacesAlongRoute.size} emergency/safe location(s).")
                }
            }

            parsed += RealRouteResult(
                id = "osrm_route_$i",
                routeType = "BALANCED",
                label = "Route ${i + 1}",
                distanceKm = distanceKm,
                etaMinutes = etaMinutes,
                polyline = polyline,
                steps = steps.ifEmpty { listOf("Follow mapped route to $destinationName (${formatDistance(distanceMeters)})") },
                heatmapWarnings = effectiveWarnings,
                nearbySafePlacesCount = max(safeSupportCount, emergencyPlacesAlongRoute.size),
                safetyScore = score,
                explanation = explanation,
                riskyLocations = riskyPoints,
                nearbyEmergencyPlaces = emergencyPlacesAlongRoute,
                safetyConfidence = confidence
            )
        }

        if (parsed.isEmpty()) return emptyList()

        // Sort safest first; identify shortest route accurately for side-by-side comparison
        val sorted = parsed.sortedWith(compareByDescending<RealRouteResult> { it.safetyScore }.thenBy { it.etaMinutes })
        val shortestId = parsed.minWithOrNull(compareBy<RealRouteResult> { it.distanceKm }.thenBy { it.etaMinutes })?.id
        return sorted.mapIndexed { idx, r ->
            val isShortest = r.id == shortestId
            val type = when {
                idx == 0 -> "SAFEST_LIT"
                isShortest -> "FASTEST"
                else -> "BALANCED"
            }
            val label = when {
                type == "SAFEST_LIT" -> "Safest Route (${r.heatmapWarnings} alerts)"
                type == "FASTEST" -> "Shortest Route (${r.etaMinutes} min)"
                else -> "Alternative Route ${idx + 1}"
            }
            r.copy(routeType = type, label = label, isShortest = isShortest)
        }
    }
}

private data class TimedCacheEntry<T>(
    val value: T,
    val expiresAtMs: Long
)

class RealMapDataService(
    private val context: Context,
    private val config: MapProviderConfig = MapProviderConfig()
) {

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .callTimeout(18, TimeUnit.SECONDS)
        .build()

    // Independent circuit breakers with timeouts and bounded concurrency for external geo/routing dependencies
    private val nominatimCircuitBreaker = DependencyCircuitBreaker(
        dependencyName = "NominatimGeocoding",
        failureThreshold = 3,
        slowCallDurationMs = 4_500L,
        callTimeoutMs = 12_000L,
        openCooldownMs = 30_000L,
        maxConcurrentCalls = 2
    )
    private val overpassCircuitBreaker = DependencyCircuitBreaker(
        dependencyName = "OverpassPlaces",
        failureThreshold = 3,
        slowCallDurationMs = 6_000L,
        callTimeoutMs = 16_000L,
        openCooldownMs = 30_000L,
        maxConcurrentCalls = 2
    )
    private val osrmCircuitBreaker = DependencyCircuitBreaker(
        dependencyName = "OsrmRouting",
        failureThreshold = 3,
        slowCallDurationMs = 6_000L,
        callTimeoutMs = 16_000L,
        openCooldownMs = 30_000L,
        maxConcurrentCalls = 2
    )

    // Strict Nominatim usage-policy rate limiter: <= 1 request per 1.1 seconds
    private val nominatimMutex = Mutex()
    private val lastNominatimCallMs = AtomicLong(0L)

    // Bounded in-memory TTL caches to avoid repeated identical API calls
    private val searchCache = ConcurrentHashMap<String, TimedCacheEntry<List<RealSearchResult>>>()
    private val reverseGeocodeCache = ConcurrentHashMap<String, TimedCacheEntry<String>>()
    private val nearbyPlacesCache = ConcurrentHashMap<String, TimedCacheEntry<List<RealPlaceItem>>>()
    private val routeCache = ConcurrentHashMap<String, TimedCacheEntry<List<RealRouteResult>>>()

    fun circuitHealthSnapshots(): List<CircuitHealthSnapshot> = listOf(
        nominatimCircuitBreaker.health.value,
        overpassCircuitBreaker.health.value,
        osrmCircuitBreaker.health.value
    )

    private fun executeCompressedJsonGet(rawUrl: String): Pair<Int, String?> {
        val safeUrl = TransportCompression.requireHttpsUrl(rawUrl)
        val req = Request.Builder()
            .url(safeUrl)
            .header("User-Agent", SAFEHER_USER_AGENT)
            .header("Accept", "application/json")
            .header(TransportCompression.HEADER_ACCEPT_ENCODING, TransportCompression.ACCEPTED_ENCODINGS)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return resp.code to null
            val rawBytes = resp.body?.bytes() ?: ByteArray(0)
            val body = TransportCompression.decodeResponseBody(
                payload = rawBytes,
                contentEncoding = resp.header(TransportCompression.HEADER_CONTENT_ENCODING)
            )
            return resp.code to body
        }
    }

    private suspend fun <T> executeWithRetry(
        maxAttempts: Int = 2,
        initialBackoffMs: Long = 450L,
        block: suspend () -> T?
    ): T? {
        var backoff = initialBackoffMs
        for (attempt in 1..maxAttempts) {
            val result = runCatching { block() }.getOrNull()
            if (result != null) return result
            if (attempt < maxAttempts) {
                delay(backoff)
                backoff *= 2
            }
        }
        return null
    }

    private suspend fun throttleNominatim() {
        nominatimMutex.withLock {
            val now = System.currentTimeMillis()
            val elapsed = now - lastNominatimCallMs.get()
            if (elapsed in 0..1099L) {
                delay(1100L - elapsed)
            }
            lastNominatimCallMs.set(System.currentTimeMillis())
        }
    }

    suspend fun searchPlaces(
        query: String,
        biasLat: Double? = null,
        biasLng: Double? = null
    ): Result<List<RealSearchResult>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext Result.success(emptyList())

        val cacheKey = "${trimmed.lowercase(Locale.US)}|${biasLat?.let { (it * 10).roundToInt() }}|${biasLng?.let { (it * 10).roundToInt() }}"
        val now = System.currentTimeMillis()
        searchCache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext Result.success(it.value)
        }

        val nominatimParsed = nominatimCircuitBreaker.execute(
            operation = {
                executeWithRetry(maxAttempts = 2) {
                    throttleNominatim()
                    val encoded = URLEncoder.encode(trimmed, "UTF-8")
                    val viewboxParam = if (biasLat != null && biasLng != null && RealMapEngine.isUsableRealCoordinate(biasLat, biasLng)) {
                        val delta = 0.25
                        "&viewbox=${biasLng - delta},${biasLat + delta},${biasLng + delta},${biasLat - delta}"
                    } else {
                        ""
                    }
                    val url = "${config.nominatimBaseUrl}/search?format=jsonv2&limit=8&addressdetails=1&q=$encoded$viewboxParam"
                    val (code, body) = executeCompressedJsonGet(url)
                    if (body != null) {
                        RealMapEngine.parseNominatimSearchJson(body).takeIf { it.isNotEmpty() }
                    } else {
                        Log.w(MAP_SVC_TAG, "Nominatim search HTTP $code")
                        if (code == 429 || code >= 500) {
                            throw IllegalStateException("Nominatim HTTP $code")
                        }
                        null
                    }
                }
            },
            fallback = { null }
        )
        if (!nominatimParsed.isNullOrEmpty()) {
            searchCache[cacheKey] = TimedCacheEntry(nominatimParsed, now + 10 * 60_000L)
            return@withContext Result.success(nominatimParsed)
        }

        // Android platform Geocoder fallback
        val geocoderResults = geocodeWithPlatform(trimmed)
        if (geocoderResults.isNotEmpty()) {
            searchCache[cacheKey] = TimedCacheEntry(geocoderResults, now + 10 * 60_000L)
            Result.success(geocoderResults)
        } else {
            Result.failure(IllegalStateException("No matching places found. Check your internet connection or try a broader search."))
        }
    }

    suspend fun reverseGeocode(lat: Double, lng: Double): String? = withContext(Dispatchers.IO) {
        if (!RealMapEngine.isUsableRealCoordinate(lat, lng)) return@withContext null

        val key = "${(lat * 1000).roundToInt()}_${(lng * 1000).roundToInt()}"
        val now = System.currentTimeMillis()
        reverseGeocodeCache[key]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext it.value
        }

        // 1. Try Android platform Geocoder first
        val platformAddress = reverseGeocodeWithPlatform(lat, lng)
        if (!platformAddress.isNullOrBlank()) {
            reverseGeocodeCache[key] = TimedCacheEntry(platformAddress, now + 5 * 60_000L)
            return@withContext platformAddress
        }

        // 2. Fallback to OpenStreetMap Nominatim reverse geocoding (rate-limited + circuit-protected)
        val nomAddress = nominatimCircuitBreaker.execute(
            operation = {
                executeWithRetry(maxAttempts = 2) {
                    throttleNominatim()
                    val url = String.format(
                        Locale.US,
                        "${config.nominatimBaseUrl}/reverse?format=jsonv2&lat=%.6f&lon=%.6f&zoom=16",
                        lat,
                        lng
                    )
                    val (code, body) = executeCompressedJsonGet(url)
                    if (body != null) {
                        RealMapEngine.parseNominatimReverseJson(body)
                    } else {
                        if (code == 429 || code >= 500) {
                            throw IllegalStateException("Nominatim reverse HTTP $code")
                        }
                        null
                    }
                }
            },
            fallback = { null }
        )
        if (!nomAddress.isNullOrBlank()) {
            reverseGeocodeCache[key] = TimedCacheEntry(nomAddress, now + 5 * 60_000L)
        }
        nomAddress
    }

    suspend fun fetchNearbyEmergencyPlaces(
        lat: Double,
        lng: Double,
        radiusMeters: Int = 5000
    ): Result<List<RealPlaceItem>> = withContext(Dispatchers.IO) {
        if (!RealMapEngine.isUsableRealCoordinate(lat, lng)) {
            return@withContext Result.failure(IllegalArgumentException("Real GPS coordinates required to search nearby places."))
        }

        val cacheKey = "${(lat * 500).roundToInt()}_${(lng * 500).roundToInt()}_$radiusMeters"
        val now = System.currentTimeMillis()
        nearbyPlacesCache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext Result.success(it.value)
        }

        val query = buildString {
            append("[out:json][timeout:12];(")
            append("nwr[\"amenity\"~\"^(police|hospital|clinic|pharmacy|fire_station|bus_station|rescue_station|social_facility)$\"](around:$radiusMeters,$lat,$lng);")
            append("nwr[\"emergency\"=\"ambulance_station\"](around:$radiusMeters,$lat,$lng);")
            append("nwr[\"healthcare\"=\"clinic\"](around:$radiusMeters,$lat,$lng);")
            append("nwr[\"railway\"~\"^(station|subway_entrance)$\"](around:$radiusMeters,$lat,$lng);")
            append(");out center 80;")
        }
        val encodedQuery = URLEncoder.encode(query, "UTF-8")

        val breakerResult = runCatching {
            overpassCircuitBreaker.execute(
                operation = {
                    var lastError: Throwable? = null
                    for (base in config.overpassEndpoints) {
                        val url = "$base?data=$encodedQuery"
                        for (attempt in 1..2) {
                            try {
                                val (code, body) = executeCompressedJsonGet(url)
                                if (body != null) {
                                    val places = RealMapEngine.parseOverpassPlacesJson(body, lat, lng)
                                    nearbyPlacesCache[cacheKey] = TimedCacheEntry(places, now + 5 * 60_000L)
                                    return@execute places
                                } else {
                                    lastError = IllegalStateException("Overpass HTTP $code")
                                    if (code == 429 || code >= 500) {
                                        delay(400L * attempt)
                                    } else {
                                        break
                                    }
                                }
                            } catch (e: Exception) {
                                lastError = e
                                Log.w(MAP_SVC_TAG, "Overpass endpoint failed (attempt $attempt): ${e::class.java.simpleName}")
                                if (attempt < 2) delay(400L)
                            }
                        }
                    }
                    throw (lastError ?: IllegalStateException("Unable to load nearby emergency places."))
                }
            )
        }
        breakerResult
    }

    suspend fun calculateRoutes(
        originLat: Double,
        originLng: Double,
        destLat: Double,
        destLng: Double,
        destinationName: String,
        reports: List<CommunityReport>,
        activeEvents: List<EmergencyEventRecord>,
        nearbyPlaces: List<RealPlaceItem>,
        safetyZones: List<SafetyZoneArea> = emptyList()
    ): Result<List<RealRouteResult>> = withContext(Dispatchers.IO) {
        if (!RealMapEngine.isUsableRealCoordinate(originLat, originLng) ||
            !RealMapEngine.isUsableRealCoordinate(destLat, destLng)
        ) {
            return@withContext Result.failure(IllegalArgumentException("Valid origin and destination GPS coordinates are required."))
        }

        val heatPoints = RealMapEngine.computeCrimeHeatmapPoints(reports, activeEvents)
        val cacheKey = "${(originLat * 1000).roundToInt()}_${(originLng * 1000).roundToInt()}_${(destLat * 1000).roundToInt()}_${(destLng * 1000).roundToInt()}_${heatPoints.size}_${safetyZones.size}"
        val now = System.currentTimeMillis()
        routeCache[cacheKey]?.takeIf { it.expiresAtMs > now }?.let {
            return@withContext Result.success(it.value)
        }

        // Primary: dedicated OSRM Foot profile (real walking geometry & duration).
        // Fallback: public OSRM road driving server — explicitly labelled as Driving so mode is never misrepresented.
        val providers = listOf(
            Triple(config.osrmFootBaseUrl, "Walking", "OSRM Foot Routing"),
            Triple(config.osrmFallbackDrivingBaseUrl, "Driving (fallback)", "OSRM Road Routing")
        )

        val routeResult = runCatching {
            osrmCircuitBreaker.execute(
                operation = {
                    var lastError: Throwable? = null
                    for ((baseUrl, travelMode, providerLabel) in providers) {
                        val url = String.format(
                            Locale.US,
                            "%s/%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true&alternatives=3",
                            baseUrl, originLng, originLat, destLng, destLat
                        )
                        try {
                            val (code, body) = executeCompressedJsonGet(url)
                            if (body == null) {
                                lastError = IllegalStateException("$providerLabel HTTP $code")
                            } else {
                                var routes = RealMapEngine.parseOsrmRoutesJson(
                                    json = body,
                                    destinationName = destinationName,
                                    heatPoints = heatPoints,
                                    nearbyPlaces = nearbyPlaces,
                                    reports = reports,
                                    activeEvents = activeEvents,
                                    safetyZones = safetyZones
                                ).map { it.copy(travelMode = travelMode, routeProvider = providerLabel) }

                                // If OSRM returned only 1 route and it crosses a reported risk spot, try a genuine detour via nearest verified safe place
                                if (routes.size == 1 && routes.first().heatmapWarnings > 0) {
                                    val midLat = (originLat + destLat) / 2.0
                                    val midLng = (originLng + destLng) / 2.0
                                    val detourAnchor = nearbyPlaces
                                        .filter { it.verifiedSource && RealMapEngine.haversineMeters(midLat, midLng, it.latitude, it.longitude) <= 2500.0 }
                                        .minByOrNull { RealMapEngine.haversineMeters(midLat, midLng, it.latitude, it.longitude) }
                                    if (detourAnchor != null) {
                                        val detourUrl = String.format(
                                            Locale.US,
                                            "%s/%.6f,%.6f;%.6f,%.6f;%.6f,%.6f?overview=full&geometries=geojson&steps=true",
                                            baseUrl,
                                            originLng, originLat,
                                            detourAnchor.longitude, detourAnchor.latitude,
                                            destLng, destLat
                                        )
                                        val (_, detourBody) = runCatching { executeCompressedJsonGet(detourUrl) }.getOrDefault(0 to null)
                                        if (detourBody != null) {
                                            val detourRoutes = RealMapEngine.parseOsrmRoutesJson(
                                                json = detourBody,
                                                destinationName = destinationName,
                                                heatPoints = heatPoints,
                                                nearbyPlaces = nearbyPlaces,
                                                reports = reports,
                                                activeEvents = activeEvents,
                                                safetyZones = safetyZones
                                            ).map { it.copy(id = "osrm_safe_detour", travelMode = travelMode, routeProvider = providerLabel) }
                                            if (detourRoutes.isNotEmpty()) {
                                                val combined = (routes + detourRoutes.first())
                                                    .sortedWith(compareByDescending<RealRouteResult> { it.safetyScore }.thenBy { it.etaMinutes })
                                                val shortestId = combined.minWithOrNull(compareBy<RealRouteResult> { it.distanceKm }.thenBy { it.etaMinutes })?.id
                                                routes = combined.mapIndexed { idx, r ->
                                                    val isShortest = r.id == shortestId
                                                    val type = when {
                                                        idx == 0 -> "SAFEST_LIT"
                                                        isShortest -> "FASTEST"
                                                        else -> "BALANCED"
                                                    }
                                                    val label = when {
                                                        type == "SAFEST_LIT" -> "Safest Route (${r.heatmapWarnings} alerts)"
                                                        type == "FASTEST" -> "Shortest Route (${r.etaMinutes} min)"
                                                        else -> "Alternative Route ${idx + 1}"
                                                    }
                                                    r.copy(routeType = type, label = label, isShortest = isShortest)
                                                }
                                            }
                                        }
                                    }
                                }

                                if (routes.isNotEmpty()) {
                                    routeCache[cacheKey] = TimedCacheEntry(routes, now + 3 * 60_000L)
                                    return@execute routes
                                } else {
                                    lastError = IllegalStateException("No route returned between these coordinates.")
                                }
                            }
                        } catch (e: Exception) {
                            lastError = e
                            Log.w(MAP_SVC_TAG, "$providerLabel failed: ${e::class.java.simpleName}")
                        }
                    }
                    throw (lastError ?: IllegalStateException("Unable to calculate live route."))
                }
            )
        }
        routeResult
    }

    private suspend fun geocodeWithPlatform(query: String): List<RealSearchResult> {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context, Locale.getDefault())
        return try {
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(query, 6) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocationName(query, 6).orEmpty()
            }
            addresses.mapIndexedNotNull { idx, addr ->
                if (!RealMapEngine.isUsableRealCoordinate(addr.latitude, addr.longitude)) return@mapIndexedNotNull null
                val full = (0..addr.maxAddressLineIndex).mapNotNull { addr.getAddressLine(it) }.joinToString(", ")
                val short = addr.featureName?.takeIf { it.isNotBlank() }
                    ?: addr.subLocality?.takeIf { it.isNotBlank() }
                    ?: addr.locality?.takeIf { it.isNotBlank() }
                    ?: full.substringBefore(",")
                RealSearchResult(
                    id = "geo_$idx",
                    shortName = short.ifBlank { query },
                    displayName = full.ifBlank { short },
                    latitude = addr.latitude,
                    longitude = addr.longitude
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private suspend fun reverseGeocodeWithPlatform(lat: Double, lng: Double): String? {
        if (!Geocoder.isPresent()) return null
        val geocoder = Geocoder(context, Locale.getDefault())
        return try {
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocation(lat, lng, 1) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }
            } else {
                @Suppress("DEPRECATION")
                geocoder.getFromLocation(lat, lng, 1).orEmpty()
            }
            val addr = addresses.firstOrNull() ?: return null
            val parts = listOfNotNull(
                addr.thoroughfare?.takeIf { it.isNotBlank() },
                addr.subLocality?.takeIf { it.isNotBlank() },
                addr.locality?.takeIf { it.isNotBlank() },
                addr.adminArea?.takeIf { it.isNotBlank() }
            ).distinct()
            if (parts.isNotEmpty()) parts.joinToString(", ") else addr.getAddressLine(0)
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Builds ordered HTTPS tile URLs without ever hitting unauthenticated CARTO endpoints
 * (which return "API KEY REQUIRED" watermark PNGs when no key is supplied).
 */
object MapTileUrlBuilder {
    private val PLACEHOLDER_KEYS = setOf(
        "YOUR_CARTO_API_KEY",
        "REPLACE_ME",
        "CHANGEME",
        "NONE",
        "NULL",
        "TODO"
    )

    fun isUsableCartoKey(rawKey: String): Boolean {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return false
        return clean.uppercase(Locale.US) !in PLACEHOLDER_KEYS
    }

    fun buildTileUrls(z: Int, wrappedX: Int, y: Int, cartoApiKey: String = ""): List<String> {
        val sub = when ((wrappedX + y) % 3) {
            0 -> "a"
            1 -> "b"
            else -> "c"
        }
        val cleanKey = cartoApiKey.trim()
        val urls = ArrayList<String>(4)
        if (isUsableCartoKey(cleanKey)) {
            val encodedKey = URLEncoder.encode(cleanKey, "UTF-8")
            urls += "https://$sub.basemaps.cartocdn.com/rastertiles/voyager/$z/$wrappedX/$y@2x.png?key=$encodedKey"
        }
        urls += "https://tile.openstreetmap.org/$z/$wrappedX/$y.png"
        urls += "https://$sub.tile.openstreetmap.org/$z/$wrappedX/$y.png"
        return urls
    }
}

/**
 * High-performance live + offline raster tile repository.
 * Checks: 1) Memory LRU cache -> 2) Downloaded offline region tiles -> 3) Local disk cache (v2)
 * -> 4) Authenticated CARTO Voyager (if valid CARTO_API_KEY configured) / OpenStreetMap standard tiles.
 */
class LiveMapTileRepository(
    private val context: Context,
    private val cartoApiKey: String = runCatching { com.example.BuildConfig.CARTO_API_KEY }.getOrDefault("")
) {

    val hasCartoApiKey: Boolean = MapTileUrlBuilder.isUsableCartoKey(cartoApiKey)
    val attributionLabel: String = if (hasCartoApiKey) {
        "© CARTO · © OpenStreetMap contributors"
    } else {
        "© OpenStreetMap contributors"
    }

    private val memoryCache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    // Bump cache directory to v2 so any previously cached "API KEY REQUIRED" watermark PNGs are ignored
    private val diskCacheDir = File(context.cacheDir, "live_map_tiles_v2").apply { mkdirs() }
    private val offlineMapsRoot = File(context.filesDir, "offline_maps")
    private val inFlightTiles = ConcurrentHashMap<String, CompletableDeferred<Bitmap?>>()
    private val tileNetworkSemaphore = Semaphore(6)

    init {
        val legacyCacheDir = File(context.cacheDir, "live_map_tiles")
        if (legacyCacheDir.exists()) {
            runCatching { legacyCacheDir.deleteRecursively() }
        }
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    fun getMemoryCachedTile(z: Int, x: Int, y: Int): Bitmap? = memoryCache.get("$z/$x/$y")

    suspend fun loadTile(z: Int, x: Int, y: Int): Bitmap? {
        val maxIndex = (1 shl z) - 1
        if (z < 1 || z > 19 || y < 0 || y > maxIndex) return null
        val wrappedX = ((x % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1)
        val key = "$z/$wrappedX/$y"

        memoryCache.get(key)?.let { return it }

        inFlightTiles[key]?.let { existing ->
            return runCatching { existing.await() }.getOrNull()
        }

        val deferred = CompletableDeferred<Bitmap?>()
        val prev = inFlightTiles.putIfAbsent(key, deferred)
        if (prev != null) {
            return runCatching { prev.await() }.getOrNull()
        }

        return try {
            val loaded = withContext(Dispatchers.IO) {
                loadTileInternal(z, wrappedX, y, key)
            }
            deferred.complete(loaded)
            loaded
        } catch (t: Throwable) {
            deferred.complete(null)
            null
        } finally {
            inFlightTiles.remove(key, deferred)
        }
    }

    private suspend fun loadTileInternal(z: Int, wrappedX: Int, y: Int, key: String): Bitmap? {
        memoryCache.get(key)?.let { return it }

        // 1. Check any user-downloaded offline map region first
        findOfflineTile(z, wrappedX, y)?.let { file ->
            decodeBitmap(file)?.let { bmp ->
                memoryCache.put(key, bmp)
                return bmp
            }
        }

        // 2. Check live disk cache
        val cachedFile = File(diskCacheDir, "$z/${wrappedX}_$y.png")
        if (cachedFile.exists() && cachedFile.length() > 128L) {
            decodeBitmap(cachedFile)?.let { bmp ->
                memoryCache.put(key, bmp)
                return bmp
            }
        }

        // 3. Download live crisp street tile (OpenStreetMap or authenticated CARTO Voyager)
        val urls = MapTileUrlBuilder.buildTileUrls(z, wrappedX, y, cartoApiKey)
        return tileNetworkSemaphore.withPermit {
            for (rawUrl in urls) {
                try {
                    val safeUrl = TransportCompression.requireHttpsUrl(rawUrl)
                    val req = Request.Builder()
                        .url(safeUrl)
                        .header("User-Agent", SAFEHER_USER_AGENT)
                        .header("Accept", "image/png,image/*;q=0.8")
                        .build()
                    httpClient.newCall(req).execute().use { resp ->
                        if (resp.isSuccessful) {
                            val bytes = resp.body?.bytes()
                            if (bytes != null && bytes.size > 128 && isPngBytes(bytes)) {
                                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                                if (bmp != null) {
                                    cachedFile.parentFile?.mkdirs()
                                    runCatching {
                                        cachedFile.writeBytes(bytes)
                                        enforceDiskCacheLimitIfNeeded()
                                    }
                                    memoryCache.put(key, bmp)
                                    return@withPermit bmp
                                }
                            }
                        } else {
                            Log.w(MAP_SVC_TAG, "Tile HTTP ${resp.code} at z=$z")
                        }
                    }
                } catch (e: Exception) {
                    Log.w(MAP_SVC_TAG, "Tile load error at z=$z: ${e::class.java.simpleName}")
                }
            }
            null
        }
    }

    private fun isPngBytes(bytes: ByteArray): Boolean {
        if (bytes.size < 16) return false
        return bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
    }

    private val writesSinceEviction = AtomicLong(0L)

    companion object {
        private const val MAX_DISK_CACHE_BYTES = 100L * 1024L * 1024L // 100 MB cap
        private const val TARGET_AFTER_EVICTION_BYTES = 80L * 1024L * 1024L
    }

    private fun enforceDiskCacheLimitIfNeeded() {
        if (writesSinceEviction.incrementAndGet() % 40L != 0L) return
        runCatching {
            val allFiles = diskCacheDir.walkTopDown().filter { it.isFile }.toList()
            var totalBytes = allFiles.sumOf { it.length() }
            if (totalBytes <= MAX_DISK_CACHE_BYTES) return
            val oldestFirst = allFiles.sortedBy { it.lastModified() }
            for (file in oldestFirst) {
                if (totalBytes <= TARGET_AFTER_EVICTION_BYTES) break
                val len = file.length()
                if (file.delete()) {
                    totalBytes -= len
                }
            }
        }
    }

    private fun findOfflineTile(z: Int, x: Int, y: Int): File? {
        if (!offlineMapsRoot.exists()) return null
        val regions = offlineMapsRoot.listFiles { f -> f.isDirectory } ?: return null
        for (region in regions) {
            val candidate = File(region, "$z/$x/$y.png")
            if (candidate.exists() && candidate.length() > 128L) return candidate
        }
        return null
    }

    private fun decodeBitmap(file: File): Bitmap? {
        return try {
            BitmapFactory.decodeFile(file.absolutePath)
        } catch (_: Exception) {
            null
        }
    }
}
