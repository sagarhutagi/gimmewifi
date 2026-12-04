package com.campusconnect.data.repositories

import androidx.room.withTransaction
import com.campusconnect.data.dao.CollegeProfileDao
import com.campusconnect.data.database.CampusConnectDatabase
import com.campusconnect.data.entities.CollegeProfileEntity
import com.campusconnect.domain.models.CollegeProfile
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.utils.TimeProvider
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class CollegeProfileRepositoryImpl @Inject constructor(
    private val database: CampusConnectDatabase,
    private val profileDao: CollegeProfileDao,
    private val timeProvider: TimeProvider
) : CollegeProfileRepository {

    override fun observeAllProfiles(): Flow<List<CollegeProfile>> =
        profileDao.observeAll().map { list -> list.map { it.toDomain() } }

    override fun observeActiveProfile(): Flow<CollegeProfile?> =
        profileDao.observeActiveProfile().map { it?.toDomain() }

    override suspend fun getActiveProfile(): CollegeProfile? =
        profileDao.getActiveProfile()?.toDomain()

    override suspend fun getProfileById(id: Long): CollegeProfile? =
        profileDao.getById(id)?.toDomain()

    override suspend fun createProfile(name: String, autoLoginEnabled: Boolean): Long {
        val now = timeProvider.nowMs()
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "College profile name cannot be blank" }
        return profileDao.insertAndActivate(
            CollegeProfileEntity(
                name = trimmed,
                isEnabled = true,
                isActive = true,
                autoLoginEnabled = autoLoginEnabled,
                createdAt = now,
                updatedAt = now
            ),
            now
        )
    }

    override suspend fun updateProfileName(profileId: Long, name: String) {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "College profile name cannot be blank" }
        val existing = profileDao.getById(profileId) ?: return
        profileDao.update(existing.copy(name = trimmed, updatedAt = timeProvider.nowMs()))
    }

    override suspend fun setProfileEnabled(profileId: Long, enabled: Boolean) {
        profileDao.setEnabled(profileId, enabled, timeProvider.nowMs())
    }

    override suspend fun setActiveProfile(profileId: Long) {
        profileDao.setActiveProfile(profileId, timeProvider.nowMs())
    }

    override suspend fun setAutoLoginEnabled(profileId: Long, enabled: Boolean) {
        profileDao.setAutoLoginEnabled(profileId, enabled, timeProvider.nowMs())
    }

    override suspend fun setDefaultAccount(profileId: Long, accountId: Long?) {
        profileDao.setDefaultAccount(profileId, accountId, timeProvider.nowMs())
    }

    override suspend fun linkPortalConfiguration(profileId: Long, portalConfigId: Long?) {
        profileDao.linkPortalConfig(profileId, portalConfigId, timeProvider.nowMs())
    }

    override suspend fun deleteProfile(profileId: Long) {
        database.withTransaction {
            val target = profileDao.getById(profileId) ?: return@withTransaction
            profileDao.deleteById(profileId)
            if (target.isActive) {
                val remaining = profileDao.getAll().firstOrNull()
                if (remaining != null) {
                    profileDao.setActiveProfile(remaining.id, timeProvider.nowMs())
                }
            }
        }
    }
}
