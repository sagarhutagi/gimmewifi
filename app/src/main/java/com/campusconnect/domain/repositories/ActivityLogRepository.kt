package com.campusconnect.domain.repositories

import com.campusconnect.domain.models.ActivityEvent
import kotlinx.coroutines.flow.Flow

interface ActivityLogRepository {
    fun observeRecent(limit: Int = 5): Flow<List<ActivityEvent>>
    fun observeAll(): Flow<List<ActivityEvent>>
    suspend fun getAll(): List<ActivityEvent>
    suspend fun log(event: ActivityEvent): Long
    suspend fun clearAll()
    suspend fun pruneOlderThan(cutoffTimestampMs: Long): Int
}
