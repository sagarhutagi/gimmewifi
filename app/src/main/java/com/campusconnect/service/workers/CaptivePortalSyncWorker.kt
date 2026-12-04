package com.campusconnect.service.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.campusconnect.domain.models.ConnectionPhase
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.ConnectivityVerifier
import com.campusconnect.utils.TimeProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.delay

@HiltWorker
class CaptivePortalSyncWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val captivePortalDetector: CaptivePortalDetector,
    private val connectivityVerifier: ConnectivityVerifier,
    private val authenticationManager: AuthenticationManager,
    private val profileRepository: CollegeProfileRepository,
    private val settingsRepository: SettingsRepository,
    private val timeProvider: TimeProvider
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        authenticationManager.ensureStarted()
        captivePortalDetector.refreshCurrentState()

        val observation = captivePortalDetector.observation.value
        if (observation !is NetworkObservation.WifiConnected) {
            return Result.success()
        }

        val profile = profileRepository.getActiveProfile() ?: return Result.success()
        val settings = settingsRepository.getSnapshot()
        if (!profile.isEnabled || !settings.autoLoginEnabled || !profile.autoLoginEnabled ||
            settings.isAutomationPaused(timeProvider.nowMs())
        ) {
            return Result.success()
        }

        val check = connectivityVerifier.verify(observation.network, settings.connectivityProbeUrl)
        if (check is ConnectivityCheckResult.CaptivePortalDetected || !observation.isValidated) {
            authenticationManager.authenticateNow(explicitAccountId = null, isManualTrigger = false)
            // Wait briefly for in-process WebView authentication to complete before worker exits
            repeat(25) {
                delay(1_000L)
                val phase = authenticationManager.state.value.phase
                if (phase == ConnectionPhase.CONNECTED || phase == ConnectionPhase.AUTHENTICATION_FAILED) {
                    return Result.success()
                }
            }
        }
        return Result.success()
    }
}
