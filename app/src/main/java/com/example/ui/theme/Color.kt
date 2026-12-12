package com.example.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color

val LocalUseDarkTheme = compositionLocalOf { false }

// Crisp Light Theme (High-Contrast Sage Botanical Palette)
val ForestEmerald = Color(0xFF235B35)
val LeafGreen = Color(0xFF2E7D32)
val SoftSage = Color(0xFFD6EAD9)
val DeepPine = Color(0xFF0E2414)

val HarvestAmber = Color(0xFF8C5E14)
val WarmGoldContainer = Color(0xFFF7EBD0)
val DeepAmber = Color(0xFF3A2400)

val TealSprout = Color(0xFF1E6A56)
val TealContainer = Color(0xFFD6EEE7)

val CreamCanvas = Color(0xFFF8FAF7)
val PureCard = Color(0xFFFFFFFF)
val SoftTintedSurface = Color(0xFFF0F5F1)
val SageSurfaceVariant = Color(0xFFE6EFE7)
val OutlineLeaf = Color(0xFFC2D4C5)
val InkDark = Color(0xFF111713)
val InkMuted = Color(0xFF3A493E)

// Semantic Triage Colors (High-Contrast Badges)
val StatusHealthyBg = Color(0xFFE6F4EA)
val StatusHealthyFg = Color(0xFF1B5E20)
val StatusMildBg = Color(0xFFFFF4DC)
val StatusMildFg = Color(0xFF7A4D00)
val StatusSevereBg = Color(0xFFFCE8E8)
val StatusSevereFg = Color(0xFFB3261E)
val StatusTreatedBg = Color(0xFFD9EEDF)
val StatusTreatedFg = Color(0xFF194E2B)

// Dark Theme Semantic Badges (Crisp High-Contrast Text on Dark)
val StatusHealthyDarkBg = Color(0xFF133320)
val StatusHealthyDarkFg = Color(0xFF86EFAC)
val StatusMildDarkBg = Color(0xFF3B2B08)
val StatusMildDarkFg = Color(0xFFFDE68A)
val StatusSevereDarkBg = Color(0xFF47181A)
val StatusSevereDarkFg = Color(0xFFFCA5A5)
val StatusTreatedDarkBg = Color(0xFF143824)
val StatusTreatedDarkFg = Color(0xFF7AE099)

// Crisp Dark Theme (distinct tonal steps instead of flat dark surfaces)
val DarkCanvas = Color(0xFF0D120F)
val DarkSurface = Color(0xFF141C16)
val DarkSurfaceLow = Color(0xFF1B251E)
val DarkSurfaceVariant = Color(0xFF222F26)
val DarkSurfaceHigh = Color(0xFF2B3A2F)
val DarkSurfaceHighest = Color(0xFF334538)
val DarkOutline = Color(0xFF3A4E3F)
val DarkPrimary = Color(0xFF7AE099)
val DarkOnPrimary = Color(0xFF062411)
val DarkPrimaryContainer = Color(0xFF193823)
val DarkOnPrimaryContainer = Color(0xFFEFF7F1)
val DarkSecondary = Color(0xFFF2B84B)
val DarkOnSecondary = Color(0xFF211600)
val DarkSecondaryContainer = Color(0xFF30240B)
val DarkOnSecondaryContainer = Color(0xFFFEF3C7)
val DarkTertiary = Color(0xFF67D8C0)
val DarkInk = Color(0xFFF5FAF6)
val DarkInkMuted = Color(0xFFC2D1C6)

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
