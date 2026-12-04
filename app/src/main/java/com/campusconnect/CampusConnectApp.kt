package com.campusconnect

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.campusconnect.di.ApplicationScope
import com.campusconnect.di.IoDispatcher
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.monitoring.SessionMonitor
import com.campusconnect.service.networkmonitor.BackgroundMonitoringScheduler
import com.campusconnect.service.networkmonitor.NotificationHelper
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class CampusConnectApp : Application(), Configuration.Provider {

    @Inject lateinit var workerFactory: HiltWorkerFactory
    @Inject lateinit var notificationHelper: NotificationHelper
    @Inject lateinit var authenticationManager: AuthenticationManager
    @Inject lateinit var sessionMonitor: SessionMonitor
    @Inject lateinit var backgroundScheduler: BackgroundMonitoringScheduler
    @Inject @ApplicationScope lateinit var appScope: CoroutineScope
    @Inject @IoDispatcher lateinit var ioDispatcher: CoroutineDispatcher

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        authenticationManager.ensureStarted()
        appScope.launch(ioDispatcher) {
            notificationHelper.ensureChannels()
            sessionMonitor.start()
            backgroundScheduler.stopForegroundMonitor()
            backgroundScheduler.registerPassiveNetworkTrigger()
            backgroundScheduler.scheduleLogRetention()
        }
    }
}
