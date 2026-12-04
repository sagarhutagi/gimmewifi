package com.campusconnect.domain.repositories

import com.campusconnect.domain.models.WifiNetwork
import kotlinx.coroutines.flow.Flow

interface WifiNetworkRepository {
    fun observeNetworksForProfile(profileId: Long): Flow<List<WifiNetwork>>
    fun observeAllNetworks(): Flow<List<WifiNetwork>>
    suspend fun getNetworksForProfile(profileId: Long): List<WifiNetwork>
    suspend fun getAllEnabledNetworks(): List<WifiNetwork>
    suspend fun addNetwork(profileId: Long, ssid: String): Long
    suspend fun setNetworkEnabled(networkId: Long, enabled: Boolean)
    suspend fun removeNetwork(networkId: Long)
    suspend fun recordConnection(networkId: Long, bssid: String?, timestampMs: Long)
}
