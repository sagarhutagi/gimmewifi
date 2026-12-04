package com.campusconnect.service.networkmonitor

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.monitoring.SessionMonitor
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class WifiMonitorService : LifecycleService() {

    @Inject lateinit var authenticationManager: AuthenticationManager
    @Inject lateinit var sessionMonitor: SessionMonitor
    @Inject lateinit var notificationHelper: NotificationHelper

    override fun onCreate() {
        super.onCreate()
        val notification = notificationHelper.buildMonitorForegroundNotification("Monitoring Wi-Fi captive portals...")
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(
                NotificationHelper.ID_FOREGROUND,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            )
        } else {
            startForeground(NotificationHelper.ID_FOREGROUND, notification)
        }

        authenticationManager.ensureStarted()
        sessionMonitor.start()

        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        lifecycleScope.launch {
            authenticationManager.state.collectLatest { authState ->
                nm.notify(
                    NotificationHelper.ID_FOREGROUND,
                    notificationHelper.buildMonitorForegroundNotification(authState.statusMessage)
                )
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        return START_STICKY
    }

    override fun onDestroy() {
        sessionMonitor.stop()
        super.onDestroy()
    }
}
