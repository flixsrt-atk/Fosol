package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.CareReminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule

@Entity(tableName = "care_reminders")
data class CareReminderEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val scanId: String,
    val cropDisplayName: String,
    val diseaseName: String,
    val imageThumbBase64: String? = null,
    val triggerAtEpochMs: Long,
    val repeatRule: String = RepeatRule.ONCE.wireName,
    val customIntervalDays: Int? = null,
    val note: String? = null,
    val status: String = ReminderStatus.PENDING.wireName,
    val completedAtEpochMs: Long? = null,
    val updatedAtEpochMs: Long,
    val pendingCloudSync: Boolean = true,
    val existsOnCloud: Boolean = false,
    val isDeleted: Boolean = false,
    val planId: String? = null,
    val followUpCheckpoint: Boolean = false
) {
    fun toDomain(): CareReminder = CareReminder(
        id = id,
        userId = userId,
        scanId = scanId,
        cropDisplayName = cropDisplayName,
        diseaseName = diseaseName,
        imageThumbBase64 = imageThumbBase64,
        triggerAtEpochMs = triggerAtEpochMs,
        repeatRule = repeatRule,
        customIntervalDays = customIntervalDays?.toLong(),
        note = note,
        status = status,
        completedAtEpochMs = completedAtEpochMs,
        updatedAtEpochMs = updatedAtEpochMs,
        planId = planId,
        followUpCheckpoint = followUpCheckpoint
    )
}

fun CareReminder.toEntity(
    pendingCloudSync: Boolean,
    existsOnCloud: Boolean,
    isDeleted: Boolean = false
): CareReminderEntity = CareReminderEntity(
    id = id,
    userId = userId,
    scanId = scanId,
    cropDisplayName = cropDisplayName,
    diseaseName = diseaseName,
    imageThumbBase64 = imageThumbBase64,
    triggerAtEpochMs = triggerAtEpochMs,
    repeatRule = repeatRule,
    customIntervalDays = customIntervalDays?.toInt(),
    note = note,
    status = status,
    completedAtEpochMs = completedAtEpochMs,
    updatedAtEpochMs = updatedAtEpochMs,
    pendingCloudSync = pendingCloudSync,
    existsOnCloud = existsOnCloud,
    isDeleted = isDeleted,
    planId = planId,
    followUpCheckpoint = followUpCheckpoint
)
