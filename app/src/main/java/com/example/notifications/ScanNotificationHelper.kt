package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.local.CareReminderEntity
import com.example.data.model.ScanRecord
import com.example.i18n.AppLanguage
import com.example.i18n.stringsFor

class ScanNotificationHelper(private val context: Context) {

    private val appContext = context.applicationContext

    fun hasNotificationPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                appContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun ensureChannel(language: AppLanguage = AppLanguage.BANGLA) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val strings = stringsFor(language)
            val manager = appContext.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return
            val syncChannel = NotificationChannel(
                CHANNEL_ID,
                strings.notificationChannelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = strings.notificationChannelDesc
            }
            val reminderChannel = NotificationChannel(
                REMINDER_CHANNEL_ID,
                strings.reminderNotifChannelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = strings.reminderNotifChannelDesc
            }
            val weatherChannel = NotificationChannel(
                WEATHER_ALERT_CHANNEL_ID,
                strings.weatherAlertChannelName,
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = strings.weatherAlertChannelDesc
            }
            manager.createNotificationChannel(syncChannel)
            manager.createNotificationChannel(reminderChannel)
            manager.createNotificationChannel(weatherChannel)
        }
    }

    fun notifySyncedResults(
        scans: List<ScanRecord>,
        language: AppLanguage
    ) {
        if (scans.isEmpty()) return
        if (!hasNotificationPermission()) {
            Log.d(TAG, "POST_NOTIFICATIONS permission not granted; skipping notification.")
            return
        }

        ensureChannel(language)
        val strings = stringsFor(language)
        val primaryScan = scans.last()
        val count = scans.size

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_HISTORY, true)
            if (primaryScan.id.isNotBlank()) {
                putExtra(EXTRA_OPEN_SCAN_ID, primaryScan.id)
            }
        }
        val pendingIntent = PendingIntent.getActivity(
            appContext,
            primaryScan.id.hashCode().takeIf { it != 0 } ?: 1001,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (count == 1) {
            String.format(strings.notificationSingleTitle, primaryScan.cropDisplayName)
        } else {
            String.format(strings.notificationMultiTitle, count)
        }

        val shortBody = buildString {
            append(primaryScan.diseaseName)
            if (primaryScan.confidencePercent > 0) {
                append(" (${primaryScan.confidencePercent}%)")
            }
            if (!primaryScan.locationLabel.isNullOrBlank()) {
                append(" • ")
                append(primaryScan.locationLabel)
            }
        }

        val bigBody = buildString {
            append(shortBody)
            if (primaryScan.summary.isNotBlank()) {
                append("\n")
                append(primaryScan.summary)
            }
            append("\n")
            append(strings.notificationTapToView)
        }

        val notification = NotificationCompat.Builder(appContext, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crop)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(bigBody))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(
                NOTIFICATION_ID_BASE + (primaryScan.id.hashCode() and 0x0FFF),
                notification
            )
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException posting scan sync notification", se)
        }
    }

    fun notifyBackgroundScanCompleted(
        scan: ScanRecord,
        language: AppLanguage
    ) {
        notifySyncedResults(listOf(scan), language)
    }

    fun notifyCareReminder(
        reminder: CareReminderEntity,
        language: AppLanguage
    ) {
        if (!hasNotificationPermission()) {
            Log.d(TAG, "POST_NOTIFICATIONS permission not granted; skipping care reminder alert.")
            return
        }
        ensureChannel(language)
        val strings = stringsFor(language)

        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (reminder.followUpCheckpoint && reminder.scanId.isNotBlank()) {
                putExtra(EXTRA_FOLLOW_UP_PARENT_SCAN_ID, reminder.scanId)
            } else {
                putExtra(EXTRA_OPEN_HISTORY, true)
                if (reminder.scanId.isNotBlank()) {
                    putExtra(EXTRA_OPEN_SCAN_ID, reminder.scanId)
                }
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            appContext,
            (reminder.id.hashCode() and 0x0FFFFFFF) + 50_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val doneIntent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_MARK_DONE
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val donePendingIntent = PendingIntent.getBroadcast(
            appContext,
            (reminder.id.hashCode() and 0x0FFFFFFF) + 200_000,
            doneIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(appContext, ReminderAlarmReceiver::class.java).apply {
            action = ReminderAlarmReceiver.ACTION_SNOOZE
            putExtra(ReminderAlarmReceiver.EXTRA_REMINDER_ID, reminder.id)
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            appContext,
            (reminder.id.hashCode() and 0x0FFFFFFF) + 400_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = String.format(strings.reminderNotifTitleFmt, reminder.cropDisplayName)
        val body = reminder.note?.takeIf { it.isNotBlank() }?.let { noteText ->
            "${reminder.diseaseName} - $noteText"
        } ?: String.format(strings.reminderNotifDefaultBodyFmt, reminder.diseaseName)

        val notification = NotificationCompat.Builder(appContext, REMINDER_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crop)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .addAction(0, strings.reminderActionDone, donePendingIntent)
            .addAction(0, strings.reminderActionSnooze, snoozePendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(appContext).notify(
                reminderNotificationId(reminder.id),
                notification
            )
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException posting care reminder notification", se)
        }
    }

    fun cancelCareReminderNotification(reminderId: String) {
        NotificationManagerCompat.from(appContext).cancel(reminderNotificationId(reminderId))
    }

    fun notifyFarmWeatherRisk(
        farmId: String,
        farmName: String,
        riskLevel: com.example.data.weather.WeatherRiskLevel,
        language: AppLanguage
    ) {
        if (riskLevel == com.example.data.weather.WeatherRiskLevel.LOW) return
        if (!hasNotificationPermission()) return
        ensureChannel(language)
        val strings = stringsFor(language)
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_FEED, true)
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            (farmId.hashCode() and 0x0FFFFFFF) + 700_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val riskLabel = if (riskLevel == com.example.data.weather.WeatherRiskLevel.HIGH) {
            strings.weatherRiskHigh
        } else {
            strings.weatherRiskModerate
        }
        val title = String.format(strings.weatherAlertTitleFmt, farmName, riskLabel)
        val body = "${strings.weatherAlertBodyHint} (${com.example.data.weather.MET_NORWAY_ATTRIBUTION})"
        val notification = NotificationCompat.Builder(appContext, WEATHER_ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crop)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(appContext).notify(
                WEATHER_ALERT_ID_BASE + (farmId.hashCode() and 0x0FFF),
                notification
            )
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException posting farm weather alert", se)
        }
    }

    fun notifyFeedRiskAlert(
        alertId: String,
        title: String,
        body: String,
        isHighRisk: Boolean,
        language: AppLanguage
    ) {
        if (!hasNotificationPermission()) return
        ensureChannel(language)
        val openIntent = Intent(appContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            putExtra(EXTRA_OPEN_FEED, true)
        }
        val contentIntent = PendingIntent.getActivity(
            appContext,
            (alertId.hashCode() and 0x0FFFFFFF) + 800_000,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(appContext, WEATHER_ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_crop)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(
                if (isHighRisk) NotificationCompat.PRIORITY_HIGH else NotificationCompat.PRIORITY_DEFAULT
            )
            .setAutoCancel(true)
            .setContentIntent(contentIntent)
            .build()
        try {
            NotificationManagerCompat.from(appContext).notify(
                FEED_RISK_ALERT_ID_BASE + (alertId.hashCode() and 0x0FFF),
                notification
            )
        } catch (se: SecurityException) {
            Log.w(TAG, "SecurityException posting feed risk alert", se)
        }
    }

    private fun reminderNotificationId(reminderId: String): Int =
        REMINDER_NOTIFICATION_ID_BASE + (reminderId.hashCode() and 0x0FFF)

    companion object {
        private const val TAG = "ScanNotificationHelper"
        const val CHANNEL_ID = "crop_sync_results"
        const val REMINDER_CHANNEL_ID = "crop_care_reminders"
        const val WEATHER_ALERT_CHANNEL_ID = "farm_weather_alerts"
        private const val NOTIFICATION_ID_BASE = 4100
        private const val REMINDER_NOTIFICATION_ID_BASE = 5100
        private const val WEATHER_ALERT_ID_BASE = 6100
        private const val FEED_RISK_ALERT_ID_BASE = 7100
        const val EXTRA_OPEN_HISTORY = "extra_open_history"
        const val EXTRA_OPEN_SCAN_ID = "extra_open_scan_id"
        const val EXTRA_FOLLOW_UP_PARENT_SCAN_ID = "extra_follow_up_parent_scan_id"
        const val EXTRA_OPEN_FEED = "extra_open_feed"
    }
}
