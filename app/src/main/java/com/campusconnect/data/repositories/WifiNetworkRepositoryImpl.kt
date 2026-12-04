package com.campusconnect.data.repositories

import com.campusconnect.data.dao.WifiNetworkDao
import com.campusconnect.data.entities.WifiNetworkEntity
import com.campusconnect.domain.models.WifiNetwork
import com.campusconnect.domain.repositories.WifiNetworkRepository
import com.campusconnect.utils.SsidNormalizer
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WifiNetworkRepositoryImpl @Inject constructor(
    private val wifiNetworkDao: WifiNetworkDao,
    private val timeProvider: TimeProvider
) : WifiNetworkRepository {

    override fun observeNetworksForProfile(profileId: Long): Flow<List<WifiNetwork>> =
        wifiNetworkDao.observeByProfile(profileId).map { list -> list.map { it.toDomain() } }

    override fun observeAllNetworks(): Flow<List<WifiNetwork>> =
        wifiNetworkDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getNetworksForProfile(profileId: Long): List<WifiNetwork> =
        wifiNetworkDao.getByProfile(profileId).map { it.toDomain() }

    override suspend fun getAllEnabledNetworks(): List<WifiNetwork> =
        wifiNetworkDao.getAllEnabled().map { it.toDomain() }

    override suspend fun addNetwork(profileId: Long, ssid: String): Long {
        val normalized = SsidNormalizer.normalize(ssid)
            ?: throw IllegalArgumentException("SSID cannot be empty or redacted")
        val existing = wifiNetworkDao.getByProfile(profileId)
            .firstOrNull { it.ssid == normalized }
        if (existing != null) {
            if (!existing.isEnabled) {
                wifiNetworkDao.setEnabled(existing.id, true)
            }
            return existing.id
        }
        return wifiNetworkDao.insert(
            WifiNetworkEntity(
                profileId = profileId,
                ssid = normalized,
                isEnabled = true,
                createdAt = timeProvider.nowMs()
            )
        )
    }

    override suspend fun setNetworkEnabled(networkId: Long, enabled: Boolean) {
        wifiNetworkDao.setEnabled(networkId, enabled)
    }

    override suspend fun removeNetwork(networkId: Long) {
        wifiNetworkDao.deleteById(networkId)
    }

    override suspend fun recordConnection(networkId: Long, bssid: String?, timestampMs: Long) {
        wifiNetworkDao.updateLastConnected(networkId, bssid, timestampMs)
    }
}
