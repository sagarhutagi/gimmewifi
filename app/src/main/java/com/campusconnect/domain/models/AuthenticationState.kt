package com.campusconnect.domain.models

enum class ConnectionPhase {
    DISCONNECTED,
    CONNECTING,
    NETWORK_DETECTED,
    CHECKING_CONNECTIVITY,
    CAPTIVE_PORTAL_DETECTED,
    AUTHENTICATING,
    VERIFYING_CONNECTION,
    CONNECTED,
    AUTHENTICATION_FAILED,
    RETRY_WAITING
}

enum class DashboardVisualStatus {
    CONNECTED,
    AUTHENTICATING,
    LOGIN_REQUIRED,
    DISCONNECTED,
    AUTHENTICATION_FAILED
}

data class AuthenticationState(
    val phase: ConnectionPhase = ConnectionPhase.DISCONNECTED,
    val ssid: String? = null,
    val bssid: String? = null,
    val profileId: Long? = null,
    val profileName: String? = null,
    val activeAccountId: Long? = null,
    val activeAccountName: String? = null,
    val sessionStartedAtMs: Long? = null,
    val lastSuccessAtMs: Long? = null,
    val portalUrl: String? = null,
    val statusMessage: String = "Not connected to a campus Wi-Fi network",
    val lastFailure: AuthenticationResult? = null,
    val requiresManualIntervention: Boolean = false,
    val retryAtMs: Long? = null,
    val retryAttempt: Int = 0,
    val ssidAvailability: SsidAvailability = SsidAvailability.NotConnected
) {
    val visualStatus: DashboardVisualStatus
        get() = when (phase) {
            ConnectionPhase.DISCONNECTED -> DashboardVisualStatus.DISCONNECTED
            ConnectionPhase.CONNECTING,
            ConnectionPhase.NETWORK_DETECTED,
            ConnectionPhase.CHECKING_CONNECTIVITY,
            ConnectionPhase.AUTHENTICATING,
            ConnectionPhase.VERIFYING_CONNECTION -> DashboardVisualStatus.AUTHENTICATING
            ConnectionPhase.CAPTIVE_PORTAL_DETECTED -> DashboardVisualStatus.LOGIN_REQUIRED
            ConnectionPhase.CONNECTED -> DashboardVisualStatus.CONNECTED
            ConnectionPhase.AUTHENTICATION_FAILED,
            ConnectionPhase.RETRY_WAITING -> {
                if (requiresManualIntervention) DashboardVisualStatus.LOGIN_REQUIRED
                else DashboardVisualStatus.AUTHENTICATION_FAILED
            }
        }
}
