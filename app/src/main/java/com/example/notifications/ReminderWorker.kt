package com.example.notifications

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.data.local.CareReminderEntity
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.model.ReminderStatus
import com.example.data.repository.LanguageRepository
import com.example.i18n.AppLanguage
import kotlinx.coroutines.flow.first
import java.util.concurrent.TimeUnit

object ReminderWorkScheduler {
    private const val TAG = "ReminderWorkScheduler"

    fun uniqueWorkName(reminderId: String): String = "care_reminder_$reminderId"

    fun scheduleReminderWork(context: Context, reminder: CareReminderEntity) {
        if (reminder.isDeleted) {
            cancelReminderWork(context, reminder.id)
            return
        }
        val status = ReminderStatus.fromWire(reminder.status)
        if (status != ReminderStatus.PENDING && status != ReminderStatus.SNOOZED) {
            cancelReminderWork(context, reminder.id)
            return
        }
        val delayMs = (reminder.triggerAtEpochMs - System.currentTimeMillis()).coerceAtLeast(2_000L)
        runCatching {
            val request = OneTimeWorkRequestBuilder<ReminderWorker>()
                .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                .setInputData(workDataOf(ReminderWorker.KEY_REMINDER_ID to reminder.id))
                .build()
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                uniqueWorkName(reminder.id),
                ExistingWorkPolicy.REPLACE,
                request
            )
        }.onFailure { e ->
            Log.w(TAG, "WorkManager reminder schedule skipped", e)
        }
    }

    fun cancelReminderWork(context: Context, reminderId: String) {
        runCatching {
            WorkManager.getInstance(context.applicationContext)
                .cancelUniqueWork(uniqueWorkName(reminderId))
        }.onFailure { e ->
            Log.w(TAG, "WorkManager reminder cancel skipped", e)
        }
    }
}

class ReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val reminderId = inputData.getString(KEY_REMINDER_ID)?.takeIf { it.isNotBlank() }
            ?: return Result.success()
        val dao = HealthyCroppingDatabase.getInstance(applicationContext).careReminderDao()
        val entity = dao.getById(reminderId) ?: return Result.success()
        if (entity.isDeleted) return Result.success()

        val status = ReminderStatus.fromWire(entity.status)
        if (status != ReminderStatus.PENDING && status != ReminderStatus.SNOOZED) {
            return Result.success()
        }

        // Guard against firing after the user edited the reminder to a later time
        if (entity.triggerAtEpochMs > System.currentTimeMillis() + 60_000L) {
            return Result.success()
        }

        val language = runCatching {
            LanguageRepository(applicationContext).languageFlow.first()
        }.getOrDefault(AppLanguage.BANGLA)

        ScanNotificationHelper(applicationContext).notifyCareReminder(entity, language)
        return Result.success()
    }

    companion object {
        const val KEY_REMINDER_ID = "extra_reminder_id"
    }
}
