package com.example.data.model

import androidx.annotation.Keep
import com.example.i18n.AppLanguage
import com.example.i18n.UiStrings
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

enum class CropType(val wireName: String) {
    RICE("RICE"),
    WHEAT("WHEAT"),
    POTATO("POTATO"),
    VEGETABLES("VEGETABLES"),
    BANANA("BANANA"),
    OTHER("OTHER");

    fun label(strings: UiStrings): String = when (this) {
        RICE -> strings.cropRice
        WHEAT -> strings.cropWheat
        POTATO -> strings.cropPotato
        VEGETABLES -> strings.cropVegetables
        BANANA -> strings.cropBanana
        OTHER -> strings.cropOther
    }

    fun photoTip(strings: UiStrings): String = when (this) {
        RICE -> strings.cropTipRice
        WHEAT -> strings.cropTipWheat
        POTATO -> strings.cropTipPotato
        VEGETABLES -> strings.cropTipVegetables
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
    val primaryCrop: String = CropType.RICE.wireName,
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
    val cropType: String = CropType.RICE.wireName,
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
            id = "rice_blast",
            cropType = CropType.RICE,
            severity = HealthStatus.SEVERE,
            titleBn = "ধানের ব্লাস্ট ও গিঁট পচা রোগ",
            titleEn = "Rice Blast & Neck Blast",
            scientificName = "Pyricularia oryzae",
            cropLabelBn = "ধান",
            cropLabelEn = "Rice",
            symptomsBn = "পাতায় চোখের আকৃতির ছাই রঙের দাগ দেখা যায় যার চারপাশ বাদামি; শীষের গোড়া কালো হয়ে চিটা হতে পারে।",
            symptomsEn = "Diamond/eye-shaped gray-centered lesions with brown margins on leaves; blackened panicle necks cause empty grains.",
            controlBn = "ইউরিয়া সার কমিয়ে সুষম পটাশ দিন, জমিতে ২-৩ ইঞ্চি পানি ধরে রাখুন এবং প্রাথমিক অবস্থায় অনুমোদিত ছত্রাকনাশক স্প্রে করুন।",
            controlEn = "Reduce excess urea, apply balanced potash, maintain standing water, and spray approved fungicides at early onset."
        ),
        DiseaseGuideEntry(
            id = "rice_blb",
            cropType = CropType.RICE,
            severity = HealthStatus.MILD,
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
            id = "wheat_blast",
            cropType = CropType.WHEAT,
            severity = HealthStatus.SEVERE,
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
            id = "potato_late_blight",
            cropType = CropType.POTATO,
            severity = HealthStatus.SEVERE,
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
            id = "vegetable_early_blight",
            cropType = CropType.VEGETABLES,
            severity = HealthStatus.MILD,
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
            id = "banana_sigatoka",
            cropType = CropType.BANANA,
            severity = HealthStatus.MILD,
            titleBn = "কলার কালো সিগাটোকা দাগ রোগ",
            titleEn = "Banana Black Sigatoka",
            scientificName = "Pseudocercospora fijiensis",
            cropLabelBn = "কলা ও ফল",
            cropLabelEn = "Banana & Fruit",
            symptomsBn = "পাতার শিরার সমান্তরালে ছোট লালচে-বাদামি রেখা শুরু হয়ে বড় কালচে দাগে রূপ নেয় ও পাতা শুকিয়ে যায়।",
            symptomsEn = "Tiny reddish-brown streaks parallel to leaf veins turn into dark necrotic patches that dry out leaves.",
            controlBn = "শুকনো বা আক্রান্ত পাতার অংশ কেটে সরিয়ে ফেলুন, বাগানে পানি নিষ্কাশন ঠিক রাখুন এবং পর্যাপ্ত দূরত্ব বজায় রাখুন।",
            controlEn = "De-leaf heavily infected tissue, ensure good field drainage, and maintain proper plant spacing."
        )
    )
}
