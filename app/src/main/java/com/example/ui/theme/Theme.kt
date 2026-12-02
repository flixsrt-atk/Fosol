package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CardElevation
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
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
    surfaceContainerHigh = Color(0xFFDEE8D6),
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
    onSecondary = DarkOnPrimary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = WarmGoldContainer,
    tertiary = DarkTertiary,
    onTertiary = Color(0xFF0A2620),
    tertiaryContainer = Color(0xFF1A3A32),
    onTertiaryContainer = Color(0xFFCDE9DF),
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurfaceVariant,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = Color(0xFF283424),
    outline = DarkOutline,
    outlineVariant = DarkOutline,
    error = Color(0xFFF5A39E),
    onError = Color(0xFF42100E),
    errorContainer = Color(0xFF4F1D1B),
    onErrorContainer = Color(0xFFFCE2E0)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun appCardBorder(accent: Boolean = false): BorderStroke = BorderStroke(
    width = if (accent) 1.5.dp else 1.2.dp,
    color = if (accent) {
        MaterialTheme.colorScheme.primary.copy(alpha = 0.72f)
    } else {
        MaterialTheme.colorScheme.outline
    }
)

@Composable
fun appCardElevation(): CardElevation = CardDefaults.cardElevation(
    defaultElevation = if (LocalUseDarkTheme.current) 2.dp else 3.dp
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
