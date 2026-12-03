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

fun normalizeAccentForLightTheme(argb: Int): Int {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(argb, hsl)
    if (hsl[1] > 0.05f) {
        hsl[1] = hsl[1].coerceIn(0.28f, 0.72f)
    }
    hsl[2] = hsl[2].coerceIn(0.24f, 0.36f)
    var candidate = ColorUtils.HSLToColor(hsl)
    var steps = 0
    while (ColorUtils.calculateLuminance(candidate) > 0.168 && hsl[2] > 0.16f && steps < 10) {
        hsl[2] = (hsl[2] - 0.025f).coerceAtLeast(0.16f)
        candidate = ColorUtils.HSLToColor(hsl)
        steps++
    }
    return candidate
}

fun heroGradientColors(primary: Color): List<Color> {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(primary.toArgb(), hsl)
    val startL = 0.29f
    val endL = 0.21f
    val sat = if (hsl[1] < 0.08f) hsl[1] else hsl[1].coerceIn(0.30f, 0.65f)
    val start = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], sat, startL)))
    val end = Color(ColorUtils.HSLToColor(floatArrayOf(hsl[0], sat, endL)))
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
    val onPrimaryColor = if (ColorUtils.calculateLuminance(primaryArgb) > 0.25) InkDark else Color.White

    val baseHsl = FloatArray(3)
    ColorUtils.colorToHSL(primaryArgb, baseHsl)

    val containerHsl = floatArrayOf(baseHsl[0], (baseHsl[1] * 0.50f).coerceIn(0.14f, 0.40f), 0.91f)
    val primaryContainer = Color(ColorUtils.HSLToColor(containerHsl))
    val onPrimaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (baseHsl[1] * 0.55f).coerceIn(0.12f, 0.45f), 0.10f)))

    val tertiaryHue = (baseHsl[0] - 28f + 360f) % 360f
    val tertiary = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (baseHsl[1] * 0.72f).coerceIn(0.18f, 0.50f), 0.31f)))
    val tertiaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (baseHsl[1] * 0.42f).coerceIn(0.12f, 0.36f), 0.91f)))

    val warmCanvasBase = 0xFFF8FAF7.toInt()
    val warmBorderBase = 0xFFC2D4C5.toInt()
    val whiteArgb = android.graphics.Color.WHITE
    val background = Color(ColorUtils.blendARGB(warmCanvasBase, primaryArgb, 0.015f))
    val surfaceLow = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.055f))
    val surfaceVariant = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.088f))
    val surfaceHigh = Color(ColorUtils.blendARGB(whiteArgb, primaryArgb, 0.125f))
    val outline = Color(ColorUtils.blendARGB(warmBorderBase, primaryArgb, 0.22f))

    return lightColorScheme(
        primary = primaryColor,
        onPrimary = onPrimaryColor,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = HarvestAmber,
        onSecondary = Color.White,
        secondaryContainer = WarmGoldContainer,
        onSecondaryContainer = DeepAmber,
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

    val sat = baseHsl[1].coerceIn(0.32f, 0.68f)
    val darkPrimary = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], sat, 0.68f)))
    val darkOnPrimary = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], sat, 0.10f)))
    val darkPrimaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (sat * 0.65f).coerceIn(0.18f, 0.45f), 0.14f)))

    val tertiaryHue = (baseHsl[0] - 28f + 360f) % 360f
    val darkTertiary = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (sat * 0.62f).coerceIn(0.16f, 0.44f), 0.68f)))
    val darkTertiaryContainer = Color(ColorUtils.HSLToColor(floatArrayOf(tertiaryHue, (sat * 0.45f).coerceIn(0.12f, 0.34f), 0.16f)))

    val surfaceSat = (sat * 0.24f).coerceIn(0.08f, 0.18f)
    val canvas = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.055f)))
    val surface = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.098f)))
    val surfaceLow = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (surfaceSat * 1.05f), 0.128f)))
    val surfaceVariant = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.158f)))
    val surfaceHigh = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], surfaceSat, 0.195f)))
    val outline = Color(ColorUtils.HSLToColor(floatArrayOf(baseHsl[0], (surfaceSat * 1.15f).coerceIn(0.10f, 0.22f), 0.26f)))

    return darkColorScheme(
        primary = darkPrimary,
        onPrimary = darkOnPrimary,
        primaryContainer = darkPrimaryContainer,
        onPrimaryContainer = DarkOnPrimaryContainer,
        secondary = DarkSecondary,
        onSecondary = DarkOnSecondary,
        secondaryContainer = DarkSecondaryContainer,
        onSecondaryContainer = DarkOnSecondaryContainer,
        tertiary = darkTertiary,
        onTertiary = Color(0xFF061B16),
        tertiaryContainer = darkTertiaryContainer,
        onTertiaryContainer = Color(0xFFEAF7F2),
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
        error = StatusSevereDarkFg,
        onError = Color(0xFF42100E),
        errorContainer = StatusSevereDarkBg,
        onErrorContainer = StatusSevereDarkFg
    )
}
