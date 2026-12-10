package com.example.features.sos.duress

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

private const val BG_TAG = "SafeHerBgService"

/**
 * Play-policy compliant Android Foreground Service that keeps active Normal or Discreet Duress
 * emergency operations (location refresh & BLE relay advertising) alive when the user navigates
 * away from the app or locks the screen.
 *
 * Security & API 34+ invariants:
 * - In Discreet Duress mode, uses a low-priority, neutral non-alarming notification so a coercer
 *   glancing at the status bar sees nothing suspicious.
 * - Never claims emergency services (112/police) were contacted automatically.
 * - Dynamically checks granted runtime permissions before requesting Android 14+ (API 34+)
 *   `location` / `connectedDevice` foreground service types so it never crashes with SecurityException.
 */
class EmergencyBackgroundService : Service() {

    companion object {
        const val ACTION_START = "com.example.action.START_EMERGENCY_SERVICE"
        const val ACTION_START_LIVE_SHARE = "com.example.action.START_LIVE_SHARE_SERVICE"
        const val ACTION_STOP = "com.example.action.STOP_EMERGENCY_SERVICE"
        const val EXTRA_DISCREET_MODE = "extra_discreet_mode"
        const val EXTRA_INCIDENT_ID = "extra_incident_id"
        const val EXTRA_RECIPIENT_COUNT = "extra_recipient_count"

        private const val CHANNEL_ACTIVE_SOS = "safeher_fgs_sos"
        private const val CHANNEL_DISCREET_STANDBY = "safeher_fgs_standby"
        private const val NOTIFICATION_ID = 9402

        fun start(context: Context, incidentId: String, discreetMode: Boolean) {
            val intent = Intent(context, EmergencyBackgroundService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_INCIDENT_ID, incidentId)
                putExtra(EXTRA_DISCREET_MODE, discreetMode)
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                // Gracefully degrade on Android 12+ background start restrictions without crashing
                Log.w(BG_TAG, "Unable to promote emergency foreground service: ${e.message}")
            }
        }

        fun startForLiveLocationShare(context: Context, recipientCount: Int) {
            val intent = Intent(context, EmergencyBackgroundService::class.java).apply {
                action = ACTION_START_LIVE_SHARE
                putExtra(EXTRA_RECIPIENT_COUNT, recipientCount.coerceAtLeast(1))
            }
            try {
                ContextCompat.startForegroundService(context, intent)
            } catch (e: Exception) {
                Log.w(BG_TAG, "Unable to promote live location share foreground service: ${e.message}")
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, EmergencyBackgroundService::class.java).apply {
                    action = ACTION_STOP
                }
                context.stopService(intent)
            } catch (e: Exception) {
                Log.w(BG_TAG, "Unable to stop emergency foreground service: ${e.message}")
            }
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForegroundCompat()
            stopSelf()
            return START_NOT_STICKY
        }

        val isLiveShareOnly = intent?.action == ACTION_START_LIVE_SHARE
        val discreetMode = intent?.getBooleanExtra(EXTRA_DISCREET_MODE, false) ?: false
        val incidentId = intent?.getStringExtra(EXTRA_INCIDENT_ID).orEmpty()
        val recipientCount = intent?.getIntExtra(EXTRA_RECIPIENT_COUNT, 1) ?: 1

        ensureChannels()
        val notification = buildNotification(
            discreetMode = discreetMode,
            incidentId = incidentId,
            liveShareOnly = isLiveShareOnly,
            recipientCount = recipientCount
        )

        val promoted = startForegroundSafely(notification)
        if (!promoted) {
            // If neither location nor BLE runtime permission is granted on API 34+, avoid FGS crash
            stopSelf()
            return START_NOT_STICKY
        }
        return START_STICKY
    }

    override fun onDestroy() {
        stopForegroundCompat()
        super.onDestroy()
    }

    private fun startForegroundSafely(notification: Notification): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                val fgsTypes = computePermittedServiceTypes()
                if (fgsTypes == 0) {
                    Log.w(BG_TAG, "No permitted foreground service type available; skipping FGS promotion.")
                    return false
                }
                startForeground(NOTIFICATION_ID, notification, fgsTypes)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fgsTypes = computePermittedServiceTypes()
                if (fgsTypes != 0) {
                    startForeground(NOTIFICATION_ID, notification, fgsTypes)
                } else {
                    startForeground(NOTIFICATION_ID, notification)
                }
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (se: SecurityException) {
            Log.w(BG_TAG, "Foreground service blocked by missing runtime permission", se)
            false
        } catch (e: Exception) {
            Log.w(BG_TAG, "Foreground service promotion failed", e)
            false
        }
    }

    private fun computePermittedServiceTypes(): Int {
        var types = 0
        val hasLocation = ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            this, Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasLocation && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION
        }

        val hasBle = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_ADVERTISE
            ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                this, Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        if (hasBle && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            types = types or ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        }
        return types
    }

    private fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return

        val sosChannel = NotificationChannel(
            CHANNEL_ACTIVE_SOS,
            "SafeHer Active Emergency",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Keeps active SOS location & BLE relay running while app is in background."
        }

        val discreetChannel = NotificationChannel(
            CHANNEL_DISCREET_STANDBY,
            "SafeHer Protection Service",
            NotificationManager.IMPORTANCE_MIN
        ).apply {
            description = "Quiet background safety readiness service."
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }

        manager.createNotificationChannel(sosChannel)
        manager.createNotificationChannel(discreetChannel)
    }

    private fun buildNotification(
        discreetMode: Boolean,
        incidentId: String,
        liveShareOnly: Boolean = false,
        recipientCount: Int = 1
    ): Notification {
        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            this,
            NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = if (discreetMode) CHANNEL_DISCREET_STANDBY else CHANNEL_ACTIVE_SOS
        val title = when {
            discreetMode -> "SafeHer Standby Protection"
            liveShareOnly -> "SafeHer Live Location Sharing Active"
            else -> "SafeHer Emergency SOS Active"
        }
        val body = when {
            discreetMode -> "Safety monitoring is running quietly in the background."
            liveShareOnly -> "Sharing live GPS updates with $recipientCount authorized contact(s). Open SafeHer to stop sharing."
            else -> {
                val tag = if (incidentId.isNotBlank()) " ($incidentId)" else ""
                "Background location & BLE relay active$tag. Open SafeHer to verify PIN or manually dial emergency services."
            }
        }

        return NotificationCompat.Builder(this, channelId)
            .setSmallIcon(R.drawable.ic_safeher_logo_shield)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(contentIntent)
            .setOngoing(true)
            .setSilent(discreetMode)
            .setPriority(
                if (discreetMode) NotificationCompat.PRIORITY_MIN
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .build()
    }

    private fun stopForegroundCompat() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        } catch (_: Exception) {
        }
    }
}
