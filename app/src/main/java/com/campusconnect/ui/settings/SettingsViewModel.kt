package com.campusconnect.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AppSettings
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.models.ThemeMode
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.domain.usecases.ExportDiagnosticsUseCase
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.ConnectivityVerifier
import com.campusconnect.service.networkmonitor.BackgroundMonitoringScheduler
import com.campusconnect.utils.TimeProvider
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val settings: AppSettings = AppSettings(),
    val activeProfile: CollegeProfile? = null,
    val accounts: List<AuthenticationAccount> = emptyList(),
    val statusBanner: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val profileRepository: CollegeProfileRepository,
    private val accountRepository: AuthenticationAccountRepository,
    private val activityLogRepository: ActivityLogRepository,
    private val backgroundScheduler: BackgroundMonitoringScheduler,
    private val captivePortalDetector: CaptivePortalDetector,
    private val connectivityVerifier: ConnectivityVerifier,
    private val exportDiagnosticsUseCase: ExportDiagnosticsUseCase,
    private val timeProvider: TimeProvider
) : ViewModel() {

    private val statusBanner = MutableStateFlow<String?>(null)

    private val accountsFlow = profileRepository.observeActiveProfile()
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else accountRepository.observeAccountsForProfile(profile.id)
        }

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.settings,
        profileRepository.observeActiveProfile(),
        accountsFlow,
        statusBanner
    ) { settings, profile, accounts, banner ->
        SettingsUiState(
            settings = settings,
            activeProfile = profile,
            accounts = accounts,
            statusBanner = banner
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState()
    )

    fun setAutoLogin(enabled: Boolean) = updateSettings { it.copy(autoLoginEnabled = enabled) }

    fun setAccountSelectionMode(mode: AccountSelectionMode) =
        updateSettings { it.copy(accountSelectionMode = mode) }

    fun setDefaultAccount(accountId: Long) {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            profileRepository.setDefaultAccount(profile.id, accountId)
        }
    }

    fun setRetryLimit(limit: Int) = updateSettings { it.copy(retryLimit = limit.coerceIn(1, 10)) }

    fun setRetryCooldown(seconds: Int) =
        updateSettings { it.copy(retryCooldownSeconds = seconds.coerceIn(5, 3600)) }

    fun setNotifySuccess(enabled: Boolean) = updateSettings { it.copy(notifyOnSuccess = enabled) }

    fun setNotifyFailure(enabled: Boolean) = updateSettings { it.copy(notifyOnFailure = enabled) }

    fun setNotifyDetection(enabled: Boolean) = updateSettings { it.copy(notifyOnDetection = enabled) }

    fun setNotifyManual(enabled: Boolean) = updateSettings { it.copy(notifyOnManualRequired = enabled) }

    fun setRetentionDays(days: Int) =
        updateSettings { it.copy(activityRetentionDays = days.coerceIn(1, 365)) }

    fun setProbeUrl(url: String) =
        updateSettings { it.copy(connectivityProbeUrl = url.trim().ifEmpty { AppSettings.DEFAULT_CONNECTIVITY_PROBE_URL }) }

    fun setThemeMode(mode: ThemeMode) = updateSettings { it.copy(themeMode = mode) }

    fun togglePauseAutomation(pause: Boolean) {
        val until = if (pause) Long.MAX_VALUE else 0L
        updateSettings { it.copy(pauseAutomationUntilMs = until) }
    }

    fun pauseForMinutes(minutes: Int) {
        val until = timeProvider.nowMs() + minutes * 60_000L
        updateSettings { it.copy(pauseAutomationUntilMs = until) }
    }

    fun setPersistentMonitoring(enabled: Boolean) {
        updateSettings { it.copy(persistentMonitoringEnabled = enabled) }
        if (enabled) {
            backgroundScheduler.startForegroundMonitor()
        } else {
            backgroundScheduler.stopForegroundMonitor()
        }
    }

    fun setBiometricLock(enabled: Boolean) =
        updateSettings { it.copy(biometricLockEnabled = enabled) }

    fun setMuteAllNotifications(enabled: Boolean) =
        updateSettings { it.copy(muteAllNotifications = enabled) }

    fun testConnectivityProbe() {
        viewModelScope.launch {
            val obs = captivePortalDetector.observation.value as? NetworkObservation.WifiConnected
            val probeUrl = uiState.value.settings.connectivityProbeUrl
            val res = connectivityVerifier.verify(obs?.network, probeUrl)
            statusBanner.value = when (res) {
                is ConnectivityCheckResult.Online -> "Probe OK: Internet reachable (HTTP 204)"
                is ConnectivityCheckResult.CaptivePortalDetected ->
                    "Captive portal intercepted probe${res.redirectLocation?.let { " ($it)" } ?: ""}"
                is ConnectivityCheckResult.OfflineOrDnsFailure -> "Probe failed: ${res.reason}"
            }
        }
    }

    fun clearAllCredentials() {
        viewModelScope.launch {
            accountRepository.clearAllAccountsAndCredentials()
            statusBanner.value = "All saved accounts and Keystore encryption keys cleared."
        }
    }

    fun clearActivityHistory() {
        viewModelScope.launch {
            activityLogRepository.clearAll()
            statusBanner.value = "Activity history cleared."
        }
    }

    suspend fun buildDiagnosticsReport(): String = exportDiagnosticsUseCase.buildSanitizedReport()

    fun dismissBanner() {
        statusBanner.value = null
    }

    private fun updateSettings(transform: (AppSettings) -> AppSettings) {
        viewModelScope.launch {
            settingsRepository.update(transform)
        }
    }
}
