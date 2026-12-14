package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FarmWeatherCacheDao {
    @Query("SELECT * FROM farm_weather_cache WHERE userId = :userId")
    fun observeForUser(userId: String): Flow<List<FarmWeatherCacheEntity>>

    @Query("SELECT * FROM farm_weather_cache WHERE userId = :userId")
    suspend fun getSnapshot(userId: String): List<FarmWeatherCacheEntity>

    @Query("SELECT * FROM farm_weather_cache WHERE farmId = :farmId LIMIT 1")
    suspend fun getByFarmId(farmId: String): FarmWeatherCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FarmWeatherCacheEntity)

    @Query("UPDATE farm_weather_cache SET lastAlertedDayKey = :dayKey WHERE farmId = :farmId")
    suspend fun updateLastAlertedDayKey(farmId: String, dayKey: String)

    @Query("DELETE FROM farm_weather_cache WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
