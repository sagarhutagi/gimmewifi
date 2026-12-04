package com.campusconnect.ui.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.campusconnect.BuildConfig
import com.campusconnect.domain.models.AccountSelectionMode
import com.campusconnect.domain.models.ThemeMode
import com.campusconnect.ui.components.SectionHeader

@Composable
fun SettingsScreen(
    uiState: SettingsUiState,
    onSetAutoLogin: (Boolean) -> Unit,
    onSetPersistentMonitor: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onTogglePauseAutomation: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetSelectionMode: (AccountSelectionMode) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetDefaultAccount: (Long) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetRetryLimit: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetRetryCooldown: (Int) -> Unit,
    onSetNotifySuccess: (Boolean) -> Unit,
    onSetNotifyFailure: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetNotifyDetection: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetNotifyManual: (Boolean) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetRetentionDays: (Int) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetProbeUrl: (String) -> Unit,
    @Suppress("UNUSED_PARAMETER") onSetThemeMode: (ThemeMode) -> Unit,
    @Suppress("UNUSED_PARAMETER") onTestConnectivityProbe: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onClearCredentials: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onClearHistory: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onBuildDiagnosticsReport: suspend () -> String,
    onDismissBanner: () -> Unit,
    onSetBiometricLock: (Boolean) -> Unit = {},
    @Suppress("UNUSED_PARAMETER") onSetMuteAllNotifications: (Boolean) -> Unit = {},
    onClose: () -> Unit = {}
) {
    val settings = uiState.settings
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Settings", style = MaterialTheme.typography.headlineMedium)
                IconButton(onClick = onClose) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close Settings")
                }
            }
        }

        uiState.statusBanner?.let { banner ->
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(banner, color = MaterialTheme.colorScheme.onPrimaryContainer, modifier = Modifier.weight(1f))
                        TextButton(onClick = onDismissBanner) { Text("OK") }
                    }
                }
            }
        }

        item { SectionHeader(title = "Automation") }
        item {
            SettingsCard {
                SwitchRow(
                    title = "Auto-Login",
                    subtitle = "Automatically sign in when a captive portal is detected",
                    checked = settings.autoLoginEnabled,
                    onCheckedChange = onSetAutoLogin
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow(
                    title = "Biometric Lock",
                    subtitle = "Require fingerprint, face, or device PIN when opening gimmewifi",
                    checked = settings.biometricLockEnabled,
                    onCheckedChange = onSetBiometricLock
                )
            }
        }

        item { SectionHeader(title = "Notifications") }
        item {
            SettingsCard {
                SwitchRow("Connected", "Notify when Wi-Fi signs in", settings.notifyOnSuccess, onSetNotifySuccess)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                SwitchRow("Failed", "Notify if sign-in fails", settings.notifyOnFailure, onSetNotifyFailure)
            }
        }

        item { SectionHeader(title = "Creator") }
        item {
            SettingsCard {
                LinkRow(
                    title = "GitHub",
                    url = "https://github.com/sagarhutagi",
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/sagarhutagi"))
                        )
                    }
                )
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                LinkRow(
                    title = "LinkedIn",
                    url = "https://www.linkedin.com/in/sagarhutagi/",
                    onClick = {
                        context.startActivity(
                            Intent(Intent.ACTION_VIEW, Uri.parse("https://www.linkedin.com/in/sagarhutagi/"))
                        )
                    }
                )
            }
        }

        item { SectionHeader(title = "About") }
        item {
            SettingsCard {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("gimmewifi v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleSmall)
                    Text(
                        "PES University • rr.pes.edu:8090",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(content: @Composable () -> Unit) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column { content() }
    }
}

@Composable
private fun SwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun LinkRow(
    title: String,
    url: String,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
    ) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        Text(
            text = url,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}
