package com.campusconnect.network.captiveportal

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import com.campusconnect.domain.models.NetworkObservation
import com.campusconnect.domain.models.SsidAvailability
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class AndroidCaptivePortalDetector @Inject constructor(
    @ApplicationContext private val context: Context
) : CaptivePortalDetector {

    private val connectivityManager: ConnectivityManager by lazy {
        context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    }

    private val _observation = MutableStateFlow<NetworkObservation>(NetworkObservation.Disconnected)
    override val observation: StateFlow<NetworkObservation> = _observation.asStateFlow()

    @Volatile
    private var isRegistered = false

    @Volatile
    private var currentWifiNetwork: Network? = null

    private val wifiCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            currentWifiNetwork = network
            updateFromNetwork(network)
        }

        override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities
        ) {
            currentWifiNetwork = network
            updateObservation(network, networkCapabilities)
        }

        override fun onLost(network: Network) {
            if (currentWifiNetwork == network) {
                currentWifiNetwork = null
                _observation.value = NetworkObservation.Disconnected
            }
        }
    }

    @Synchronized
    override fun startMonitoring() {
        if (isRegistered) return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            connectivityManager.registerNetworkCallback(request, wifiCallback)
            isRegistered = true
        }
        refreshCurrentState()
    }

    @Synchronized
    override fun stopMonitoring() {
        if (!isRegistered) return
        runCatching {
            connectivityManager.unregisterNetworkCallback(wifiCallback)
        }
        isRegistered = false
    }

    @Suppress("DEPRECATION")
    override fun refreshCurrentState() {
        val wifiNet = connectivityManager.allNetworks.firstOrNull { net ->
            connectivityManager.getNetworkCapabilities(net)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        }
        if (wifiNet == null) {
            currentWifiNetwork = null
            _observation.value = NetworkObservation.Disconnected
        } else {
            currentWifiNetwork = wifiNet
            updateFromNetwork(wifiNet)
        }
    }

    override fun bindProcessToNetwork(network: Network?): Boolean {
        return runCatching {
            connectivityManager.bindProcessToNetwork(network)
        }.getOrDefault(false)
    }

    override fun reportNetworkConnectivity(network: Network, hasConnectivity: Boolean) {
        runCatching {
            connectivityManager.reportNetworkConnectivity(network, hasConnectivity)
        }
    }

    private fun updateFromNetwork(network: Network) {
        val caps = runCatching { connectivityManager.getNetworkCapabilities(network) }.getOrNull()
        updateObservation(network, caps)
    }

    private fun updateObservation(
        network: Network,
        capabilities: NetworkCapabilities?
    ) {
        if (capabilities == null || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            _observation.value = NetworkObservation.Disconnected
            return
        }
        val hasInternet = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        val isValidated = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        val hasCaptivePortal = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_CAPTIVE_PORTAL)

        _observation.value = NetworkObservation.WifiConnected(
            network = network,
            networkHandle = network.networkHandle,
            ssidAvailability = SsidAvailability.NotConnected,
            hasInternetCapability = hasInternet,
            isValidated = isValidated,
            hasCaptivePortalCapability = hasCaptivePortal,
            captivePortalApiUrl = null
        )
    }
}
