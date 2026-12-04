package com.campusconnect.data.repositories

import com.campusconnect.data.preferences.AppPreferencesDataStore
import com.campusconnect.domain.models.AppSettings
import com.campusconnect.domain.repositories.SettingsRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class SettingsRepositoryImpl @Inject constructor(
    private val dataStore: AppPreferencesDataStore
) : SettingsRepository {

    override val settings: Flow<AppSettings> = dataStore.settingsFlow

    override suspend fun getSnapshot(): AppSettings = dataStore.settingsFlow.first()

    override suspend fun update(transform: (AppSettings) -> AppSettings) {
        dataStore.update(transform)
    }
}
