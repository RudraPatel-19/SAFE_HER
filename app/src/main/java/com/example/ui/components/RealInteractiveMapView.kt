package com.example.ui.components

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.EmergencyEventRecord
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.VolunteerProfile
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.LiveMapTileRepository
import com.example.features.maps.MapCluster
import com.example.features.maps.MapItemPayload
import com.example.features.maps.MapMarkerClusterer
import com.example.features.maps.OfflineMapTileMath
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import com.example.features.maps.SafetyZoneArea
import com.example.features.maps.SafetyZoneRiskLevel
import com.example.ui.theme.BrandEmergency
import com.example.ui.theme.DeepPurple
import com.example.ui.theme.EmergencyServiceBlue
import com.example.ui.theme.PrimaryPurple
import com.example.ui.theme.SafetyZoneGreen
import com.example.ui.theme.SafetyZoneGrey
import com.example.ui.theme.SafetyZoneModerate
import com.example.ui.theme.SafetyZoneOrange
import com.example.ui.theme.SafetyZoneRed
import com.example.ui.theme.VividPurple
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

sealed interface MapMarkerSelection {
    data class Place(val item: RealPlaceItem) : MapMarkerSelection
    data class Incident(val report: CommunityReport) : MapMarkerSelection
    data class ActiveSos(val event: EmergencyEventRecord) : MapMarkerSelection
    data class Volunteer(val profile: VolunteerProfile) : MapMarkerSelection
    data class LiveShare(val share: LiveLocationShare) : MapMarkerSelection
    data class Cluster(val cluster: MapCluster) : MapMarkerSelection
}

/**
 * Full-bleed interactive Web Mercator street map backed by OpenStreetMap raster tiles
 * (or authenticated CARTO Voyager if CARTO_API_KEY is configured, plus offline tile fallback),
 * deterministic marker clustering, category-distinct pins, real Firestore heatmap, and OSRM routing.
 */
@Composable
fun RealInteractiveMapView(
    centerLat: Double,
    centerLng: Double,
    zoom: Float,
    bearingDegrees: Float = 0f,
    userLat: Double,
    userLng: Double,
    userLocationAvailable: Boolean,
    showHeatmap: Boolean,
    showCrosshair: Boolean,
    places: List<RealPlaceItem>,
    reports: List<CommunityReport>,
    activeEvents: List<EmergencyEventRecord> = emptyList(),
    heatPoints: List<CrimeHeatPoint>,
    volunteers: List<VolunteerProfile>,
    incomingShares: List<LiveLocationShare>,
    activeRoute: RealRouteResult?,
    selectedDestination: RealGeoPoint?,
    onViewportChanged: (newLat: Double, newLng: Double, newZoom: Float) -> Unit,
    onBearingChanged: (Float) -> Unit = {},
    onMarkerSelected: (MapMarkerSelection) -> Unit,
    onVisibleHeatCountChanged: (Int) -> Unit = {},
    onAttributionResolved: (String) -> Unit = {},
    onTileLoadStateChanged: (hasLoadedTiles: Boolean, tileLoadFailed: Boolean) -> Unit = { _, _ -> },
    showSafetyZones: Boolean = true,
    safetyZones: List<SafetyZoneArea> = emptyList(),
    selectedZoneId: String? = null,
    allRoutes: List<RealRouteResult> = emptyList(),
    onAreaTapped: (lat: Double, lng: Double, zone: SafetyZoneArea?) -> Unit = { _, _, _ -> },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tileRepo = remember(context) { LiveMapTileRepository(context.applicationContext) }
    var tileUpdateTick by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var hasLoadedAnyTile by remember { mutableStateOf(false) }
    var tileLoadFailed by remember { mutableStateOf(false) }

    val density = context.resources.displayMetrics.density
    val tileSizePx = 256f * density.coerceIn(1.5f, 2.5f)
    val intZoom = zoom.roundToInt().coerceIn(3, 18)

    LaunchedEffect(tileRepo) {
        onAttributionResolved(tileRepo.attributionLabel)
    }

    // Build unified clusterable marker list from genuine data only (never synthetic pins)
    val clusterInputs = remember(places, reports, activeEvents, volunteers, incomingShares) {
        buildList {
            activeEvents.forEach { ev ->
                if (ev.status.equals("ACTIVE", ignoreCase = true) &&
                    ev.location.available &&
                    RealMapEngine.isUsableRealCoordinate(ev.location.latitude, ev.location.longitude)
                ) {
                    add(MapItemPayload.ActiveSos(ev))
                }
            }
            reports.forEach { rep ->
                if (rep.hasRealCoordinates &&
                    !rep.status.equals("RESOLVED", ignoreCase = true) &&
                    RealMapEngine.isUsableRealCoordinate(rep.latitude, rep.longitude)
                ) {
                    add(MapItemPayload.Incident(rep))
                }
            }
            places.forEach { place ->
                if (RealMapEngine.isUsableRealCoordinate(place.latitude, place.longitude)) {
                    add(MapItemPayload.Place(place))
                }
            }
            incomingShares.forEach { share ->
                if (RealMapEngine.isUsableRealCoordinate(share.latitude, share.longitude)) {
                    add(MapItemPayload.LiveShare(share))
                }
            }
            volunteers.forEach { vol ->
                if (vol.locationSharingEnabled && RealMapEngine.isUsableRealCoordinate(vol.latitude, vol.longitude)) {
                    add(MapItemPayload.Volunteer(vol))
                }
            }
        }
    }

    val clusters = remember(clusterInputs, zoom, tileSizePx, density) {
        MapMarkerClusterer.clusterItems(
            items = clusterInputs,
            zoom = zoom,
            tileSizePx = tileSizePx,
            clusterRadiusPx = 46f * density
        )
    }

    LaunchedEffect(heatPoints, centerLat, centerLng, zoom, canvasSize) {
        val count = MapMarkerClusterer.countVisibleHeatPoints(
            heatPoints = heatPoints,
            centerLat = centerLat,
            centerLng = centerLng,
            zoom = zoom,
            viewportWidthPx = canvasSize.width.toFloat(),
            viewportHeightPx = canvasSize.height.toFloat(),
            tileSizePx = tileSizePx
        )
        onVisibleHeatCountChanged(count)
    }

    val latestLat by rememberUpdatedState(centerLat)
    val latestLng by rememberUpdatedState(centerLng)
    val latestZoom by rememberUpdatedState(zoom)
    val latestBearing by rememberUpdatedState(bearingDegrees)
    val latestClusters by rememberUpdatedState(clusters)
    val latestSafetyZones by rememberUpdatedState(safetyZones)
    val latestShowSafetyZones by rememberUpdatedState(showSafetyZones)
    val latestOnViewportChanged by rememberUpdatedState(onViewportChanged)
    val latestOnBearingChanged by rememberUpdatedState(onBearingChanged)
    val latestOnMarkerSelected by rememberUpdatedState(onMarkerSelected)
    val latestOnAreaTapped by rememberUpdatedState(onAreaTapped)

    LaunchedEffect(hasLoadedAnyTile, tileLoadFailed) {
        onTileLoadStateChanged(hasLoadedAnyTile, tileLoadFailed)
    }

    // Load visible tiles asynchronously as viewport pans/zooms; update Compose state on Main thread
    LaunchedEffect(centerLat, centerLng, intZoom, canvasSize) {
        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@LaunchedEffect
        val centerTileX = OfflineMapTileMath.latLngToTileXFraction(centerLng, intZoom)
        val centerTileY = OfflineMapTileMath.latLngToTileYFraction(centerLat, intZoom)
        val halfTilesX = ceil((canvasSize.width / 2.0) / tileSizePx).toInt() + 1
        val halfTilesY = ceil((canvasSize.height / 2.0) / tileSizePx).toInt() + 1
        val minTx = floor(centerTileX).toInt() - halfTilesX
        val maxTx = floor(centerTileX).toInt() + halfTilesX
        val minTy = floor(centerTileY).toInt() - halfTilesY
        val maxTy = floor(centerTileY).toInt() + halfTilesY
        val maxIndex = (1 shl intZoom) - 1

        var anyMemCached = false
        for (ty in minTy.coerceAtLeast(0)..maxTy.coerceAtMost(maxIndex)) {
            for (tx in minTx..maxTx) {
                val wrappedTx = ((tx % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1)
                if (tileRepo.getMemoryCachedTile(intZoom, wrappedTx, ty) != null) {
                    anyMemCached = true
                } else {
                    launch {
                        val bmp = tileRepo.loadTile(intZoom, wrappedTx, ty)
                        if (bmp != null) {
                            hasLoadedAnyTile = true
                            tileLoadFailed = false
                            tileUpdateTick++
                        } else if (!hasLoadedAnyTile) {
                            tileLoadFailed = true
                        }
                    }
                }
            }
        }
        if (anyMemCached) {
            hasLoadedAnyTile = true
            tileLoadFailed = false
        }
    }

    val markerLabelPaint = remember {
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            textAlign = Paint.Align.CENTER
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF3EEFA))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, rotationChange ->
                    val currentZ = latestZoom
                    val newZoom = if (zoomChange != 1f && zoomChange > 0.1f) {
                        (currentZ + (ln(zoomChange.toDouble()) / ln(2.0)).toFloat()).coerceIn(3f, 18f)
                    } else {
                        currentZ
                    }
                    val nextBearing = if (kotlin.math.abs(rotationChange) > 0.01f) {
                        ((latestBearing + rotationChange) % 360f + 360f) % 360f
                    } else {
                        latestBearing
                    }
                    if (nextBearing != latestBearing) {
                        latestOnBearingChanged(nextBearing)
                    }
                    val rad = Math.toRadians(-nextBearing.toDouble())
                    val unrotatedPanX = (pan.x * cos(rad) - pan.y * sin(rad)).toFloat()
                    val unrotatedPanY = (pan.x * sin(rad) + pan.y * cos(rad)).toFloat()

                    val scale = 2.0.pow(newZoom - floor(newZoom.toDouble())) * tileSizePx
                    val zFloor = floor(newZoom.toDouble()).toInt().coerceIn(3, 18)
                    val cx = OfflineMapTileMath.latLngToTileXFraction(latestLng, zFloor) - (unrotatedPanX / scale)
                    val cy = OfflineMapTileMath.latLngToTileYFraction(latestLat, zFloor) - (unrotatedPanY / scale)
                    val newLng = OfflineMapTileMath.clampLng(OfflineMapTileMath.tileXToLng(cx, zFloor))
                    val newLat = OfflineMapTileMath.clampLat(OfflineMapTileMath.tileYToLat(cy, zFloor))
                    latestOnViewportChanged(newLat, newLng, newZoom)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        latestOnViewportChanged(latestLat, latestLng, (latestZoom + 1.5f).coerceAtMost(18f))
                    },
                    onTap = { tapOffset ->
                        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@detectTapGestures
                        val hitRadiusPx = 34f * density
                        val z = latestZoom
                        val bearing = latestBearing
                        val wPx = canvasSize.width.toFloat()
                        val hPx = canvasSize.height.toFloat()

                        val hitCluster = latestClusters
                            .map { cluster ->
                                val pos = projectLatLngToScreen(
                                    lat = cluster.centerLat,
                                    lng = cluster.centerLng,
                                    centerLat = latestLat,
                                    centerLng = latestLng,
                                    zoom = z,
                                    tileSizePx = tileSizePx,
                                    widthPx = wPx,
                                    heightPx = hPx,
                                    bearingDegrees = bearing
                                )
                                val dist = hypot((pos.x - tapOffset.x).toDouble(), (pos.y - tapOffset.y).toDouble())
                                cluster to dist
                            }
                            .filter { it.second <= hitRadiusPx }
                            .minWithOrNull(compareBy<Pair<MapCluster, Double>> { -it.first.dominantUrgency }.thenBy { it.second })
                            ?.first

                        if (hitCluster == null) {
                            val tappedGeo = screenToLatLng(
                                tapX = tapOffset.x,
                                tapY = tapOffset.y,
                                centerLat = latestLat,
                                centerLng = latestLng,
                                zoom = z,
                                tileSizePx = tileSizePx,
                                widthPx = wPx,
                                heightPx = hPx,
                                bearingDegrees = bearing
                            )
                            val matchedZone = if (latestShowSafetyZones) {
                                latestSafetyZones
                                    .map { zone ->
                                        zone to RealMapEngine.haversineMeters(
                                            tappedGeo.latitude,
                                            tappedGeo.longitude,
                                            zone.centerLat,
                                            zone.centerLng
                                        )
                                    }
                                    .filter { (zone, d) -> d <= zone.radiusMeters }
                                    .minByOrNull { it.second }
                                    ?.first
                            } else {
                                null
                            }
                            latestOnAreaTapped(tappedGeo.latitude, tappedGeo.longitude, matchedZone)
                            return@detectTapGestures
                        }

                        if (hitCluster.isCluster) {
                            val hasDistinctPoints = hitCluster.items.any { item ->
                                RealMapEngine.haversineMeters(
                                    hitCluster.centerLat,
                                    hitCluster.centerLng,
                                    item.latitude,
                                    item.longitude
                                ) > 20.0
                            }
                            if (z < 15.8f && hasDistinctPoints) {
                                latestOnViewportChanged(
                                    hitCluster.centerLat,
                                    hitCluster.centerLng,
                                    (z + 2.2f).coerceAtMost(17.2f)
                                )
                            } else {
                                latestOnMarkerSelected(MapMarkerSelection.Cluster(hitCluster))
                            }
                        } else {
                            when (val single = hitCluster.items.first()) {
                                is MapItemPayload.ActiveSos -> latestOnMarkerSelected(MapMarkerSelection.ActiveSos(single.event))
                                is MapItemPayload.Incident -> latestOnMarkerSelected(MapMarkerSelection.Incident(single.report))
                                is MapItemPayload.Place -> latestOnMarkerSelected(MapMarkerSelection.Place(single.item))
                                is MapItemPayload.Volunteer -> latestOnMarkerSelected(MapMarkerSelection.Volunteer(single.profile))
                                is MapItemPayload.LiveShare -> latestOnMarkerSelected(MapMarkerSelection.LiveShare(single.share))
                            }
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            @Suppress("UNUSED_VARIABLE")
            val redrawTrigger = tileUpdateTick

            val w = size.width
            val h = size.height
            if (w <= 0f || h <= 0f) return@Canvas

            val zInt = zoom.roundToInt().coerceIn(3, 18)
            val zoomScale = 2.0.pow((zoom - zInt).toDouble()).toFloat()
            val scaledTilePx = tileSizePx * zoomScale
            val centerTx = OfflineMapTileMath.latLngToTileXFraction(centerLng, zInt)
            val centerTy = OfflineMapTileMath.latLngToTileYFraction(centerLat, zInt)

            val halfTilesX = ceil((w / 2.0) / scaledTilePx).toInt() + 1
            val halfTilesY = ceil((h / 2.0) / scaledTilePx).toInt() + 1
            val minTx = floor(centerTx).toInt() - halfTilesX
            val maxTx = floor(centerTx).toInt() + halfTilesX
            val minTy = floor(centerTy).toInt() - halfTilesY
            val maxTy = floor(centerTy).toInt() + halfTilesY
            val maxIndex = (1 shl zInt) - 1

            // 1. Raster street map tiles (OpenStreetMap / Authenticated CARTO / Offline Packs)
            val tilePadding = if (kotlin.math.abs(bearingDegrees) > 1f) 1 else 0
            rotate(degrees = bearingDegrees, pivot = Offset(w / 2f, h / 2f)) {
                for (ty in (minTy - tilePadding).coerceAtLeast(0)..(maxTy + tilePadding).coerceAtMost(maxIndex)) {
                    for (tx in (minTx - tilePadding)..(maxTx + tilePadding)) {
                        val wrappedTx = ((tx % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1)
                        val left = (w / 2f + (tx - centerTx) * scaledTilePx).roundToInt()
                        val top = (h / 2f + (ty - centerTy) * scaledTilePx).roundToInt()
                        val tileSide = ceil(scaledTilePx.toDouble()).toInt() + 1
                        val bmp = tileRepo.getMemoryCachedTile(zInt, wrappedTx, ty)
                        if (bmp != null) {
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(left, top),
                                dstSize = IntSize(tileSide, tileSide)
                            )
                        } else {
                            drawRect(
                                color = Color(0xFFF3EEFA),
                                topLeft = Offset(left.toFloat(), top.toFloat()),
                                size = Size(tileSide.toFloat(), tileSide.toFloat())
                            )
                            drawLine(
                                color = Color(0xFFE5DDF5),
                                start = Offset(left.toFloat(), top.toFloat()),
                                end = Offset(left.toFloat() + tileSide, top.toFloat()),
                                strokeWidth = 1f
                            )
                            drawLine(
                                color = Color(0xFFE5DDF5),
                                start = Offset(left.toFloat(), top.toFloat()),
                                end = Offset(left.toFloat(), top.toFloat() + tileSide),
                                strokeWidth = 1f
                            )
                        }
                    }
                }
            }

            fun toScreen(lat: Double, lng: Double): Offset =
                projectLatLngToScreen(lat, lng, centerLat, centerLng, zoom, tileSizePx, w, h, bearingDegrees)

            // 1B. Default Safety Zone Overlays (Green / Yellow-Orange / Red / Grey)
            if (showSafetyZones && safetyZones.isNotEmpty()) {
                val zoomPow = 2.0.pow(zoom.toDouble())
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(10f * density, 7f * density), 0f)
                safetyZones.forEach { zone ->
                    val pos = toScreen(zone.centerLat, zone.centerLng)
                    val metersPerPx = (156543.03392 * cos(Math.toRadians(zone.centerLat)).coerceAtLeast(0.15) / zoomPow) *
                        (256.0 / tileSizePx.toDouble())
                    val radiusPx = (zone.radiusMeters / metersPerPx.coerceAtLeast(0.05))
                        .toFloat()
                        .coerceIn(22f * density, 260f * density)

                    if (pos.x < -radiusPx || pos.x > w + radiusPx || pos.y < -radiusPx || pos.y > h + radiusPx) {
                        return@forEach
                    }

                    val isSelected = selectedZoneId != null && selectedZoneId == zone.id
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
                    val strokeAlpha = if (isSelected) 0.92f else 0.62f
                    val strokeWidth = if (isSelected) 2.8f * density else 1.6f * density

                    drawCircle(
                        color = zoneColor.copy(alpha = fillAlpha),
                        radius = radiusPx,
                        center = pos
                    )
                    drawCircle(
                        color = zoneColor.copy(alpha = strokeAlpha),
                        radius = radiusPx,
                        center = pos,
                        style = Stroke(
                            width = strokeWidth,
                            pathEffect = if (zone.riskLevel == SafetyZoneRiskLevel.INSUFFICIENT_DATA) dashEffect else null
                        )
                    )
                }
            }

            // 2. Real Firestore Safety & Crime Density Heatmap
            if (showHeatmap && heatPoints.isNotEmpty()) {
                val baseRadiusPx = (34f * density * 2.0.pow(((zoom - 13f).coerceIn(-3f, 3.5f)).toDouble()).toFloat())
                    .coerceIn(28f * density, 165f * density)

                heatPoints.forEach { pt ->
                    val pos = toScreen(pt.latitude, pt.longitude)
                    if (pos.x < -baseRadiusPx || pos.x > w + baseRadiusPx || pos.y < -baseRadiusPx || pos.y > h + baseRadiusPx) {
                        return@forEach
                    }
                    val radius = baseRadiusPx * (0.75f + pt.weight * 0.55f)
                    val colors = when {
                        pt.isSafeHaven -> listOf(
                            Color(0xFF10B981).copy(alpha = 0.34f),
                            Color(0xFF34D399).copy(alpha = 0.16f),
                            Color.Transparent
                        )
                        pt.weight >= 0.75f -> listOf(
                            Color(0xFFDC2626).copy(alpha = 0.52f),
                            Color(0xFFF97316).copy(alpha = 0.34f),
                            Color(0xFFFACC15).copy(alpha = 0.16f),
                            Color.Transparent
                        )
                        pt.weight >= 0.45f -> listOf(
                            Color(0xFFEA580C).copy(alpha = 0.44f),
                            Color(0xFFF59E0B).copy(alpha = 0.22f),
                            Color.Transparent
                        )
                        else -> listOf(
                            Color(0xFFF59E0B).copy(alpha = 0.34f),
                            Color(0xFFFDE047).copy(alpha = 0.14f),
                            Color.Transparent
                        )
                    }
                    drawCircle(
                        brush = Brush.radialGradient(colors = colors, center = pos, radius = radius),
                        radius = radius,
                        center = pos
                    )
                }
            }

            // 3A. Alternative Unselected Routes (for transparent safest vs shortest comparison)
            allRoutes.filter { it.id != activeRoute?.id && it.polyline.size >= 2 }.forEach { altRoute ->
                val altPath = Path()
                altRoute.polyline.forEachIndexed { idx, geo ->
                    val p = toScreen(geo.latitude, geo.longitude)
                    if (idx == 0) altPath.moveTo(p.x, p.y) else altPath.lineTo(p.x, p.y)
                }
                drawPath(
                    path = altPath,
                    color = Color.White.copy(alpha = 0.75f),
                    style = Stroke(width = 7f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = altPath,
                    color = SafetyZoneGrey.copy(alpha = 0.65f),
                    style = Stroke(width = 4f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
            }

            // 3B. Active Real OSRM Route Polyline + Highlighted Risky Locations Along Route
            if (activeRoute != null && activeRoute.polyline.size >= 2) {
                val routePath = Path()
                activeRoute.polyline.forEachIndexed { idx, geo ->
                    val p = toScreen(geo.latitude, geo.longitude)
                    if (idx == 0) routePath.moveTo(p.x, p.y) else routePath.lineTo(p.x, p.y)
                }
                val routeColor = when {
                    activeRoute.heatmapWarnings == 0 && activeRoute.routeType == "SAFEST_LIT" -> SafetyZoneGreen
                    activeRoute.heatmapWarnings == 0 -> PrimaryPurple
                    else -> SafetyZoneOrange
                }
                drawPath(
                    path = routePath,
                    color = Color.White,
                    style = Stroke(width = 10f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawPath(
                    path = routePath,
                    color = routeColor,
                    style = Stroke(width = 6f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )

                // Highlight risky locations along active route
                activeRoute.riskyLocations.forEach { risk ->
                    val rPos = toScreen(risk.latitude, risk.longitude)
                    val riskColor = if (risk.severity.equals("HIGH", ignoreCase = true)) SafetyZoneRed else SafetyZoneOrange
                    drawCircle(color = riskColor.copy(alpha = 0.24f), radius = 19f * density, center = rPos)
                    drawCircle(color = Color.White, radius = 11f * density, center = rPos)
                    drawCircle(color = riskColor, radius = 8.5f * density, center = rPos)
                    markerLabelPaint.textSize = 10.5f * density
                    val baseline = rPos.y - (markerLabelPaint.descent() + markerLabelPaint.ascent()) / 2f
                    drawContext.canvas.nativeCanvas.drawText("!", rPos.x, baseline, markerLabelPaint)
                }
            }

            // 4. Selected Destination Pin
            if (selectedDestination != null && RealMapEngine.isUsableRealCoordinate(selectedDestination.latitude, selectedDestination.longitude)) {
                val destPos = toScreen(selectedDestination.latitude, selectedDestination.longitude)
                drawCircle(color = PrimaryPurple.copy(alpha = 0.22f), radius = 19f * density, center = destPos)
                drawCircle(color = Color.White, radius = 10.5f * density, center = destPos)
                drawCircle(color = PrimaryPurple, radius = 7.5f * density, center = destPos)
            }

            // 5. Clustered & Individual Category Markers
            clusters.sortedBy { it.dominantUrgency }.forEach { cluster ->
                val pos = toScreen(cluster.centerLat, cluster.centerLng)
                if (pos.x < -64f || pos.x > w + 64f || pos.y < -64f || pos.y > h + 64f) return@forEach

                if (cluster.isCluster) {
                    val clusterColor = when {
                        cluster.items.any { it is MapItemPayload.ActiveSos } -> BrandEmergency
                        cluster.items.any { it is MapItemPayload.Incident } -> DeepPurple
                        cluster.items.all { it is MapItemPayload.Place && it.item.type == "HOSPITAL" } -> Color(0xFF2F6FED)
                        else -> PrimaryPurple
                    }
                    drawClusterBadge(pos, density, cluster.count, clusterColor, markerLabelPaint)
                } else {
                    when (val item = cluster.items.first()) {
                        is MapItemPayload.ActiveSos -> drawActiveSosMarker(pos, density, markerLabelPaint)
                        is MapItemPayload.Incident -> drawCategorizedIncidentMarker(pos, density, item.report, markerLabelPaint)
                        is MapItemPayload.Place -> when (item.item.type) {
                            "HOSPITAL" -> drawHospitalMarker(pos, density)
                            "POLICE" -> drawPoliceShieldMarker(pos, density)
                            "FIRE_STATION" -> drawSimpleLetterMarker(pos, density, SafetyZoneOrange, "F", markerLabelPaint)
                            "VERIFIED_SAFE_PLACE" -> drawSimpleLetterMarker(pos, density, SafetyZoneGreen, "S", markerLabelPaint)
                            "EMERGENCY_ASSISTANCE", "EMERGENCY_MEDICAL" -> drawSimpleLetterMarker(pos, density, DeepPurple, "E", markerLabelPaint)
                            "PHARMACY" -> drawSimpleLetterMarker(pos, density, Color(0xFF059669), "Rx", markerLabelPaint)
                            else -> drawSimpleLetterMarker(pos, density, EmergencyServiceBlue, "T", markerLabelPaint)
                        }
                        is MapItemPayload.Volunteer -> drawSimpleLetterMarker(pos, density, Color(0xFF9333EA), "V", markerLabelPaint)
                        is MapItemPayload.LiveShare -> {
                            val initial = item.share.ownerName.firstOrNull()?.uppercaseChar()?.toString() ?: "L"
                            drawSimpleLetterMarker(pos, density, Color(0xFF0284C7), initial, markerLabelPaint)
                        }
                    }
                }
            }

            // 6. User Real GPS Blue Dot
            if (userLocationAvailable && RealMapEngine.isUsableRealCoordinate(userLat, userLng)) {
                val uPos = toScreen(userLat, userLng)
                drawCircle(color = Color(0xFF2563EB).copy(alpha = 0.20f), radius = 20f * density, center = uPos)
                drawCircle(color = Color.White, radius = 9.5f * density, center = uPos)
                drawCircle(color = Color(0xFF2563EB), radius = 6.5f * density, center = uPos)
            }

            // 7. Center Red Crosshair for Pin Reporting
            if (showCrosshair) {
                val cx = w / 2f
                val cy = h / 2f
                val arm = 8.5f * density
                val stroke = 2.0f * density
                drawLine(
                    color = BrandEmergency,
                    start = Offset(cx - arm, cy),
                    end = Offset(cx + arm, cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = BrandEmergency,
                    start = Offset(cx, cy - arm),
                    end = Offset(cx, cy + arm),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
            }
        }
    }
}

private fun projectLatLngToScreen(
    lat: Double,
    lng: Double,
    centerLat: Double,
    centerLng: Double,
    zoom: Float,
    tileSizePx: Float,
    widthPx: Float,
    heightPx: Float,
    bearingDegrees: Float = 0f
): Offset {
    val zInt = zoom.roundToInt().coerceIn(3, 18)
    val zoomScale = 2.0.pow((zoom - zInt).toDouble()).toFloat()
    val scaledTilePx = tileSizePx * zoomScale
    val centerTx = OfflineMapTileMath.latLngToTileXFraction(centerLng, zInt)
    val centerTy = OfflineMapTileMath.latLngToTileYFraction(centerLat, zInt)
    val px = OfflineMapTileMath.latLngToTileXFraction(lng, zInt)
    val py = OfflineMapTileMath.latLngToTileYFraction(lat, zInt)
    val dx = ((px - centerTx) * scaledTilePx).toFloat()
    val dy = ((py - centerTy) * scaledTilePx).toFloat()
    if (kotlin.math.abs(bearingDegrees) <= 0.1f) {
        return Offset(x = widthPx / 2f + dx, y = heightPx / 2f + dy)
    }
    val rad = Math.toRadians(bearingDegrees.toDouble())
    val rx = (dx * cos(rad) - dy * sin(rad)).toFloat()
    val ry = (dx * sin(rad) + dy * cos(rad)).toFloat()
    return Offset(x = widthPx / 2f + rx, y = heightPx / 2f + ry)
}

private fun screenToLatLng(
    tapX: Float,
    tapY: Float,
    centerLat: Double,
    centerLng: Double,
    zoom: Float,
    tileSizePx: Float,
    widthPx: Float,
    heightPx: Float,
    bearingDegrees: Float = 0f
): RealGeoPoint {
    val zInt = zoom.roundToInt().coerceIn(3, 18)
    val zoomScale = 2.0.pow((zoom - zInt).toDouble()).toFloat()
    val scaledTilePx = tileSizePx * zoomScale
    val rx = tapX - widthPx / 2f
    val ry = tapY - heightPx / 2f
    val (dx, dy) = if (kotlin.math.abs(bearingDegrees) <= 0.1f) {
        rx to ry
    } else {
        val rad = Math.toRadians(-bearingDegrees.toDouble())
        ((rx * cos(rad) - ry * sin(rad)).toFloat()) to ((rx * sin(rad) + ry * cos(rad)).toFloat())
    }
    val centerTx = OfflineMapTileMath.latLngToTileXFraction(centerLng, zInt)
    val centerTy = OfflineMapTileMath.latLngToTileYFraction(centerLat, zInt)
    val tx = centerTx + (dx / scaledTilePx.toDouble())
    val ty = centerTy + (dy / scaledTilePx.toDouble())
    return RealGeoPoint(
        latitude = OfflineMapTileMath.clampLat(OfflineMapTileMath.tileYToLat(ty, zInt)),
        longitude = OfflineMapTileMath.clampLng(OfflineMapTileMath.tileXToLng(tx, zInt))
    )
}

private fun DrawScope.drawClusterBadge(
    center: Offset,
    density: Float,
    count: Int,
    fillColor: Color,
    textPaint: Paint
) {
    val outerR = 18.5f * density
    val innerR = 15.5f * density
    drawCircle(color = Color.Black.copy(alpha = 0.16f), radius = outerR, center = center.copy(y = center.y + 1.5f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = fillColor, radius = innerR, center = center)
    textPaint.textSize = (if (count >= 100) 11f else 13f) * density
    val label = if (count > 99) "99+" else count.toString()
    val baseline = center.y - (textPaint.descent() + textPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(label, center.x, baseline, textPaint)
}

private fun DrawScope.drawActiveSosMarker(center: Offset, density: Float, textPaint: Paint) {
    val outerR = 16.5f * density
    val innerR = 14f * density
    drawCircle(color = BrandEmergency.copy(alpha = 0.24f), radius = 21f * density, center = center)
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = BrandEmergency, radius = innerR, center = center)
    textPaint.textSize = 10f * density
    val baseline = center.y - (textPaint.descent() + textPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText("SOS", center.x, baseline, textPaint)
}

private fun DrawScope.drawCategorizedIncidentMarker(
    center: Offset,
    density: Float,
    report: CommunityReport,
    textPaint: Paint
) {
    val isSafeHaven = report.category.equals("SAFE_HAVEN", ignoreCase = true)
    val isReviewed = report.status.equals("REVIEWED", ignoreCase = true)
    val isLighting = report.category.equals("POOR_LIGHTING", ignoreCase = true)

    val fillColor = when {
        isSafeHaven -> Color(0xFF10B981) // Green for Safe Haven
        isReviewed -> DeepPurple         // Approved Purple for Reviewed Incident
        else -> Color(0xFFEA580C)        // Orange for Unverified Incident
    }

    val outerR = 15.5f * density
    val innerR = 13f * density
    drawCircle(color = Color.Black.copy(alpha = 0.14f), radius = outerR, center = center.copy(y = center.y + 1.5f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = fillColor, radius = innerR, center = center)

    when {
        isSafeHaven -> {
            // Crisp checkmark / shield safe haven emblem
            val check = Path().apply {
                moveTo(center.x - 5f * density, center.y + 0.2f * density)
                lineTo(center.x - 1.2f * density, center.y + 4.2f * density)
                lineTo(center.x + 5.5f * density, center.y - 3.8f * density)
            }
            drawPath(
                path = check,
                color = Color.White,
                style = Stroke(width = 2.3f * density, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }
        isLighting -> {
            // Crisp lightbulb / lighting glyph
            val bulbR = 4.2f * density
            drawCircle(color = Color.White, radius = bulbR, center = center.copy(y = center.y - 1.5f * density))
            drawLine(
                color = Color.White,
                start = Offset(center.x - 2.2f * density, center.y + 4.0f * density),
                end = Offset(center.x + 2.2f * density, center.y + 4.0f * density),
                strokeWidth = 2.0f * density,
                cap = StrokeCap.Round
            )
            drawLine(
                color = Color.White,
                start = Offset(center.x - 1.5f * density, center.y + 6.0f * density),
                end = Offset(center.x + 1.5f * density, center.y + 6.0f * density),
                strokeWidth = 1.6f * density,
                cap = StrokeCap.Round
            )
        }
        else -> {
            // Clean warning triangle + exclamation mark for Unsafe Area / Harassment / Suspicious
            val r = 6.5f * density
            val triangle = Path().apply {
                moveTo(center.x, center.y - r * 0.95f)
                lineTo(center.x + r * 0.92f, center.y + r * 0.72f)
                lineTo(center.x - r * 0.92f, center.y + r * 0.72f)
                close()
            }
            drawPath(triangle, color = Color(0xFFFACC15))
            drawLine(
                color = Color(0xFF1F2937),
                start = Offset(center.x, center.y - r * 0.35f),
                end = Offset(center.x, center.y + r * 0.22f),
                strokeWidth = 1.8f * density,
                cap = StrokeCap.Round
            )
            drawCircle(
                color = Color(0xFF1F2937),
                radius = 1.1f * density,
                center = Offset(center.x, center.y + r * 0.48f)
            )
        }
    }
}

private fun DrawScope.drawHospitalMarker(center: Offset, density: Float) {
    val outerR = 15.5f * density
    val innerR = 13f * density
    drawCircle(color = Color.Black.copy(alpha = 0.14f), radius = outerR, center = center.copy(y = center.y + 1.5f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = Color(0xFF2F6FED), radius = innerR, center = center)

    // Crisp white medical cross
    val arm = 5.4f * density
    val stroke = 3.2f * density
    drawLine(
        color = Color.White,
        start = Offset(center.x - arm, center.y),
        end = Offset(center.x + arm, center.y),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
    drawLine(
        color = Color.White,
        start = Offset(center.x, center.y - arm),
        end = Offset(center.x, center.y + arm),
        strokeWidth = stroke,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawPoliceShieldMarker(center: Offset, density: Float) {
    val outerR = 15.5f * density
    val innerR = 13f * density
    drawCircle(color = Color.Black.copy(alpha = 0.14f), radius = outerR, center = center.copy(y = center.y + 1.5f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = VividPurple, radius = innerR, center = center)

    val s = 6.0f * density
    val shield = Path().apply {
        moveTo(center.x, center.y - s)
        lineTo(center.x + s * 0.85f, center.y - s * 0.55f)
        lineTo(center.x + s * 0.72f, center.y + s * 0.32f)
        lineTo(center.x, center.y + s)
        lineTo(center.x - s * 0.72f, center.y + s * 0.32f)
        lineTo(center.x - s * 0.85f, center.y - s * 0.55f)
        close()
    }
    drawPath(shield, color = Color.White)
}

private fun DrawScope.drawSimpleLetterMarker(
    center: Offset,
    density: Float,
    fillColor: Color,
    symbol: String,
    textPaint: Paint
) {
    val outerR = 14.5f * density
    val innerR = 12f * density
    drawCircle(color = Color.Black.copy(alpha = 0.14f), radius = outerR, center = center.copy(y = center.y + 1.5f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = fillColor, radius = innerR, center = center)
    textPaint.textSize = 12f * density
    val baseline = center.y - (textPaint.descent() + textPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(symbol, center.x, baseline, textPaint)
}
