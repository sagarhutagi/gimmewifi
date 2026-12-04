package com.campusconnect.network.captiveportal

import android.net.Network
import com.campusconnect.domain.models.NetworkObservation
import kotlinx.coroutines.flow.StateFlow

interface CaptivePortalDetector {
    val observation: StateFlow<NetworkObservation>
    fun startMonitoring()
    fun stopMonitoring()
    fun refreshCurrentState()
    fun bindProcessToNetwork(network: Network?): Boolean
    fun reportNetworkConnectivity(network: Network, hasConnectivity: Boolean)
}
