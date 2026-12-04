package com.campusconnect.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.campusconnect.data.entities.WifiNetworkEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface WifiNetworkDao {
    @Query("SELECT * FROM wifi_networks WHERE profileId = :profileId ORDER BY ssid ASC")
    fun observeByProfile(profileId: Long): Flow<List<WifiNetworkEntity>>

    @Query("SELECT * FROM wifi_networks ORDER BY ssid ASC")
    fun observeAll(): Flow<List<WifiNetworkEntity>>

    @Query("SELECT * FROM wifi_networks WHERE profileId = :profileId")
    suspend fun getByProfile(profileId: Long): List<WifiNetworkEntity>

    @Query("SELECT * FROM wifi_networks WHERE isEnabled = 1")
    suspend fun getAllEnabled(): List<WifiNetworkEntity>

    @Query("SELECT * FROM wifi_networks WHERE id = :id")
    suspend fun getById(id: Long): WifiNetworkEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(network: WifiNetworkEntity): Long

    @Update
    suspend fun update(network: WifiNetworkEntity)

    @Query("DELETE FROM wifi_networks WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE wifi_networks SET isEnabled = :enabled WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean)

    @Query("UPDATE wifi_networks SET lastBssid = :bssid, lastConnectedAt = :connectedAt WHERE id = :id")
    suspend fun updateLastConnected(id: Long, bssid: String?, connectedAt: Long)
}
