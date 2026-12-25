package com.example.data.model

import androidx.annotation.Keep
import com.example.data.location.LocationPrivacy
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CropType(val wireName: String) {
    AUTO("AUTO"),
    RICE("RICE"),
    WHEAT("WHEAT"),
    POTATO("POTATO"),
    CHILI("CHILI"),
    VEGETABLES("VEGETABLES"),
    JUTE("JUTE"),
    MANGO("MANGO"),
    BANANA("BANANA"),
    FLOWER("FLOWER"),
    OTHER("OTHER");

    fun label(strings: UiStrings): String = when (this) {
        AUTO -> strings.cropAuto
        RICE -> strings.cropRice
        WHEAT -> strings.cropWheat
        POTATO -> strings.cropPotato
        CHILI -> strings.cropChili
        VEGETABLES -> strings.cropVegetables
        JUTE -> strings.cropJute
        MANGO -> strings.cropMango
        BANANA -> strings.cropBanana
        FLOWER -> strings.cropFlower
        OTHER -> strings.cropOther
    }

    fun photoTip(strings: UiStrings): String = when (this) {
        AUTO -> strings.cropTipAuto
        RICE -> strings.cropTipRice
        WHEAT -> strings.cropTipWheat
        POTATO -> strings.cropTipPotato
        CHILI -> strings.cropTipChili
        VEGETABLES -> strings.cropTipVegetables
        JUTE -> strings.cropTipJute
        MANGO -> strings.cropTipMango
        BANANA -> strings.cropTipBanana
        FLOWER -> strings.cropTipFlower
        OTHER -> strings.cropTipOther
    }

    companion object {
        val manualCropEntries: List<CropType>
            get() = entries.filter { it != AUTO }

        val farmCropEntries: List<CropType>
            get() = entries.filter { it != AUTO && it != FLOWER }

        fun fromWire(raw: String?): CropType =
            entries.firstOrNull { it.wireName == raw } ?: OTHER
    }
}

enum class HealthStatus(val wireName: String) {
    HEALTHY("HEALTHY"),
    MILD("MILD"),
    SEVERE("SEVERE");

    fun label(strings: UiStrings): String = when (this) {
        HEALTHY -> strings.resultStatusHealthy
        MILD -> strings.resultStatusMild
        SEVERE -> strings.resultStatusSevere
    }

    companion object {
        fun fromWire(raw: String?): HealthStatus =
            entries.firstOrNull { it.wireName == raw } ?: MILD
    }
}

enum class VisualSymptomProfile {
    DARK_SPOTS,
    YELLOWING,
    WHITE_MOLD,
    LEAF_CURL
}

enum class ImageIssue(val wireName: String) {
    NONE("NONE"),
    TOO_BLURRY("TOO_BLURRY"),
    TOO_DARK("TOO_DARK"),
    TOO_FAR("TOO_FAR"),
    NOT_A_PLANT("NOT_A_PLANT"),
    GLARE("GLARE");

    companion object {
        fun fromWire(raw: String?): ImageIssue {
            val trimmed = raw?.trim()?.uppercase() ?: return NONE
            if (trimmed == "BLURRY") return TOO_BLURRY
            return entries.firstOrNull { it.wireName.equals(trimmed, ignoreCase = true) } ?: NONE
        }
    }
}

enum class TrustLevel(val wireName: String) {
    HIGH("HIGH"),
    MEDIUM("MEDIUM"),
    LOW("LOW"),
    RETAKE_REQUIRED("RETAKE_REQUIRED"),
    PRELIMINARY("PRELIMINARY");

    companion object {
        fun fromWire(raw: String?): TrustLevel =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) } ?: MEDIUM
    }
}

enum class FeedbackReason(val wireName: String) {
    WRONG_CROP("WRONG_CROP"),
    WRONG_DISEASE("WRONG_DISEASE"),
    UNCLEAR_STEPS("UNCLEAR_STEPS");

    fun label(strings: UiStrings): String = when (this) {
        WRONG_CROP -> strings.feedbackReasonWrongCrop
        WRONG_DISEASE -> strings.feedbackReasonWrongDisease
        UNCLEAR_STEPS -> strings.feedbackReasonUnclearSteps
    }

    companion object {
        fun fromWire(raw: String?): FeedbackReason? =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) }
    }
}

data class CandidateDisease(
    val name: String,
    val scientificName: String = "",
    val confidencePercent: Int = 0,
    val distinguishingHint: String = ""
) {
    fun toWireString(): String {
        val cleanName = name.replace("|", "/").trim().take(90)
        val cleanSci = scientificName.replace("|", "/").trim().take(70)
        val safeConf = confidencePercent.coerceIn(0, 100)
        val cleanHint = distinguishingHint.replace("|", "/").trim().take(120)
        return "$cleanName|$cleanSci|$safeConf|$cleanHint".take(300)
    }

    companion object {
        fun fromWire(raw: String): CandidateDisease? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val parts = trimmed.split("|")
            return if (parts.size >= 3) {
                CandidateDisease(
                    name = parts[0].trim(),
                    scientificName = parts.getOrNull(1)?.trim().orEmpty(),
                    confidencePercent = parts.getOrNull(2)?.trim()?.toIntOrNull()?.coerceIn(0, 100) ?: 0,
                    distinguishingHint = parts.getOrNull(3)?.trim().orEmpty()
                ).takeIf { it.name.isNotBlank() }
            } else {
                CandidateDisease(name = trimmed.take(120))
            }
        }
    }
}

data class RecommendedProduct(
    val id: String,
    val title: String,
    val activeIngredient: String,
    val doseGuide: String,
    val waitingPeriod: String,
    val category: String = "",
    val verificationRequired: Boolean = true,
    val preHarvestDays: Int? = null,
    val maxApplications: Int? = null,
    val reapplyIntervalDays: Int? = null,
    val protectiveGear: String = "",
    val source: String = ""
) {
    fun isVerifiedDisplaySafe(): Boolean {
        if (verificationRequired) return false
        if (id.isBlank() || id.equals("custom", ignoreCase = true) || title.isBlank()) return false
        return listOf(
            id,
            title,
            activeIngredient,
            doseGuide,
            waitingPeriod,
            category,
            protectiveGear,
            source
        ).none { containsPlaceholderMarker(it) }
    }

    fun toWireString(): String {
        val cleanId = id.replace("|", "_").trim().take(36)
        val cleanTitle = title.replace("|", "/").trim().take(64)
        val cleanAi = activeIngredient.replace("|", "/").trim().take(44)
        val cleanDose = doseGuide.replace("|", "/").trim().take(42)
        val cleanPhi = waitingPeriod.replace("|", "/").trim().take(24)
        val cleanCat = category.replace("|", "_").trim().take(18)
        val cleanGear = protectiveGear.replace("|", "/").trim().take(36)
        val cleanSource = source.replace("|", "/").trim().take(24)
        val phiDays = preHarvestDays?.takeIf { it >= 0 }?.toString().orEmpty()
        val maxApps = maxApplications?.takeIf { it > 0 }?.toString().orEmpty()
        val reapply = reapplyIntervalDays?.takeIf { it > 0 }?.toString().orEmpty()
        return "$cleanId|$cleanTitle|$cleanAi|$cleanDose|$cleanPhi|$cleanCat|$verificationRequired|$phiDays|$maxApps|$reapply|$cleanGear|$cleanSource".take(300)
    }

    companion object {
        private val PLACEHOLDER_MARKERS = listOf("todo", "placeholder", "dae_todo")

        internal fun containsPlaceholderMarker(text: String): Boolean {
            if (text.isBlank()) return false
            val lower = text.lowercase()
            return PLACEHOLDER_MARKERS.any { lower.contains(it) }
        }

        fun fromWire(raw: String): RecommendedProduct? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val parts = trimmed.split("|")
            return if (parts.size >= 5) {
                RecommendedProduct(
                    id = parts[0].trim(),
                    title = parts[1].trim(),
                    activeIngredient = parts[2].trim(),
                    doseGuide = parts[3].trim(),
                    waitingPeriod = parts[4].trim(),
                    category = parts.getOrNull(5)?.trim().orEmpty(),
                    verificationRequired = parts.getOrNull(6)?.trim()?.toBooleanStrictOrNull() ?: true,
                    preHarvestDays = parts.getOrNull(7)?.trim()?.toIntOrNull(),
                    maxApplications = parts.getOrNull(8)?.trim()?.toIntOrNull(),
                    reapplyIntervalDays = parts.getOrNull(9)?.trim()?.toIntOrNull(),
                    protectiveGear = parts.getOrNull(10)?.trim().orEmpty(),
                    source = parts.getOrNull(11)?.trim().orEmpty()
                ).takeIf { it.title.isNotBlank() }
            } else {
                RecommendedProduct(
                    id = "custom",
                    title = trimmed.take(120),
                    activeIngredient = "",
                    doseGuide = "",
                    waitingPeriod = "",
                    verificationRequired = true
                )
            }
        }
    }
}

enum class GrowthStage(val wireName: String) {
    SEEDLING("SEEDLING"),
    VEGETATIVE("VEGETATIVE"),
    FLOWERING("FLOWERING"),
    FRUITING("FRUITING"),
    MATURE("MATURE"),
    UNKNOWN("UNKNOWN");

    fun label(strings: UiStrings): String = when (this) {
        SEEDLING -> strings.growthStageSeedling
        VEGETATIVE -> strings.growthStageVegetative
        FLOWERING -> strings.growthStageFlowering
        FRUITING -> strings.growthStageFruiting
        MATURE -> strings.growthStageMature
        UNKNOWN -> strings.growthStageUnknown
    }

    companion object {
        fun fromWire(raw: String?): GrowthStage =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) } ?: UNKNOWN
    }
}

@Keep
@IgnoreExtraProperties
data class FarmRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val location: String = "",
    val primaryCrop: String = CropType.RICE.wireName,
    val plotCount: Long = 1L,
    val notes: String = "",
    val plantingDateEpochMs: Long? = null,
    val growthStage: String = GrowthStage.UNKNOWN.wireName,
    val areaValue: Double? = null,
    val areaUnit: String? = null,
    val expectedHarvestDateEpochMs: Long? = null,
    val weatherAlertsMuted: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun cropEnum(): CropType = CropType.fromWire(primaryCrop)
    fun growthStageEnum(): GrowthStage = GrowthStage.fromWire(growthStage)
    fun areaUnitEnum(): com.example.data.units.AreaUnit =
        com.example.data.units.AreaUnit.fromWire(areaUnit)

    fun toCreateMap(uid: String): Map<String, Any> {
        val rawCrop = CropType.fromWire(primaryCrop)
        val safeCrop = if (rawCrop in CropType.farmCropEntries) rawCrop else CropType.OTHER
        val cleanArea = areaValue?.takeIf { it > 0.0 && it <= 100_000.0 }
        val cleanUnit = if (cleanArea != null) areaUnitEnum().wireName else null
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "name" to name.trim().take(80),
            "location" to location.trim().take(100),
            "primaryCrop" to safeCrop.wireName,
            "plotCount" to plotCount.coerceIn(1L, 100L),
            "notes" to notes.trim().take(300),
            "plantingDateEpochMs" to plantingDateEpochMs?.takeIf { it > 0L },
            "growthStage" to growthStageEnum().wireName,
            "areaValue" to cleanArea,
            "areaUnit" to cleanUnit,
            "expectedHarvestDateEpochMs" to expectedHarvestDateEpochMs?.takeIf { it > 0L },
            "weatherAlertsMuted" to weatherAlertsMuted,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val rawCrop = CropType.fromWire(primaryCrop)
        val safeCrop = if (rawCrop in CropType.farmCropEntries) rawCrop else CropType.OTHER
        val cleanArea = areaValue?.takeIf { it > 0.0 && it <= 100_000.0 }
        val cleanUnit = if (cleanArea != null) areaUnitEnum().wireName else null
        val raw = mutableMapOf<String, Any?>(
            "name" to name.trim().take(80),
            "location" to location.trim().take(100),
            "primaryCrop" to safeCrop.wireName,
            "plotCount" to plotCount.coerceIn(1L, 100L),
            "notes" to notes.trim().take(300),
            "plantingDateEpochMs" to plantingDateEpochMs?.takeIf { it > 0L },
            "growthStage" to growthStageEnum().wireName,
            "areaValue" to cleanArea,
            "areaUnit" to cleanUnit,
            "expectedHarvestDateEpochMs" to expectedHarvestDateEpochMs?.takeIf { it > 0L },
            "weatherAlertsMuted" to weatherAlertsMuted,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class ScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cropType: String = CropType.RICE.wireName,
    val cropDisplayName: String = "",
    val cropVariety: String? = null,
    val plantOverview: String? = null,
    val farmerNotes: String? = null,
    val farmId: String? = null,
    val farmName: String? = null,
    val imageBase64: String? = null,
    val locationLabel: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val nearbySummary: String? = null,
    val nearbyAgroPlaces: List<String> = emptyList(),
    val diseaseName: String = "",
    val scientificName: String = "",
    val healthStatus: String = HealthStatus.MILD.wireName,
    val confidencePercent: Long = 0L,
    val summary: String = "",
    val symptoms: List<String> = emptyList(),
    val immediateActions: List<String> = emptyList(),
    val preventionTips: List<String> = emptyList(),
    val languageCode: String = AppLanguage.BANGLA.code,
    val treatmentStartedAt: Timestamp? = null,
    val parentScanId: String? = null,
    val lastFollowUpScanId: String? = null,
    val recoveryProbability: Long? = null,
    val imageIssue: String = ImageIssue.NONE.wireName,
    val trustLevel: String = TrustLevel.MEDIUM.wireName,
    val candidateDiseases: List<String> = emptyList(),
    val recommendedProducts: List<String> = emptyList(),
    val feedbackHelpful: Boolean? = null,
    val feedbackReason: String? = null,
    val feedbackAt: Timestamp? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null,
    val thumbBase64: String? = null,
    val photoHash: String? = null,
    val qualityStatus: String? = null
) {
    fun cropEnum(): CropType = CropType.fromWire(cropType)
    fun statusEnum(): HealthStatus = HealthStatus.fromWire(healthStatus)
    fun imageIssueEnum(): ImageIssue = ImageIssue.fromWire(imageIssue)
    fun trustLevelEnum(): TrustLevel = TrustLevel.fromWire(trustLevel)
    fun feedbackReasonEnum(): FeedbackReason? = FeedbackReason.fromWire(feedbackReason)
    fun isNonPlant(): Boolean =
        imageIssueEnum() == ImageIssue.NOT_A_PLANT ||
            isNonPlantText(cropDisplayName) ||
            isNonPlantText(diseaseName)
    fun effectiveThumbBase64(): String? =
        thumbBase64?.takeIf { it.isNotBlank() } ?: imageBase64?.takeIf { it.isNotBlank() }
    fun parsedCandidateDiseases(): List<CandidateDisease> =
        candidateDiseases.mapNotNull { CandidateDisease.fromWire(it) }.take(3)
    fun parsedRecommendedProducts(): List<RecommendedProduct> =
        recommendedProducts.mapNotNull { RecommendedProduct.fromWire(it) }.take(5)
    fun parsedVerifiedRecommendedProducts(): List<RecommendedProduct> =
        parsedRecommendedProducts().filter { it.isVerifiedDisplaySafe() }

    fun toCreateMap(uid: String): Map<String, Any> {
        val (coarseLat, coarseLon) = LocationPrivacy.coarsenLatLon(latitude, longitude)
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "cropType" to CropType.fromWire(cropType).wireName,
            "cropDisplayName" to cropDisplayName.trim().ifBlank { "Crop" }.take(80),
            "cropVariety" to cropVariety?.trim()?.takeIf { it.isNotBlank() }?.take(100),
            "plantOverview" to plantOverview?.trim()?.takeIf { it.isNotBlank() }?.take(600),
            "farmerNotes" to farmerNotes?.trim()?.takeIf { it.isNotBlank() }?.take(240),
            "farmId" to farmId?.takeIf { it.isNotBlank() }?.take(128),
            "farmName" to farmName?.takeIf { it.isNotBlank() }?.take(80),
            "thumbBase64" to thumbBase64?.takeIf { it.isNotBlank() && it.length <= 25_000 },
            "locationLabel" to locationLabel?.trim()?.takeIf { it.isNotBlank() }?.take(140),
            "latitude" to coarseLat,
            "longitude" to coarseLon,
            "nearbySummary" to nearbySummary?.trim()?.takeIf { it.isNotBlank() }?.take(1000),
            "nearbyAgroPlaces" to nearbyAgroPlaces.map { it.trim() }.filter { it.isNotEmpty() }.take(8)
                .takeIf { it.isNotEmpty() },
            "diseaseName" to diseaseName.trim().ifBlank { "Assessment" }.take(120),
            "scientificName" to scientificName.trim().take(120),
            "healthStatus" to HealthStatus.fromWire(healthStatus).wireName,
            "confidencePercent" to confidencePercent.coerceIn(0L, 100L),
            "summary" to summary.trim().ifBlank { "-" }.take(1000),
            "symptoms" to symptoms.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
            "immediateActions" to immediateActions.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
            "preventionTips" to preventionTips.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
            "languageCode" to if (languageCode == "en") "en" else "bn",
            "parentScanId" to parentScanId?.trim()?.takeIf { it.matches(VALID_DOC_ID_REGEX) },
            "lastFollowUpScanId" to lastFollowUpScanId?.trim()?.takeIf { it.matches(VALID_DOC_ID_REGEX) },
            "recoveryProbability" to recoveryProbability?.coerceIn(0L, 100L),
            "imageIssue" to ImageIssue.fromWire(imageIssue).wireName,
            "trustLevel" to TrustLevel.fromWire(trustLevel).wireName,
            "candidateDiseases" to candidateDiseases.map { it.trim().take(300) }
                .filter { it.isNotEmpty() }
                .take(3)
                .takeIf { it.isNotEmpty() },
            "recommendedProducts" to recommendedProducts.map { it.trim().take(300) }
                .filter { it.isNotEmpty() }
                .take(5)
                .takeIf { it.isNotEmpty() },
            "feedbackHelpful" to feedbackHelpful,
            "feedbackReason" to feedbackReasonEnum()?.wireName,
            "photoHash" to photoHash?.trim()?.takeIf { it.length == 16 },
            "qualityStatus" to qualityStatus?.trim()?.takeIf { it in VALID_QUALITY_STATUSES },
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toMediaCreateMap(uid: String, fullImageBase64: String): Map<String, Any> {
        val safeImage = fullImageBase64.takeIf { it.isNotBlank() && it.length <= 160_000 }
            ?: throw IllegalArgumentException("Invalid scan media payload")
        return mapOf(
            "userId" to uid,
            "imageBase64" to safeImage,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
    }

    companion object {
        private val VALID_DOC_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
        private val VALID_QUALITY_STATUSES = setOf("OK", "FAIR", "POOR")
        private val NON_PLANT_MARKERS = listOf(
            "not a plant",
            "no plant",
            "non-plant",
            "non plant",
            "not a crop",
            "no crop",
            "non-living",
            "non living",
            "গাছ নয়",
            "গাছ নয়",
            "উদ্ভিদ নয়",
            "উদ্ভিদ নয়",
            "কোনো গাছ নেই",
            "কোন গাছ নেই",
            "ফসল নয়",
            "ফসল নয়"
        )

        fun isNonPlantText(text: String?): Boolean {
            if (text.isNullOrBlank()) return false
            val normalized = text.trim().lowercase()
            return NON_PLANT_MARKERS.any { normalized.contains(it) }
        }
    }
}

data class CropDiagnosisResult(
    val detectedCropCategory: CropType,
    val detectedCropName: String,
    val plantOverview: String,
    val diseaseName: String,
    val scientificName: String,
    val detectedVariety: String,
    val healthStatus: HealthStatus,
    val confidencePercent: Int,
    val recoveryProbability: Int? = null,
    val summary: String,
    val symptoms: List<String>,
    val immediateActions: List<String>,
    val preventionTips: List<String>,
    val agronomistNote: String,
    val nearbySolutionsAdvisory: String = "",
    val imageIssue: ImageIssue = ImageIssue.NONE,
    val trustLevel: TrustLevel = TrustLevel.MEDIUM,
    val candidateDiseases: List<CandidateDisease> = emptyList(),
    val recommendedProducts: List<RecommendedProduct> = emptyList(),
    val qualityResult: com.example.data.offline.QualityResult? = null
)

data class BeforeAfterComparisonResult(
    val recoveryProbability: Int,
    val comparisonSummary: String,
    val observedDifferences: List<String> = emptyList()
)

data class TranslatedScanContent(
    val cropDisplayName: String,
    val cropVariety: String? = null,
    val plantOverview: String? = null,
    val diseaseName: String,
    val summary: String,
    val symptoms: List<String> = emptyList(),
    val immediateActions: List<String> = emptyList(),
    val preventionTips: List<String> = emptyList(),
    val nearbySummary: String? = null,
    val agronomistNote: String = "",
    val comparisonSummary: String? = null,
    val observedDifferences: List<String> = emptyList(),
    val followUpQuestion: String? = null,
    val followUpAnswer: String? = null,
    val candidateDiseases: List<CandidateDisease> = emptyList(),
    val recommendedProducts: List<RecommendedProduct> = emptyList()
)

enum class RepeatRule(val wireName: String) {
    ONCE("ONCE"),
    DAILY("DAILY"),
    EVERY_3_DAYS("EVERY_3_DAYS"),
    WEEKLY("WEEKLY"),
    CUSTOM("CUSTOM");

    fun label(strings: UiStrings, customDays: Int? = null): String = when (this) {
        ONCE -> strings.reminderRepeatOnce
        DAILY -> strings.reminderRepeatDaily
        EVERY_3_DAYS -> strings.reminderRepeatEvery3Days
        WEEKLY -> strings.reminderRepeatWeekly
        CUSTOM -> {
            val days = (customDays ?: 1).coerceIn(1, 90)
            String.format(strings.reminderRepeatCustomFmt, days)
        }
    }

    fun intervalDaysOrNull(customDays: Int?): Int? = when (this) {
        ONCE -> null
        DAILY -> 1
        EVERY_3_DAYS -> 3
        WEEKLY -> 7
        CUSTOM -> (customDays ?: 2).coerceIn(1, 90)
    }

    fun nextOccurrenceMs(fromEpochMs: Long, customDays: Int?, nowMs: Long = System.currentTimeMillis()): Long? {
        val stepDays = intervalDaysOrNull(customDays) ?: return null
        val stepMs = stepDays * 86_400_000L
        var candidate = fromEpochMs + stepMs
        while (candidate <= nowMs + 60_000L) {
            candidate += stepMs
        }
        return candidate
    }

    companion object {
        fun fromWire(raw: String?): RepeatRule =
            entries.firstOrNull { it.wireName == raw } ?: ONCE
    }
}

enum class ReminderStatus(val wireName: String) {
    PENDING("PENDING"),
    SNOOZED("SNOOZED"),
    DONE("DONE"),
    DISMISSED("DISMISSED");

    companion object {
        fun fromWire(raw: String?): ReminderStatus =
            entries.firstOrNull { it.wireName == raw } ?: PENDING
    }
}

@Keep
@IgnoreExtraProperties
data class CareReminder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scanId: String = "",
    val cropDisplayName: String = "",
    val diseaseName: String = "",
    val imageThumbBase64: String? = null,
    val triggerAtEpochMs: Long = 0L,
    val repeatRule: String = RepeatRule.ONCE.wireName,
    val customIntervalDays: Long? = null,
    val note: String? = null,
    val status: String = ReminderStatus.PENDING.wireName,
    val completedAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long = 0L,
    val planId: String? = null,
    val followUpCheckpoint: Boolean = false,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun repeatEnum(): RepeatRule = RepeatRule.fromWire(repeatRule)
    fun statusEnum(): ReminderStatus = ReminderStatus.fromWire(status)

    fun toCreateMap(uid: String): Map<String, Any> {
        val rule = repeatEnum()
        val safeCustomDays = if (rule == RepeatRule.CUSTOM) {
            (customIntervalDays ?: 2L).coerceIn(1L, 90L)
        } else {
            customIntervalDays?.coerceIn(1L, 90L)
        }
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "scanId" to scanId.trim().take(128),
            "cropDisplayName" to cropDisplayName.trim().ifBlank { "Crop" }.take(80),
            "diseaseName" to diseaseName.trim().ifBlank { "Care Reminder" }.take(120),
            "imageThumbBase64" to imageThumbBase64?.takeIf { it.isNotBlank() && it.length <= 60_000 },
            "triggerAtEpochMs" to triggerAtEpochMs.coerceAtLeast(1L),
            "repeatRule" to rule.wireName,
            "customIntervalDays" to safeCustomDays,
            "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "status" to statusEnum().wireName,
            "completedAtEpochMs" to completedAtEpochMs?.coerceAtLeast(0L),
            "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
            "planId" to planId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            "followUpCheckpoint" to followUpCheckpoint,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val rule = repeatEnum()
        val safeCustomDays = if (rule == RepeatRule.CUSTOM) {
            (customIntervalDays ?: 2L).coerceIn(1L, 90L)
        } else {
            customIntervalDays?.coerceIn(1L, 90L)
        }
        val raw = mutableMapOf<String, Any?>(
            "cropDisplayName" to cropDisplayName.trim().ifBlank { "Crop" }.take(80),
            "diseaseName" to diseaseName.trim().ifBlank { "Care Reminder" }.take(120),
            "imageThumbBase64" to imageThumbBase64?.takeIf { it.isNotBlank() && it.length <= 60_000 },
            "triggerAtEpochMs" to triggerAtEpochMs.coerceAtLeast(1L),
            "repeatRule" to rule.wireName,
            "customIntervalDays" to safeCustomDays,
            "note" to note?.trim()?.takeIf { it.isNotBlank() }?.take(300),
            "status" to statusEnum().wireName,
            "completedAtEpochMs" to completedAtEpochMs?.coerceAtLeast(0L),
            "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
            "planId" to planId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            "followUpCheckpoint" to followUpCheckpoint,
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

enum class TreatmentPlanStatus(val wireName: String) {
    ACTIVE("ACTIVE"),
    IMPROVING("IMPROVING"),
    SAME("SAME"),
    WORSE("WORSE"),
    COMPLETED("COMPLETED");

    fun label(strings: UiStrings): String = when (this) {
        ACTIVE -> strings.planStatusActive
        IMPROVING -> strings.planStatusImproving
        SAME -> strings.planStatusSame
        WORSE -> strings.planStatusWorse
        COMPLETED -> strings.planStatusCompleted
    }

    companion object {
        fun fromWire(raw: String?): TreatmentPlanStatus =
            entries.firstOrNull { it.wireName.equals(raw?.trim(), ignoreCase = true) } ?: ACTIVE
    }
}

data class TreatmentPlanStep(
    val stepId: String,
    val dayOffset: Int,
    val isFollowUp: Boolean = false,
    val isDone: Boolean = false,
    val productId: String = "",
    val title: String
) {
    fun toWireString(): String {
        val cleanId = stepId.replace("|", "_").trim().ifBlank { "step" }.take(32)
        val safeDay = dayOffset.coerceIn(0, 60)
        val cleanProduct = productId.replace("|", "_").trim().take(36)
        val cleanTitle = title.replace("|", "/").trim().ifBlank { "Step" }.take(180)
        return "$cleanId|$safeDay|$isFollowUp|$isDone|$cleanProduct|$cleanTitle".take(300)
    }

    companion object {
        fun fromWire(raw: String): TreatmentPlanStep? {
            val trimmed = raw.trim()
            if (trimmed.isEmpty()) return null
            val parts = trimmed.split("|")
            return if (parts.size >= 6) {
                TreatmentPlanStep(
                    stepId = parts[0].trim().ifBlank { "step" },
                    dayOffset = parts[1].trim().toIntOrNull()?.coerceIn(0, 60) ?: 0,
                    isFollowUp = parts[2].trim().toBooleanStrictOrNull() ?: false,
                    isDone = parts[3].trim().toBooleanStrictOrNull() ?: false,
                    productId = parts[4].trim(),
                    title = parts.drop(5).joinToString("|").trim().ifBlank { "Step" }
                )
            } else {
                TreatmentPlanStep(
                    stepId = "step_${trimmed.hashCode() and 0x7FFF}",
                    dayOffset = 0,
                    title = trimmed.take(180)
                )
            }
        }
    }
}

@Keep
@IgnoreExtraProperties
data class TreatmentPlan(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scanId: String = "",
    val farmId: String? = null,
    val cropDisplayName: String = "",
    val diseaseName: String = "",
    val status: String = TreatmentPlanStatus.ACTIVE.wireName,
    val steps: List<String> = emptyList(),
    val followUpDays: List<Long> = listOf(3L, 7L),
    val consecutiveWorseCount: Long = 0L,
    val latestRecoveryPercent: Long? = null,
    val startedAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun statusEnum(): TreatmentPlanStatus = TreatmentPlanStatus.fromWire(status)
    fun parsedSteps(): List<TreatmentPlanStep> =
        steps.mapNotNull { TreatmentPlanStep.fromWire(it) }.take(12)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "scanId" to scanId.trim().take(128),
            "farmId" to farmId?.trim()?.takeIf { it.isNotBlank() }?.take(128),
            "cropDisplayName" to cropDisplayName.trim().ifBlank { "Crop" }.take(80),
            "diseaseName" to diseaseName.trim().ifBlank { "Treatment Plan" }.take(120),
            "status" to statusEnum().wireName,
            "steps" to steps.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(12),
            "followUpDays" to followUpDays.map { it.coerceIn(1L, 30L) }.distinct().take(4),
            "consecutiveWorseCount" to consecutiveWorseCount.coerceIn(0L, 20L),
            "latestRecoveryPercent" to latestRecoveryPercent?.coerceIn(0L, 100L),
            "startedAtEpochMs" to startedAtEpochMs.coerceAtLeast(1L),
            "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }

    fun toUpdateMap(): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "status" to statusEnum().wireName,
            "steps" to steps.map { it.trim().take(300) }.filter { it.isNotEmpty() }.take(12),
            "followUpDays" to followUpDays.map { it.coerceIn(1L, 30L) }.distinct().take(4),
            "consecutiveWorseCount" to consecutiveWorseCount.coerceIn(0L, 20L),
            "latestRecoveryPercent" to latestRecoveryPercent?.coerceIn(0L, 100L),
            "updatedAtEpochMs" to updatedAtEpochMs.coerceAtLeast(1L),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

@Keep
@IgnoreExtraProperties
data class FeedbackSubmission(
    @DocumentId val id: String = "",
    val userId: String = "",
    val scanId: String = "",
    val verdict: String = "YES",
    val correctCropId: String? = null,
    val correctDiseaseId: String? = null,
    val photoConsent: Boolean = false,
    val reason: String? = null,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun toCreateMap(uid: String): Map<String, Any> {
        val safeVerdict = if (verdict.equals("NO", ignoreCase = true)) "NO" else "YES"
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "scanId" to scanId.trim().take(128),
            "verdict" to safeVerdict,
            "correctCropId" to correctCropId?.trim()?.takeIf { it.isNotBlank() }?.take(64),
            "correctDiseaseId" to correctDiseaseId?.trim()?.takeIf { it.isNotBlank() }?.take(96),
            "photoConsent" to photoConsent,
            "reason" to reason?.trim()?.takeIf { it.isNotBlank() }?.take(64),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

data class CropVarietyOption(
    val id: String,
    val labelBn: String,
    val labelEn: String
) {
    fun label(language: AppLanguage): String =
        if (language == AppLanguage.BANGLA) labelBn else labelEn
}

object CropVarietyCatalog {
    fun optionsFor(cropType: CropType): List<CropVarietyOption> = when (cropType) {
        CropType.AUTO -> emptyList()
        CropType.RICE -> listOf(
            CropVarietyOption("boro_brri28", "বোরো (ব্রি ধান-২৮ / ২৯)", "Boro (BRRI Dhan-28 / 29)"),
            CropVarietyOption("aman_swarna", "আমন (স্বর্ণা / ব্রি ধান-৪৯)", "Aman (Swarna / BRRI Dhan-49)"),
            CropVarietyOption("aus_brri48", "আউশ (ব্রি ধান-৪৮)", "Aus (BRRI Dhan-48)"),
            CropVarietyOption("aromatic_chinigura", "সুগন্ধি (চিনিগুড়া / কাটারিভোগ)", "Aromatic (Chinigura / Kataribhog)"),
            CropVarietyOption("hybrid_rice", "হাইব্রিড ধান", "Hybrid Rice")
        )
        CropType.WHEAT -> listOf(
            CropVarietyOption("bari_gom33", "বারি গম-৩৩ (ব্লাস্ট সহনশীল)", "BARI Gom-33 (Blast tolerant)"),
            CropVarietyOption("bari_gom30", "বারি গম-৩০ / ৩২", "BARI Gom-30 / 32"),
            CropVarietyOption("shatabdi_pradip", "শতাব্দী / প্রদীপ", "Shatabdi / Pradip")
        )
        CropType.POTATO -> listOf(
            CropVarietyOption("diamant", "ডায়মন্ড (বারি আলু-৭)", "Diamant (BARI Alu-7)"),
            CropVarietyOption("cardinal", "কার্ডিনাল / গ্র্যানুলা", "Cardinal / Granola"),
            CropVarietyOption("lal_pakri", "লাল পাকড়ি / দেশি আলু", "Lal Pakri / Deshi")
        )
        CropType.CHILI -> listOf(
            CropVarietyOption("bogra_deshi", "বগুড়া / দেশি মরিচ", "Bogra / Deshi Chili"),
            CropVarietyOption("bindu_kacha", "বিন্দু / কাঁচা মরিচ", "Bindu / Green Chili"),
            CropVarietyOption("naga_bombai", "নাগা / বোম্বাই মরিচ", "Naga / Bombai Chili")
        )
        CropType.VEGETABLES -> listOf(
            CropVarietyOption("tomato", "টমেটো", "Tomato"),
            CropVarietyOption("brinjal", "বেগুন", "Brinjal / Eggplant"),
            CropVarietyOption("bottle_gourd", "লাউ / মিষ্টিকুমড়া", "Bottle Gourd / Pumpkin"),
            CropVarietyOption("cucumber", "শসা / করলা", "Cucumber / Bitter Gourd"),
            CropVarietyOption("okra_bean", "ঢেঁড়স / শিম", "Okra / Country Bean")
        )
        CropType.JUTE -> listOf(
            CropVarietyOption("tosha_jute", "তোষা পাট", "Tosha Jute"),
            CropVarietyOption("deshi_jute", "দেশি পাট", "Deshi Jute"),
            CropVarietyOption("bari_mustard", "সরিষা (বারি সরিষা-১৪)", "Mustard (BARI Sarisha-14)")
        )
        CropType.MANGO -> listOf(
            CropVarietyOption("himsagar", "হিমসাগর / ক্ষীরসাপাত", "Himsagar / Khirsapat"),
            CropVarietyOption("amrapali", "আম্রপালি", "Amrapali"),
            CropVarietyOption("langra_fazli", "ল্যাংড়া / ফজলি", "Langra / Fazli"),
            CropVarietyOption("litchi", "লিচু (বোম্বাই / চায়না-৩)", "Litchi (Bombai / China-3)")
        )
        CropType.BANANA -> listOf(
            CropVarietyOption("sagor_kola", "সাগর কলা", "Sagor Banana"),
            CropVarietyOption("sabri_champa", "সবরি / চম্পা কলা", "Sabri / Champa Banana"),
            CropVarietyOption("papaya", "পেঁপে (শাহী / রেড লেডি)", "Papaya (Shahi / Red Lady)")
        )
        CropType.FLOWER -> listOf(
            CropVarietyOption("rose", "গোলাপ", "Rose"),
            CropVarietyOption("marigold", "গাঁদা ফুল", "Marigold"),
            CropVarietyOption("hibiscus", "জবা ফুল", "Hibiscus")
        )
        CropType.OTHER -> listOf(
            CropVarietyOption("maize", "ভুট্টা", "Maize / Corn"),
            CropVarietyOption("lentil", "মসুর / খেসারি ডাল", "Lentil / Pulse"),
            CropVarietyOption("betel_leaf", "পান", "Betel Leaf (Paan)")
        )
    }
}

data class DiseaseGuideEntry(
    val id: String,
    val cropType: CropType,
    val severity: HealthStatus,
    val visualProfile: VisualSymptomProfile,
    val titleBn: String,
    val titleEn: String,
    val scientificName: String,
    val cropLabelBn: String,
    val cropLabelEn: String,
    val symptomsBn: String,
    val symptomsEn: String,
    val controlBn: String,
    val controlEn: String,
    val possibleCauseBn: String = "",
    val possibleCauseEn: String = "",
    val preventionBn: String = "",
    val preventionEn: String = "",
    val subCropKey: String = "",
    val subCropLabelBn: String = "",
    val subCropLabelEn: String = "",
    val immediateActionsBn: List<String> = emptyList(),
    val immediateActionsEn: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val wiltingBias: Float = 0.1f,
    val curlBias: Float = 0.1f
) {
    fun resolvedPossibleCause(language: AppLanguage): String {
        val explicit = if (language == AppLanguage.BANGLA) possibleCauseBn else possibleCauseEn
        if (explicit.isNotBlank()) return explicit
        val sci = scientificName.trim()
        return if (language == AppLanguage.BANGLA) {
            when (visualProfile) {
                VisualSymptomProfile.DARK_SPOTS ->
                    if (sci.isNotBlank()) "সম্ভাব্য জীবাণু: $sci - আর্দ্র আবহাওয়া, বৃষ্টির ঝাপটা বা সংক্রমিত পাতা ও মাটি থেকে ছত্রাক/ব্যাকটেরিয়াজনিত দাগ ছড়াতে পারে।"
                    else "আর্দ্র আবহাওয়া, অতিরিক্ত নাইট্রোজেন ও জীবাণু সংক্রমণের কারণে পাতায় বা ফলে দাগ দেখা দিতে পারে।"
                VisualSymptomProfile.YELLOWING ->
                    if (sci.isNotBlank()) "সম্ভাব্য কারণ: $sci - পুষ্টির ঘাটতি, জলাবদ্ধতা বা পাতার রস শোষক জীবাণুর সংক্রমণে ক্লোরোফিল নষ্ট হয়ে পাতা হলুদ হয়।"
                    else "পুষ্টির ঘাটতি, অতিরিক্ত পানি জমা বা ব্যাকটেরিয়া/ভাইরাস সংক্রমণের কারণে পাতা হলুদ হতে পারে।"
                VisualSymptomProfile.WHITE_MOLD ->
                    if (sci.isNotBlank()) "সম্ভাব্য জীবাণু: $sci - কুয়াশা, ঘন ছায়া ও আর্দ্র বাতাসে $sci জাতীয় ছত্রাকের গুঁড়ো বা তুলার মতো আস্তরণ জন্মে।"
                    else "উচ্চ আর্দ্রতা, কম রোদ ও ছত্রাকের আক্রমণে পাতায় সাদা গুঁড়ো বা ছোপ জমে।"
                VisualSymptomProfile.LEAF_CURL ->
                    if (sci.isNotBlank()) "সম্ভাব্য জীবাণু: $sci - সাদা মাছি, থ্রিপস বা জাব পোকার মাধ্যমে ছড়ানো ভাইরাস ও রস শোষণের ফলে পাতা কুঁকড়ে যায়।"
                    else "সাদা মাছি ও থ্রিপসের আক্রমণ বা ভাইরাস সংক্রমণের কারণে কচি পাতা কুঁকড়ে যায়।"
            }
        } else {
            when (visualProfile) {
                VisualSymptomProfile.DARK_SPOTS ->
                    if (sci.isNotBlank()) "Likely pathogen: $sci - spreads through humid conditions, rain splash, infected seed, or crop debris."
                    else "Fungal or bacterial infection triggered by high humidity, rain splash, or excess nitrogen."
                VisualSymptomProfile.YELLOWING ->
                    if (sci.isNotBlank()) "Likely cause: $sci - chlorophyll breakdown from bacterial/viral stress, waterlogging, or nutrient deficiency."
                    else "Nutrient imbalance, root waterlogging, or vascular/foliar infection."
                VisualSymptomProfile.WHITE_MOLD ->
                    if (sci.isNotBlank()) "Likely pathogen: $sci - thrives in cool, misty, humid air and dense shaded foliage."
                    else "Fungal mildew or mealybug buildup promoted by poor airflow and high humidity."
                VisualSymptomProfile.LEAF_CURL ->
                    if (sci.isNotBlank()) "Likely cause: $sci - sap-sucking vectors (whiteflies/thrips/aphids) or viral infection distorting young shoots."
                    else "Thrips/whitefly feeding damage or vector-borne viral leaf curl stress."
            }
        }
    }

    fun resolvedPrevention(language: AppLanguage): String {
        val explicit = if (language == AppLanguage.BANGLA) preventionBn else preventionEn
        if (explicit.isNotBlank()) return explicit
        return if (language == AppLanguage.BANGLA) controlBn else controlEn
    }
}

object AgronomyGuideCatalog {
    val entries: List<DiseaseGuideEntry> = listOf(
        DiseaseGuideEntry(
            id = "rice_blast",
            cropType = CropType.RICE,
            severity = HealthStatus.SEVERE,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "ধানের ব্লাস্ট ও গিঁট পচা রোগ",
            titleEn = "Rice Blast & Neck Blast",
            scientificName = "Pyricularia oryzae",
            cropLabelBn = "ধান",
            cropLabelEn = "Rice",
            symptomsBn = "পাতায় চোখের আকৃতির ছাই রঙের দাগ দেখা যায় যার চারপাশ বাদামি; শীষের গোড়া কালো হয়ে চিটা হতে পারে।",
            symptomsEn = "Diamond/eye-shaped gray-centered lesions with brown margins on leaves; blackened panicle necks cause empty grains.",
            controlBn = "ইউরিয়া সার কমিয়ে সুষম পটাশ দিন, জমিতে ২-৩ ইঞ্চি পানি ধরে রাখুন এবং প্রাথমিক অবস্থায় ট্রাইসাইক্লাজল গ্রুপের ছত্রাকনাশক স্প্রে করুন।",
            controlEn = "Reduce excess urea, apply balanced potash, maintain standing water, and spray recommended fungicides at early onset."
        ),
        DiseaseGuideEntry(
            id = "rice_brown_spot",
            cropType = CropType.RICE,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "ধানের বাদামি দাগ রোগ",
            titleEn = "Rice Brown Spot",
            scientificName = "Bipolaris oryzae",
            cropLabelBn = "ধান",
            cropLabelEn = "Rice",
            symptomsBn = "ধানের পাতায় তিলের মতো ছোট গোল গাঢ় বাদামি দাগ পড়ে, পুষ্টিহীন জমিতে দাগ পুরো পাতায় ছড়ায়।",
            symptomsEn = "Small sesame-like dark brown oval spots with yellow halos across rice leaves, especially in nutrient-poor soil.",
            controlBn = "জমিতে সুষম পটাশ, জিঙ্ক ও জৈব সার প্রয়োগ করুন এবং শোধিত বীজ ব্যবহার করুন।",
            controlEn = "Apply balanced potassium and zinc fertilizers, improve soil organic matter, and use treated clean seed."
        ),
        DiseaseGuideEntry(
            id = "rice_blb",
            cropType = CropType.RICE,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.YELLOWING,
            titleBn = "ধানের পাতা পোড়া (বিএলবি) রোগ",
            titleEn = "Rice Bacterial Leaf Blight",
            scientificName = "Xanthomonas oryzae pv. oryzae",
            cropLabelBn = "ধান",
            cropLabelEn = "Rice",
            symptomsBn = "পাতার আগা ও কিনারা থেকে ঢেউ খেলানো হলদে-সাদা দাগ নিচের দিকে নামতে থাকে ও পাতা শুকিয়ে খড়ের মতো হয়।",
            symptomsEn = "Water-soaked wavy yellow-white streaks start at leaf tips/margins and dry out leaves into straw color.",
            controlBn = "ইউরিয়া উপরি প্রয়োগ সাময়িক বন্ধ রাখুন, বিঘাপ্রতি ৫ কেজি পটাশ দিন এবং জমির অতিরিক্ত পানি সরিয়ে দিন।",
            controlEn = "Pause nitrogen top-dressing, apply extra potassium, and drain stagnant flood water after heavy wind or rain."
        ),
        DiseaseGuideEntry(
            id = "rice_sheath_blight",
            cropType = CropType.RICE,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "ধানের খোলপচা রোগ",
            titleEn = "Rice Sheath Blight",
            scientificName = "Rhizoctonia solani",
            cropLabelBn = "ধান",
            cropLabelEn = "Rice",
            symptomsBn = "পানির স্তরের কাছে ধানের খোলে সবুজাভ-ধূসর দাগ পড়ে যা পরে বাদামি কিনারাসহ বড় ছোপে পরিণত হয়।",
            symptomsEn = "Greenish-gray water-soaked lesions on lower leaf sheaths near water line turning into large brown-bordered blotches.",
            controlBn = "অতিরিক্ত ঘন রোপণ ও ইউরিয়া এড়িয়ে চলুন, আইল পরিষ্কার রাখুন এবং প্রাথমিক অবস্থায় অনুমোদিত ছত্রাকনাশক দিন।",
            controlEn = "Avoid excessive planting density and nitrogen, keep bunds weed-free, and apply recommended fungicide early."
        ),
        DiseaseGuideEntry(
            id = "wheat_leaf_rust",
            cropType = CropType.WHEAT,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "গমের পাতার মরিচা রোগ (লিফ রাস্ট)",
            titleEn = "Wheat Leaf & Stem Rust",
            scientificName = "Puccinia triticina",
            cropLabelBn = "গম",
            cropLabelEn = "Wheat",
            symptomsBn = "গমের সরু পাতা ও কাণ্ডে মরিচার মতো কমলা-বাদামি গুঁড়ো ফুসকুড়ি দেখা যায় যা হাত লাগালে গুঁড়ো ঝরে পড়ে।",
            symptomsEn = "Orange-brown powdery rust pustules scattered along wheat leaf blades and stems that smudge when touched.",
            controlBn = "প্রতিরোধী জাত (বারি গম-৩৩/৩২) চাষ করুন এবং রোগ ছড়ানোর শুরুতেই প্রোপিকোনাজল বা অনুমোদিত ছত্রাকনাশক স্প্রে করুন।",
            controlEn = "Grow resistant BARI wheat varieties and apply recommended triazole fungicide early if rust spreads before grain fill."
        ),
        DiseaseGuideEntry(
            id = "wheat_blast",
            cropType = CropType.WHEAT,
            severity = HealthStatus.SEVERE,
            visualProfile = VisualSymptomProfile.WHITE_MOLD,
            titleBn = "গমের ব্লাস্ট রোগ",
            titleEn = "Wheat Blast",
            scientificName = "Magnaporthe oryzae Triticum",
            cropLabelBn = "গম",
            cropLabelEn = "Wheat",
            symptomsBn = "গমের শীষের আংশিক বা উপরের অংশ হঠাৎ সাদা/শুকনো হয়ে যায় এবং দানা পুষ্ট হয় না, শীষের অক্ষে কালো দাগ থাকে।",
            symptomsEn = "Partial or complete bleaching (whitening) of wheat spikes above a dark necrotic lesion on the rachis.",
            controlBn = "বারি গম-৩৩ এর মতো প্রতিরোধী জাত চাষ করুন, সময়মতো (১৫-৩০ নভেম্বর) বীজ বপন করুন ও শীষ বের হলে প্রতিরোধমূলক স্প্রে করুন।",
            controlEn = "Grow resistant varieties (e.g., BARI Gom-33), sow early (mid-late Nov), and apply preventive fungicide at heading."
        ),
        DiseaseGuideEntry(
            id = "wheat_leaf_blight",
            cropType = CropType.WHEAT,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.YELLOWING,
            titleBn = "গমের পাতা ঝলসানো রোগ",
            titleEn = "Wheat Spot Blotch & Leaf Blight",
            scientificName = "Bipolaris sorokiniana",
            cropLabelBn = "গম",
            cropLabelEn = "Wheat",
            symptomsBn = "নিচের পাতায় ডিম্বাকার বাদামি দাগ পড়ে যা চারপাশে হলুদ আভা তৈরি করে ও পুরো পাতা শুকিয়ে যায়।",
            symptomsEn = "Elongated dark brown lesions surrounded by yellowing chlorosis spreading upward from lower wheat leaves.",
            controlBn = "শস্য পর্যায় অনুসরণ করুন, সুষম সার দিন এবং আক্রান্ত জমির অবশিষ্টাংশ সরিয়ে ফেলুন।",
            controlEn = "Rotate crops, maintain balanced NPK nutrition, and remove heavily infected lower leaf debris."
        ),
        DiseaseGuideEntry(
            id = "potato_late_blight",
            cropType = CropType.POTATO,
            severity = HealthStatus.SEVERE,
            visualProfile = VisualSymptomProfile.WHITE_MOLD,
            titleBn = "আলুর মড়ক বা নাবী ধসা রোগ",
            titleEn = "Potato Late Blight",
            scientificName = "Phytophthora infestans",
            cropLabelBn = "আলু",
            cropLabelEn = "Potato",
            symptomsBn = "শীত ও কুয়াশায় পাতায় পানি ভেজা কালচে দাগ পড়ে, পাতার নিচে সাদা তুলার মতো ছত্রাক দেখা যায় ও গাছ দ্রুত পচে যায়।",
            symptomsEn = "Water-soaked dark lesions on leaves with white downy mold underneath in cool foggy weather, rapidly rotting foliage.",
            controlBn = "কুয়াশা ও মেঘলা আবহাওয়ায় সেচ কমিয়ে দিন, রোগের শুরুতেই অনুমোদিত ছত্রাকনাশক স্প্রে করুন এবং আক্রান্ত গাছ সরিয়ে ফেলুন।",
            controlEn = "Reduce irrigation during foggy cold spells, spray recommended blight fungicides promptly, and rogue infected plants."
        ),
        DiseaseGuideEntry(
            id = "potato_early_blight",
            cropType = CropType.POTATO,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "আলুর আগাম ধসা রোগ",
            titleEn = "Potato Early Blight",
            scientificName = "Alternaria solani",
            cropLabelBn = "আলু",
            cropLabelEn = "Potato",
            symptomsBn = "নিচের পুরোনো পাতায় গোলাকার গাঢ় বাদামি দাগ পড়ে ও দাগের ভেতরে বৃত্তাকার রিং দেখা যায়।",
            symptomsEn = "Circular dark brown lesions with target-like concentric rings starting on older lower potato leaves.",
            controlBn = "জমিতে পর্যাপ্ত পটাশ ও জৈব সার দিন এবং আক্রান্ত নিচের পাতা সরিয়ে অনুমোদিত ছত্রাকনাশক ব্যবহার করুন।",
            controlEn = "Maintain balanced potash fertilization, remove lower infected foliage, and apply approved fungicide if needed."
        ),
        DiseaseGuideEntry(
            id = "chili_leaf_curl",
            cropType = CropType.CHILI,
            severity = HealthStatus.SEVERE,
            visualProfile = VisualSymptomProfile.LEAF_CURL,
            titleBn = "মরিচের পাতা কোঁকড়ানো রোগ",
            titleEn = "Chili Leaf Curl Virus",
            scientificName = "Begomovirus (Whitefly / Thrips vector)",
            cropLabelBn = "মরিচ",
            cropLabelEn = "Chili",
            symptomsBn = "মরিচের কচি পাতা ওপর বা নিচের দিকে নৌকার মতো কুঁকড়ে যায়, পাতা ছোট ও হলদেটে হয়ে ফুল-ফল ঝরে পড়ে।",
            symptomsEn = "Young chili leaves curl upward or downward, become puckered and yellowish, with stunted growth and flower drop.",
            controlBn = "সাদা মাছি ও থ্রিপস দমনে হলুদ আঠালো ফাঁদ ও নিম তেল (৫ মিলি/লিটার) স্প্রে করুন এবং মারাত্মক আক্রান্ত গাছ তুলে পুঁতে দিন।",
            controlEn = "Control whiteflies/thrips with yellow sticky traps and neem oil spray, and rogue severely infected plants early."
        ),
        DiseaseGuideEntry(
            id = "chili_anthracnose",
            cropType = CropType.CHILI,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "মরিচের অ্যানথ্রাকনোজ ও ডগা মরা রোগ",
            titleEn = "Chili Anthracnose & Dieback",
            scientificName = "Colletotrichum capsici",
            cropLabelBn = "মরিচ",
            cropLabelEn = "Chili",
            symptomsBn = "পাকা বা কাঁচা মরিচের গায়ে দেবে যাওয়া কালচে-বাদামি গোল দাগ পড়ে এবং ডগা ওপর থেকে নিচের দিকে শুকিয়ে মরে।",
            symptomsEn = "Sunken dark brown circular lesions on chili pods and dieback of tender twigs starting from the tip.",
            controlBn = "আক্রান্ত মরিচ ও শুকনো ডগা কেটে ধ্বংস করুন, জমিতে পানি নিষ্কাশন ঠিক রাখুন ও কপার বা অনুমোদিত ছত্রাকনাশক স্প্রে করুন।",
            controlEn = "Prune and destroy infected pods and twigs, improve drainage, and apply approved copper-based fungicide."
        ),
        DiseaseGuideEntry(
            id = "vegetable_early_blight",
            cropType = CropType.VEGETABLES,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "টমেটো ও বেগুনের আগাম ধসা রোগ",
            titleEn = "Tomato & Brinjal Early Blight",
            scientificName = "Alternaria solani",
            cropLabelBn = "শাকসবজি",
            cropLabelEn = "Vegetables",
            symptomsBn = "নিচের বয়স্ক পাতায় গোলাকার গাঢ় বাদামি দাগ পড়ে যার ভেতরে চক্রাকার রিং দেখা যায় ও পাতা হলুদ হয়ে ঝরে পড়ে।",
            symptomsEn = "Dark brown circular spots with concentric target-like rings on older lower leaves, causing yellowing and defoliation.",
            controlBn = "নিচের আক্রান্ত পাতা কেটে পুড়িয়ে ফেলুন, গাছের গোড়ায় পানি জমতে দেবেন না এবং মালচিং ব্যবহার করুন।",
            controlEn = "Prune and destroy lower infected leaves, avoid overhead watering, and use mulch to prevent soil splash."
        ),
        DiseaseGuideEntry(
            id = "cucurbit_mildew",
            cropType = CropType.VEGETABLES,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.WHITE_MOLD,
            titleBn = "লাউ, শসা ও কুমড়ার পাউডারি মিলডিউ",
            titleEn = "Cucurbit Powdery & Downy Mildew",
            scientificName = "Podosphaera xanthii",
            cropLabelBn = "শাকসবজি",
            cropLabelEn = "Vegetables",
            symptomsBn = "পাতার ওপর সাদা আটার গুঁড়োর মতো আস্তরণ বা হলদে কোণাকৃতি দাগ পড়ে এবং পাতা শুকিয়ে যায়।",
            symptomsEn = "White powdery flour-like patches or yellow angular spots on gourd, cucumber, and pumpkin leaves.",
            controlBn = "আক্রান্ত পুরোনো পাতা সরিয়ে ফেলুন, মাচায় আলো-বাতাস চলাচল বাড়ান ও প্রয়োজনে সালফার/অনুমোদিত ছত্রাকনাশক স্প্রে করুন।",
            controlEn = "Remove heavily affected older leaves, improve trellis airflow, and apply sulfur or approved fungicide if spreading."
        ),
        DiseaseGuideEntry(
            id = "jute_stem_rot",
            cropType = CropType.JUTE,
            severity = HealthStatus.SEVERE,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "পাটের কাণ্ড পচা রোগ",
            titleEn = "Jute Stem Rot",
            scientificName = "Macrophomina phaseolina",
            cropLabelBn = "পাট ও সরিষা",
            cropLabelEn = "Jute & Mustard",
            symptomsBn = "পাটের কাণ্ডে কালচে লম্বা দাগ পড়ে, ছাল পচে ফেটে যায় এবং গাছ গোড়া থেকে ভেঙে পড়ে।",
            symptomsEn = "Dark necrotic streaks on jute stems causing bark shredding, rotting, and plant lodging.",
            controlBn = "জমিতে অতিরিক্ত পানি জমতে দেবেন না, আক্রান্ত গাছ তুলে ফেলুন ও শোধিত বীজ ব্যবহার করুন।",
            controlEn = "Drain stagnant water, uproot diseased plants early, and use treated certified seed in the next season."
        ),
        DiseaseGuideEntry(
            id = "mustard_alternaria",
            cropType = CropType.JUTE,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.YELLOWING,
            titleBn = "সরিষার পাতা ও ফল ঝলসানো রোগ",
            titleEn = "Mustard Alternaria Blight",
            scientificName = "Alternaria brassicae",
            cropLabelBn = "পাট ও সরিষা",
            cropLabelEn = "Jute & Mustard",
            symptomsBn = "সরিষার পাতা ও শুঁটিতে ছোট গোলাকার কালচে দাগ ও চারপাশে হলুদ আভা পড়ে।",
            symptomsEn = "Dark circular lesions with yellow halos on mustard foliage and siliquae pods reducing seed fill.",
            controlBn = "সময়মতো বীজ বপন করুন, আক্রান্ত পাতা সরান এবং প্রয়োজনে ইপ্রোডিয়ন বা অনুমোদিত ছত্রাকনাশক স্প্রে করুন।",
            controlEn = "Sow early in optimum season, clear crop residue, and spray approved fungicide if pod spotting spreads."
        ),
        DiseaseGuideEntry(
            id = "mango_anthracnose",
            cropType = CropType.MANGO,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "আমের অ্যানথ্রাকনোজ ও হপার পোকা",
            titleEn = "Mango Anthracnose & Hopper",
            scientificName = "Colletotrichum gloeosporioides",
            cropLabelBn = "আম ও লিচু",
            cropLabelEn = "Mango & Litchi",
            symptomsBn = "কচি পাতা ও মুকুলে কালো দাগ পড়ে ও মুকুল শুকিয়ে ঝরে যায়; হপার পোকার আঠালো রসে কালো ছত্রাক জমে।",
            symptomsEn = "Black necrotic spots on young leaves and blossoms causing flower drop; sticky honeydew from hoppers causes sooty mold.",
            controlBn = "মরা ডালপালা ছাঁটাই করুন, মুকুল আসার পর ও গুটি বাঁধার সময় অনুমোদিত ছত্রাকনাশক ও বালাইনাশক স্প্রে করুন।",
            controlEn = "Prune dead twigs for canopy light, and apply recommended blossom sprays at panicle emergence and fruit set."
        ),
        DiseaseGuideEntry(
            id = "banana_sigatoka",
            cropType = CropType.BANANA,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.YELLOWING,
            titleBn = "কলার কালো সিগাটোকা দাগ রোগ",
            titleEn = "Banana Black Sigatoka",
            scientificName = "Pseudocercospora fijiensis",
            cropLabelBn = "কলা ও পেঁপে",
            cropLabelEn = "Banana & Papaya",
            symptomsBn = "পাতার শিরার সমান্তরালে ছোট লালচে-বাদামি রেখা শুরু হয়ে বড় কালচে ও হলুদ দাগে রূপ নেয় ও পাতা শুকিয়ে যায়।",
            symptomsEn = "Tiny reddish-brown streaks parallel to leaf veins turn into dark necrotic patches with yellow halos.",
            controlBn = "শুকনো বা আক্রান্ত পাতার অংশ কেটে সরিয়ে ফেলুন, বাগানে পানি নিষ্কাশন ঠিক রাখুন এবং পর্যাপ্ত দূরত্ব বজায় রাখুন।",
            controlEn = "De-leaf heavily infected tissue, ensure good field drainage, and maintain proper plant spacing."
        ),
        DiseaseGuideEntry(
            id = "flower_garden_care",
            cropType = CropType.FLOWER,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.WHITE_MOLD,
            titleBn = "ফুলের পাতার সাদা ছত্রাক ও মিলিবাগ",
            titleEn = "Flower Powdery Mildew & Mealybug",
            scientificName = "Podosphaera pannosa / Phenacoccus spp.",
            cropLabelBn = "ফুল ও বাগান",
            cropLabelEn = "Flowers & Garden",
            symptomsBn = "গোলাপ, জবা বা গাঁদার কচি পাতা ও কুঁড়িতে সাদা গুঁড়ো ছত্রাক বা তুলোর মতো সাদা মিলিবাগ পোকা জমে।",
            symptomsEn = "White powdery mildew or cottony white mealybug clusters on rose, hibiscus, or marigold buds and young leaves.",
            controlBn = "সকালবেলা হালকা সাবান-পানি বা নিম তেল স্প্রে করুন, আক্রান্ত শুকনো ডাল ছাঁটাই করুন ও গাছের গোড়ায় বাতাস চলাচল রাখুন।",
            controlEn = "Spray mild soapy water or neem oil in the morning, prune affected buds, and keep plant spacing airy."
        ),
        DiseaseGuideEntry(
            id = "other_maize_blight",
            cropType = CropType.OTHER,
            severity = HealthStatus.MILD,
            visualProfile = VisualSymptomProfile.DARK_SPOTS,
            titleBn = "ভুট্টা, ডাল ও স্থানীয় ফসলের পাতা পোড়া",
            titleEn = "Maize & Local Crop Leaf Blight",
            scientificName = "Exserohilum turcicum / Cercospora",
            cropLabelBn = "অন্যান্য ফসল",
            cropLabelEn = "Other Crops",
            symptomsBn = "ভুট্টা, মসুর বা পানের পাতায় লম্বাটে ধূসর-সবুজ বা বাদামি দাগ পড়ে এবং নিচের পাতা শুকিয়ে যায়।",
            symptomsEn = "Elongated grayish-green or brown lesions on maize, lentil, or betel leaves spreading from lower foliage.",
            controlBn = "জমিতে অতিরিক্ত পানি জমতে দেবেন না, আক্রান্ত পাতা সরিয়ে ফেলুন এবং সুষম পটাশ সার ব্যবহার করুন।",
            controlEn = "Ensure good field drainage, remove heavily blighted lower leaves, and apply balanced fertilizer."
        )
    )
}

enum class PlaceType(val wireName: String) {
    PESTICIDE("PESTICIDE"),
    SEED("SEED"),
    KRISHI_OFFICE("KRISHI_OFFICE"),
    MARKET("MARKET");

    fun label(strings: UiStrings): String = when (this) {
        PESTICIDE -> strings.nearbyFilterPesticide
        SEED -> strings.nearbyFilterSeed
        KRISHI_OFFICE -> strings.nearbyFilterKrishiOffice
        MARKET -> strings.nearbyFilterMarket
    }

    companion object {
        fun fromWire(raw: String?): PlaceType =
            entries.firstOrNull { it.wireName == raw } ?: PESTICIDE
    }
}

data class NearbyPlace(
    val id: String,
    val name: String,
    val type: PlaceType,
    val latitude: Double,
    val longitude: Double,
    val distanceMeters: Int,
    val address: String? = null,
    val phone: String? = null,
    val isFallbackReference: Boolean = false,
    val sourceLabel: String? = null
)

