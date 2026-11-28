package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface DiseaseGuideDao {
    @Query("SELECT * FROM disease_guides")
    fun observeAll(): Flow<List<DiseaseGuideEntity>>

    @Query("SELECT * FROM disease_guides")
    suspend fun getAll(): List<DiseaseGuideEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<DiseaseGuideEntity>)
}
