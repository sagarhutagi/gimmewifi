package com.campusconnect.network.monitoring

import com.campusconnect.di.ApplicationScope
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.models.ActivityEventType
import com.campusconnect.domain.models.ActivityResult
import com.campusconnect.domain.models.ConnectionPhase
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.ConnectivityVerifier
import com.campusconnect.service.networkmonitor.NotificationHelper
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SessionMonitor @Inject constructor(
    @ApplicationScope private val appScope: CoroutineScope,
    private val authenticationManager: AuthenticationManager,
    private val captivePortalDetector: CaptivePortalDetector,
    private val connectivityVerifier: ConnectivityVerifier,
    private val settingsRepository: SettingsRepository,
    private val activityLogRepository: ActivityLogRepository,
    private val notificationHelper: NotificationHelper,
    private val timeProvider: TimeProvider
) {
    private var monitorJob: Job? = null

    fun start(intervalMs: Long = 60_000L) {
        if (monitorJob?.isActive == true) return
        monitorJob = appScope.launch {
            while (isActive) {
                delay(intervalMs)
                val current = authenticationManager.state.value
                val obs = captivePortalDetector.observation.value
                if (current.phase == ConnectionPhase.CONNECTED && obs is NetworkObservation.WifiConnected) {
                    val settings = settingsRepository.getSnapshot()
                    val result = connectivityVerifier.verify(obs.network, settings.connectivityProbeUrl)
                    if (result is ConnectivityCheckResult.CaptivePortalDetected) {
                        val ssid = current.ssid ?: "campus Wi-Fi"
                        notificationHelper.notifyInternetLost(ssid, settings)
                        activityLogRepository.log(
                            ActivityEvent(
                                profileId = current.profileId,
                                eventType = ActivityEventType.SESSION_EXPIRED,
                                ssid = current.ssid,
                                bssid = current.bssid,
                                result = ActivityResult.WARNING,
                                title = "Session Expired",
                                description = "Captive portal reappeared on $ssid",
                                timestamp = timeProvider.nowMs()
                            )
                        )
                        authenticationManager.refreshNetworkState()
                    }
                }
            }
        }
    }

    fun stop() {
        monitorJob?.cancel()
        monitorJob = null
    }
}
