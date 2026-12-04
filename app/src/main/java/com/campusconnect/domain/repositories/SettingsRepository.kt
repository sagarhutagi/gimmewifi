package com.campusconnect.domain.repositories

import com.campusconnect.domain.models.AppSettings
import kotlinx.coroutines.flow.Flow

interface SettingsRepository {
    val settings: Flow<AppSettings>
    suspend fun getSnapshot(): AppSettings
    suspend fun update(transform: (AppSettings) -> AppSettings)
}
