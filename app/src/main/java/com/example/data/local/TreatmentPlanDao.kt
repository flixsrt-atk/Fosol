package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface TreatmentPlanDao {
    @Query(
        "SELECT * FROM treatment_plans " +
            "WHERE userId = :userId AND isDeleted = 0 " +
            "ORDER BY updatedAtEpochMs DESC"
    )
    fun observeAllForUser(userId: String): Flow<List<TreatmentPlanEntity>>

    @Query(
        "SELECT * FROM treatment_plans " +
            "WHERE userId = :userId AND scanId = :scanId AND isDeleted = 0 " +
            "ORDER BY updatedAtEpochMs DESC LIMIT 1"
    )
    fun observeForScan(userId: String, scanId: String): Flow<TreatmentPlanEntity?>

    @Query("SELECT * FROM treatment_plans WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): TreatmentPlanEntity?

    @Query(
        "SELECT * FROM treatment_plans " +
            "WHERE userId = :userId AND scanId = :scanId AND isDeleted = 0 " +
            "ORDER BY updatedAtEpochMs DESC LIMIT 1"
    )
    suspend fun getByScanId(userId: String, scanId: String): TreatmentPlanEntity?

    @Query("SELECT * FROM treatment_plans WHERE userId = :userId AND pendingCloudSync = 1")
    suspend fun getPendingSync(userId: String): List<TreatmentPlanEntity>

    @Query("SELECT * FROM treatment_plans WHERE userId = :userId")
    suspend fun getAllSnapshot(userId: String): List<TreatmentPlanEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: TreatmentPlanEntity)

    @Query("DELETE FROM treatment_plans WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM treatment_plans WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)

    @Query(
        "UPDATE treatment_plans SET pendingCloudSync = 0, existsOnCloud = 1 " +
            "WHERE id = :id AND updatedAtEpochMs <= :syncedAtMs"
    )
    suspend fun markSynced(id: String, syncedAtMs: Long)
}
