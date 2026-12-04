package com.campusconnect.network.authentication

import android.net.Network
import com.campusconnect.domain.models.AuthenticationResult
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.models.PortalHttpMethod

data class PortalAuthRequest(
    val network: Network?,
    val portalUrl: String,
    val configuration: PortalConfiguration,
    val username: String,
    val password: String,
    val probeUrl: String
)

interface PortalAuthenticationStrategy {
    fun supports(method: PortalHttpMethod): Boolean
    suspend fun authenticate(request: PortalAuthRequest): AuthenticationResult
}
