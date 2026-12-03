package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonColors
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.ChipColors
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableChipColors
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ThemeBrightnessMode
import com.example.data.repository.ThemeColorMode

val ReferenceLightColorScheme: ColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = Color.White,
    primaryContainer = SoftSage,
    onPrimaryContainer = DeepPine,
    secondary = HarvestAmber,
    onSecondary = Color.White,
    secondaryContainer = WarmGoldContainer,
    onSecondaryContainer = DeepAmber,
    tertiary = TealSprout,
    onTertiary = Color.White,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = DeepPine,
    background = CreamCanvas,
    onBackground = InkDark,
    surface = PureCard,
    onSurface = InkDark,
    surfaceVariant = SageSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = PureCard,
    surfaceContainerLow = SoftTintedSurface,
    surfaceContainer = SageSurfaceVariant,
    surfaceContainerHigh = Color(0xFFDCE8DE),
    outline = OutlineLeaf,
    outlineVariant = OutlineLeaf,
    error = StatusSevereFg,
    onError = Color.White,
    errorContainer = StatusSevereBg,
    onErrorContainer = StatusSevereFg
)

val ReferenceDarkColorScheme: ColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF04201B),
    tertiaryContainer = Color(0xFF10332C),
    onTertiaryContainer = Color(0xFFCCFBF1),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurfaceVariant,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF28372B),
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = StatusSevereDarkFg,
    onError = Color(0xFF42100E),
    errorContainer = StatusSevereDarkBg,
    onErrorContainer = StatusSevereDarkFg
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(26.dp)
)

@Composable
fun appCardBorder(accent: Boolean = false): BorderStroke = BorderStroke(
    width = if (accent) 1.4.dp else 1.1.dp,
    color = if (accent) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (LocalUseDarkTheme.current) 0.65f else 0.72f)
    } else {
        MaterialTheme.colorScheme.outline
    }
)

@Composable
fun appCardElevation(): CardElevation = CardDefaults.cardElevation(
    defaultElevation = if (LocalUseDarkTheme.current) 1.dp else 2.dp
)

@Composable
fun appFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.primary,
    selectedContainerColor = MaterialTheme.colorScheme.primary,
    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimary,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onPrimary
)

@Composable
fun appFilterChipBorder(selected: Boolean): BorderStroke = BorderStroke(
    width = 1.2.dp,
    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
)

@Composable
fun appAssistChipColors(): ChipColors = androidx.compose.material3.AssistChipDefaults.assistChipColors(
    containerColor = MaterialTheme.colorScheme.surface,
    labelColor = MaterialTheme.colorScheme.onSurface,
    leadingIconContentColor = MaterialTheme.colorScheme.primary
)

@Composable
fun appOutlinedButtonColors(): ButtonColors = ButtonDefaults.outlinedButtonColors(
    containerColor = MaterialTheme.colorScheme.surface,
    contentColor = MaterialTheme.colorScheme.primary
)

@Composable
fun appOutlinedButtonBorder(): BorderStroke = BorderStroke(
    width = 1.2.dp,
    color = MaterialTheme.colorScheme.outline
)

@Composable
fun appPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary
)

fun resolveEffectiveThemePreference(
    saved: AppThemePreference,
    isLoginScreen: Boolean
): AppThemePreference = if (isLoginScreen) {
    saved.copy(brightnessMode = ThemeBrightnessMode.FOLLOW_SYSTEM)
} else {
    saved
}

@Composable
fun HealthyCroppingTheme(
    themePreference: AppThemePreference = AppThemePreference(),
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val useDark = when (themePreference.brightnessMode) {
        ThemeBrightnessMode.FOLLOW_SYSTEM -> darkTheme
        ThemeBrightnessMode.LIGHT -> false
        ThemeBrightnessMode.DARK -> true
    }

    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var wallpaperResumeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner, themePreference.mode) {
        if (themePreference.mode == ThemeColorMode.SYSTEM_WALLPAPER) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME) {
                    wallpaperResumeTick++
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        } else {
            onDispose { }
        }
    }

    val colorScheme = remember(themePreference, useDark, wallpaperResumeTick) {
        when (themePreference.mode) {
            ThemeColorMode.SAGE_DEFAULT -> {
                if (useDark) ReferenceDarkColorScheme else ReferenceLightColorScheme
            }
            ThemeColorMode.SYSTEM_WALLPAPER -> {
                val seed = readSystemWallpaperPalette(context, isDark = useDark)?.primaryArgb
                when {
                    seed != null && useDark -> buildDarkColorSchemeFromSeed(seed)
                    seed != null -> buildLightColorSchemeFromSeed(seed)
                    useDark -> ReferenceDarkColorScheme
                    else -> ReferenceLightColorScheme
                }
            }
            ThemeColorMode.CUSTOM_COLOR -> {
                val seed = themePreference.customSeedArgb
                when {
                    seed != null && useDark -> buildDarkColorSchemeFromSeed(seed)
                    seed != null -> buildLightColorSchemeFromSeed(seed)
                    useDark -> ReferenceDarkColorScheme
                    else -> ReferenceLightColorScheme
                }
            }
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !useDark
                controller.isAppearanceLightNavigationBars = !useDark
            }
        }
    }

    CompositionLocalProvider(LocalUseDarkTheme provides useDark) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            shapes = AppShapes,
            content = content
        )
    }
}
