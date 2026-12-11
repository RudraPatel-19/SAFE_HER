package com.example

import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.EmergencyLocationPayload
import com.example.data.cloud.SafetyAreaRecord
import com.example.data.cloud.VerifiedSafePlaceRecord
import com.example.features.maps.DataConfidenceLevel
import com.example.features.maps.MapsKeyValidator
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.SafetyZoneEngine
import com.example.features.maps.SafetyZoneRiskLevel
import com.google.firebase.Timestamp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafetyZoneAndSmartRouteTest {

    @Test
    fun zeroIncidentsAndZeroVerifiedServices_isAlwaysInsufficientData_neverClassifiedSafe() {
        val zone = SafetyZoneEngine.evaluateZone(
            id = "empty_zone",
            name = "Uncharted Block",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 450.0,
            firestoreArea = null,
            reports = emptyList(),
            activeEvents = emptyList(),
            safePlaces = emptyList(),
            placesLastUpdatedMs = null,
            isOfflineMode = false
        )

        assertEquals(SafetyZoneRiskLevel.INSUFFICIENT_DATA, zone.riskLevel)
        assertEquals(DataConfidenceLevel.INSUFFICIENT, zone.confidence)
        assertNull("Safety score must be null when data is insufficient", zone.safetyScore)
        assertEquals(0, zone.signalCount)
        assertTrue(zone.summaryReason.contains("Absence of incident reports", ignoreCase = true))
    }

    @Test
    fun unverifiedOpenSafeHavenReport_neverCreatesGreenSafeZone() {
        val unverifiedHaven = CommunityReport(
            id = "rep_unverified",
            category = "SAFE_HAVEN",
            severity = "LOW",
            locationLabel = "Unverified Shop",
            latitude = 28.6139,
            longitude = 77.2090,
            hasRealCoordinates = true,
            status = "OPEN", // Not REVIEWED
            createdAt = Timestamp.now()
        )

        val zone = SafetyZoneEngine.evaluateZone(
            id = "unverified_zone",
            name = "Unverified Haven Block",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 450.0,
            firestoreArea = null,
            reports = listOf(unverifiedHaven),
            activeEvents = emptyList(),
            safePlaces = emptyList(),
            placesLastUpdatedMs = null,
            isOfflineMode = false
        )

        assertEquals(SafetyZoneRiskLevel.INSUFFICIENT_DATA, zone.riskLevel)
        assertNull(zone.safetyScore)
    }

    @Test
    fun verifiedEmergencyServicesWithZeroRiskReports_classifiedSaferWithRealConfidence() {
        val now = System.currentTimeMillis()
        val police = RealPlaceItem(
            id = "pol_1",
            name = "Central Police Station",
            type = "POLICE",
            phone = "100",
            address = "Main Road",
            latitude = 28.6140,
            longitude = 77.2092,
            distanceMeters = 120.0,
            etaMinutes = 2,
            open24x7 = true,
            verifiedSource = true
        )
        val hospital = RealPlaceItem(
            id = "hosp_1",
            name = "City General Hospital",
            type = "HOSPITAL",
            phone = "102",
            address = "Health Ave",
            latitude = 28.6150,
            longitude = 77.2100,
            distanceMeters = 220.0,
            etaMinutes = 3,
            open24x7 = true,
            verifiedSource = true
        )

        val zone = SafetyZoneEngine.evaluateZone(
            id = "safe_hub_zone",
            name = "Civic Hub",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 450.0,
            firestoreArea = null,
            reports = emptyList(),
            activeEvents = emptyList(),
            safePlaces = listOf(police, hospital),
            placesLastUpdatedMs = now,
            isOfflineMode = false,
            nowMs = now
        )

        assertEquals(SafetyZoneRiskLevel.SAFER, zone.riskLevel)
        assertNotNull(zone.safetyScore)
        assertTrue(zone.safetyScore!! >= 75)
        assertEquals(DataConfidenceLevel.MEDIUM, zone.confidence)
        assertEquals(2, zone.availableServices.size)
        assertFalse(zone.isOutdated)
    }

    @Test
    fun highSeverityReportsOrActiveSos_classifiedHigherRiskRed() {
        val now = System.currentTimeMillis()
        val activeSos = EmergencyEventRecord(
            id = "sos_1",
            incidentId = "INC-1",
            status = "ACTIVE",
            location = EmergencyLocationPayload(
                latitude = 28.6141,
                longitude = 77.2091,
                label = "Station Alley",
                available = true
            ),
            createdAt = Timestamp.now()
        )
        val highReport = CommunityReport(
            id = "rep_high",
            category = "HARASSMENT",
            severity = "HIGH",
            locationLabel = "Station Alley",
            latitude = 28.6142,
            longitude = 77.2092,
            hasRealCoordinates = true,
            status = "OPEN",
            createdAt = Timestamp.now()
        )

        val zone = SafetyZoneEngine.evaluateZone(
            id = "high_risk_zone",
            name = "Station Alley",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 450.0,
            firestoreArea = null,
            reports = listOf(highReport),
            activeEvents = listOf(activeSos),
            safePlaces = emptyList(),
            placesLastUpdatedMs = now,
            isOfflineMode = false,
            nowMs = now
        )

        assertEquals(SafetyZoneRiskLevel.HIGHER_RISK, zone.riskLevel)
        assertNotNull(zone.safetyScore)
        assertTrue(zone.safetyScore!! < 50)
        assertEquals(1, zone.activeSosCount)
        assertEquals(1, zone.recentReports.size)
    }

    @Test
    fun moderateReportWithoutVerifiedSupport_classifiedModerateRiskYellowOrange() {
        val now = System.currentTimeMillis()
        val lightingReport = CommunityReport(
            id = "rep_light",
            category = "POOR_LIGHTING",
            severity = "MEDIUM",
            locationLabel = "Park Lane",
            latitude = 28.6141,
            longitude = 77.2091,
            hasRealCoordinates = true,
            status = "OPEN",
            createdAt = Timestamp.now()
        )

        val zone = SafetyZoneEngine.evaluateZone(
            id = "mod_zone",
            name = "Park Lane",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 450.0,
            firestoreArea = null,
            reports = listOf(lightingReport),
            activeEvents = emptyList(),
            safePlaces = emptyList(),
            placesLastUpdatedMs = null,
            isOfflineMode = false,
            nowMs = now
        )

        assertEquals(SafetyZoneRiskLevel.MODERATE_RISK, zone.riskLevel)
        assertNotNull(zone.safetyScore)
        assertTrue(zone.safetyScore in 50..74)
    }

    @Test
    fun staleTimestampOrOfflineMode_marksZoneOutdatedAndLowersHighConfidence() {
        val now = System.currentTimeMillis()
        val staleMs = now - (36L * 60L * 60L * 1000L) // 36 hours old
        val staleArea = SafetyAreaRecord(
            id = "area_1",
            areaId = "area_1",
            name = "Old Town",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 500.0,
            baselineScore = 82L,
            confidenceLevel = "HIGH",
            verifiedSafePlacesCount = 3L,
            emergencyServicesCount = 2L,
            dataSampleCount = 10L,
            verified = true,
            updatedAt = Timestamp(staleMs / 1000L, 0)
        )

        val zone = SafetyZoneEngine.evaluateZone(
            id = "stale_zone",
            name = "Old Town",
            centerLat = 28.6139,
            centerLng = 77.2090,
            radiusMeters = 500.0,
            firestoreArea = staleArea,
            reports = emptyList(),
            activeEvents = emptyList(),
            safePlaces = emptyList(),
            placesLastUpdatedMs = staleMs,
            isOfflineMode = true,
            nowMs = now
        )

        assertTrue(zone.isOutdated)
        assertTrue(zone.isOfflineCached)
        assertEquals(DataConfidenceLevel.MEDIUM, zone.confidence)
    }

    @Test
    fun computeSafetyZonesAround_alwaysPopulatesDefaultNeighborhoodZones() {
        val now = System.currentTimeMillis()
        val zones = SafetyZoneEngine.computeSafetyZonesAround(
            anchorLat = 28.6139,
            anchorLng = 77.2090,
            safetyAreas = emptyList(),
            reports = emptyList(),
            activeEvents = emptyList(),
            safePlaces = emptyList(),
            placesLastUpdatedMs = now,
            isOfflineMode = false,
            nowMs = now
        )

        // 3x3 neighborhood lattice rendered by default (all grey when no data, never blank or fake green)
        assertEquals(9, zones.size)
        assertTrue(zones.all { it.riskLevel == SafetyZoneRiskLevel.INSUFFICIENT_DATA })
        assertTrue(zones.all { it.safetyScore == null })
    }

    @Test
    fun mergeNearbySafeLocations_includesOnlyVerifiedFirestoreAndReviewedSafeHavens() {
        val verifiedCloud = VerifiedSafePlaceRecord(
            id = "vp1",
            placeId = "vp1",
            name = "Women Help Desk",
            category = "EMERGENCY_ASSISTANCE",
            phone = "181",
            address = "Sector 4",
            latitude = 28.6145,
            longitude = 77.2095,
            open24x7 = true,
            verified = true
        )
        val unverifiedCloud = VerifiedSafePlaceRecord(
            id = "vp2",
            placeId = "vp2",
            name = "Unverified Cafe",
            category = "VERIFIED_SAFE_PLACE",
            latitude = 28.6146,
            longitude = 77.2096,
            verified = false
        )
        val reviewedHaven = CommunityReport(
            id = "rh1",
            category = "SAFE_HAVEN",
            locationLabel = "Verified Metro Concourse",
            latitude = 28.6150,
            longitude = 77.2100,
            hasRealCoordinates = true,
            status = "REVIEWED"
        )
        val openHaven = CommunityReport(
            id = "oh1",
            category = "SAFE_HAVEN",
            locationLabel = "Unreviewed Spot",
            latitude = 28.6155,
            longitude = 77.2105,
            hasRealCoordinates = true,
            status = "OPEN"
        )

        val merged = SafetyZoneEngine.mergeNearbySafeLocations(
            originLat = 28.6139,
            originLng = 77.2090,
            osmPlaces = emptyList(),
            verifiedCloudPlaces = listOf(verifiedCloud, unverifiedCloud),
            communityReports = listOf(reviewedHaven, openHaven)
        )

        assertEquals(2, merged.size)
        assertTrue(merged.any { it.name == "Women Help Desk" && it.type == "EMERGENCY_ASSISTANCE" })
        assertTrue(merged.any { it.name == "Verified Metro Concourse" && it.type == "VERIFIED_SAFE_PLACE" })
        assertFalse(merged.any { it.name == "Unverified Cafe" })
        assertFalse(merged.any { it.name == "Unreviewed Spot" })
    }

    @Test
    fun smartRouteComparison_identifiesSafestVsShortestAndHighlightsRiskyLocations() {
        val osrmJson = """
            {
              "code": "Ok",
              "routes": [
                {
                  "distance": 1200.0,
                  "duration": 900.0,
                  "geometry": { "coordinates": [[77.2090, 28.6139], [77.2120, 28.6160], [77.2160, 28.6190]] },
                  "legs": [{ "steps": [] }]
                },
                {
                  "distance": 1550.0,
                  "duration": 1140.0,
                  "geometry": { "coordinates": [[77.2090, 28.6139], [77.2040, 28.6170], [77.2160, 28.6190]] },
                  "legs": [{ "steps": [] }]
                }
              ]
            }
        """.trimIndent()

        val riskReport = CommunityReport(
            id = "r_short",
            category = "HARASSMENT",
            severity = "HIGH",
            locationLabel = "Dark Underpass",
            latitude = 28.6160,
            longitude = 77.2120,
            hasRealCoordinates = true,
            status = "OPEN"
        )
        val policeOnSafe = RealPlaceItem(
            id = "p_safe",
            name = "West Police Booth",
            type = "POLICE",
            phone = "112",
            address = "West Ave",
            latitude = 28.6170,
            longitude = 77.2041,
            distanceMeters = 400.0,
            etaMinutes = 5,
            open24x7 = true,
            verifiedSource = true
        )
        val heatPoints = RealMapEngine.computeCrimeHeatmapPoints(listOf(riskReport))
        val routes = RealMapEngine.parseOsrmRoutesJson(
            json = osrmJson,
            destinationName = "Metro Station",
            heatPoints = heatPoints,
            nearbyPlaces = listOf(policeOnSafe),
            reports = listOf(riskReport)
        )

        assertEquals(2, routes.size)
        val comparison = SafetyZoneEngine.buildRouteComparison(routes)
        assertNotNull(comparison)
        assertFalse(comparison!!.sameRoute)
        assertEquals(1, comparison.hazardsAvoided)
        assertEquals(0, comparison.safestRoute.riskyLocations.size)
        assertEquals(1, comparison.shortestRoute.riskyLocations.size)
        assertEquals("Dark Underpass", comparison.shortestRoute.riskyLocations.first().label)
        assertEquals(1, comparison.safestRoute.nearbyEmergencyPlaces.size)
        assertTrue(comparison.extraMinutesForSafest > 0)
    }

    @Test
    fun mapsKeyValidator_rejectsEmptyAndPlaceholdersAndAcceptsRealKeyFormat() {
        assertFalse(MapsKeyValidator.isUsableGoogleMapsKey(""))
        assertFalse(MapsKeyValidator.isUsableGoogleMapsKey("YOUR_MAPS_API_KEY"))
        assertFalse(MapsKeyValidator.isUsableGoogleMapsKey("REPLACE_ME"))
        assertFalse(MapsKeyValidator.isUsableGoogleMapsKey("short"))
        val syntheticKey = listOf("AIza", "SySyntheticUnitTestFormatKey", "1234567").joinToString("")
        assertTrue(MapsKeyValidator.isUsableGoogleMapsKey(syntheticKey))
    }
}
