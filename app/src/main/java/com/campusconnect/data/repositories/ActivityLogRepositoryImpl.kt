package com.campusconnect.data.repositories

import com.campusconnect.data.dao.ActivityLogDao
import com.campusconnect.data.database.JsonSerialization
import com.campusconnect.data.entities.ActivityLogEntity
import com.campusconnect.domain.models.ActivityEvent
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.utils.LogSanitizer
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ActivityLogRepositoryImpl @Inject constructor(
    private val activityLogDao: ActivityLogDao
) : ActivityLogRepository {

    override fun observeRecent(limit: Int): Flow<List<ActivityEvent>> =
        activityLogDao.observeRecent(limit).map { list -> list.map { it.toDomain() } }

    override fun observeAll(): Flow<List<ActivityEvent>> =
        activityLogDao.observeAll().map { list -> list.map { it.toDomain() } }

    override suspend fun getAll(): List<ActivityEvent> =
        activityLogDao.getAll().map { it.toDomain() }

    override suspend fun log(event: ActivityEvent): Long {
        val sanitizedDescription = LogSanitizer.sanitizeText(event.description)
        val sanitizedMetadata = LogSanitizer.sanitizeMetadata(event.metadata)
        val id = activityLogDao.insert(
            ActivityLogEntity(
                profileId = event.profileId,
                eventType = event.eventType.name,
                ssid = event.ssid,
                bssid = event.bssid,
                accountId = event.accountId,
                accountDisplayName = event.accountDisplayName,
                result = event.result.name,
                title = event.title,
                description = sanitizedDescription,
                metadataJson = JsonSerialization.encodeStringMap(sanitizedMetadata),
                timestamp = event.timestamp
            )
        )
        activityLogDao.trimToMaxRows(MAX_ACTIVITY_HISTORY_ROWS)
        return id
    }

    companion object {
        const val MAX_ACTIVITY_HISTORY_ROWS = 100
    }

    override suspend fun clearAll() {
        activityLogDao.clearAll()
    }

    override suspend fun pruneOlderThan(cutoffTimestampMs: Long): Int =
        activityLogDao.deleteOlderThan(cutoffTimestampMs)
}
