package com.campusconnect.service.workers

import android.content.Context
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.utils.TimeProvider
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import java.util.concurrent.TimeUnit

@HiltWorker
class LogRetentionWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val activityLogRepository: ActivityLogRepository,
    private val settingsRepository: SettingsRepository,
    private val timeProvider: TimeProvider
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val settings = settingsRepository.getSnapshot()
        val cutoffMs = timeProvider.nowMs() - TimeUnit.DAYS.toMillis(settings.activityRetentionDays.toLong())
        activityLogRepository.pruneOlderThan(cutoffMs)
        return Result.success()
    }
}
