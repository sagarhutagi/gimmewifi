package com.campusconnect.domain.models

import android.net.Network

sealed class SsidAvailability {
    data class Available(val ssid: String, val bssid: String?) : SsidAvailability()
    data object RedactedMissingLocationPermission : SsidAvailability()
    data object LocationServicesDisabled : SsidAvailability()
    data object RedactedUnknown : SsidAvailability()
    data object NotConnected : SsidAvailability()
}

sealed class NetworkObservation {
    data object Disconnected : NetworkObservation()

    data class WifiConnected(
        val network: Network,
        val networkHandle: Long,
        val ssidAvailability: SsidAvailability,
        val hasInternetCapability: Boolean,
        val isValidated: Boolean,
        val hasCaptivePortalCapability: Boolean,
        val captivePortalApiUrl: String?
    ) : NetworkObservation() {
        val ssid: String?
            get() = (ssidAvailability as? SsidAvailability.Available)?.ssid

        val bssid: String?
            get() = (ssidAvailability as? SsidAvailability.Available)?.bssid
    }
}

sealed class ConnectivityCheckResult {
    data object Online : ConnectivityCheckResult()
    data class CaptivePortalDetected(val redirectLocation: String?) : ConnectivityCheckResult()
    data class OfflineOrDnsFailure(val reason: String, val isDnsError: Boolean) : ConnectivityCheckResult()
}
