package com.example.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.cloud.SafeHerCloudRepository
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Real Firebase Cloud Messaging (FCM) service for SafeHer Android:
 * - Persists refreshed device tokens to `users/{uid}/fcm_tokens/{deviceId}` when authenticated.
 * - Renders high-priority SOS alerts, community assistance alerts, and live location share alerts.
 * - Routes notification taps into [MainActivity] with typed navigation extras.
 */
class SafeHerFirebaseMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    companion object {
        private const val TAG = "SafeHerFcmService"
        const val CHANNEL_SOS_CRITICAL = "safeher_fcm_sos_critical"
        const val CHANNEL_ASSISTANCE = "safeher_fcm_assistance"
        const val CHANNEL_LOCATION_SHARE = "safeher_fcm_location_share"

        const val EXTRA_NAV_TARGET = "safeher_nav_target"
        const val EXTRA_INCIDENT_ID = "safeher_incident_id"
        const val EXTRA_REQUEST_ID = "safeher_request_id"
        const val EXTRA_NOTIFICATION_ID = "safeher_notification_id"

        fun stableDeviceId(context: Context): String {
            val raw = runCatching {
                Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
            }.getOrNull().orEmpty()
            val cleaned = raw.filter { it.isLetterOrDigit() || it == '_' || it == '-' }.take(48)
            return if (cleaned.isNotBlank()) "android_$cleaned" else "android_primary"
        }

        fun ensureChannels(context: Context) {
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
            val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val sosChannel = NotificationChannel(
                CHANNEL_SOS_CRITICAL,
                "Emergency SOS Alerts",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Critical SOS alerts from protected contacts"
                enableVibration(true)
            }
            val assistanceChannel = NotificationChannel(
                CHANNEL_ASSISTANCE,
                "Community Assistance Requests",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Requests and responses between members and community volunteers"
                enableVibration(true)
            }
            val locationChannel = NotificationChannel(
                CHANNEL_LOCATION_SHARE,
                "Live Location Sharing",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Live location share invitations and updates"
            }
            nm.createNotificationChannel(sosChannel)
            nm.createNotificationChannel(assistanceChannel)
            nm.createNotificationChannel(locationChannel)
        }
    }

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (token.isBlank()) return
        val uid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull() ?: return
        val deviceId = stableDeviceId(applicationContext)
        serviceScope.launch {
            runCatching {
                val repo = SafeHerCloudRepository(applicationContext)
                repo.registerFcmToken(
                    token = token,
                    deviceId = deviceId,
                    platform = "ANDROID"
                )
            }.onFailure { err ->
                Log.w(TAG, "Failed syncing refreshed FCM token (${err::class.java.simpleName})")
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        ensureChannels(applicationContext)

        val data = message.data
        val category = data["category"]?.uppercase() ?: "SAFETY"
        val title = message.notification?.title?.takeIf { it.isNotBlank() }
            ?: data["title"]?.takeIf { it.isNotBlank() }
            ?: "SafeHer Safety Alert"
        val body = message.notification?.body?.takeIf { it.isNotBlank() }
            ?: data["body"]?.takeIf { it.isNotBlank() }
            ?: "Open SafeHer to review this update."

        val navTarget = when (category) {
            "SOS", "SOS_RESOLUTION", "BLE_RELAY" -> "SOS"
            "LOCATION_SHARE" -> "LIVE_TRACKING"
            "ASSISTANCE_REQUEST", "COMMUNITY" -> "ALERTS"
            else -> data["navTarget"] ?: "ALERTS"
        }

        val channelId = when (category) {
            "SOS", "BLE_RELAY" -> CHANNEL_SOS_CRITICAL
            "ASSISTANCE_REQUEST" -> CHANNEL_ASSISTANCE
            "LOCATION_SHARE" -> CHANNEL_LOCATION_SHARE
            else -> CHANNEL_ASSISTANCE
        }

        val tapIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_NAV_TARGET, navTarget)
            data["incidentId"]?.takeIf { it.length <= 128 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }
                ?.let { putExtra(EXTRA_INCIDENT_ID, it) }
            data["requestId"]?.takeIf { it.length <= 128 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }
                ?.let { putExtra(EXTRA_REQUEST_ID, it) }
            data["notificationId"]?.takeIf { it.length <= 128 && it.all { c -> c.isLetterOrDigit() || c == '_' || c == '-' } }
                ?.let { putExtra(EXTRA_NOTIFICATION_ID, it) }
        }
        val requestCode = (System.currentTimeMillis() and 0xFFFFFF).toInt()
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            requestCode,
            tapIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val canPost = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

        if (!canPost) {
            Log.w(TAG, "POST_NOTIFICATIONS not granted; skipping system tray notification for $category")
            return
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_safeher_logo_shield)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setPriority(
                if (channelId == CHANNEL_SOS_CRITICAL) {
                    NotificationCompat.PRIORITY_MAX
                } else {
                    NotificationCompat.PRIORITY_HIGH
                }
            )
            .setCategory(
                if (channelId == CHANNEL_SOS_CRITICAL) {
                    NotificationCompat.CATEGORY_ALARM
                } else {
                    NotificationCompat.CATEGORY_MESSAGE
                }
            )
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(requestCode, notification)
        }.onFailure { err ->
            Log.w(TAG, "Failed posting FCM notification (${err::class.java.simpleName})")
        }
    }
}
