package com.example.features.maps

import android.content.Context
import android.os.StatFs
import android.util.Log
import com.example.core.DependencyCircuitBreaker
import com.example.core.TransportCompression
import com.example.data.local.OfflineMapRegionEntity
import com.example.data.local.SafeHerDao
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val OFFLINE_MAP_TAG = "SafeHerOfflineMaps"

data class StorageStats(
    val availableBytes: Long = 0L,
    val offlineMapsUsedBytes: Long = 0L
)

data class ActiveDownloadProgress(
    val regionId: String,
    val regionName: String,
    val downloadedTiles: Int,
    val totalTiles: Int,
    val bytesDownloaded: Long,
    val isPaused: Boolean = false
) {
    val fraction: Float
        get() = if (totalTiles <= 0) 0f else (downloadedTiles.toFloat() / totalTiles.toFloat()).coerceIn(0f, 1f)
}

/**
 * Manages real HTTPS raster map tile downloads (CARTO Voyager / OpenStreetMap tiles),
 * pause/resume/cancel lifecycle, local PNG tile cache on app-private storage,
 * live Nominatim location search with offline fallback, and StatFs storage inspection.
 */
class OfflineMapManager(
    private val context: Context,
    private val dao: SafeHerDao
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val nominatimBreaker = DependencyCircuitBreaker(
        dependencyName = "OfflineMapNominatimSearch",
        failureThreshold = 3,
        slowCallDurationMs = 4_500L,
        callTimeoutMs = 12_000L,
        openCooldownMs = 30_000L,
        maxConcurrentCalls = 2
    )

    private val mapsRootDir: File
        get() = File(context.filesDir, "offline_maps").apply { if (!exists()) mkdirs() }

    private val _storageStats = MutableStateFlow(StorageStats())
    val storageStats: StateFlow<StorageStats> = _storageStats.asStateFlow()

    private val _activeDownload = MutableStateFlow<ActiveDownloadProgress?>(null)
    val activeDownload: StateFlow<ActiveDownloadProgress?> = _activeDownload.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private var downloadJob: Job? = null
    private val pauseRequested = AtomicBoolean(false)
    private val cancelRequested = AtomicBoolean(false)

    val regionsFlow: Flow<List<OfflineMapRegionEntity>> = dao.observeOfflineMapRegions()

    init {
        scope.launch {
            runCatching { dao.markStaleDownloadsPaused() }
        }
        refreshStorageStats()
    }

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    fun refreshStorageStats() {
        scope.launch {
            val available = runCatching {
                val stat = StatFs(context.filesDir.absolutePath)
                stat.availableBytes
            }.getOrDefault(0L)
            val used = computeDirectorySize(mapsRootDir)
            _storageStats.value = StorageStats(
                availableBytes = available,
                offlineMapsUsedBytes = used
            )
        }
    }

    /**
     * Resolves a locally cached PNG tile file if it exists and is non-empty.
     * Enforces path confinement inside [mapsRootDir].
     */
    fun resolveLocalTileFile(regionId: String, z: Int, x: Int, y: Int): File? {
        val safeId = sanitizeRegionId(regionId)
        val regionDir = File(mapsRootDir, safeId)
        val tileFile = File(regionDir, "$z/$x/$y.png")
        val canonicalRoot = runCatching { mapsRootDir.canonicalPath }.getOrNull() ?: return null
        val canonicalTile = runCatching { tileFile.canonicalPath }.getOrNull() ?: return null
        if (!canonicalTile.startsWith(canonicalRoot + File.separator)) return null
        return if (tileFile.exists() && tileFile.length() > 8L) tileFile else null
    }

    /**
     * Searches OpenStreetMap Nominatim when online, merging with [OfflineMapCatalog].
     * Falls back cleanly to offline catalog when offline or if the network fails.
     */
    suspend fun searchLocations(
        query: String,
        isOnline: Boolean,
        radiusKm: Double = 6.0
    ): List<OfflineMapCandidate> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        val offlineMatches = OfflineMapCatalog.searchOffline(trimmed)
        if (!isOnline || trimmed.length < 2) {
            return@withContext offlineMatches
        }

        val remoteResults = nominatimBreaker.execute(
            operation = {
                val encoded = URLEncoder.encode(trimmed, "UTF-8")
                val url = TransportCompression.requireHttpsUrl(
                    "https://nominatim.openstreetmap.org/search?format=json&limit=6&addressdetails=1&q=$encoded"
                )
                val request = Request.Builder()
                    .url(url)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "application/json")
                    .header(TransportCompression.HEADER_ACCEPT_ENCODING, TransportCompression.ACCEPTED_ENCODINGS)
                    .build()
                httpClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IllegalStateException("Nominatim HTTP ${response.code}")
                    }
                    val rawBytes = response.body?.bytes() ?: ByteArray(0)
                    val body = TransportCompression.decodeResponseBody(
                        payload = rawBytes,
                        contentEncoding = response.header(TransportCompression.HEADER_CONTENT_ENCODING)
                    )
                    parseNominatimResults(body, radiusKm)
                }
            },
            fallback = { err ->
                Log.w(OFFLINE_MAP_TAG, "Nominatim search fallback to offline catalog: ${err::class.java.simpleName}")
                emptyList()
            }
        )

        val combined = LinkedHashMap<String, OfflineMapCandidate>()
        remoteResults.forEach { combined[it.regionId] = it }
        offlineMatches.forEach { combined.putIfAbsent(it.regionId, it) }
        combined.values.toList()
    }

    /**
     * Starts or resumes a real HTTPS tile download for [candidate].
     * Already-downloaded PNG tiles on disk are preserved and skipped on resume.
     */
    fun startOrResumeDownload(candidate: OfflineMapCandidate, isOnline: Boolean) {
        if (!isOnline) {
            _statusBanner.value = "Internet connection is required to download offline map tiles."
            return
        }
        val plan = OfflineMapTileMath.planTileDownload(
            bounds = candidate.bounds,
            requestedMinZoom = candidate.minZoom,
            requestedMaxZoom = candidate.maxZoom
        )
        if (plan.tiles.isEmpty()) {
            _statusBanner.value = "Selected area could not be tiled. Try a slightly wider radius."
            return
        }

        val currentAvailable = _storageStats.value.availableBytes
        if (currentAvailable in 1L until (plan.estimatedBytes + 15_000_000L)) {
            _statusBanner.value =
                "Not enough device storage (${OfflineMapTileMath.formatBytes(currentAvailable)} free; need ~${OfflineMapTileMath.formatBytes(plan.estimatedBytes)})."
            return
        }

        downloadJob?.cancel()
        pauseRequested.set(false)
        cancelRequested.set(false)

        val safeRegionId = sanitizeRegionId(candidate.regionId)
        downloadJob = scope.launch {
            val regionDir = File(mapsRootDir, safeRegionId).apply { mkdirs() }
            val existingEntity = dao.getOfflineMapRegion(safeRegionId)
            val hasAnyActive = dao.getActiveOfflineMapRegion() != null

            var completedTiles = 0
            var totalBytes = 0L
            for (tile in plan.tiles) {
                val existing = File(regionDir, "${tile.z}/${tile.x}/${tile.y}.png")
                if (existing.exists() && existing.length() > 8L) {
                    completedTiles++
                    totalBytes += existing.length()
                }
            }

            val initialEntity = OfflineMapRegionEntity(
                regionId = safeRegionId,
                name = candidate.name.take(96),
                stateOrDistrict = candidate.stateOrDistrict.take(96),
                minLat = candidate.bounds.minLat,
                maxLat = candidate.bounds.maxLat,
                minLng = candidate.bounds.minLng,
                maxLng = candidate.bounds.maxLng,
                minZoom = plan.effectiveMinZoom,
                maxZoom = plan.effectiveMaxZoom,
                totalTiles = plan.tiles.size,
                downloadedTiles = completedTiles,
                sizeBytes = totalBytes,
                estimatedSizeBytes = plan.estimatedBytes,
                status = STATUS_DOWNLOADING,
                isActive = existingEntity?.isActive ?: !hasAnyActive,
                updatedAtMs = System.currentTimeMillis()
            )
            dao.upsertOfflineMapRegion(initialEntity)
            _activeDownload.value = ActiveDownloadProgress(
                regionId = safeRegionId,
                regionName = candidate.name,
                downloadedTiles = completedTiles,
                totalTiles = plan.tiles.size,
                bytesDownloaded = totalBytes,
                isPaused = false
            )

            var failedTiles = 0
            try {
                for ((index, tile) in plan.tiles.withIndex()) {
                    if (!isActive || cancelRequested.get()) {
                        dao.updateOfflineMapProgress(
                            regionId = safeRegionId,
                            downloaded = completedTiles,
                            sizeBytes = totalBytes,
                            status = STATUS_CANCELLED
                        )
                        _activeDownload.value = null
                        _statusBanner.value = "Download cancelled for ${candidate.name}."
                        refreshStorageStats()
                        return@launch
                    }

                    if (pauseRequested.get()) {
                        dao.updateOfflineMapProgress(
                            regionId = safeRegionId,
                            downloaded = completedTiles,
                            sizeBytes = totalBytes,
                            status = STATUS_PAUSED
                        )
                        _activeDownload.value = ActiveDownloadProgress(
                            regionId = safeRegionId,
                            regionName = candidate.name,
                            downloadedTiles = completedTiles,
                            totalTiles = plan.tiles.size,
                            bytesDownloaded = totalBytes,
                            isPaused = true
                        )
                        _statusBanner.value = "Paused ${candidate.name} ($completedTiles/${plan.tiles.size} tiles saved)."
                        refreshStorageStats()
                        return@launch
                    }

                    val targetFile = File(regionDir, "${tile.z}/${tile.x}/${tile.y}.png")
                    if (targetFile.exists() && targetFile.length() > 8L) {
                        continue
                    }

                    val downloadedBytes = fetchTileToFile(tile, targetFile)
                    if (downloadedBytes > 0L) {
                        completedTiles++
                        totalBytes += downloadedBytes
                    } else {
                        failedTiles++
                    }

                    if (index % 4 == 0 || index == plan.tiles.lastIndex) {
                        _activeDownload.value = ActiveDownloadProgress(
                            regionId = safeRegionId,
                            regionName = candidate.name,
                            downloadedTiles = completedTiles,
                            totalTiles = plan.tiles.size,
                            bytesDownloaded = totalBytes,
                            isPaused = false
                        )
                        dao.updateOfflineMapProgress(
                            regionId = safeRegionId,
                            downloaded = completedTiles,
                            sizeBytes = totalBytes,
                            status = STATUS_DOWNLOADING
                        )
                    }

                    // Gentle pacing to respect public tile server usage guidelines
                    delay(28L)
                }

                val finalStatus = if (completedTiles > 0 && failedTiles < plan.tiles.size) {
                    STATUS_READY
                } else {
                    STATUS_FAILED
                }
                dao.updateOfflineMapProgress(
                    regionId = safeRegionId,
                    downloaded = completedTiles,
                    sizeBytes = totalBytes,
                    status = finalStatus
                )
                if (finalStatus == STATUS_READY) {
                    dao.setActiveOfflineMapRegion(safeRegionId)
                    _statusBanner.value =
                        "Offline map ready: ${candidate.name} ($completedTiles tiles, ${OfflineMapTileMath.formatBytes(totalBytes)})."
                } else {
                    _statusBanner.value =
                        "Could not download tiles for ${candidate.name}. Check your internet connection and retry."
                }
            } catch (e: CancellationException) {
                if (cancelRequested.get()) {
                    withContext(NonCancellable) {
                        dao.updateOfflineMapProgress(
                            regionId = safeRegionId,
                            downloaded = completedTiles,
                            sizeBytes = totalBytes,
                            status = STATUS_CANCELLED
                        )
                        _statusBanner.value = "Download cancelled for ${candidate.name}."
                    }
                }
                throw e
            } catch (e: Exception) {
                Log.w(OFFLINE_MAP_TAG, "Offline map download error: ${e::class.java.simpleName}")
                dao.updateOfflineMapProgress(
                    regionId = safeRegionId,
                    downloaded = completedTiles,
                    sizeBytes = totalBytes,
                    status = STATUS_FAILED
                )
                _statusBanner.value = "Download interrupted. You can resume from $completedTiles saved tiles."
            } finally {
                if (!pauseRequested.get()) {
                    _activeDownload.value = null
                }
                refreshStorageStats()
            }
        }
    }

    fun resumeSavedRegion(region: OfflineMapRegionEntity, isOnline: Boolean) {
        val candidate = OfflineMapCandidate(
            regionId = region.regionId,
            name = region.name,
            stateOrDistrict = region.stateOrDistrict,
            bounds = MapBounds(region.minLat, region.maxLat, region.minLng, region.maxLng),
            minZoom = region.minZoom,
            maxZoom = region.maxZoom
        )
        startOrResumeDownload(candidate, isOnline)
    }

    fun pauseDownload() {
        pauseRequested.set(true)
    }

    fun cancelDownload() {
        cancelRequested.set(true)
        pauseRequested.set(false)
        downloadJob?.cancel()
        _activeDownload.value = null
    }

    fun setActiveRegion(regionId: String) {
        scope.launch {
            dao.setActiveOfflineMapRegion(sanitizeRegionId(regionId))
            _statusBanner.value = "Switched active offline map."
        }
    }

    fun deleteRegion(regionId: String) {
        val safeId = sanitizeRegionId(regionId)
        if (_activeDownload.value?.regionId == safeId) {
            cancelDownload()
        }
        scope.launch {
            val dir = File(mapsRootDir, safeId)
            runCatching { dir.deleteRecursively() }
            dao.deleteOfflineMapRegion(safeId)
            if (dao.getActiveOfflineMapRegion() == null) {
                val fallbackReady = dao.getLatestReadyOfflineMapRegion()
                if (fallbackReady != null) {
                    dao.setActiveOfflineMapRegion(fallbackReady.regionId)
                }
            }
            refreshStorageStats()
            _statusBanner.value = "Deleted offline map and freed device storage."
        }
    }

    fun clearTemporaryCache() {
        scope.launch {
            runCatching {
                context.cacheDir?.listFiles()?.forEach { child ->
                    child.deleteRecursively()
                }
            }
            refreshStorageStats()
            _statusBanner.value = "Cleared temporary app cache."
        }
    }

    private fun fetchTileToFile(tile: TileCoordinate, targetFile: File): Long {
        val cartoKey = runCatching { com.example.BuildConfig.CARTO_API_KEY }.getOrDefault("")
        val urls = MapTileUrlBuilder.buildTileUrls(tile.z, tile.x, tile.y, cartoKey)
        for (rawUrl in urls) {
            val result = runCatching {
                val safeUrl = TransportCompression.requireHttpsUrl(rawUrl)
                val req = Request.Builder()
                    .url(safeUrl)
                    .header("User-Agent", USER_AGENT)
                    .header("Accept", "image/png,image/*;q=0.8")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use 0L
                    val bytes = resp.body?.bytes() ?: return@use 0L
                    if (!isValidPngHeader(bytes)) return@use 0L
                    targetFile.parentFile?.mkdirs()
                    val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
                    tempFile.writeBytes(bytes)
                    if (!tempFile.renameTo(targetFile)) {
                        targetFile.writeBytes(bytes)
                        tempFile.delete()
                    }
                    bytes.size.toLong()
                }
            }.getOrDefault(0L)
            if (result > 0L) return result
        }
        return 0L
    }

    private fun parseNominatimResults(jsonBody: String, radiusKm: Double): List<OfflineMapCandidate> {
        val arr = JSONArray(jsonBody)
        val out = mutableListOf<OfflineMapCandidate>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val displayName = obj.optString("display_name").trim()
            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
            val parts = displayName.split(",").map { it.trim() }.filter { it.isNotEmpty() }
            val title = parts.firstOrNull()?.take(60) ?: "Selected Location"
            val subtitle = parts.drop(1).take(2).joinToString(" · ").ifBlank { "OpenStreetMap Search" }.take(80)
            val bounds = OfflineMapTileMath.boundsAroundPoint(lat, lon, radiusKm)
            out.add(
                OfflineMapCandidate(
                    regionId = OfflineMapTileMath.slugRegionId(title, lat, lon),
                    name = title,
                    stateOrDistrict = subtitle,
                    bounds = bounds,
                    minZoom = 11,
                    maxZoom = 14,
                    sourceLabel = "OpenStreetMap"
                )
            )
        }
        return out
    }

    private fun isValidPngHeader(bytes: ByteArray): Boolean {
        if (bytes.size < 16) return false
        return bytes[0] == 0x89.toByte() &&
            bytes[1] == 0x50.toByte() &&
            bytes[2] == 0x4E.toByte() &&
            bytes[3] == 0x47.toByte()
    }

    private fun computeDirectorySize(dir: File): Long {
        if (!dir.exists()) return 0L
        var sum = 0L
        dir.walkTopDown().forEach { file ->
            if (file.isFile) sum += file.length()
        }
        return sum
    }

    private fun sanitizeRegionId(raw: String): String {
        return raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' }
            .ifBlank { "default_region" }
            .take(64)
    }

    companion object {
        const val USER_AGENT = "SafeHerAndroid/1.0 (WomenSafetyApp; +https://safeher.app)"
        const val STATUS_READY = "READY"
        const val STATUS_DOWNLOADING = "DOWNLOADING"
        const val STATUS_PAUSED = "PAUSED"
        const val STATUS_FAILED = "FAILED"
        const val STATUS_CANCELLED = "CANCELLED"
    }
}
