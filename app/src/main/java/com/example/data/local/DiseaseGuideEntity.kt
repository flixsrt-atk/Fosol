package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CropType
import com.example.data.model.DiseaseGuideEntry
import com.example.data.model.HealthStatus
import com.example.data.model.VisualSymptomProfile
import com.example.data.offline.DiseaseKnowledgeCatalog

@Entity(tableName = "disease_guides")
data class DiseaseGuideEntity(
    @PrimaryKey val id: String,
    val cropType: String,
    val severity: String,
    val visualProfile: String,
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
    val immediateActionsBnJson: String = "[]",
    val immediateActionsEnJson: String = "[]",
    val keywordsJson: String = "[]",
    val wiltingBias: Float = 0.1f,
    val curlBias: Float = 0.1f
) {
    fun toDomain(): DiseaseGuideEntry = DiseaseGuideEntry(
        id = id,
        cropType = CropType.fromWire(cropType),
        severity = HealthStatus.fromWire(severity),
        visualProfile = VisualSymptomProfile.entries.firstOrNull { it.name == visualProfile }
            ?: VisualSymptomProfile.DARK_SPOTS,
        titleBn = titleBn,
        titleEn = titleEn,
        scientificName = scientificName,
        cropLabelBn = cropLabelBn,
        cropLabelEn = cropLabelEn,
        symptomsBn = symptomsBn,
        symptomsEn = symptomsEn,
        controlBn = controlBn,
        controlEn = controlEn,
        possibleCauseBn = possibleCauseBn,
        possibleCauseEn = possibleCauseEn,
        preventionBn = preventionBn,
        preventionEn = preventionEn,
        subCropKey = subCropKey,
        subCropLabelBn = subCropLabelBn,
        subCropLabelEn = subCropLabelEn,
        immediateActionsBn = DiseaseKnowledgeCatalog.decodeStringArray(immediateActionsBnJson),
        immediateActionsEn = DiseaseKnowledgeCatalog.decodeStringArray(immediateActionsEnJson),
        keywords = DiseaseKnowledgeCatalog.decodeStringArray(keywordsJson),
        wiltingBias = wiltingBias,
        curlBias = curlBias
    )
}

fun DiseaseGuideEntry.toEntity(): DiseaseGuideEntity = DiseaseGuideEntity(
    id = id,
    cropType = cropType.wireName,
    severity = severity.wireName,
    visualProfile = visualProfile.name,
    titleBn = titleBn,
    titleEn = titleEn,
    scientificName = scientificName,
    cropLabelBn = cropLabelBn,
    cropLabelEn = cropLabelEn,
    symptomsBn = symptomsBn,
    symptomsEn = symptomsEn,
    controlBn = controlBn,
    controlEn = controlEn,
    possibleCauseBn = possibleCauseBn,
    possibleCauseEn = possibleCauseEn,
    preventionBn = preventionBn,
    preventionEn = preventionEn,
    subCropKey = subCropKey,
    subCropLabelBn = subCropLabelBn,
    subCropLabelEn = subCropLabelEn,
    immediateActionsBnJson = DiseaseKnowledgeCatalog.encodeStringArray(immediateActionsBn),
    immediateActionsEnJson = DiseaseKnowledgeCatalog.encodeStringArray(immediateActionsEn),
    keywordsJson = DiseaseKnowledgeCatalog.encodeStringArray(keywords),
    wiltingBias = wiltingBias,
    curlBias = curlBias
)
