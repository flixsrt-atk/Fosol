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
                    // Bright ashy/white powdery patches
                    sat < 0.16f && value >= 0.72f -> whiteMoldCount++
                    // Dark necrotic lesions or reddish-brown spots
                    value < 0.24f || (hue in 0f..34f && sat >= 0.20f && value < 0.56f) -> darkSpotCount++
                    // Yellowing / chlorosis streaks
                    hue in 28f..66f && sat >= 0.22f && value >= 0.24f -> yellowCount++
                    // Natural healthy green foliage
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
            greenPct = greenPct,
            yellowPct = yellowPct,
            darkPct = darkPct,
            whitePct = whitePct
        )
        val active = selectedProfile ?: inferred
        val guides = matchGuides(cropType, active)

        OfflinePreliminaryReport(
            cropType = cropType,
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
            matchedGuides = matchGuides(report.cropType, profile)
        )
    }

    private fun inferSymptomProfile(
        cropType: CropType,
        greenPct: Int,
        yellowPct: Int,
        darkPct: Int,
        whitePct: Int
    ): VisualSymptomProfile {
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
        profile: VisualSymptomProfile
    ): List<DiseaseGuideEntry> {
        val cropEntries = AgronomyGuideCatalog.entries.filter { it.cropType == cropType }
        val pool = if (cropEntries.isNotEmpty()) cropEntries else AgronomyGuideCatalog.entries
        return pool.sortedByDescending { entry ->
            var score = 0
            if (entry.cropType == cropType) score += 10
            if (entry.visualProfile == profile) score += 5
            score
        }.take(3)
    }
}
