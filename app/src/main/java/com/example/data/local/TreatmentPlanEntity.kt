package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import com.example.data.offline.DiseaseKnowledgeCatalog
import com.google.firebase.Timestamp
import java.util.Date

@Entity(
    tableName = "treatment_plans",
    indices = [Index(value = ["userId", "scanId"]), Index(value = ["userId", "farmId"])]
)
data class TreatmentPlanEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val scanId: String,
    val farmId: String? = null,
    val cropDisplayName: String,
    val diseaseName: String,
    val status: String = TreatmentPlanStatus.ACTIVE.wireName,
    val stepsJson: String = "[]",
    val followUpDaysCsv: String = "3,7",
    val consecutiveWorseCount: Long = 0L,
    val latestRecoveryPercent: Long? = null,
    val startedAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val pendingCloudSync: Boolean = true,
    val existsOnCloud: Boolean = false,
    val isDeleted: Boolean = false
) {
    fun toDomain(): TreatmentPlan = TreatmentPlan(
        id = id,
        userId = userId,
        scanId = scanId,
        farmId = farmId,
        cropDisplayName = cropDisplayName,
        diseaseName = diseaseName,
        status = status,
        steps = DiseaseKnowledgeCatalog.decodeStringArray(stepsJson),
        followUpDays = followUpDaysCsv.split(",")
            .mapNotNull { it.trim().toLongOrNull() }
            .filter { it in 1L..30L }
            .ifEmpty { listOf(3L, 7L) },
        consecutiveWorseCount = consecutiveWorseCount,
        latestRecoveryPercent = latestRecoveryPercent,
        startedAtEpochMs = startedAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
        createdAt = Timestamp(Date(startedAtEpochMs)),
        updatedAt = Timestamp(Date(updatedAtEpochMs))
    )
}

fun TreatmentPlan.toEntity(
    pendingCloudSync: Boolean,
    existsOnCloud: Boolean,
    isDeleted: Boolean = false
): TreatmentPlanEntity = TreatmentPlanEntity(
    id = id,
    userId = userId,
    scanId = scanId,
    farmId = farmId,
    cropDisplayName = cropDisplayName,
    diseaseName = diseaseName,
    status = status,
    stepsJson = DiseaseKnowledgeCatalog.encodeStringArray(steps),
    followUpDaysCsv = followUpDays.joinToString(",").ifBlank { "3,7" },
    consecutiveWorseCount = consecutiveWorseCount,
    latestRecoveryPercent = latestRecoveryPercent,
    startedAtEpochMs = startedAtEpochMs.takeIf { it > 0L }
        ?: createdAt?.toDate()?.time
        ?: System.currentTimeMillis(),
    updatedAtEpochMs = updatedAtEpochMs.takeIf { it > 0L }
        ?: updatedAt?.toDate()?.time
        ?: System.currentTimeMillis(),
    pendingCloudSync = pendingCloudSync,
    existsOnCloud = existsOnCloud,
    isDeleted = isDeleted
)
