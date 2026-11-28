package com.example.notifications

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.data.local.HealthyCroppingDatabase
import com.example.data.model.ReminderStatus
import com.example.data.offline.NetworkMonitor
import com.example.data.repository.LanguageRepository
import com.example.data.repository.ReminderRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ReminderAlarmReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val reminderId = intent.getStringExtra(EXTRA_REMINDER_ID)?.takeIf { it.isNotBlank() } ?: return
        val pendingResult = goAsync()
        val appContext = context.applicationContext

        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val db = HealthyCroppingDatabase.getInstance(appContext)
                val dao = db.careReminderDao()
                val notificationHelper = ScanNotificationHelper(appContext)
                val networkMonitor = NetworkMonitor(appContext)
                val repository = ReminderRepository(
                    context = appContext,
                    isOnlineProvider = { networkMonitor.checkCurrentlyOnline() },
                    dao = dao,
                    notificationHelper = notificationHelper
                )

                try {
                    when (action) {
                        ACTION_FIRE_REMINDER -> {
                            val entity = dao.getById(reminderId)
                            if (entity != null && !entity.isDeleted) {
                                val status = ReminderStatus.fromWire(entity.status)
                                if (status == ReminderStatus.PENDING || status == ReminderStatus.SNOOZED) {
                                    val language = LanguageRepository(appContext).languageFlow.first()
                                    notificationHelper.notifyCareReminder(entity, language)
                                }
                            }
                        }
                        ACTION_MARK_DONE -> {
                            repository.markDone(reminderId)
                        }
                        ACTION_SNOOZE -> {
                            repository.snoozeOneHour(reminderId)
                        }
                    }
                } finally {
                    networkMonitor.unregister()
                }
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_FIRE_REMINDER = "com.example.notifications.ACTION_FIRE_REMINDER"
        const val ACTION_MARK_DONE = "com.example.notifications.ACTION_MARK_DONE"
        const val ACTION_SNOOZE = "com.example.notifications.ACTION_SNOOZE"
        const val EXTRA_REMINDER_ID = "extra_reminder_id"
    }
}
