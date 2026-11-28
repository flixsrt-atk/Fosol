package com.example.data.offline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.VisualSymptomProfile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max

enum class SymptomAnswer {
    YES,
    NO,
    UNSURE
}

data class OfflineSymptomAnswers(
    val darkSpots: SymptomAnswer = SymptomAnswer.UNSURE,
    val leafCurl: SymptomAnswer = SymptomAnswer.UNSURE,
    val whiteCoating: SymptomAnswer = SymptomAnswer.UNSURE,
    val wilting: SymptomAnswer = SymptomAnswer.UNSURE
) {
    val answeredCount: Int
        get() = listOf(darkSpots, leafCurl, whiteCoating, wilting)
            .count { it != SymptomAnswer.UNSURE }
}

data class OfflinePreliminaryReport(
    val cropType: CropType,
    val cropVariety: String? = null,
    val farmerNotes: String? = null,
    val greenHealthyPct: Int,
    val yellowChlorosisPct: Int,
    val darkLesionPct: Int,
    val whiteMoldPct: Int,
    val avgBrightnessPct: Int,
    val leafCurlScorePct: Int = 0,
    val wiltingRiskPct: Int = 0,
    val confidencePercent: Int = 65,
    val detectedCategorySuggestion: CropType? = null,
    val symptomAnswers: OfflineSymptomAnswers = OfflineSymptomAnswers(),
    val inferredProfile: VisualSymptomProfile,
    val activeProfile: VisualSymptomProfile,
    val matchedGuides: List<DiseaseGuideEntry>,
    val looksHealthy: Boolean = false
) {
    val lowLightWarning: Boolean
        get() = avgBrightnessPct < 24

    val primaryMatch: DiseaseGuideEntry?
        get() = matchedGuides.firstOrNull()

    val alternativeMatches: List<DiseaseGuideEntry>
        get() = matchedGuides.drop(1)

    val needsQuestionnaire: Boolean
        get() = cropType != CropType.AUTO && confidencePercent < 70 && !looksHealthy
}

class OfflineCropAnalyzer(
    private val context: Context? = null
) {

    suspend fun analyze(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String? = null,
        farmerNotes: String? = null,
        selectedProfile: VisualSymptomProfile? = null,
        symptomAnswers: OfflineSymptomAnswers = OfflineSymptomAnswers()
    ): OfflinePreliminaryReport = withContext(Dispatchers.Default) {
        val width = bitmap.width.coerceAtLeast(1)
        val height = bitmap.height.coerceAtLeast(1)
        val step = max(1, max(width, height) / 96)

        val hsv = FloatArray(3)
        var totalSamples = 0
        var plantSamples = 0
        var greenCount = 0
        var yellowCount = 0
        var darkSpotCount = 0
        var whiteMoldCount = 0
        var wiltingOliveCount = 0
        var vibrantFloralCount = 0
        var highEdgeJumpCount = 0
        var brightnessSum = 0.0
        var prevLum = -1f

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

                val isBrightGlare = sat < 0.12f && value > 0.88f
                if (!isBrightGlare) {
                    val isFloralHue = (hue >= 285f || hue <= 18f) && sat >= 0.42f && value >= 0.35f
                    if (isFloralHue) {
                        vibrantFloralCount++
                    }

                    // Dull olive/gray-green droop signal associated with wilting stress
                    if (hue in 45f..115f && sat in 0.12f..0.28f && value in 0.20f..0.48f) {
                        wiltingOliveCount++
                    }

                    when {
                        // Powdery/downy mildew & bleached spikelets (textured pale/off-white)
                        sat in 0.05f..0.24f && value in 0.54f..0.88f -> {
                            whiteMoldCount++
                            plantSamples++
                        }
                        // Dark brown/black lesions or rust pustules
                        value < 0.24f || (hue in 4f..36f && sat >= 0.22f && value in 0.18f..0.64f) -> {
                            darkSpotCount++
                            plantSamples++
                        }
                        // Chlorosis / yellowing streaks
                        hue in 28f..68f && sat >= 0.22f && value >= 0.24f -> {
                            yellowCount++
                            plantSamples++
                        }
                        // Healthy green chlorophyll foliage
                        hue in 68f..168f && sat >= 0.16f && value >= 0.18f -> {
                            greenCount++
                            plantSamples++
                            if (prevLum >= 0f && abs(value - prevLum) >= 0.17f) {
                                highEdgeJumpCount++
                            }
                        }
                    }
                    prevLum = value
                } else {
                    prevLum = -1f
                }
                x += step
            }
            prevLum = -1f
            y += step
        }

        val denom = plantSamples.coerceAtLeast(totalSamples / 3).coerceAtLeast(1)
        val totalDenom = totalSamples.coerceAtLeast(1)
        val greenPct = ((greenCount * 100f) / denom).toInt().coerceIn(0, 100)
        val yellowPct = ((yellowCount * 100f) / denom).toInt().coerceIn(0, 100)
        val darkPct = ((darkSpotCount * 100f) / denom).toInt().coerceIn(0, 100)
        val whitePct = ((whiteMoldCount * 100f) / denom).toInt().coerceIn(0, 100)
        val brightnessPct = (((brightnessSum / totalDenom) * 100.0)).toInt().coerceIn(0, 100)

        val leafCurlScorePct = ((highEdgeJumpCount * 220f) / greenCount.coerceAtLeast(totalDenom / 4))
            .toInt()
            .coerceIn(0, 100)
        val wiltingRiskPct = ((wiltingOliveCount * 140f) / denom)
            .toInt()
            .coerceIn(0, 100)

        val looksHealthy = greenPct >= 52 && darkPct < 10 && yellowPct < 12 && whitePct < 10 && wiltingRiskPct < 24

        val inferred = inferSymptomProfile(
            cropType = cropType,
            farmerNotes = farmerNotes,
            greenPct = greenPct,
            yellowPct = yellowPct,
            darkPct = darkPct,
            whitePct = whitePct,
            leafCurlScorePct = leafCurlScorePct
        )
        val active = selectedProfile ?: inferred
        val cleanVariety = cropVariety?.trim()?.takeIf { it.isNotBlank() }
        val cleanNotes = farmerNotes?.trim()?.takeIf { it.isNotBlank() }

        val detectedSuggestion = if (cropType == CropType.AUTO) {
            estimateCropCategory(
                totalDenom = totalDenom,
                vibrantFloralCount = vibrantFloralCount,
                greenPct = greenPct,
                yellowPct = yellowPct,
                darkPct = darkPct,
                whitePct = whitePct,
                farmerNotes = cleanNotes
            )
        } else {
            null
        }

        val (guides, confidence) = rankGuidesAndConfidence(
            cropType = cropType,
            cropVariety = cleanVariety,
            farmerNotes = cleanNotes,
            profile = active,
            greenPct = greenPct,
            yellowPct = yellowPct,
            darkPct = darkPct,
            whitePct = whitePct,
            leafCurlScorePct = leafCurlScorePct,
            wiltingRiskPct = wiltingRiskPct,
            lowLight = brightnessPct < 24,
            looksHealthy = looksHealthy,
            answers = symptomAnswers
        )

        OfflinePreliminaryReport(
            cropType = cropType,
            cropVariety = cleanVariety,
            farmerNotes = cleanNotes,
            greenHealthyPct = greenPct,
            yellowChlorosisPct = yellowPct,
            darkLesionPct = darkPct,
            whiteMoldPct = whitePct,
            avgBrightnessPct = brightnessPct,
            leafCurlScorePct = leafCurlScorePct,
            wiltingRiskPct = wiltingRiskPct,
            confidencePercent = confidence,
            detectedCategorySuggestion = detectedSuggestion,
            symptomAnswers = symptomAnswers,
            inferredProfile = inferred,
            activeProfile = active,
            matchedGuides = guides,
            looksHealthy = looksHealthy
        )
    }

    fun rematchWithProfile(
        report: OfflinePreliminaryReport,
        profile: VisualSymptomProfile
    ): OfflinePreliminaryReport {
        val (guides, confidence) = rankGuidesAndConfidence(
            cropType = report.cropType,
            cropVariety = report.cropVariety,
            farmerNotes = report.farmerNotes,
            profile = profile,
            greenPct = report.greenHealthyPct,
            yellowPct = report.yellowChlorosisPct,
            darkPct = report.darkLesionPct,
            whitePct = report.whiteMoldPct,
            leafCurlScorePct = report.leafCurlScorePct,
            wiltingRiskPct = report.wiltingRiskPct,
            lowLight = report.lowLightWarning,
            looksHealthy = report.looksHealthy,
            answers = report.symptomAnswers
        )
        return report.copy(
            activeProfile = profile,
            matchedGuides = guides,
            confidencePercent = confidence
        )
    }

    fun rematchWithAnswers(
        report: OfflinePreliminaryReport,
        answers: OfflineSymptomAnswers
    ): OfflinePreliminaryReport {
        val (guides, confidence) = rankGuidesAndConfidence(
            cropType = report.cropType,
            cropVariety = report.cropVariety,
            farmerNotes = report.farmerNotes,
            profile = report.activeProfile,
            greenPct = report.greenHealthyPct,
            yellowPct = report.yellowChlorosisPct,
            darkPct = report.darkLesionPct,
            whitePct = report.whiteMoldPct,
            leafCurlScorePct = report.leafCurlScorePct,
            wiltingRiskPct = report.wiltingRiskPct,
            lowLight = report.lowLightWarning,
            looksHealthy = report.looksHealthy,
            answers = answers
        )
        return report.copy(
            symptomAnswers = answers,
            matchedGuides = guides,
            confidencePercent = confidence
        )
    }

    private fun estimateCropCategory(
        totalDenom: Int,
        vibrantFloralCount: Int,
        greenPct: Int,
        yellowPct: Int,
        darkPct: Int,
        whitePct: Int,
        farmerNotes: String?
    ): CropType {
        val lower = farmerNotes.orEmpty().lowercase()
        val catalog = DiseaseKnowledgeCatalog.loadEntries(context)
        if (lower.isNotBlank()) {
            val matchedByKeyword = catalog.firstOrNull { entry ->
                entry.cropType != CropType.AUTO &&
                    entry.keywords.any { kw -> kw.length >= 2 && lower.contains(kw.lowercase()) }
            }
            if (matchedByKeyword != null) {
                return matchedByKeyword.cropType
            }
        }
        val floralRatio = (vibrantFloralCount * 100f) / totalDenom
        return when {
            floralRatio >= 14f -> CropType.FLOWER
            yellowPct >= 26 && darkPct < 15 -> CropType.BANANA
            whitePct >= 22 && greenPct < 35 -> CropType.VEGETABLES
            greenPct >= 45 -> CropType.RICE
            else -> CropType.VEGETABLES
        }
    }

    private fun inferSymptomProfile(
        cropType: CropType,
        farmerNotes: String?,
        greenPct: Int,
        yellowPct: Int,
        darkPct: Int,
        whitePct: Int,
        leafCurlScorePct: Int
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
            whitePct >= 18 && whitePct > darkPct -> VisualSymptomProfile.WHITE_MOLD
            leafCurlScorePct >= 38 && (cropType == CropType.CHILI || cropType == CropType.VEGETABLES || cropType == CropType.BANANA) ->
                VisualSymptomProfile.LEAF_CURL
            darkPct >= 12 && darkPct >= yellowPct -> VisualSymptomProfile.DARK_SPOTS
            yellowPct >= 12 -> VisualSymptomProfile.YELLOWING
            cropType == CropType.CHILI && (yellowPct >= 8 || greenPct < 45) -> VisualSymptomProfile.LEAF_CURL
            else -> VisualSymptomProfile.DARK_SPOTS
        }
    }

    private fun rankGuidesAndConfidence(
        cropType: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        profile: VisualSymptomProfile,
        greenPct: Int,
        yellowPct: Int,
        darkPct: Int,
        whitePct: Int,
        leafCurlScorePct: Int,
        wiltingRiskPct: Int,
        lowLight: Boolean,
        looksHealthy: Boolean,
        answers: OfflineSymptomAnswers
    ): Pair<List<DiseaseGuideEntry>, Int> {
        if (cropType == CropType.AUTO) {
            val baseConfidence = if (looksHealthy) 76 else 52
            return emptyList<DiseaseGuideEntry>() to (baseConfidence - if (lowLight) 10 else 0).coerceIn(30, 90)
        }

        // Strictly stay inside the chosen crop category so Rice and Wheat never cross-contaminate.
        val allEntries = DiseaseKnowledgeCatalog.loadEntries(context)
        val pool = allEntries.filter { it.cropType == cropType }
        if (pool.isEmpty()) return emptyList<DiseaseGuideEntry>() to 45

        val contextTokens = listOfNotNull(cropVariety, farmerNotes)
            .joinToString(" ")
            .lowercase()
            .split(Regex("[\\s,/()\\-]+"))
            .filter { it.length >= 2 }

        val scored = pool.map { entry ->
            var score = 0f
            if (entry.visualProfile == profile) score += 8f

            score += when (entry.visualProfile) {
                VisualSymptomProfile.DARK_SPOTS -> (darkPct / 12f).coerceAtMost(5f)
                VisualSymptomProfile.YELLOWING -> (yellowPct / 12f).coerceAtMost(5f)
                VisualSymptomProfile.WHITE_MOLD -> (whitePct / 12f).coerceAtMost(5f)
                VisualSymptomProfile.LEAF_CURL -> (leafCurlScorePct / 18f).coerceAtMost(5f) + entry.curlBias * 4f
            }

            if (wiltingRiskPct >= 22) {
                score += entry.wiltingBias * 6f
            }

            if (contextTokens.isNotEmpty()) {
                val haystack = buildString {
                    append(entry.titleBn).append(' ')
                    append(entry.titleEn).append(' ')
                    append(entry.subCropLabelBn).append(' ')
                    append(entry.subCropLabelEn).append(' ')
                    append(entry.symptomsBn).append(' ')
                    append(entry.symptomsEn).append(' ')
                    append(entry.keywords.joinToString(" "))
                }.lowercase()
                contextTokens.forEach { token ->
                    if (haystack.contains(token)) score += 4.5f
                }
            }

            // Apply interactive Symptom Questionnaire evidence
            score += answerAdjustment(answers.darkSpots, entry.visualProfile == VisualSymptomProfile.DARK_SPOTS)
            score += answerAdjustment(answers.leafCurl, entry.visualProfile == VisualSymptomProfile.LEAF_CURL || entry.curlBias >= 0.35f)
            score += answerAdjustment(answers.whiteCoating, entry.visualProfile == VisualSymptomProfile.WHITE_MOLD)
            score += answerAdjustment(answers.wilting, entry.wiltingBias >= 0.45f)

            entry to score
        }.sortedByDescending { it.second }

        val topGuides = scored.take(3).map { it.first }
        val topScore = scored.firstOrNull()?.second ?: 0f
        val secondScore = scored.getOrNull(1)?.second ?: 0f
        val margin = (topScore - secondScore).coerceAtLeast(0f)

        val dominantSignal = maxOf(darkPct, yellowPct, whitePct, leafCurlScorePct, wiltingRiskPct)
        var confidence = if (looksHealthy) {
            74 + ((greenPct - 52) / 3)
        } else {
            46 + (dominantSignal / 4).coerceAtMost(18) + (margin * 2.2f).toInt().coerceAtMost(16)
        }
        if (contextTokens.isNotEmpty()) {
            confidence += 6
        }
        confidence += answers.answeredCount * 7
        if (lowLight) {
            confidence -= 12
        }
        return topGuides to confidence.coerceIn(32, 95)
    }

    private fun answerAdjustment(answer: SymptomAnswer, matchesTrait: Boolean): Float = when (answer) {
        SymptomAnswer.YES -> if (matchesTrait) 7f else -1f
        SymptomAnswer.NO -> if (matchesTrait) -6f else 1.5f
        SymptomAnswer.UNSURE -> 0f
    }
}
