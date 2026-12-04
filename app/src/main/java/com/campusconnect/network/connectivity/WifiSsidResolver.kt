package com.campusconnect.network.connectivity

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.campusconnect.domain.models.SsidAvailability
import com.campusconnect.utils.SsidNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WifiSsidResolver @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val wifiManager: WifiManager? by lazy {
        context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    }

    private val locationManager: LocationManager? by lazy {
        context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
    }

    fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

    fun isLocationEnabled(): Boolean {
        val lm = locationManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            lm.isLocationEnabled
        } else {
            @Suppress("DEPRECATION")
            lm.isProviderEnabled(LocationManager.GPS_PROVIDER) ||
                lm.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
        }
    }

    fun resolveFromCapabilities(capabilities: NetworkCapabilities?): SsidAvailability {
        if (capabilities == null || !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
            return SsidAvailability.NotConnected
        }

        if (!hasLocationPermission()) {
            return SsidAvailability.RedactedMissingLocationPermission
        }
        if (!isLocationEnabled()) {
            return SsidAvailability.LocationServicesDisabled
        }

        val transportWifiInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            capabilities.transportInfo as? WifiInfo
        } else {
            null
        }

        val wifiInfo = transportWifiInfo ?: getLegacyConnectionInfo()
        val normalizedSsid = SsidNormalizer.normalize(wifiInfo?.ssid)
        val bssid = wifiInfo?.bssid?.takeIf {
            it.isNotBlank() && it != "02:00:00:00:00:00"
        }

        return if (normalizedSsid != null) {
            SsidAvailability.Available(ssid = normalizedSsid, bssid = bssid)
        } else {
            SsidAvailability.RedactedUnknown
        }
    }

    @Suppress("DEPRECATION")
    fun resolveCurrentConnectedWifi(connectivityManager: ConnectivityManager): SsidAvailability {
        val activeWifiNetwork = connectivityManager.allNetworks.firstOrNull { net ->
            connectivityManager.getNetworkCapabilities(net)
                ?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
        } ?: return SsidAvailability.NotConnected

        return resolveFromCapabilities(connectivityManager.getNetworkCapabilities(activeWifiNetwork))
    }

    @Suppress("DEPRECATION")
    private fun getLegacyConnectionInfo(): WifiInfo? {
        return runCatching { wifiManager?.connectionInfo }.getOrNull()
    }
}
