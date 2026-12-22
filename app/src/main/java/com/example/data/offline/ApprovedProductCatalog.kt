package com.example.data.offline

import android.content.Context
import android.util.Log
import com.example.data.model.CandidateDisease
import com.example.data.model.CropType
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.RecommendedProduct
import com.example.data.model.TrustLevel
import com.example.i18n.AppLanguage
import org.json.JSONArray

data class ApprovedProductEntry(
    val id: String,
    val cropTypes: List<CropType>,
    val diseaseKeywords: List<String>,
    val productTitleBn: String,
    val productTitleEn: String,
    val activeIngredient: String,
    val doseGuide: String,
    val waitingPeriod: String,
    val category: String,
    val verificationRequired: Boolean = true,
    val preHarvestDays: Int? = null,
    val maxApplications: Int? = null,
    val reapplyIntervalDays: Int? = null,
    val protectiveGear: String = "",
    val source: String = ""
) {
    fun isVerifiedDisplaySafe(): Boolean {
        if (verificationRequired) return false
        if (id.isBlank() || (productTitleBn.isBlank() && productTitleEn.isBlank())) return false
        return listOf(
            id,
            productTitleBn,
            productTitleEn,
            activeIngredient,
            doseGuide,
            waitingPeriod,
            category,
            protectiveGear,
            source
        ).none { RecommendedProduct.containsPlaceholderMarker(it) }
    }

    fun toRecommendedProduct(
        language: AppLanguage,
        doseOverride: String? = null,
        preHarvestOverride: Int? = null,
        gearOverride: String? = null
    ): RecommendedProduct {
        val phiDays = preHarvestOverride?.takeIf { it >= 0 } ?: preHarvestDays
        val waitingStr = waitingPeriod.ifBlank {
            if (phiDays != null) {
                if (language == AppLanguage.BANGLA) "${phiDays} দিন" else "$phiDays days"
            } else {
                ""
            }
        }
        return RecommendedProduct(
            id = id,
            title = if (language == AppLanguage.BANGLA) productTitleBn else productTitleEn,
            activeIngredient = activeIngredient,
            doseGuide = doseOverride?.trim()?.takeIf { it.isNotBlank() } ?: doseGuide,
            waitingPeriod = waitingStr,
            category = category,
            verificationRequired = verificationRequired,
            preHarvestDays = phiDays,
            maxApplications = maxApplications,
            reapplyIntervalDays = reapplyIntervalDays,
            protectiveGear = gearOverride?.trim()?.takeIf { it.isNotBlank() } ?: protectiveGear,
            source = source
        )
    }
}

data class AiProductRecommendationInput(
    val id: String,
    val doseNote: String = "",
    val preHarvestIntervalDays: Int? = null,
    val protectiveGear: String = ""
)

object ApprovedProductCatalog {
    private const val TAG = "ApprovedProductCatalog"
    private const val ASSET_NAME = "approved_products.json"

    @Volatile
    private var cachedProducts: List<ApprovedProductEntry>? = null

    fun loadProducts(context: Context?): List<ApprovedProductEntry> {
        cachedProducts?.let { return it }
        if (context == null) {
            return emptyList()
        }
        val parsed = runCatching {
            val raw = context.applicationContext.assets.open(ASSET_NAME)
                .bufferedReader()
                .use { it.readText() }
            parseJson(raw)
        }.onFailure { err ->
            Log.w(TAG, "Failed loading $ASSET_NAME", err)
        }.getOrNull().orEmpty()

        if (parsed.isNotEmpty()) {
            cachedProducts = parsed
        }
        return parsed
    }

    /**
     * Returns strictly verified entries safe to show to farmers (never verificationRequired=true
     * and never containing TODO / PLACEHOLDER / dae_todo strings).
     */
    fun loadVerifiedProducts(context: Context?): List<ApprovedProductEntry> =
        loadProducts(context).filter { it.isVerifiedDisplaySafe() }

    internal fun parseJson(jsonText: String): List<ApprovedProductEntry> {
        if (jsonText.isBlank()) return emptyList()
        val array = JSONArray(jsonText)
        val list = mutableListOf<ApprovedProductEntry>()
        for (i in 0 until array.length()) {
            val obj = array.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val cropsArr = obj.optJSONArray("crops") ?: obj.optJSONArray("cropTypes")
            val crops = DiseaseKnowledgeCatalog.readStringArray(cropsArr)
                .map { CropType.fromWire(it) }
            val diseasesArr = obj.optJSONArray("diseases") ?: obj.optJSONArray("diseaseKeywords")
            val keywords = DiseaseKnowledgeCatalog.readStringArray(diseasesArr)
                .map { it.lowercase() }
            val preHarvest = if (obj.has("preHarvestDays") && !obj.isNull("preHarvestDays")) {
                obj.optInt("preHarvestDays", -1).takeIf { it >= 0 }
            } else null
            val maxApps = if (obj.has("maxApplications") && !obj.isNull("maxApplications")) {
                obj.optInt("maxApplications", -1).takeIf { it > 0 }
            } else null
            val reapplyDays = if (obj.has("reapplyIntervalDays") && !obj.isNull("reapplyIntervalDays")) {
                obj.optInt("reapplyIntervalDays", -1).takeIf { it > 0 }
            } else null
            val doseText = obj.optString("doseText").ifBlank { obj.optString("doseGuide") }.trim()
            val waiting = obj.optString("waitingPeriod").trim().ifBlank {
                if (preHarvest != null) "$preHarvest days" else ""
            }
            list.add(
                ApprovedProductEntry(
                    id = id,
                    cropTypes = crops,
                    diseaseKeywords = keywords,
                    productTitleBn = obj.optString("productTitleBn").trim(),
                    productTitleEn = obj.optString("productTitleEn").trim(),
                    activeIngredient = obj.optString("activeIngredient").trim(),
                    doseGuide = doseText,
                    waitingPeriod = waiting,
                    category = obj.optString("category").trim(),
                    verificationRequired = obj.optBoolean("verificationRequired", true),
                    preHarvestDays = preHarvest,
                    maxApplications = maxApps,
                    reapplyIntervalDays = reapplyDays,
                    protectiveGear = obj.optString("protectiveGear").trim(),
                    source = obj.optString("source").trim()
                )
            )
        }
        return list
    }

    fun buildPromptAllowlistBlock(
        context: Context?,
        cropType: CropType,
        @Suppress("UNUSED_PARAMETER") language: AppLanguage
    ): String {
        val entries = loadVerifiedProducts(context)
        if (entries.isEmpty()) return "NO_VERIFIED_PRODUCTS_AVAILABLE_RETURN_EMPTY_ARRAY"
        val relevant = entries.filter { entry ->
            cropType == CropType.AUTO ||
                entry.cropTypes.isEmpty() ||
                cropType in entry.cropTypes ||
                CropType.OTHER in entry.cropTypes
        }.ifEmpty { entries }
        return relevant.joinToString("\n") { entry ->
            val cropsStr = entry.cropTypes.joinToString(",") { it.wireName }
            val diseasesStr = entry.diseaseKeywords.take(5).joinToString(", ")
            val phiStr = entry.preHarvestDays?.let { "${it}d" } ?: "TBD"
            val gearStr = entry.protectiveGear.ifBlank { "Gloves & mask" }
            "- id=${entry.id} | title=${entry.productTitleEn} | crops=[$cropsStr] | targets=[$diseasesStr] | dose=${entry.doseGuide} | PHI=$phiStr | gear=$gearStr"
        }
    }

    /**
     * Validates AI-returned product suggestions strictly against verified entries in approved_products.json.
     * Drops any product that is unverified, contains placeholders, or is not in the allowlist.
     * Returns emptyList() if none remain (caller shows cultural steps + officer/16123 callout).
     */
    fun validateAndResolveProducts(
        context: Context?,
        cropType: CropType,
        diseaseName: String,
        scientificName: String,
        aiRecommendedProducts: List<AiProductRecommendationInput>,
        aiSuggestedQueries: List<String> = emptyList(),
        healthStatus: HealthStatus,
        imageIssue: ImageIssue,
        language: AppLanguage,
        maxResults: Int = 3
    ): List<RecommendedProduct> = validateAndResolveProductsFromEntries(
        entries = loadVerifiedProducts(context),
        cropType = cropType,
        diseaseName = diseaseName,
        scientificName = scientificName,
        aiRecommendedProducts = aiRecommendedProducts,
        aiSuggestedQueries = aiSuggestedQueries,
        healthStatus = healthStatus,
        imageIssue = imageIssue,
        language = language,
        maxResults = maxResults
    )

    internal fun validateAndResolveProductsFromEntries(
        entries: List<ApprovedProductEntry>,
        cropType: CropType,
        diseaseName: String,
        scientificName: String,
        aiRecommendedProducts: List<AiProductRecommendationInput>,
        aiSuggestedQueries: List<String> = emptyList(),
        healthStatus: HealthStatus,
        imageIssue: ImageIssue,
        language: AppLanguage,
        maxResults: Int = 3
    ): List<RecommendedProduct> {
        if (healthStatus == HealthStatus.HEALTHY || imageIssue != ImageIssue.NONE) {
            return emptyList()
        }
        val verifiedEntries = entries.filter { it.isVerifiedDisplaySafe() }
        if (verifiedEntries.isEmpty()) return emptyList()

        if (aiRecommendedProducts.isNotEmpty()) {
            val byId = verifiedEntries.associateBy { it.id.lowercase() }
            return aiRecommendedProducts.mapNotNull { rec ->
                val entry = byId[rec.id.trim().lowercase()] ?: return@mapNotNull null
                val cropOk = cropType == CropType.AUTO ||
                    entry.cropTypes.isEmpty() ||
                    cropType in entry.cropTypes
                if (!cropOk) return@mapNotNull null
                entry.toRecommendedProduct(
                    language = language,
                    doseOverride = rec.doseNote.takeUnless {
                        it.isBlank() || it.contains("http", ignoreCase = true)
                    },
                    preHarvestOverride = rec.preHarvestIntervalDays,
                    gearOverride = rec.protectiveGear
                ).takeIf { it.isVerifiedDisplaySafe() }
            }
                .distinctBy { it.id }
                .take(maxResults.coerceIn(1, 5))
        }

        if (aiSuggestedQueries.isNotEmpty() || diseaseName.isNotBlank()) {
            return matchProductsFromEntries(
                entries = verifiedEntries,
                cropType = cropType,
                diseaseName = diseaseName,
                scientificName = scientificName,
                aiSuggestedQueries = aiSuggestedQueries,
                language = language,
                maxResults = maxResults
            )
        }
        return emptyList()
    }

    /**
     * Strictly grounds product recommendations to verified entries in the bundled whitelist.
     * Requires explicit disease keyword hit or exact allowlist ID match; never returns unverified products.
     */
    fun matchProducts(
        context: Context?,
        cropType: CropType,
        diseaseName: String,
        scientificName: String,
        aiSuggestedQueries: List<String>,
        language: AppLanguage,
        maxResults: Int = 3
    ): List<RecommendedProduct> = matchProductsFromEntries(
        entries = loadVerifiedProducts(context),
        cropType = cropType,
        diseaseName = diseaseName,
        scientificName = scientificName,
        aiSuggestedQueries = aiSuggestedQueries,
        language = language,
        maxResults = maxResults
    )

    internal fun matchProductsFromEntries(
        entries: List<ApprovedProductEntry>,
        cropType: CropType,
        diseaseName: String,
        scientificName: String,
        aiSuggestedQueries: List<String>,
        language: AppLanguage,
        maxResults: Int = 3
    ): List<RecommendedProduct> {
        val verifiedEntries = entries.filter { it.isVerifiedDisplaySafe() }
        if (verifiedEntries.isEmpty()) return emptyList()

        val searchHaystack = buildString {
            append(diseaseName.lowercase())
            append(' ')
            append(scientificName.lowercase())
            aiSuggestedQueries.forEach {
                append(' ')
                append(it.lowercase())
            }
        }

        val scored = verifiedEntries.mapNotNull { entry ->
            val cropMatched = entry.cropTypes.isEmpty() ||
                cropType in entry.cropTypes ||
                cropType == CropType.AUTO
            if (!cropMatched) return@mapNotNull null

            val keywordHits = entry.diseaseKeywords.count { kw ->
                kw.isNotBlank() && searchHaystack.contains(kw)
            }
            val exactIdHit = aiSuggestedQueries.any { q ->
                q.trim().equals(entry.id, ignoreCase = true)
            }
            val score = (if (cropType in entry.cropTypes) 2 else 0) +
                (keywordHits * 5) +
                (if (exactIdHit) 10 else 0)
            if (keywordHits > 0 || exactIdHit) {
                entry to score
            } else {
                null
            }
        }.sortedByDescending { it.second }

        return scored
            .map { it.first }
            .distinctBy { it.id }
            .take(maxResults.coerceIn(1, 5))
            .map { it.toRecommendedProduct(language) }
            .filter { it.isVerifiedDisplaySafe() }
    }
}

data class TrustAssessment(
    val trustLevel: TrustLevel,
    val confidencePercent: Int,
    val topCandidateGap: Int?,
    val qualityStatus: ImageQualityStatus,
    val diseaseKnownForCrop: Boolean,
    val downgradeReasons: List<String>
)

object DiagnosisTrustEvaluator {
    fun evaluateTrust(
        confidencePercent: Int,
        imageIssue: ImageIssue,
        candidateDiseases: List<CandidateDisease>,
        highMin: Int = 80,
        mediumMin: Int = 60,
        candidateGapMin: Int = 15,
        qualityStatus: ImageQualityStatus = ImageQualityStatus.OK,
        diseaseKnownForCrop: Boolean = true
    ): TrustLevel = evaluateTrustDetailed(
        confidencePercent = confidencePercent,
        imageIssue = imageIssue,
        candidateDiseases = candidateDiseases,
        highMin = highMin,
        mediumMin = mediumMin,
        candidateGapMin = candidateGapMin,
        qualityStatus = qualityStatus,
        diseaseKnownForCrop = diseaseKnownForCrop
    ).trustLevel

    fun evaluateTrustDetailed(
        confidencePercent: Int,
        imageIssue: ImageIssue,
        candidateDiseases: List<CandidateDisease>,
        highMin: Int = 80,
        mediumMin: Int = 60,
        candidateGapMin: Int = 15,
        qualityStatus: ImageQualityStatus = ImageQualityStatus.OK,
        diseaseKnownForCrop: Boolean = true
    ): TrustAssessment {
        val clampedConf = confidencePercent.coerceIn(0, 100)
        val topAltConfidence = candidateDiseases.maxOfOrNull { it.confidencePercent }
        val gap = topAltConfidence?.let { clampedConf - it }

        if (imageIssue != ImageIssue.NONE) {
            return TrustAssessment(
                trustLevel = TrustLevel.RETAKE_REQUIRED,
                confidencePercent = clampedConf,
                topCandidateGap = gap,
                qualityStatus = qualityStatus,
                diseaseKnownForCrop = diseaseKnownForCrop,
                downgradeReasons = listOf("image_issue_${imageIssue.wireName.lowercase()}")
            )
        }

        var tier = when {
            clampedConf >= highMin -> 2
            clampedConf >= mediumMin -> 1
            else -> 0
        }

        val reasons = mutableListOf<String>()
        if (gap != null && gap < candidateGapMin) {
            tier -= 1
            reasons += "narrow_candidate_gap"
        }
        if (qualityStatus == ImageQualityStatus.POOR) {
            tier -= 1
            reasons += "poor_image_quality"
        }
        if (!diseaseKnownForCrop) {
            tier -= 1
            reasons += "unknown_disease_for_crop"
        }

        val resolvedTrust = when {
            tier >= 2 -> TrustLevel.HIGH
            tier == 1 -> TrustLevel.MEDIUM
            else -> TrustLevel.LOW
        }
        return TrustAssessment(
            trustLevel = resolvedTrust,
            confidencePercent = clampedConf,
            topCandidateGap = gap,
            qualityStatus = qualityStatus,
            diseaseKnownForCrop = diseaseKnownForCrop,
            downgradeReasons = reasons
        )
    }
}
