package com.campusconnect.domain.usecases

import android.os.Build
import com.campusconnect.domain.repositories.ActivityLogRepository
import com.campusconnect.domain.repositories.AuthenticationAccountRepository
import com.campusconnect.domain.repositories.CollegeProfileRepository
import com.campusconnect.domain.repositories.PortalConfigurationRepository
import com.campusconnect.domain.repositories.SettingsRepository
import com.campusconnect.domain.repositories.WifiNetworkRepository
import com.campusconnect.utils.LogSanitizer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ExportDiagnosticsUseCase @Inject constructor(
    private val profileRepository: CollegeProfileRepository,
    private val networkRepository: WifiNetworkRepository,
    private val portalRepository: PortalConfigurationRepository,
    private val accountRepository: AuthenticationAccountRepository,
    private val activityLogRepository: ActivityLogRepository,
    private val settingsRepository: SettingsRepository
) {
    /**
     * Generates a sanitized diagnostics report containing zero passwords, tokens, or cookies.
     */
    suspend fun buildSanitizedReport(): String {
        val settings = settingsRepository.getSnapshot()
        val profile = profileRepository.getActiveProfile()
        val networks = profile?.let { networkRepository.getNetworksForProfile(it.id) }.orEmpty()
        val portal = profile?.portalConfigId?.let { portalRepository.getById(it) }
        val accounts = profile?.let { accountRepository.getAccountsForProfile(it.id) }.orEmpty()
        val logs = activityLogRepository.getAll().take(150)

        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss z", Locale.US)

        return buildString {
            appendLine("=== CampusConnect Diagnostic Export ===")
            appendLine("Generated: ${dateFmt.format(Date())}")
            appendLine("Device: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT})")
            appendLine()
            appendLine("--- Settings ---")
            appendLine("AutoLogin: ${settings.autoLoginEnabled}")
            appendLine("SelectionMode: ${settings.accountSelectionMode}")
            appendLine("RetryLimit: ${settings.retryLimit}, CooldownSec: ${settings.retryCooldownSeconds}")
            appendLine("PersistentMonitor: ${settings.persistentMonitoringEnabled}")
            appendLine("ProbeUrl: ${settings.connectivityProbeUrl}")
            appendLine()
            appendLine("--- Active Profile ---")
            if (profile == null) {
                appendLine("None configured")
            } else {
                appendLine("Profile: ${profile.name} (enabled=${profile.isEnabled}, autoLogin=${profile.autoLoginEnabled})")
                appendLine("Registered SSIDs (${networks.size}): ${networks.joinToString { "${it.ssid}[enabled=${it.isEnabled}]" }}")
                appendLine("Portal: ${portal?.let { "${it.portalUrl} (method=${it.httpMethod}, approved=${it.isUserApproved})" } ?: "Not configured"}")
                appendLine("Accounts (${accounts.size}): ${accounts.joinToString { "${it.displayName}(priority=${it.priority}, enabled=${it.isEnabled}, ok=${it.successCount}, fail=${it.failureCount})" }}")
            }
            appendLine()
            appendLine("--- Recent Activity (${logs.size} events) ---")
            logs.forEach { event ->
                val ts = dateFmt.format(Date(event.timestamp))
                appendLine("[$ts] [${event.result}] ${event.eventType} | ssid=${event.ssid ?: "-"} | ${LogSanitizer.sanitizeText(event.title)}: ${LogSanitizer.sanitizeText(event.description)}")
            }
        }
    }
}
