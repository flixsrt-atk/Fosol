package com.example.data.offline

import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.AgronomyGuideCatalog
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.VisualSymptomProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

data class OfflinePreliminaryReport(
    val cropType: CropType,
    val cropVariety: String? = null,
    val farmerNotes: String? = null,
    val greenHealthyPct: Int,
    val yellowChlorosisPct: Int,
    val darkLesionPct: Int,
    val whiteMoldPct: Int,
    val avgBrightnessPct: Int,
    val inferredProfile: VisualSymptomProfile,
    val activeProfile: VisualSymptomProfile,
    val matchedGuides: List<DiseaseGuideEntry>
) {
    val lowLightWarning: Boolean
        get() = avgBrightnessPct < 24
}

class OfflineCropAnalyzer {

    suspend fun analyze(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String? = null,
        farmerNotes: String? = null,
        selectedProfile: VisualSymptomProfile? = null
    ): OfflinePreliminaryReport = withContext(Dispatchers.Default) {
        val width = bitmap.width.coerceAtLeast(1)
        val height = bitmap.height.coerceAtLeast(1)
        val step = max(1, max(width, height) / 96)

        val hsv = FloatArray(3)
        var totalSamples = 0
        var greenCount = 0
        var yellowCount = 0
        var darkSpotCount = 0
        var whiteMoldCount = 0
        var brightnessSum = 0.0

        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val pixel = bitmap.getPixel(x, y)
                Color.colorToHSV(pixel, hsv)
                val hue = hsv[0]
                val sat = hsv[1]
                val value = hsv[2]

                brightnessSum += value
                totalSamples++

                when {
                    sat < 0.16f && value >= 0.72f -> whiteMoldCount++
                    value < 0.24f || (hue in 0f..34f && sat >= 0.20f && value < 0.56f) -> darkSpotCount++
                    hue in 28f..66f && sat >= 0.22f && value >= 0.24f -> yellowCount++
                    hue in 66f..168f && sat >= 0.16f && value >= 0.18f -> greenCount++
                }
                x += step
            }
            y += step
        }

        val denom = totalSamples.coerceAtLeast(1)
        val greenPct = ((greenCount * 100f) / denom).toInt().coerceIn(0, 100)
        val yellowPct = ((yellowCount * 100f) / denom).toInt().coerceIn(0, 100)
        val darkPct = ((darkSpotCount * 100f) / denom).toInt().coerceIn(0, 100)
        val whitePct = ((whiteMoldCount * 100f) / denom).toInt().coerceIn(0, 100)
        val brightnessPct = (((brightnessSum / denom) * 100.0)).toInt().coerceIn(0, 100)

        val inferred = inferSymptomProfile(
            cropType = cropType,
            farmerNotes = farmerNotes,
            greenPct = greenPct,
            yellowPct = yellowPct,
            darkPct = darkPct,
            whitePct = whitePct
        )
        val active = selectedProfile ?: inferred
        val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
        val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }
        val guides = matchGuides(cropType, cleanVariety, cleanNotes, active)

        OfflinePreliminaryReport(
            cropType = cropType,
            cropVariety = cleanVariety,
            farmerNotes = cleanNotes,
            greenHealthyPct = greenPct,
            yellowChlorosisPct = yellowPct,
            darkLesionPct = darkPct,
            whiteMoldPct = whitePct,
            avgBrightnessPct = brightnessPct,
            inferredProfile = inferred,
            activeProfile = active,
            matchedGuides = guides
        )
    }

    fun rematchWithProfile(
        report: OfflinePreliminaryReport,
        profile: VisualSymptomProfile
    ): OfflinePreliminaryReport {
        return report.copy(
            activeProfile = profile,
            matchedGuides = matchGuides(report.cropType, report.cropVariety, report.farmerNotes, profile)
        )
    }

    private fun inferSymptomProfile(
        cropType: CropType,
        farmerNotes: String?,
        greenPct: Int,
        yellowPct: Int,
        darkPct: Int,
        whitePct: Int
    ): VisualSymptomProfile {
        val noteLower = farmerNotes.orEmpty().lowercase()
        if (noteLower.contains("curl") || noteLower.contains("কোঁকড়") || noteLower.contains("কুঁকড়")) {
            return VisualSymptomProfile.LEAF_CURL
        }
        if (noteLower.contains("white") || noteLower.contains("powder") || noteLower.contains("সাদা")) {
            return VisualSymptomProfile.WHITE_MOLD
        }
        if (noteLower.contains("yellow") || noteLower.contains("হলুদ")) {
            return VisualSymptomProfile.YELLOWING
        }
        return when {
            whitePct >= 14 && whitePct >= darkPct -> VisualSymptomProfile.WHITE_MOLD
            darkPct >= 14 && darkPct >= yellowPct -> VisualSymptomProfile.DARK_SPOTS
            yellowPct >= 14 -> VisualSymptomProfile.YELLOWING
            cropType == CropType.CHILI && (yellowPct >= 8 || greenPct < 45) -> VisualSymptomProfile.LEAF_CURL
            else -> VisualSymptomProfile.DARK_SPOTS
        }
    }

    private fun matchGuides(
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        profile: VisualSymptomProfile
    ): List<DiseaseGuideEntry> {
        val cropEntries = AgronomyGuideCatalog.entries.filter { it.cropType == cropType }
        val pool = if (cropEntries.isNotEmpty()) cropEntries else AgronomyGuideCatalog.entries
        val contextTokens = listOfNotNull(cropVariety, farmerNotes)
            .joinToString(" ")
            .lowercase()
            .split(Regex("[\\s,/()\\-]+"))
            .filter { it.length >= 3 }

        return pool.sortedByDescending { entry ->
            var score = 0
            if (entry.cropType == cropType) score += 10
            if (entry.visualProfile == profile) score += 5
            if (contextTokens.isNotEmpty()) {
                val haystack = "${entry.titleBn} ${entry.titleEn} ${entry.symptomsBn} ${entry.symptomsEn}".lowercase()
                contextTokens.forEach { token ->
                    if (haystack.contains(token)) score += 4
                }
            }
            score
        }.take(3)
    }
}
