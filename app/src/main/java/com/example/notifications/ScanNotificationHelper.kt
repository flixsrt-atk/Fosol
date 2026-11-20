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
            val channel = NotificationChannel(
                CHANNEL_ID,
                strings.notificationChannelName,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = strings.notificationChannelDesc
            }
            manager.createNotificationChannel(channel)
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

        val healthcareInfo = if (primaryScan.nearbyHealthcarePlaces.isNotEmpty()) {
            strings.notificationHealthcareAvailableShort
        } else {
            ""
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
            if (healthcareInfo.isNotBlank()) {
                append(" • ")
                append(healthcareInfo)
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

    companion object {
        private const val TAG = "ScanNotificationHelper"
        const val CHANNEL_ID = "crop_sync_results"
        private const val NOTIFICATION_ID_BASE = 4100
        const val EXTRA_OPEN_HISTORY = "extra_open_history"
        const val EXTRA_OPEN_SCAN_ID = "extra_open_scan_id"
    }
}
