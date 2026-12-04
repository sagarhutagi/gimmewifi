package com.campusconnect.domain.repositories

import com.campusconnect.domain.models.PortalConfiguration
import kotlinx.coroutines.flow.Flow

interface PortalConfigurationRepository {
    fun observeById(id: Long): Flow<PortalConfiguration?>
    suspend fun getById(id: Long): PortalConfiguration?
    suspend fun saveForProfile(profileId: Long, config: PortalConfiguration): Long
    suspend fun update(config: PortalConfiguration)
    suspend fun deleteById(id: Long)
}
