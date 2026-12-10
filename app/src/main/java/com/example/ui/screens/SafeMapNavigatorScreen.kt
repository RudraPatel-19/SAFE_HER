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
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Directions
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VerifiedUser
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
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
import com.example.features.maps.MapItemPayload
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.RealSearchResult
import com.example.ui.components.MapMarkerSelection
import com.example.ui.components.RealInteractiveMapView
import com.example.ui.components.StatusPill
import java.text.SimpleDateFormat
import java.util.Date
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
    onNavigateToPlaceDetail: (RealPlaceItem) -> Unit = {}
) {
    // Map viewport state — centers on real GPS as soon as acquired; world overview until GPS/search provides coordinates
    var hasCenteredOnGps by remember { mutableStateOf(false) }
    var centerLat by remember { mutableDoubleStateOf(20.5937) }
    var centerLng by remember { mutableDoubleStateOf(78.9629) }
    var zoom by remember { mutableFloatStateOf(4.5f) }
    var bearingDegrees by remember { mutableFloatStateOf(0f) }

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
    var showFilterPanel by remember { mutableStateOf(false) }
    var showCrosshair by remember { mutableStateOf(true) }
    var activeFilter by remember { mutableStateOf("ALL") } // ALL | HOSPITAL | POLICE | INCIDENTS | SAFE_HAVENS
    var selectedMarker by remember { mutableStateOf<MapMarkerSelection?>(null) }
    var showReportDialog by remember { mutableStateOf(false) }
    var visibleHeatCount by remember { mutableIntStateOf(0) }
    var mapAttribution by remember { mutableStateOf("© OpenStreetMap contributors") }
    var hasLoadedMapTiles by remember { mutableStateOf(false) }
    var mapTileLoadFailed by remember { mutableStateOf(false) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    var dismissedPlacesError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(placesError) {
        if (placesError == null) {
            dismissedPlacesError = null
        }
    }

    var heatmapCategoryFilter by remember { mutableStateOf("ALL") } // ALL | HARASSMENT | POOR_LIGHTING | UNSAFE_LOCATION | SAFE_HAVEN

    val filteredPlaces = remember(nearbyPlaces, activeFilter) {
        when (activeFilter) {
            "HOSPITAL" -> nearbyPlaces.filter { it.type == "HOSPITAL" || it.type == "PHARMACY" || it.type == "EMERGENCY_MEDICAL" }
            "POLICE" -> nearbyPlaces.filter { it.type == "POLICE" || it.type == "FIRE_STATION" }
            "INCIDENTS", "SAFE_HAVENS" -> emptyList()
            else -> nearbyPlaces
        }
    }

    val filteredReports = remember(communityReports, activeFilter, heatmapCategoryFilter) {
        val byPrimary = when (activeFilter) {
            "HOSPITAL", "POLICE" -> emptyList()
            "SAFE_HAVENS" -> communityReports.filter { it.category.equals("SAFE_HAVEN", ignoreCase = true) }
            "INCIDENTS" -> communityReports.filter { !it.category.equals("SAFE_HAVEN", ignoreCase = true) }
            else -> communityReports
        }
        if (heatmapCategoryFilter == "ALL") {
            byPrimary
        } else {
            byPrimary.filter { it.category.equals(heatmapCategoryFilter, ignoreCase = true) }
        }
    }

    val filteredActiveEvents = remember(activeEvents, activeFilter, heatmapCategoryFilter) {
        if ((activeFilter == "ALL" || activeFilter == "INCIDENTS") && heatmapCategoryFilter == "ALL") {
            activeEvents
        } else {
            emptyList()
        }
    }

    val filteredHeatPoints = remember(heatPoints, activeFilter, heatmapCategoryFilter) {
        val base = when (activeFilter) {
            "HOSPITAL", "POLICE" -> emptyList()
            "SAFE_HAVENS" -> heatPoints.filter { it.isSafeHaven || it.category.equals("SAFE_HAVEN", ignoreCase = true) }
            "INCIDENTS" -> heatPoints.filter { !it.isSafeHaven }
            else -> heatPoints
        }
        if (heatmapCategoryFilter == "ALL") base
        else base.filter { it.category.equals(heatmapCategoryFilter, ignoreCase = true) }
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
            bearingDegrees = bearingDegrees,
            userLat = hardware.latitude,
            userLng = hardware.longitude,
            userLocationAvailable = hardware.locationAvailable,
            showHeatmap = showHeatmap,
            showCrosshair = showCrosshair,
            places = filteredPlaces,
            reports = filteredReports,
            activeEvents = filteredActiveEvents,
            heatPoints = filteredHeatPoints,
            volunteers = if (activeFilter == "ALL") volunteers else emptyList(),
            incomingShares = if (activeFilter == "ALL") incomingShares else emptyList(),
            activeRoute = selectedRoute,
            selectedDestination = selectedDestination,
            onViewportChanged = { newLat, newLng, newZoom ->
                centerLat = newLat
                centerLng = newLng
                zoom = newZoom
            },
            onBearingChanged = { newBearing ->
                bearingDegrees = newBearing
            },
            onMarkerSelected = { selection ->
                selectedMarker = selection
            },
            onVisibleHeatCountChanged = { count ->
                visibleHeatCount = count
            },
            onAttributionResolved = { attr ->
                mapAttribution = attr
            },
            onTileLoadStateChanged = { loaded, failed ->
                hasLoadedMapTiles = loaded
                mapTileLoadFailed = failed
            },
            modifier = Modifier
                .fillMaxSize()
                .testTag("real_interactive_map_canvas")
        )

        // 2. FLOATING TOP SEARCH BAR + COMPACT FILTERS & HEATMAP CONTROLS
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

                // Separate circular search button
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
                        .size(48.dp)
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

                // Filter drawer toggle button
                val filterActive = showFilterPanel || heatmapCategoryFilter != "ALL" || !showHeatmap
                Surface(
                    onClick = { showFilterPanel = !showFilterPanel },
                    shape = CircleShape,
                    color = if (showFilterPanel) PrimaryPurple else Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_filter_toggle_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Tune,
                            contentDescription = "Toggle map filters and heatmap legend",
                            tint = if (showFilterPanel) Color.White else if (filterActive) BrandEmergency else PrimaryNavyText,
                            modifier = Modifier.size(20.dp)
                        )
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

            // Horizontal Category Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val filterTabs = listOf(
                    "ALL" to "All",
                    "HOSPITAL" to "Hospitals",
                    "POLICE" to "Police",
                    "INCIDENTS" to "Incidents",
                    "SAFE_HAVENS" to "Safe Havens"
                )
                items(filterTabs) { (key, label) ->
                    FilterChip(
                        selected = activeFilter == key,
                        onClick = {
                            activeFilter = key
                            if (key != "ALL" && key != "INCIDENTS") {
                                heatmapCategoryFilter = "ALL"
                            }
                        },
                        label = {
                            Text(
                                text = label,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrimaryPurple,
                            selectedLabelColor = Color.White,
                            containerColor = Color.White,
                            labelColor = PrimaryNavyText
                        ),
                        border = null,
                        modifier = Modifier
                            .height(34.dp)
                            .shadow(3.dp, RoundedCornerShape(10.dp))
                            .testTag("map_filter_${key.lowercase()}")
                    )
                }

                item {
                    FilterChip(
                        selected = showHeatmap,
                        onClick = { showHeatmap = !showHeatmap },
                        label = {
                            Text(
                                text = if (showHeatmap) "Heatmap ($visibleHeatCount)" else "Heatmap Off",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Filled.Layers,
                                contentDescription = "Toggle safety heatmap",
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
                            .height(34.dp)
                            .shadow(4.dp, RoundedCornerShape(10.dp))
                            .testTag("map_heatmap_toggle_chip")
                    )
                }

                item {
                    Surface(
                        onClick = onDownloadOfflineMap,
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        shadowElevation = 3.dp,
                        modifier = Modifier
                            .height(34.dp)
                            .testTag("map_offline_packs_chip")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudDownload,
                                contentDescription = "Offline Maps",
                                tint = PrimaryPurple,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Offline",
                                fontSize = 12.sp,
                                color = PrimaryNavyText,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            // Separate Compact Incident-Type Filter Row
            if (activeFilter == "ALL" || activeFilter == "INCIDENTS") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val heatCats = listOf(
                        "ALL" to "All Types",
                        "HARASSMENT" to "Harassment",
                        "UNSAFE_LOCATION" to "Unsafe Area",
                        "POOR_LIGHTING" to "Lighting",
                        "SAFE_HAVEN" to "Safe Haven"
                    )
                    items(heatCats) { (code, label) ->
                        val isSelected = heatmapCategoryFilter == code
                        Surface(
                            onClick = { heatmapCategoryFilter = code },
                            shape = RoundedCornerShape(999.dp),
                            color = if (isSelected) PrimaryPurple else Color.White.copy(alpha = 0.94f),
                            border = BorderStroke(1.dp, if (isSelected) PrimaryPurple else PrimaryBorder),
                            shadowElevation = 2.dp,
                            modifier = Modifier
                                .height(28.dp)
                                .testTag("heatmap_cat_${code.lowercase()}")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 11.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 11.sp,
                                    color = if (isSelected) Color.White else PrimaryNavyText,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            // Collapsible Safety Legend Card
            if (showFilterPanel) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White.copy(alpha = 0.96f),
                    shadowElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_heatmap_legend")
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Safety Markers & Heatmap Legend",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = PrimaryNavyText
                            )
                            Text(
                                text = if (showHeatmap) "$visibleHeatCount visible in area" else "Heatmap hidden",
                                style = MaterialTheme.typography.labelSmall,
                                color = SecondaryGrayText
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LegendDot(BrandEmergency, "Active SOS")
                            LegendDot(DeepPurple, "Reviewed")
                            LegendDot(Color(0xFFEA580C), "Unverified")
                            LegendDot(SafeEmerald, "Safe Haven")
                        }
                    }
                }
            }

            // Explicit Empty State when Heatmap is active with zero points in current area/filter
            if (showHeatmap && (filteredHeatPoints.isEmpty() || visibleHeatCount == 0)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("map_heatmap_empty_state")
                ) {
                    Text(
                        text = "No incident data available in this area.",
                        style = MaterialTheme.typography.labelMedium,
                        color = SecondaryGrayText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }
            }

            // Offline tile guidance when disconnected with no cached tiles
            if (!hardware.online && mapTileLoadFailed && !hasLoadedMapTiles) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = AmberWarnSoft,
                    shadowElevation = 2.dp,
                    modifier = Modifier.testTag("map_offline_tiles_notice")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Offline mode — download an Offline Map pack for street detail.",
                            style = MaterialTheme.typography.labelSmall,
                            color = PrimaryNavyText,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        TextButton(
                            onClick = onDownloadOfflineMap,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                        ) {
                            Text("Packs", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = PrimaryPurple)
                        }
                    }
                }
            }
        }

        val density = LocalDensity.current
        val bottomOverlayDp = with(density) { bottomOverlayHeightPx.toDp() }
        val dynamicControlsBottomPad = if (bottomOverlayHeightPx > 0) bottomOverlayDp + 10.dp else 16.dp

        // 2B. SUBTLE PROVIDER ATTRIBUTION PILL (Bottom-Left)
        Surface(
            shape = RoundedCornerShape(8.dp),
            color = Color.White.copy(alpha = 0.88f),
            shadowElevation = 2.dp,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(start = 12.dp, bottom = dynamicControlsBottomPad)
                .testTag("map_attribution_badge")
        ) {
            Text(
                text = mapAttribution,
                fontSize = 10.sp,
                color = SecondaryGrayText,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
            )
        }

        // 3. FLOATING BOTTOM-RIGHT CONTROLS (Compass, Zoom +/-, Refresh, Current Location, Report '+')
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    end = 14.dp,
                    bottom = dynamicControlsBottomPad
                ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (kotlin.math.abs(bearingDegrees) > 1.5f) {
                Surface(
                    onClick = { bearingDegrees = 0f },
                    shape = CircleShape,
                    color = Color.White,
                    shadowElevation = 5.dp,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("map_compass_reset_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.Explore,
                            contentDescription = "Reset map rotation to north",
                            tint = PrimaryPurple,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(bearingDegrees)
                        )
                    }
                }
            }

            // Zoom + / - Vertical Pill (48dp accessible touch targets)
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.White,
                shadowElevation = 5.dp,
                modifier = Modifier.width(48.dp)
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    IconButton(
                        onClick = { zoom = (zoom + 1f).coerceAtMost(18f) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_zoom_in_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = "Zoom in",
                            tint = PrimaryNavyText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    HorizontalDivider(color = PrimaryBorder, modifier = Modifier.padding(horizontal = 8.dp))
                    IconButton(
                        onClick = { zoom = (zoom - 1f).coerceAtLeast(3f) },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("map_zoom_out_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Remove,
                            contentDescription = "Zoom out",
                            tint = PrimaryNavyText,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // Refresh nearby places & GPS map data
            Surface(
                onClick = { onRefreshNearbyPlaces(centerLat, centerLng) },
                shape = CircleShape,
                color = Color.White,
                shadowElevation = 5.dp,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("map_scan_area_button")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (placesLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = PrimaryPurple
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Refresh nearby emergency places",
                            tint = PrimaryPurple,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            // Recenter to Real GPS Location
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
                    .size(48.dp)
                    .testTag("map_recenter_pin_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (hardware.locationAvailable) Icons.Filled.MyLocation else Icons.Filled.GpsFixed,
                        contentDescription = "Center on my real GPS location",
                        tint = BrandEmergency,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }

            // Purple '+' Report Incident FAB
            Surface(
                onClick = {
                    showCrosshair = true
                    showReportDialog = true
                },
                shape = CircleShape,
                color = PrimaryPurple,
                shadowElevation = 8.dp,
                modifier = Modifier
                    .size(56.dp)
                    .testTag("map_add_incident_fab")
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Filled.AddLocationAlt,
                        contentDescription = "Report incident at map pin",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }
        }

        // 4. CONTEXTUAL BOTTOM OVERLAY CARD (GPS Warning / Places Error / Selected Marker / Active Real OSRM Route)
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .onSizeChanged { bottomOverlayHeightPx = it.height }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (placesError != null && placesError != dismissedPlacesError && selectedMarker == null && selectedRoute == null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White,
                    shadowElevation = 6.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("map_places_error_card")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = placesError,
                            style = MaterialTheme.typography.bodySmall,
                            color = SosCrimson,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { onRefreshNearbyPlaces(centerLat, centerLng) }) {
                            Text("Retry", color = PrimaryPurple, fontWeight = FontWeight.Bold)
                        }
                        IconButton(
                            onClick = { dismissedPlacesError = placesError },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss error", tint = SecondaryGrayText, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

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
                                val isSafeHaven = rep.category.equals("SAFE_HAVEN", ignoreCase = true)
                                val isReviewed = rep.status.equals("REVIEWED", ignoreCase = true)
                                val isLighting = rep.category.equals("POOR_LIGHTING", ignoreCase = true)
                                val accentColor = when {
                                    isSafeHaven -> SafeEmerald
                                    isReviewed -> DeepPurple
                                    else -> Color(0xFFEA580C)
                                }
                                val verificationLabel = when {
                                    isSafeHaven -> "Safe Haven"
                                    isReviewed -> "Reviewed"
                                    else -> "Unverified"
                                }
                                val formattedDate = remember(rep.createdAt) {
                                    rep.createdAt?.toDate()?.let { date ->
                                        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(date)
                                    } ?: "Recently reported"
                                }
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
                                        Icon(
                                            imageVector = when {
                                                isSafeHaven -> Icons.Filled.VerifiedUser
                                                isLighting -> Icons.Filled.Lightbulb
                                                else -> Icons.Filled.Warning
                                            },
                                            contentDescription = rep.category,
                                            tint = accentColor
                                        )
                                        Column {
                                            Text(
                                                text = rep.locationLabel.ifBlank { rep.category.replace('_', ' ') },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PrimaryNavyText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${rep.category.replace('_', ' ')} • ${rep.severity} • $formattedDate",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = accentColor
                                            )
                                        }
                                    }
                                    StatusPill(
                                        text = verificationLabel,
                                        containerColor = accentColor.copy(alpha = 0.14f),
                                        contentColor = accentColor
                                    )
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                                Text(
                                    text = rep.description.ifBlank { "Community safety update logged at this area." },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = PrimaryNavyText
                                )
                                Text(
                                    text = "Approx. ${String.format(Locale.US, "%.4f, %.4f", rep.latitude, rep.longitude)} • Submitted anonymously",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SecondaryGrayText
                                )
                                Button(
                                    onClick = {
                                        onRouteToCoordinate(
                                            rep.latitude,
                                            rep.longitude,
                                            rep.locationLabel.ifBlank { rep.category.replace('_', ' ') }
                                        )
                                        selectedMarker = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryPurple),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Directions, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Safe Route")
                                }
                            }
                            is MapMarkerSelection.ActiveSos -> {
                                val ev = selection.event
                                val evDate = remember(ev.createdAt) {
                                    ev.createdAt?.toDate()?.let { date ->
                                        SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.getDefault()).format(date)
                                    } ?: "Active now"
                                }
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
                                        Icon(Icons.Filled.Shield, contentDescription = "Active SOS", tint = BrandEmergency)
                                        Column {
                                            Text(
                                                text = ev.location.label.ifBlank { "Active Emergency SOS" },
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = PrimaryNavyText,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "Active SOS • ${ev.lifecycleStatus.replace('_', ' ')} • $evDate",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = BrandEmergency
                                            )
                                        }
                                    }
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                                Button(
                                    onClick = {
                                        onRouteToCoordinate(
                                            ev.location.latitude,
                                            ev.location.longitude,
                                            ev.location.label.ifBlank { "Emergency Location" }
                                        )
                                        selectedMarker = null
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BrandEmergency),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.Filled.Directions, null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Safe Route")
                                }
                            }
                            is MapMarkerSelection.Cluster -> {
                                val cluster = selection.cluster
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${cluster.count} Nearby Markers",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PrimaryNavyText
                                    )
                                    IconButton(onClick = { selectedMarker = null }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = SecondaryGrayText)
                                    }
                                }
                                LazyColumn(
                                    modifier = Modifier.heightIn(max = 180.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    items(cluster.items) { payload ->
                                        val rowTitle = when (payload) {
                                            is MapItemPayload.ActiveSos -> "Active SOS: ${payload.event.location.label.ifBlank { "Emergency Alert" }}"
                                            is MapItemPayload.Incident -> "${payload.report.category.replace('_', ' ')} • ${payload.report.locationLabel}"
                                            is MapItemPayload.Place -> "${payload.item.name} (${payload.item.type.replace('_', ' ')})"
                                            is MapItemPayload.Volunteer -> "${payload.profile.displayName} (Helper)"
                                            is MapItemPayload.LiveShare -> "${payload.share.ownerName} (Live Share)"
                                        }
                                        Surface(
                                            onClick = {
                                                selectedMarker = when (payload) {
                                                    is MapItemPayload.ActiveSos -> MapMarkerSelection.ActiveSos(payload.event)
                                                    is MapItemPayload.Incident -> MapMarkerSelection.Incident(payload.report)
                                                    is MapItemPayload.Place -> MapMarkerSelection.Place(payload.item)
                                                    is MapItemPayload.Volunteer -> MapMarkerSelection.Volunteer(payload.profile)
                                                    is MapItemPayload.LiveShare -> MapMarkerSelection.LiveShare(payload.share)
                                                }
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            color = SoftLavender,
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = rowTitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = PrimaryNavyText,
                                                fontWeight = FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                }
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
