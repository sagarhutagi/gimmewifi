package com.campusconnect.data.repositories

import androidx.room.withTransaction
import com.campusconnect.data.dao.CollegeProfileDao
import com.campusconnect.data.dao.PortalConfigurationDao
import com.campusconnect.data.database.CampusConnectDatabase
import com.campusconnect.domain.models.PortalConfiguration
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PortalConfigurationRepositoryImpl @Inject constructor(
    private val database: CampusConnectDatabase,
    private val portalDao: PortalConfigurationDao,
    private val profileDao: CollegeProfileDao,
    private val timeProvider: TimeProvider
) : PortalConfigurationRepository {

    override fun observeById(id: Long): Flow<PortalConfiguration?> =
        portalDao.observeById(id).map { it?.toDomain() }

    override suspend fun getById(id: Long): PortalConfiguration? =
        portalDao.getById(id)?.toDomain()

    override suspend fun saveForProfile(profileId: Long, config: PortalConfiguration): Long {
        val now = timeProvider.nowMs()
        return database.withTransaction {
            val savedId = portalDao.insert(config.toEntity(now))
            profileDao.linkPortalConfig(profileId, savedId, now)
            savedId
        }
    }

    override suspend fun update(config: PortalConfiguration) {
        portalDao.update(config.toEntity(timeProvider.nowMs()))
    }

    override suspend fun deleteById(id: Long) {
        portalDao.deleteById(id)
    }
}
