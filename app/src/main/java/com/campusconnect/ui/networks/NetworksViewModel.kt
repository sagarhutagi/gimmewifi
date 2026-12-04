package com.campusconnect.ui.networks

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.domain.models.SsidAvailability
import com.campusconnect.domain.models.WifiNetwork
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.domain.repositories.WifiNetworkRepository
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.ConnectivityVerifier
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

data class NetworksUiState(
    val profiles: List<CollegeProfile> = emptyList(),
    val activeProfile: CollegeProfile? = null,
    val registeredNetworks: List<WifiNetwork> = emptyList(),
    val portalConfig: PortalConfiguration? = null,
    val connectedSsid: String? = null,
    val connectedBssid: String? = null,
    val ssidAvailability: SsidAvailability = SsidAvailability.NotConnected,
    val portalTestStatus: String? = null,
    val errorMessage: String? = null
) {
    val isConnectedSsidRegistered: Boolean
        get() = connectedSsid != null && registeredNetworks.any { it.ssid == connectedSsid }
}

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class NetworksViewModel @Inject constructor(
    private val profileRepository: CollegeProfileRepository,
    private val networkRepository: WifiNetworkRepository,
    private val portalRepository: PortalConfigurationRepository,
    private val settingsRepository: SettingsRepository,
    private val captivePortalDetector: CaptivePortalDetector,
    private val connectivityVerifier: ConnectivityVerifier,
    private val authenticationManager: AuthenticationManager
) : ViewModel() {

    private val portalTestStatus = MutableStateFlow<String?>(null)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val activeNetworksFlow = profileRepository.observeActiveProfile()
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else networkRepository.observeNetworksForProfile(profile.id)
        }

    private val activePortalFlow = profileRepository.observeActiveProfile()
        .flatMapLatest { profile ->
            val portalId = profile?.portalConfigId
            if (portalId == null) flowOf(null)
            else portalRepository.observeById(portalId)
        }

    val uiState: StateFlow<NetworksUiState> = combine(
        profileRepository.observeAllProfiles(),
        profileRepository.observeActiveProfile(),
        activeNetworksFlow,
        activePortalFlow,
        captivePortalDetector.observation,
        portalTestStatus,
        errorMessage
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val profiles = values[0] as List<CollegeProfile>
        val activeProfile = values[1] as CollegeProfile?
        @Suppress("UNCHECKED_CAST")
        val networks = values[2] as List<WifiNetwork>
        val portal = values[3] as PortalConfiguration?
        val obs = values[4] as NetworkObservation
        val testStatus = values[5] as String?
        val err = values[6] as String?

        val wifiObs = obs as? NetworkObservation.WifiConnected
        NetworksUiState(
            profiles = profiles,
            activeProfile = activeProfile,
            registeredNetworks = networks,
            portalConfig = portal,
            connectedSsid = wifiObs?.ssid,
            connectedBssid = wifiObs?.bssid,
            ssidAvailability = wifiObs?.ssidAvailability ?: SsidAvailability.NotConnected,
            portalTestStatus = testStatus,
            errorMessage = err
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = NetworksUiState()
    )

    fun createProfile(name: String) {
        viewModelScope.launch {
            runCatching {
                profileRepository.createProfile(name)
            }.onFailure {
                errorMessage.value = it.message ?: "Failed to create profile"
            }
        }
    }

    fun renameProfile(profileId: Long, name: String) {
        viewModelScope.launch {
            runCatching {
                profileRepository.updateProfileName(profileId, name)
            }.onFailure {
                errorMessage.value = it.message ?: "Failed to rename profile"
            }
        }
    }

    fun setProfileEnabled(profileId: Long, enabled: Boolean) {
        viewModelScope.launch {
            profileRepository.setProfileEnabled(profileId, enabled)
            authenticationManager.refreshNetworkState()
        }
    }

    fun selectActiveProfile(profileId: Long) {
        viewModelScope.launch {
            profileRepository.setActiveProfile(profileId)
            authenticationManager.refreshNetworkState()
        }
    }

    fun deleteProfile(profileId: Long) {
        viewModelScope.launch {
            profileRepository.deleteProfile(profileId)
            authenticationManager.refreshNetworkState()
        }
    }

    fun addSsid(ssid: String) {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            runCatching {
                networkRepository.addNetwork(profile.id, ssid)
                authenticationManager.refreshNetworkState()
            }.onFailure {
                errorMessage.value = it.message ?: "Unable to add SSID"
            }
        }
    }

    fun setSsidEnabled(networkId: Long, enabled: Boolean) {
        viewModelScope.launch {
            networkRepository.setNetworkEnabled(networkId, enabled)
            authenticationManager.refreshNetworkState()
        }
    }

    fun removeSsid(networkId: Long) {
        viewModelScope.launch {
            networkRepository.removeNetwork(networkId)
            authenticationManager.refreshNetworkState()
        }
    }

    fun savePortalConfiguration(
        portalUrl: String,
        loginUrl: String,
        httpMethod: PortalHttpMethod,
        usernameSelector: String,
        passwordSelector: String,
        submitSelector: String,
        allowedRedirectHostsRaw: String,
        timeoutSeconds: Int,
        allowHttpCleartext: Boolean,
        isUserApproved: Boolean
    ) {
        val profile = uiState.value.activeProfile ?: return
        val existing = uiState.value.portalConfig
        viewModelScope.launch {
            runCatching {
                val hosts = allowedRedirectHostsRaw
                    .split(",")
                    .map { it.trim() }
                    .filter { it.isNotEmpty() }

                val updated = (existing ?: PortalConfiguration(
                    name = "${profile.name} Portal",
                    portalUrl = portalUrl
                )).copy(
                    name = "${profile.name} Portal",
                    portalUrl = portalUrl.trim(),
                    loginUrl = loginUrl.trim().takeIf { it.isNotEmpty() },
                    httpMethod = httpMethod,
                    usernameFieldIdentifier = usernameSelector.trim().ifEmpty { "username" },
                    passwordFieldIdentifier = passwordSelector.trim().ifEmpty { "password" },
                    submitButtonIdentifier = submitSelector.trim().takeIf { it.isNotEmpty() },
                    allowedRedirectHosts = hosts,
                    timeoutSeconds = timeoutSeconds.coerceIn(5, 120),
                    allowHttpCleartext = allowHttpCleartext,
                    isUserApproved = isUserApproved
                )
                portalRepository.saveForProfile(profile.id, updated)
                authenticationManager.refreshNetworkState()
            }.onFailure {
                errorMessage.value = it.message ?: "Failed to save portal configuration"
            }
        }
    }

    fun testPortalConfiguration() {
        viewModelScope.launch {
            portalTestStatus.value = "Probing connectivity and portal reachability..."
            val settings = settingsRepository.getSnapshot()
            val obs = captivePortalDetector.observation.value as? NetworkObservation.WifiConnected
            val probeUrl = uiState.value.portalConfig?.connectivityCheckUrl ?: settings.connectivityProbeUrl
            val result = connectivityVerifier.verify(obs?.network, probeUrl)
            portalTestStatus.value = when (result) {
                is ConnectivityCheckResult.Online -> "Probe returned HTTP 204 (Internet already online)"
                is ConnectivityCheckResult.CaptivePortalDetected ->
                    "Captive portal detected${result.redirectLocation?.let { " -> $it" } ?: ""}"
                is ConnectivityCheckResult.OfflineOrDnsFailure ->
                    "Probe failed: ${result.reason}"
            }
        }
    }

    fun clearMessages() {
        errorMessage.value = null
        portalTestStatus.value = null
    }
}
