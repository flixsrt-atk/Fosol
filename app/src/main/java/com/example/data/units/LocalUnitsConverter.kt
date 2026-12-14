package com.example.data.units

import com.example.data.model.RecommendedProduct
import com.example.i18n.AppLanguage
import java.util.Locale
import kotlin.math.roundToInt

enum class AreaUnit(
    val wireName: String,
    val labelBn: String,
    val labelEn: String,
    val defaultSqMeters: Double
) {
    SHOTOK("SHOTOK", "শতক", "Shotok", 40.4686),
    BIGHA("BIGHA", "বিঘা", "Bigha", 1337.8),
    ACRE("ACRE", "একর", "Acre", 4046.86),
    HECTARE("HECTARE", "হেক্টর", "Hectare", 10_000.0);

    fun label(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) labelBn else labelEn

    companion object {
        const val DEFAULT_SQ_METERS_PER_BIGHA = 1337.8
        const val MIN_SQ_METERS_PER_BIGHA = 600.0
        const val MAX_SQ_METERS_PER_BIGHA = 4000.0

        fun fromWire(raw: String?): AreaUnit =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) } ?: BIGHA
    }
}

enum class DoseDisplayMode(val wireName: String) {
    PER_LITER("PER_LITER"),
    PER_TANK("PER_TANK");

    companion object {
        fun fromWire(raw: String?): DoseDisplayMode =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) } ?: PER_LITER
    }
}

data class LocalUnitSettings(
    val areaUnit: AreaUnit = AreaUnit.BIGHA,
    val sqMetersPerBigha: Double = AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA,
    val doseDisplayMode: DoseDisplayMode = DoseDisplayMode.PER_LITER,
    val sprayerTankLiters: Double = 16.0
) {
    fun sanitized(): LocalUnitSettings = copy(
        sqMetersPerBigha = sqMetersPerBigha.coerceIn(
            AreaUnit.MIN_SQ_METERS_PER_BIGHA,
            AreaUnit.MAX_SQ_METERS_PER_BIGHA
        ),
        sprayerTankLiters = sprayerTankLiters.coerceIn(4.0, 50.0)
    )
}

object LocalUnitsConverter {
    private val PER_LITER_RANGE_REGEX = Regex(
        """(\d+(?:\.\d+)?)\s*(?:[-–to]+\s*(\d+(?:\.\d+)?))?\s*(ml|m\.?l\.?|লি\.?|মি\.?লি\.?|g|gm|grams?|গ্রাম|কেজি|kg)\s*(?:/|per|প্রতি)\s*(?:1\s*)?(?:l|liter|litre|লিটার)""",
        RegexOption.IGNORE_CASE
    )

    fun sqMetersPerUnit(unit: AreaUnit, sqMetersPerBigha: Double = AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA): Double =
        when (unit) {
            AreaUnit.BIGHA -> sqMetersPerBigha.coerceIn(
                AreaUnit.MIN_SQ_METERS_PER_BIGHA,
                AreaUnit.MAX_SQ_METERS_PER_BIGHA
            )
            else -> unit.defaultSqMeters
        }

    fun toSqMeters(
        value: Double,
        unit: AreaUnit,
        sqMetersPerBigha: Double = AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA
    ): Double = value.coerceAtLeast(0.0) * sqMetersPerUnit(unit, sqMetersPerBigha)

    fun fromSqMeters(
        sqMeters: Double,
        targetUnit: AreaUnit,
        sqMetersPerBigha: Double = AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA
    ): Double {
        val unitSqM = sqMetersPerUnit(targetUnit, sqMetersPerBigha)
        return (sqMeters.coerceAtLeast(0.0) / unitSqM)
    }

    fun convertArea(
        value: Double,
        fromUnit: AreaUnit,
        toUnit: AreaUnit,
        sqMetersPerBigha: Double = AreaUnit.DEFAULT_SQ_METERS_PER_BIGHA
    ): Double {
        if (fromUnit == toUnit) return value.coerceAtLeast(0.0)
        return fromSqMeters(toSqMeters(value, fromUnit, sqMetersPerBigha), toUnit, sqMetersPerBigha)
    }

    fun formatArea(
        value: Double,
        storedUnit: AreaUnit,
        displaySettings: LocalUnitSettings,
        language: AppLanguage
    ): String {
        val converted = convertArea(
            value = value,
            fromUnit = storedUnit,
            toUnit = displaySettings.areaUnit,
            sqMetersPerBigha = displaySettings.sqMetersPerBigha
        )
        val formattedNumber = formatCompactDecimal(converted)
        return "$formattedNumber ${displaySettings.areaUnit.label(language)}"
    }

    /**
     * Converts/displays doses strictly for verified [RecommendedProduct] entries originating from
     * ApprovedProductCatalog. Unverified/TODO entries are returned untouched with safety framing.
     */
    fun formatVerifiedProductDose(
        product: RecommendedProduct,
        settings: LocalUnitSettings,
        language: AppLanguage
    ): String {
        val raw = product.doseGuide.trim()
        if (raw.isBlank()) return ""
        if (raw.contains("TODO", ignoreCase = true) ||
            product.id.equals("custom", ignoreCase = true) ||
            product.title.contains("TODO", ignoreCase = true)
        ) {
            return raw
        }

        val cleanSettings = settings.sanitized()
        if (cleanSettings.doseDisplayMode == DoseDisplayMode.PER_LITER) {
            return raw
        }

        val normalizedInput = replaceBanglaDigits(raw)
        val match = PER_LITER_RANGE_REGEX.find(normalizedInput) ?: return raw
        val minVal = match.groupValues[1].toDoubleOrNull() ?: return raw
        val maxVal = match.groupValues[2].toDoubleOrNull()
        val unitRaw = match.groupValues[3].lowercase(Locale.US)
        val tankLiters = cleanSettings.sprayerTankLiters
        val tankLabel = formatCompactDecimal(tankLiters)

        val unitText = when {
            unitRaw.contains("kg") || unitRaw.contains("কেজি") ->
                if (language == AppLanguage.BANGLA) "কেজি" else "kg"
            unitRaw.startsWith("g") || unitRaw.contains("গ্রাম") ->
                if (language == AppLanguage.BANGLA) "গ্রাম" else "g"
            else ->
                if (language == AppLanguage.BANGLA) "মি.লি." else "ml"
        }

        val scaledMin = formatCompactDecimal(minVal * tankLiters)
        val amountStr = if (maxVal != null && maxVal > minVal) {
            val scaledMax = formatCompactDecimal(maxVal * tankLiters)
            "$scaledMin–$scaledMax $unitText"
        } else {
            "$scaledMin $unitText"
        }

        return if (language == AppLanguage.BANGLA) {
            "$amountStr / $tankLabel লি. স্প্রেয়ার ট্যাংক ($raw)"
        } else {
            "$amountStr / ${tankLabel}L sprayer tank ($raw)"
        }
    }

    fun formatCompactDecimal(value: Double): String {
        val roundedTwo = (value * 100.0).roundToInt() / 100.0
        val asLong = roundedTwo.toLong()
        return if (kotlin.math.abs(roundedTwo - asLong.toDouble()) < 0.005) {
            asLong.toString()
        } else {
            String.format(Locale.US, "%.2f", roundedTwo).trimEnd('0').trimEnd('.')
        }
    }

    private fun replaceBanglaDigits(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val mapped = when (ch) {
                '০' -> '0'
                '১' -> '1'
                '২' -> '2'
                '৩' -> '3'
                '৪' -> '4'
                '৫' -> '5'
                '৬' -> '6'
                '৭' -> '7'
                '৮' -> '8'
                '৯' -> '9'
                else -> ch
            }
            sb.append(mapped)
        }
        return sb.toString()
    }
}
