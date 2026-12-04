package com.campusconnect.domain.models

sealed class AuthenticationResult {
    data class Success(
        val message: String = "Authenticated and internet connectivity verified"
    ) : AuthenticationResult()

    data class InvalidCredentials(
        val reason: String
    ) : AuthenticationResult()

    data class PortalUnavailable(
        val reason: String
    ) : AuthenticationResult()

    data class NetworkError(
        val reason: String,
        val isDnsFailure: Boolean = false
    ) : AuthenticationResult()

    data class Timeout(
        val reason: String
    ) : AuthenticationResult()

    data class SessionAlreadyActive(
        val reason: String = "An active portal session already exists"
    ) : AuthenticationResult()

    data class UnsupportedPortal(
        val reason: String,
        val portalUrl: String? = null
    ) : AuthenticationResult()

    data class UnknownError(
        val reason: String
    ) : AuthenticationResult()

    val isEligibleForAccountFallback: Boolean
        get() = this is InvalidCredentials

    val isRetryableOnSameAccount: Boolean
        get() = this is PortalUnavailable || this is NetworkError || this is Timeout
}
