package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface CareReminderDao {
    @Query(
        "SELECT * FROM care_reminders " +
            "WHERE userId = :userId AND isDeleted = 0 AND status IN ('PENDING', 'SNOOZED') " +
            "ORDER BY triggerAtEpochMs ASC"
    )
    fun observeUpcoming(userId: String): Flow<List<CareReminderEntity>>

    @Query(
        "SELECT * FROM care_reminders " +
            "WHERE userId = :userId AND isDeleted = 0 " +
            "ORDER BY triggerAtEpochMs ASC"
    )
    fun observeAllForUser(userId: String): Flow<List<CareReminderEntity>>

    @Query("SELECT * FROM care_reminders WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): CareReminderEntity?

    @Query(
        "SELECT * FROM care_reminders " +
            "WHERE userId = :userId AND isDeleted = 0 AND status IN ('PENDING', 'SNOOZED') " +
            "ORDER BY triggerAtEpochMs ASC"
    )
    suspend fun getActiveForUser(userId: String): List<CareReminderEntity>

    @Query(
        "SELECT * FROM care_reminders " +
            "WHERE isDeleted = 0 AND status IN ('PENDING', 'SNOOZED') " +
            "ORDER BY triggerAtEpochMs ASC"
    )
    suspend fun getAllActiveAcrossUsers(): List<CareReminderEntity>

    @Query("SELECT * FROM care_reminders WHERE userId = :userId AND pendingCloudSync = 1")
    suspend fun getPendingSync(userId: String): List<CareReminderEntity>

    @Query("SELECT * FROM care_reminders WHERE userId = :userId")
    suspend fun getAllSnapshot(userId: String): List<CareReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: CareReminderEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<CareReminderEntity>)

    @Query("DELETE FROM care_reminders WHERE id = :id")
    suspend fun hardDelete(id: String)

    @Query("DELETE FROM care_reminders WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)

    @Query(
        "UPDATE care_reminders SET pendingCloudSync = 0, existsOnCloud = 1 " +
            "WHERE id = :id AND updatedAtEpochMs <= :syncedAtMs"
    )
    suspend fun markSynced(id: String, syncedAtMs: Long)
}
