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

private const val HW_TAG = "SafetyHardware"

data class HardwareStatus(
    val online: Boolean = true,
    val batteryPercent: Int = 85,
    val lowBatteryWarning: Boolean = false,
    val latitude: Double = 23.2156,
    val longitude: Double = 72.6369,
    val locationLabel: String = "Sector 7, Gandhinagar, Gujarat",
    val gpsSource: String = "LAST_KNOWN",
    val locationAccuracyMeters: Float = -1f,
    val locationAvailable: Boolean = false,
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

    private var onShakeCallback: (() -> Unit)? = null
    private var onOnlineRestoredCallback: (() -> Unit)? = null
    private val networkCallbackRegistered = AtomicBoolean(false)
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
            val validated = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val wasOffline = !_status.value.online
            _status.value = _status.value.copy(online = validated)
            if (wasOffline && validated) {
                onOnlineRestoredCallback?.invoke()
            }
        }

        override fun onLost(network: Network) {
            _status.value = _status.value.copy(online = checkCurrentlyOnline())
        }
    }

    private fun updateConnectivityFromSystem() {
        val nowOnline = checkCurrentlyOnline()
        val wasOffline = !_status.value.online
        _status.value = _status.value.copy(online = nowOnline)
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

    fun startMonitoring(
        shakeEnabled: Boolean,
        onShakeDetected: () -> Unit,
        onOnlineRestored: () -> Unit
    ) {
        onShakeCallback = onShakeDetected
        onOnlineRestoredCallback = onOnlineRestored
        refreshBattery()
        _status.value = _status.value.copy(online = checkCurrentlyOnline())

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
        val targetOnline = !forceOffline && checkCurrentlyOnline()
        val wasOffline = !_status.value.online
        _status.value = _status.value.copy(online = targetOnline)
        if (wasOffline && targetOnline) {
            onOnlineRestoredCallback?.invoke()
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun refreshLocation(fallbackLat: Double?, fallbackLng: Double?, fallbackLabel: String?) {
        val fineGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarseGranted = ContextCompat.checkSelfPermission(
            context, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (fineGranted || coarseGranted) {
            try {
                val fused = LocationServices.getFusedLocationProviderClient(context)
                val loc = fused.lastLocation.await()
                    ?: fused.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, null).await()
                if (loc != null && LocationValidator.isValidCoordinate(loc.latitude, loc.longitude)) {
                    val accuracy = if (loc.hasAccuracy() && loc.accuracy >= 0f) loc.accuracy else -1f
                    val formatted = "GPS ${String.format(Locale.US, "%.4f", loc.latitude)}, ${String.format(Locale.US, "%.4f", loc.longitude)}"
                    _status.value = _status.value.copy(
                        latitude = loc.latitude,
                        longitude = loc.longitude,
                        locationLabel = formatted,
                        gpsSource = "GPS",
                        locationAccuracyMeters = accuracy,
                        locationAvailable = true
                    )
                    return
                }
            } catch (e: Exception) {
                Log.w(HW_TAG, "Fused location lookup failed; using last known cache", e)
            }
        }

        if (fallbackLat != null && fallbackLng != null && LocationValidator.isValidCoordinate(fallbackLat, fallbackLng)) {
            _status.value = _status.value.copy(
                latitude = fallbackLat,
                longitude = fallbackLng,
                locationLabel = fallbackLabel ?: "Last Known GPS",
                gpsSource = if (fineGranted || coarseGranted) "LAST_KNOWN" else "UNAVAILABLE",
                locationAccuracyMeters = -1f,
                locationAvailable = fineGranted || coarseGranted
            )
        } else {
            _status.value = _status.value.copy(
                gpsSource = "UNAVAILABLE",
                locationAccuracyMeters = -1f,
                locationAvailable = false
            )
        }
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
            val (encFile, checksum) = EvidenceVaultCrypto.encryptExistingFileInPlace(
                context, rawFile, targetFileName
            )
            Triple(encFile, checksum, durationSec)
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
