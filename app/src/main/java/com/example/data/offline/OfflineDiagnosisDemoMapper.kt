package com.example.data.offline

import com.example.data.model.CandidateDisease
import com.example.data.model.CropType
import com.example.data.model.FarmRecord
import com.example.data.model.HealthStatus
import com.example.data.model.ImageIssue
import com.example.data.model.ScanRecord
import com.example.data.model.TranslatedScanContent
import com.example.data.model.TrustLevel
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor
import com.google.firebase.Timestamp

data class DemoDiagnosisBundle(
    val scan: ScanRecord,
    val agronomistNote: String,
    val alternateLanguage: AppLanguage,
    val alternateTranslation: TranslatedScanContent
)

/**
 * Converts a real on-device [OfflinePreliminaryReport] into a full [ScanRecord] and
 * pre-computed bilingual [TranslatedScanContent] so crop disease analysis renders
 * through the exact same diagnosis UI without any network call.
 */
object OfflineDiagnosisDemoMapper {

    fun buildDemoScan(
        report: OfflinePreliminaryReport,
        requestedCrop: CropType,
        cropVariety: String?,
        farmerNotes: String?,
        selectedFarm: FarmRecord?,
        language: AppLanguage,
        userId: String,
        photoHash: String?,
        thumbBase64: String?,
        parentScanId: String?,
        scanId: String = "offline_demo_${System.currentTimeMillis()}"
    ): DemoDiagnosisBundle {
        val primary = report.primaryDiagnosis
        val resolvedCrop = primary?.detectedCrop?.takeIf { it != CropType.AUTO }
            ?: report.detectedCategorySuggestion?.takeIf { it != CropType.AUTO }
            ?: requestedCrop.takeIf { it != CropType.AUTO }
            ?: CropType.RICE

        val healthStatus = primary?.healthStatus ?: if (report.looksHealthy) HealthStatus.HEALTHY else HealthStatus.MILD
        val confidence = (primary?.confidencePercent ?: report.confidencePercent).coerceIn(1, 99)
        val trustLevel = if (confidence >= 72) TrustLevel.HIGH else TrustLevel.MEDIUM
        val recoveryPct = computeRecoveryProbability(healthStatus, report.greenHealthyPct)

        val bnStrings = stringsFor(AppLanguage.BANGLA)
        val enStrings = stringsFor(AppLanguage.ENGLISH)
        val cropNameBn = resolvedCrop.label(bnStrings)
        val cropNameEn = resolvedCrop.label(enStrings)

        val diseaseNameBn = primary?.diseaseNameBn?.takeIf { it.isNotBlank() }
            ?: if (healthStatus == HealthStatus.HEALTHY) "সুস্থ ও স্বাভাবিক $cropNameBn" else "$cropNameBn পাতার প্রাথমিক দাগ"
        val diseaseNameEn = primary?.diseaseNameEn?.takeIf { it.isNotBlank() }
            ?: if (healthStatus == HealthStatus.HEALTHY) "Healthy $cropNameEn Plant" else "Early $cropNameEn Leaf Stress"
        val scientificName = primary?.scientificName.orEmpty()

        val summaryBn = primary?.possibleCauseBn?.takeIf { it.isNotBlank() }
            ?: "পাতার সবুজ রঙ ও দাগের অনুপাত বিশ্লেষণ করে এই প্রাথমিক ফলাফল তৈরি করা হয়েছে।"
        val summaryEn = primary?.possibleCauseEn?.takeIf { it.isNotBlank() }
            ?: "Preliminary assessment derived from visible leaf color and spotting patterns."

        val overviewBn = buildOverview(AppLanguage.BANGLA, cropNameBn, report)
        val overviewEn = buildOverview(AppLanguage.ENGLISH, cropNameEn, report)

        val symptomsBn = splitIntoBullets(primary?.symptomsBn.orEmpty())
            .ifEmpty { listOf("পাতার রঙ ও দাগের বিস্তার নিয়মিত পর্যবেক্ষণ করুন।") }
        val symptomsEn = splitIntoBullets(primary?.symptomsEn.orEmpty())
            .ifEmpty { listOf("Observe leaf color changes and lesion spread regularly.") }

        val actionsBn = primary?.immediateActionsBn?.filter { it.isNotBlank() }.orEmpty()
            .ifEmpty { listOf("আক্রান্ত পাতা পরিষ্কার রাখুন এবং পরিমিত সেচ দিন।") }
        val actionsEn = primary?.immediateActionsEn?.filter { it.isNotBlank() }.orEmpty()
            .ifEmpty { listOf("Remove heavily affected leaves and maintain balanced irrigation.") }

        val preventionBn = splitIntoBullets(primary?.preventionTipsBn.orEmpty())
            .ifEmpty { listOf("নিয়মিত ক্ষেত পর্যবেক্ষণ করুন এবং পাতায় অতিরিক্ত আর্দ্রতা জমতে দেবেন না।") }
        val preventionEn = splitIntoBullets(primary?.preventionTipsEn.orEmpty())
            .ifEmpty { listOf("Inspect crops regularly and avoid prolonged leaf wetness.") }

        val candidatesBn = buildCandidates(primary?.alternativeDiseasesBn.orEmpty(), confidence)
        val candidatesEn = buildCandidates(primary?.alternativeDiseasesEn.orEmpty(), confidence)

        val noteBn = if (healthStatus == HealthStatus.HEALTHY) {
            "গাছটি ভালো অবস্থায় আছে। স্বাভাবিক সেচ ও সুষম সার বজায় রাখুন এবং সপ্তাহে একবার পাতা পরীক্ষা করুন।"
        } else {
            "আগামী ৩-৫ দিন আক্রান্ত পাতা পর্যবেক্ষণ করুন এবং উপরের পরিচর্যা ধাপগুলো ধারাবাহিকভাবে অনুসরণ করুন।"
        }
        val noteEn = if (healthStatus == HealthStatus.HEALTHY) {
            "Foliage looks healthy. Continue balanced watering and nutrition, and inspect leaves weekly."
        } else {
            "Monitor affected leaves over the next 3-5 days and follow the care steps consistently."
        }

        val isBn = language == AppLanguage.BANGLA
        val now = Timestamp.now()
        val scan = ScanRecord(
            id = scanId,
            userId = userId,
            cropType = resolvedCrop.wireName,
            cropDisplayName = if (isBn) cropNameBn else cropNameEn,
            cropVariety = cropVariety,
            plantOverview = if (isBn) overviewBn else overviewEn,
            farmerNotes = farmerNotes,
            farmId = selectedFarm?.id?.takeIf { it.isNotBlank() },
            farmName = selectedFarm?.name?.takeIf { it.isNotBlank() },
            imageBase64 = null,
            locationLabel = selectedFarm?.location?.trim()?.takeIf { it.isNotBlank() },
            latitude = null,
            longitude = null,
            nearbySummary = null,
            nearbyAgroPlaces = emptyList(),
            diseaseName = if (isBn) diseaseNameBn else diseaseNameEn,
            scientificName = scientificName,
            healthStatus = healthStatus.wireName,
            confidencePercent = confidence.toLong(),
            recoveryProbability = recoveryPct,
            parentScanId = parentScanId,
            summary = if (isBn) summaryBn else summaryEn,
            symptoms = if (isBn) symptomsBn else symptomsEn,
            immediateActions = if (isBn) actionsBn else actionsEn,
            preventionTips = if (isBn) preventionBn else preventionEn,
            languageCode = language.code,
            imageIssue = ImageIssue.NONE.wireName,
            trustLevel = trustLevel.wireName,
            candidateDiseases = (if (isBn) candidatesBn else candidatesEn).map { it.toWireString() },
            recommendedProducts = emptyList(),
            thumbBase64 = thumbBase64,
            photoHash = photoHash,
            qualityStatus = report.qualityResult?.status?.name,
            createdAt = now,
            updatedAt = now
        )

        val altLang = if (isBn) AppLanguage.ENGLISH else AppLanguage.BANGLA
        val altTranslation = TranslatedScanContent(
            cropDisplayName = if (isBn) cropNameEn else cropNameBn,
            cropVariety = cropVariety,
            plantOverview = if (isBn) overviewEn else overviewBn,
            diseaseName = if (isBn) diseaseNameEn else diseaseNameBn,
            summary = if (isBn) summaryEn else summaryBn,
            symptoms = if (isBn) symptomsEn else symptomsBn,
            immediateActions = if (isBn) actionsEn else actionsBn,
            preventionTips = if (isBn) preventionEn else preventionBn,
            agronomistNote = if (isBn) noteEn else noteBn,
            candidateDiseases = if (isBn) candidatesEn else candidatesBn
        )

        return DemoDiagnosisBundle(
            scan = scan,
            agronomistNote = if (isBn) noteBn else noteEn,
            alternateLanguage = altLang,
            alternateTranslation = altTranslation
        )
    }

    private fun computeRecoveryProbability(status: HealthStatus, greenPct: Int): Long = when (status) {
        HealthStatus.HEALTHY -> 94L
        HealthStatus.MILD -> (72 + (greenPct / 10)).coerceIn(66, 86).toLong()
        HealthStatus.SEVERE -> (42 + (greenPct / 12)).coerceIn(36, 58).toLong()
    }

    private fun buildOverview(
        language: AppLanguage,
        cropName: String,
        report: OfflinePreliminaryReport
    ): String = if (language == AppLanguage.BANGLA) {
        "ফসল: $cropName। পাতার বিশ্লেষণে ${report.greenHealthyPct}% সবুজ সুস্থ অংশ, ${report.yellowChlorosisPct}% হলদেটে ভাব, ${report.darkLesionPct}% গাঢ় দাগ এবং ${report.whiteMoldPct}% সাদা আস্তরণের লক্ষণ পাওয়া গেছে।"
    } else {
        "Crop: $cropName. Leaf analysis shows ${report.greenHealthyPct}% healthy green tissue, ${report.yellowChlorosisPct}% yellowing, ${report.darkLesionPct}% dark spotting, and ${report.whiteMoldPct}% white coating signals."
    }

    private fun splitIntoBullets(raw: String): List<String> {
        val clean = raw.trim()
        if (clean.isEmpty()) return emptyList()
        val parts = clean.split(Regex("[।;\\n]+|(?<=\\.)\\s+"))
            .map { it.trim().trimEnd('.', '।') }
            .filter { it.length >= 4 }
        return if (parts.isNotEmpty()) parts.take(4) else listOf(clean)
    }

    private fun buildCandidates(names: List<String>, baseConfidence: Int): List<CandidateDisease> =
        names.mapNotNull { raw ->
            val clean = raw.trim()
            if (clean.isEmpty()) null else clean
        }.take(2).mapIndexed { index, name ->
            CandidateDisease(
                name = name,
                confidencePercent = (baseConfidence - (index + 1) * 7).coerceIn(22, 85)
            )
        }
}
