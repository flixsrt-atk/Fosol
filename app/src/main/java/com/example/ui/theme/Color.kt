package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalUseDarkTheme = compositionLocalOf { false }

// Reference Botanical Sage & Crisp Alabaster Light Palette
val ForestEmerald = Color(0xFF729457)
val LeafGreen = Color(0xFF88A96D)
val SoftSage = Color(0xFFEAF2E3)
val DeepPine = Color(0xFF213318)

val HarvestAmber = Color(0xFF63834A)
val WarmGoldContainer = Color(0xFFEFF5E9)
val DeepAmber = Color(0xFF283A1E)

val TealSprout = Color(0xFF4F7B6C)
val TealContainer = Color(0xFFE2EFEA)

val CreamCanvas = Color(0xFFF4F7F1)
val PureCard = Color(0xFFFFFFFF)
val SoftTintedSurface = Color(0xFFEEF4E8)
val SageSurfaceVariant = Color(0xFFE5EEE0)
val OutlineLeaf = Color(0xFFC5D4BA)
val InkDark = Color(0xFF1A2217)
val InkMuted = Color(0xFF566350)

// Semantic Triage Colors (Refined Light Botanical Contrast)
val StatusHealthyBg = Color(0xFFE3F2DC)
val StatusHealthyFg = Color(0xFF2B5B23)
val StatusMildBg = Color(0xFFFBF3DC)
val StatusMildFg = Color(0xFF8A5A10)
val StatusSevereBg = Color(0xFFFBE6E4)
val StatusSevereFg = Color(0xFF9F2F28)
val StatusTreatedBg = Color(0xFFDCEFD4)
val StatusTreatedFg = Color(0xFF2E6126)

// Dark Theme Semantic Badges
val StatusHealthyDarkBg = Color(0xFF223B1D)
val StatusHealthyDarkFg = Color(0xFFA2D694)
val StatusMildDarkBg = Color(0xFF463514)
val StatusMildDarkFg = Color(0xFFF3CA73)
val StatusSevereDarkBg = Color(0xFF4F1D1B)
val StatusSevereDarkFg = Color(0xFFF5A39E)
val StatusTreatedDarkBg = Color(0xFF24401E)
val StatusTreatedDarkFg = Color(0xFF9CD48C)

// Dark Theme Tokens (Modern Botanical Dark with Crisp Recognized Borders)
val DarkCanvas = Color(0xFF0E130D)
val DarkSurface = Color(0xFF161E14)
val DarkSurfaceVariant = Color(0xFF212C1E)
val DarkOutline = Color(0xFF394D35)
val DarkPrimary = Color(0xFF9AC07E)
val DarkOnPrimary = Color(0xFF15250B)
val DarkPrimaryContainer = Color(0xFF2A3B21)
val DarkOnPrimaryContainer = Color(0xFFDFECD4)
val DarkSecondary = Color(0xFFB5CC9E)
val DarkSecondaryContainer = Color(0xFF25321E)
val DarkTertiary = Color(0xFF83B8A6)
val DarkInk = Color(0xFFF1F5EE)
val DarkInkMuted = Color(0xFFA8B5A2)

data class SemanticColorPair(val container: Color, val content: Color)

@Composable
fun statusHealthyColors(): SemanticColorPair =
    if (LocalUseDarkTheme.current) {
        SemanticColorPair(StatusHealthyDarkBg, StatusHealthyDarkFg)
    } else {
        SemanticColorPair(StatusHealthyBg, StatusHealthyFg)
    }

@Composable
fun statusMildColors(): SemanticColorPair =
    if (LocalUseDarkTheme.current) {
        SemanticColorPair(StatusMildDarkBg, StatusMildDarkFg)
    } else {
        SemanticColorPair(StatusMildBg, StatusMildFg)
    }

@Composable
fun statusSevereColors(): SemanticColorPair =
    if (LocalUseDarkTheme.current) {
        SemanticColorPair(StatusSevereDarkBg, StatusSevereDarkFg)
    } else {
        SemanticColorPair(StatusSevereBg, StatusSevereFg)
    }

@Composable
fun treatedBadgeColors(): SemanticColorPair =
    if (LocalUseDarkTheme.current) {
        SemanticColorPair(StatusTreatedDarkBg, StatusTreatedDarkFg)
    } else {
        SemanticColorPair(StatusTreatedBg, StatusTreatedFg)
    }

@Composable
fun offlineBannerColors(): SemanticColorPair =
    if (LocalUseDarkTheme.current) {
        SemanticColorPair(StatusMildDarkBg, StatusMildDarkFg)
    } else {
        SemanticColorPair(StatusMildBg, StatusMildFg)
    }
