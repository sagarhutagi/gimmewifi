package com.campusconnect.ui.accounts

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.network.authentication.PortalAuthRequest
import com.campusconnect.network.authentication.PortalAuthenticationStrategy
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

data class AccountsUiState(
    val activeProfile: CollegeProfile? = null,
    val accounts: List<AuthenticationAccount> = emptyList(),
    val selectionMode: AccountSelectionMode = AccountSelectionMode.SMART_FALLBACK,
    val testResultMessage: String? = null,
    val isTestingAccount: Boolean = false,
    val errorMessage: String? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class AccountsViewModel @Inject constructor(
    private val profileRepository: CollegeProfileRepository,
    private val accountRepository: AuthenticationAccountRepository,
    private val portalRepository: PortalConfigurationRepository,
    private val settingsRepository: SettingsRepository,
    private val captivePortalDetector: CaptivePortalDetector,
    private val strategies: Set<@JvmSuppressWildcards PortalAuthenticationStrategy>
) : ViewModel() {

    private val testResultMessage = MutableStateFlow<String?>(null)
    private val isTestingAccount = MutableStateFlow(false)
    private val errorMessage = MutableStateFlow<String?>(null)

    private val accountsFlow = profileRepository.observeActiveProfile()
        .flatMapLatest { profile ->
            if (profile == null) flowOf(emptyList())
            else accountRepository.observeAccountsForProfile(profile.id)
        }

    val uiState: StateFlow<AccountsUiState> = combine(
        profileRepository.observeActiveProfile(),
        accountsFlow,
        settingsRepository.settings,
        testResultMessage,
        isTestingAccount,
        errorMessage
    ) { values ->
        val profile = values[0] as CollegeProfile?
        @Suppress("UNCHECKED_CAST")
        val accounts = values[1] as List<AuthenticationAccount>
        val settings = values[2] as com.campusconnect.domain.models.AppSettings
        val testMsg = values[3] as String?
        val testing = values[4] as Boolean
        val err = values[5] as String?

        AccountsUiState(
            activeProfile = profile,
            accounts = accounts,
            selectionMode = settings.accountSelectionMode,
            testResultMessage = testMsg,
            isTestingAccount = testing,
            errorMessage = err
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = AccountsUiState()
    )

    fun setSelectionMode(mode: AccountSelectionMode) {
        viewModelScope.launch {
            settingsRepository.update { it.copy(accountSelectionMode = mode) }
        }
    }

    fun addAccount(displayName: String, username: String, rawPassword: String) {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            runCatching {
                accountRepository.addAccount(
                    profileId = profile.id,
                    displayName = displayName,
                    username = username,
                    rawPassword = rawPassword
                )
            }.onFailure {
                errorMessage.value = it.message ?: "Failed to save encrypted account"
            }
        }
    }

    fun updateAccount(
        accountId: Long,
        displayName: String,
        username: String,
        newRawPassword: String?,
        priority: Int
    ) {
        viewModelScope.launch {
            runCatching {
                accountRepository.updateAccount(
                    accountId = accountId,
                    displayName = displayName,
                    username = username,
                    newRawPassword = newRawPassword?.takeIf { it.isNotEmpty() },
                    priority = priority
                )
            }.onFailure {
                errorMessage.value = it.message ?: "Failed to update account"
            }
        }
    }

    fun setAccountEnabled(accountId: Long, enabled: Boolean) {
        viewModelScope.launch {
            accountRepository.setAccountEnabled(accountId, enabled)
        }
    }

    fun setDefaultAccount(accountId: Long) {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            profileRepository.setDefaultAccount(profile.id, accountId)
        }
    }

    fun movePriorityUp(account: AuthenticationAccount) {
        val list = uiState.value.accounts
        val idx = list.indexOfFirst { it.id == account.id }
        if (idx <= 0) return
        val above = list[idx - 1]
        viewModelScope.launch {
            accountRepository.swapPriorities(account.id, above.id)
        }
    }

    fun movePriorityDown(account: AuthenticationAccount) {
        val list = uiState.value.accounts
        val idx = list.indexOfFirst { it.id == account.id }
        if (idx < 0 || idx >= list.lastIndex) return
        val below = list[idx + 1]
        viewModelScope.launch {
            accountRepository.swapPriorities(account.id, below.id)
        }
    }

    fun deleteAccount(accountId: Long) {
        viewModelScope.launch {
            accountRepository.deleteAccount(accountId)
        }
    }

    fun testCredentials(account: AuthenticationAccount) {
        val profile = uiState.value.activeProfile ?: return
        viewModelScope.launch {
            isTestingAccount.value = true
            testResultMessage.value = null
            try {
                val portal = profile.portalConfigId?.let { portalRepository.getById(it) }
                if (portal == null) {
                    testResultMessage.value = "Configure the shared captive portal in Networks first."
                    return@launch
                }
                val password = accountRepository.decryptPassword(account.id)
                if (password.isNullOrEmpty()) {
                    testResultMessage.value = "Could not decrypt stored credential."
                    return@launch
                }
                val strategy = strategies.firstOrNull { it.supports(portal.httpMethod) }
                if (strategy == null) {
                    testResultMessage.value = "No strategy available for ${portal.httpMethod}"
                    return@launch
                }
                val settings = settingsRepository.getSnapshot()
                val obs = captivePortalDetector.observation.value as? NetworkObservation.WifiConnected
                val result = strategy.authenticate(
                    PortalAuthRequest(
                        network = obs?.network,
                        portalUrl = portal.loginUrl ?: portal.portalUrl,
                        configuration = portal,
                        username = account.username,
                        password = password,
                        probeUrl = portal.connectivityCheckUrl ?: settings.connectivityProbeUrl
                    )
                )
                testResultMessage.value = when (result) {
                    is AuthenticationResult.Success -> "Success: ${result.message}"
                    is AuthenticationResult.SessionAlreadyActive -> result.reason
                    is AuthenticationResult.InvalidCredentials -> "Invalid credentials: ${result.reason}"
                    is AuthenticationResult.PortalUnavailable -> "Portal unavailable: ${result.reason}"
                    is AuthenticationResult.NetworkError -> "Network error: ${result.reason}"
                    is AuthenticationResult.Timeout -> result.reason
                    is AuthenticationResult.UnsupportedPortal -> result.reason
                    is AuthenticationResult.UnknownError -> result.reason
                }
            } finally {
                isTestingAccount.value = false
            }
        }
    }

    fun clearMessages() {
        errorMessage.value = null
        testResultMessage.value = null
    }
}
