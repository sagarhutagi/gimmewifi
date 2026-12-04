package com.campusconnect.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.campusconnect.data.entities.CollegeProfileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface CollegeProfileDao {
    @Query("SELECT * FROM college_profiles ORDER BY isActive DESC, createdAt ASC")
    fun observeAll(): Flow<List<CollegeProfileEntity>>

    @Query("SELECT * FROM college_profiles WHERE isActive = 1 LIMIT 1")
    fun observeActiveProfile(): Flow<CollegeProfileEntity?>

    @Query("SELECT * FROM college_profiles WHERE isActive = 1 LIMIT 1")
    suspend fun getActiveProfile(): CollegeProfileEntity?

    @Query("SELECT * FROM college_profiles WHERE id = :id")
    suspend fun getById(id: Long): CollegeProfileEntity?

    @Query("SELECT * FROM college_profiles")
    suspend fun getAll(): List<CollegeProfileEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(profile: CollegeProfileEntity): Long

    @Update
    suspend fun update(profile: CollegeProfileEntity)

    @Delete
    suspend fun delete(profile: CollegeProfileEntity)

    @Query("DELETE FROM college_profiles WHERE id = :profileId")
    suspend fun deleteById(profileId: Long)

    @Query("UPDATE college_profiles SET isActive = CASE WHEN id = :profileId THEN 1 ELSE 0 END, updatedAt = :nowMs")
    suspend fun setActiveProfile(profileId: Long, nowMs: Long)

    @Query("UPDATE college_profiles SET portalConfigId = :portalConfigId, updatedAt = :nowMs WHERE id = :profileId")
    suspend fun linkPortalConfig(profileId: Long, portalConfigId: Long?, nowMs: Long)

    @Query("UPDATE college_profiles SET defaultAccountId = :accountId, updatedAt = :nowMs WHERE id = :profileId")
    suspend fun setDefaultAccount(profileId: Long, accountId: Long?, nowMs: Long)

    @Query("UPDATE college_profiles SET isEnabled = :enabled, updatedAt = :nowMs WHERE id = :profileId")
    suspend fun setEnabled(profileId: Long, enabled: Boolean, nowMs: Long)

    @Query("UPDATE college_profiles SET autoLoginEnabled = :enabled, updatedAt = :nowMs WHERE id = :profileId")
    suspend fun setAutoLoginEnabled(profileId: Long, enabled: Boolean, nowMs: Long)

    @Transaction
    suspend fun insertAndActivate(profile: CollegeProfileEntity, nowMs: Long): Long {
        val id = insert(profile.copy(isActive = true, createdAt = nowMs, updatedAt = nowMs))
        setActiveProfile(id, nowMs)
        return id
    }
}
