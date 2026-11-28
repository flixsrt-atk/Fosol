package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Urban Oasis & Botanical Harvest — High-Contrast Modern Agritech Palette
val ForestEmerald = Color(0xFF0E5A36)
val LeafGreen = Color(0xFF15803D)
val SoftSage = Color(0xFFDDF3E4)
val DeepPine = Color(0xFF072A18)

val HarvestAmber = Color(0xFFB45309)
val WarmGoldContainer = Color(0xFFFEF3C7)
val DeepAmber = Color(0xFF78350F)

val TealSprout = Color(0xFF0F766E)
val TealContainer = Color(0xFFCCFBF1)

val CreamCanvas = Color(0xFFF5F7F4)
val PureCard = Color(0xFFFFFFFF)
val SoftTintedSurface = Color(0xFFEDF3EE)
val SageSurfaceVariant = Color(0xFFE4ECE6)
val OutlineLeaf = Color(0xFFCBD8CE)
val InkDark = Color(0xFF0E1D14)
val InkMuted = Color(0xFF3E5246)

// Semantic Triage Colors (High-Contrast Accessible)
val StatusHealthyBg = Color(0xFFDCFCE7)
val StatusHealthyFg = Color(0xFF14532D)
val StatusMildBg = Color(0xFFFEF3C7)
val StatusMildFg = Color(0xFF92400E)
val StatusSevereBg = Color(0xFFFEE2E2)
val StatusSevereFg = Color(0xFF991B1B)
val StatusTreatedBg = Color(0xFFBBF7D0)
val StatusTreatedFg = Color(0xFF166534)

// Dark Theme Semantic Badges
val StatusHealthyDarkBg = Color(0xFF14532D)
val StatusHealthyDarkFg = Color(0xFF86EFAC)
val StatusMildDarkBg = Color(0xFF78350F)
val StatusMildDarkFg = Color(0xFFFCD34D)
val StatusSevereDarkBg = Color(0xFF7F1D1D)
val StatusSevereDarkFg = Color(0xFFFCA5A5)
val StatusTreatedDarkBg = Color(0xFF14532D)
val StatusTreatedDarkFg = Color(0xFF4ADE80)

// Dark Theme Tokens (Urban Oasis & Botanical Harvest 2.0)
val DarkCanvas = Color(0xFF0A130E)
val DarkSurface = Color(0xFF121F18)
val DarkSurfaceVariant = Color(0xFF1B2C22)
val DarkOutline = Color(0xFF1F3A2B)
val DarkPrimary = Color(0xFF6EE7B7)
val DarkOnPrimary = Color(0xFF042614)
val DarkPrimaryContainer = Color(0xFF0F2A1C)
val DarkOnPrimaryContainer = Color(0xFFD1FAE5)
val DarkSecondary = Color(0xFFFBBF24)
val DarkSecondaryContainer = Color(0xFF3F2A0A)
val DarkTertiary = Color(0xFF5EEAD4)
val DarkInk = Color(0xFFF0FDF4)
val DarkInkMuted = Color(0xFFB4C8BC)

data class SemanticColorPair(val container: Color, val content: Color)

@androidx.compose.runtime.Composable
fun statusHealthyColors(): SemanticColorPair =
    if (androidx.compose.foundation.isSystemInDarkTheme()) {
        SemanticColorPair(StatusHealthyDarkBg, StatusHealthyDarkFg)
    } else {
        SemanticColorPair(StatusHealthyBg, StatusHealthyFg)
    }

@androidx.compose.runtime.Composable
fun statusMildColors(): SemanticColorPair =
    if (androidx.compose.foundation.isSystemInDarkTheme()) {
        SemanticColorPair(StatusMildDarkBg, StatusMildDarkFg)
    } else {
        SemanticColorPair(StatusMildBg, StatusMildFg)
    }

@androidx.compose.runtime.Composable
fun statusSevereColors(): SemanticColorPair =
    if (androidx.compose.foundation.isSystemInDarkTheme()) {
        SemanticColorPair(StatusSevereDarkBg, StatusSevereDarkFg)
    } else {
        SemanticColorPair(StatusSevereBg, StatusSevereFg)
    }

@androidx.compose.runtime.Composable
fun treatedBadgeColors(): SemanticColorPair =
    if (androidx.compose.foundation.isSystemInDarkTheme()) {
        SemanticColorPair(StatusTreatedDarkBg, StatusTreatedDarkFg)
    } else {
        SemanticColorPair(StatusTreatedBg, StatusTreatedFg)
    }

@androidx.compose.runtime.Composable
fun offlineBannerColors(): SemanticColorPair =
    if (androidx.compose.foundation.isSystemInDarkTheme()) {
        SemanticColorPair(DarkSecondaryContainer, StatusMildDarkFg)
    } else {
        SemanticColorPair(StatusMildBg, StatusMildFg)
    }

