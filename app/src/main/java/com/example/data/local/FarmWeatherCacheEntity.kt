package com.example.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.data.weather.WeatherReport
import com.example.data.weather.WeatherRepository

@Entity(
    tableName = "farm_weather_cache",
    indices = [Index(value = ["userId", "farmId"])]
)
data class FarmWeatherCacheEntity(
    @PrimaryKey val farmId: String,
    val userId: String,
    val reportJson: String,
    val riskLevel: String,
    val spraySuitable: Boolean,
    val fetchedAtEpochMs: Long,
    val lastAlertedDayKey: String? = null
) {
    fun toWeatherReport(): WeatherReport? =
        WeatherRepository.decodeReportJson(reportJson, asCache = true)
}
