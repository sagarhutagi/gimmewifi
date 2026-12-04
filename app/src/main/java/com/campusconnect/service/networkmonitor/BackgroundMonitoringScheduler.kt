package com.campusconnect.service.networkmonitor

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.core.content.ContextCompat
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.campusconnect.service.workers.CaptivePortalSyncWorker
import com.campusconnect.service.workers.LogRetentionWorker
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class BackgroundMonitoringScheduler @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val connectivityManager: ConnectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    fun registerPassiveNetworkTrigger() {
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, networkPendingIntent())
        }
    }

    fun scheduleLogRetention() {
        val request = PeriodicWorkRequestBuilder<LogRetentionWorker>(1, TimeUnit.DAYS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            LOG_RETENTION_WORK,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueExpeditedPortalSync() {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()
        val request = OneTimeWorkRequestBuilder<CaptivePortalSyncWorker>()
            .setConstraints(constraints)
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            PORTAL_SYNC_WORK,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    fun startForegroundMonitor() {
        val intent = Intent(context, WifiMonitorService::class.java)
        ContextCompat.startForegroundService(context, intent)
    }

    fun stopForegroundMonitor() {
        context.stopService(Intent(context, WifiMonitorService::class.java))
    }

    private fun networkPendingIntent(): PendingIntent {
        val intent = Intent(context, NetworkEventReceiver::class.java).apply {
            action = ACTION_WIFI_NETWORK_EVENT
        }
        return PendingIntent.getBroadcast(
            context,
            REQ_NETWORK_EVENT,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
        )
    }

    companion object {
        const val ACTION_WIFI_NETWORK_EVENT = "com.campusconnect.action.WIFI_NETWORK_EVENT"
        private const val REQ_NETWORK_EVENT = 2001
        private const val PORTAL_SYNC_WORK = "campus_portal_sync"
        private const val LOG_RETENTION_WORK = "campus_log_retention"
    }
}
