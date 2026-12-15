package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface ScanCacheDao {
    @Query(
        "SELECT * FROM scans_cache " +
            "WHERE userId = :userId " +
            "ORDER BY createdAtEpochMs DESC LIMIT 200"
    )
    fun observeScans(userId: String): Flow<List<ScanCacheEntity>>

    @Query(
        "SELECT * FROM scans_cache " +
            "WHERE userId = :userId " +
            "ORDER BY createdAtEpochMs DESC LIMIT 200"
    )
    suspend fun getSnapshot(userId: String): List<ScanCacheEntity>

    @Query(
        "SELECT * FROM scans_cache " +
            "WHERE userId = :userId AND photoHash IS NOT NULL AND createdAtEpochMs >= :cutoffMs " +
            "ORDER BY createdAtEpochMs DESC LIMIT 100"
    )
    suspend fun getRecentScansWithHash(userId: String, cutoffMs: Long): List<ScanCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: ScanCacheEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(entities: List<ScanCacheEntity>)

    @Query("DELETE FROM scans_cache WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM scans_cache WHERE userId = :userId AND isPendingEnrichment = 0")
    suspend fun deleteSyncedForUser(userId: String)

    @Query("DELETE FROM scans_cache WHERE userId = :userId")
    suspend fun deleteAllForUser(userId: String)

    @Query(
        "SELECT * FROM (" +
            "SELECT * FROM scans_cache WHERE userId = :userId ORDER BY createdAtEpochMs DESC LIMIT 200" +
            ") WHERE (" +
            ":query = '' OR " +
            "cropDisplayName LIKE '%' || :query || '%' COLLATE NOCASE OR " +
            "diseaseName LIKE '%' || :query || '%' COLLATE NOCASE OR " +
            "scientificName LIKE '%' || :query || '%' COLLATE NOCASE OR " +
            "COALESCE(cropVariety, '') LIKE '%' || :query || '%' COLLATE NOCASE OR " +
            "COALESCE(farmName, '') LIKE '%' || :query || '%' COLLATE NOCASE OR " +
            "COALESCE(locationLabel, '') LIKE '%' || :query || '%' COLLATE NOCASE OR " +
            "summary LIKE '%' || :query || '%' COLLATE NOCASE" +
            ") ORDER BY createdAtEpochMs DESC"
    )
    suspend fun searchCachedScans(userId: String, query: String): List<ScanCacheEntity>

    @Query(
        "DELETE FROM scans_cache " +
            "WHERE userId = :userId AND id NOT IN (" +
            "SELECT id FROM scans_cache WHERE userId = :userId ORDER BY createdAtEpochMs DESC LIMIT :limit" +
            ")"
    )
    suspend fun trimToLimit(userId: String, limit: Int = 200)

    @Query("UPDATE scans_cache SET treatmentStartedAtEpochMs = :startedAtMs, updatedAtEpochMs = :startedAtMs WHERE id = :scanId")
    suspend fun markTreatmentStarted(scanId: String, startedAtMs: Long)

    @Query("UPDATE scans_cache SET lastFollowUpScanId = :followUpId WHERE id = :parentScanId")
    suspend fun linkFollowUp(parentScanId: String, followUpId: String)

    @Query(
        "UPDATE scans_cache " +
            "SET feedbackHelpful = :helpful, feedbackReason = :reason, " +
            "feedbackAtEpochMs = :feedbackAtMs, updatedAtEpochMs = :feedbackAtMs " +
            "WHERE id = :scanId"
    )
    suspend fun saveFeedback(
        scanId: String,
        helpful: Boolean,
        reason: String?,
        feedbackAtMs: Long
    )

    @Transaction
    suspend fun replaceSyncedForUser(userId: String, syncedEntities: List<ScanCacheEntity>) {
        deleteSyncedForUser(userId)
        if (syncedEntities.isNotEmpty()) {
            upsertAll(syncedEntities.take(200))
        }
        trimToLimit(userId, 200)
    }
}
