package com.campusconnect.network.captiveportal

import com.campusconnect.domain.models.ConnectivityCheckResult
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.network.connectivity.ConnectivityVerifier
import javax.inject.Inject
import javax.inject.Singleton

data class DiscoveredPortal(
    val targetUrl: String,
    val discoveredVia: String
)

interface PortalDiscoveryService {
    suspend fun discoverPortalUrl(
        observation: NetworkObservation.WifiConnected,
        config: PortalConfiguration,
        probeUrl: String
    ): DiscoveredPortal?
}

@Singleton
class DefaultPortalDiscoveryService @Inject constructor(
    private val connectivityVerifier: ConnectivityVerifier
) : PortalDiscoveryService {

    override suspend fun discoverPortalUrl(
        observation: NetworkObservation.WifiConnected,
        config: PortalConfiguration,
        probeUrl: String
    ): DiscoveredPortal? {
        // 1. Explicit login URL or portal URL configured by the user takes priority
        val configuredUrl = config.loginUrl?.takeIf { it.isNotBlank() }
            ?: config.portalUrl.takeIf { it.isNotBlank() }

        if (configuredUrl != null) {
            return DiscoveredPortal(targetUrl = configuredUrl, discoveredVia = "configured_portal")
        }

        // 2. Android 11+ RFC 8908 Captive Portal API URL if provided by DHCP/RA
        observation.captivePortalApiUrl?.takeIf { it.isNotBlank() }?.let { apiUrl ->
            return DiscoveredPortal(targetUrl = apiUrl, discoveredVia = "rfc8908_link_properties")
        }

        // 3. Fallback: probe connectivity endpoint for HTTP 30x Location redirect
        val checkUrl = config.connectivityCheckUrl?.takeIf { it.isNotBlank() } ?: probeUrl
        val probe = connectivityVerifier.verify(observation.network, checkUrl)
        if (probe is ConnectivityCheckResult.CaptivePortalDetected && !probe.redirectLocation.isNullOrBlank()) {
            return DiscoveredPortal(
                targetUrl = probe.redirectLocation,
                discoveredVia = "http_probe_redirect"
            )
        }
        return null
    }
}
