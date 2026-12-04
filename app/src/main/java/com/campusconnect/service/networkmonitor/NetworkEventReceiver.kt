package com.campusconnect.service.networkmonitor

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class NetworkEventReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: BackgroundMonitoringScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == BackgroundMonitoringScheduler.ACTION_WIFI_NETWORK_EVENT) {
            scheduler.enqueueExpeditedPortalSync()
        }
    }
}
