package com.campusconnect

import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod
import com.campusconnect.network.authentication.HttpFormPostAuthStrategy
import com.campusconnect.network.authentication.PortalAuthRequest
import com.campusconnect.network.authentication.PortalUrlValidator
import com.campusconnect.network.captiveportal.CaptivePortalDetector
import com.campusconnect.network.connectivity.HttpConnectivityVerifier
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HttpPortalAndConnectivityIntegrationTest {

    private val verifier = HttpConnectivityVerifier(Dispatchers.IO)
    private val detector = mockk<CaptivePortalDetector>(relaxed = true)
    private val strategy = HttpFormPostAuthStrategy(
        ioDispatcher = Dispatchers.IO,
        urlValidator = PortalUrlValidator(),
        connectivityVerifier = verifier,
        captivePortalDetector = detector
    )

    private fun testConfig(server: LocalMockPortalServer) = PortalConfiguration(
        id = 1L,
        name = "Mock Campus Portal",
        portalUrl = server.loginUrl,
        loginUrl = server.loginUrl,
        httpMethod = PortalHttpMethod.HTTP_POST,
        allowHttpCleartext = true,
        isUserApproved = true,
        timeoutSeconds = 5,
        connectivityCheckUrl = server.probeUrl
    )

    @Test
    fun `successful login flips probe from redirect to 204 online`() = runTest {
        LocalMockPortalServer().use { server ->
            val before = verifier.verify(null, server.probeUrl)
            assertTrue(before is ConnectivityCheckResult.CaptivePortalDetected)
            assertEquals(server.loginUrl, (before as ConnectivityCheckResult.CaptivePortalDetected).redirectLocation)

            val result = strategy.authenticate(
                PortalAuthRequest(
                    network = null,
                    portalUrl = server.loginUrl,
                    configuration = testConfig(server),
                    username = "student1",
                    password = "campuspass",
                    probeUrl = server.probeUrl
                )
            )
            assertTrue(result is AuthenticationResult.Success)
            assertTrue(verifier.verify(null, server.probeUrl) is ConnectivityCheckResult.Online)
        }
    }

    @Test
    fun `invalid credentials returns InvalidCredentials and keeps portal locked`() = runTest {
        LocalMockPortalServer().use { server ->
            val result = strategy.authenticate(
                PortalAuthRequest(
                    network = null,
                    portalUrl = server.loginUrl,
                    configuration = testConfig(server),
                    username = "student1",
                    password = "wrong",
                    probeUrl = server.probeUrl
                )
            )
            assertTrue(result is AuthenticationResult.InvalidCredentials)
            assertTrue(verifier.verify(null, server.probeUrl) is ConnectivityCheckResult.CaptivePortalDetected)
        }
    }

    @Test
    fun `session expiration and redirect and unsupported and server error scenarios`() = runTest {
        LocalMockPortalServer().use { server ->
            // 1. Multi-hop redirect detection
            val redirectProbe = verifier.verify(null, "${server.baseUrl}/redirect-start")
            assertTrue(redirectProbe is ConnectivityCheckResult.CaptivePortalDetected)

            // 2. Session expiration
            server.isAuthenticated = true
            assertTrue(verifier.verify(null, server.probeUrl) is ConnectivityCheckResult.Online)
            server.isAuthenticated = false
            assertTrue(verifier.verify(null, server.probeUrl) is ConnectivityCheckResult.CaptivePortalDetected)

            // 3. Server error -> OfflineOrDnsFailure / error
            server.scenario = LocalMockPortalServer.Scenario.SERVER_ERROR
            val errorProbe = verifier.verify(null, server.probeUrl)
            assertTrue(errorProbe is ConnectivityCheckResult.OfflineOrDnsFailure)

            // 4. Unsupported layout
            server.scenario = LocalMockPortalServer.Scenario.UNSUPPORTED_LAYOUT
            val unsupportedAuth = strategy.authenticate(
                PortalAuthRequest(
                    network = null,
                    portalUrl = server.loginUrl,
                    configuration = testConfig(server),
                    username = "student1",
                    password = "campuspass",
                    probeUrl = server.probeUrl
                )
            )
            assertTrue(unsupportedAuth !is AuthenticationResult.Success)

            // 5. Delayed response timeout
            server.scenario = LocalMockPortalServer.Scenario.NORMAL
            server.delayMs = 500L
            val timedOut = verifier.verify(null, server.probeUrl, timeoutMs = 100)
            assertTrue(timedOut is ConnectivityCheckResult.OfflineOrDnsFailure)
        }
    }
}
