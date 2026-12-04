package com.campusconnect.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.campusconnect.domain.models.DashboardVisualStatus
import com.campusconnect.ui.theme.PrimarySky
import com.campusconnect.ui.theme.PrimarySkyContainer
import com.campusconnect.ui.theme.StatusConnected
import com.campusconnect.ui.theme.StatusConnectedContainer
import com.campusconnect.ui.theme.StatusError
import com.campusconnect.ui.theme.StatusErrorContainer
import com.campusconnect.ui.theme.StatusNeutral
import com.campusconnect.ui.theme.StatusNeutralContainer
import com.campusconnect.ui.theme.StatusWarning
import com.campusconnect.ui.theme.StatusWarningContainer

@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    action: (@Composable () -> Unit)? = null
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (action != null) {
            action()
        }
    }
}

@Composable
fun StatusBadge(
    status: DashboardVisualStatus,
    modifier: Modifier = Modifier
) {
    val (label, accent, container) = when (status) {
        DashboardVisualStatus.CONNECTED -> Triple("CONNECTED", StatusConnected, StatusConnectedContainer)
        DashboardVisualStatus.AUTHENTICATING -> Triple("AUTHENTICATING", PrimarySky, PrimarySkyContainer)
        DashboardVisualStatus.LOGIN_REQUIRED -> Triple("LOGIN REQUIRED", StatusWarning, StatusWarningContainer)
        DashboardVisualStatus.AUTHENTICATION_FAILED -> Triple("AUTH FAILED", StatusError, StatusErrorContainer)
        DashboardVisualStatus.DISCONNECTED -> Triple("DISCONNECTED", StatusNeutral, StatusNeutralContainer)
    }

    val animatedContainer by animateColorAsState(targetValue = container, label = "badgeContainer")
    val animatedAccent by animateColorAsState(targetValue = accent, label = "badgeAccent")
    val pulseTransition = rememberInfiniteTransition(label = "statusPulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = if (status == DashboardVisualStatus.AUTHENTICATING) 0.35f else 1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800),
            repeatMode = RepeatMode.Reverse
        ),
        label = "dotAlpha"
    )

    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = animatedContainer,
        border = BorderStroke(1.dp, animatedAccent.copy(alpha = 0.35f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(animatedAccent)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = animatedAccent
            )
        }
    }
}

@Composable
fun InfoPill(
    text: String,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.surfaceVariant
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.small,
        color = containerColor
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
        )
    }
}

@Composable
fun PermissionGuidanceCard(
    missingLocationPermission: Boolean,
    locationServicesOff: Boolean,
    missingNotificationPermission: Boolean,
    onRequestLocationPermission: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onRequestNotificationPermission: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!missingLocationPermission && !locationServicesOff && !missingNotificationPermission) return

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = StatusWarningContainer.copy(alpha = 0.45f),
        border = BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = null,
                    tint = StatusWarning,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Permissions Needed for Full Automation",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            if (missingLocationPermission) {
                Text(
                    text = "Android requires Fine Location permission to read the connected Wi-Fi SSID.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Button(onClick = onRequestLocationPermission) {
                    Icon(Icons.Rounded.LocationOn, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Grant Location Permission")
                }
            } else if (locationServicesOff) {
                Text(
                    text = "Device Location Services are turned off. Android redacts Wi-Fi SSIDs until Location is enabled.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onOpenLocationSettings) {
                    Text("Open Location Settings")
                }
            }
            if (missingNotificationPermission) {
                if (missingLocationPermission || locationServicesOff) {
                    Spacer(modifier = Modifier.height(10.dp))
                }
                Text(
                    text = "Allow notifications so CampusConnect can alert you on login status or manual sign-in prompts.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(onClick = onRequestNotificationPermission) {
                    Icon(Icons.Rounded.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Allow Notifications")
                }
            }
        }
    }
}
