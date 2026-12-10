package com.example.core

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R

/**
 * Native Android local notification dispatcher for SafeHer emergency SOS alerts,
 * Safe Journey check-in warnings, offline mesh relays, and low-battery alerts.
 *
 * Works 100% offline using Android's NotificationManager / NotificationChannel APIs
 * without requiring remote FCM push credentials.
 */
class SafeHerNotificationHelper(private val context: Context) {

    companion object {
        const val CHANNEL_SOS_CRITICAL = "safeher_sos_critical"
        const val CHANNEL_SAFETY_UPDATES = "safeher_safety_updates"
    }

    init {
        ensureChannels()
    }

    fun ensureChannels() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            ?: return

        val sosChannel = NotificationChannel(
            CHANNEL_SOS_CRITICAL,
            "SafeHer Emergency SOS",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Critical emergency SOS activations and urgent safety escalations."
            enableVibration(true)
        }

        val updatesChannel = NotificationChannel(
            CHANNEL_SAFETY_UPDATES,
            "SafeHer Safety & Journey Alerts",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Safe Journey check-in reminders, low-battery alerts, and offline mesh status."
        }

        manager.createNotificationChannel(sosChannel)
        manager.createNotificationChannel(updatesChannel)
    }

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    /**
     * Posts a native Android notification when permission and user preference allow.
     * Returns true if posted, false if suppressed or permission is unavailable.
     */
    fun postSafetyAlert(
        category: String,
        title: String,
        message: String,
        severity: String,
        silent: Boolean = false
    ): Boolean {
        if (!hasNotificationPermission()) return false
        ensureChannels()

        val isCritical = severity.equals("CRITICAL", ignoreCase = true) ||
            category.equals("SOS", ignoreCase = true)
        val channelId = if (isCritical) CHANNEL_SOS_CRITICAL else CHANNEL_SAFETY_UPDATES

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            category.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_safeher_logo_shield)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setSilent(silent)
            .setPriority(
                if (isCritical) NotificationCompat.PRIORITY_HIGH
                else NotificationCompat.PRIORITY_DEFAULT
            )
            .setCategory(
                if (isCritical) NotificationCompat.CATEGORY_ALARM
                else NotificationCompat.CATEGORY_STATUS
            )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }

        return try {
            val notificationId = (System.currentTimeMillis() % Int.MAX_VALUE).toInt()
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
            true
        } catch (_: SecurityException) {
            false
        } catch (_: Exception) {
            false
        }
    }
}
