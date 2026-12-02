package com.example.ui.theme

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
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

data class CuratedThemeProfile(
    val id: String,
    val primaryArgb: Int,
    val accentArgb: Int,
    val softContainerArgb: Int
)

val CuratedThemeProfiles: List<CuratedThemeProfile> = listOf(
    CuratedThemeProfile(
        id = "sage",
        primaryArgb = 0xFF729457.toInt(),
        accentArgb = 0xFF4F7B6C.toInt(),
        softContainerArgb = 0xFFEAF2E3.toInt()
    ),
    CuratedThemeProfile(
        id = "emerald",
        primaryArgb = 0xFF1F6E4A.toInt(),
        accentArgb = 0xFF3A8F73.toInt(),
        softContainerArgb = 0xFFE0F2EA.toInt()
    ),
    CuratedThemeProfile(
        id = "teal",
        primaryArgb = 0xFF1A6D7A.toInt(),
        accentArgb = 0xFF488B8F.toInt(),
        softContainerArgb = 0xFFDFEFF2.toInt()
    ),
    CuratedThemeProfile(
        id = "cobalt",
        primaryArgb = 0xFF335B96.toInt(),
        accentArgb = 0xFF567EB8.toInt(),
        softContainerArgb = 0xFFE3EBF7.toInt()
    ),
    CuratedThemeProfile(
        id = "harvest",
        primaryArgb = 0xFF9C6324.toInt(),
        accentArgb = 0xFF5F8245.toInt(),
        softContainerArgb = 0xFFF6ECDD.toInt()
    ),
    CuratedThemeProfile(
        id = "terracotta",
        primaryArgb = 0xFFA34B38.toInt(),
        accentArgb = 0xFF5B7E4B.toInt(),
        softContainerArgb = 0xFFF7E7E2.toInt()
    )
)

val PresetThemeSwatchesArgb: List<Int> = CuratedThemeProfiles.map { it.primaryArgb }

fun normalizeAccentForLightTheme(argb: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    if (hsl[1] > 0.05f) {
        hsl[1] = hsl[1].coerceIn(0.28f, 0.72f)
    }
    hsl[2] = hsl[2].coerceIn(0.30f, 0.45f)
    return ColorUtils.HSLToColor(hsl)
}

fun heroGradientColors(primary: Color): List<Color> {
    val base = primary.toArgb()
    val start = Color(ColorUtils.blendARGB(base, android.graphics.Color.WHITE, 0.10f))
    val end = Color(ColorUtils.blendARGB(base, android.graphics.Color.BLACK, 0.18f))
    return listOf(start, end)
}

fun readSystemWallpaperPalette(context: Context, isDark: Boolean = false): ExtractedWallpaperPalette? {
    val collected = mutableListOf<Int>()
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
        runCatching {
            val wm = WallpaperManager.getInstance(context)
            val wpColors = wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                ?: wm.getWallpaperColors(WallpaperManager.FLAG_LOCK)
            if (wpColors != null) {
                collected.add(normalizeAccentForLightTheme(wpColors.primaryColor.toArgb()))
                wpColors.secondaryColor?.let {
                    collected.add(normalizeAccentForLightTheme(it.toArgb()))
                }
                wpColors.tertiaryColor?.let {
                    collected.add(normalizeAccentForLightTheme(it.toArgb()))
                }
            }
        }
    }

    if (collected.isEmpty() && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        runCatching {
            val dynamic = if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            collected.add(normalizeAccentForLightTheme(dynamic.primary.toArgb()))
            collected.add(normalizeAccentForLightTheme(dynamic.secondary.toArgb()))
            collected.add(normalizeAccentForLightTheme(dynamic.tertiary.toArgb()))
        }
    }

    val distinct = deduplicateSwatches(collected)
    if (distinct.isEmpty()) return null
    return ExtractedWallpaperPalette(
        primaryArgb = distinct.first(),
        swatchesArgb = distinct,
        fromSystemWallpaper = true
    )
}

suspend fun extractDominantPaletteFromUri(
    context: Context,
    uri: Uri
): ExtractedWallpaperPalette? = withContext(Dispatchers.IO) {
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
        val bitmap = context.contentResolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return@runCatching null
        try {
            extractDominantPaletteFromBitmap(bitmap)
        } finally {
            bitmap.recycle()
        }
    }.getOrNull()
}

fun extractDominantPaletteFromBitmap(bitmap: Bitmap): ExtractedWallpaperPalette {
    val w = bitmap.width.coerceAtLeast(1)
    val h = bitmap.height.coerceAtLeast(1)
    val stepX = max(1, w / 48)
    val stepY = max(1, h / 48)

    val numHueBins = 24
    val neutralBin = numHueBins
    val totalBins = numHueBins + 1

    val binWeights = DoubleArray(totalBins)
    val binR = DoubleArray(totalBins)
    val binG = DoubleArray(totalBins)
    val binB = DoubleArray(totalBins)
    val hsl = FloatArray(3)

    for (y in 0 until h step stepY) {
        for (x in 0 until w step stepX) {
            val px = bitmap.getPixel(x, y)
            if (android.graphics.Color.alpha(px) < 128) continue
            ColorUtils.colorToHSL(px, hsl)
            val sat = hsl[1]
            val lum = hsl[2]
            val lumWeight = when {
                lum < 0.08f || lum > 0.93f -> 0.15
                else -> 1.0
            }
            val weight = if (sat < 0.12f) {
                0.20 * lumWeight
            } else {
                (0.45 + sat * 2.4) * lumWeight
            }
            val bin = if (sat < 0.12f) {
                neutralBin
            } else {
                ((hsl[0] / 360f) * numHueBins).toInt().coerceIn(0, numHueBins - 1)
            }
            binWeights[bin] += weight
            binR[bin] += android.graphics.Color.red(px) * weight
            binG[bin] += android.graphics.Color.green(px) * weight
            binB[bin] += android.graphics.Color.blue(px) * weight
        }
    }

    val rankedCandidates = (0 until totalBins)
        .filter { binWeights[it] > 0.0 }
        .sortedByDescending { binWeights[it] }
        .map { bin ->
            val wt = binWeights[bin]
            val r = (binR[bin] / wt).toInt().coerceIn(0, 255)
            val g = (binG[bin] / wt).toInt().coerceIn(0, 255)
            val b = (binB[bin] / wt).toInt().coerceIn(0, 255)
            normalizeAccentForLightTheme(android.graphics.Color.rgb(r, g, b))
        }

    val swatches = deduplicateSwatches(rankedCandidates, limit = 5)
    val primary = swatches.firstOrNull() ?: ForestEmerald.toArgb()
    return ExtractedWallpaperPalette(
        primaryArgb = primary,
        swatchesArgb = if (swatches.isEmpty()) listOf(primary) else swatches,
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
    val primaryArgb = normalizeAccentForLightTheme(seedArgb)
    val primaryColor = Color(primaryArgb)
    val onPrimaryColor = if (ColorUtils.calculateLuminance(primaryArgb) > 0.48) InkDark else Color.White

    val baseHsl = FloatArray(3)
    ColorUtils.colorToHSL(primaryArgb, baseHsl)

    val containerHsl = floatArrayOf(baseHsl[0], (baseHsl[1] * 0.55f).coerceIn(0.14f, 0.44f), 0.91f)
    val primaryContainer = Color(ColorUtils.HSLToColor(containerHsl))
    val onPrimaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (baseHsl[1] * 0.65f).coerceIn(0.16f, 0.55f), 0.18f)))

    val secondaryHue = (baseHsl[0] + 18f) % 360f
    val secondary = Color(ColorUtils.HSLToColor(floatArrayOf(secondaryHue, (baseHsl[1] * 0.78f).coerceIn(0.16f, 0.52f), 0.42f)))
    val secondaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(secondaryHue, (baseHsl[1] * 0.42f).coerceIn(0.12f, 0.36f), 0.93f)))
    val onSecondaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(secondaryHue, 0.40f, 0.19f)))

    val tertiaryHue = (baseHsl[0] - 28f + 360f) % 360f
    val tertiary = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (baseHsl[1] * 0.72f).coerceIn(0.18f, 0.50f), 0.40f)))
    val tertiaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (baseHsl[1] * 0.42f).coerceIn(0.12f, 0.36f), 0.91f)))

    val warmCanvasBase = 0xFFF8F9F7.toInt()
    val warmBorderBase = 0xFFD4DBD0.toInt()
    val whiteArgb = android.graphics.Color.WHITE
    val background = Color(ColorUtils.blendARGB(warmCanvasBase, primaryArgb, 0.025f))
    val surfaceLow = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.055f))
    val surfaceVariant = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.088f))
    val surfaceHigh = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.125f))
    val outline = Color(ColorUtils.blendARGB(warmBorderBase, primaryArgb, 0.22f))

    return lightColorScheme(
        primary = primaryColor,
        onPrimary = onPrimaryColor,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = Color.White,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = Color.White,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onPrimaryContainer,
        background = background,
        onBackground = InkDark,
        surface = PureCard,
        onSurface = InkDark,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = InkMuted,
        surfaceContainerLowest = PureCard,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceVariant,
        surfaceContainerHigh = surfaceHigh,
        outline = outline,
        outlineVariant = outline,
        error = StatusSevereFg,
        onError = Color.White,
        errorContainer = StatusSevereBg,
        onErrorContainer = StatusSevereFg
    )
}

fun buildDarkColorSchemeFromSeed(seedArgb: Int): ColorScheme {
    val baseHsl = FloatArray(3)
    ColorUtils.colorToHSL(normalizeAccentForLightTheme(seedArgb), baseHsl)

    val sat = baseHsl[1].coerceIn(0.28f, 0.64f)
    val darkPrimary = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], sat, 0.70f)))
    val darkOnPrimary = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], sat, 0.12f)))
    val darkPrimaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (sat * 0.68f).coerceIn(0.16f, 0.45f), 0.22f)))
    val darkOnPrimaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (sat * 0.52f).coerceIn(0.14f, 0.44f), 0.90f)))

    val secondaryHue = (baseHsl[0] + 18f) % 360f
    val darkSecondary = Color(ColorUtils.HSLToColor(floatArrayOf(secondaryHue, (sat * 0.68f).coerceIn(0.16f, 0.46f), 0.72f)))
    val darkSecondaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(secondaryHue, (sat * 0.46f).coerceIn(0.12f, 0.34f), 0.20f)))

    val tertiaryHue = (baseHsl[0] - 28f + 360f) % 360f
    val darkTertiary = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (sat * 0.62f).coerceIn(0.16f, 0.44f), 0.68f)))
    val darkTertiaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (sat * 0.45f).coerceIn(0.12f, 0.34f), 0.20f)))

    val surfaceSat = (sat * 0.22f).coerceIn(0.06f, 0.15f)
    val canvas = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.068f)))
    val surface = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.108f)))
    val surfaceLow = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (surfaceSat * 1.05f), 0.138f)))
    val surfaceVariant = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.168f)))
    val surfaceHigh = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.205f)))
    val outline = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (surfaceSat * 1.1f).coerceIn(0.08f, 0.18f), 0.295f)))

    return darkColorScheme(
        primary = darkPrimary,
        onPrimary = darkOnPrimary,
        primaryContainer = darkPrimaryContainer,
        onPrimaryContainer = darkOnPrimaryContainer,
        secondary = darkSecondary,
        onSecondary = darkOnPrimary,
        secondaryContainer = darkSecondaryContainer,
        onSecondaryContainer = WarmGoldContainer,
        tertiary = darkTertiary,
        onTertiary = Color(0xFF0A2620),
        tertiaryContainer = darkTertiaryContainer,
        onTertiaryContainer = Color(0xFFD5EFE6),
        background = canvas,
        onBackground = DarkInk,
        surface = surface,
        onSurface = DarkInk,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = DarkInkMuted,
        surfaceContainerLowest = canvas,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceVariant,
        surfaceContainerHigh = surfaceHigh,
        outline = outline,
        outlineVariant = outline,
        error = Color(0xFFF5A39E),
        onError = Color(0xFF42100E),
        errorContainer = Color(0xFF4F1D1B),
        onErrorContainer = Color(0xFFFCE2E0)
    )
}
