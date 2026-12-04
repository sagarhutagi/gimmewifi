package com.campusconnect.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.AppSettings
import com.campusconnect.domain.models.ThemeMode
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import javax.inject.Inject
import javax.inject.Singleton

private val Context.campusConnectDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "campus_connect_settings"
)

@Singleton
class AppPreferencesDataStore @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val AUTO_LOGIN_ENABLED = booleanPreferencesKey("auto_login_enabled")
        val ACCOUNT_SELECTION_MODE = stringPreferencesKey("account_selection_mode")
        val RETRY_LIMIT = intPreferencesKey("retry_limit")
        val RETRY_COOLDOWN_SECONDS = intPreferencesKey("retry_cooldown_seconds")
        val NOTIFY_ON_DETECTION = booleanPreferencesKey("notify_on_detection")
        val NOTIFY_ON_IN_PROGRESS = booleanPreferencesKey("notify_on_in_progress")
        val NOTIFY_ON_SUCCESS = booleanPreferencesKey("notify_on_success")
        val NOTIFY_ON_FAILURE = booleanPreferencesKey("notify_on_failure")
        val NOTIFY_ON_MANUAL_REQUIRED = booleanPreferencesKey("notify_on_manual_required")
        val ACTIVITY_RETENTION_DAYS = intPreferencesKey("activity_retention_days")
        val PAUSE_AUTOMATION_UNTIL_MS = longPreferencesKey("pause_automation_until_ms")
        val CONNECTIVITY_PROBE_URL = stringPreferencesKey("connectivity_probe_url")
        val PERSISTENT_MONITORING_ENABLED = booleanPreferencesKey("persistent_monitoring_enabled")
        val MUTE_ALL_NOTIFICATIONS = booleanPreferencesKey("mute_all_notifications")
        val BIOMETRIC_LOCK_ENABLED = booleanPreferencesKey("biometric_lock_enabled")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val settingsFlow: Flow<AppSettings> = context.campusConnectDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(emptyPreferences())
            } else {
                throw exception
            }
        }
        .map { prefs ->
            AppSettings(
                autoLoginEnabled = prefs[Keys.AUTO_LOGIN_ENABLED] ?: true,
                accountSelectionMode = prefs[Keys.ACCOUNT_SELECTION_MODE]
                    ?.let { runCatching { AccountSelectionMode.valueOf(it) }.getOrNull() }
                    ?: AccountSelectionMode.SMART_FALLBACK,
                retryLimit = (prefs[Keys.RETRY_LIMIT] ?: 3).coerceIn(1, 10),
                retryCooldownSeconds = (prefs[Keys.RETRY_COOLDOWN_SECONDS] ?: 30).coerceIn(5, 3600),
                notifyOnDetection = prefs[Keys.NOTIFY_ON_DETECTION] ?: false,
                notifyOnInProgress = prefs[Keys.NOTIFY_ON_IN_PROGRESS] ?: false,
                notifyOnSuccess = prefs[Keys.NOTIFY_ON_SUCCESS] ?: true,
                notifyOnFailure = prefs[Keys.NOTIFY_ON_FAILURE] ?: true,
                notifyOnManualRequired = prefs[Keys.NOTIFY_ON_MANUAL_REQUIRED] ?: true,
                activityRetentionDays = (prefs[Keys.ACTIVITY_RETENTION_DAYS] ?: 30).coerceIn(1, 365),
                pauseAutomationUntilMs = prefs[Keys.PAUSE_AUTOMATION_UNTIL_MS] ?: 0L,
                connectivityProbeUrl = prefs[Keys.CONNECTIVITY_PROBE_URL]
                    ?: AppSettings.DEFAULT_CONNECTIVITY_PROBE_URL,
                persistentMonitoringEnabled = prefs[Keys.PERSISTENT_MONITORING_ENABLED] ?: false,
                muteAllNotifications = prefs[Keys.MUTE_ALL_NOTIFICATIONS] ?: false,
                biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK
            )
        }

    suspend fun update(transform: (AppSettings) -> AppSettings) {
        context.campusConnectDataStore.edit { prefs ->
            val current = AppSettings(
                autoLoginEnabled = prefs[Keys.AUTO_LOGIN_ENABLED] ?: true,
                accountSelectionMode = prefs[Keys.ACCOUNT_SELECTION_MODE]
                    ?.let { runCatching { AccountSelectionMode.valueOf(it) }.getOrNull() }
                    ?: AccountSelectionMode.SMART_FALLBACK,
                retryLimit = prefs[Keys.RETRY_LIMIT] ?: 3,
                retryCooldownSeconds = prefs[Keys.RETRY_COOLDOWN_SECONDS] ?: 30,
                notifyOnDetection = prefs[Keys.NOTIFY_ON_DETECTION] ?: false,
                notifyOnInProgress = prefs[Keys.NOTIFY_ON_IN_PROGRESS] ?: false,
                notifyOnSuccess = prefs[Keys.NOTIFY_ON_SUCCESS] ?: true,
                notifyOnFailure = prefs[Keys.NOTIFY_ON_FAILURE] ?: true,
                notifyOnManualRequired = prefs[Keys.NOTIFY_ON_MANUAL_REQUIRED] ?: true,
                activityRetentionDays = prefs[Keys.ACTIVITY_RETENTION_DAYS] ?: 30,
                pauseAutomationUntilMs = prefs[Keys.PAUSE_AUTOMATION_UNTIL_MS] ?: 0L,
                connectivityProbeUrl = prefs[Keys.CONNECTIVITY_PROBE_URL]
                    ?: AppSettings.DEFAULT_CONNECTIVITY_PROBE_URL,
                persistentMonitoringEnabled = prefs[Keys.PERSISTENT_MONITORING_ENABLED] ?: false,
                muteAllNotifications = prefs[Keys.MUTE_ALL_NOTIFICATIONS] ?: false,
                biometricLockEnabled = prefs[Keys.BIOMETRIC_LOCK_ENABLED] ?: false,
                themeMode = prefs[Keys.THEME_MODE]
                    ?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                    ?: ThemeMode.DARK
            )
            val updated = transform(current)
            prefs[Keys.AUTO_LOGIN_ENABLED] = updated.autoLoginEnabled
            prefs[Keys.ACCOUNT_SELECTION_MODE] = updated.accountSelectionMode.name
            prefs[Keys.RETRY_LIMIT] = updated.retryLimit.coerceIn(1, 10)
            prefs[Keys.RETRY_COOLDOWN_SECONDS] = updated.retryCooldownSeconds.coerceIn(5, 3600)
            prefs[Keys.NOTIFY_ON_DETECTION] = updated.notifyOnDetection
            prefs[Keys.NOTIFY_ON_IN_PROGRESS] = updated.notifyOnInProgress
            prefs[Keys.NOTIFY_ON_SUCCESS] = updated.notifyOnSuccess
            prefs[Keys.NOTIFY_ON_FAILURE] = updated.notifyOnFailure
            prefs[Keys.NOTIFY_ON_MANUAL_REQUIRED] = updated.notifyOnManualRequired
            prefs[Keys.ACTIVITY_RETENTION_DAYS] = updated.activityRetentionDays.coerceIn(1, 365)
            prefs[Keys.PAUSE_AUTOMATION_UNTIL_MS] = updated.pauseAutomationUntilMs
            prefs[Keys.CONNECTIVITY_PROBE_URL] = updated.connectivityProbeUrl.ifBlank {
                AppSettings.DEFAULT_CONNECTIVITY_PROBE_URL
            }
            prefs[Keys.PERSISTENT_MONITORING_ENABLED] = updated.persistentMonitoringEnabled
            prefs[Keys.MUTE_ALL_NOTIFICATIONS] = updated.muteAllNotifications
            prefs[Keys.BIOMETRIC_LOCK_ENABLED] = updated.biometricLockEnabled
            prefs[Keys.THEME_MODE] = updated.themeMode.name
        }
    }
}
