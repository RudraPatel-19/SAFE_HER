package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.LocalPolice
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Sos
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.HardwareStatus
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.VolunteerProfile
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.RealSearchResult
import com.example.features.maps.RouteComparisonSummary
import com.example.features.maps.SafetyZoneArea
import com.example.features.maps.SafetyZoneRiskLevel
import com.example.ui.components.MapMarkerSelection
import com.example.ui.components.SafeMapStyle
import com.example.ui.components.SafeRouteMapSurface
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.LavenderCardBg
import com.example.ui.theme.LightLavenderBorder
import com.example.ui.theme.MainLavender
import com.example.ui.theme.PrimaryBorder
import com.example.ui.theme.PrimaryNavyText
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.PureWhite
import com.example.ui.theme.SafetyZoneGreen
import com.example.ui.theme.SafetyZoneGrey
import com.example.ui.theme.SafetyZoneModerate
import com.example.ui.theme.SafetyZoneOrange
import com.example.ui.theme.SafetyZoneRed
import com.example.ui.theme.SecondaryGrayText
import com.example.viewmodel.ActiveJourneyUiState

/**
 * SafeHer Safe Route Navigation Screen.
 *
 * MAIN REQUIREMENT: SHOW SAFE AREAS BY DEFAULT.
 * Immediately opens an interactive full-bleed map centered on the user's current location with
 * color-coded safety zone overlays (green / yellow-orange / red / grey) and nearby verified safe
 * locations rendered automatically — never an empty map or manual-search gate.
 */
@Composable
fun SafeMapNavigatorScreen(
    hardware: HardwareStatus,
    activeJourney: ActiveJourneyUiState,
    nearbyPlaces: List<RealPlaceItem>,
    placesLoading: Boolean,
    placesError: String?,
    searchResults: List<RealSearchResult>,
    searchLoading: Boolean,
    searchError: String?,
    calculatedRoutes: List<RealRouteResult>,
    selectedRoute: RealRouteResult?,
    routeLoading: Boolean,
    routeError: String?,
    selectedDestination: RealGeoPoint?,
    selectedDestinationLabel: String,
    communityReports: List<CommunityReport>,
    activeEvents: List<EmergencyEventRecord> = emptyList(),
    heatPoints: List<CrimeHeatPoint>,
    volunteers: List<VolunteerProfile>,
    incomingShares: List<LiveLocationShare>,
    onSearchArea: (String) -> Unit,
    onClearSearch: () -> Unit,
    onSelectSearchResult: (RealSearchResult) -> Unit,
    onRefreshNearbyPlaces: (Double, Double) -> Unit,
    onRouteToCoordinate: (Double, Double, String) -> Unit,
    onSelectRouteOption: (RealRouteResult) -> Unit,
    onClearRoute: () -> Unit,
    onStartJourney: (RealRouteResult, String) -> Unit,
    onConfirmCheckIn: () -> Unit,
    onCompleteJourney: () -> Unit,
    onSubmitGeoIncidentReport: (
        category: String,
        severity: String,
        locationLabel: String,
        description: String,
        anonymous: Boolean,
        latitude: Double,
        longitude: Double
    ) -> Unit,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRefreshGps: () -> Unit,
    onDialPlace: (String) -> Unit,
    onDownloadOfflineMap: () -> Unit,
    onNavigateToPlaceDetail: (RealPlaceItem) -> Unit = {},
    safetyZones: List<SafetyZoneArea> = emptyList(),
    placesLastUpdatedMs: Long? = null,
    routeComparison: RouteComparisonSummary? = null,
    lastKnownGeo: RealGeoPoint? = null,
    onInspectArea: (Double, Double) -> SafetyZoneArea? = { _, _ -> null },
    onTriggerEmergencySos: () -> Unit = {}
) {
    // Anchor immediately on live GPS or last cached breadcrumb so map is never empty on launch
    val initialAnchorLat = when {
        hardware.locationAvailable && RealMapEngine.isUsableRealCoordinate(hardware.latitude, hardware.longitude) -> hardware.latitude
        lastKnownGeo != null && RealMapEngine.isUsableRealCoordinate(lastKnownGeo.latitude, lastKnownGeo.longitude) -> lastKnownGeo.latitude
        else -> 20.5937
    }
    val initialAnchorLng = when {
        hardware.locationAvailable && RealMapEngine.isUsableRealCoordinate(hardware.latitude, hardware.longitude) -> hardware.longitude
        lastKnownGeo != null && RealMapEngine.isUsableRealCoordinate(lastKnownGeo.latitude, lastKnownGeo.longitude) -> lastKnownGeo.longitude
        else -> 78.9629
    }
    val hasInitialCoords = RealMapEngine.isUsableRealCoordinate(initialAnchorLat, initialAnchorLng) &&
        !(initialAnchorLat == 20.5937 && initialAnchorLng == 78.9629)

    var hasCenteredOnLiveGps by remember { mutableStateOf(hardware.locationAvailable && hasInitialCoords) }
    var centerLat by remember { mutableDoubleStateOf(initialAnchorLat) }
    var centerLng by remember { mutableDoubleStateOf(initialAnchorLng) }
    var zoom by remember { mutableFloatStateOf(if (hasInitialCoords) 14.2f else 5.0f) }
    var recenterNonce by remember { mutableIntStateOf(0) }
    var bearingDegrees by remember { mutableFloatStateOf(0f) }

    // Request runtime location permission automatically once when entering Safe Route Navigation
    var permissionPrompted by remember { mutableStateOf(false) }
    LaunchedEffect(hardware.permissionGranted) {
        if (!hardware.permissionGranted && !permissionPrompted) {
            permissionPrompted = true
            onRequestLocationPermission()
        } else if (hardware.permissionGranted && !hardware.locationAvailable) {
            onRefreshGps()
        }
    }

    // Center immediately once live GPS fix arrives and load nearby safe places automatically
    LaunchedEffect(hardware.locationAvailable, hardware.latitude, hardware.longitude) {
        if (hardware.locationAvailable && RealMapEngine.isUsableRealCoordinate(hardware.latitude, hardware.longitude)) {
            if (!hasCenteredOnLiveGps) {
                centerLat = hardware.latitude
                centerLng = hardware.longitude
                zoom = 14.3f
                recenterNonce++
                hasCenteredOnLiveGps = true
            }
            if (nearbyPlaces.isEmpty() && !placesLoading) {
                onRefreshNearbyPlaces(hardware.latitude, hardware.longitude)
            }
        }
    }

    LaunchedEffect(selectedDestination) {
        if (selectedDestination != null &&
            RealMapEngine.isUsableRealCoordinate(selectedDestination.latitude, selectedDestination.longitude)
        ) {
            centerLat = selectedDestination.latitude
            centerLng = selectedDestination.longitude
            if (zoom < 13.5f) zoom = 14.2f
            recenterNonce++
        }
    }

    // Layer states — SAFE AREAS AND SAFE LOCATIONS ON BY DEFAULT
    var showSafetyZones by remember { mutableStateOf(true) }
    var showSafePlaces by remember { mutableStateOf(true) }
    var showHeatmap by remember { mutableStateOf(false) }
    var mapStyle by remember { mutableStateOf(SafeMapStyle.NORMAL) }
    var usingGoogleMaps by remember { mutableStateOf(false) }

    // UI overlays & selections
    var searchQuery by remember { mutableStateOf("") }
    var inspectedZone by remember { mutableStateOf<SafetyZoneArea?>(null) }
    var selectedMarker by remember { mutableStateOf<MapMarkerSelection?>(null) }
    var showNearbyPlacesSheet by remember { mutableStateOf(false) }
    var showLayersSheet by remember { mutableStateOf(false) }
    var reportDialogCoords by remember { mutableStateOf<Triple<Double, Double, String>?>(null) }
    var mapAttribution by remember { mutableStateOf("© OpenStreetMap contributors") }

    val saferCount = remember(safetyZones) { safetyZones.count { it.riskLevel == SafetyZoneRiskLevel.SAFER } }
    val moderateCount = remember(safetyZones) { safetyZones.count { it.riskLevel == SafetyZoneRiskLevel.MODERATE_RISK } }
    val highRiskCount = remember(safetyZones) { safetyZones.count { it.riskLevel == SafetyZoneRiskLevel.HIGHER_RISK } }
    val isDataOutdated = remember(safetyZones, hardware.online) {
        !hardware.online || safetyZones.any { it.isOutdated }
    }

    Box(modifier = Modifier.fillMaxSize().background(MainLavender)) {
        // 1. FULL-BLEED INTERACTIVE MAP (Google Maps SDK when key + online, Offline/OSM fallback otherwise)
        SafeRouteMapSurface(
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = zoom,
            recenterNonce = recenterNonce,
            bearingDegrees = bearingDegrees,
            userLat = hardware.latitude,
            userLng = hardware.longitude,
            userLocationAvailable = hardware.locationAvailable,
            locationPermissionGranted = hardware.permissionGranted,
            isOnline = hardware.online,
            mapStyle = mapStyle,
            showSafetyZones = showSafetyZones,
            showHeatmap = showHeatmap,
            showSafePlaces = showSafePlaces,
            showCrosshair = false,
            safetyZones = safetyZones,
            selectedZoneId = inspectedZone?.id,
            places = nearbyPlaces,
            reports = communityReports,
            activeEvents = activeEvents,
            heatPoints = heatPoints,
            volunteers = volunteers,
            incomingShares = incomingShares,
            allRoutes = calculatedRoutes,
            activeRoute = selectedRoute,
            selectedDestination = selectedDestination,
            onViewportChanged = { lat, lng, z ->
                centerLat = lat
                centerLng = lng
                zoom = z
            },
            onBearingChanged = { bearingDegrees = it },
            onMarkerSelected = { selection ->
                inspectedZone = null
                showNearbyPlacesSheet = false
                showLayersSheet = false
                selectedMarker = selection
            },
            onAreaTapped = { lat, lng, matchedZone ->
                selectedMarker = null
                showNearbyPlacesSheet = false
                showLayersSheet = false
                inspectedZone = matchedZone ?: onInspectArea(lat, lng)
            },
            onVisibleHeatCountChanged = {},
            onAttributionResolved = { mapAttribution = it },
            onTileLoadStateChanged = { _, _ -> },
            onEngineModeChanged = { usingGoogleMaps = it },
            modifier = Modifier.fillMaxSize().testTag("safe_route_map_surface")
        )

        // 2. TOP FLOATING LAVENDER & WHITE SEARCH BAR + SAFETY ZONE LEGEND
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Destination Search Bar
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = PureWhite.copy(alpha = 0.97f),
                shadowElevation = 6.dp,
                border = BorderStroke(1.2.dp, LightLavenderBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search destination",
                        tint = PrimaryPurple,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Box(modifier = Modifier.weight(1f)) {
                        if (searchQuery.isEmpty()) {
                            Text(
                                text = "Enter destination for safest route...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = SecondaryGrayText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { q ->
                                searchQuery = q
                                if (q.trim().length >= 2) onSearchArea(q) else onClearSearch()
                            },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = PrimaryNavyText),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (searchQuery.trim().length >= 2) onSearchArea(searchQuery)
                            }),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("destination_search_input")
                        )
                    }
                    if (searchLoading || routeLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = PrimaryPurple
                        )
                    } else if (searchQuery.isNotEmpty() || selectedDestination != null) {
                        IconButton(
                            onClick = {
                                searchQuery = ""
                                onClearSearch()
                                onClearRoute()
                            },
                            modifier = Modifier.size(40.dp).testTag("clear_search_button")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Clear destination", tint = SecondaryGrayText)
                        }
                    }
                }
            }

            // Search Suggestions Dropdown
            if (searchResults.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = PureWhite,
                    shadowElevation = 8.dp,
                    border = BorderStroke(1.dp, LightLavenderBorder),
                    modifier = Modifier.fillMaxWidth().heightIn(max = 220.dp)
                ) {
                    LazyColumn {
                        items(searchResults, key = { it.id }) { res ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        searchQuery = res.shortName
                                        onSelectSearchResult(res)
                                        onRouteToCoordinate(res.latitude, res.longitude, res.shortName)
                                        inspectedZone = null
                                        selectedMarker = null
                                    }
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.Directions, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(20.dp))
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = res.shortName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = PrimaryNavyText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = res.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SecondaryGrayText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            HorizontalDivider(color = PrimaryBorder)
                        }
                    }
                }
            } else if (!searchError.isNullOrBlank() || !routeError.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, SafetyZoneOrange.copy(alpha = 0.5f))
                ) {
                    Text(
                        text = routeError ?: searchError.orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = SafetyZoneOrange,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }

            // Compact Safety Zones Legend & Live/Offline Status Strip (visible by default)
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = PureWhite.copy(alpha = 0.94f),
                shadowElevation = 3.dp,
                border = BorderStroke(1.dp, LightLavenderBorder),
                modifier = Modifier.fillMaxWidth().testTag("safety_zone_legend_strip")
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (!hardware.online) Icons.Default.CloudOff else Icons.Default.Shield,
                                contentDescription = null,
                                tint = if (!hardware.online) SafetyZoneOrange else PrimaryPurple,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(Modifier.width(5.dp))
                            Text(
                                text = when {
                                    !hardware.online -> "Offline Cache · Data may be outdated"
                                    isDataOutdated -> "Cached Safety Data · Refresh recommended"
                                    safetyZones.isNotEmpty() -> "Safety Zones Active · ${saferCount} safer, ${moderateCount} moderate, ${highRiskCount} risk"
                                    else -> "Detecting nearby safety zones..."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (!hardware.online || isDataOutdated) SafetyZoneOrange else PrimaryNavyText,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LegendDot("Safer", SafetyZoneGreen)
                        LegendDot("Moderate", SafetyZoneModerate)
                        LegendDot("Higher Risk", SafetyZoneRed)
                        LegendDot("No Data", SafetyZoneGrey)
                    }
                }
            }

            // Location Permission / GPS Disabled Banner (actionable, never silent)
            if (!hardware.permissionGranted || !hardware.gpsEnabled) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = LavenderCardBg,
                    border = BorderStroke(1.dp, PrimaryPurple.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.LocationOff, contentDescription = null, tint = PrimaryPurple, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = if (!hardware.permissionGranted) {
                                "Allow location access to center on your live safety zones."
                            } else {
                                "Enable GPS in settings for live nearby safety data."
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryNavyText,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = {
                                if (!hardware.permissionGranted) onRequestLocationPermission() else onOpenLocationSettings()
                            },
                            modifier = Modifier.testTag("enable_location_banner_button")
                        ) {
                            Text("Enable", color = PrimaryPurple, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        // 3. FLOATING RIGHT-SIDE CONTROLS: Emergency SOS, Nearby Safe Places, Map Layers, Current Location, Report
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 12.dp, top = 76.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.End
        ) {
            // Emergency SOS Floating Button
            Surface(
                onClick = onTriggerEmergencySos,
                shape = CircleShape,
                color = BrandEmergency,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(54.dp)
                    .testTag("map_sos_fab")
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Default.Sos, contentDescription = "Trigger Emergency SOS", tint = PureWhite, modifier = Modifier.size(22.dp))
                    Text("SOS", fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, color = PureWhite)
                }
            }

            // Nearby Safe Places Floating Button
            FloatingMapControlButton(
                icon = Icons.Default.LocalPolice,
                contentDescription = "Nearby Safe Places",
                tint = PrimaryPurple,
                badgeCount = nearbyPlaces.size.takeIf { it > 0 },
                active = showNearbyPlacesSheet,
                testTag = "map_safe_places_fab",
                onClick = {
                    inspectedZone = null
                    selectedMarker = null
                    showLayersSheet = false
                    showNearbyPlacesSheet = !showNearbyPlacesSheet
                }
            )

            // Map Layers Floating Button
            FloatingMapControlButton(
                icon = Icons.Default.Layers,
                contentDescription = "Map Layers",
                tint = PrimaryPurple,
                active = showLayersSheet,
                testTag = "map_layers_fab",
                onClick = {
                    inspectedZone = null
                    selectedMarker = null
                    showNearbyPlacesSheet = false
                    showLayersSheet = !showLayersSheet
                }
            )

            // Current Location Floating Button
            FloatingMapControlButton(
                icon = Icons.Default.MyLocation,
                contentDescription = "Center on Current Location",
                tint = DeepPurple,
                active = false,
                testTag = "map_recenter_fab",
                onClick = {
                    if (!hardware.permissionGranted) {
                        onRequestLocationPermission()
                    } else if (!hardware.gpsEnabled) {
                        onOpenLocationSettings()
                    } else {
                        onRefreshGps()
                        if (hardware.locationAvailable && RealMapEngine.isUsableRealCoordinate(hardware.latitude, hardware.longitude)) {
                            centerLat = hardware.latitude
                            centerLng = hardware.longitude
                            zoom = 14.5f
                            bearingDegrees = 0f
                            recenterNonce++
                            onRefreshNearbyPlaces(hardware.latitude, hardware.longitude)
                        }
                    }
                }
            )

            // Quick Report Incident Button
            FloatingMapControlButton(
                icon = Icons.Default.AddLocationAlt,
                contentDescription = "Report Safety Observation",
                tint = SafetyZoneOrange,
                active = false,
                testTag = "map_report_fab",
                onClick = {
                    reportDialogCoords = Triple(centerLat, centerLng, hardware.locationLabel.ifBlank { "Current Map Area" })
                }
            )
        }

        // 4. BOTTOM INTERACTIVE LAYER (Sheets & Smart Route Comparison)
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
        ) {
            when {
                inspectedZone != null -> {
                    AreaSafetyInfoSheet(
                        zone = inspectedZone!!,
                        onDismiss = { inspectedZone = null },
                        onRouteHere = { lat, lng, label ->
                            inspectedZone = null
                            searchQuery = label
                            onRouteToCoordinate(lat, lng, label)
                        },
                        onReportHere = { lat, lng, label ->
                            reportDialogCoords = Triple(lat, lng, label)
                        },
                        onDialPlace = onDialPlace,
                        onRouteToPlace = { place ->
                            inspectedZone = null
                            searchQuery = place.name
                            onRouteToCoordinate(place.latitude, place.longitude, place.name)
                        }
                    )
                }

                showNearbyPlacesSheet -> {
                    NearbySafePlacesSheet(
                        places = nearbyPlaces,
                        placesLoading = placesLoading,
                        placesLastUpdatedMs = placesLastUpdatedMs,
                        isOnline = hardware.online,
                        onRefresh = { onRefreshNearbyPlaces(centerLat, centerLng) },
                        onSelectPlace = { place ->
                            centerLat = place.latitude
                            centerLng = place.longitude
                            zoom = 15.6f
                            recenterNonce++
                            showNearbyPlacesSheet = false
                            selectedMarker = MapMarkerSelection.Place(place)
                        },
                        onRouteToPlace = { place ->
                            showNearbyPlacesSheet = false
                            searchQuery = place.name
                            onRouteToCoordinate(place.latitude, place.longitude, place.name)
                        },
                        onDialPlace = onDialPlace,
                        onDismiss = { showNearbyPlacesSheet = false }
                    )
                }

                showLayersSheet -> {
                    MapLayersSheet(
                        showSafetyZones = showSafetyZones,
                        showSafePlaces = showSafePlaces,
                        showHeatmap = showHeatmap,
                        mapStyle = mapStyle,
                        usingGoogleMaps = usingGoogleMaps,
                        onToggleSafetyZones = { showSafetyZones = it },
                        onToggleSafePlaces = { showSafePlaces = it },
                        onToggleHeatmap = { showHeatmap = it },
                        onSelectMapStyle = { mapStyle = it },
                        onDownloadOfflineMap = onDownloadOfflineMap,
                        onDismiss = { showLayersSheet = false }
                    )
                }

                selectedMarker != null -> {
                    MapMarkerDetailSheet(
                        selection = selectedMarker!!,
                        onDismiss = { selectedMarker = null },
                        onRouteTo = { lat, lng, label ->
                            selectedMarker = null
                            searchQuery = label
                            onRouteToCoordinate(lat, lng, label)
                        },
                        onDial = onDialPlace,
                        onInspectArea = { lat, lng ->
                            selectedMarker = null
                            inspectedZone = onInspectArea(lat, lng)
                        }
                    )
                }

                selectedRoute != null && calculatedRoutes.isNotEmpty() -> {
                    SmartRouteComparisonCard(
                        destinationLabel = selectedDestinationLabel.ifBlank { searchQuery },
                        routes = calculatedRoutes,
                        selectedRoute = selectedRoute,
                        comparison = routeComparison,
                        onSelectRoute = onSelectRouteOption,
                        onFocusRiskPoint = { risk ->
                            centerLat = risk.latitude
                            centerLng = risk.longitude
                            zoom = 16.0f
                            recenterNonce++
                            inspectedZone = onInspectArea(risk.latitude, risk.longitude)
                        },
                        onRouteToEmergencyPlace = { hub ->
                            searchQuery = hub.name
                            onRouteToCoordinate(hub.latitude, hub.longitude, hub.name)
                        },
                        onDialPlace = onDialPlace,
                        onStartJourney = onStartJourney,
                        onClearRoute = {
                            searchQuery = ""
                            onClearRoute()
                        }
                    )
                }

                activeJourney.active -> {
                    ActiveJourneyCompactBanner(
                        journey = activeJourney,
                        onConfirmCheckIn = onConfirmCheckIn,
                        onCompleteJourney = onCompleteJourney,
                        modifier = Modifier.padding(12.dp)
                    )
                }

                else -> {
                    // Minimal unobstructed default bottom pill keeping the map front and center
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite.copy(alpha = 0.96f),
                        shadowElevation = 6.dp,
                        border = BorderStroke(1.dp, LightLavenderBorder),
                        modifier = Modifier
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .fillMaxWidth()
                            .testTag("default_map_hint_bar")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Tap any map area for safety score & services",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = PrimaryNavyText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${nearbyPlaces.size} nearby safe places · ${if (usingGoogleMaps) "Google Maps" else mapAttribution}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryGrayText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Button(
                                onClick = { showNearbyPlacesSheet = true },
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(40.dp).testTag("open_safe_places_pill_button")
                            ) {
                                Text("Safe Places", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    // Incident Report Dialog
    reportDialogCoords?.let { (lat, lng, label) ->
        GeoSafetyReportDialog(
            initialLat = lat,
            initialLng = lng,
            initialLabel = label,
            onDismiss = { reportDialogCoords = null },
            onSubmit = onSubmitGeoIncidentReport
        )
    }
}

@Composable
private fun LegendDot(label: String, color: Color) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(Modifier.width(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            color = PrimaryNavyText,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun FloatingMapControlButton(
    icon: ImageVector,
    contentDescription: String,
    tint: Color,
    active: Boolean,
    testTag: String,
    badgeCount: Int? = null,
    onClick: () -> Unit
) {
    Box {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) PrimaryPurple else PureWhite,
            shadowElevation = 5.dp,
            border = BorderStroke(1.dp, if (active) PrimaryPurple else LightLavenderBorder),
            modifier = Modifier
                .size(50.dp)
                .testTag(testTag)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = if (active) PureWhite else tint,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        if (badgeCount != null && badgeCount > 0) {
            Surface(
                shape = CircleShape,
                color = DeepPurple,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .size(20.dp)
                    .shadow(2.dp, CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = if (badgeCount > 99) "99" else badgeCount.toString(),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Bold,
                        color = PureWhite
                    )
                }
            }
        }
    }
}

@Composable
private fun ActiveJourneyCompactBanner(
    journey: ActiveJourneyUiState,
    onConfirmCheckIn: () -> Unit,
    onCompleteJourney: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth().testTag("active_journey_compact_banner"),
        shape = RoundedCornerShape(18.dp),
        color = PureWhite,
        shadowElevation = 8.dp,
        border = BorderStroke(1.2.dp, if (journey.routeDeviated) SafetyZoneOrange else PrimaryPurple)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (journey.routeDeviated) Icons.Default.Warning else Icons.Default.CheckCircle,
                    contentDescription = null,
                    tint = if (journey.routeDeviated) SafetyZoneOrange else SafetyZoneGreen
                )
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Safe Journey to ${journey.destinationLabel}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNavyText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (journey.routeDeviated) {
                            "Route deviation detected · ${journey.etaRemainingMin} min remaining"
                        } else {
                            "${journey.etaRemainingMin} min left · Check-in in ${journey.checkInCountdownSec}s"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (journey.routeDeviated) SafetyZoneOrange else SecondaryGrayText
                    )
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onConfirmCheckIn,
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("I'm Safe", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onCompleteJourney,
                    modifier = Modifier.weight(1f).height(44.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = SafetyZoneGreen),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Arrived", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
