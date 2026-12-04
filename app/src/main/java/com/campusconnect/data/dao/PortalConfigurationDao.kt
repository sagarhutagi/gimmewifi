package com.campusconnect.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.campusconnect.data.entities.PortalConfigurationEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PortalConfigurationDao {
    @Query("SELECT * FROM portal_configurations WHERE id = :id")
    fun observeById(id: Long): Flow<PortalConfigurationEntity?>

    @Query("SELECT * FROM portal_configurations WHERE id = :id")
    suspend fun getById(id: Long): PortalConfigurationEntity?

    @Query("SELECT * FROM portal_configurations ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<PortalConfigurationEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(config: PortalConfigurationEntity): Long

    @Update
    suspend fun update(config: PortalConfigurationEntity)

    @Query("DELETE FROM portal_configurations WHERE id = :id")
    suspend fun deleteById(id: Long)
}
