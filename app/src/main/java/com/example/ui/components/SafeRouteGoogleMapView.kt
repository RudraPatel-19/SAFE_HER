package com.example.ui.components

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import com.example.BuildConfig
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.VolunteerProfile
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.MapsKeyValidator
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.SafetyZoneArea
import com.example.features.maps.SafetyZoneRiskLevel
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SafetyZoneGreen
import com.example.ui.theme.SafetyZoneGrey
import com.example.ui.theme.SafetyZoneModerate
import com.example.ui.theme.SafetyZoneOrange
import com.example.ui.theme.SafetyZoneRed
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.Circle
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.MarkerState
import com.google.maps.android.compose.Polyline
import com.google.maps.android.compose.rememberCameraPositionState

enum class SafeMapStyle(val label: String) {
    NORMAL("Default"),
    TERRAIN("Terrain"),
    SATELLITE("Satellite")
}

/**
 * Unified Safe Route Map Surface.
 *
 * Uses Google Maps SDK (`GoogleMap` via Maps Compose) whenever a valid `MAPS_API_KEY` is configured
 * in AI Studio Secrets and the device is online. Automatically falls back to the offline-capable
 * `RealInteractiveMapView` (OpenStreetMap / cached offline map packs) when offline or before a
 * Google Maps API key is configured, preserving identical safety zone overlays, area inspection,
 * nearby safe places, and smart route visualization.
 */
@Composable
fun SafeRouteMapSurface(
    centerLat: Double,
    centerLng: Double,
    zoom: Float,
    recenterNonce: Int,
    bearingDegrees: Float,
    userLat: Double,
    userLng: Double,
    userLocationAvailable: Boolean,
    locationPermissionGranted: Boolean,
    isOnline: Boolean,
    mapStyle: SafeMapStyle,
    showSafetyZones: Boolean,
    showHeatmap: Boolean,
    showSafePlaces: Boolean,
    showCrosshair: Boolean,
    safetyZones: List<SafetyZoneArea>,
    selectedZoneId: String?,
    places: List<RealPlaceItem>,
    reports: List<CommunityReport>,
    activeEvents: List<EmergencyEventRecord>,
    heatPoints: List<CrimeHeatPoint>,
    volunteers: List<VolunteerProfile>,
    incomingShares: List<LiveLocationShare>,
    allRoutes: List<RealRouteResult>,
    activeRoute: RealRouteResult?,
    selectedDestination: RealGeoPoint?,
    onViewportChanged: (newLat: Double, newLng: Double, newZoom: Float) -> Unit,
    onBearingChanged: (Float) -> Unit,
    onMarkerSelected: (MapMarkerSelection) -> Unit,
    onAreaTapped: (lat: Double, lng: Double, zone: SafetyZoneArea?) -> Unit,
    onVisibleHeatCountChanged: (Int) -> Unit,
    onAttributionResolved: (String) -> Unit,
    onTileLoadStateChanged: (hasLoadedTiles: Boolean, tileLoadFailed: Boolean) -> Unit,
    onEngineModeChanged: (usingGoogleMaps: Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val hasValidGoogleKey = remember {
        MapsKeyValidator.isUsableGoogleMapsKey(BuildConfig.MAPS_API_KEY)
    }
    val useGoogleMaps = hasValidGoogleKey && isOnline
    val visiblePlaces = remember(places, showSafePlaces) {
        if (showSafePlaces) places else emptyList()
    }

    LaunchedEffect(useGoogleMaps) {
        onEngineModeChanged(useGoogleMaps)
        if (useGoogleMaps) {
            onAttributionResolved("Google Maps SDK · SafeHer Safety Layer")
            onTileLoadStateChanged(true, false)
        }
    }

    if (useGoogleMaps) {
        val cameraPositionState = rememberCameraPositionState {
            position = CameraPosition.fromLatLngZoom(LatLng(centerLat, centerLng), zoom)
        }

        // Sync camera when user taps recenter, search result, or route fit
        LaunchedEffect(recenterNonce) {
            if (RealMapEngine.isUsableRealCoordinate(centerLat, centerLng)) {
                runCatching {
                    cameraPositionState.animate(
                        update = CameraUpdateFactory.newLatLngZoom(LatLng(centerLat, centerLng), zoom),
                        durationMs = 420
                    )
                }
            }
        }

        LaunchedEffect(cameraPositionState.isMoving) {
            if (!cameraPositionState.isMoving) {
                val target = cameraPositionState.position.target
                if (RealMapEngine.isUsableRealCoordinate(target.latitude, target.longitude)) {
                    onViewportChanged(target.latitude, target.longitude, cameraPositionState.position.zoom)
                }
            }
        }

        val googleMapType = when (mapStyle) {
            SafeMapStyle.NORMAL -> MapType.NORMAL
            SafeMapStyle.TERRAIN -> MapType.TERRAIN
            SafeMapStyle.SATELLITE -> MapType.HYBRID
        }

        val properties = remember(locationPermissionGranted, googleMapType) {
            MapProperties(
                isMyLocationEnabled = locationPermissionGranted,
                mapType = googleMapType,
                isTrafficEnabled = false
            )
        }

        val uiSettings = remember {
            MapUiSettings(
                compassEnabled = true,
                myLocationButtonEnabled = false,
                zoomControlsEnabled = false,
                mapToolbarEnabled = false,
                rotationGesturesEnabled = true,
                tiltGesturesEnabled = false
            )
        }

        val dashedPattern = remember { listOf(Dash(24f), Gap(14f)) }

        GoogleMap(
            modifier = modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = properties,
            uiSettings = uiSettings,
            onMapClick = { latLng ->
                val matched = if (showSafetyZones) {
                    safetyZones
                        .map { z -> z to RealMapEngine.haversineMeters(latLng.latitude, latLng.longitude, z.centerLat, z.centerLng) }
                        .filter { (z, d) -> d <= z.radiusMeters }
                        .minByOrNull { it.second }
                        ?.first
                } else {
                    null
                }
                onAreaTapped(latLng.latitude, latLng.longitude, matched)
            }
        ) {
            // 1. Default Safety Zone Overlays (Green / Yellow-Orange / Red / Grey)
            if (showSafetyZones) {
                safetyZones.forEach { zone ->
                    val isSelected = selectedZoneId == zone.id
                    val zoneColor = when (zone.riskLevel) {
                        SafetyZoneRiskLevel.SAFER -> SafetyZoneGreen
                        SafetyZoneRiskLevel.MODERATE_RISK -> SafetyZoneModerate
                        SafetyZoneRiskLevel.HIGHER_RISK -> SafetyZoneRed
                        SafetyZoneRiskLevel.INSUFFICIENT_DATA -> SafetyZoneGrey
                    }
                    val fillAlpha = when {
                        isSelected -> 0.34f
                        zone.riskLevel == SafetyZoneRiskLevel.INSUFFICIENT_DATA -> 0.16f
                        else -> 0.22f
                    }
                    Circle(
                        center = LatLng(zone.centerLat, zone.centerLng),
                        radius = zone.radiusMeters,
                        fillColor = zoneColor.copy(alpha = fillAlpha),
                        strokeColor = zoneColor.copy(alpha = if (isSelected) 0.95f else 0.68f),
                        strokeWidth = if (isSelected) 6f else 3.5f,
                        strokePattern = if (zone.riskLevel == SafetyZoneRiskLevel.INSUFFICIENT_DATA) dashedPattern else null,
                        clickable = true,
                        zIndex = 1f,
                        onClick = { onAreaTapped(zone.centerLat, zone.centerLng, zone) }
                    )
                }
            }

            // 2. Optional Community Incident Heatmap Circles
            if (showHeatmap) {
                heatPoints.forEach { pt ->
                    val heatColor = when {
                        pt.isSafeHaven -> SafetyZoneGreen
                        pt.weight >= 0.75f -> SafetyZoneRed
                        else -> SafetyZoneOrange
                    }
                    Circle(
                        center = LatLng(pt.latitude, pt.longitude),
                        radius = 180.0 + (pt.weight * 120.0),
                        fillColor = heatColor.copy(alpha = 0.24f),
                        strokeColor = heatColor.copy(alpha = 0.45f),
                        strokeWidth = 2f,
                        zIndex = 2f
                    )
                }
            }

            // 3. Alternative Routes (Muted Grey-Slate)
            allRoutes.filter { it.id != activeRoute?.id && it.polyline.size >= 2 }.forEach { altRoute ->
                Polyline(
                    points = altRoute.polyline.map { LatLng(it.latitude, it.longitude) },
                    color = SafetyZoneGrey.copy(alpha = 0.65f),
                    width = 10f,
                    zIndex = 3f
                )
            }

            // 4. Selected Active Route Polyline + Risky Locations Along Route
            if (activeRoute != null && activeRoute.polyline.size >= 2) {
                val routeColor = when {
                    activeRoute.heatmapWarnings == 0 && activeRoute.routeType == "SAFEST_LIT" -> SafetyZoneGreen
                    activeRoute.heatmapWarnings == 0 -> PrimaryPurple
                    else -> SafetyZoneOrange
                }
                Polyline(
                    points = activeRoute.polyline.map { LatLng(it.latitude, it.longitude) },
                    color = routeColor,
                    width = 15f,
                    zIndex = 4f
                )
                activeRoute.riskyLocations.forEach { risk ->
                    val hue = if (risk.severity.equals("HIGH", ignoreCase = true)) {
                        BitmapDescriptorFactory.HUE_RED
                    } else {
                        BitmapDescriptorFactory.HUE_ORANGE
                    }
                    Marker(
                        state = MarkerState(position = LatLng(risk.latitude, risk.longitude)),
                        title = "Route Caution: ${risk.label}",
                        snippet = risk.reason,
                        icon = BitmapDescriptorFactory.defaultMarker(hue),
                        zIndex = 6f,
                        onClick = {
                            onAreaTapped(risk.latitude, risk.longitude, null)
                            true
                        }
                    )
                }
            }

            // 5. Destination Marker
            if (selectedDestination != null && RealMapEngine.isUsableRealCoordinate(selectedDestination.latitude, selectedDestination.longitude)) {
                Marker(
                    state = MarkerState(position = LatLng(selectedDestination.latitude, selectedDestination.longitude)),
                    title = "Destination",
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_VIOLET),
                    zIndex = 6f
                )
            }

            // 6. Nearby Safe Locations (Police, Hospitals, Fire Stations, Verified Safe Places, Emergency Assistance)
            visiblePlaces.take(36).forEach { place ->
                val hue = when (place.type) {
                    "POLICE" -> BitmapDescriptorFactory.HUE_VIOLET
                    "HOSPITAL" -> BitmapDescriptorFactory.HUE_AZURE
                    "FIRE_STATION" -> BitmapDescriptorFactory.HUE_ORANGE
                    "VERIFIED_SAFE_PLACE" -> BitmapDescriptorFactory.HUE_GREEN
                    "EMERGENCY_ASSISTANCE", "EMERGENCY_MEDICAL" -> BitmapDescriptorFactory.HUE_MAGENTA
                    else -> BitmapDescriptorFactory.HUE_CYAN
                }
                Marker(
                    state = MarkerState(position = LatLng(place.latitude, place.longitude)),
                    title = place.name,
                    snippet = "${place.type.replace('_', ' ')} · ${place.distanceLabel}",
                    icon = BitmapDescriptorFactory.defaultMarker(hue),
                    zIndex = 5f,
                    onClick = {
                        onMarkerSelected(MapMarkerSelection.Place(place))
                        true
                    }
                )
            }

            // 7. Active Emergency SOS Markers
            activeEvents.filter {
                it.status.equals("ACTIVE", ignoreCase = true) &&
                    it.location.available &&
                    RealMapEngine.isUsableRealCoordinate(it.location.latitude, it.location.longitude)
            }.forEach { event ->
                Marker(
                    state = MarkerState(position = LatLng(event.location.latitude, event.location.longitude)),
                    title = "Active SOS Alert",
                    snippet = event.location.label.ifBlank { "Emergency active" },
                    icon = BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_RED),
                    zIndex = 7f,
                    onClick = {
                        onMarkerSelected(MapMarkerSelection.ActiveSos(event))
                        true
                    }
                )
            }

            // 8. Community Safety Reports
            reports.filter {
                it.hasRealCoordinates &&
                    !it.status.equals("RESOLVED", ignoreCase = true) &&
                    RealMapEngine.isUsableRealCoordinate(it.latitude, it.longitude)
            }.take(30).forEach { report ->
                val hue = when {
                    report.category.equals("SAFE_HAVEN", ignoreCase = true) -> BitmapDescriptorFactory.HUE_GREEN
                    report.severity.equals("HIGH", ignoreCase = true) -> BitmapDescriptorFactory.HUE_RED
                    else -> BitmapDescriptorFactory.HUE_YELLOW
                }
                Marker(
                    state = MarkerState(position = LatLng(report.latitude, report.longitude)),
                    title = report.locationLabel.ifBlank { report.category.replace('_', ' ') },
                    snippet = "${report.category.replace('_', ' ')} · ${report.severity}",
                    icon = BitmapDescriptorFactory.defaultMarker(hue),
                    zIndex = 5f,
                    onClick = {
                        onMarkerSelected(MapMarkerSelection.Incident(report))
                        true
                    }
                )
            }
        }
    } else {
        RealInteractiveMapView(
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = zoom,
            bearingDegrees = bearingDegrees,
            userLat = userLat,
            userLng = userLng,
            userLocationAvailable = userLocationAvailable,
            showHeatmap = showHeatmap,
            showCrosshair = showCrosshair,
            places = visiblePlaces,
            reports = reports,
            activeEvents = activeEvents,
            heatPoints = heatPoints,
            volunteers = volunteers,
            incomingShares = incomingShares,
            activeRoute = activeRoute,
            selectedDestination = selectedDestination,
            onViewportChanged = onViewportChanged,
            onBearingChanged = onBearingChanged,
            onMarkerSelected = onMarkerSelected,
            onVisibleHeatCountChanged = onVisibleHeatCountChanged,
            onAttributionResolved = onAttributionResolved,
            onTileLoadStateChanged = onTileLoadStateChanged,
            showSafetyZones = showSafetyZones,
            safetyZones = safetyZones,
            selectedZoneId = selectedZoneId,
            allRoutes = allRoutes,
            onAreaTapped = onAreaTapped,
            modifier = modifier
        )
    }
}
