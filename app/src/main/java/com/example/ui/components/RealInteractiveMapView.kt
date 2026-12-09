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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.data.cloud.CommunityReport
import com.example.data.cloud.LiveLocationShare
import com.example.data.cloud.VolunteerProfile
import com.example.features.maps.CrimeHeatPoint
import com.example.features.maps.LiveMapTileRepository
import com.example.features.maps.OfflineMapTileMath
import com.example.features.maps.RealGeoPoint
import com.example.features.maps.RealMapEngine
import com.example.features.maps.RealPlaceItem
import com.example.features.maps.RealRouteResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt

sealed interface MapMarkerSelection {
    data class Place(val item: RealPlaceItem) : MapMarkerSelection
    data class Incident(val report: CommunityReport) : MapMarkerSelection
    data class Volunteer(val profile: VolunteerProfile) : MapMarkerSelection
    data class LiveShare(val share: LiveLocationShare) : MapMarkerSelection
}

/**
 * Full-bleed interactive Web Mercator slippy street map powered by real CARTO Voyager / OpenStreetMap tiles
 * (with automatic offline downloaded tile fallback), native radial Crime & Safety Heatmap overlay,
 * real OSRM road route polylines, and crisp hospital / police / incident markers.
 */
@Composable
fun RealInteractiveMapView(
    centerLat: Double,
    centerLng: Double,
    zoom: Float,
    userLat: Double,
    userLng: Double,
    userLocationAvailable: Boolean,
    showHeatmap: Boolean,
    showCrosshair: Boolean,
    places: List<RealPlaceItem>,
    reports: List<CommunityReport>,
    heatPoints: List<CrimeHeatPoint>,
    volunteers: List<VolunteerProfile>,
    incomingShares: List<LiveLocationShare>,
    activeRoute: RealRouteResult?,
    selectedDestination: RealGeoPoint?,
    onViewportChanged: (newLat: Double, newLng: Double, newZoom: Float) -> Unit,
    onMarkerSelected: (MapMarkerSelection) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val tileRepo = remember(context) { LiveMapTileRepository(context.applicationContext) }
    var tileUpdateTick by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize.Zero) }

    val latestLat by rememberUpdatedState(centerLat)
    val latestLng by rememberUpdatedState(centerLng)
    val latestZoom by rememberUpdatedState(zoom)
    val latestPlaces by rememberUpdatedState(places)
    val latestReports by rememberUpdatedState(reports)
    val latestVolunteers by rememberUpdatedState(volunteers)
    val latestShares by rememberUpdatedState(incomingShares)
    val latestOnViewportChanged by rememberUpdatedState(onViewportChanged)
    val latestOnMarkerSelected by rememberUpdatedState(onMarkerSelected)

    val tileSizePx = 256f * (context.resources.displayMetrics.density.coerceIn(1.5f, 2.5f))
    val intZoom = zoom.roundToInt().coerceIn(3, 18)

    // Load visible tiles asynchronously as viewport pans/zooms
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

        for (ty in minTy.coerceAtLeast(0)..maxTy.coerceAtMost(maxIndex)) {
            for (tx in minTx..maxTx) {
                val wrappedTx = ((tx % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1)
                if (tileRepo.getMemoryCachedTile(intZoom, wrappedTx, ty) == null) {
                    launch(Dispatchers.IO) {
                        val bmp = tileRepo.loadTile(intZoom, wrappedTx, ty)
                        if (bmp != null) {
                            tileUpdateTick++
                        }
                    }
                }
            }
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
            .background(Color(0xFFE6F0FA))
            .onSizeChanged { canvasSize = it }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoomChange, _ ->
                    val currentZ = latestZoom
                    val newZoom = if (zoomChange != 1f && zoomChange > 0.1f) {
                        (currentZ + (ln(zoomChange.toDouble()) / ln(2.0)).toFloat()).coerceIn(3f, 18f)
                    } else {
                        currentZ
                    }
                    val scale = 2.0.pow((newZoom - floor(newZoom.toDouble())).toDouble()) * tileSizePx
                    val zFloor = floor(newZoom.toDouble()).toInt().coerceIn(3, 18)
                    val cx = OfflineMapTileMath.latLngToTileXFraction(latestLng, zFloor) - (pan.x / scale)
                    val cy = OfflineMapTileMath.latLngToTileYFraction(latestLat, zFloor) - (pan.y / scale)
                    val newLng = OfflineMapTileMath.clampLng(OfflineMapTileMath.tileXToLng(cx, zFloor))
                    val newLat = OfflineMapTileMath.clampLat(OfflineMapTileMath.tileYToLat(cy, zFloor))
                    latestOnViewportChanged(newLat, newLng, newZoom)
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        latestOnViewportChanged(latestLat, latestLng, (latestZoom + 1.2f).coerceAtMost(18f))
                    },
                    onTap = { tapOffset ->
                        if (canvasSize.width <= 0 || canvasSize.height <= 0) return@detectTapGestures
                        val hitRadiusPx = 36f * density
                        val z = latestZoom

                        fun project(lat: Double, lng: Double): Offset =
                            projectLatLngToScreen(
                                lat = lat,
                                lng = lng,
                                centerLat = latestLat,
                                centerLng = latestLng,
                                zoom = z,
                                tileSizePx = tileSizePx,
                                widthPx = canvasSize.width.toFloat(),
                                heightPx = canvasSize.height.toFloat()
                            )

                        // 1. Check incident reports first (highest urgency)
                        latestReports.firstOrNull { r ->
                            r.hasRealCoordinates && RealMapEngine.isUsableRealCoordinate(r.latitude, r.longitude) &&
                                hypot((project(r.latitude, r.longitude).x - tapOffset.x).toDouble(), (project(r.latitude, r.longitude).y - tapOffset.y).toDouble()) <= hitRadiusPx
                        }?.let {
                            latestOnMarkerSelected(MapMarkerSelection.Incident(it))
                            return@detectTapGestures
                        }

                        // 2. Check nearby safe places (hospitals, police, pharmacies, etc.)
                        latestPlaces.firstOrNull { p ->
                            val pos = project(p.latitude, p.longitude)
                            hypot((pos.x - tapOffset.x).toDouble(), (pos.y - tapOffset.y).toDouble()) <= hitRadiusPx
                        }?.let {
                            latestOnMarkerSelected(MapMarkerSelection.Place(it))
                            return@detectTapGestures
                        }

                        // 3. Check incoming live shares
                        latestShares.firstOrNull { s ->
                            RealMapEngine.isUsableRealCoordinate(s.latitude, s.longitude) &&
                                hypot((project(s.latitude, s.longitude).x - tapOffset.x).toDouble(), (project(s.latitude, s.longitude).y - tapOffset.y).toDouble()) <= hitRadiusPx
                        }?.let {
                            latestOnMarkerSelected(MapMarkerSelection.LiveShare(it))
                            return@detectTapGestures
                        }

                        // 4. Check opted-in volunteers
                        latestVolunteers.firstOrNull { v ->
                            v.locationSharingEnabled && RealMapEngine.isUsableRealCoordinate(v.latitude, v.longitude) &&
                                hypot((project(v.latitude, v.longitude).x - tapOffset.x).toDouble(), (project(v.latitude, v.longitude).y - tapOffset.y).toDouble()) <= hitRadiusPx
                        }?.let {
                            latestOnMarkerSelected(MapMarkerSelection.Volunteer(it))
                            return@detectTapGestures
                        }
                    }
                )
            }
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            // Read tick so Compose redraws smoothly as tiles arrive from cache/network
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

            // 1. Draw real street map raster tiles (CARTO Voyager / OSM / Offline)
            for (ty in minTy.coerceAtLeast(0)..maxTy.coerceAtMost(maxIndex)) {
                for (tx in minTx..maxTx) {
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
                        // Subtle light map tile grid while loading / offline without downloaded pack
                        drawRect(
                            color = Color(0xFFEDF3F8),
                            topLeft = Offset(left.toFloat(), top.toFloat()),
                            size = androidx.compose.ui.geometry.Size(tileSide.toFloat(), tileSide.toFloat())
                        )
                        drawLine(
                            color = Color(0xFFD8E4EF),
                            start = Offset(left.toFloat(), top.toFloat()),
                            end = Offset(left.toFloat() + tileSide, top.toFloat()),
                            strokeWidth = 1f
                        )
                        drawLine(
                            color = Color(0xFFD8E4EF),
                            start = Offset(left.toFloat(), top.toFloat()),
                            end = Offset(left.toFloat(), top.toFloat() + tileSide),
                            strokeWidth = 1f
                        )
                    }
                }
            }

            fun toScreen(lat: Double, lng: Double): Offset =
                projectLatLngToScreen(lat, lng, centerLat, centerLng, zoom, tileSizePx, w, h)

            // 2. Crime & Safety Density Heatmap Overlay (computed strictly from real Firestore reports + active SOS)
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
                            Color(0xFFDC2626).copy(alpha = 0.54f),
                            Color(0xFFF97316).copy(alpha = 0.36f),
                            Color(0xFFFACC15).copy(alpha = 0.18f),
                            Color.Transparent
                        )
                        pt.weight >= 0.45f -> listOf(
                            Color(0xFFEA580C).copy(alpha = 0.46f),
                            Color(0xFFF59E0B).copy(alpha = 0.24f),
                            Color.Transparent
                        )
                        else -> listOf(
                            Color(0xFFF59E0B).copy(alpha = 0.36f),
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

            // 3. Active Real OSRM Route Polyline
            if (activeRoute != null && activeRoute.polyline.size >= 2) {
                val routePath = Path()
                activeRoute.polyline.forEachIndexed { idx, geo ->
                    val p = toScreen(geo.latitude, geo.longitude)
                    if (idx == 0) routePath.moveTo(p.x, p.y) else routePath.lineTo(p.x, p.y)
                }
                val routeColor = if (activeRoute.heatmapWarnings == 0) Color(0xFF7C3AED) else Color(0xFFEA580C)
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
            }

            // 4. Selected Destination Pin
            if (selectedDestination != null && RealMapEngine.isUsableRealCoordinate(selectedDestination.latitude, selectedDestination.longitude)) {
                val destPos = toScreen(selectedDestination.latitude, selectedDestination.longitude)
                drawCircle(color = Color(0xFF7C3AED).copy(alpha = 0.22f), radius = 20f * density, center = destPos)
                drawCircle(color = Color.White, radius = 11f * density, center = destPos)
                drawCircle(color = Color(0xFF7C3AED), radius = 8f * density, center = destPos)
            }

            // 5. Real Nearby Emergency Places (Blue H Hospitals, Purple Shield Police, etc.)
            places.forEach { place ->
                val pos = toScreen(place.latitude, place.longitude)
                if (pos.x < -60f || pos.x > w + 60f || pos.y < -60f || pos.y > h + 60f) return@forEach
                when (place.type) {
                    "HOSPITAL" -> drawHospitalMarker(pos, density, markerLabelPaint)
                    "POLICE" -> drawPoliceShieldMarker(pos, density)
                    "PHARMACY" -> drawSimpleLetterMarker(pos, density, Color(0xFF059669), "+", markerLabelPaint)
                    "FIRE_STATION" -> drawSimpleLetterMarker(pos, density, Color(0xFFEA580C), "F", markerLabelPaint)
                    else -> drawSimpleLetterMarker(pos, density, Color(0xFF4F46E5), "T", markerLabelPaint)
                }
            }

            // 6. Real Geo-Tagged Community Incident Markers (Red Warning Triangle matching reference screenshot)
            reports.forEach { report ->
                if (!report.hasRealCoordinates || !RealMapEngine.isUsableRealCoordinate(report.latitude, report.longitude)) {
                    return@forEach
                }
                val pos = toScreen(report.latitude, report.longitude)
                if (pos.x < -60f || pos.x > w + 60f || pos.y < -60f || pos.y > h + 60f) return@forEach
                if (report.category.equals("SAFE_HAVEN", ignoreCase = true)) {
                    drawSimpleLetterMarker(pos, density, Color(0xFF10B981), "S", markerLabelPaint)
                } else {
                    drawIncidentWarningMarker(pos, density)
                }
            }

            // 7. Opted-in Volunteers (only when explicitly sharing real coordinates)
            volunteers.forEach { v ->
                if (!v.locationSharingEnabled || !RealMapEngine.isUsableRealCoordinate(v.latitude, v.longitude)) {
                    return@forEach
                }
                val pos = toScreen(v.latitude, v.longitude)
                if (pos.x < -60f || pos.x > w + 60f || pos.y < -60f || pos.y > h + 60f) return@forEach
                drawSimpleLetterMarker(pos, density, Color(0xFF9333EA), "V", markerLabelPaint)
            }

            // 8. Incoming Live Location Shares from Authorized Contacts
            incomingShares.forEach { share ->
                if (!RealMapEngine.isUsableRealCoordinate(share.latitude, share.longitude)) return@forEach
                val pos = toScreen(share.latitude, share.longitude)
                if (pos.x < -60f || pos.x > w + 60f || pos.y < -60f || pos.y > h + 60f) return@forEach
                val initial = share.ownerName.firstOrNull()?.uppercaseChar()?.toString() ?: "L"
                drawCircle(color = Color(0xFF0EA5E9).copy(alpha = 0.22f), radius = 22f * density, center = pos)
                drawSimpleLetterMarker(pos, density, Color(0xFF0284C7), initial, markerLabelPaint)
            }

            // 9. User Real GPS Blue Dot
            if (userLocationAvailable && RealMapEngine.isUsableRealCoordinate(userLat, userLng)) {
                val uPos = toScreen(userLat, userLng)
                drawCircle(color = Color(0xFF2563EB).copy(alpha = 0.20f), radius = 22f * density, center = uPos)
                drawCircle(color = Color.White, radius = 10f * density, center = uPos)
                drawCircle(color = Color(0xFF2563EB), radius = 7f * density, center = uPos)
            }

            // 10. Center Red Crosshair (matches reference screenshot for accurate pin inspection/reporting)
            if (showCrosshair) {
                val cx = w / 2f
                val cy = h / 2f
                val arm = 9f * density
                val stroke = 2.2f * density
                drawLine(
                    color = Color(0xFFE11D48),
                    start = Offset(cx - arm, cy),
                    end = Offset(cx + arm, cy),
                    strokeWidth = stroke,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = Color(0xFFE11D48),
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
    heightPx: Float
): Offset {
    val zInt = zoom.roundToInt().coerceIn(3, 18)
    val zoomScale = 2.0.pow((zoom - zInt).toDouble()).toFloat()
    val scaledTilePx = tileSizePx * zoomScale
    val centerTx = OfflineMapTileMath.latLngToTileXFraction(centerLng, zInt)
    val centerTy = OfflineMapTileMath.latLngToTileYFraction(centerLat, zInt)
    val px = OfflineMapTileMath.latLngToTileXFraction(lng, zInt)
    val py = OfflineMapTileMath.latLngToTileYFraction(lat, zInt)
    return Offset(
        x = (widthPx / 2f + (px - centerTx) * scaledTilePx).toFloat(),
        y = (heightPx / 2f + (py - centerTy) * scaledTilePx).toFloat()
    )
}

private fun DrawScope.drawHospitalMarker(center: Offset, density: Float, textPaint: Paint) {
    val outerR = 16f * density
    val innerR = 13.5f * density
    drawCircle(color = Color.Black.copy(alpha = 0.16f), radius = outerR, center = center.copy(y = center.y + 2f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = Color(0xFF2F6FED), radius = innerR, center = center)
    textPaint.textSize = 13f * density
    val baseline = center.y - (textPaint.descent() + textPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText("H", center.x, baseline, textPaint)
}

private fun DrawScope.drawPoliceShieldMarker(center: Offset, density: Float) {
    val outerR = 16f * density
    val innerR = 13.5f * density
    drawCircle(color = Color.Black.copy(alpha = 0.16f), radius = outerR, center = center.copy(y = center.y + 2f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = Color(0xFF7C3AED), radius = innerR, center = center)

    // Shield emblem inside purple marker (white left half, crimson right half like reference screenshot)
    val s = 6.2f * density
    val shieldLeft = Path().apply {
        moveTo(center.x, center.y - s)
        lineTo(center.x - s * 0.85f, center.y - s * 0.55f)
        lineTo(center.x - s * 0.72f, center.y + s * 0.32f)
        lineTo(center.x, center.y + s)
        close()
    }
    val shieldRight = Path().apply {
        moveTo(center.x, center.y - s)
        lineTo(center.x + s * 0.85f, center.y - s * 0.55f)
        lineTo(center.x + s * 0.72f, center.y + s * 0.32f)
        lineTo(center.x, center.y + s)
        close()
    }
    drawPath(shieldLeft, color = Color.White)
    drawPath(shieldRight, color = Color(0xFFEF4444))
}

private fun DrawScope.drawIncidentWarningMarker(center: Offset, density: Float) {
    val outerR = 17f * density
    val innerR = 14.5f * density
    drawCircle(color = Color.Black.copy(alpha = 0.18f), radius = outerR, center = center.copy(y = center.y + 2f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = Color(0xFFEF4444), radius = innerR, center = center)

    // Yellow warning triangle + dark exclamation mark
    val r = 7.5f * density
    val triangle = Path().apply {
        moveTo(center.x, center.y - r * 0.95f)
        lineTo(center.x + r * 0.95f, center.y + r * 0.72f)
        lineTo(center.x - r * 0.95f, center.y + r * 0.72f)
        close()
    }
    drawPath(triangle, color = Color(0xFFFACC15))
    drawLine(
        color = Color(0xFF1F2937),
        start = Offset(center.x, center.y - r * 0.35f),
        end = Offset(center.x, center.y + r * 0.22f),
        strokeWidth = 2.0f * density,
        cap = StrokeCap.Round
    )
    drawCircle(
        color = Color(0xFF1F2937),
        radius = 1.2f * density,
        center = Offset(center.x, center.y + r * 0.48f)
    )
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
    drawCircle(color = Color.Black.copy(alpha = 0.14f), radius = outerR, center = center.copy(y = center.y + 2f * density))
    drawCircle(color = Color.White, radius = outerR, center = center)
    drawCircle(color = fillColor, radius = innerR, center = center)
    textPaint.textSize = 12f * density
    val baseline = center.y - (textPaint.descent() + textPaint.ascent()) / 2f
    drawContext.canvas.nativeCanvas.drawText(symbol, center.x, baseline, textPaint)
}
