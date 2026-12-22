package com.example.ui.theme

import android.app.Activity
import android.app.WallpaperManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChipDefaults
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
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.repository.AppTextScale
import com.example.data.repository.AppThemePreference
import com.example.data.repository.ColorSource
import com.example.data.repository.ThemeBrightnessMode
import com.example.i18n.AppLanguage

val LocalAppTextScale = compositionLocalOf { AppTextScale.NORMAL }
val LocalReduceMotion = compositionLocalOf { false }

val ReferenceLightColorScheme: ColorScheme = lightColorScheme(
    primary = ForestEmerald,
    onPrimary = PureCard,
    primaryContainer = SoftSage,
    onPrimaryContainer = InkDark,
    inversePrimary = DarkPrimary,
    secondary = MutedMoss,
    onSecondary = PureCard,
    secondaryContainer = SoftSage,
    onSecondaryContainer = InkDark,
    tertiary = TealSprout,
    onTertiary = PureCard,
    tertiaryContainer = TealContainer,
    onTertiaryContainer = InkDark,
    background = CreamCanvas,
    onBackground = InkDark,
    surface = CreamCanvas,
    onSurface = InkDark,
    surfaceVariant = SageSurfaceVariant,
    onSurfaceVariant = InkMuted,
    surfaceTint = ForestEmerald,
    inverseSurface = LightInverseSurface,
    inverseOnSurface = DarkInk,
    surfaceContainerLowest = PureCard,
    surfaceContainerLow = SoftTintedSurface,
    surfaceContainer = SageSurfaceVariant,
    surfaceContainerHigh = SageSurfaceHigh,
    surfaceContainerHighest = SageSurfaceHighest,
    outline = OutlineLeaf,
    outlineVariant = OutlineLeaf
)

val ReferenceDarkColorScheme: ColorScheme = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimaryContainer,
    onPrimaryContainer = DarkOnPrimaryContainer,
    inversePrimary = ForestEmerald,
    secondary = DarkSecondary,
    onSecondary = DarkOnSecondary,
    secondaryContainer = DarkSecondaryContainer,
    onSecondaryContainer = DarkOnSecondaryContainer,
    tertiary = DarkTertiary,
    onTertiary = DarkOnTertiary,
    tertiaryContainer = DarkTertiaryContainer,
    onTertiaryContainer = DarkOnTertiaryContainer,
    background = DarkCanvas,
    onBackground = DarkInk,
    surface = DarkSurface,
    onSurface = DarkInk,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkInkMuted,
    surfaceTint = DarkPrimary,
    inverseSurface = DarkInverseSurface,
    inverseOnSurface = InkDark,
    surfaceContainerLowest = DarkCanvas,
    surfaceContainerLow = DarkSurfaceLow,
    surfaceContainer = DarkSurfaceVariant,
    surfaceContainerHigh = DarkSurfaceHigh,
    surfaceContainerHighest = DarkSurfaceHighest,
    outline = DarkOutline,
    outlineVariant = DarkOutline
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun appCardBorder(accent: Boolean = false): BorderStroke = BorderStroke(
    width = if (accent) 1.dp else 0.dp,
    color = if (accent) {
        MaterialTheme.colorScheme.primary.copy(alpha = if (LocalUseDarkTheme.current) 0.35f else 0.25f)
    } else {
        Color.Transparent
    }
)

@Composable
fun appCardElevation(): CardElevation = CardDefaults.cardElevation(
    defaultElevation = 0.dp
)

@Composable
fun appFilterChipColors(): SelectableChipColors = FilterChipDefaults.filterChipColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    labelColor = MaterialTheme.colorScheme.onSurface,
    iconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
    selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedLeadingIconColor = MaterialTheme.colorScheme.onSecondaryContainer,
    selectedTrailingIconColor = MaterialTheme.colorScheme.onSecondaryContainer
)

@Composable
fun appFilterChipBorder(selected: Boolean): BorderStroke = BorderStroke(
    width = 0.dp,
    color = if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.2f) else Color.Transparent
)

@Composable
fun appAssistChipColors(): ChipColors = AssistChipDefaults.assistChipColors(
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
    labelColor = MaterialTheme.colorScheme.onSecondaryContainer,
    leadingIconContentColor = MaterialTheme.colorScheme.onSecondaryContainer
)

@Composable
fun appOutlinedButtonColors(): ButtonColors = ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor = MaterialTheme.colorScheme.primary
)

@Composable
fun appOutlinedButtonBorder(): BorderStroke = BorderStroke(
    width = 0.dp,
    color = Color.Transparent
)

@Composable
fun appPrimaryButtonColors(): ButtonColors = ButtonDefaults.buttonColors(
    containerColor = MaterialTheme.colorScheme.primary,
    contentColor = MaterialTheme.colorScheme.onPrimary
)

@Composable
fun appTonalButtonColors(): ButtonColors = ButtonDefaults.filledTonalButtonColors(
    containerColor = MaterialTheme.colorScheme.secondaryContainer,
    contentColor = MaterialTheme.colorScheme.onSecondaryContainer
)

/** Standard surface level: tonal container without borders. */
@Composable
fun standardTonalSurfaceColor(): Color = MaterialTheme.colorScheme.surfaceContainerLow

/** Elevated standard surface level: crisp lowest-container card sitting on the tonal canvas. */
@Composable
fun elevatedTonalSurfaceColor(): Color = MaterialTheme.colorScheme.surfaceContainerLowest

/** Action surface level: borderless tonal separation. */
@Composable
fun actionCardBorder(): BorderStroke = BorderStroke(
    width = 0.dp,
    color = Color.Transparent
)

@Composable
fun rememberReduceMotionEnabled(): Boolean {
    val context = LocalContext.current
    return remember(context) {
        runCatching {
            val scale = Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f
            )
            scale <= 0f
        }.getOrDefault(false)
    }
}

fun resolveEffectiveThemePreference(
    saved: AppThemePreference,
    @Suppress("UNUSED_PARAMETER") isLoginScreen: Boolean
): AppThemePreference = saved

@Composable
fun HealthyCroppingTheme(
    themePreference: AppThemePreference = AppThemePreference(),
    language: AppLanguage = AppLanguage.BANGLA,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    autoDarkProvider: () -> Boolean = { com.example.data.repository.isAutoDarkHour() },
    content: @Composable () -> Unit
) {
    val useDark = when {
        themePreference.followSystem -> darkTheme
        themePreference.brightnessMode == ThemeBrightnessMode.FOLLOW_SYSTEM -> darkTheme
        themePreference.brightnessMode == ThemeBrightnessMode.LIGHT -> false
        themePreference.brightnessMode == ThemeBrightnessMode.DARK -> true
        themePreference.brightnessMode == ThemeBrightnessMode.AUTO -> autoDarkProvider()
        else -> darkTheme
    }

    val context = LocalContext.current
    var liveWallpaperSeed by remember(context, themePreference.colorSource) {
        mutableStateOf(
            if (themePreference.colorSource is ColorSource.SystemWallpaper) {
                readSystemWallpaperSeedArgb(context)
            } else {
                null
            }
        )
    }

    if (themePreference.colorSource is ColorSource.SystemWallpaper &&
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1
    ) {
        DisposableEffect(context) {
            val wm = runCatching { WallpaperManager.getInstance(context) }.getOrNull()
            val listener = WallpaperManager.OnColorsChangedListener { colors, which ->
                if ((which and WallpaperManager.FLAG_SYSTEM) != 0) {
                    liveWallpaperSeed = colors?.primaryColor?.toArgb()
                        ?: readSystemWallpaperSeedArgb(context)
                }
            }
            if (wm != null) {
                runCatching {
                    wm.addOnColorsChangedListener(listener, Handler(Looper.getMainLooper()))
                }
            }
            onDispose {
                if (wm != null) {
                    runCatching { wm.removeOnColorsChangedListener(listener) }
                }
            }
        }
    }

    val supportsDynamicColor = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = remember(themePreference, useDark, liveWallpaperSeed, supportsDynamicColor, context) {
        when (val source = themePreference.colorSource) {
            ColorSource.Botanical -> {
                if (useDark) ReferenceDarkColorScheme else ReferenceLightColorScheme
            }
            is ColorSource.Preset -> {
                if (useDark) buildDarkColorSchemeFromSeed(source.preset.seedArgb)
                else buildLightColorSchemeFromSeed(source.preset.seedArgb)
            }
            is ColorSource.Custom -> {
                if (useDark) buildDarkColorSchemeFromSeed(source.seedArgb)
                else buildLightColorSchemeFromSeed(source.seedArgb)
            }
            ColorSource.SystemWallpaper -> {
                val seed = liveWallpaperSeed
                when {
                    supportsDynamicColor && useDark -> dynamicDarkColorScheme(context)
                    supportsDynamicColor -> dynamicLightColorScheme(context)
                    seed != null && useDark -> buildDarkColorSchemeFromSeed(seed)
                    seed != null -> buildLightColorSchemeFromSeed(seed)
                    useDark -> ReferenceDarkColorScheme
                    else -> ReferenceLightColorScheme
                }
            }
            is ColorSource.Photo -> {
                if (useDark) buildDarkColorSchemeFromSeed(source.seedArgb)
                else buildLightColorSchemeFromSeed(source.seedArgb)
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

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, themePreference.textScale) {
        Density(
            density = baseDensity.density,
            fontScale = baseDensity.fontScale * themePreference.textScale.multiplier
        )
    }
    val reduceMotion = rememberReduceMotionEnabled()

    val typography = remember(context, language) {
        appTypography(context = context, language = language)
    }

    CompositionLocalProvider(
        LocalUseDarkTheme provides useDark,
        LocalAppTextScale provides themePreference.textScale,
        LocalReduceMotion provides reduceMotion,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = typography,
            shapes = AppShapes,
            content = content
        )
    }
}
