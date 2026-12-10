package com.example

import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.EmergencyLocationPayload
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.MapItemPayload
import com.example.features.maps.MapMarkerClusterer
import com.example.features.maps.MapTileUrlBuilder
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pure-JVM unit tests verifying SafeHer's zero-fake-data GIS parsers (Nominatim, Overpass, OSRM)
 * and real Firestore-backed Crime & Safety Density Heatmap computation.
 */
class RealMapAndHeatmapTest {

    @Test
    fun coordinateValidator_rejectsNullIslandNaNAndOutOfBounds() {
        assertFalse(RealMapEngine.isUsableRealCoordinate(0.0, 0.0))
        assertFalse(RealMapEngine.isUsableRealCoordinate(Double.NaN, 72.8))
        assertFalse(RealMapEngine.isUsableRealCoordinate(95.0, 72.8))
        assertFalse(RealMapEngine.isUsableRealCoordinate(19.07, 185.0))
        assertTrue(RealMapEngine.isUsableRealCoordinate(19.0760, 72.8777))
        assertTrue(RealMapEngine.isUsableRealCoordinate(-33.8688, 151.2093))
    }

    @Test
    fun haversineMeters_computesAccurateRealWorldDistance() {
        // Mumbai Airport to Powai (~5.2 km)
        val dist = RealMapEngine.haversineMeters(19.0896, 72.8656, 19.1197, 72.9051)
        assertTrue("Expected ~5.2 km, got $dist", dist in 4800.0..5800.0)
        assertEquals("450 m", RealMapEngine.formatDistance(450.0))
        assertTrue(RealMapEngine.formatDistance(2350.0).endsWith("km"))
    }

    @Test
    fun crimeHeatmap_emptyFirestoreProducesZeroHotspots_noFakeData() {
        val points = RealMapEngine.computeCrimeHeatmapPoints(
            reports = emptyList(),
            activeEvents = emptyList()
        )
        assertTrue("Heatmap must never fabricate points when Firestore is empty", points.isEmpty())
    }

    @Test
    fun crimeHeatmap_weightsHighSeverityAndActiveSosAndExcludesResolvedOrUnlocated() {
        val reports = listOf(
            CommunityReport(
                id = "r_high",
                category = "HARASSMENT",
                severity = "HIGH",
                status = "OPEN",
                latitude = 19.1136,
                longitude = 72.8697,
                hasRealCoordinates = true
            ),
            CommunityReport(
                id = "r_med",
                category = "POOR_LIGHTING",
                severity = "MEDIUM",
                status = "OPEN",
                latitude = 19.1180,
                longitude = 72.8720,
                hasRealCoordinates = true
            ),
            CommunityReport(
                id = "r_resolved",
                category = "HARASSMENT",
                severity = "HIGH",
                status = "RESOLVED",
                latitude = 19.1200,
                longitude = 72.8750,
                hasRealCoordinates = true
            ),
            CommunityReport(
                id = "r_safe_haven",
                category = "SAFE_HAVEN",
                severity = "LOW",
                status = "OPEN",
                latitude = 19.1220,
                longitude = 72.8760,
                hasRealCoordinates = true
            ),
            CommunityReport(
                id = "r_no_coords",
                category = "UNSAFE_LOCATION",
                severity = "HIGH",
                status = "OPEN",
                latitude = 0.0,
                longitude = 0.0,
                hasRealCoordinates = false
            )
        )
        val activeEvents = listOf(
            EmergencyEventRecord(
                id = "ev_1",
                incidentId = "ev_1",
                status = "ACTIVE",
                emergencyType = "NORMAL",
                location = EmergencyLocationPayload(
                    latitude = 19.1100,
                    longitude = 72.8680,
                    label = "Andheri Station",
                    available = true
                )
            )
        )

        val heat = RealMapEngine.computeCrimeHeatmapPoints(reports, activeEvents)
        // r_resolved & r_no_coords excluded; r_high, r_med, r_safe_haven (safe flag), sos_ev_1 included
        assertEquals(4, heat.size)
        val sosPt = heat.first { it.id == "sos_ev_1" }
        val highPt = heat.first { it.id == "report_r_high" }
        val medPt = heat.first { it.id == "report_r_med" }
        val safePt = heat.first { it.id == "report_r_safe_haven" }
        assertEquals(1.0f, sosPt.weight, 0.001f)
        assertTrue(highPt.weight > medPt.weight)
        assertTrue(safePt.isSafeHaven)
        assertFalse(highPt.isSafeHaven)
    }

    @Test
    fun overpassParser_parsesRealPoliceHospitalAndTransitSortedByDistance() {
        val json = """
            {
              "elements": [
                {
                  "type": "node",
                  "id": 101,
                  "lat": 19.1150,
                  "lon": 72.8700,
                  "tags": { "amenity": "hospital", "name": "City Care Hospital", "phone": "+912212345678", "opening_hours": "24/7" }
                },
                {
                  "type": "way",
                  "id": 202,
                  "center": { "lat": 19.1140, "lon": 72.8698 },
                  "tags": { "amenity": "police", "name": "Andheri Police Station", "addr:street": "Andheri Road" }
                },
                {
                  "type": "node",
                  "id": 303,
                  "lat": 19.1200,
                  "lon": 72.8800,
                  "tags": { "railway": "station", "name": "Andheri Metro" }
                }
              ]
            }
        """.trimIndent()

        val places = RealMapEngine.parseOverpassPlacesJson(json, originLat = 19.1136, originLng = 72.8697)
        assertEquals(3, places.size)
        assertEquals("POLICE", places[0].type)
        assertEquals("Andheri Police Station", places[0].name)
        assertEquals("HOSPITAL", places[1].type)
        assertTrue(places[1].open24x7)
        assertEquals("TRANSIT", places[2].type)
        assertTrue(places[0].distanceMeters <= places[1].distanceMeters)
        assertTrue(places[1].distanceMeters <= places[2].distanceMeters)
    }

    @Test
    fun nominatimParser_extractsCoordinatesAndDisplayNames() {
        val json = """
            [
              {
                "place_id": 555,
                "lat": "19.1136",
                "lon": "72.8697",
                "name": "Andheri East",
                "display_name": "Andheri East, Mumbai Suburban, Maharashtra, India",
                "type": "suburb"
              },
              {
                "place_id": 556,
                "lat": "0.0",
                "lon": "0.0",
                "display_name": "Invalid Null Island"
              }
            ]
        """.trimIndent()

        val results = RealMapEngine.parseNominatimSearchJson(json)
        assertEquals(1, results.size)
        assertEquals("Andheri East", results.first().shortName)
        assertEquals(19.1136, results.first().latitude, 0.0001)
    }

    @Test
    fun osrmRouteScoring_penalizesRoutesCrossingHighRiskHeatmapHotspots() {
        val hazardReport = CommunityReport(
            id = "hz_1",
            category = "HARASSMENT",
            severity = "HIGH",
            status = "OPEN",
            latitude = 19.1162,
            longitude = 72.8740,
            hasRealCoordinates = true
        )
        val heatPoints = RealMapEngine.computeCrimeHeatmapPoints(listOf(hazardReport), emptyList())
        val safePlace = RealPlaceItem(
            id = "pol_1",
            name = "Main Police Post",
            type = "POLICE",
            phone = "100",
            address = "Main Rd",
            latitude = 19.1200,
            longitude = 72.8710,
            distanceMeters = 200.0,
            etaMinutes = 3,
            open24x7 = true
        )
        val osrmJson = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 1200.0,
                  "duration": 900.0,
                  "geometry": { "type": "LineString", "coordinates": [[72.8697, 19.1136], [72.8740, 19.1162], [72.8790, 19.1190]] },
                  "legs": [{ "summary": "Shortcut Alley", "steps": [] }]
                },
                {
                  "distance": 1350.0,
                  "duration": 1000.0,
                  "geometry": { "type": "LineString", "coordinates": [[72.8697, 19.1136], [72.8710, 19.1200], [72.8790, 19.1190]] },
                  "legs": [{ "summary": "Police Station Road", "steps": [] }]
                }
              ]
            }
        """.trimIndent()

        val routes = RealMapEngine.parseOsrmRoutesJson(
            json = osrmJson,
            destinationName = "Target Plaza",
            heatPoints = heatPoints,
            nearbyPlaces = listOf(safePlace)
        )
        assertEquals(2, routes.size)
        assertEquals(0, routes.first().heatmapWarnings)
        assertTrue(routes.first().safetyScore > routes.last().safetyScore)
        assertTrue(routes.last().heatmapWarnings >= 1)
    }

    @Test
    fun mapTileUrlBuilder_excludesUnauthenticatedCartoWhenKeyBlank_andUsesOpenStreetMap() {
        val urls = MapTileUrlBuilder.buildTileUrls(z = 14, wrappedX = 11508, y = 7352, cartoApiKey = "")
        assertTrue(urls.none { it.contains("cartocdn.com") })
        assertTrue(urls.any { it.startsWith("https://tile.openstreetmap.org/14/11508/7352.png") })
    }

    @Test
    fun mapTileUrlBuilder_includesAuthenticatedCartoFirstWhenKeyProvided() {
        val urls = MapTileUrlBuilder.buildTileUrls(z = 14, wrappedX = 11508, y = 7352, cartoApiKey = "demo_key_123")
        assertTrue(urls.first().contains("basemaps.cartocdn.com"))
        assertTrue(urls.first().contains("?key=demo_key_123"))
        assertTrue(urls.any { it.contains("tile.openstreetmap.org") })
    }

    @Test
    fun mapMarkerClusterer_groupsNearbyAndIdenticalCoordinates_andExpandsAtHigherZoom() {
        val r1 = CommunityReport(
            id = "rep_a",
            category = "HARASSMENT",
            severity = "HIGH",
            status = "OPEN",
            latitude = 19.1136,
            longitude = 72.8697,
            hasRealCoordinates = true
        )
        val r2 = CommunityReport(
            id = "rep_b",
            category = "POOR_LIGHTING",
            severity = "MEDIUM",
            status = "OPEN",
            latitude = 19.1140,
            longitude = 72.8701,
            hasRealCoordinates = true
        )
        val r3 = CommunityReport(
            id = "rep_c_far",
            category = "SAFE_HAVEN",
            severity = "LOW",
            status = "OPEN",
            latitude = 19.2500,
            longitude = 72.9900,
            hasRealCoordinates = true
        )
        val inputs = listOf(
            MapItemPayload.Incident(r1),
            MapItemPayload.Incident(r2),
            MapItemPayload.Incident(r3)
        )

        val zoomedOutClusters = MapMarkerClusterer.clusterItems(inputs, zoom = 11.0f)
        assertEquals(2, zoomedOutClusters.size)
        val grouped = zoomedOutClusters.first { it.isCluster }
        assertEquals(2, grouped.count)

        val zoomedInClusters = MapMarkerClusterer.clusterItems(inputs, zoom = 16.5f)
        assertEquals(3, zoomedInClusters.size)
        assertTrue(zoomedInClusters.none { it.isCluster })
    }

    @Test
    fun mapMarkerClusterer_countsVisibleHeatPointsWithinViewport() {
        val near = CrimeHeatPoint(
            id = "h1",
            latitude = 19.1136,
            longitude = 72.8697,
            weight = 0.9f,
            category = "HARASSMENT",
            severity = "HIGH",
            isSafeHaven = false,
            label = "Near"
        )
        val far = CrimeHeatPoint(
            id = "h2",
            latitude = 28.6139,
            longitude = 77.2090,
            weight = 0.9f,
            category = "HARASSMENT",
            severity = "HIGH",
            isSafeHaven = false,
            label = "Delhi"
        )
        val visible = MapMarkerClusterer.countVisibleHeatPoints(
            heatPoints = listOf(near, far),
            centerLat = 19.1136,
            centerLng = 72.8697,
            zoom = 14.0f,
            viewportWidthPx = 1080f,
            viewportHeightPx = 1920f
        )
        assertEquals(1, visible)
    }

    @Test
    fun mapTileUrlBuilder_rejectsPlaceholderKeysAndOmitsUnauthenticatedCartoEndpoints() {
        val placeholders = listOf("", "   ", "YOUR_CARTO_API_KEY", "replace_me", "NONE", "todo", "null")
        for (placeholder in placeholders) {
            assertFalse("Expected '$placeholder' to be rejected", MapTileUrlBuilder.isUsableCartoKey(placeholder))
            val urls = MapTileUrlBuilder.buildTileUrls(z = 13, wrappedX = 5754, y = 3676, cartoApiKey = placeholder)
            assertTrue(
                "Placeholder '$placeholder' must never emit cartocdn URL",
                urls.none { it.contains("cartocdn.com") }
            )
            assertTrue(urls.any { it.contains("tile.openstreetmap.org/13/5754/3676.png") })
        }
        assertTrue(MapTileUrlBuilder.isUsableCartoKey("carto_live_abc123"))
    }

    @Test
    fun crimeHeatmap_combinesOwnerAndIncomingEmergencyEventsWithoutDuplicates() {
        val ownEvent = EmergencyEventRecord(
            id = "ev_own",
            incidentId = "ev_own",
            status = "ACTIVE",
            emergencyType = "NORMAL",
            location = EmergencyLocationPayload(19.1100, 72.8680, "Andheri East", true)
        )
        val incomingSharedEvent = EmergencyEventRecord(
            id = "ev_guardian_alert",
            incidentId = "ev_guardian_alert",
            status = "ACTIVE",
            emergencyType = "SILENT",
            location = EmergencyLocationPayload(19.1200, 72.8710, "Bandra West", true)
        )
        val resolvedEvent = EmergencyEventRecord(
            id = "ev_closed",
            incidentId = "ev_closed",
            status = "RESOLVED",
            emergencyType = "NORMAL",
            location = EmergencyLocationPayload(19.1300, 72.8750, "Dadar", true)
        )
        val combined = (listOf(ownEvent, incomingSharedEvent, resolvedEvent) + listOf(ownEvent)).distinctBy { it.id }
        val points = RealMapEngine.computeCrimeHeatmapPoints(reports = emptyList(), activeEvents = combined)
        assertEquals(2, points.size)
        assertTrue(points.any { it.id == "sos_ev_own" })
        assertTrue(points.any { it.id == "sos_ev_guardian_alert" })
        assertTrue(points.none { it.id == "sos_ev_closed" })
    }
}
