package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.model.FarmRecord
import com.google.firebase.Timestamp
import java.util.Date

@Entity(
    tableName = "farms_cache",
    indices = [Index(value = ["userId", "createdAtEpochMs"])]
)
data class FarmCacheEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val name: String,
    val location: String,
    val primaryCrop: String,
    val plotCount: Long,
    val notes: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val plantingDateEpochMs: Long? = null,
    val growthStage: String = "UNKNOWN",
    val areaValue: Double? = null,
    val areaUnit: String? = null,
    val expectedHarvestDateEpochMs: Long? = null,
    val weatherAlertsMuted: Boolean = false
) {
    fun toDomain(): FarmRecord = FarmRecord(
        id = id,
        userId = userId,
        name = name,
        location = location,
        primaryCrop = primaryCrop,
        plotCount = plotCount,
        notes = notes,
        plantingDateEpochMs = plantingDateEpochMs,
        growthStage = growthStage,
        areaValue = areaValue,
        areaUnit = areaUnit,
        expectedHarvestDateEpochMs = expectedHarvestDateEpochMs,
        weatherAlertsMuted = weatherAlertsMuted,
        createdAt = Timestamp(Date(createdAtEpochMs)),
        updatedAt = Timestamp(Date(updatedAtEpochMs))
    )
}

fun FarmRecord.toCacheEntity(fallbackCreatedAtMs: Long = System.currentTimeMillis()): FarmCacheEntity {
    val createdMs = createdAt?.toDate()?.time ?: fallbackCreatedAtMs
    val updatedMs = updatedAt?.toDate()?.time ?: createdMs
    return FarmCacheEntity(
        id = id,
        userId = userId,
        name = name,
        location = location,
        primaryCrop = primaryCrop,
        plotCount = plotCount,
        notes = notes,
        createdAtEpochMs = createdMs,
        updatedAtEpochMs = updatedMs,
        plantingDateEpochMs = plantingDateEpochMs,
        growthStage = growthStage,
        areaValue = areaValue,
        areaUnit = areaUnit,
        expectedHarvestDateEpochMs = expectedHarvestDateEpochMs,
        weatherAlertsMuted = weatherAlertsMuted
    )
}
