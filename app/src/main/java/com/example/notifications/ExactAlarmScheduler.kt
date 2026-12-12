package com.example.notifications

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri
import com.example.data.local.CareReminderDao
import com.example.data.local.CareReminderEntity
import com.example.data.model.ReminderStatus

class ExactAlarmScheduler(context: Context) {

    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager? =
        appContext.getSystemService(Context.ALARM_SERVICE) as? AlarmManager

    fun canScheduleExactAlarms(): Boolean {
        val manager = alarmManager ?: return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            manager.canScheduleExactAlarms()
        } else {
            true
        }
    }

    fun buildExactAlarmSettingsIntent(): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
                data = "package:${appContext.packageName}".toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        } else {
            Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                data = "package:${appContext.packageName}".toUri()
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
        }
    }

    fun scheduleReminder(reminder: CareReminderEntity) {
        if (reminder.isDeleted) {
            cancelReminder(reminder.id)
            return
        }
        val status = ReminderStatus.fromWire(reminder.status)
        if (status != ReminderStatus.PENDING && status != ReminderStatus.SNOOZED) {
            cancelReminder(reminder.id)
            return
        }

        ReminderWorkScheduler.scheduleReminderWork(appContext, reminder)
        val manager = alarmManager ?: return
        val triggerAtMs = maxOf(reminder.triggerAtEpochMs, System.currentTimeMillis() + 2_000L)
        val pendingIntent = buildAlarmPendingIntent(reminder.id)

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && !canScheduleExactAlarms()) {
                manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            } else {
                manager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
            }
        } catch (se: SecurityException) {
            Log.w(TAG, "Exact alarm denied at runtime; falling back to inexact while idle", se)
            manager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, pendingIntent)
        }
    }

    fun cancelReminder(reminderId: String) {
        ReminderWorkScheduler.cancelReminderWork(appContext, reminderId)
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(reminderId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    suspend fun rescheduleAllActive(dao: CareReminderDao) {
        val active = dao.getAllActiveAcrossUsers()
        for (entity in active) {
            scheduleReminder(entity)
        }
    }

    private fun buildAlarmPendingIntent(reminderId: String): PendingIntent {
        val intent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_FIRE_REMINDER
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminderId)
        }
        val requestCode = (reminderId.hashCode() and 0x0FFFFFFF) + 10_000
        return PendingIntent.getBroadcast(
            appContext,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private companion object {
        const val TAG = "ExactAlarmScheduler"
    }
}
