package com.example.core

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaRecorder
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Log
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import java.io.File
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.sqrt

import com.safeher.shared.domain.LocationFixState
import kotlinx.coroutines.withTimeoutOrNull

private const val HW_TAG = "SafetyHardware"

data class HardwareStatus(
    val online: Boolean = true,
    val simulatedOffline: Boolean = false,
    val batteryPercent: Int = 85,
    val lowBatteryWarning: Boolean = false,
    val latitude: Double = 0.0,
    val longitude: Double = 0.0,
    val locationLabel: String = "Location unavailable",
    val reverseGeocodedAddress: String = "",
    val gpsSource: String = "UNAVAILABLE",
    val locationFixState: LocationFixState = LocationFixState.UNAVAILABLE,
    val locationAccuracyMeters: Float = -1f,
    val locationAvailable: Boolean = false,
    val permissionGranted: Boolean = false,
    val gpsEnabled: Boolean = true,
    val lastLocationUpdatedAtMs: Long = 0L,
    val recordingAudio: Boolean = false,
    val shakeGuardActive: Boolean = false
)

class SafetyHardwareMonitor(private val context: Context) {

    private val _status = MutableStateFlow(HardwareStatus())
    val status: StateFlow<HardwareStatus> = _status.asStateFlow()

    private val connectivityManager =
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
    private val sensorManager =
        context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
    private val locationManager =
        context.getSystemService(Context.LOCATION_SERVICE) as? android.location.LocationManager

    private var onShakeCallback: (() -> Unit)? = null
    private var onOnlineRestoredCallback: (() -> Unit)? = null
    private var onLiveLocationCallback: ((Double, Double, Float) -> Unit)? = null
    private val networkCallbackRegistered = AtomicBoolean(false)
    private val simulatedOfflineActive = AtomicBoolean(false)
    private val locationUpdatesActive = AtomicBoolean(false)
    private var locationCallback: com.google.android.gms.location.LocationCallback? = null
    private var lastShakeTimeMs = 0L
    private var shakeCount = 0

    private var mediaRecorder: MediaRecorder? = null
    private var currentRawAudioFile: File? = null
    private var recordingStartMs: Long = 0L

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            updateConnectivityFromSystem()
        }

        override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
            if (simulatedOfflineActive.get()) {
                _status.value = _status.value.copy(online = false, simulatedOffline = true)
                return
            }
            val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val wasOffline = !_status.value.online
            _status.value = _status.value.copy(online = validated, simulatedOffline = false)
            if (wasOffline && validated) {
                onOnlineRestoredCallback?.invoke()
            }
        }

        override fun onLost(network: Network) {
            if (simulatedOfflineActive.get()) {
                _status.value = _status.value.copy(online = false, simulatedOffline = true)
                return
            }
            _status.value = _status.value.copy(online = checkCurrentlyOnline(), simulatedOffline = false)
        }
    }

    private fun updateConnectivityFromSystem() {
        if (simulatedOfflineActive.get()) {
            _status.value = _status.value.copy(online = false, simulatedOffline = true)
            return
        }
        val nowOnline = checkCurrentlyOnline()
        val wasOffline = !_status.value.online
        _status.value = _status.value.copy(online = nowOnline, simulatedOffline = false)
        if (wasOffline && nowOnline) {
            onOnlineRestoredCallback?.invoke()
        }
    }

    private val accelListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            val gForce = sqrt((x * x + y * y + z * z).toDouble()) / SensorManager.GRAVITY_EARTH
            if (gForce > 2.65) {
                val now = System.currentTimeMillis()
                if (now - lastShakeTimeMs < 900L) {
                    shakeCount++
                } else {
                    shakeCount = 1
                }
                lastShakeTimeMs = now
                if (shakeCount >= 3) {
                    shakeCount = 0
                    vibrateAlert(300L)
                    onShakeCallback?.invoke()
                }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
    }

    fun hasLocationPermission(): Boolean {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fineGranted || coarseGranted
    }

    fun isLocationServiceEnabled(): Boolean {
        val lm = locationManager ?: return true
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                lm.isLocationEnabled
            } else {
                lm.isProviderEnabled(android.location.LocationManager.GPS_PROVIDER) ||
                    lm.isProviderEnabled(android.location.LocationManager.NETWORK_PROVIDER)
            }
        } catch (_: Exception) {
            true
        }
    }

    fun startMonitoring(
        shakeEnabled: Boolean,
        onShakeDetected: () -> Unit,
        onOnlineRestored: () -> Unit
    ) {
        onShakeCallback = onShakeDetected
        onOnlineRestoredCallback = onOnlineRestored
        refreshBattery()
        val isSimOffline = simulatedOfflineActive.get()
        _status.value = _status.value.copy(
            online = !isSimOffline && checkCurrentlyOnline(),
            simulatedOffline = isSimOffline,
            permissionGranted = hasLocationPermission(),
            gpsEnabled = isLocationServiceEnabled()
        )

        if (networkCallbackRegistered.compareAndSet(false, true)) {
            try {
                connectivityManager?.registerDefaultNetworkCallback(networkCallback)
            } catch (e: Exception) {
                networkCallbackRegistered.set(false)
                Log.w(HW_TAG, "NetworkCallback registration failed", e)
            }
        }

        updateShakeListener(shakeEnabled)
    }

    fun updateShakeListener(enabled: Boolean) {
        val sm = sensorManager
        val accel = sm?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        sm?.unregisterListener(accelListener)
        if (enabled && sm != null && accel != null) {
            sm.registerListener(accelListener, accel, SensorManager.SENSOR_DELAY_UI)
            _status.value = _status.value.copy(shakeGuardActive = true)
        } else {
            _status.value = _status.value.copy(shakeGuardActive = false)
        }
    }

    fun refreshBattery(): Int {
        val intent = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = intent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = intent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val pct = if (level >= 0 && scale > 0) ((level * 100f) / scale).toInt() else 85
        _status.value = _status.value.copy(
            batteryPercent = pct,
            lowBatteryWarning = pct <= 15
        )
        return pct
    }

    fun simulateOfflineToggle(forceOffline: Boolean) {
        simulatedOfflineActive.set(forceOffline)
        val targetOnline = !forceOffline && checkCurrentlyOnline()
        val wasOffline = !_status.value.online
        _status.value = _status.value.copy(
            online = targetOnline,
            simulatedOffline = forceOffline
        )
        if (wasOffline && targetOnline) {
            onOnlineRestoredCallback?.invoke()
        }
    }

    fun updateResolvedAddress(address: String) {
        val clean = address.trim()
        if (clean.isBlank()) return
        if (_status.value.locationAvailable) {
            _status.value = _status.value.copy(
                reverseGeocodedAddress = clean,
                locationLabel = clean
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun startLocationUpdates(onLocationChanged: (Double, Double, Float) -> Unit) {
        onLiveLocationCallback = onLocationChanged
        val permitted = hasLocationPermission()
        val gpsOn = isLocationServiceEnabled()
        _status.value = _status.value.copy(
            permissionGranted = permitted,
            gpsEnabled = gpsOn
        )
        if (!permitted) {
            _status.value = _status.value.copy(
                locationAvailable = false,
                gpsSource = "PERMISSION_DENIED",
                locationFixState = LocationFixState.PERMISSION_DENIED,
                locationLabel = "Location permission required"
            )
            return
        }
        if (!gpsOn) {
            _status.value = _status.value.copy(
                gpsEnabled = false,
                gpsSource = "GPS_DISABLED",
                locationFixState = LocationFixState.GPS_DISABLED,
                locationLabel = if (_status.value.locationAvailable) {
                    _status.value.locationLabel
                } else {
                    "GPS disabled — enable device location"
                }
            )
        }
        if (!locationUpdatesActive.compareAndSet(false, true)) return

        try {
            val fused = LocationServices.getFusedLocationProviderClient(context)
            val request = com.google.android.gms.location.LocationRequest.Builder(
                Priority.PRIORITY_HIGH_ACCURACY,
                8_000L
            )
                .setMinUpdateIntervalMillis(4_000L)
                .setMinUpdateDistanceMeters(8f)
                .build()

            val callback = object : com.google.android.gms.location.LocationCallback() {
                override fun onLocationResult(result: com.google.android.gms.location.LocationResult) {
                    val loc = result.lastLocation ?: return
                    if (!LocationValidator.isValidCoordinate(loc.latitude, loc.longitude)) return
                    if (loc.latitude == 0.0 && loc.longitude == 0.0) return
                    val accuracy = if (loc.hasAccuracy() && loc.accuracy >= 0f) loc.accuracy else -1f
                    val existingAddr = _status.value.reverseGeocodedAddress
                    val coordLabel = "GPS ${String.format(Locale.US, "%.5f", loc.latitude)}, ${String.format(Locale.US, "%.5f", loc.longitude)}"
                    _status.value = _status.value.copy(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        locationLabel = existingAddr.ifBlank { coordLabel },
                        gpsSource = "GPS",
                        locationFixState = LocationFixState.CURRENT,
                        locationAccuracyMeters = accuracy,
                        locationAvailable = true,
                        permissionGranted = true,
                        gpsEnabled = isLocationServiceEnabled(),
                        lastLocationUpdatedAtMs = System.currentTimeMillis()
                    )
                    onLiveLocationCallback?.invoke(loc.latitude, loc.longitude, accuracy)
                }
            }
            locationCallback = callback
            fused.requestLocationUpdates(request, callback, android.os.Looper.getMainLooper())
        } catch (e: Exception) {
            locationUpdatesActive.set(false)
            Log.w(HW_TAG, "Unable to start continuous GPS updates", e)
        }
    }

    fun stopLocationUpdates() {
        if (locationUpdatesActive.compareAndSet(true, false)) {
            val cb = locationCallback
            locationCallback = null
            if (cb != null) {
                try {
                    LocationServices.getFusedLocationProviderClient(context).removeLocationUpdates(cb)
                } catch (_: Exception) {
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun refreshLocation(fallbackLat: Double?, fallbackLng: Double?, fallbackLabel: String?) {
        val permitted = hasLocationPermission()
        val gpsOn = isLocationServiceEnabled()
        _status.value = _status.value.copy(
            permissionGranted = permitted,
            gpsEnabled = gpsOn
        )

        var timedOut = false
        if (permitted) {
            try {
                val fused = LocationServices.getFusedLocationProviderClient(context)
                val currentLoc = withTimeoutOrNull(8_000L) {
                    fused.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, null).await()
                }
                if (currentLoc == null && gpsOn) {
                    timedOut = true
                }
                val lastLoc = currentLoc ?: withTimeoutOrNull(2_000L) {
                    fused.lastLocation.await()
                } ?: fallbackLocationManagerLastKnown()

                if (lastLoc != null &&
                    LocationValidator.isValidCoordinate(lastLoc.latitude, lastLoc.longitude) &&
                    !(lastLoc.latitude == 0.0 && lastLoc.longitude == 0.0)
                ) {
                    val isFreshFix = currentLoc != null
                    val accuracy = if (lastLoc.hasAccuracy() && lastLoc.accuracy >= 0f) lastLoc.accuracy else -1f
                    val coordLabel = "GPS ${String.format(Locale.US, "%.5f", lastLoc.latitude)}, ${String.format(Locale.US, "%.5f", lastLoc.longitude)}"
                    val currentLabel = _status.value.reverseGeocodedAddress.ifBlank { coordLabel }
                    _status.value = _status.value.copy(
                        latitude = lastLoc.latitude,
                        longitude = lastLoc.longitude,
                        locationLabel = currentLabel,
                        gpsSource = if (isFreshFix) "GPS" else "LAST_KNOWN",
                        locationFixState = if (isFreshFix) LocationFixState.CURRENT else LocationFixState.LAST_KNOWN,
                        locationAccuracyMeters = accuracy,
                        locationAvailable = true,
                        permissionGranted = true,
                        gpsEnabled = gpsOn,
                        lastLocationUpdatedAtMs = if (isFreshFix) System.currentTimeMillis() else lastLoc.time.takeIf { it > 0L } ?: System.currentTimeMillis()
                    )
                    return
                }
            } catch (e: Exception) {
                Log.w(HW_TAG, "Fused location lookup failed", e)
            }
        }

        val safeFallbackLat = fallbackLat
        val safeFallbackLng = fallbackLng
        val hasRealFallback = safeFallbackLat != null &&
            safeFallbackLng != null &&
            LocationValidator.isValidCoordinate(safeFallbackLat, safeFallbackLng) &&
            !(safeFallbackLat == 0.0 && safeFallbackLng == 0.0)

        if (permitted && hasRealFallback && safeFallbackLat != null && safeFallbackLng != null) {
            _status.value = _status.value.copy(
                latitude = safeFallbackLat,
                longitude = safeFallbackLng,
                locationLabel = fallbackLabel?.takeIf { it.isNotBlank() } ?: "Last Known GPS",
                gpsSource = if (gpsOn) "LAST_KNOWN" else "GPS_DISABLED",
                locationFixState = if (gpsOn) LocationFixState.LAST_KNOWN else LocationFixState.GPS_DISABLED,
                locationAccuracyMeters = -1f,
                locationAvailable = true
            )
        } else {
            val state = when {
                !permitted -> LocationFixState.PERMISSION_DENIED
                !gpsOn -> LocationFixState.GPS_DISABLED
                timedOut -> LocationFixState.TIMEOUT
                else -> LocationFixState.UNAVAILABLE
            }
            _status.value = _status.value.copy(
                latitude = 0.0,
                longitude = 0.0,
                locationLabel = when (state) {
                    LocationFixState.PERMISSION_DENIED -> "Location permission required"
                    LocationFixState.GPS_DISABLED -> "GPS disabled — enable device location"
                    LocationFixState.TIMEOUT -> "GPS fix timed out — retry outdoors"
                    else -> "Location unavailable — waiting for GPS fix"
                },
                gpsSource = state.name,
                locationFixState = state,
                locationAccuracyMeters = -1f,
                locationAvailable = false
            )
        }
    }

    @SuppressLint("MissingPermission")
    private fun fallbackLocationManagerLastKnown(): android.location.Location? {
        val lm = locationManager ?: return null
        return runCatching {
            listOf(
                android.location.LocationManager.GPS_PROVIDER,
                android.location.LocationManager.NETWORK_PROVIDER
            ).mapNotNull { provider ->
                if (lm.isProviderEnabled(provider)) lm.getLastKnownLocation(provider) else null
            }.maxByOrNull { it.time }
        }.getOrNull()
    }

    fun startAudioRecording(): Boolean {
        val granted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (!granted) return false

        return try {
            stopAudioRecordingAndDiscard()
            val rawFile = File(context.cacheDir, "safeher_rec_${System.currentTimeMillis()}.m4a")
            val recorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            recorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setOutputFile(rawFile.absolutePath)
                prepare()
                start()
            }
            mediaRecorder = recorder
            currentRawAudioFile = rawFile
            recordingStartMs = System.currentTimeMillis()
            _status.value = _status.value.copy(recordingAudio = true)
            true
        } catch (e: Exception) {
            Log.e(HW_TAG, "Audio recorder failed to start", e)
            _status.value = _status.value.copy(recordingAudio = false)
            false
        }
    }

    fun stopAndEncryptAudioRecording(targetFileName: String): Triple<File, String, Long>? {
        val result = stopAndEncryptAudioRecordingWithMode(targetFileName, cloudPassphrase = null) ?: return null
        return Triple(result.first.file, result.first.checksumSha256, result.second)
    }

    fun stopAndEncryptAudioRecordingWithMode(
        targetFileName: String,
        cloudPassphrase: CharArray? = null
    ): Pair<VaultEncryptResult, Long>? {
        val rawFile = currentRawAudioFile ?: return null
        val durationSec = ((System.currentTimeMillis() - recordingStartMs) / 1000L).coerceAtLeast(1L)
        return try {
            mediaRecorder?.apply {
                stop()
                release()
            }
            mediaRecorder = null
            currentRawAudioFile = null
            _status.value = _status.value.copy(recordingAudio = false)
            val encrypted = EvidenceVaultCrypto.encryptExistingFileInPlaceWithMode(
                context, rawFile, targetFileName, cloudPassphrase
            )
            encrypted to durationSec
        } catch (e: Exception) {
            Log.e(HW_TAG, "Failed stopping audio recorder", e)
            stopAudioRecordingAndDiscard()
            null
        }
    }

    private fun stopAudioRecordingAndDiscard() {
        try {
            mediaRecorder?.release()
        } catch (_: Exception) {
        }
        mediaRecorder = null
        currentRawAudioFile?.delete()
        currentRawAudioFile = null
        _status.value = _status.value.copy(recordingAudio = false)
    }

    fun vibrateAlert(durationMs: Long = 220L) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                val v = context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    @Suppress("DEPRECATION")
                    v?.vibrate(durationMs)
                }
            }
        } catch (_: Exception) {
        }
    }

    fun launchEmergencyDial(number: String): Boolean {
        val sanitizedNumber = number.filter { it.isDigit() || it == '+' || it == '*' || it == '#' }.take(24)
        if (sanitizedNumber.isBlank()) return false
        return try {
            val intent = Intent(Intent.ACTION_DIAL, "tel:$sanitizedNumber".toUri()).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(HW_TAG, "Unable to launch emergency dialer", e)
            false
        }
    }

    fun launchEmergencySms(phoneNumbers: List<String>, body: String): Boolean {
        return try {
            val recipients = phoneNumbers.filter { it.isNotBlank() }.joinToString(";")
            val uri = "smsto:$recipients".toUri()
            val intent = Intent(Intent.ACTION_SENDTO, uri).apply {
                putExtra("sms_body", body)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        } catch (e: Exception) {
            Log.w(HW_TAG, "Unable to launch emergency SMS client", e)
            false
        }
    }

    fun stopMonitoring() {
        stopLocationUpdates()
        sensorManager?.unregisterListener(accelListener)
        if (networkCallbackRegistered.compareAndSet(true, false)) {
            try {
                connectivityManager?.unregisterNetworkCallback(networkCallback)
            } catch (_: Exception) {
            }
        }
        stopAudioRecordingAndDiscard()
    }

    private fun checkCurrentlyOnline(): Boolean {
        val cm = connectivityManager ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
