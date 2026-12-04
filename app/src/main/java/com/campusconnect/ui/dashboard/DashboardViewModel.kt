package com.campusconnect.ui.dashboard

import android.net.Network
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.data.repositories.PesuSeedInitializer
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.models.AppSettings
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.AuthenticationState
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.captiveportal.CaptivePortalDetector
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

data class DashboardUiState(
    val authState: AuthenticationState = AuthenticationState(),
    val activeProfile: CollegeProfile? = null,
    val accounts: List<AuthenticationAccount> = emptyList(),
    val settings: AppSettings = AppSettings(),
    val recentActivity: List<ActivityEvent> = emptyList(),
    val isWifiConnected: Boolean = false,
    val showAccountPicker: Boolean = false,
    val manualPortalUrl: String? = null
) {
    val activeAccount: AuthenticationAccount?
        get() = authState.activeAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: activeProfile?.defaultAccountId?.let { id -> accounts.firstOrNull { it.id == id } }
            ?: accounts.firstOrNull { it.isEnabled }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class DashboardViewModel @Inject constructor(
    private val authenticationManager: AuthenticationManager,
    private val captivePortalDetector: CaptivePortalDetector,
    private val profileRepository: CollegeProfileRepository,
    private val accountRepository: AuthenticationAccountRepository,
    private val activityLogRepository: ActivityLogRepository,
    private val settingsRepository: SettingsRepository
) : ViewModel() {

    private val showAccountPicker = MutableStateFlow(false)
    private val manualPortalUrl = MutableStateFlow<String?>(null)

    private val accountsFlow = profileRepository.observeActiveProfile()
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else accountRepository.observeAccountsForProfile(profile.id)
        }

    val uiState: StateFlow<DashboardUiState> = combine(
        authenticationManager.state,
        profileRepository.observeActiveProfile(),
        accountsFlow,
        settingsRepository.settings,
        activityLogRepository.observeRecent(3),
        captivePortalDetector.observation,
        showAccountPicker,
        manualPortalUrl
    ) { values ->
        val authState = values[0] as AuthenticationState
        val profile = values[1] as CollegeProfile?
        @Suppress("UNCHECKED_CAST")
        val accounts = values[2] as List<AuthenticationAccount>
        val settings = values[3] as AppSettings
        @Suppress("UNCHECKED_CAST")
        val recent = values[4] as List<ActivityEvent>
        val obs = values[5] as NetworkObservation
        val picker = values[6] as Boolean
        val manualUrl = values[7] as String?

        DashboardUiState(
            authState = authState,
            activeProfile = profile,
            accounts = accounts,
            settings = settings,
            recentActivity = recent,
            isWifiConnected = obs is NetworkObservation.WifiConnected,
            showAccountPicker = picker,
            manualPortalUrl = manualUrl
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = DashboardUiState()
    )

    fun refreshNetwork() {
        authenticationManager.refreshNetworkState()
    }

    fun toggleAutoLogin(enabled: Boolean) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(autoLoginEnabled = enabled) }
        }
    }

    fun onAuthenticateClicked() {
        val snapshot = uiState.value
        if (snapshot.settings.accountSelectionMode == AccountSelectionMode.MANUAL &&
            snapshot.accounts.count { it.isEnabled } > 1
        ) {
            showAccountPicker.value = true
        } else {
            authenticationManager.authenticateNow(explicitAccountId = null, isManualTrigger = true)
        }
    }

    fun onDisconnectClicked() {
        authenticationManager.disconnectNow()
    }

    fun authenticateWithAccount(accountId: Long) {
        showAccountPicker.value = false
        authenticationManager.authenticateNow(explicitAccountId = accountId, isManualTrigger = true)
    }

    fun dismissAccountPicker() {
        showAccountPicker.value = false
    }

    fun openManualPortal() {
        manualPortalUrl.value = uiState.value.authState.portalUrl
            ?: PesuSeedInitializer.PESU_PORTAL_URL
    }

    fun closeManualPortal() {
        manualPortalUrl.value = null
    }

    fun onManualPortalDone() {
        manualPortalUrl.value = null
        authenticationManager.verifyManualLoginCompleted()
    }

    fun currentWifiNetwork(): Network? =
        (captivePortalDetector.observation.value as? NetworkObservation.WifiConnected)?.network

    fun bindNetwork(network: Network?): Boolean =
        captivePortalDetector.bindProcessToNetwork(network)
}
