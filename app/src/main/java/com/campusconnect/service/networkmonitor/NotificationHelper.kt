package com.campusconnect.service.networkmonitor

import android.Manifest
import android.app.Notification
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
import com.campusconnect.MainActivity
import com.campusconnect.R
import com.campusconnect.domain.models.AppSettings
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class NotificationHelper @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val manager: NotificationManager by lazy {
        context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    }

    @Volatile
    private var lastEventKey: String? = null

    fun resetDeduplication() {
        lastEventKey = null
    }

    fun ensureChannels() {
        val monitorChannel = NotificationChannel(
            CHANNEL_MONITOR,
            "Background Wi-Fi Monitor",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Persistent notification while CampusConnect monitors campus Wi-Fi"
            setShowBadge(false)
        }

        val eventsChannel = NotificationChannel(
            CHANNEL_EVENTS,
            "Connection & Login Status",
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = "Campus Wi-Fi detection, authentication progress, and login success"
        }

        val alertsChannel = NotificationChannel(
            CHANNEL_ALERTS,
            "Authentication Alerts",
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = "Authentication failures and manual portal sign-in prompts"
        }

        manager.createNotificationChannels(listOf(monitorChannel, eventsChannel, alertsChannel))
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

    fun buildMonitorForegroundNotification(statusText: String): Notification {
        ensureChannels()
        return NotificationCompat.Builder(context, CHANNEL_MONITOR)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("CampusConnect Active")
            .setContentText(statusText)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(mainActivityIntent())
            .build()
    }

    fun notifyNetworkDetected(ssid: String, settings: AppSettings) {
        if (settings.muteAllNotifications || !settings.notifyOnDetection) return
        postEventNotification(
            id = ID_STATUS,
            channel = CHANNEL_EVENTS,
            eventKey = "detected:$ssid",
            title = "Campus Wi-Fi Detected",
            body = "Connected to $ssid. Checking internet connectivity..."
        )
    }

    fun notifyAuthenticating(ssid: String, accountName: String, settings: AppSettings) {
        if (settings.muteAllNotifications || !settings.notifyOnInProgress) return
        postEventNotification(
            id = ID_STATUS,
            channel = CHANNEL_EVENTS,
            eventKey = "auth:$ssid:$accountName",
            title = "Signing in to $ssid",
            body = "Authenticating with $accountName..."
        )
    }

    fun notifySuccess(ssid: String, accountName: String, settings: AppSettings) {
        if (settings.muteAllNotifications || !settings.notifyOnSuccess) return
        postEventNotification(
            id = ID_STATUS,
            channel = CHANNEL_EVENTS,
            eventKey = "success:$ssid",
            title = "Connected to $ssid",
            body = "Authenticated as $accountName. Internet access verified."
        )
    }

    fun notifyFailure(ssid: String, reason: String, settings: AppSettings) {
        if (settings.muteAllNotifications || !settings.notifyOnFailure) return
        postEventNotification(
            id = ID_ALERT,
            channel = CHANNEL_ALERTS,
            eventKey = "failure:$ssid:$reason",
            title = "Wi-Fi Login Failed ($ssid)",
            body = reason
        )
    }

    fun notifyInternetLost(ssid: String, settings: AppSettings) {
        if (settings.muteAllNotifications || !settings.notifyOnFailure) return
        postEventNotification(
            id = ID_STATUS,
            channel = CHANNEL_EVENTS,
            eventKey = "lost:$ssid",
            title = "Internet Access Lost",
            body = "Session on $ssid requires re-authentication."
        )
    }

    fun notifyManualInterventionRequired(ssid: String, reason: String, settings: AppSettings) {
        if (settings.muteAllNotifications || !settings.notifyOnManualRequired) return
        postEventNotification(
            id = ID_ALERT,
            channel = CHANNEL_ALERTS,
            eventKey = "manual:$ssid:$reason",
            title = "Manual Sign-In Required ($ssid)",
            body = reason
        )
    }

    private fun postEventNotification(
        id: Int,
        channel: String,
        eventKey: String,
        title: String,
        body: String
    ) {
        if (!hasNotificationPermission()) return
        if (lastEventKey == eventKey) return
        lastEventKey = eventKey

        ensureChannels()
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(mainActivityIntent())
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return
        }
        try {
            NotificationManagerCompat.from(context).notify(id, notification)
        } catch (_: SecurityException) {
            // Permission revoked concurrently
        }
    }

    private fun mainActivityIntent(): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    companion object {
        const val CHANNEL_MONITOR = "campus_monitor"
        const val CHANNEL_EVENTS = "campus_events"
        const val CHANNEL_ALERTS = "campus_alerts"
        const val ID_FOREGROUND = 1001
        private const val ID_STATUS = 1002
        private const val ID_ALERT = 1003
    }
}
