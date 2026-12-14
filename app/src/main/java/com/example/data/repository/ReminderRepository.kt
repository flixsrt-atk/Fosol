package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.local.CareReminderDao
import com.example.data.local.CareReminderEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.local.toEntity
import com.example.data.model.CareReminder
import com.example.data.model.ReminderStatus
import com.example.data.model.RepeatRule
import com.example.data.model.ScanRecord
import com.example.data.offline.ScanImageCodec
import com.example.notifications.ExactAlarmScheduler
import com.example.notifications.ScanNotificationHelper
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
import java.util.UUID

class ReminderRepository(
    context: Context,
    private val db: FirebaseFirestore = FirebaseFirestore.getInstance(
        context.applicationContext.getString(R.string.firestore_database_id)
    ),
    private val auth: FirebaseAuth = Firebase.auth,
    private val isOnlineProvider: () -> Boolean = { true },
    private val dao: CareReminderDao = HealthyCroppingDatabase.getInstance(context).careReminderDao(),
    private val alarmScheduler: ExactAlarmScheduler = ExactAlarmScheduler(context),
    private val notificationHelper: ScanNotificationHelper = ScanNotificationHelper(context)
) {

    fun canScheduleExactAlarms(): Boolean = alarmScheduler.canScheduleExactAlarms()

    fun buildExactAlarmSettingsIntent() = alarmScheduler.buildExactAlarmSettingsIntent()

    fun observeUpcoming(userId: String): Flow<List<CareReminder>> =
        dao.observeUpcoming(userId).map { list -> list.map { it.toDomain() } }

    fun observeAllReminders(userId: String): Flow<List<CareReminder>> =
        dao.observeAllForUser(userId).map { list -> list.map { it.toDomain() } }

    suspend fun getById(reminderId: String): CareReminderEntity? = dao.getById(reminderId)

    suspend fun scheduleReminderForScan(
        userId: String,
        scan: ScanRecord,
        triggerAtEpochMs: Long,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        note: String?,
        planId: String? = null,
        followUpCheckpoint: Boolean = false
    ): Result<CareReminder> {
        return try {
            val nowMs = System.currentTimeMillis()
            val reminderId = "rem_${UUID.randomUUID().toString().replace("-", "")}"
            val safeScanId = scan.id.trim().takeIf { it.matches(VALID_ID_REGEX) }
                ?: "local_${UUID.randomUUID().toString().replace("-", "").take(16)}"
            val compactThumb = ScanImageCodec.encodeCompactThumbBase64(scan.effectiveThumbBase64())
            val safeCustom = if (repeatRule == RepeatRule.CUSTOM) {
                (customIntervalDays ?: 2).coerceIn(1, 90)
            } else {
                null
            }
            val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }?.take(300)
            val cleanPlanId = planId?.trim()?.takeIf { it.matches(VALID_ID_REGEX) }

            val entity = CareReminderEntity(
                id = reminderId,
                userId = userId,
                scanId = safeScanId,
                cropDisplayName = scan.cropDisplayName.trim().ifBlank { "Crop" }.take(80),
                diseaseName = scan.diseaseName.trim().ifBlank { "Care Reminder" }.take(120),
                imageThumbBase64 = compactThumb,
                triggerAtEpochMs = triggerAtEpochMs.coerceAtLeast(nowMs + 60_000L),
                repeatRule = repeatRule.wireName,
                customIntervalDays = safeCustom,
                note = cleanNote,
                status = ReminderStatus.PENDING.wireName,
                completedAtEpochMs = null,
                updatedAtEpochMs = nowMs,
                pendingCloudSync = true,
                existsOnCloud = false,
                isDeleted = false,
                planId = cleanPlanId,
                followUpCheckpoint = followUpCheckpoint
            )

            dao.upsert(entity)
            alarmScheduler.scheduleReminder(entity)

            if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                pushSingleEntity(entity)
            }
            Result.success(entity.toDomain())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to schedule care reminder", e)
            Result.failure(e)
        }
    }

    suspend fun updateReminder(
        userId: String,
        reminderId: String,
        triggerAtEpochMs: Long,
        repeatRule: RepeatRule,
        customIntervalDays: Int?,
        note: String?
    ): Result<CareReminder> {
        return try {
            val existing = dao.getById(reminderId)
                ?: return Result.failure(IllegalArgumentException("Reminder not found."))
            if (existing.userId != userId) {
                return Result.failure(IllegalStateException("Reminder belongs to another user."))
            }
            val nowMs = System.currentTimeMillis()
            val safeCustom = if (repeatRule == RepeatRule.CUSTOM) {
                (customIntervalDays ?: 2).coerceIn(1, 90)
            } else {
                null
            }
            val cleanNote = note?.trim()?.takeIf { it.isNotBlank() }?.take(300)
            val updated = existing.copy(
                triggerAtEpochMs = triggerAtEpochMs.coerceAtLeast(nowMs + 60_000L),
                repeatRule = repeatRule.wireName,
                customIntervalDays = safeCustom,
                note = cleanNote,
                status = ReminderStatus.PENDING.wireName,
                completedAtEpochMs = null,
                updatedAtEpochMs = nowMs,
                pendingCloudSync = true
            )
            notificationHelper.cancelCareReminderNotification(reminderId)
            dao.upsert(updated)
            alarmScheduler.scheduleReminder(updated)

            if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                pushSingleEntity(updated)
            }
            Result.success(updated.toDomain())
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to update care reminder", e)
            Result.failure(e)
        }
    }

    suspend fun markDone(reminderId: String, expectedUserId: String? = null): Result<Unit> {
        return try {
            val existing = dao.getById(reminderId) ?: return Result.success(Unit)
            if (expectedUserId != null && existing.userId != expectedUserId) {
                return Result.failure(IllegalStateException("Reminder belongs to another user."))
            }
            notificationHelper.cancelCareReminderNotification(reminderId)
            val nowMs = System.currentTimeMillis()
            val rule = RepeatRule.fromWire(existing.repeatRule)
            val nextTrigger = rule.nextOccurrenceMs(
                fromEpochMs = existing.triggerAtEpochMs,
                customDays = existing.customIntervalDays,
                nowMs = nowMs
            )

            val updated = if (nextTrigger != null) {
                existing.copy(
                    triggerAtEpochMs = nextTrigger,
                    status = ReminderStatus.PENDING.wireName,
                    completedAtEpochMs = nowMs,
                    updatedAtEpochMs = nowMs,
                    pendingCloudSync = true
                )
            } else {
                existing.copy(
                    status = ReminderStatus.DONE.wireName,
                    completedAtEpochMs = nowMs,
                    updatedAtEpochMs = nowMs,
                    pendingCloudSync = true
                )
            }

            dao.upsert(updated)
            if (nextTrigger != null) {
                alarmScheduler.scheduleReminder(updated)
            } else {
                alarmScheduler.cancelReminder(reminderId)
            }

            if (auth.currentUser?.uid == updated.userId && isOnlineProvider()) {
                pushSingleEntity(updated)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to mark reminder done", e)
            Result.failure(e)
        }
    }

    suspend fun snoozeOneHour(reminderId: String, expectedUserId: String? = null): Result<Unit> {
        return try {
            val existing = dao.getById(reminderId) ?: return Result.success(Unit)
            if (expectedUserId != null && existing.userId != expectedUserId) {
                return Result.failure(IllegalStateException("Reminder belongs to another user."))
            }
            notificationHelper.cancelCareReminderNotification(reminderId)
            val nowMs = System.currentTimeMillis()
            val updated = existing.copy(
                triggerAtEpochMs = nowMs + ONE_HOUR_MS,
                status = ReminderStatus.SNOOZED.wireName,
                updatedAtEpochMs = nowMs,
                pendingCloudSync = true
            )
            dao.upsert(updated)
            alarmScheduler.scheduleReminder(updated)

            if (auth.currentUser?.uid == updated.userId && isOnlineProvider()) {
                pushSingleEntity(updated)
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to snooze reminder", e)
            Result.failure(e)
        }
    }

    suspend fun deleteReminder(userId: String, reminderId: String): Result<Unit> {
        return try {
            val existing = dao.getById(reminderId) ?: return Result.success(Unit)
            if (existing.userId != userId) {
                return Result.failure(IllegalStateException("Reminder belongs to another user."))
            }
            notificationHelper.cancelCareReminderNotification(reminderId)
            alarmScheduler.cancelReminder(reminderId)

            if (!existing.existsOnCloud) {
                dao.hardDelete(reminderId)
            } else {
                val tombstoned = existing.copy(
                    isDeleted = true,
                    pendingCloudSync = true,
                    updatedAtEpochMs = System.currentTimeMillis()
                )
                dao.upsert(tombstoned)
                if (isOnlineProvider() && auth.currentUser?.uid == userId) {
                    pushSingleEntity(tombstoned)
                }
            }
            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to delete reminder", e)
            Result.failure(e)
        }
    }

    suspend fun deleteFollowUpRemindersForPlan(userId: String, planId: String) {
        val all = dao.getAllSnapshot(userId)
        all.filter { !it.isDeleted && it.planId == planId && it.followUpCheckpoint && it.status != ReminderStatus.DONE.wireName }
            .forEach { entity ->
                deleteReminder(userId, entity.id)
            }
    }

    suspend fun rescheduleAllActiveAlarms() {
        alarmScheduler.rescheduleAllActive(dao)
    }

    suspend fun cancelAllAlarmsAndClearUser(userId: String) {
        val all = dao.getAllSnapshot(userId)
        for (entity in all) {
            runCatching { notificationHelper.cancelCareReminderNotification(entity.id) }
            runCatching { alarmScheduler.cancelReminder(entity.id) }
        }
        dao.deleteAllForUser(userId)
    }

    suspend fun syncWithFirestore(userId: String) {
        val currentUid = auth.currentUser?.uid ?: return
        if (currentUid != userId || !isOnlineProvider()) return

        // 1. Push any local creations, status transitions, or tombstones
        val dirtyItems = dao.getPendingSync(userId)
        for (entity in dirtyItems) {
            pushSingleEntity(entity)
        }

        // 2. Pull cloud reminders & merge without overwriting newer local dirty changes
        val colRef = db.collection("users").document(userId).collection("reminders")
        val docPath = colRef.path
        try {
            val snap = withTimeoutOrNull(8_000L) { colRef.get().await() } ?: return
            val remoteList = snap.toObjects(
                CareReminder::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            val localById = dao.getAllSnapshot(userId).associateBy { it.id }

            for (remote in remoteList) {
                if (remote.id.isBlank()) continue
                val local = localById[remote.id]
                if (local == null) {
                    val entity = remote.toEntity(
                        pendingCloudSync = false,
                        existsOnCloud = true,
                        isDeleted = false
                    )
                    dao.upsert(entity)
                    alarmScheduler.scheduleReminder(entity)
                } else if (!local.pendingCloudSync && !local.isDeleted &&
                    remote.updatedAtEpochMs > local.updatedAtEpochMs
                ) {
                    val merged = remote.toEntity(
                        pendingCloudSync = false,
                        existsOnCloud = true,
                        isDeleted = false
                    )
                    dao.upsert(merged)
                    alarmScheduler.scheduleReminder(merged)
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
        }
    }

    private suspend fun pushSingleEntity(entity: CareReminderEntity) {
        val uid = auth.currentUser?.uid ?: return
        if (uid != entity.userId) return
        val docRef = db.collection("users").document(uid).collection("reminders").document(entity.id)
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

    private companion object {
        const val TAG = "ReminderRepository"
        const val ONE_HOUR_MS = 3_600_000L
        val VALID_ID_REGEX = Regex("^[a-zA-Z0-9_\\-]{1,128}$")
    }
}
