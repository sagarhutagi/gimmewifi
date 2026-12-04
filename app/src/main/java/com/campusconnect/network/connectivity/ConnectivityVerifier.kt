package com.campusconnect.network.connectivity

import android.net.Network
import com.campusconnect.domain.models.ConnectivityCheckResult

interface ConnectivityVerifier {
    suspend fun verify(
        network: Network?,
        probeUrl: String,
        timeoutMs: Int = 8_000
    ): ConnectivityCheckResult
}
