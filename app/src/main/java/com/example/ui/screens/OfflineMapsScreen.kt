package com.example.ui.screens

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.GpsOff
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.core.HardwareStatus
import com.example.data.local.OfflineMapRegionEntity
import com.example.features.maps.ActiveDownloadProgress
import com.example.features.maps.MapBounds
import com.example.features.maps.MapTileUrlBuilder
import com.example.features.maps.OfflineMapCandidate
import com.example.features.maps.OfflineMapCatalog
import com.example.features.maps.OfflineMapManager
import com.example.features.maps.OfflineMapTileMath
import com.example.features.maps.StorageStats
import com.example.ui.components.SafeHerCard
import com.example.ui.theme.BrandPrimaryDark
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.BrandPrimary
import com.example.ui.theme.LavenderCardBg
import com.example.ui.theme.LightLavenderBorder
import com.example.ui.theme.BrandSuccess
import com.example.ui.theme.BrandWarning
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.floor
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OfflineMapsScreen(
    hardwareStatus: HardwareStatus,
    downloadedRegions: List<OfflineMapRegionEntity>,
    storageStats: StorageStats,
    activeDownload: ActiveDownloadProgress?,
    onSearchLocations: suspend (String, Double) -> List<OfflineMapCandidate>,
    onStartDownload: (OfflineMapCandidate) -> Unit,
    onResumeRegion: (OfflineMapRegionEntity) -> Unit,
    onPauseDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onSetActiveRegion: (String) -> Unit,
    onDeleteRegion: (String) -> Unit,
    onResolveTileFile: (regionId: String, z: Int, x: Int, y: Int) -> File?,
    onRefreshLocation: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val activeRegion = remember(downloadedRegions) {
        downloadedRegions.firstOrNull { it.isActive } ?: downloadedRegions.firstOrNull()
    }

    var searchQuery by remember { mutableStateOf("") }
    var radiusKm by remember { mutableDoubleStateOf(6.0) }
    var searching by remember { mutableStateOf(false) }
    var searchResults by remember { mutableStateOf(OfflineMapCatalog.presetRegions) }

    var selectedCandidate by remember {
        mutableStateOf(
            activeRegion?.let {
                OfflineMapCandidate(
                    regionId = it.regionId,
                    name = it.name,
                    stateOrDistrict = it.stateOrDistrict,
                    bounds = MapBounds(it.minLat, it.maxLat, it.minLng, it.maxLng),
                    minZoom = it.minZoom,
                    maxZoom = it.maxZoom,
                    sourceLabel = "Downloaded"
                )
            } ?: OfflineMapCatalog.presetRegions.first()
        )
    }

    // Viewer state (pan/zoom centered on selectedCandidate or activeRegion)
    var viewerZoom by remember { mutableIntStateOf(12) }
    var viewerCenterLat by remember { mutableDoubleStateOf(selectedCandidate.bounds.centerLat) }
    var viewerCenterLng by remember { mutableDoubleStateOf(selectedCandidate.bounds.centerLng) }
    var viewedRegionId by remember { mutableStateOf(activeRegion?.regionId ?: selectedCandidate.regionId) }
    var userManuallySelected by remember { mutableStateOf(false) }
    var tileCacheResetNonce by remember { mutableIntStateOf(0) }

    var regionPendingDelete by remember { mutableStateOf<OfflineMapRegionEntity?>(null) }

    val downloadPlan = remember(selectedCandidate) {
        OfflineMapTileMath.planTileDownload(
            bounds = selectedCandidate.bounds,
            requestedMinZoom = selectedCandidate.minZoom,
            requestedMaxZoom = selectedCandidate.maxZoom
        )
    }

    fun applyRegionToViewer(region: OfflineMapRegionEntity) {
        val restored = OfflineMapCandidate(
            regionId = region.regionId,
            name = region.name,
            stateOrDistrict = region.stateOrDistrict,
            bounds = MapBounds(region.minLat, region.maxLat, region.minLng, region.maxLng),
            minZoom = region.minZoom,
            maxZoom = region.maxZoom,
            sourceLabel = "Downloaded"
        )
        selectedCandidate = restored
        viewedRegionId = restored.regionId
        viewerCenterLat = restored.bounds.centerLat
        viewerCenterLng = restored.bounds.centerLng
        viewerZoom = restored.minZoom.coerceIn(11, 13)
    }

    // Automatically restore persisted Active downloaded map when Room finishes loading after restart
    LaunchedEffect(activeRegion?.regionId, activeRegion?.isActive) {
        if (activeRegion != null && !userManuallySelected) {
            applyRegionToViewer(activeRegion)
        }
    }

    fun selectCandidate(candidate: OfflineMapCandidate, manual: Boolean = true) {
        if (manual) userManuallySelected = true
        selectedCandidate = candidate
        viewedRegionId = candidate.regionId
        viewerCenterLat = candidate.bounds.centerLat
        viewerCenterLng = candidate.bounds.centerLng
        viewerZoom = candidate.minZoom.coerceIn(11, 13)
    }

    fun triggerSearch() {
        scope.launch {
            searching = true
            searchResults = onSearchLocations(searchQuery, radiusKm)
            searching = false
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        TopAppBar(
            title = {
                Column {
                    Text(
                        text = "Offline Maps",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (hardwareStatus.online) {
                            "Online · Ready to download areas"
                        } else {
                            "Offline Mode · Rendering local map tiles"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (hardwareStatus.online) BrandSuccess else BrandWarning
                    )
                }
            },
            navigationIcon = {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("offline_maps_back_button")
                ) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
            },
            actions = {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (hardwareStatus.online) {
                        BrandSuccess.copy(alpha = 0.14f)
                    } else {
                        BrandWarning.copy(alpha = 0.16f)
                    },
                    modifier = Modifier.padding(end = 12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (hardwareStatus.online) Icons.Filled.Wifi else Icons.Filled.CloudOff,
                            contentDescription = null,
                            tint = if (hardwareStatus.online) BrandSuccess else BrandWarning,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (hardwareStatus.online) "Online" else "Offline",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = if (hardwareStatus.online) BrandSuccess else BrandWarning
                        )
                    }
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.background
            )
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Real Interactive Offline Tile Map Viewer
            item {
                SafeHerCard(cornerRadius = 20.dp) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp))
                                .background(LavenderCardBg)
                        ) {
                            OfflineTileMapCanvas(
                                regionId = viewedRegionId,
                                centerLat = viewerCenterLat,
                                centerLng = viewerCenterLng,
                                zoom = viewerZoom,
                                previewBounds = selectedCandidate.bounds,
                                gpsAvailable = hardwareStatus.locationAvailable,
                                gpsLat = hardwareStatus.latitude,
                                gpsLng = hardwareStatus.longitude,
                                downloadedTileTrigger = activeDownload?.downloadedTiles ?: downloadedRegions.sumOf { it.downloadedTiles },
                                cacheResetNonce = tileCacheResetNonce,
                                onResolveTileFile = onResolveTileFile,
                                onPanDelta = { dLat, dLng ->
                                    viewerCenterLat = OfflineMapTileMath.clampLat(viewerCenterLat + dLat)
                                    viewerCenterLng = OfflineMapTileMath.clampLng(viewerCenterLng + dLng)
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Top-left area pill
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Map,
                                        contentDescription = null,
                                        tint = BrandPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${selectedCandidate.name} · z$viewerZoom",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Right-side Zoom & GPS controls
                            Column(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MapRoundControlButton(
                                    icon = Icons.Filled.Add,
                                    contentDescription = "Zoom in",
                                    testTag = "offline_map_zoom_in",
                                    onClick = { viewerZoom = (viewerZoom + 1).coerceAtMost(15) }
                                )
                                MapRoundControlButton(
                                    icon = Icons.Filled.Remove,
                                    contentDescription = "Zoom out",
                                    testTag = "offline_map_zoom_out",
                                    onClick = { viewerZoom = (viewerZoom - 1).coerceAtLeast(10) }
                                )
                                MapRoundControlButton(
                                    icon = Icons.Filled.MyLocation,
                                    contentDescription = "Center on current GPS",
                                    testTag = "offline_map_center_gps",
                                    onClick = {
                                        onRefreshLocation()
                                        if (hardwareStatus.locationAvailable) {
                                            viewerCenterLat = hardwareStatus.latitude
                                            viewerCenterLng = hardwareStatus.longitude
                                            val gpsCandidate = OfflineMapCandidate(
                                                regionId = OfflineMapTileMath.slugRegionId(
                                                    "current_area",
                                                    hardwareStatus.latitude,
                                                    hardwareStatus.longitude
                                                ),
                                                name = hardwareStatus.locationLabel.ifBlank { "My Current Area" },
                                                stateOrDistrict = "Around GPS (${radiusKm.toInt()} km radius)",
                                                bounds = OfflineMapTileMath.boundsAroundPoint(
                                                    hardwareStatus.latitude,
                                                    hardwareStatus.longitude,
                                                    radiusKm
                                                ),
                                                sourceLabel = "GPS Area"
                                            )
                                            selectedCandidate = gpsCandidate
                                            viewedRegionId = gpsCandidate.regionId
                                        }
                                    }
                                )
                            }

                            // Bottom-left legal OSM/CARTO attribution
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color.Black.copy(alpha = 0.62f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(8.dp)
                            ) {
                                val offlineAttribution = remember {
                                    val cartoKey = runCatching { BuildConfig.CARTO_API_KEY }.getOrDefault("")
                                    if (MapTileUrlBuilder.isUsableCartoKey(cartoKey)) {
                                        "© OpenStreetMap contributors · © CARTO"
                                    } else {
                                        "© OpenStreetMap contributors"
                                    }
                                }
                                Text(
                                    text = offlineAttribution,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }

                        // Honest GPS status strip below map
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = if (hardwareStatus.locationAvailable) Icons.Filled.GpsFixed else Icons.Filled.GpsOff,
                                contentDescription = null,
                                tint = if (hardwareStatus.locationAvailable) BrandSuccess else BrandWarning,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (hardwareStatus.locationAvailable) {
                                    "Live GPS: ${String.format("%.4f, %.4f", hardwareStatus.latitude, hardwareStatus.longitude)} (${hardwareStatus.locationLabel})"
                                } else {
                                    "GPS unavailable or permission denied. Enable device Location to center and download your live area."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // 2. Active Download Progress Card (when downloading or paused)
            if (activeDownload != null) {
                item {
                    SafeHerCard(cornerRadius = 18.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (activeDownload.isPaused) {
                                            "Paused: ${activeDownload.regionName}"
                                        } else {
                                            "Downloading: ${activeDownload.regionName}"
                                        },
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "${activeDownload.downloadedTiles}/${activeDownload.totalTiles} tiles · ${OfflineMapTileMath.formatBytes(activeDownload.bytesDownloaded)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "${(activeDownload.fraction * 100f).roundToInt()}%",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = BrandPrimaryDark
                                )
                            }

                            LinearProgressIndicator(
                                progress = { activeDownload.fraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp)),
                                color = BrandPrimary,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (activeDownload.isPaused) {
                                    Button(
                                        onClick = {
                                            val pausedEntity = downloadedRegions.firstOrNull {
                                                it.regionId == activeDownload.regionId
                                            }
                                            if (pausedEntity != null) {
                                                onResumeRegion(pausedEntity)
                                            } else {
                                                onStartDownload(selectedCandidate)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("offline_map_resume_button")
                                    ) {
                                        Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Resume")
                                    }
                                } else {
                                    OutlinedButton(
                                        onClick = onPauseDownload,
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("offline_map_pause_button")
                                    ) {
                                        Icon(Icons.Filled.Pause, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text("Pause")
                                    }
                                }
                                OutlinedButton(
                                    onClick = onCancelDownload,
                                    colors = ButtonDefaults.outlinedButtonColors(contentColor = BrandEmergency),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("offline_map_cancel_button")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }

            // 3. Search & Select Area to Download
            item {
                SafeHerCard(cornerRadius = 18.dp) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Select & Download Map Area",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = {
                                    searchQuery = it
                                    searchResults = OfflineMapCatalog.searchOffline(it)
                                },
                                label = { Text("City, district, state, or area") },
                                singleLine = true,
                                leadingIcon = {
                                    Icon(Icons.Filled.Search, contentDescription = null)
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("offline_map_search_input")
                            )
                            Button(
                                onClick = { triggerSearch() },
                                enabled = !searching,
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                                modifier = Modifier
                                    .height(54.dp)
                                    .testTag("offline_map_search_button")
                            ) {
                                if (searching) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Text("Find")
                                }
                            }
                        }

                        // Coverage radius selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Radius:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            listOf(3.0, 6.0, 10.0).forEach { km ->
                                FilterChip(
                                    selected = radiusKm == km,
                                    onClick = {
                                        radiusKm = km
                                        val centerLat = selectedCandidate.bounds.centerLat
                                        val centerLng = selectedCandidate.bounds.centerLng
                                        selectedCandidate = selectedCandidate.copy(
                                            bounds = OfflineMapTileMath.boundsAroundPoint(centerLat, centerLng, km)
                                        )
                                    },
                                    label = { Text("${km.toInt()} km") }
                                )
                            }
                        }

                        // Quick selectable region pills
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(searchResults.take(10), key = { it.regionId }) { candidate ->
                                val isSelected = candidate.regionId == selectedCandidate.regionId
                                Surface(
                                    onClick = { selectCandidate(candidate) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    border = if (isSelected) BorderStroke(1.5.dp, BrandPrimary) else null,
                                    modifier = Modifier.testTag("offline_region_chip_${candidate.regionId}")
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = candidate.name,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = candidate.stateOrDistrict,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }

                        // Estimate + Device Storage Breakdown
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Selected Area",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = selectedCandidate.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Estimated Download (${downloadPlan.tiles.size} tiles · z${downloadPlan.effectiveMinZoom}–z${downloadPlan.effectiveMaxZoom})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "~${OfflineMapTileMath.formatBytes(downloadPlan.estimatedBytes)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = BrandPrimaryDark
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            Icons.Filled.Storage,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = "Device Storage Free",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = "${OfflineMapTileMath.formatBytes(storageStats.availableBytes)} free · ${OfflineMapTileMath.formatBytes(storageStats.offlineMapsUsedBytes)} maps",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { onStartDownload(selectedCandidate) },
                            enabled = hardwareStatus.online && activeDownload == null,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("offline_map_download_button")
                        ) {
                            Icon(Icons.Filled.CloudDownload, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = if (!hardwareStatus.online) {
                                    "Connect to Internet to Download"
                                } else {
                                    "Download Offline Map (~${OfflineMapTileMath.formatBytes(downloadPlan.estimatedBytes)})"
                                },
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // 4. Downloaded Offline Maps List
            item {
                Text(
                    text = "Downloaded Maps (${downloadedRegions.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 4.dp)
                )
            }

            if (downloadedRegions.isEmpty()) {
                item {
                    SafeHerCard(cornerRadius = 16.dp) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                Icons.Filled.Map,
                                contentDescription = null,
                                tint = BrandPrimary,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "No offline maps downloaded yet",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "Search or pick a city above and tap Download Offline Map to store tiles on your device for zero-internet navigation.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(downloadedRegions, key = { it.regionId }) { region ->
                    DownloadedRegionCard(
                        region = region,
                        isOnline = hardwareStatus.online,
                        isCurrentlyViewed = viewedRegionId == region.regionId,
                        onOpenOffline = {
                            selectCandidate(
                                OfflineMapCandidate(
                                    regionId = region.regionId,
                                    name = region.name,
                                    stateOrDistrict = region.stateOrDistrict,
                                    bounds = MapBounds(region.minLat, region.maxLat, region.minLng, region.maxLng),
                                    minZoom = region.minZoom,
                                    maxZoom = region.maxZoom,
                                    sourceLabel = "Offline"
                                )
                            )
                        },
                        onSetActive = {
                            userManuallySelected = false
                            onSetActiveRegion(region.regionId)
                        },
                        onResume = { onResumeRegion(region) },
                        onDelete = { regionPendingDelete = region }
                    )
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    val pendingDelete = regionPendingDelete
    if (pendingDelete != null) {
        AlertDialog(
            onDismissRequest = { regionPendingDelete = null },
            title = { Text("Delete Offline Map?") },
            text = {
                Text(
                    "Remove ${pendingDelete.name} (${OfflineMapTileMath.formatBytes(pendingDelete.sizeBytes)}) from this device? You can re-download it anytime when online."
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteRegion(pendingDelete.regionId)
                        tileCacheResetNonce++
                        if (viewedRegionId == pendingDelete.regionId) {
                            userManuallySelected = false
                        }
                        regionPendingDelete = null
                    }
                ) {
                    Text("Delete", color = BrandEmergency, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { regionPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun DownloadedRegionCard(
    region: OfflineMapRegionEntity,
    isOnline: Boolean,
    isCurrentlyViewed: Boolean,
    onOpenOffline: () -> Unit,
    onSetActive: () -> Unit,
    onResume: () -> Unit,
    onDelete: () -> Unit
) {
    val isReady = region.status == OfflineMapManager.STATUS_READY
    val isIncomplete = region.status == OfflineMapManager.STATUS_PAUSED ||
        region.status == OfflineMapManager.STATUS_FAILED ||
        region.status == OfflineMapManager.STATUS_CANCELLED

    SafeHerCard(cornerRadius = 16.dp) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onOpenOffline)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = region.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (region.isActive) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = BrandPrimary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "ACTIVE",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = BrandPrimaryDark,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "${region.stateOrDistrict} · ${region.downloadedTiles}/${region.totalTiles} tiles · ${OfflineMapTileMath.formatBytes(region.sizeBytes)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = when {
                        isReady -> BrandSuccess.copy(alpha = 0.14f)
                        isIncomplete -> BrandWarning.copy(alpha = 0.16f)
                        else -> BrandPrimary.copy(alpha = 0.14f)
                    }
                ) {
                    Text(
                        text = region.status,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            isReady -> BrandSuccess
                            isIncomplete -> BrandWarning
                            else -> BrandPrimaryDark
                        },
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenOffline,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isCurrentlyViewed) "Viewing" else "Open Offline", style = MaterialTheme.typography.labelMedium)
                }
                if (isIncomplete && isOnline) {
                    Button(
                        onClick = onResume,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Resume", style = MaterialTheme.typography.labelMedium)
                    }
                } else if (!region.isActive && isReady) {
                    Button(
                        onClick = onSetActive,
                        colors = ButtonDefaults.buttonColors(containerColor = BrandPrimary),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Set Active", style = MaterialTheme.typography.labelMedium)
                    }
                }
                IconButton(
                    onClick = onDelete,
                    modifier = Modifier.testTag("delete_offline_map_${region.regionId}")
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Delete offline map",
                        tint = BrandEmergency
                    )
                }
            }
        }
    }
}

@Composable
private fun MapRoundControlButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        shadowElevation = 2.dp,
        modifier = Modifier
            .size(40.dp)
            .testTag(testTag)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = BrandPrimaryDark,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/**
 * Pure Compose Slippy Map Canvas that loads real cached PNG tiles from device storage
 * on Dispatchers.IO via an LruCache, renders the selected coverage bounding box,
 * supports pan gestures, and overlays the user's real GPS position dot when available.
 */
@Composable
private fun OfflineTileMapCanvas(
    regionId: String,
    centerLat: Double,
    centerLng: Double,
    zoom: Int,
    previewBounds: MapBounds,
    gpsAvailable: Boolean,
    gpsLat: Double,
    gpsLng: Double,
    downloadedTileTrigger: Int,
    cacheResetNonce: Int = 0,
    onResolveTileFile: (regionId: String, z: Int, x: Int, y: Int) -> File?,
    onPanDelta: (dLat: Double, dLng: Double) -> Unit,
    modifier: Modifier = Modifier
) {
    val tileCache = remember { LruCache<String, ImageBitmap>(48) }
    var tileReloadTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(cacheResetNonce) {
        if (cacheResetNonce > 0) {
            tileCache.evictAll()
            tileReloadTick++
        }
    }

    val centerXFrac = OfflineMapTileMath.latLngToTileXFraction(centerLng, zoom)
    val centerYFrac = OfflineMapTileMath.latLngToTileYFraction(centerLat, zoom)
    val centerTileX = floor(centerXFrac).toInt()
    val centerTileY = floor(centerYFrac).toInt()

    // Decode visible 5x3 local PNG tiles off the main thread
    LaunchedEffect(regionId, zoom, centerTileX, centerTileY, downloadedTileTrigger) {
        var loadedAny = false
        withContext(Dispatchers.IO) {
            val maxIndex = (1 shl zoom) - 1
            for (dx in -2..2) {
                for (dy in -1..1) {
                    val tx = (centerTileX + dx).coerceIn(0, maxIndex)
                    val ty = (centerTileY + dy).coerceIn(0, maxIndex)
                    val key = "$regionId/$zoom/$tx/$ty"
                    if (tileCache.get(key) != null) continue
                    val file = onResolveTileFile(regionId, zoom, tx, ty) ?: continue
                    val bmp = runCatching {
                        BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                    }.getOrNull()
                    if (bmp != null) {
                        tileCache.put(key, bmp)
                        loadedAny = true
                    }
                }
            }
        }
        if (loadedAny) {
            tileReloadTick++
        }
    }

    val tileSizePx = 256f

    Canvas(
        modifier = modifier.pointerInput(zoom) {
            detectDragGestures { change, dragAmount ->
                change.consume()
                val scale = (1 shl zoom).toDouble() * tileSizePx.toDouble()
                val dLng = -(dragAmount.x / scale) * 360.0
                val dLat = (dragAmount.y / scale) * 170.0
                onPanDelta(dLat, dLng)
            }
        }
    ) {
        // Read tick so canvas invalidates when IO tiles finish decoding
        val ignoredTick = tileReloadTick
        val halfW = size.width / 2f
        val halfH = size.height / 2f
        val maxIndex = (1 shl zoom) - 1

        // Subtle grid background when tiles are not yet downloaded
        val step = 48f
        var gx = 0f
        while (gx < size.width) {
            drawLine(LightLavenderBorder, Offset(gx, 0f), Offset(gx, size.height), strokeWidth = 1f)
            gx += step
        }
        var gy = 0f
        while (gy < size.height) {
            drawLine(LightLavenderBorder, Offset(0f, gy), Offset(size.width, gy), strokeWidth = 1f)
            gy += step
        }

        // Draw decoded local offline PNG tiles
        for (dx in -2..2) {
            for (dy in -1..1) {
                val tx = centerTileX + dx
                val ty = centerTileY + dy
                if (tx !in 0..maxIndex || ty !in 0..maxIndex) continue
                val key = "$regionId/$zoom/$tx/$ty"
                val img = tileCache.get(key) ?: continue
                val left = halfW + ((tx - centerXFrac) * tileSizePx).toFloat()
                val top = halfH + ((ty - centerYFrac) * tileSizePx).toFloat()
                drawImage(
                    image = img,
                    dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                    dstSize = IntSize(tileSizePx.roundToInt() + 1, tileSizePx.roundToInt() + 1)
                )
            }
        }

        // Draw selected coverage bounding box preview
        val bLeft = halfW + ((OfflineMapTileMath.latLngToTileXFraction(previewBounds.minLng, zoom) - centerXFrac) * tileSizePx).toFloat()
        val bRight = halfW + ((OfflineMapTileMath.latLngToTileXFraction(previewBounds.maxLng, zoom) - centerXFrac) * tileSizePx).toFloat()
        val bTop = halfH + ((OfflineMapTileMath.latLngToTileYFraction(previewBounds.maxLat, zoom) - centerYFrac) * tileSizePx).toFloat()
        val bBottom = halfH + ((OfflineMapTileMath.latLngToTileYFraction(previewBounds.minLat, zoom) - centerYFrac) * tileSizePx).toFloat()
        val rectW = (bRight - bLeft).coerceAtLeast(12f)
        val rectH = (bBottom - bTop).coerceAtLeast(12f)
        drawRect(
            color = BrandPrimary.copy(alpha = 0.14f),
            topLeft = Offset(bLeft, bTop),
            size = Size(rectW, rectH)
        )
        drawRect(
            color = BrandPrimaryDark,
            topLeft = Offset(bLeft, bTop),
            size = Size(rectW, rectH),
            style = Stroke(width = 3f)
        )

        // Draw user's real GPS position dot if available
        if (gpsAvailable) {
            val ux = halfW + ((OfflineMapTileMath.latLngToTileXFraction(gpsLng, zoom) - centerXFrac) * tileSizePx).toFloat()
            val uy = halfH + ((OfflineMapTileMath.latLngToTileYFraction(gpsLat, zoom) - centerYFrac) * tileSizePx).toFloat()
            if (ux in -40f..(size.width + 40f) && uy in -40f..(size.height + 40f)) {
                drawCircle(color = BrandPrimary.copy(alpha = 0.22f), radius = 20f, center = Offset(ux, uy))
                drawCircle(color = Color.White, radius = 9f, center = Offset(ux, uy))
                drawCircle(color = BrandPrimary, radius = 6f, center = Offset(ux, uy))
            }
        }
        if (ignoredTick < 0) Unit
    }
}
