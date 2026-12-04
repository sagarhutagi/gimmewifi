package com.campusconnect.domain.repositories

import com.campusconnect.domain.models.CollegeProfile
import kotlinx.coroutines.flow.Flow

interface CollegeProfileRepository {
    fun observeAllProfiles(): Flow<List<CollegeProfile>>
    fun observeActiveProfile(): Flow<CollegeProfile?>
    suspend fun getActiveProfile(): CollegeProfile?
    suspend fun getProfileById(id: Long): CollegeProfile?
    suspend fun createProfile(name: String, autoLoginEnabled: Boolean = true): Long
    suspend fun updateProfileName(profileId: Long, name: String)
    suspend fun setProfileEnabled(profileId: Long, enabled: Boolean)
    suspend fun setActiveProfile(profileId: Long)
    suspend fun setAutoLoginEnabled(profileId: Long, enabled: Boolean)
    suspend fun setDefaultAccount(profileId: Long, accountId: Long?)
    suspend fun linkPortalConfiguration(profileId: Long, portalConfigId: Long?)
    suspend fun deleteProfile(profileId: Long)
}
