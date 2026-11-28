package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.ScanRecord
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.google.firebase.Timestamp
import java.util.Date

@Entity(
    tableName = "scans_cache",
    indices = [Index(value = ["userId", "createdAtEpochMs"])]
)
data class ScanCacheEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val cropType: String,
    val cropDisplayName: String,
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
    val nearbyAgroPlacesJson: String = "[]",
    val diseaseName: String,
    val scientificName: String,
    val healthStatus: String,
    val confidencePercent: Long,
    val summary: String,
    val symptomsJson: String = "[]",
    val immediateActionsJson: String = "[]",
    val preventionTipsJson: String = "[]",
    val languageCode: String,
    val treatmentStartedAtEpochMs: Long? = null,
    val parentScanId: String? = null,
    val lastFollowUpScanId: String? = null,
    val recoveryProbability: Long? = null,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val isPendingEnrichment: Boolean = false,
    val localImagePath: String? = null
) {
    fun toDomain(): ScanRecord = ScanRecord(
        id = id,
        userId = userId,
        cropType = cropType,
        cropDisplayName = cropDisplayName,
        cropVariety = cropVariety,
        plantOverview = plantOverview,
        farmerNotes = farmerNotes,
        farmId = farmId,
        farmName = farmName,
        imageBase64 = imageBase64,
        locationLabel = locationLabel,
        latitude = latitude,
        longitude = longitude,
        nearbySummary = nearbySummary,
        nearbyAgroPlaces = DiseaseKnowledgeCatalog.decodeStringArray(nearbyAgroPlacesJson),
        diseaseName = diseaseName,
        scientificName = scientificName,
        healthStatus = healthStatus,
        confidencePercent = confidencePercent,
        summary = summary,
        symptoms = DiseaseKnowledgeCatalog.decodeStringArray(symptomsJson),
        immediateActions = DiseaseKnowledgeCatalog.decodeStringArray(immediateActionsJson),
        preventionTips = DiseaseKnowledgeCatalog.decodeStringArray(preventionTipsJson),
        languageCode = languageCode,
        treatmentStartedAt = treatmentStartedAtEpochMs?.let { Timestamp(Date(it)) },
        parentScanId = parentScanId,
        lastFollowUpScanId = lastFollowUpScanId,
        recoveryProbability = recoveryProbability,
        createdAt = Timestamp(Date(createdAtEpochMs)),
        updatedAt = Timestamp(Date(updatedAtEpochMs))
    )
}

fun ScanRecord.toCacheEntity(
    isPendingEnrichment: Boolean = false,
    localImagePath: String? = null,
    fallbackCreatedAtMs: Long = System.currentTimeMillis()
): ScanCacheEntity {
    val createdMs = createdAt?.toDate()?.time ?: fallbackCreatedAtMs
    val updatedMs = updatedAt?.toDate()?.time ?: createdMs
    return ScanCacheEntity(
        id = id,
        userId = userId,
        cropType = cropType,
        cropDisplayName = cropDisplayName,
        cropVariety = cropVariety,
        plantOverview = plantOverview,
        farmerNotes = farmerNotes,
        farmId = farmId,
        farmName = farmName,
        imageBase64 = imageBase64,
        locationLabel = locationLabel,
        latitude = latitude,
        longitude = longitude,
        nearbySummary = nearbySummary,
        nearbyAgroPlacesJson = DiseaseKnowledgeCatalog.encodeStringArray(nearbyAgroPlaces),
        diseaseName = diseaseName,
        scientificName = scientificName,
        healthStatus = healthStatus,
        confidencePercent = confidencePercent,
        summary = summary,
        symptomsJson = DiseaseKnowledgeCatalog.encodeStringArray(symptoms),
        immediateActionsJson = DiseaseKnowledgeCatalog.encodeStringArray(immediateActions),
        preventionTipsJson = DiseaseKnowledgeCatalog.encodeStringArray(preventionTips),
        languageCode = languageCode,
        treatmentStartedAtEpochMs = treatmentStartedAt?.toDate()?.time,
        parentScanId = parentScanId,
        lastFollowUpScanId = lastFollowUpScanId,
        recoveryProbability = recoveryProbability,
        createdAtEpochMs = createdMs,
        updatedAtEpochMs = updatedMs,
        isPendingEnrichment = isPendingEnrichment,
        localImagePath = localImagePath
    )
}
