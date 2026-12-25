package com.example.data.offline

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import androidx.core.graphics.get
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.HealthStatus
import com.example.data.model.VisualSymptomProfile
import com.example.i18n.AppLanguage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class SymptomAnswer {
    YES,
    NO,
    UNSURE
}

data class OfflineSymptomAnswers(
    val yellowing: SymptomAnswer = SymptomAnswer.UNSURE,
    val darkSpots: SymptomAnswer = SymptomAnswer.UNSURE,
    val leafCurl: SymptomAnswer = SymptomAnswer.UNSURE,
    val whiteCoating: SymptomAnswer = SymptomAnswer.UNSURE,
    val wilting: SymptomAnswer = SymptomAnswer.UNSURE
) {
    val answeredCount: Int
        get() = listOf(yellowing, darkSpots, leafCurl, whiteCoating, wilting)
            .count { it != SymptomAnswer.UNSURE }
}

data class OfflineDiagnosisResult(
    val detectedCrop: CropType,
    val diseaseNameBn: String,
    val diseaseNameEn: String,
    val scientificName: String = "",
    val confidencePercent: Int,
    val healthStatus: HealthStatus,
    val possibleCauseBn: String,
    val possibleCauseEn: String,
    val symptomsBn: String,
    val symptomsEn: String,
    val immediateActionsBn: List<String>,
    val immediateActionsEn: List<String>,
    val preventionTipsBn: String,
    val preventionTipsEn: String,
    val alternativeDiseasesBn: List<String> = emptyList(),
    val alternativeDiseasesEn: List<String> = emptyList()
)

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
    val looksHealthy: Boolean = false,
    val primaryDiagnosis: OfflineDiagnosisResult? = null,
    val sharpnessScore: Double = 1.0,
    val isBlurry: Boolean = false,
    val usedMlClassifier: Boolean = false,
    val mlTopPredictions: List<LiteRtPrediction> = emptyList(),
    val qualityResult: QualityResult? = null,
    val alwaysGenerateResult: Boolean = false
) {
    val lowLightWarning: Boolean
        get() = avgBrightnessPct < 24

    val primaryMatch: DiseaseGuideEntry?
        get() = matchedGuides.firstOrNull()

    val isLowConfidence: Boolean
        get() = cropType != CropType.AUTO && confidencePercent < 45 && !looksHealthy

    val needsQuestionnaire: Boolean
        get() = isLowConfidence

    val requiresRetake: Boolean
        get() = isBlurry || qualityResult?.status == ImageQualityStatus.POOR
}

class OfflineCropAnalyzer(
    private val context: Context? = null,
    private val liteRtClassifier: LiteRtCropClassifier? = context?.let { LiteRtCropClassifier(it) }
) {

    fun close() {
        liteRtClassifier?.close()
    }

    suspend fun analyze(
        bitmap: Bitmap,
        cropType: CropType,
        cropVariety: String? = null,
        farmerNotes: String? = null,
        selectedProfile: VisualSymptomProfile? = null,
        symptomAnswers: OfflineSymptomAnswers = OfflineSymptomAnswers(),
        blurMin: Double = 0.25,
        qualityConfig: ImageQualityConfig = ImageQualityConfig(),
        alwaysGenerateResult: Boolean = false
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
                val pixel = bitmap[x, y]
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

        val mlOutput = runCatching {
            liteRtClassifier?.classify(bitmap = bitmap, cropFilter = cropType)
        }.getOrNull()

        val mlBundle = mlOutput?.let { output ->
            buildMlDiagnosisBundle(
                output = output,
                requestedCrop = cropType,
                looksHealthyHeuristic = looksHealthy
            )
        }

        val ranked = mlBundle ?: rankSingleTopDiagnosis(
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
            answers = symptomAnswers,
            hasExplicitProfileSelection = selectedProfile != null,
            detectedSuggestion = detectedSuggestion,
            alwaysGenerateResult = alwaysGenerateResult
        )

        val resolvedDetectedSuggestion = if (cropType == CropType.AUTO && mlOutput != null) {
            mlOutput.top3.firstOrNull { it.meta.cropType != CropType.AUTO }?.meta?.cropType
                ?: detectedSuggestion
        } else {
            detectedSuggestion
        }

        val sharpness = computeSharpnessScore(bitmap)
        val qualityResult = ImageQualityAnalyzer.analyzeBitmap(
            bitmap = bitmap,
            config = qualityConfig
        )
        val blurryOrPoor = sharpness < blurMin.coerceIn(0.05, 0.95) ||
            ImageQualityHint.TOO_BLURRY in qualityResult.hints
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
            confidencePercent = ranked.confidencePercent,
            detectedCategorySuggestion = resolvedDetectedSuggestion,
            symptomAnswers = symptomAnswers,
            inferredProfile = inferred,
            activeProfile = active,
            matchedGuides = ranked.singlePrimaryGuideList,
            looksHealthy = if (mlOutput != null) {
                mlOutput.top3.firstOrNull()?.meta?.healthStatus == HealthStatus.HEALTHY
            } else {
                looksHealthy
            },
            primaryDiagnosis = ranked.diagnosisResult,
            sharpnessScore = sharpness,
            isBlurry = blurryOrPoor,
            usedMlClassifier = mlBundle != null,
            mlTopPredictions = mlOutput?.top3.orEmpty(),
            qualityResult = qualityResult,
            alwaysGenerateResult = alwaysGenerateResult
        )
    }

    private fun buildMlDiagnosisBundle(
        output: LiteRtClassificationOutput,
        requestedCrop: CropType,
        looksHealthyHeuristic: Boolean
    ): RankedDiagnosisBundle? {
        val top = output.top3.firstOrNull() ?: return null
        val catalogById = DiseaseKnowledgeCatalog.loadEntries(context).associateBy { it.id }
        val guide = catalogById[top.meta.guideId]
        val resolvedCrop = if (requestedCrop != CropType.AUTO) {
            requestedCrop
        } else {
            top.meta.cropType.takeIf { it != CropType.AUTO } ?: CropType.RICE
        }
        val alternatives = output.top3.drop(1)
        val isHealthy = top.meta.healthStatus == HealthStatus.HEALTHY ||
            (looksHealthyHeuristic && top.confidencePercent < 40)

        val diagnosis = if (isHealthy) {
            OfflineDiagnosisResult(
                detectedCrop = resolvedCrop,
                diseaseNameBn = top.meta.labelBn,
                diseaseNameEn = top.meta.labelEn,
                scientificName = "",
                confidencePercent = top.confidencePercent,
                healthStatus = HealthStatus.HEALTHY,
                possibleCauseBn = "অফলাইন মডেলের বিশ্লেষণে পাতা সুস্থ দেখাচ্ছে।",
                possibleCauseEn = "On-device model indicates healthy foliage.",
                symptomsBn = guide?.symptomsBn.orEmpty(),
                symptomsEn = guide?.symptomsEn.orEmpty(),
                immediateActionsBn = guide?.immediateActionsBn.orEmpty(),
                immediateActionsEn = guide?.immediateActionsEn.orEmpty(),
                preventionTipsBn = guide?.resolvedPrevention(AppLanguage.BANGLA).orEmpty(),
                preventionTipsEn = guide?.resolvedPrevention(AppLanguage.ENGLISH).orEmpty(),
                alternativeDiseasesBn = alternatives.map { "${it.meta.labelBn} (${it.confidencePercent}%)" },
                alternativeDiseasesEn = alternatives.map { "${it.meta.labelEn} (${it.confidencePercent}%)" }
            )
        } else {
            OfflineDiagnosisResult(
                detectedCrop = resolvedCrop,
                diseaseNameBn = guide?.titleBn ?: top.meta.labelBn,
                diseaseNameEn = guide?.titleEn ?: top.meta.labelEn,
                scientificName = guide?.scientificName ?: top.meta.scientificName,
                confidencePercent = top.confidencePercent,
                healthStatus = guide?.severity ?: top.meta.healthStatus,
                possibleCauseBn = guide?.resolvedPossibleCause(AppLanguage.BANGLA).orEmpty(),
                possibleCauseEn = guide?.resolvedPossibleCause(AppLanguage.ENGLISH).orEmpty(),
                symptomsBn = guide?.symptomsBn.orEmpty(),
                symptomsEn = guide?.symptomsEn.orEmpty(),
                immediateActionsBn = guide?.immediateActionsBn?.ifEmpty { listOf(guide.controlBn) }.orEmpty(),
                immediateActionsEn = guide?.immediateActionsEn?.ifEmpty { listOf(guide.controlEn) }.orEmpty(),
                preventionTipsBn = guide?.resolvedPrevention(AppLanguage.BANGLA).orEmpty(),
                preventionTipsEn = guide?.resolvedPrevention(AppLanguage.ENGLISH).orEmpty(),
                alternativeDiseasesBn = alternatives.map { "${it.meta.labelBn} (${it.confidencePercent}%)" },
                alternativeDiseasesEn = alternatives.map { "${it.meta.labelEn} (${it.confidencePercent}%)" }
            )
        }

        return RankedDiagnosisBundle(
            singlePrimaryGuideList = listOfNotNull(guide),
            confidencePercent = top.confidencePercent,
            diagnosisResult = diagnosis
        )
    }

    fun rematchWithProfile(
        report: OfflinePreliminaryReport,
        profile: VisualSymptomProfile
    ): OfflinePreliminaryReport {
        val ranked = rankSingleTopDiagnosis(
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
            answers = report.symptomAnswers,
            hasExplicitProfileSelection = true,
            detectedSuggestion = report.detectedCategorySuggestion,
            alwaysGenerateResult = report.alwaysGenerateResult
        )
        return report.copy(
            activeProfile = profile,
            matchedGuides = ranked.singlePrimaryGuideList,
            confidencePercent = ranked.confidencePercent,
            primaryDiagnosis = ranked.diagnosisResult
        )
    }

    fun rematchWithAnswers(
        report: OfflinePreliminaryReport,
        answers: OfflineSymptomAnswers
    ): OfflinePreliminaryReport {
        val ranked = rankSingleTopDiagnosis(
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
            answers = answers,
            hasExplicitProfileSelection = report.activeProfile != report.inferredProfile,
            detectedSuggestion = report.detectedCategorySuggestion,
            alwaysGenerateResult = report.alwaysGenerateResult
        )
        return report.copy(
            symptomAnswers = answers,
            matchedGuides = ranked.singlePrimaryGuideList,
            confidencePercent = ranked.confidencePercent,
            primaryDiagnosis = ranked.diagnosisResult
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

    private data class RankedDiagnosisBundle(
        val singlePrimaryGuideList: List<DiseaseGuideEntry>,
        val confidencePercent: Int,
        val diagnosisResult: OfflineDiagnosisResult?
    )

    private fun rankSingleTopDiagnosis(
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
        answers: OfflineSymptomAnswers,
        hasExplicitProfileSelection: Boolean,
        detectedSuggestion: CropType? = null,
        alwaysGenerateResult: Boolean = false
    ): RankedDiagnosisBundle {
        if (cropType == CropType.AUTO && !alwaysGenerateResult) {
            val baseConfidence = if (looksHealthy) 76 else 42
            return RankedDiagnosisBundle(
                singlePrimaryGuideList = emptyList(),
                confidencePercent = (baseConfidence - if (lowLight) 10 else 0).coerceIn(25, 90),
                diagnosisResult = null
            )
        }

        val effectiveCrop = if (cropType == CropType.AUTO) {
            detectedSuggestion?.takeIf { it != CropType.AUTO } ?: CropType.RICE
        } else {
            cropType
        }

        // Strictly stay inside the chosen crop category so Rice and Wheat never cross-contaminate.
        // When alwaysGenerateResult is true, fall back across the catalog so a result is always returned.
        val allEntries = DiseaseKnowledgeCatalog.loadEntries(context)
        val pool = allEntries.filter { it.cropType == effectiveCrop }.ifEmpty {
            if (alwaysGenerateResult) {
                allEntries.filter { it.cropType != CropType.AUTO }.ifEmpty { allEntries }
            } else {
                emptyList()
            }
        }
        if (pool.isEmpty()) {
            if (alwaysGenerateResult) {
                val safeConfidence = (if (looksHealthy) 72 else 42) - if (lowLight) 6 else 0
                val fallbackConfidence = safeConfidence.coerceIn(25, 90)
                val fallbackStatus = if (looksHealthy) HealthStatus.HEALTHY else HealthStatus.MILD
                return RankedDiagnosisBundle(
                    singlePrimaryGuideList = emptyList(),
                    confidencePercent = fallbackConfidence,
                    diagnosisResult = OfflineDiagnosisResult(
                        detectedCrop = effectiveCrop,
                        diseaseNameBn = if (looksHealthy) "সুস্থ ও স্বাভাবিক গাছ" else "প্রাথমিক পাতার দাগ / চাপ",
                        diseaseNameEn = if (looksHealthy) "Healthy Plant" else "Early Leaf Stress",
                        scientificName = "",
                        confidencePercent = fallbackConfidence,
                        healthStatus = fallbackStatus,
                        possibleCauseBn = if (looksHealthy) {
                            "গাছের পাতা সবুজ ও স্বাভাবিক দেখাচ্ছে।"
                        } else {
                            "আবহাওয়া, পুষ্টি ঘাটতি বা প্রাথমিক ফাঙ্গাল সংক্রমণের কারণে পাতায় পরিবর্তন দেখা যেতে পারে।"
                        },
                        possibleCauseEn = if (looksHealthy) {
                            "Foliage appears green and normal."
                        } else {
                            "Weather, nutrient imbalance, or early fungal stress may cause visible leaf changes."
                        },
                        symptomsBn = "পাতার রঙ ও দাগ নিয়মিত পর্যবেক্ষণ করুন।",
                        symptomsEn = "Monitor leaf color and spotting regularly.",
                        immediateActionsBn = listOf("আক্রান্ত পাতা আলাদা করে পরিষ্কার রাখুন এবং পরিমিত সেচ দিন।"),
                        immediateActionsEn = listOf("Isolate affected leaves, keep the area clean, and irrigate moderately."),
                        preventionTipsBn = "নিয়মিত ক্ষেত পর্যবেক্ষণ করুন এবং পাতায় অতিরিক্ত আর্দ্রতা জমে থাকতে দেবেন না।",
                        preventionTipsEn = "Inspect crops regularly and avoid prolonged leaf wetness."
                    )
                )
            }
            return RankedDiagnosisBundle(
                singlePrimaryGuideList = emptyList(),
                confidencePercent = 38,
                diagnosisResult = null
            )
        }

        val contextTokens = listOfNotNull(cropVariety, farmerNotes)
            .joinToString(" ")
            .lowercase()
            .split(Regex("[\\s,/()\\-]+"))
            .filter { it.length >= 2 }

        val scored = pool.map { entry ->
            val score = scoreRuleConfidence(
                entry = entry,
                profile = profile,
                contextTokens = contextTokens,
                greenPct = greenPct,
                yellowPct = yellowPct,
                darkPct = darkPct,
                whitePct = whitePct,
                leafCurlScorePct = leafCurlScorePct,
                wiltingRiskPct = wiltingRiskPct,
                lowLight = lowLight,
                looksHealthy = looksHealthy,
                answers = answers,
                hasExplicitProfileSelection = hasExplicitProfileSelection
            )
            entry to score
        }.sortedByDescending { it.second }

        val (topEntry, topConfidence) = scored.first()

        // Only show "Also possible" (max 2) when runner-ups are within 8% of the top confidence.
        val closeAlternatives = scored.drop(1)
            .filter { (_, conf) -> (topConfidence - conf) <= 8 && conf >= 35 }
            .take(2)
            .map { it.first }

        val hasYesDiseaseEvidence = listOf(
            answers.yellowing,
            answers.darkSpots,
            answers.leafCurl,
            answers.whiteCoating,
            answers.wilting
        ).any { it == SymptomAnswer.YES }

        val resolvedStatus = if (looksHealthy && !hasExplicitProfileSelection && !hasYesDiseaseEvidence) {
            HealthStatus.HEALTHY
        } else {
            topEntry.severity
        }

        val diagnosis = if (resolvedStatus == HealthStatus.HEALTHY) {
            OfflineDiagnosisResult(
                detectedCrop = effectiveCrop,
                diseaseNameBn = "সুস্থ ও স্বাভাবিক গাছ (${topEntry.cropLabelBn})",
                diseaseNameEn = "Healthy ${topEntry.cropLabelEn} Plant",
                scientificName = "",
                confidencePercent = topConfidence,
                healthStatus = HealthStatus.HEALTHY,
                possibleCauseBn = "গাছের পাতা সবুজ ও প্রাণবন্ত - দৃশ্যমান কোনো প্রধান রোগের দাগ পাওয়া যায়নি।",
                possibleCauseEn = "Healthy green chlorophyll with no strong lesion, mildew, or wilt signatures.",
                symptomsBn = topEntry.symptomsBn,
                symptomsEn = topEntry.symptomsEn,
                immediateActionsBn = topEntry.immediateActionsBn.ifEmpty { listOf(topEntry.controlBn) },
                immediateActionsEn = topEntry.immediateActionsEn.ifEmpty { listOf(topEntry.controlEn) },
                preventionTipsBn = topEntry.resolvedPrevention(AppLanguage.BANGLA),
                preventionTipsEn = topEntry.resolvedPrevention(AppLanguage.ENGLISH),
                alternativeDiseasesBn = emptyList(),
                alternativeDiseasesEn = emptyList()
            )
        } else {
            OfflineDiagnosisResult(
                detectedCrop = effectiveCrop,
                diseaseNameBn = topEntry.titleBn,
                diseaseNameEn = topEntry.titleEn,
                scientificName = topEntry.scientificName,
                confidencePercent = topConfidence,
                healthStatus = resolvedStatus,
                possibleCauseBn = topEntry.resolvedPossibleCause(AppLanguage.BANGLA),
                possibleCauseEn = topEntry.resolvedPossibleCause(AppLanguage.ENGLISH),
                symptomsBn = topEntry.symptomsBn,
                symptomsEn = topEntry.symptomsEn,
                immediateActionsBn = topEntry.immediateActionsBn.ifEmpty { listOf(topEntry.controlBn) },
                immediateActionsEn = topEntry.immediateActionsEn.ifEmpty { listOf(topEntry.controlEn) },
                preventionTipsBn = topEntry.resolvedPrevention(AppLanguage.BANGLA),
                preventionTipsEn = topEntry.resolvedPrevention(AppLanguage.ENGLISH),
                alternativeDiseasesBn = closeAlternatives.map { it.titleBn },
                alternativeDiseasesEn = closeAlternatives.map { it.titleEn }
            )
        }

        return RankedDiagnosisBundle(
            singlePrimaryGuideList = listOf(topEntry),
            confidencePercent = topConfidence,
            diagnosisResult = diagnosis
        )
    }

    private fun scoreRuleConfidence(
        entry: DiseaseGuideEntry,
        profile: VisualSymptomProfile,
        contextTokens: List<String>,
        greenPct: Int,
        yellowPct: Int,
        darkPct: Int,
        whitePct: Int,
        leafCurlScorePct: Int,
        wiltingRiskPct: Int,
        lowLight: Boolean,
        looksHealthy: Boolean,
        answers: OfflineSymptomAnswers,
        hasExplicitProfileSelection: Boolean = false
    ): Int {
        var score = if (looksHealthy) {
            68f + ((greenPct - 52) / 3f).coerceAtMost(18f)
        } else {
            16f
        }

        if (entry.visualProfile == profile) {
            score += if (hasExplicitProfileSelection) 12f else 3f
        }

        val visualSignal = when (entry.visualProfile) {
            VisualSymptomProfile.DARK_SPOTS -> (darkPct * 1.15f).coerceAtMost(34f)
            VisualSymptomProfile.YELLOWING -> (yellowPct * 1.15f).coerceAtMost(34f)
            VisualSymptomProfile.WHITE_MOLD -> (whitePct * 1.15f).coerceAtMost(34f)
            VisualSymptomProfile.LEAF_CURL -> ((leafCurlScorePct * 0.6f) + (entry.curlBias * 14f)).coerceAtMost(34f)
        }
        score += if (looksHealthy) visualSignal * 0.25f else visualSignal

        if (wiltingRiskPct >= 18) {
            score += ((wiltingRiskPct / 100f) * entry.wiltingBias * 20f).coerceAtMost(12f)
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
            var keywordHits = 0
            contextTokens.forEach { token ->
                if (haystack.contains(token)) keywordHits++
            }
            score += (keywordHits * 9f).coerceAtMost(22f)
        }

        // Interactive Symptom Questionnaire re-scoring
        score += answerAdjustment(answers.yellowing, entry.visualProfile == VisualSymptomProfile.YELLOWING, 16f, -14f)
        score += answerAdjustment(answers.darkSpots, entry.visualProfile == VisualSymptomProfile.DARK_SPOTS, 16f, -14f)
        score += answerAdjustment(
            answers.leafCurl,
            entry.visualProfile == VisualSymptomProfile.LEAF_CURL || entry.curlBias >= 0.35f,
            15f,
            -13f
        )
        score += answerAdjustment(answers.whiteCoating, entry.visualProfile == VisualSymptomProfile.WHITE_MOLD, 16f, -14f)
        score += answerAdjustment(answers.wilting, entry.wiltingBias >= 0.35f, 14f, -12f)

        if (lowLight && !looksHealthy) {
            score -= 10f
        }
        return score.roundToInt().coerceIn(20, 95)
    }

    private fun answerAdjustment(
        answer: SymptomAnswer,
        matchesTrait: Boolean,
        yesBoost: Float,
        noPenalty: Float
    ): Float = when (answer) {
        SymptomAnswer.YES -> if (matchesTrait) yesBoost else 0f
        SymptomAnswer.NO -> if (matchesTrait) noPenalty else 2.5f
        SymptomAnswer.UNSURE -> 0f
    }

    companion object {
        /**
         * Computes a normalized [0.0..1.0] focus/sharpness estimate from downsampled
         * luminance gradients so pre-scan blur checks can compare against Remote Config's blur_min.
         */
        fun computeSharpnessScore(bitmap: Bitmap): Double {
            val width = bitmap.width
            val height = bitmap.height
            if (width < 4 || height < 4) return 0.0
            val step = max(1, max(width, height) / 64)
            val cols = ((width - 1) / step) + 1
            val rows = ((height - 1) / step) + 1
            if (cols < 2 || rows < 2) return 0.0

            val lums = FloatArray(cols * rows)
            for (r in 0 until rows) {
                val py = (r * step).coerceAtMost(height - 1)
                for (c in 0 until cols) {
                    val px = (c * step).coerceAtMost(width - 1)
                    val argb = bitmap[px, py]
                    val lum = (0.299f * Color.red(argb) +
                        0.587f * Color.green(argb) +
                        0.114f * Color.blue(argb)) / 255f
                    lums[r * cols + c] = lum
                }
            }

            var edgeSum = 0.0
            var edgeCount = 0
            for (r in 0 until rows) {
                val rowOffset = r * cols
                for (c in 0 until cols) {
                    val center = lums[rowOffset + c]
                    if (c + 1 < cols) {
                        edgeSum += abs(lums[rowOffset + c + 1] - center)
                        edgeCount++
                    }
                    if (r + 1 < rows) {
                        edgeSum += abs(lums[rowOffset + cols + c] - center)
                        edgeCount++
                    }
                }
            }
            if (edgeCount == 0) return 0.0
            val meanEdge = edgeSum / edgeCount
            return (meanEdge / 0.14).coerceIn(0.0, 1.0)
        }

        /**
         * Pure-Kotlin ARGB -> HSV converter returning [hue (0..360), saturation (0..1), value (0..1)]
         * so image quality and plant-ratio algorithms run identically on Android and pure JVM tests.
         */
        fun rgbToHsv(argb: Int, outHsv: FloatArray = FloatArray(3)): FloatArray {
            val r = ((argb ushr 16) and 0xFF) / 255f
            val g = ((argb ushr 8) and 0xFF) / 255f
            val b = (argb and 0xFF) / 255f

            val maxC = maxOf(r, g, b)
            val minC = minOf(r, g, b)
            val delta = maxC - minC

            var hue = 0f
            if (delta > 1e-6f) {
                hue = when (maxC) {
                    r -> ((g - b) / delta) % 6f
                    g -> ((b - r) / delta) + 2f
                    else -> ((r - g) / delta) + 4f
                } * 60f
                if (hue < 0f) hue += 360f
            }

            val sat = if (maxC <= 1e-6f) 0f else delta / maxC
            outHsv[0] = hue
            outHsv[1] = sat
            outHsv[2] = maxC
            return outHsv
        }

        /**
         * Shared OfflineCropAnalyzer HSV classification for plant foliage, chlorosis,
         * brown lesions, wilting olive tones, and floral hues (excluding bright glare/walls).
         */
        fun isPlantColoredHsv(hue: Float, sat: Float, value: Float): Boolean {
            val isBrightGlare = sat < 0.12f && value > 0.88f
            if (isBrightGlare) return false
            val isGreen = hue in 68f..168f && sat >= 0.16f && value >= 0.18f
            val isYellowChlorosis = hue in 28f..68f && sat >= 0.22f && value >= 0.24f
            val isBrownLesion = hue in 4f..36f && sat >= 0.22f && value in 0.14f..0.64f
            val isWiltingOlive = hue in 45f..115f && sat in 0.12f..0.28f && value in 0.20f..0.48f
            val isFloralHue = (hue >= 285f || hue <= 18f) && sat >= 0.42f && value >= 0.35f
            return isGreen || isYellowChlorosis || isBrownLesion || isWiltingOlive || isFloralHue
        }
    }
}
