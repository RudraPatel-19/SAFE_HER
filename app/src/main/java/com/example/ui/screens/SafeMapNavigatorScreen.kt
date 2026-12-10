package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.core.HardwareStatus
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.VolunteerProfile
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.RealSearchResult
import com.example.ui.components.MapMarkerSelection
import com.example.ui.components.RealInteractiveMapView
import com.example.ui.components.StatusPill
import com.example.ui.theme.AmberWarn
import com.example.ui.theme.AmberWarnSoft
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.MutedLavenderText
import com.example.ui.theme.PrimaryBorder
import com.example.ui.theme.PrimaryNavyText
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.PurpleAccent
import com.example.ui.theme.RoyalViolet
import com.example.ui.theme.SafeEmerald
import com.example.ui.theme.SafeEmeraldSoft
import com.example.ui.theme.SecondaryGrayText
import com.example.ui.theme.SoftLavender
import com.example.ui.theme.SosCrimson
import com.example.ui.theme.SosCrimsonSoft
import com.example.viewmodel.ActiveJourneyUiState
import java.util.Locale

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
    onNavigateToPlaceDetail: (RealPlaceItem) -> Unit = {}
) {
    // Map viewport state — centers on real GPS as soon as acquired; world overview until GPS/search provides coordinates
    var hasCenteredOnGps by remember { mutableStateOf(false) }
    var centerLat by remember { mutableDoubleStateOf(20.5937) }
    var centerLng by remember { mutableDoubleStateOf(78.9629) }
    var zoom by remember { mutableFloatStateOf(4.5f) }

    LaunchedEffect(hardware.locationAvailable, hardware.latitude, hardware.longitude) {
        if (hardware.locationAvailable &&
            RealMapEngine.isUsableRealCoordinate(hardware.latitude, hardware.longitude) &&
            !hasCenteredOnGps
        ) {
            centerLat = hardware.latitude
            centerLng = hardware.longitude
            zoom = 14.2f
            hasCenteredOnGps = true
        }
    }

    LaunchedEffect(selectedDestination) {
        if (selectedDestination != null &&
            RealMapEngine.isUsableRealCoordinate(selectedDestination.latitude, selectedDestination.longitude)
        ) {
            centerLat = selectedDestination.latitude
            centerLng = selectedDestination.longitude
            if (zoom < 13f) zoom = 14.0f
        }
    }

    var searchQuery by remember { mutableStateOf("") }
    var showHeatmap by remember { mutableStateOf(true) }
    var showCrosshair by remember { mutableStateOf(true) }
    var activeFilter by remember { mutableStateOf("ALL") } // ALL | HOSPITAL | POLICE | INCIDENTS
    var selectedMarker by remember { mutableStateOf<MapMarkerSelection?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }

    var heatmapCategoryFilter by remember { mutableStateOf("ALL") } // ALL | HARASSMENT | POOR_LIGHTING | UNSAFE_LOCATION | SAFE_HAVEN

    val filteredPlaces = remember(nearbyPlaces, activeFilter) {
        when (activeFilter) {
            "HOSPITAL" -> nearbyPlaces.filter { it.type == "HOSPITAL" || it.type == "PHARMACY" || it.type == "EMERGENCY_MEDICAL" }
            "POLICE" -> nearbyPlaces.filter { it.type == "POLICE" || it.type == "FIRE_STATION" }
            "INCIDENTS" -> emptyList()
            else -> nearbyPlaces
        }
    }

    val filteredReports = remember(communityReports, activeFilter) {
        if (activeFilter == "HOSPITAL" || activeFilter == "POLICE") emptyList()
        else communityReports
    }

    val filteredHeatPoints = remember(heatPoints, heatmapCategoryFilter) {
        if (heatmapCategoryFilter == "ALL") heatPoints
        else heatPoints.filter { it.category.equals(heatmapCategoryFilter, ignoreCase = true) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .testTag("safe_map_navigator_screen")
    ) {
        // 1. FULL-BLEED REAL INTERACTIVE STREET MAP + CRIME HEATMAP
        RealInteractiveMapView(
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = zoom,
            userLat = hardware.latitude,
            userLng = hardware.longitude,
            userLocationAvailable = hardware.locationAvailable,
            showHeatmap = showHeatmap,
            showCrosshair = showCrosshair,
            places = filteredPlaces,
            reports = filteredReports,
            heatPoints = filteredHeatPoints,
            volunteers = volunteers,
            incomingShares = incomingShares,
            activeRoute = selectedRoute,
            selectedDestination = selectedDestination,
            onViewportChanged = { newLat, newLng, newZoom ->
                centerLat = newLat
                centerLng = newLng
                zoom = newZoom
            },
            onMarkerSelected = { selection ->
                selectedMarker = selection
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("real_interactive_map_canvas")
        )

        // 2. FLOATING TOP SEARCH BAR + HEATMAP & FILTER CONTROLS (Matches Reference Image!)
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        BasicTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = PrimaryNavyText),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = {
                                if (searchQuery.trim().length >= 2) {
                                    onSearchArea(searchQuery.trim())
                                }
                            }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("map_search_input"),
                            decorationBox = { inner ->
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search area...",
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MutedLavenderText
                                    )
                                }
                                inner()
                            }
                        )
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    searchQuery = ""
                                    onClearSearch()
                                },
                                modifier = Modifier.size(32.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = SecondaryGrayText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Separate circular search button matching reference screenshot
                Surface(
                    onClick = {
                        if (searchQuery.trim().length >= 2) {
                            onSearchArea(searchQuery.trim())
                        } else {
                            onRefreshNearbyPlaces(centerLat, centerLng)
                        }
                    },
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(52.dp)
                        .testTag("map_search_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        if (searchLoading || placesLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.2.dp,
                                color = PrimaryPurple
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Filled.Search,
                                contentDescription = "Search area",
                                tint = PrimaryPurple,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                }
            }

            // Live Nominatim Search Results Dropdown
            if (searchResults.isNotEmpty() || searchError != null) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 220.dp)
                        .testTag("map_search_results_card")
                ) {
                    if (searchResults.isEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = searchError ?: "No matching areas found.",
                                style = MaterialTheme.typography.bodySmall,
                                color = SosCrimson,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = onClearSearch) { Text("Dismiss") }
                        }
                    } else {
                        LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                            items(searchResults, key = { it.id }) { item ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            centerLat = item.latitude
                                            centerLng = item.longitude
                                            zoom = 14.5f
                                            searchQuery = item.shortName
                                            onSelectSearchResult(item)
                                            onRefreshNearbyPlaces(item.latitude, item.longitude)
                                        }
                                        .padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.shortName,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = PrimaryNavyText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.displayName,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = SecondaryGrayText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    TextButton(
                                        onClick = {
                                            centerLat = item.latitude
                                            centerLng = item.longitude
                                            zoom = 14.2f
                                            searchQuery = item.shortName
                                            onSelectSearchResult(item)
                                            onRouteToCoordinate(item.latitude, item.longitude, item.shortName)
                                        }
                                    ) {
                                        Text("Route", color = PrimaryPurple, fontWeight = FontWeight.Bold)
                                    }
                                }
                                HorizontalDivider(color = PrimaryBorder)
                            }
                        }
                    }
                }
            }

            // Floating Crime Heatmap Toggle + Layer Filters Row
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item {
                    FilterChip(
                        selected = showHeatmap,
                        onClick = { showHeatmap = !showHeatmap },
                        label = {
                            Text(
                                text = if (showHeatmap) "Heatmap (${filteredHeatPoints.size})" else "Heatmap Off",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = "Toggle crime heatmap",
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BrandEmergency,
                            selectedLabelColor = Color.White,
                            selectedLeadingIconColor = Color.White,
                            containerColor = Color.White,
                            labelColor = PrimaryNavyText
                        ),
                        border = null,
                        modifier = Modifier
                            .shadow(4.dp, RoundedCornerShape(10.dp))
                            .testTag("map_heatmap_toggle_chip")
                    )
                }

                val filterTabs = listOf(
                    "ALL" to "All",
                    "HOSPITAL" to "Hospitals",
                    "POLICE" to "Police",
                    "INCIDENTS" to "Incidents"
                )
                items(filterTabs) { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = { activeFilter = key },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = PrimaryNavyText
                        ),
                        border = null,
                        modifier = Modifier
                            .shadow(3.dp, RoundedCornerShape(10.dp))
                            .testTag("map_filter_${key.lowercase()}")
                    )
                }

                item {
                    Surface(
                        onClick = onDownloadOfflineMap,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        shadowElevation = 3.dp,
                        modifier = Modifier.testTag("map_offline_packs_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = "Offline Maps",
                                tint = PrimaryPurple,
                                modifier = Modifier.size(16.dp)
                            )
                            Text("Offline", fontSize = 12.sp, color = PrimaryNavyText, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }

            // Compact Safety Heatmap Legend + Category Filter (honest distinction: unverified vs reviewed vs active SOS vs safe haven)
            if (showHeatmap) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.95f),
                    shadowElevation = 3.dp,
                    modifier = Modifier.testTag("map_heatmap_legend")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LegendDot(BrandEmergency, "Active SOS")
                            LegendDot(DeepPurple, "Reviewed")
                            LegendDot(PurpleAccent, "Unverified")
                            LegendDot(PrimaryPurple, "Safe Haven")
                            Text(
                                text = if (filteredHeatPoints.isEmpty()) "• 0 live records" else "• ${filteredHeatPoints.size} live",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryGrayText
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            val heatCats = listOf(
                                "ALL" to "All Types",
                                "HARASSMENT" to "Harassment",
                                "UNSAFE_LOCATION" to "Unsafe Area",
                                "POOR_LIGHTING" to "Lighting",
                                "SAFE_HAVEN" to "Safe Haven"
                            )
                            items(heatCats) { (code, label) ->
                                Surface(
                                    onClick = { heatmapCategoryFilter = code },
                                    shape = RoundedCornerShape(999.dp),
                                    color = if (heatmapCategoryFilter == code) PrimaryPurple else SoftLavender,
                                    modifier = Modifier.testTag("heatmap_cat_${code.lowercase()}")
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 10.sp,
                                        color = if (heatmapCategoryFilter == code) Color.White else PrimaryNavyText,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. FLOATING BOTTOM-RIGHT CONTROLS (White Pin/Recenter Button + Purple '+' Incident FAB)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 16.dp,
                    bottom = if (selectedMarker != null || selectedRoute != null || !hardware.locationAvailable || placesError != null) 204.dp else 22.dp
                ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Search this visible map area for real hospitals/police
            Surface(
                onClick = { onRefreshNearbyPlaces(centerLat, centerLng) },
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 5.dp,
                modifier = Modifier
                    .size(44.dp)
                    .testTag("map_scan_area_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Scan area for police & hospitals",
                        tint = PrimaryPurple,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Pin / Recenter to Real GPS FAB (matches white round pin button in reference screenshot)
            Surface(
                onClick = {
                    if (hardware.locationAvailable && RealMapEngine.isUsableRealCoordinate(hardware.latitude, hardware.longitude)) {
                        centerLat = hardware.latitude
                        centerLng = hardware.longitude
                        zoom = 15.0f
                        onRefreshNearbyPlaces(hardware.latitude, hardware.longitude)
                    } else if (!hardware.permissionGranted) {
                        onRequestLocationPermission()
                    } else if (!hardware.gpsEnabled) {
                        onOpenLocationSettings()
                    } else {
                        onRefreshGps()
                    }
                },
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .size(52.dp)
                    .testTag("map_recenter_pin_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hardware.locationAvailable) Icons.Filled.PushPin else Icons.Filled.GpsFixed,
                        contentDescription = "Center on my real GPS location",
                        tint = BrandEmergency,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }

            // Purple '+' FAB (matches purple FAB in reference screenshot — drops real geo-tagged crime/incident report)
            Surface(
                onClick = {
                    showCrosshair = true
                    showReportDialog = true
                },
                shape = CircleShape,
                color = PrimaryPurple,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(58.dp)
                    .testTag("map_add_incident_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = "Report incident at map pin",
                        tint = Color.White,
                        modifier = Modifier.size(28.dp)
                    )
                }
            }
        }

        // 4. CONTEXTUAL BOTTOM OVERLAY CARD (GPS Warning / Selected Marker / Active Real OSRM Route)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Honest GPS / Permission prompt when real location isn't available yet
            if (!hardware.locationAvailable && selectedMarker == null && selectedRoute == null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_gps_status_card")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.LocationOff,
                            contentDescription = "Location status",
                            tint = SosCrimson,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    !hardware.permissionGranted -> "Location Permission Required"
                                    !hardware.gpsEnabled -> "Device GPS Is Turned Off"
                                    else -> "Acquiring Live GPS Fix"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryNavyText
                            )
                            Text(
                                text = when {
                                    !hardware.permissionGranted -> "Grant location access to find real nearby hospitals, police stations, and live safe routes."
                                    !hardware.gpsEnabled -> "Enable device GPS to center the map on your live coordinates."
                                    else -> "Waiting for satellite/network location fix, or search any area above."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = SecondaryGrayText
                            )
                        }
                        Button(
                            onClick = {
                                when {
                                    !hardware.permissionGranted -> onRequestLocationPermission()
                                    !hardware.gpsEnabled -> onOpenLocationSettings()
                                    else -> onRefreshGps()
                                }
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = when {
                                    !hardware.permissionGranted -> "Allow"
                                    !hardware.gpsEnabled -> "Settings"
                                    else -> "Retry"
                                },
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // Selected Marker Sheet Card
            selectedMarker?.let { selection ->
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_selected_marker_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when (selection) {
                            is MapMarkerSelection.Place -> {
                                val place = selection.item
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(place.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                                        Text("${place.type.replace('_', ' ')} • ${place.distanceLabel}", style = MaterialTheme.typography.bodySmall, color = PrimaryPurple)
                                        Text(place.address, style = MaterialTheme.typography.bodySmall, color = SecondaryGrayText, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    }
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            onRouteToCoordinate(place.latitude, place.longitude, place.name)
                                            onNavigateToPlaceDetail(place)
                                            selectedMarker = null
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Directions, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Safe Route")
                                    }
                                    OutlinedButton(
                                        onClick = { if (place.phone.isNotBlank()) onDialPlace(place.phone) },
                                        enabled = place.phone.isNotBlank(),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Call, null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (place.phone.isNotBlank()) "Call ${place.phone}" else "No phone listed")
                                    }
                                }
                            }
                            is MapMarkerSelection.Incident -> {
                                val rep = selection.report
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Warning, null, tint = SosCrimson)
                                        Column {
                                            Text(rep.category.replace('_', ' '), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                                            Text("${rep.severity} Severity • ${rep.locationLabel}", style = MaterialTheme.typography.bodySmall, color = SosCrimson)
                                        }
                                    }
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                                Text(rep.description, style = MaterialTheme.typography.bodySmall, color = PrimaryNavyText)
                                Text(
                                    text = "Coordinates: ${String.format(Locale.US, "%.5f, %.5f", rep.latitude, rep.longitude)} • By ${rep.reporterLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryGrayText
                                )
                            }
                            is MapMarkerSelection.Volunteer -> {
                                val v = selection.profile
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${v.displayName} (Opted-In Helper)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                                        Text("${v.areaLabel} • ${v.skills}", style = MaterialTheme.typography.bodySmall, color = SecondaryGrayText)
                                    }
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                            }
                            is MapMarkerSelection.LiveShare -> {
                                val share = selection.share
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text("${share.ownerName} (Live Shared Location)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PrimaryNavyText)
                                        Text(share.locationLabel, style = MaterialTheme.typography.bodySmall, color = PrimaryPurple)
                                    }
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Active Real OSRM Route & Safe Journey Card
            if (routeLoading || routeError != null || selectedRoute != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color.White,
                    shadowElevation = 8.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_active_route_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        when {
                            routeLoading -> {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.2.dp, color = PrimaryPurple)
                                    Text("Calculating live route & crime heatmap risk...", style = MaterialTheme.typography.bodySmall, color = PrimaryNavyText)
                                }
                            }
                            routeError != null && selectedRoute == null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(routeError, style = MaterialTheme.typography.bodySmall, color = SosCrimson, modifier = Modifier.weight(1f))
                                    TextButton(onClick = onClearRoute) { Text("Close") }
                                }
                            }
                            selectedRoute != null -> {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "To: ${selectedDestinationLabel.ifBlank { "Selected Destination" }}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = PrimaryNavyText,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${selectedRoute.etaMinutes} min • ${selectedRoute.distanceKm} km • ${selectedRoute.travelMode} • Safety ${selectedRoute.safetyScore}/100",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = PrimaryPurple,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = "Provider: ${selectedRoute.routeProvider}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SecondaryGrayText
                                        )
                                    }
                                    StatusPill(
                                        text = if (selectedRoute.heatmapWarnings == 0) "0 Alerts" else "${selectedRoute.heatmapWarnings} Alerts",
                                        containerColor = if (selectedRoute.heatmapWarnings == 0) SafeEmeraldSoft else AmberWarnSoft,
                                        contentColor = if (selectedRoute.heatmapWarnings == 0) SafeEmerald else AmberWarn
                                    )
                                    IconButton(onClick = onClearRoute) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear route", tint = SecondaryGrayText)
                                    }
                                }

                                if (calculatedRoutes.size > 1) {
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        items(calculatedRoutes, key = { it.id }) { opt ->
                                            FilterChip(
                                                selected = opt.id == selectedRoute.id,
                                                onClick = { onSelectRouteOption(opt) },
                                                label = { Text("${opt.etaMinutes}m • ${opt.safetyScore}%", fontSize = 11.sp) }
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = selectedRoute.explanation,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = SecondaryGrayText
                                )

                                if (selectedRoute.steps.isNotEmpty()) {
                                    var showSteps by remember(selectedRoute.id) { mutableStateOf(false) }
                                    TextButton(
                                        onClick = { showSteps = !showSteps },
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("map_route_steps_toggle")
                                    ) {
                                        Text(
                                            text = if (showSteps) "Hide Turn-by-Turn (${selectedRoute.steps.size})" else "Show Turn-by-Turn Directions (${selectedRoute.steps.size})",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = PrimaryPurple,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (showSteps) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = SoftLavender,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(max = 120.dp)
                                        ) {
                                            LazyColumn(
                                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                items(selectedRoute.steps.take(15)) { step ->
                                                    Text(
                                                        text = "• $step",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = PrimaryNavyText
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (activeJourney.active) {
                                        Button(
                                            onClick = onConfirmCheckIn,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = SafeEmerald),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Text("I'm Safe Check-In")
                                        }
                                        OutlinedButton(
                                            onClick = onCompleteJourney,
                                            shape = RoundedCornerShape(12.dp)
                                        ) {
                                            Text("End")
                                        }
                                    } else {
                                        Button(
                                            onClick = {
                                                onStartJourney(selectedRoute, selectedDestinationLabel.ifBlank { "Selected Destination" })
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("map_start_journey_button")
                                        ) {
                                            Text("Start Safe Journey")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Quick Incident / Crime Report Modal pinned to real crosshair coordinates
    if (showReportDialog) {
        var category by remember { mutableStateOf("HARASSMENT") }
        var severity by remember { mutableStateOf("HIGH") }
        var locationLabel by remember(centerLat, centerLng, hardware.locationLabel) {
            val useUserLabel = hardware.locationAvailable &&
                RealMapEngine.haversineMeters(centerLat, centerLng, hardware.latitude, hardware.longitude) < 120.0 &&
                hardware.reverseGeocodedAddress.isNotBlank()
            mutableStateOf(
                if (useUserLabel) hardware.reverseGeocodedAddress
                else String.format(Locale.US, "Pin %.5f, %.5f", centerLat, centerLng)
            )
        }
        var description by remember { mutableStateOf("") }
        var anonymous by remember { mutableStateOf(true) }

        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            containerColor = Color.White,
            title = {
                Text("Report Incident at Pin", fontWeight = FontWeight.Bold, color = PrimaryNavyText)
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Coordinates: ${String.format(Locale.US, "%.5f, %.5f", centerLat, centerLng)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = RoyalViolet
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        val cats = listOf(
                            "HARASSMENT" to "Harassment",
                            "UNSAFE_LOCATION" to "Unsafe Area",
                            "POOR_LIGHTING" to "Poor Lighting",
                            "SUSPICIOUS_ACTIVITY" to "Suspicious",
                            "SAFE_HAVEN" to "Safe Haven"
                        )
                        items(cats) { (code, label) ->
                            FilterChip(
                                selected = category == code,
                                onClick = {
                                    category = code
                                    severity = when (code) {
                                        "HARASSMENT", "UNSAFE_LOCATION" -> "HIGH"
                                        "POOR_LIGHTING", "SUSPICIOUS_ACTIVITY" -> "MEDIUM"
                                        else -> "LOW"
                                    }
                                },
                                label = { Text(label, fontSize = 11.sp) }
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("HIGH", "MEDIUM", "LOW").forEach { sev ->
                            FilterChip(
                                selected = severity == sev,
                                onClick = { severity = sev },
                                label = { Text(sev, fontSize = 11.sp) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = locationLabel,
                        onValueChange = { if (it.length <= 140) locationLabel = it },
                        label = { Text("Area / Street Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = description,
                        onValueChange = { if (it.length <= 500) description = it },
                        label = { Text("What happened? (Updates crime heatmap)") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("map_report_description_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Post anonymously", style = MaterialTheme.typography.bodySmall, color = PrimaryNavyText)
                        Switch(checked = anonymous, onCheckedChange = { anonymous = it })
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = description.trim().length >= 3,
                    onClick = {
                        onSubmitGeoIncidentReport(
                            category,
                            severity,
                            locationLabel.trim().ifBlank { String.format(Locale.US, "%.5f, %.5f", centerLat, centerLng) },
                            description.trim(),
                            anonymous,
                            centerLat,
                            centerLng
                        )
                        showReportDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = RoyalViolet),
                    modifier = Modifier.testTag("map_report_submit_button")
                ) {
                    Text("Submit")
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = PrimaryNavyText,
            fontSize = 10.sp
        )
    }
}
