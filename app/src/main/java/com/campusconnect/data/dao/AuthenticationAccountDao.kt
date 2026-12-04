package com.campusconnect.data.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.campusconnect.data.entities.AuthenticationAccountEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AuthenticationAccountDao {
    @Query("SELECT * FROM authentication_accounts WHERE profileId = :profileId ORDER BY priority ASC, createdAt ASC")
    fun observeByProfile(profileId: Long): Flow<List<AuthenticationAccountEntity>>

    @Query("SELECT * FROM authentication_accounts WHERE profileId = :profileId ORDER BY priority ASC, createdAt ASC")
    suspend fun getByProfile(profileId: Long): List<AuthenticationAccountEntity>

    @Query("SELECT * FROM authentication_accounts WHERE id = :id")
    suspend fun getById(id: Long): AuthenticationAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(account: AuthenticationAccountEntity): Long

    @Update
    suspend fun update(account: AuthenticationAccountEntity)

    @Query("DELETE FROM authentication_accounts WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("DELETE FROM authentication_accounts")
    suspend fun deleteAll()

    @Query("UPDATE authentication_accounts SET isEnabled = :enabled, updatedAt = :nowMs WHERE id = :id")
    suspend fun setEnabled(id: Long, enabled: Boolean, nowMs: Long)

    @Query("UPDATE authentication_accounts SET priority = :priority, updatedAt = :nowMs WHERE id = :id")
    suspend fun updatePriority(id: Long, priority: Int, nowMs: Long)

    @Query(
        """
        UPDATE authentication_accounts 
        SET lastSuccessAt = :timestampMs, 
            successCount = successCount + 1, 
            consecutiveFailures = 0, 
            cooldownUntilMs = 0,
            updatedAt = :timestampMs
        WHERE id = :id
        """
    )
    suspend fun recordSuccess(id: Long, timestampMs: Long)

    @Query(
        """
        UPDATE authentication_accounts 
        SET failureCount = failureCount + 1, 
            consecutiveFailures = consecutiveFailures + 1, 
            cooldownUntilMs = :cooldownUntilMs,
            updatedAt = :nowMs
        WHERE id = :id
        """
    )
    suspend fun recordFailure(id: Long, cooldownUntilMs: Long, nowMs: Long)
}
