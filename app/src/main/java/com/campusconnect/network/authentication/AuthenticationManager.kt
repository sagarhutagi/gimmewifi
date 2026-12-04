package com.campusconnect.network.authentication

import com.campusconnect.data.repositories.PesuSeedInitializer
import com.campusconnect.di.ApplicationScope
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.models.ActivityEventType
import com.campusconnect.domain.models.ActivityResult
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.AuthenticationState
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.ConnectionPhase
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.domain.usecases.AccountSelectionEngine
import com.campusconnect.domain.usecases.AccountSelectionOutcome
import com.campusconnect.domain.usecases.RetryDecision
import com.campusconnect.domain.usecases.RetryPolicyEvaluator
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.captiveportal.PortalDiscoveryService
import com.campusconnect.network.connectivity.ConnectivityVerifier
import com.campusconnect.service.networkmonitor.NotificationHelper
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AuthenticationManager @Inject constructor(
    @ApplicationScope private val appScope: CoroutineScope,
    private val captivePortalDetector: CaptivePortalDetector,
    private val connectivityVerifier: ConnectivityVerifier,
    private val portalDiscoveryService: PortalDiscoveryService,
    private val strategies: Set<@JvmSuppressWildcards PortalAuthenticationStrategy>,
    private val profileRepository: CollegeProfileRepository,
    private val portalRepository: PortalConfigurationRepository,
    private val accountRepository: AuthenticationAccountRepository,
    private val activityLogRepository: ActivityLogRepository,
    private val settingsRepository: SettingsRepository,
    private val accountSelectionEngine: AccountSelectionEngine,
    private val retryPolicyEvaluator: RetryPolicyEvaluator,
    private val notificationHelper: NotificationHelper,
    private val pesuSeedInitializer: PesuSeedInitializer,
    private val timeProvider: TimeProvider
) {
    private val _state = MutableStateFlow(AuthenticationState())
    val state: StateFlow<AuthenticationState> = _state.asStateFlow()

    private val authMutex = Mutex()

    @Volatile
    private var started = false

    @Volatile
    private var currentNetworkHandle: Long? = null

    @Volatile
    private var manuallyDisconnectedHandle: Long? = null

    @Volatile
    private var activeAuthJob: Job? = null

    fun ensureStarted() {
        if (started) return
        synchronized(this) {
            if (started) return
            started = true
            captivePortalDetector.startMonitoring()
            appScope.launch {
                pesuSeedInitializer.ensureInitialized()
                captivePortalDetector.observation.collectLatest { obs ->
                    handleNetworkObservation(obs)
                }
            }
        }
    }

    fun refreshNetworkState() {
        captivePortalDetector.refreshCurrentState()
    }

    private suspend fun handleNetworkObservation(observation: NetworkObservation) {
        when (observation) {
            is NetworkObservation.Disconnected -> {
                val wasConnected = currentNetworkHandle != null
                currentNetworkHandle = null
                manuallyDisconnectedHandle = null
                notificationHelper.resetDeduplication()
                cancelActiveAuthJob()
                if (wasConnected) {
                    logEvent(
                        type = ActivityEventType.WIFI_DISCONNECTED,
                        result = ActivityResult.INFO,
                        title = "Wi-Fi Disconnected",
                        description = "Disconnected from Wi-Fi"
                    )
                }
                _state.value = AuthenticationState(
                    phase = ConnectionPhase.DISCONNECTED,
                    statusMessage = "Waiting for Wi-Fi connection"
                )
            }

            is NetworkObservation.WifiConnected -> {
                val networkChanged = currentNetworkHandle != observation.networkHandle
                if (networkChanged) {
                    cancelActiveAuthJob()
                    currentNetworkHandle = observation.networkHandle
                    manuallyDisconnectedHandle = null
                    notificationHelper.resetDeduplication()
                }

                pesuSeedInitializer.ensureInitialized()
                val profile = profileRepository.getActiveProfile()
                if (profile == null || !profile.isEnabled) {
                    _state.value = AuthenticationState(
                        phase = ConnectionPhase.DISCONNECTED,
                        statusMessage = "Auto-login profile is disabled"
                    )
                    return
                }

                if (networkChanged) {
                    logEvent(
                        profileId = profile.id,
                        type = ActivityEventType.WIFI_CONNECTED,
                        result = ActivityResult.INFO,
                        title = "Wi-Fi Connected",
                        description = "Checking network for captive portal..."
                    )
                }

                evaluateConnectivityAndMaybeAuthenticate(observation, profile)
            }
        }
    }

    private suspend fun evaluateConnectivityAndMaybeAuthenticate(
        observation: NetworkObservation.WifiConnected,
        profile: CollegeProfile
    ) {
        val currentState = _state.value
        if (currentState.phase == ConnectionPhase.AUTHENTICATING ||
            currentState.phase == ConnectionPhase.VERIFYING_CONNECTION
        ) {
            return
        }

        val portalConfig = profile.portalConfigId?.let { portalRepository.getById(it) }
        val settings = settingsRepository.getSnapshot()
        val probeUrl = portalConfig?.connectivityCheckUrl?.takeIf { it.isNotBlank() }
            ?: settings.connectivityProbeUrl

        _state.value = currentState.copy(
            phase = ConnectionPhase.CHECKING_CONNECTIVITY,
            profileId = profile.id,
            profileName = profile.name,
            portalUrl = portalConfig?.portalUrl ?: PesuSeedInitializer.PESU_PORTAL_URL,
            statusMessage = "Checking internet connectivity..."
        )

        val checkResult = connectivityVerifier.verify(observation.network, probeUrl)
        if (currentNetworkHandle != observation.networkHandle) return

        when (checkResult) {
            is ConnectivityCheckResult.Online -> {
                val now = timeProvider.nowMs()
                val preservedSessionStart = if (currentState.phase == ConnectionPhase.CONNECTED) {
                    currentState.sessionStartedAtMs ?: now
                } else {
                    now
                }
                _state.value = currentState.copy(
                    phase = ConnectionPhase.CONNECTED,
                    profileId = profile.id,
                    profileName = profile.name,
                    sessionStartedAtMs = preservedSessionStart,
                    lastSuccessAtMs = currentState.lastSuccessAtMs ?: now,
                    requiresManualIntervention = false,
                    lastFailure = null,
                    statusMessage = "Connected to Internet"
                )
            }

            is ConnectivityCheckResult.CaptivePortalDetected -> {
                val targetPortalUrl = portalConfig?.let {
                    portalDiscoveryService.discoverPortalUrl(observation, it, probeUrl)?.targetUrl
                } ?: PesuSeedInitializer.PESU_PORTAL_URL

                logEvent(
                    profileId = profile.id,
                    type = ActivityEventType.CAPTIVE_PORTAL_DETECTED,
                    result = ActivityResult.WARNING,
                    title = "Captive Portal Detected",
                    description = "Authentication required on $targetPortalUrl"
                )

                _state.value = currentState.copy(
                    phase = ConnectionPhase.CAPTIVE_PORTAL_DETECTED,
                    profileId = profile.id,
                    profileName = profile.name,
                    portalUrl = targetPortalUrl,
                    sessionStartedAtMs = null,
                    statusMessage = "Captive portal detected — sign in required"
                )

                val now = timeProvider.nowMs()
                if (settings.autoLoginEnabled &&
                    profile.autoLoginEnabled &&
                    !settings.isAutomationPaused(now) &&
                    manuallyDisconnectedHandle != observation.networkHandle
                ) {
                    launchAuthenticationJob(explicitAccountId = null, isManualTrigger = false)
                }
            }

            is ConnectivityCheckResult.OfflineOrDnsFailure -> {
                if (observation.hasCaptivePortalCapability || !observation.isValidated) {
                    val targetPortalUrl = portalConfig?.portalUrl ?: PesuSeedInitializer.PESU_PORTAL_URL
                    _state.value = currentState.copy(
                        phase = ConnectionPhase.CAPTIVE_PORTAL_DETECTED,
                        profileId = profile.id,
                        profileName = profile.name,
                        portalUrl = targetPortalUrl,
                        sessionStartedAtMs = null,
                        statusMessage = "Captive portal detected — sign in required"
                    )
                    val now = timeProvider.nowMs()
                    if (settings.autoLoginEnabled &&
                        profile.autoLoginEnabled &&
                        !settings.isAutomationPaused(now) &&
                        manuallyDisconnectedHandle != observation.networkHandle
                    ) {
                        launchAuthenticationJob(explicitAccountId = null, isManualTrigger = false)
                    }
                } else {
                    _state.value = currentState.copy(
                        phase = ConnectionPhase.AUTHENTICATION_FAILED,
                        profileId = profile.id,
                        profileName = profile.name,
                        lastFailure = AuthenticationResult.NetworkError(checkResult.reason, checkResult.isDnsError),
                        statusMessage = checkResult.reason
                    )
                }
            }
        }
    }

    fun authenticateNow(explicitAccountId: Long? = null, isManualTrigger: Boolean = true) {
        manuallyDisconnectedHandle = null
        notificationHelper.resetDeduplication()
        launchAuthenticationJob(explicitAccountId = explicitAccountId, isManualTrigger = isManualTrigger)
    }

    fun disconnectNow() {
        cancelActiveAuthJob()
        appScope.launch {
            val obs = captivePortalDetector.observation.value as? NetworkObservation.WifiConnected
            val current = _state.value
            _state.value = current.copy(
                phase = ConnectionPhase.CONNECTING,
                statusMessage = "Disconnecting..."
            )
            if (obs != null) {
                manuallyDisconnectedHandle = obs.networkHandle
                val portalUrl = current.portalUrl ?: PesuSeedInitializer.PESU_PORTAL_URL
                val webStrategy = strategies.filterIsInstance<WebViewPortalAuthStrategy>().firstOrNull()
                if (webStrategy != null) {
                    webStrategy.logout(obs.network, portalUrl)
                }
                captivePortalDetector.reportNetworkConnectivity(obs.network, false)
            }
            notificationHelper.resetDeduplication()
            _state.value = current.copy(
                phase = ConnectionPhase.CAPTIVE_PORTAL_DETECTED,
                sessionStartedAtMs = null,
                statusMessage = "Disconnected from portal"
            )
            logEvent(
                profileId = current.profileId,
                type = ActivityEventType.SESSION_EXPIRED,
                result = ActivityResult.INFO,
                accountId = current.activeAccountId,
                accountName = current.activeAccountName,
                title = "Disconnected",
                description = "Signed out from captive portal"
            )
        }
    }

    fun verifyManualLoginCompleted() {
        appScope.launch {
            val obs = captivePortalDetector.observation.value
            if (obs !is NetworkObservation.WifiConnected) return@launch
            val profile = profileRepository.getActiveProfile()
            val portalConfig = profile?.portalConfigId?.let { portalRepository.getById(it) }
            val settings = settingsRepository.getSnapshot()
            val probeUrl = portalConfig?.connectivityCheckUrl?.takeIf { it.isNotBlank() }
                ?: settings.connectivityProbeUrl

            _state.value = _state.value.copy(
                phase = ConnectionPhase.VERIFYING_CONNECTION,
                statusMessage = "Verifying internet access..."
            )

            when (val result = connectivityVerifier.verify(obs.network, probeUrl)) {
                is ConnectivityCheckResult.Online -> {
                    captivePortalDetector.reportNetworkConnectivity(obs.network, true)
                    val now = timeProvider.nowMs()
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.CONNECTED,
                        sessionStartedAtMs = now,
                        lastSuccessAtMs = now,
                        requiresManualIntervention = false,
                        lastFailure = null,
                        statusMessage = "Connected to Internet"
                    )
                    logEvent(
                        profileId = profile?.id,
                        type = ActivityEventType.INTERNET_VERIFIED,
                        result = ActivityResult.SUCCESS,
                        title = "Manual Login Verified",
                        description = "Internet connectivity verified"
                    )
                }
                is ConnectivityCheckResult.CaptivePortalDetected -> {
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.CAPTIVE_PORTAL_DETECTED,
                        requiresManualIntervention = true,
                        statusMessage = "Portal login still incomplete"
                    )
                }
                is ConnectivityCheckResult.OfflineOrDnsFailure -> {
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.AUTHENTICATION_FAILED,
                        lastFailure = AuthenticationResult.NetworkError(result.reason, result.isDnsError),
                        statusMessage = result.reason
                    )
                }
            }
        }
    }

    private fun launchAuthenticationJob(explicitAccountId: Long?, isManualTrigger: Boolean) {
        activeAuthJob?.cancel()
        activeAuthJob = appScope.launch {
            authMutex.withLock {
                runAuthenticationFlow(explicitAccountId, isManualTrigger)
            }
        }
    }

    private suspend fun runAuthenticationFlow(explicitAccountId: Long?, isManualTrigger: Boolean) {
        val observation = captivePortalDetector.observation.value
        if (observation !is NetworkObservation.WifiConnected) {
            _state.value = _state.value.copy(
                phase = ConnectionPhase.DISCONNECTED,
                statusMessage = "Connect to Wi-Fi first"
            )
            return
        }

        pesuSeedInitializer.ensureInitialized()
        val targetHandle = observation.networkHandle
        val profile = profileRepository.getActiveProfile()
        if (profile == null || !profile.isEnabled) {
            _state.value = _state.value.copy(
                phase = ConnectionPhase.AUTHENTICATION_FAILED,
                statusMessage = "PES University profile is disabled"
            )
            return
        }

        val portalConfig = profile.portalConfigId?.let { portalRepository.getById(it) }
        if (portalConfig == null) {
            _state.value = _state.value.copy(
                phase = ConnectionPhase.AUTHENTICATION_FAILED,
                requiresManualIntervention = true,
                statusMessage = "Portal configuration missing"
            )
            return
        }

        val settings = settingsRepository.getSnapshot()
        val probeUrl = portalConfig.connectivityCheckUrl?.takeIf { it.isNotBlank() }
            ?: settings.connectivityProbeUrl

        if (!isManualTrigger && connectivityVerifier.verify(observation.network, probeUrl) is ConnectivityCheckResult.Online) {
            val now = timeProvider.nowMs()
            _state.value = _state.value.copy(
                phase = ConnectionPhase.CONNECTED,
                sessionStartedAtMs = now,
                lastSuccessAtMs = now,
                statusMessage = "Connected to Internet"
            )
            return
        }

        val portalTargetUrl = portalDiscoveryService.discoverPortalUrl(observation, portalConfig, probeUrl)?.targetUrl
            ?: portalConfig.portalUrl

        val strategy = strategies.firstOrNull { it.supports(portalConfig.httpMethod) }
        if (strategy == null) {
            _state.value = _state.value.copy(
                phase = ConnectionPhase.AUTHENTICATION_FAILED,
                requiresManualIntervention = true,
                statusMessage = "No strategy available for ${portalConfig.httpMethod}"
            )
            return
        }

        val attemptedInvalidAccounts = mutableSetOf<Long>()
        var attempt = 0
        val maxAttempts = settings.retryLimit.coerceAtLeast(3)

        while (attempt < maxAttempts) {
            if (currentNetworkHandle != targetHandle) return
            attempt++

            val accounts = accountRepository.getAccountsForProfile(profile.id)
            val effectiveMode = if (explicitAccountId != null) AccountSelectionMode.DEFAULT else settings.accountSelectionMode
            val selection = accountSelectionEngine.selectAccount(
                mode = effectiveMode,
                profile = profile,
                accounts = accounts,
                nowMs = timeProvider.nowMs(),
                explicitAccountId = explicitAccountId,
                excludedAccountIds = attemptedInvalidAccounts
            )

            val selectedAccount = when (selection) {
                is AccountSelectionOutcome.Selected -> selection.account
                is AccountSelectionOutcome.RequiresManualSelection -> {
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.CAPTIVE_PORTAL_DETECTED,
                        requiresManualIntervention = true,
                        portalUrl = portalTargetUrl,
                        statusMessage = "Select an account to sign in"
                    )
                    return
                }
                is AccountSelectionOutcome.NoEligibleAccount -> {
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.AUTHENTICATION_FAILED,
                        statusMessage = selection.reason
                    )
                    notificationHelper.notifyFailure("PESU Wi-Fi", selection.reason, settings)
                    return
                }
            }

            if (attemptedInvalidAccounts.isNotEmpty()) {
                logEvent(
                    profileId = profile.id,
                    type = ActivityEventType.ACCOUNT_SWITCHED,
                    result = ActivityResult.INFO,
                    accountId = selectedAccount.id,
                    accountName = selectedAccount.displayName,
                    title = "Trying Next Account",
                    description = "Trying ${selectedAccount.displayName}"
                )
            }

            val password = runCatching { accountRepository.decryptPassword(selectedAccount.id) }.getOrNull()
            if (password.isNullOrEmpty()) {
                _state.value = _state.value.copy(
                    phase = ConnectionPhase.AUTHENTICATION_FAILED,
                    statusMessage = "Unable to decrypt credentials for ${selectedAccount.displayName}"
                )
                return
            }

            _state.value = _state.value.copy(
                phase = ConnectionPhase.AUTHENTICATING,
                profileId = profile.id,
                profileName = profile.name,
                activeAccountId = selectedAccount.id,
                activeAccountName = selectedAccount.displayName,
                portalUrl = portalTargetUrl,
                retryAttempt = attempt,
                requiresManualIntervention = false,
                statusMessage = "Signing in with ${selectedAccount.displayName}..."
            )
            notificationHelper.notifyAuthenticating("PESU Wi-Fi", selectedAccount.displayName, settings)

            logEvent(
                profileId = profile.id,
                type = ActivityEventType.AUTHENTICATION_STARTED,
                result = ActivityResult.INFO,
                accountId = selectedAccount.id,
                accountName = selectedAccount.displayName,
                title = "Authentication Started",
                description = "Signing in with ${selectedAccount.displayName}"
            )

            val result = try {
                strategy.authenticate(
                    PortalAuthRequest(
                        network = observation.network,
                        portalUrl = portalTargetUrl,
                        configuration = portalConfig,
                        username = selectedAccount.username,
                        password = password,
                        probeUrl = probeUrl
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                AuthenticationResult.UnknownError(e.message ?: "Authentication error")
            }

            if (currentNetworkHandle != targetHandle) return

            val now = timeProvider.nowMs()
            when (result) {
                is AuthenticationResult.Success -> {
                    accountRepository.recordSuccess(selectedAccount.id, now)
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.CONNECTED,
                        sessionStartedAtMs = now,
                        lastSuccessAtMs = now,
                        lastFailure = null,
                        requiresManualIntervention = false,
                        retryAtMs = null,
                        statusMessage = "Connected to Internet"
                    )
                    notificationHelper.notifySuccess("PESU Wi-Fi", selectedAccount.displayName, settings)
                    logEvent(
                        profileId = profile.id,
                        type = ActivityEventType.AUTHENTICATION_SUCCESS,
                        result = ActivityResult.SUCCESS,
                        accountId = selectedAccount.id,
                        accountName = selectedAccount.displayName,
                        title = "Signed In",
                        description = "Connected using ${selectedAccount.displayName}"
                    )
                    return
                }

                is AuthenticationResult.SessionAlreadyActive -> {
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.VERIFYING_CONNECTION,
                        statusMessage = "Verifying connectivity..."
                    )
                    val verify = connectivityVerifier.verify(observation.network, probeUrl)
                    if (verify is ConnectivityCheckResult.Online) {
                        captivePortalDetector.reportNetworkConnectivity(observation.network, true)
                        _state.value = _state.value.copy(
                            phase = ConnectionPhase.CONNECTED,
                            sessionStartedAtMs = now,
                            lastSuccessAtMs = now,
                            lastFailure = null,
                            statusMessage = "Connected to Internet"
                        )
                        return
                    }
                }

                else -> Unit
            }

            val decision = retryPolicyEvaluator.evaluate(
                result = result,
                mode = effectiveMode,
                attemptNumber = attempt,
                retryLimit = maxAttempts,
                retryCooldownSeconds = settings.retryCooldownSeconds
            )

            val failureReason = when (result) {
                is AuthenticationResult.InvalidCredentials -> result.reason
                is AuthenticationResult.PortalUnavailable -> result.reason
                is AuthenticationResult.NetworkError -> result.reason
                is AuthenticationResult.Timeout -> result.reason
                is AuthenticationResult.UnsupportedPortal -> result.reason
                is AuthenticationResult.UnknownError -> result.reason
                else -> "Authentication failed"
            }

            logEvent(
                profileId = profile.id,
                type = ActivityEventType.AUTHENTICATION_FAILED,
                result = ActivityResult.FAILURE,
                accountId = selectedAccount.id,
                accountName = selectedAccount.displayName,
                title = "Login Attempt Failed",
                description = failureReason
            )

            when (decision) {
                is RetryDecision.FallbackToNextAccount -> {
                    attemptedInvalidAccounts.add(selectedAccount.id)
                    accountRepository.recordFailure(
                        accountId = selectedAccount.id,
                        cooldownUntilMs = now + decision.accountCooldownMs,
                        timestampMs = now
                    )
                    continue
                }

                is RetryDecision.RetrySameAccount -> {
                    val retryAt = now + decision.delayMs
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.RETRY_WAITING,
                        lastFailure = result,
                        retryAtMs = retryAt,
                        statusMessage = "$failureReason — retrying in ${decision.delayMs / 1000}s"
                    )
                    delay(decision.delayMs)
                }

                is RetryDecision.RequireManualIntervention -> {
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.AUTHENTICATION_FAILED,
                        lastFailure = result,
                        requiresManualIntervention = true,
                        portalUrl = portalTargetUrl,
                        statusMessage = decision.reason
                    )
                    notificationHelper.notifyManualInterventionRequired("PESU Wi-Fi", decision.reason, settings)
                    return
                }

                is RetryDecision.FailTerminal,
                RetryDecision.VerifyConnectivityOnly -> {
                    if (result is AuthenticationResult.InvalidCredentials) {
                        accountRepository.recordFailure(
                            accountId = selectedAccount.id,
                            cooldownUntilMs = now + (settings.retryCooldownSeconds * 2_000L),
                            timestampMs = now
                        )
                    }
                    _state.value = _state.value.copy(
                        phase = ConnectionPhase.AUTHENTICATION_FAILED,
                        lastFailure = result,
                        requiresManualIntervention = false,
                        retryAtMs = null,
                        statusMessage = failureReason
                    )
                    notificationHelper.notifyFailure("PESU Wi-Fi", failureReason, settings)
                    return
                }
            }
        }
    }

    private fun cancelActiveAuthJob() {
        activeAuthJob?.cancel()
        activeAuthJob = null
    }

    private suspend fun logEvent(
        profileId: Long? = null,
        type: ActivityEventType,
        result: ActivityResult,
        accountId: Long? = null,
        accountName: String? = null,
        title: String,
        description: String
    ) {
        activityLogRepository.log(
            ActivityEvent(
                profileId = profileId,
                eventType = type,
                accountId = accountId,
                accountDisplayName = accountName,
                result = result,
                title = title,
                description = description,
                timestamp = timeProvider.nowMs()
            )
        )
    }
}
