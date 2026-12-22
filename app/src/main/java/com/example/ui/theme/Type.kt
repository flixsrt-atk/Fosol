package com.example.ui.theme

import android.content.Context
import android.graphics.Typeface
import android.graphics.fonts.Font as PlatformFont
import android.graphics.fonts.FontFamily as PlatformFontFamily
import android.graphics.fonts.FontStyle as PlatformFontStyle
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.material3.Typography
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.i18n.AppLanguage

// Static Google Sans Flex instances (works natively on API 24+; no variable-font API 26 requirement)
val GoogleSansFlexFontFamily = FontFamily(
    Font(R.font.google_sans_flex_regular, FontWeight.Normal),
    Font(R.font.google_sans_flex_medium, FontWeight.Medium),
    Font(R.font.google_sans_flex_semibold, FontWeight.SemiBold),
    Font(R.font.google_sans_flex_bold, FontWeight.Bold)
)

// Kalpurush only ships a Regular weight. Declaring it across Normal..Bold prevents
// Minikin/Compose from synthesizing smeared fake bold strokes on Bangla headings.
val KalpurushFontFamily = FontFamily(
    Font(R.font.kalpurush, FontWeight.Normal),
    Font(R.font.kalpurush, FontWeight.Medium),
    Font(R.font.kalpurush, FontWeight.SemiBold),
    Font(R.font.kalpurush, FontWeight.Bold)
)

data class AppFontFamilies(
    val regular: FontFamily,
    val medium: FontFamily,
    val semiBold: FontFamily,
    val bold: FontFamily
)

@Volatile
private var cachedApi29FallbackFamilies: AppFontFamilies? = null

@RequiresApi(Build.VERSION_CODES.Q)
private fun buildApi29FallbackFamilies(context: Context): AppFontFamilies {
    cachedApi29FallbackFamilies?.let { return it }
    synchronized(AppFontFamilies::class.java) {
        cachedApi29FallbackFamilies?.let { return it }
        val res = context.applicationContext.resources
        // Google Sans Flex FIRST (no Bengali glyphs), Kalpurush SECOND (fallback for Bengali).
        val googleSansFlexPlatform = PlatformFontFamily.Builder(
            PlatformFont.Builder(res, R.font.google_sans_flex_regular)
                .setWeight(PlatformFontStyle.FONT_WEIGHT_NORMAL)
                .setSlant(PlatformFontStyle.FONT_SLANT_UPRIGHT)
                .build()
        )
            .addFont(
                PlatformFont.Builder(res, R.font.google_sans_flex_medium)
                    .setWeight(PlatformFontStyle.FONT_WEIGHT_MEDIUM)
                    .setSlant(PlatformFontStyle.FONT_SLANT_UPRIGHT)
                    .build()
            )
            .addFont(
                PlatformFont.Builder(res, R.font.google_sans_flex_semibold)
                    .setWeight(PlatformFontStyle.FONT_WEIGHT_SEMI_BOLD)
                    .setSlant(PlatformFontStyle.FONT_SLANT_UPRIGHT)
                    .build()
            )
            .addFont(
                PlatformFont.Builder(res, R.font.google_sans_flex_bold)
                    .setWeight(PlatformFontStyle.FONT_WEIGHT_BOLD)
                    .setSlant(PlatformFontStyle.FONT_SLANT_UPRIGHT)
                    .build()
            )
            .build()

        // Register Kalpurush at each target weight so Bangla glyphs render cleanly without fake bold.
        // Font.Builder(Font) is API 31+; reuse it there and fall back to resource builder on API 29-30.
        val kalpurushBase = PlatformFont.Builder(res, R.font.kalpurush)
            .setWeight(PlatformFontStyle.FONT_WEIGHT_NORMAL)
            .setSlant(PlatformFontStyle.FONT_SLANT_UPRIGHT)
            .build()
        fun kalpurushWeight(weight: Int): PlatformFont {
            val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PlatformFont.Builder(kalpurushBase)
            } else {
                PlatformFont.Builder(res, R.font.kalpurush)
            }
            return builder
                .setWeight(weight)
                .setSlant(PlatformFontStyle.FONT_SLANT_UPRIGHT)
                .build()
        }
        val kalpurushPlatform = PlatformFontFamily.Builder(kalpurushBase)
            .addFont(kalpurushWeight(PlatformFontStyle.FONT_WEIGHT_MEDIUM))
            .addFont(kalpurushWeight(PlatformFontStyle.FONT_WEIGHT_SEMI_BOLD))
            .addFont(kalpurushWeight(PlatformFontStyle.FONT_WEIGHT_BOLD))
            .build()

        fun buildWeight(weight: Int): FontFamily = FontFamily(
            Typeface.CustomFallbackBuilder(googleSansFlexPlatform)
                .addCustomFallback(kalpurushPlatform)
                .setStyle(PlatformFontStyle(weight, PlatformFontStyle.FONT_SLANT_UPRIGHT))
                .build()
        )

        return AppFontFamilies(
            regular = buildWeight(PlatformFontStyle.FONT_WEIGHT_NORMAL),
            medium = buildWeight(PlatformFontStyle.FONT_WEIGHT_MEDIUM),
            semiBold = buildWeight(PlatformFontStyle.FONT_WEIGHT_SEMI_BOLD),
            bold = buildWeight(PlatformFontStyle.FONT_WEIGHT_BOLD)
        ).also { cachedApi29FallbackFamilies = it }
    }
}

fun warmUpAppFonts(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        runCatching { buildApi29FallbackFamilies(context) }
    }
}

fun appFontFamilies(context: Context?, language: AppLanguage): AppFontFamilies {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && context != null) {
        runCatching { buildApi29FallbackFamilies(context) }
            .getOrNull()
            ?.let { return it }
    }
    // API 24–28 (and fallback): choose font family by active app language.
    val family = if (language == AppLanguage.BANGLA) {
        KalpurushFontFamily
    } else {
        GoogleSansFlexFontFamily
    }
    return AppFontFamilies(
        regular = family,
        medium = family,
        semiBold = family,
        bold = family
    )
}

private val BanglaSafePlatformStyle = PlatformTextStyle(includeFontPadding = true)

private fun appTextStyle(
    fontFamily: FontFamily,
    fontWeight: FontWeight,
    fontSizeSp: Float,
    lineHeightSp: Float,
    letterSpacingSp: Float = 0f
): TextStyle = TextStyle(
    fontFamily = fontFamily,
    fontWeight = fontWeight,
    fontSize = fontSizeSp.sp,
    lineHeight = lineHeightSp.sp,
    letterSpacing = letterSpacingSp.sp,
    // Prevents fake bold smearing on Kalpurush while preserving real static Google Sans Flex weights.
    fontSynthesis = FontSynthesis.None,
    platformStyle = BanglaSafePlatformStyle
)

// Generous lineHeight matches Kalpurush metrics (hhea 1000/-400/175 on 1000 upm = 1.575x)
// so Bangla vowel signs and conjuncts (কার / ফলা) never clip.
fun appTypography(context: Context?, language: AppLanguage): Typography {
    val families = appFontFamilies(context, language)
    return Typography(
        displayLarge = appTextStyle(families.bold, FontWeight.Bold, 44f, 64f, -0.25f),
        displayMedium = appTextStyle(families.bold, FontWeight.Bold, 36f, 54f),
        displaySmall = appTextStyle(families.bold, FontWeight.Bold, 28f, 44f),
        headlineLarge = appTextStyle(families.bold, FontWeight.Bold, 26f, 40f),
        headlineMedium = appTextStyle(families.bold, FontWeight.Bold, 24f, 38f),
        headlineSmall = appTextStyle(families.bold, FontWeight.Bold, 21f, 34f),
        titleLarge = appTextStyle(families.bold, FontWeight.Bold, 20f, 32f),
        titleMedium = appTextStyle(families.semiBold, FontWeight.SemiBold, 17f, 28f),
        titleSmall = appTextStyle(families.bold, FontWeight.Bold, 15f, 25f),
        bodyLarge = appTextStyle(families.regular, FontWeight.Normal, 16f, 26f),
        bodyMedium = appTextStyle(families.regular, FontWeight.Normal, 15f, 24f),
        bodySmall = appTextStyle(families.regular, FontWeight.Normal, 13.5f, 22f),
        labelLarge = appTextStyle(families.semiBold, FontWeight.SemiBold, 14f, 22f),
        labelMedium = appTextStyle(families.medium, FontWeight.Medium, 13f, 21f),
        labelSmall = appTextStyle(families.medium, FontWeight.Medium, 12f, 19f)
    )
}

val Typography: Typography = appTypography(context = null, language = AppLanguage.BANGLA)
