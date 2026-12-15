package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.TreatmentPlanDao
import com.example.data.local.TreatmentPlanEntity
import com.example.data.local.toEntity
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.model.TreatmentPlan
import com.example.data.model.TreatmentPlanStatus
import com.example.data.offline.RecoveryTrend
import com.example.data.offline.RecoveryTimelineAnalyzer
import com.example.data.offline.TreatmentPlanGenerator
import com.example.i18n.AppLanguage
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Calendar
import java.util.UUID

class TreatmentPlanRepository(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnlineProvider: () -> Boolean = { true },
    private val dao: TreatmentPlanDao = HealthyCroppingDatabase.getInstance(context).treatmentPlanDao(),
    private val reminderRepository: ReminderRepository
) {
    private val appContext = context.applicationContext

    fun observePlans(userId: String): Flow<List<TreatmentPlan>> =
        dao.observeAllForUser(userId).map { list -> list.map { it.toDomain() } }

    fun observePlanForScan(userId: String, scanId: String): Flow<TreatmentPlan?> =
        dao.observeForScan(userId, scanId).map { it?.toDomain() }

    suspend fun startTreatmentPlan(
        userId: String,
        scan: ScanRecord,
        language: AppLanguage,
        followUpDays: List<Int> = TreatmentPlanGenerator.DEFAULT_FOLLOW_UP_DAYS,
        expectedHarvestDateEpochMs: Long? = null
    ): Result<TreatmentPlan> {
        return try {
            val existing = dao.getByScanId(userId, scan.id)
            if (existing != null) {
                return Result.success(existing.toDomain())
            }
            val nowMs = System.currentTimeMillis()
            val planId = "plan_${UUID.randomUUID().toString().replace("-", "")}"
            val generated = TreatmentPlanGenerator.generatePlan(
                context = appContext,
                scan = scan,
                userId = userId,
                language = language,
                followUpDays = followUpDays,
                nowMs = nowMs,
                expectedHarvestDateEpochMs = expectedHarvestDateEpochMs
            ).copy(id = planId)

            val entity = generated.toEntity(
                pendingCloudSync = true,
                existsOnCloud = false,
                isDeleted = false
            )
            dao.upsert(entity)

            // Schedule a reminder for each step and follow-up checkpoint
            generated.parsedSteps().forEach { step ->
                val triggerAt = computeTriggerTimeMs(nowMs, step.dayOffset)
                reminderRepository.scheduleReminderForScan(
                    userId = userId,
                    scan = scan,
                    triggerAtEpochMs = triggerAt,
                    repeatRule = RepeatRule.ONCE,
                    customIntervalDays = null,
                    note = step.title,
                    planId = planId,
                    followUpCheckpoint = step.isFollowUp
                )
            }

            if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                pushSingleEntity(entity)
            }
            Result.success(entity.toDomain())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start treatment plan", e)
            Result.failure(e)
        }
    }

    suspend fun toggleStepDone(
        userId: String,
        planId: String,
        stepId: String
    ): Result<TreatmentPlan> {
        return try {
            val existing = dao.getById(planId)
                ?: return Result.failure(IllegalArgumentException("Treatment plan not found."))
            if (existing.userId != userId) {
                return Result.failure(IllegalStateException("Plan belongs to another user."))
            }
            val nowMs = System.currentTimeMillis()
            val domain = existing.toDomain()
            val updatedSteps = domain.parsedSteps().map { step ->
                if (step.stepId == stepId) step.copy(isDone = !step.isDone) else step
            }
            val allDone = updatedSteps.isNotEmpty() && updatedSteps.all { it.isDone }
            val nextStatus = when {
                allDone -> TreatmentPlanStatus.COMPLETED.wireName
                domain.statusEnum() == TreatmentPlanStatus.COMPLETED -> TreatmentPlanStatus.ACTIVE.wireName
                else -> domain.status
            }
            val updatedDomain = domain.copy(
                steps = updatedSteps.map { it.toWireString() },
                status = nextStatus,
                updatedAtEpochMs = nowMs
            )
            val updatedEntity = updatedDomain.toEntity(
                pendingCloudSync = true,
                existsOnCloud = existing.existsOnCloud,
                isDeleted = false
            )
            dao.upsert(updatedEntity)
            if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                pushSingleEntity(updatedEntity)
            }
            Result.success(updatedDomain)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to toggle treatment plan step", e)
            Result.failure(e)
        }
    }

    suspend fun updateFollowUpCheckpoints(
        userId: String,
        planId: String,
        newDays: List<Int>,
        scan: ScanRecord,
        language: AppLanguage
    ): Result<TreatmentPlan> {
        return try {
            val existing = dao.getById(planId)
                ?: return Result.failure(IllegalArgumentException("Treatment plan not found."))
            if (existing.userId != userId) {
                return Result.failure(IllegalStateException("Plan belongs to another user."))
            }
            val nowMs = System.currentTimeMillis()
            val rebuilt = TreatmentPlanGenerator.rebuildWithUpdatedFollowUpDays(
                plan = existing.toDomain(),
                newDays = newDays,
                language = language,
                nowMs = nowMs
            )
            val updatedEntity = rebuilt.toEntity(
                pendingCloudSync = true,
                existsOnCloud = existing.existsOnCloud,
                isDeleted = false
            )
            dao.upsert(updatedEntity)

            reminderRepository.deleteFollowUpRemindersForPlan(userId, planId)
            rebuilt.parsedSteps().filter { it.isFollowUp && !it.isDone }.forEach { step ->
                val triggerAt = computeTriggerTimeMs(rebuilt.startedAtEpochMs, step.dayOffset)
                reminderRepository.scheduleReminderForScan(
                    userId = userId,
                    scan = scan,
                    triggerAtEpochMs = triggerAt,
                    repeatRule = RepeatRule.ONCE,
                    customIntervalDays = null,
                    note = step.title,
                    planId = planId,
                    followUpCheckpoint = true
                )
            }

            if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                pushSingleEntity(updatedEntity)
            }
            Result.success(rebuilt)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update plan checkpoints", e)
            Result.failure(e)
        }
    }

    suspend fun recordFollowUpOutcome(
        userId: String,
        parentScanId: String,
        trend: RecoveryTrend,
        newRecoveryPercent: Int?
    ): Result<TreatmentPlan?> {
        return try {
            val existing = dao.getByScanId(userId, parentScanId) ?: return Result.success(null)
            val domain = existing.toDomain()
            val nextStatus = RecoveryTimelineAnalyzer.mapTrendToPlanStatus(trend)
            val nextWorseCount = when (trend) {
                RecoveryTrend.WORSE -> (domain.consecutiveWorseCount + 1L).coerceAtMost(20L)
                RecoveryTrend.IMPROVING -> 0L
                else -> domain.consecutiveWorseCount
            }
            val nowMs = System.currentTimeMillis()
            val updated = domain.copy(
                status = nextStatus.wireName,
                consecutiveWorseCount = nextWorseCount,
                latestRecoveryPercent = newRecoveryPercent?.toLong() ?: domain.latestRecoveryPercent,
                updatedAtEpochMs = nowMs
            )
            val entity = updated.toEntity(
                pendingCloudSync = true,
                existsOnCloud = existing.existsOnCloud,
                isDeleted = false
            )
            dao.upsert(entity)
            if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                pushSingleEntity(entity)
            }
            Result.success(updated)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to record follow-up plan outcome", e)
            Result.failure(e)
        }
    }

    suspend fun clearLocalForUser(userId: String) {
        dao.deleteAllForUser(userId)
    }

    suspend fun syncWithFirestore(userId: String) {
        val currentUid = auth.currentUser?.uid ?: return
        if (currentUid != userId || !isOnlineProvider()) return

        val dirty = dao.getPendingSync(userId)
        for (entity in dirty) {
            pushSingleEntity(entity)
        }

        val colRef = db.collection("users").document(userId).collection("plans")
        val docPath = colRef.path
        try {
            val snap = withTimeoutOrNull(8_000L) { colRef.get().await() } ?: return
            val remoteList = snap.toObjects(
                TreatmentPlan::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val localById = dao.getAllSnapshot(userId).associateBy { it.id }

            for (remote in remoteList) {
                if (remote.id.isBlank()) continue
                val local = localById[remote.id]
                if (local == null) {
                    dao.upsert(
                        remote.toEntity(
                            pendingCloudSync = false,
                            existsOnCloud = true,
                            isDeleted = false
                        )
                    )
                } else if (!local.pendingCloudSync && !local.isDeleted &&
                    remote.updatedAtEpochMs > local.updatedAtEpochMs
                ) {
                    dao.upsert(
                        remote.toEntity(
                            pendingCloudSync = false,
                            existsOnCloud = true,
                            isDeleted = false
                        )
                    )
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
        }
    }

    private suspend fun pushSingleEntity(entity: TreatmentPlanEntity) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != entity.userId) return
        val docRef = db.collection("users").document(uid).collection("plans").document(entity.id)
        val docPath = docRef.path
        val op = when {
            entity.isDeleted -> OperationType.DELETE
            !entity.existsOnCloud -> OperationType.CREATE
            else -> OperationType.UPDATE
        }
        try {
            if (entity.isDeleted) {
                withTimeoutOrNull(4_000L) { docRef.delete().await() } ?: return
                dao.hardDelete(entity.id)
                return
            }
            if (!entity.existsOnCloud) {
                withTimeoutOrNull(4_000L) {
                    docRef.set(entity.toDomain().toCreateMap(uid)).await()
                } ?: return
                dao.markSynced(entity.id, entity.updatedAtEpochMs)
            } else {
                try {
                    withTimeoutOrNull(4_000L) {
                        docRef.update(entity.toDomain().toUpdateMap()).await()
                    } ?: return
                    dao.markSynced(entity.id, entity.updatedAtEpochMs)
                } catch (e: FirebaseFirestoreException) {
                    if (e.code == FirebaseFirestoreException.Code.NOT_FOUND) {
                        withTimeoutOrNull(4_000L) {
                            docRef.set(entity.toDomain().toCreateMap(uid)).await()
                        } ?: return
                        dao.markSynced(entity.id, entity.updatedAtEpochMs)
                    } else {
                        throw e
                    }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, op, docPath)
        }
    }

    private fun computeTriggerTimeMs(baseMs: Long, dayOffset: Int): Long {
        if (dayOffset <= 0) {
            return baseMs + 2 * 60 * 60 * 1000L
        }
        val cal = Calendar.getInstance().apply {
            timeInMillis = baseMs
            add(Calendar.DAY_OF_YEAR, dayOffset)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis.coerceAtLeast(baseMs + 3_600_000L)
    }

    private companion object {
        const val TAG = "TreatmentPlanRepo"
    }
}
