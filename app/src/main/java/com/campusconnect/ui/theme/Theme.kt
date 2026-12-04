package com.campusconnect.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.campusconnect.domain.models.ThemeMode

private val BlackGreenColorScheme = darkColorScheme(
    primary = AccentGreen,
    onPrimary = PureBlack,
    primaryContainer = AccentGreenDim,
    onPrimaryContainer = AccentGreen,
    secondary = AccentGreen,
    onSecondary = PureBlack,
    secondaryContainer = SurfaceElevatedBlack,
    onSecondaryContainer = AccentGreen,
    background = PureBlack,
    onBackground = TextPrimary,
    surface = PureBlack,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceBlack,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLow = PureBlack,
    surfaceContainer = SurfaceBlack,
    surfaceContainerHigh = SurfaceElevatedBlack,
    outline = BorderHairline,
    outlineVariant = BorderHairline,
    error = AccentGreen,
    errorContainer = SurfaceElevatedBlack,
    onError = PureBlack,
    onErrorContainer = TextPrimary
)

val CampusShapes = Shapes(
    small = RoundedCornerShape(0.dp),
    medium = RoundedCornerShape(0.dp),
    large = RoundedCornerShape(0.dp),
    extraLarge = RoundedCornerShape(0.dp)
)

@Composable
fun CampusConnectTheme(
    @Suppress("UNUSED_PARAMETER") themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = BlackGreenColorScheme,
        typography = CampusTypography,
        shapes = CampusShapes,
        content = content
    )
}
