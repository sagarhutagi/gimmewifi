package com.campusconnect.domain.models

enum class AccountSelectionMode {
    MANUAL,
    DEFAULT,
    SMART_FALLBACK
}

enum class ThemeMode {
    DARK,
    LIGHT,
    SYSTEM
}

data class AppSettings(
    val autoLoginEnabled: Boolean = true,
    val accountSelectionMode: AccountSelectionMode = AccountSelectionMode.SMART_FALLBACK,
    val retryLimit: Int = 3,
    val retryCooldownSeconds: Int = 30,
    val notifyOnDetection: Boolean = false,
    val notifyOnInProgress: Boolean = false,
    val notifyOnSuccess: Boolean = true,
    val notifyOnFailure: Boolean = true,
    val notifyOnManualRequired: Boolean = true,
    val activityRetentionDays: Int = 30,
    val pauseAutomationUntilMs: Long = 0L,
    val connectivityProbeUrl: String = DEFAULT_CONNECTIVITY_PROBE_URL,
    val persistentMonitoringEnabled: Boolean = false,
    val muteAllNotifications: Boolean = false,
    val biometricLockEnabled: Boolean = false,
    val themeMode: ThemeMode = ThemeMode.DARK
) {
    fun isAutomationPaused(nowMs: Long): Boolean =
        pauseAutomationUntilMs == Long.MAX_VALUE || pauseAutomationUntilMs > nowMs

    companion object {
        const val DEFAULT_CONNECTIVITY_PROBE_URL = "https://connectivitycheck.gstatic.com/generate_204"
    }
}
