package com.example.data.model

import androidx.annotation.Keep
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CropType(val wireName: String) {
    COFFEE("COFFEE"),
    CACAO("CACAO"),
    BANANA("BANANA"),
    OTHER("OTHER");

    fun label(strings: UiStrings): String = when (this) {
        COFFEE -> strings.cropCoffee
        CACAO -> strings.cropCacao
        BANANA -> strings.cropBanana
        OTHER -> strings.cropOther
    }

    fun photoTip(strings: UiStrings): String = when (this) {
        COFFEE -> strings.cropTipCoffee
        CACAO -> strings.cropTipCacao
        BANANA -> strings.cropTipBanana
        OTHER -> strings.cropTipOther
    }

    companion object {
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

@Keep
@IgnoreExtraProperties
data class FarmRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val location: String = "",
    val primaryCrop: String = CropType.COFFEE.wireName,
    val plotCount: Long = 1L,
    val notes: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun cropEnum(): CropType = CropType.fromWire(primaryCrop)

    fun toCreateMap(uid: String): Map<String, Any> = mapOf(
        "userId" to uid,
        "name" to name.trim().take(80),
        "location" to location.trim().take(100),
        "primaryCrop" to CropType.fromWire(primaryCrop).wireName,
        "plotCount" to plotCount.coerceIn(1L, 100L),
        "notes" to notes.trim().take(300),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    fun toUpdateMap(): Map<String, Any> = mapOf(
        "name" to name.trim().take(80),
        "location" to location.trim().take(100),
        "primaryCrop" to CropType.fromWire(primaryCrop).wireName,
        "plotCount" to plotCount.coerceIn(1L, 100L),
        "notes" to notes.trim().take(300),
        "updatedAt" to FieldValue.serverTimestamp()
    )
}

@Keep
@IgnoreExtraProperties
data class ScanRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val cropType: String = CropType.COFFEE.wireName,
    val cropDisplayName: String = "",
    val farmId: String? = null,
    val farmName: String? = null,
    val diseaseName: String = "",
    val scientificName: String = "",
    val healthStatus: String = HealthStatus.MILD.wireName,
    val confidencePercent: Long = 0L,
    val summary: String = "",
    val symptoms: List<String> = emptyList(),
    val immediateActions: List<String> = emptyList(),
    val preventionTips: List<String> = emptyList(),
    val languageCode: String = AppLanguage.BANGLA.code,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun cropEnum(): CropType = CropType.fromWire(cropType)
    fun statusEnum(): HealthStatus = HealthStatus.fromWire(healthStatus)

    fun toCreateMap(uid: String): Map<String, Any> {
        val raw = mutableMapOf<String, Any?>(
            "userId" to uid,
            "cropType" to CropType.fromWire(cropType).wireName,
            "cropDisplayName" to cropDisplayName.trim().ifBlank { "Crop" }.take(80),
            "farmId" to farmId?.takeIf { it.isNotBlank() }?.take(128),
            "farmName" to farmName?.takeIf { it.isNotBlank() }?.take(80),
            "diseaseName" to diseaseName.trim().ifBlank { "Assessment" }.take(120),
            "scientificName" to scientificName.trim().take(120),
            "healthStatus" to HealthStatus.fromWire(healthStatus).wireName,
            "confidencePercent" to confidencePercent.coerceIn(0L, 100L),
            "summary" to summary.trim().ifBlank { "-" }.take(1000),
            "symptoms" to symptoms.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
            "immediateActions" to immediateActions.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
            "preventionTips" to preventionTips.map { it.trim() }.filter { it.isNotEmpty() }.take(10),
            "languageCode" to if (languageCode == "en") "en" else "bn",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        @Suppress("UNCHECKED_CAST")
        return raw.filterValues { it != null } as Map<String, Any>
    }
}

data class CropDiagnosisResult(
    val diseaseName: String,
    val scientificName: String,
    val healthStatus: HealthStatus,
    val confidencePercent: Int,
    val summary: String,
    val symptoms: List<String>,
    val immediateActions: List<String>,
    val preventionTips: List<String>,
    val agronomistNote: String
)

data class DiseaseGuideEntry(
    val id: String,
    val cropType: CropType,
    val severity: HealthStatus,
    val titleBn: String,
    val titleEn: String,
    val scientificName: String,
    val cropLabelBn: String,
    val cropLabelEn: String,
    val symptomsBn: String,
    val symptomsEn: String,
    val controlBn: String,
    val controlEn: String
)

object AgronomyGuideCatalog {
    val entries: List<DiseaseGuideEntry> = listOf(
        DiseaseGuideEntry(
            id = "coffee_rust",
            cropType = CropType.COFFEE,
            severity = HealthStatus.SEVERE,
            titleBn = "কফির পাতার মরিচা রোগ",
            titleEn = "Coffee Leaf Rust",
            scientificName = "Hemileia vastatrix",
            cropLabelBn = "কফি",
            cropLabelEn = "Coffee",
            symptomsBn = "পাতার নিচের দিকে হলুদ-কমলা রঙের গুঁড়ো গুঁড়ো দাগ দেখা যায় এবং পাতা দ্রুত ঝরে পড়ে।",
            symptomsEn = "Powdery yellow-orange spots appear on the underside of coffee leaves, causing premature leaf drop.",
            controlBn = "আক্রান্ত পাতা ছাঁটাই করে পুড়িয়ে ফেলুন, গাছের ভেতর আলো-বাতাস চলাচল বাড়ান এবং প্রয়োজনে অনুমোদিত কপার-ভিত্তিক ছত্রাকনাশক ব্যবহার করুন।",
            controlEn = "Prune for airflow, remove severely infected leaves, and apply approved copper-based fungicides at early onset."
        ),
        DiseaseGuideEntry(
            id = "cacao_frosty_pod",
            cropType = CropType.CACAO,
            severity = HealthStatus.SEVERE,
            titleBn = "কোকোর ফ্রস্টি পড পচা রোগ",
            titleEn = "Cacao Frosty Pod Rot",
            scientificName = "Moniliophthora roreri",
            cropLabelBn = "কোকো",
            cropLabelEn = "Cacao",
            symptomsBn = "ফলের গায়ে বাদামি ফোলা দাগ হয় এবং পরে সাদা বা ক্রিম রঙের ছত্রাকের আস্তরণ পড়ে।",
            symptomsEn = "Dark brown lesions and swelling on pods followed by a dense white or cream powdery fungal coating.",
            controlBn = "সপ্তাহে অন্তত একবার আক্রান্ত ফল সাবধানে কেটে মাটিতে পুঁতে দিন যাতে সাদা রেণু বাতাসে না ছড়ায়।",
            controlEn = "Harvest and bury infected pods weekly before white spores mature, and maintain regular canopy pruning."
        ),
        DiseaseGuideEntry(
            id = "banana_sigatoka",
            cropType = CropType.BANANA,
            severity = HealthStatus.MILD,
            titleBn = "কলার কালো সিগাটোকা দাগ রোগ",
            titleEn = "Banana Black Sigatoka",
            scientificName = "Pseudocercospora fijiensis",
            cropLabelBn = "কলা",
            cropLabelEn = "Banana",
            symptomsBn = "পাতার শিরার সমান্তরালে ছোট লালচে-বাদামি রেখা শুরু হয়ে বড় কালচে দাগে রূপ নেয় ও পাতা শুকিয়ে যায়।",
            symptomsEn = "Tiny reddish-brown streaks parallel to leaf veins turn into dark necrotic patches that dry out leaves.",
            controlBn = "শুকনো বা আক্রান্ত পাতার অংশ কেটে সরিয়ে ফেলুন, বাগানে পানি জমতে দেবেন না এবং পর্যাপ্ত দূরত্ব বজায় রাখুন।",
            controlEn = "De-leaf heavily infected tissue, ensure good field drainage, and maintain proper plant spacing."
        ),
        DiseaseGuideEntry(
            id = "rice_blast",
            cropType = CropType.OTHER,
            severity = HealthStatus.MILD,
            titleBn = "ধানের ব্লাস্ট ও পাতা পোড়া রোগ",
            titleEn = "Rice Blast & Leaf Blight",
            scientificName = "Magnaporthe oryzae",
            cropLabelBn = "ধান ও অন্যান্য",
            cropLabelEn = "Rice & Other",
            symptomsBn = "পাতায় চোখের আকৃতির ছাই রঙের দাগ দেখা যায় যার চারপাশ বাদামি, অতিরিক্ত ইউরিয়া সারে এটি দ্রুত বাড়ে।",
            symptomsEn = "Diamond or eye-shaped gray-centered lesions with brown borders on leaves, worsened by excess nitrogen.",
            controlBn = "সুষম ইউরিয়া ও পটাশ সার ব্যবহার করুন, জমিতে পরিমিত পানি রাখুন এবং রোগ প্রতিরোধী জাত চাষ করুন।",
            controlEn = "Balance nitrogen and potassium fertilizer, maintain proper water level, and use resistant varieties."
        )
    )
}
