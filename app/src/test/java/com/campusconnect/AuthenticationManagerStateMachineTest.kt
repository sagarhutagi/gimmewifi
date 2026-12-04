package com.campusconnect

import android.net.Network
import com.campusconnect.data.repositories.PesuSeedInitializer
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AppSettings
import com.campusconnect.domain.models.AuthenticationAccount
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.models.ConnectionPhase
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.domain.models.SsidAvailability
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.domain.usecases.AccountSelectionEngine
import com.campusconnect.domain.usecases.RetryPolicyEvaluator
import com.campusconnect.network.authentication.AuthenticationManager
import com.campusconnect.network.authentication.PortalAuthRequest
import com.campusconnect.network.authentication.PortalAuthenticationStrategy
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.captiveportal.DiscoveredPortal
import com.campusconnect.network.captiveportal.PortalDiscoveryService
import com.campusconnect.network.connectivity.ConnectivityVerifier
import com.campusconnect.service.networkmonitor.NotificationHelper
import com.campusconnect.utils.TimeProvider
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class AuthenticationManagerStateMachineTest {

    private val testDispatcher = UnconfinedTestDispatcher()

    private val observationFlow = MutableStateFlow<NetworkObservation>(NetworkObservation.Disconnected)
    private val detector = mockk<CaptivePortalDetector>(relaxed = true) {
        every { observation } returns observationFlow
    }
    private val verifier = mockk<ConnectivityVerifier>()
    private val discovery = mockk<PortalDiscoveryService>()
    private val profileRepo = mockk<CollegeProfileRepository>()
    private val portalRepo = mockk<PortalConfigurationRepository>()
    private val accountRepo = mockk<AuthenticationAccountRepository>(relaxed = true)
    private val logRepo = mockk<ActivityLogRepository>(relaxed = true)
    private val settingsRepo = mockk<SettingsRepository>()
    private val notificationHelper = mockk<NotificationHelper>(relaxed = true)
    private val seedInitializer = mockk<PesuSeedInitializer>(relaxed = true)
    private val timeProvider = object : TimeProvider {
        override fun nowMs(): Long = 500_000L
    }

    private val fakeStrategy = object : PortalAuthenticationStrategy {
        var nextResults: MutableList<AuthenticationResult> = mutableListOf()
        val attemptedUsers = mutableListOf<String>()

        override fun supports(method: PortalHttpMethod): Boolean = true
        override suspend fun authenticate(request: PortalAuthRequest): AuthenticationResult {
            attemptedUsers.add(request.username)
            return nextResults.removeFirstOrNull() ?: AuthenticationResult.Success()
        }
    }

    @Before
    fun setup() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun createManager(scope: CoroutineScope) = AuthenticationManager(
        appScope = scope,
        captivePortalDetector = detector,
        connectivityVerifier = verifier,
        portalDiscoveryService = discovery,
        strategies = setOf(fakeStrategy),
        profileRepository = profileRepo,
        portalRepository = portalRepo,
        accountRepository = accountRepo,
        activityLogRepository = logRepo,
        settingsRepository = settingsRepo,
        accountSelectionEngine = AccountSelectionEngine(),
        retryPolicyEvaluator = RetryPolicyEvaluator(),
        notificationHelper = notificationHelper,
        pesuSeedInitializer = seedInitializer,
        timeProvider = timeProvider
    )

    @Test
    fun `smart fallback switches to backup account on invalid credentials without location permission`() = runTest(testDispatcher) {
        val manager = createManager(backgroundScope)
        val network = mockk<Network>()
        val profile = CollegeProfile(id = 1L, name = "PES University", portalConfigId = 10L, defaultAccountId = 1L)
        val portal = PortalConfiguration(id = 10L, name = "PESU Portal", portalUrl = "https://rr.pes.edu:8090/")
        val acc1 = AuthenticationAccount(id = 1L, profileId = 1L, displayName = "KODIKON1", username = "KODIKON1", priority = 1)
        val acc2 = AuthenticationAccount(id = 2L, profileId = 1L, displayName = "KODIKON2", username = "KODIKON2", priority = 2)

        coEvery { profileRepo.getActiveProfile() } returns profile
        coEvery { portalRepo.getById(10L) } returns portal
        coEvery { accountRepo.getAccountsForProfile(1L) } returns listOf(acc1, acc2)
        coEvery { accountRepo.decryptPassword(1L) } returns "KODIKON1"
        coEvery { accountRepo.decryptPassword(2L) } returns "KODIKON2"
        coEvery { settingsRepo.getSnapshot() } returns AppSettings(
            autoLoginEnabled = true,
            accountSelectionMode = AccountSelectionMode.SMART_FALLBACK,
            retryLimit = 3
        )
        coEvery { discovery.discoverPortalUrl(any(), any(), any()) } returns DiscoveredPortal("https://rr.pes.edu:8090/", "cfg")
        coEvery { verifier.verify(network, any(), any()) } returns ConnectivityCheckResult.CaptivePortalDetected("https://rr.pes.edu:8090/")

        fakeStrategy.nextResults.addAll(
            listOf(
                AuthenticationResult.InvalidCredentials("bad password"),
                AuthenticationResult.Success("ok")
            )
        )

        manager.ensureStarted()
        observationFlow.value = NetworkObservation.WifiConnected(
            network = network,
            networkHandle = 999L,
            ssidAvailability = SsidAvailability.NotConnected,
            hasInternetCapability = true,
            isValidated = false,
            hasCaptivePortalCapability = true,
            captivePortalApiUrl = null
        )

        advanceUntilIdle()

        assertEquals(listOf("KODIKON1", "KODIKON2"), fakeStrategy.attemptedUsers)
        assertEquals(ConnectionPhase.CONNECTED, manager.state.value.phase)
        coVerify { accountRepo.recordSuccess(2L, 500_000L) }
    }

    @Test
    fun `does not authenticate when network is already online`() = runTest(testDispatcher) {
        val manager = createManager(backgroundScope)
        val network = mockk<Network>()
        val profile = CollegeProfile(id = 1L, name = "PES University", portalConfigId = 10L)
        val portal = PortalConfiguration(id = 10L, name = "PESU Portal", portalUrl = "https://rr.pes.edu:8090/")

        coEvery { profileRepo.getActiveProfile() } returns profile
        coEvery { portalRepo.getById(10L) } returns portal
        coEvery { settingsRepo.getSnapshot() } returns AppSettings(autoLoginEnabled = true)
        coEvery { verifier.verify(network, any(), any()) } returns ConnectivityCheckResult.Online

        manager.ensureStarted()
        observationFlow.value = NetworkObservation.WifiConnected(
            network = network,
            networkHandle = 888L,
            ssidAvailability = SsidAvailability.NotConnected,
            hasInternetCapability = true,
            isValidated = true,
            hasCaptivePortalCapability = false,
            captivePortalApiUrl = null
        )

        advanceUntilIdle()

        assertEquals(ConnectionPhase.CONNECTED, manager.state.value.phase)
        assertEquals(emptyList<String>(), fakeStrategy.attemptedUsers)
    }
}
