package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface FarmCacheDao {
    @Query("SELECT * FROM farms_cache WHERE userId = :userId ORDER BY createdAtEpochMs DESC")
    fun observeFarms(userId: String): Flow<List<FarmCacheEntity>>

    @Query("SELECT * FROM farms_cache WHERE userId = :userId ORDER BY createdAtEpochMs DESC")
    suspend fun getSnapshot(userId: String): List<FarmCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: FarmCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<FarmCacheEntity>)

    @Query("DELETE FROM farms_cache WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM farms_cache WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)

    @Transaction
    suspend fun replaceUserFarms(userId: String, farms: List<FarmCacheEntity>) {
        deleteAllForUser(userId)
        if (farms.isNotEmpty()) {
            upsertAll(farms)
        }
    }
}
