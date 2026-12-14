package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface NearbyAgroCacheDao {
    @Query("SELECT * FROM nearby_agro_cache WHERE userId = :userId ORDER BY cachedAtEpochMs DESC LIMIT 1")
    fun observeLatest(userId: String): Flow<NearbyAgroCacheEntity?>

    @Query("SELECT * FROM nearby_agro_cache WHERE userId = :userId ORDER BY cachedAtEpochMs DESC LIMIT 1")
    suspend fun getLatest(userId: String): NearbyAgroCacheEntity?

    @Query("SELECT * FROM nearby_agro_cache WHERE cacheKey = :cacheKey LIMIT 1")
    suspend fun getByCacheKey(cacheKey: String): NearbyAgroCacheEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: NearbyAgroCacheEntity)

    @Query("DELETE FROM nearby_agro_cache WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)
}
