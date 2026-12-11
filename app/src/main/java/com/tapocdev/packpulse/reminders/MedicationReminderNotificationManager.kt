package com.tapocdev.packpulse.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tapocdev.packpulse.MainActivity
import com.tapocdev.packpulse.R
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule

object MedicationReminderNotificationManager {

    const val CHANNEL_ID_NOTIFICATION = "packpulse_medication_reminders"
    const val CHANNEL_ID_ALARM = "packpulse_medication_alarms"

    private const val NOTIFICATION_ID_BASE = 81_000
    private const val REQUEST_CODE_OPEN_BASE = 85_000
    private const val REQUEST_CODE_MARK_GIVEN_BASE = 89_000
    private const val REQUEST_CODE_SNOOZE_BASE = 93_000

    fun ensureNotificationChannels(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return

        if (manager.getNotificationChannel(CHANNEL_ID_NOTIFICATION) == null) {
            val notificationChannel = NotificationChannel(
                CHANNEL_ID_NOTIFICATION,
                context.getString(R.string.medication_reminder_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.medication_reminder_channel_description)
                enableLights(true)
                enableVibration(true)
            }
            manager.createNotificationChannel(notificationChannel)
        }

        if (manager.getNotificationChannel(CHANNEL_ID_ALARM) == null) {
            val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
                ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val alarmChannel = NotificationChannel(
                CHANNEL_ID_ALARM,
                context.getString(R.string.medication_alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.medication_alarm_channel_description)
                enableLights(true)
                enableVibration(true)
                setSound(alarmUri, audioAttributes)
                setBypassDnd(true)
            }
            manager.createNotificationChannel(alarmChannel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notificationIdForMedication(medicationId: Long): Int =
        NOTIFICATION_ID_BASE + (medicationId.toInt() and 0x0FFF)

    fun showMedicationReminderNotification(
        context: Context,
        schedule: MedicationSchedule,
        dogName: String
    ): Boolean {
        ensureNotificationChannels(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val medKey = schedule.id.toInt() and 0x0FFF
        val openIntent = MainActivity.createIntent(context, schedule.dogId)
        val openPendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_OPEN_BASE + medKey,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val markGivenIntent = MedicationReminderReceiver.createMarkGivenIntent(context, schedule.id)
        val markGivenPendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_MARK_GIVEN_BASE + medKey,
            markGivenIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = MedicationReminderReceiver.createSnoozeIntent(context, schedule.id)
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE_BASE + medKey,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val isAlarm = schedule.reminderAlarmEnabled
        val channelId = if (isAlarm) CHANNEL_ID_ALARM else CHANNEL_ID_NOTIFICATION
        val title = if (isAlarm) {
            "Medication Alarm: ${schedule.medicationName} ($dogName)"
        } else {
            "Time for $dogName's ${schedule.medicationName}"
        }
        val cadenceLabel = schedule.formattedReminderSummary(includeDeliveryType = false).orEmpty()
        val shortBody = buildString {
            append("${schedule.dosage} • ${schedule.formattedScheduleSummary()}")
            if (cadenceLabel.isNotBlank()) {
                append(" ($cadenceLabel)")
            }
        }
        val expandedBody = buildString {
            append(shortBody)
            if (schedule.scheduleNotes.isNotBlank()) {
                append("\nNotes: ${schedule.scheduleNotes}")
            }
        }

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(shortBody)
            .setStyle(NotificationCompat.BigTextStyle().bigText(expandedBody))
            .setCategory(if (isAlarm) NotificationCompat.CATEGORY_ALARM else NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(openPendingIntent)
            .addAction(0, "Mark Given", markGivenPendingIntent)
            .addAction(0, "Snooze 15m", snoozePendingIntent)

        if (isAlarm) {
            val alarmSound = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            if (alarmSound != null) {
                builder.setSound(alarmSound)
            }
            builder.setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
        }

        return try {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForMedication(schedule.id), builder.build())
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelMedicationNotification(context: Context, medicationId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdForMedication(medicationId))
    }
}
