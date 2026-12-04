package com.campusconnect.ui.dashboard

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campusconnect.domain.models.ConnectionPhase
import com.campusconnect.domain.models.DashboardVisualStatus
import com.campusconnect.ui.components.ManualPortalWebViewDialog
import com.campusconnect.ui.theme.AccentGreen
import com.campusconnect.ui.theme.BorderHairline
import com.campusconnect.ui.theme.PureBlack
import com.campusconnect.ui.theme.SurfaceBlack
import com.campusconnect.ui.theme.TextPrimary
import com.campusconnect.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    uiState: DashboardUiState,
    @Suppress("UNUSED_PARAMETER") onToggleAutoLogin: (Boolean) -> Unit,
    onAuthenticateClick: () -> Unit,
    onDisconnectClick: () -> Unit,
    onSelectAccount: (Long) -> Unit,
    onDismissAccountPicker: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onOpenManualPortal: () -> Unit,
    onCloseManualPortal: () -> Unit,
    onManualPortalDone: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onRefreshNetwork: () -> Unit,
    onOpenSettings: () -> Unit,
    @Suppress("UNUSED_PARAMETER") onNavigateToActivity: () -> Unit,
    viewModel: DashboardViewModel
) {
    val auth = uiState.authState
    val isDisconnecting = auth.phase == ConnectionPhase.CONNECTING &&
        auth.statusMessage.startsWith("Disconnecting", ignoreCase = true)
    val isConnected = auth.visualStatus == DashboardVisualStatus.CONNECTED
    val isBusy = auth.phase == ConnectionPhase.CONNECTING ||
        auth.phase == ConnectionPhase.AUTHENTICATING ||
        auth.phase == ConnectionPhase.CHECKING_CONNECTIVITY ||
        auth.phase == ConnectionPhase.VERIFYING_CONNECTION

    val pulseTransition = rememberInfiniteTransition(label = "connectPulse")
    val pulseScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.045f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulseScale"
    )
    val pulseRingScale by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 1.18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseRingScale"
    )
    val pulseRingAlpha by pulseTransition.animateFloat(
        initialValue = 0.55f,
        targetValue = 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "pulseRingAlpha"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        IconButton(
            onClick = onOpenSettings,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Settings,
                contentDescription = "Settings",
                tint = TextSecondary
            )
        }

        val buttonLabel = when {
            isDisconnecting -> "DISCONNECTING"
            isConnected -> "DISCONNECT"
            isBusy -> "CONNECTING"
            !uiState.isWifiConnected -> "NO WI-FI"
            else -> "CONNECT"
        }

        val subLabel = when {
            isDisconnecting -> "..."
            isConnected -> auth.activeAccountName ?: "CONNECTED"
            isBusy -> auth.activeAccountName ?: "..."
            auth.visualStatus == DashboardVisualStatus.AUTHENTICATION_FAILED -> "FAILED"
            else -> ""
        }

        val enabled = isConnected || (!isBusy && uiState.isWifiConnected)

        Box(
            modifier = Modifier.align(Alignment.Center),
            contentAlignment = Alignment.Center
        ) {
            if (isBusy) {
                Box(
                    modifier = Modifier
                        .size(216.dp)
                        .graphicsLayer {
                            scaleX = pulseRingScale
                            scaleY = pulseRingScale
                            alpha = pulseRingAlpha
                        }
                        .border(width = 2.dp, color = AccentGreen, shape = CircleShape)
                )
            }

            Surface(
                onClick = {
                    if (isConnected) onDisconnectClick() else onAuthenticateClick()
                },
                enabled = enabled,
                shape = CircleShape,
                color = if (isConnected) AccentGreen else SurfaceBlack,
                border = BorderStroke(
                    width = 2.dp,
                    color = when {
                        isConnected || isBusy || enabled -> AccentGreen
                        else -> BorderHairline
                    }
                ),
                modifier = Modifier
                    .size(216.dp)
                    .graphicsLayer {
                        if (isBusy) {
                            scaleX = pulseScale
                            scaleY = pulseScale
                        }
                    }
            ) {
                Column(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = buttonLabel,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 2.sp,
                        color = when {
                            isConnected -> PureBlack
                            enabled || isBusy -> AccentGreen
                            else -> TextSecondary
                        }
                    )
                    if (subLabel.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = subLabel,
                            style = MaterialTheme.typography.labelMedium,
                            color = if (isConnected) PureBlack.copy(alpha = 0.75f) else TextSecondary
                        )
                    }
                }
            }
        }
    }

    if (uiState.showAccountPicker) {
        ModalBottomSheet(
            onDismissRequest = onDismissAccountPicker,
            shape = RectangleShape,
            containerColor = SurfaceBlack
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Select Account",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextPrimary
                )
                uiState.accounts.filter { it.isEnabled }.forEach { account ->
                    Surface(
                        onClick = { onSelectAccount(account.id) },
                        shape = RectangleShape,
                        color = PureBlack,
                        border = BorderStroke(1.dp, BorderHairline),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(account.displayName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                            Text(account.username, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }

    uiState.manualPortalUrl?.let { url ->
        ManualPortalWebViewDialog(
            portalUrl = url,
            wifiNetwork = viewModel.currentWifiNetwork(),
            bindNetwork = { viewModel.bindNetwork(it) },
            onDismiss = onCloseManualPortal,
            onVerifyCompleted = onManualPortalDone
        )
    }
}
