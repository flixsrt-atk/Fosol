package com.example.ui.theme

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.palette.graphics.Palette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

data class ExtractedWallpaperPalette(
    val primaryArgb: Int,
    val swatchesArgb: List<Int>,
    val fromSystemWallpaper: Boolean
)

private val NeutralDarkOnColor = InkDark
private val NeutralLightOnColor = Color.White

private fun contrastRatioBetween(foregroundArgb: Int, backgroundArgb: Int): Double {
    val l1 = ColorUtils.calculateLuminance(foregroundArgb)
    val l2 = ColorUtils.calculateLuminance(backgroundArgb)
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

private fun bestOnColor(backgroundArgb: Int): Color {
    val whiteContrast = contrastRatioBetween(android.graphics.Color.WHITE, backgroundArgb)
    val darkContrast = contrastRatioBetween(NeutralDarkOnColor.toArgb(), backgroundArgb)
    return if (whiteContrast >= darkContrast) NeutralLightOnColor else NeutralDarkOnColor
}

private fun enforceOnColorContrastLight(hsl: FloatArray): Pair<Int, Color> {
    var candidate = ColorUtils.HSLToColor(hsl)
    var steps = 0
    while (steps < 12) {
        val onColor = bestOnColor(candidate)
        if (contrastRatioBetween(onColor.toArgb(), candidate) >= 4.55) {
            return candidate to onColor
        }
        hsl[2] = (hsl[2] - 0.025f).coerceAtLeast(0.14f)
        candidate = ColorUtils.HSLToColor(hsl)
        steps++
    }
    return candidate to bestOnColor(candidate)
}

private fun enforceOnColorContrastDark(hsl: FloatArray): Pair<Int, Color> {
    var candidate = ColorUtils.HSLToColor(hsl)
    var steps = 0
    while (steps < 12) {
        val onColor = bestOnColor(candidate)
        if (contrastRatioBetween(onColor.toArgb(), candidate) >= 4.55) {
            return candidate to onColor
        }
        hsl[2] = (hsl[2] + 0.025f).coerceAtMost(0.86f)
        candidate = ColorUtils.HSLToColor(hsl)
        steps++
    }
    return candidate to bestOnColor(candidate)
}

private fun ensureContainerContrast(containerArgb: Int, preferredLightContainer: Boolean): Color {
    val whiteContrast = contrastRatioBetween(android.graphics.Color.WHITE, containerArgb)
    val darkContrast = contrastRatioBetween(NeutralDarkOnColor.toArgb(), containerArgb)
    val best = if (preferredLightContainer) {
        if (darkContrast >= 4.55 || darkContrast >= whiteContrast) NeutralDarkOnColor else NeutralLightOnColor
    } else {
        val brightInk = Color(0xFFF1F7F3)
        val brightContrast = contrastRatioBetween(brightInk.toArgb(), containerArgb)
        if (brightContrast >= 4.55) brightInk else bestOnColor(containerArgb)
    }
    return best
}

fun normalizeAccentForLightTheme(argb: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    hsl[1] = hsl[1].coerceIn(0.30f, 0.70f)
    hsl[2] = 0.29f
    return enforceOnColorContrastLight(hsl).first
}

fun heroGradientColors(primary: Color): List<Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(primary.toArgb(), hsl)
    val sat = hsl[1].coerceIn(0.30f, 0.65f)
    val startHsl = floatArrayOf(hsl[0], sat, 0.29f)
    var startArgb = ColorUtils.HSLToColor(startHsl)
    var guard = 0
    while (contrastRatioBetween(android.graphics.Color.WHITE, startArgb) < 4.55 && startHsl[2] > 0.14f && guard < 10) {
        startHsl[2] = (startHsl[2] - 0.025f).coerceAtLeast(0.14f)
        startArgb = ColorUtils.HSLToColor(startHsl)
        guard++
    }
    val endHsl = floatArrayOf(hsl[0], sat, (startHsl[2] - 0.08f).coerceAtLeast(0.12f))
    val endArgb = ColorUtils.HSLToColor(endHsl)
    return listOf(Color(startArgb), Color(endArgb))
}

/**
 * Reads the system wallpaper seed without storage permissions or bitmap decoding.
 * Primary source (API 27+): WallpaperManager.getWallpaperColors(FLAG_SYSTEM).primaryColor.
 * Fallback (API 31+): dynamicLightColorScheme(context).primary.
 */
fun readSystemWallpaperSeedArgb(context: Context): Int? {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        val managerSeed = runCatching {
            val wm = WallpaperManager.getInstance(context)
            wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)?.primaryColor?.toArgb()
        }.getOrNull()
        if (managerSeed != null) return managerSeed
    }
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        val dynamicSeed = runCatching {
            dynamicLightColorScheme(context).primary.toArgb()
        }.getOrNull()
        if (dynamicSeed != null) return dynamicSeed
    }
    return null
}

suspend fun extractSeedFromUri(
    context: Context,
    uri: Uri
): Int? {
    val bitmap = withContext(Dispatchers.IO) {
        runCatching {
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val maxSide = max(boundsOpts.outWidth, boundsOpts.outHeight)
            var sampleSize = 1
            if (maxSide > 160) {
                while (maxSide / (sampleSize * 2) >= 120) {
                    sampleSize *= 2
                }
            }
            val decodeOpts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.ARGB_8888
            }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            }
        }.getOrNull()
    } ?: return null

    return try {
        withContext(Dispatchers.Default) {
            extractSeedFromBitmap(bitmap)
        }
    } finally {
        bitmap.recycle()
    }
}

fun extractSeedFromBitmap(bitmap: Bitmap): Int? {
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    val palette = Palette.from(bitmap).generate()
    return palette.vibrantSwatch?.rgb
        ?: palette.dominantSwatch?.rgb
        ?: palette.mutedSwatch?.rgb
        ?: palette.swatches.maxByOrNull { it.population }?.rgb
}

fun extractDominantPaletteFromBitmap(bitmap: Bitmap): ExtractedWallpaperPalette {
    if (bitmap.width <= 0 || bitmap.height <= 0) {
        val fallback = ForestEmerald.toArgb()
        return ExtractedWallpaperPalette(fallback, listOf(fallback), fromSystemWallpaper = false)
    }
    val palette = Palette.from(bitmap).generate()
    val candidates = buildList {
        palette.vibrantSwatch?.rgb?.let(::add)
        palette.dominantSwatch?.rgb?.let(::add)
        palette.darkVibrantSwatch?.rgb?.let(::add)
        palette.lightVibrantSwatch?.rgb?.let(::add)
        palette.mutedSwatch?.rgb?.let(::add)
        palette.swatches.sortedByDescending { it.population }.forEach { add(it.rgb) }
    }.map(::normalizeAccentForLightTheme)

    val distinct = deduplicateSwatches(candidates, limit = 5)
    val finalSwatches = if (distinct.isEmpty()) listOf(ForestEmerald.toArgb()) else distinct
    return ExtractedWallpaperPalette(
        primaryArgb = finalSwatches.first(),
        swatchesArgb = finalSwatches,
        fromSystemWallpaper = false
    )
}

private fun deduplicateSwatches(colors: List<Int>, limit: Int = 5): List<Int> {
    val result = mutableListOf<Int>()
    val hslA = FloatArray(3)
    val hslB = FloatArray(3)
    for (candidate in colors) {
        ColorUtils.colorToHSL(candidate, hslA)
        val tooClose = result.any { existing ->
            ColorUtils.colorToHSL(existing, hslB)
            val rawDiff = abs(hslA[0] - hslB[0])
            val hueDiff = min(rawDiff, 360f - rawDiff)
            val satDiff = abs(hslA[1] - hslB[1])
            hueDiff < 22f && satDiff < 0.18f
        }
        if (!tooClose) {
            result.add(candidate)
            if (result.size >= limit) break
        }
    }
    return result
}

fun buildLightColorSchemeFromSeed(seedArgb: Int): ColorScheme {
    val rawHsl = FloatArray(3)
    ColorUtils.colorToHSL(seedArgb, rawHsl)
    val hue = rawHsl[0]
    val sat = rawHsl[1].coerceIn(0.30f, 0.70f)

    val (primaryArgb, onPrimaryColor) = enforceOnColorContrastLight(floatArrayOf(hue, sat, 0.29f))
    val primaryColor = Color(primaryArgb)

    val primaryContainerArgb = ColorUtils.HSLToColor(
        floatArrayOf(hue, (sat * 0.48f).coerceIn(0.18f, 0.38f), 0.90f)
    )
    val primaryContainer = Color(primaryContainerArgb)
    val onPrimaryContainer = ensureContainerContrast(primaryContainerArgb, preferredLightContainer = true)

    val secondaryHue = (hue + 30f) % 360f
    val (secondaryArgb, onSecondaryColor) = enforceOnColorContrastLight(
        floatArrayOf(secondaryHue, (sat * 0.75f).coerceIn(0.28f, 0.60f), 0.29f)
    )
    val secondaryContainerArgb = ColorUtils.HSLToColor(
        floatArrayOf(secondaryHue, (sat * 0.44f).coerceIn(0.16f, 0.36f), 0.90f)
    )
    val onSecondaryContainer = ensureContainerContrast(secondaryContainerArgb, preferredLightContainer = true)

    val tertiaryHue = (hue + 60f) % 360f
    val (tertiaryArgb, onTertiaryColor) = enforceOnColorContrastLight(
        floatArrayOf(tertiaryHue, (sat * 0.72f).coerceIn(0.24f, 0.58f), 0.29f)
    )
    val tertiaryContainerArgb = ColorUtils.HSLToColor(
        floatArrayOf(tertiaryHue, (sat * 0.44f).coerceIn(0.16f, 0.36f), 0.90f)
    )
    val onTertiaryContainer = ensureContainerContrast(tertiaryContainerArgb, preferredLightContainer = true)

    val whiteArgb = android.graphics.Color.WHITE
    val background = Color(ColorUtils.blendARGB(0xFFF8FAF7.toInt(), primaryArgb, 0.025f))
    val surfaceLow = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.045f))
    val surfaceContainer = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.075f))
    val surfaceHigh = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.105f))
    val surfaceHighest = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.135f))
    val outline = Color(ColorUtils.blendARGB(0xFFC2D4C5.toInt(), primaryArgb, 0.24f))
    val inverseSurface = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (sat * 0.18f).coerceIn(0.06f, 0.14f), 0.14f)))
    val inversePrimary = Color(enforceOnColorContrastDark(floatArrayOf(hue, sat, 0.72f)).first)

    return lightColorScheme(
        primary = primaryColor,
        onPrimary = onPrimaryColor,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = Color(secondaryArgb),
        onSecondary = onSecondaryColor,
        secondaryContainer = Color(secondaryContainerArgb),
        onSecondaryContainer = onSecondaryContainer,
        tertiary = Color(tertiaryArgb),
        onTertiary = onTertiaryColor,
        tertiaryContainer = Color(tertiaryContainerArgb),
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = InkDark,
        surface = PureCard,
        onSurface = InkDark,
        surfaceVariant = surfaceContainer,
        onSurfaceVariant = InkMuted,
        surfaceTint = primaryColor,
        inverseSurface = inverseSurface,
        inverseOnSurface = Color(0xFFF5FAF6),
        surfaceContainerLowest = PureCard,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = outline,
        outlineVariant = outline,
        error = StatusSevereFg,
        onError = Color.White,
        errorContainer = StatusSevereBg,
        onErrorContainer = StatusSevereFg
    )
}

fun buildDarkColorSchemeFromSeed(seedArgb: Int): ColorScheme {
    val rawHsl = FloatArray(3)
    ColorUtils.colorToHSL(seedArgb, rawHsl)
    val hue = rawHsl[0]
    val sat = rawHsl[1].coerceIn(0.30f, 0.70f)

    val (darkPrimaryArgb, darkOnPrimary) = enforceOnColorContrastDark(floatArrayOf(hue, sat, 0.72f))
    val darkPrimary = Color(darkPrimaryArgb)
    val darkPrimaryContainerArgb = ColorUtils.HSLToColor(
        floatArrayOf(hue, (sat * 0.62f).coerceIn(0.24f, 0.44f), 0.16f)
    )
    val darkPrimaryContainer = Color(darkPrimaryContainerArgb)
    val darkOnPrimaryContainer = ensureContainerContrast(darkPrimaryContainerArgb, preferredLightContainer = false)

    val secondaryHue = (hue + 30f) % 360f
    val (darkSecondaryArgb, darkOnSecondary) = enforceOnColorContrastDark(
        floatArrayOf(secondaryHue, (sat * 0.72f).coerceIn(0.26f, 0.58f), 0.72f)
    )
    val darkSecondaryContainerArgb = ColorUtils.HSLToColor(
        floatArrayOf(secondaryHue, (sat * 0.50f).coerceIn(0.20f, 0.36f), 0.17f)
    )
    val darkOnSecondaryContainer = ensureContainerContrast(darkSecondaryContainerArgb, preferredLightContainer = false)

    val tertiaryHue = (hue + 60f) % 360f
    val (darkTertiaryArgb, darkOnTertiary) = enforceOnColorContrastDark(
        floatArrayOf(tertiaryHue, (sat * 0.68f).coerceIn(0.24f, 0.54f), 0.72f)
    )
    val darkTertiaryContainerArgb = ColorUtils.HSLToColor(
        floatArrayOf(tertiaryHue, (sat * 0.46f).coerceIn(0.18f, 0.34f), 0.17f)
    )
    val darkOnTertiaryContainer = ensureContainerContrast(darkTertiaryContainerArgb, preferredLightContainer = false)

    val surfaceSat = (sat * 0.24f).coerceIn(0.08f, 0.18f)
    val canvas = Color(ColorUtils.HSLToColor(floatArrayOf(hue, surfaceSat, 0.055f)))
    val surface = Color(ColorUtils.HSLToColor(floatArrayOf(hue, surfaceSat, 0.098f)))
    val surfaceLow = Color(ColorUtils.HSLToColor(floatArrayOf(hue, surfaceSat, 0.125f)))
    val surfaceContainer = Color(ColorUtils.HSLToColor(floatArrayOf(hue, surfaceSat, 0.155f)))
    val surfaceHigh = Color(ColorUtils.HSLToColor(floatArrayOf(hue, surfaceSat, 0.185f)))
    val surfaceHighest = Color(ColorUtils.HSLToColor(floatArrayOf(hue, surfaceSat, 0.215f)))
    val outline = Color(ColorUtils.HSLToColor(floatArrayOf(hue, (surfaceSat * 1.15f).coerceIn(0.12f, 0.22f), 0.265f)))
    val inversePrimary = Color(enforceOnColorContrastLight(floatArrayOf(hue, sat, 0.29f)).first)

    return darkColorScheme(
        primary = darkPrimary,
        onPrimary = darkOnPrimary,
        primaryContainer = darkPrimaryContainer,
        onPrimaryContainer = darkOnPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = Color(darkSecondaryArgb),
        onSecondary = darkOnSecondary,
        secondaryContainer = Color(darkSecondaryContainerArgb),
        onSecondaryContainer = darkOnSecondaryContainer,
        tertiary = Color(darkTertiaryArgb),
        onTertiary = darkOnTertiary,
        tertiaryContainer = Color(darkTertiaryContainerArgb),
        onTertiaryContainer = darkOnTertiaryContainer,
        background = canvas,
        onBackground = DarkInk,
        surface = surface,
        onSurface = DarkInk,
        surfaceVariant = surfaceContainer,
        onSurfaceVariant = DarkInkMuted,
        surfaceTint = darkPrimary,
        inverseSurface = Color(0xFFE6EFE7),
        inverseOnSurface = InkDark,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = outline,
        outlineVariant = outline,
        error = StatusSevereDarkFg,
        onError = Color(0xFF42100E),
        errorContainer = StatusSevereDarkBg,
        onErrorContainer = StatusSevereDarkFg
    )
}
