package com.campusconnect.ui.theme

import androidx.compose.ui.graphics.Color

// Strict Black & Green minimal palette
val PureBlack = Color(0xFF000000)
val SurfaceBlack = Color(0xFF0A0A0A)
val SurfaceElevatedBlack = Color(0xFF121212)
val BorderHairline = Color(0xFF1F1F1F)

val TextPrimary = Color(0xFFF5F5F5)
val TextSecondary = Color(0xFF8A8A8A)

val AccentGreen = Color(0xFF22C55E)
val AccentGreenDim = Color(0xFF0F2E1A)

// Semantic aliases mapped strictly to black/green/monochrome
val StatusConnected = AccentGreen
val StatusConnectedContainer = AccentGreenDim
val StatusWarning = AccentGreen
val StatusWarningContainer = SurfaceElevatedBlack
val StatusError = TextPrimary
val StatusErrorContainer = SurfaceElevatedBlack
val StatusNeutral = TextSecondary
val StatusNeutralContainer = SurfaceBlack
val PrimarySky = AccentGreen
val PrimarySkyContainer = AccentGreenDim
