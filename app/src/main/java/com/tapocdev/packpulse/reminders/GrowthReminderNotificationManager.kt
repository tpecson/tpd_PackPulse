package com.tapocdev.packpulse.reminders

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.tapocdev.packpulse.R
import com.tapocdev.packpulse.ui.GrowthPhotoCaptureActivity

object GrowthReminderNotificationManager {

    const val CHANNEL_ID = "packpulse_growth_photo_reminders"
    private const val NOTIFICATION_ID_BASE = 41_000
    private const val REQUEST_CODE_CAPTURE_BASE = 51_000
    private const val REQUEST_CODE_SNOOZE_BASE = 61_000

    fun ensureNotificationChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val existing = manager.getNotificationChannel(CHANNEL_ID)
        if (existing != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.growth_reminder_channel_name),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(R.string.growth_reminder_channel_description)
            enableLights(true)
            enableVibration(true)
        }
        manager.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun notificationIdForDog(dogId: Long): Int =
        NOTIFICATION_ID_BASE + (dogId.toInt() and 0x0FFF)

    fun showReminderNotification(
        context: Context,
        dogId: Long,
        dogName: String,
        intervalDays: Int
    ): Boolean {
        ensureNotificationChannel(context)
        if (!hasNotificationPermission(context)) {
            return false
        }

        val captureIntent = GrowthPhotoCaptureActivity.createIntent(
            context = context,
            dogId = dogId,
            launchedFromReminder = true
        )
        val capturePendingIntent = PendingIntent.getActivity(
            context,
            REQUEST_CODE_CAPTURE_BASE + (dogId.toInt() and 0x0FFF),
            captureIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = GrowthReminderReceiver.createSnoozeIntent(context, dogId)
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_SNOOZE_BASE + (dogId.toInt() and 0x0FFF),
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val intervalLabel = if (intervalDays == 1) "daily" else "every $intervalDays days"
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_widget_camera)
            .setContentTitle("Time for $dogName's facial growth photo")
            .setContentText("Tap to align with the previous photo ($intervalLabel check).")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "Capture a quick comparison photo for $dogName with the previous photo overlay so angle and distance stay consistent ($intervalLabel schedule)."
                )
            )
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(capturePendingIntent)
            .addAction(
                R.drawable.ic_widget_camera,
                "Take Growth Photo",
                capturePendingIntent
            )
            .addAction(
                0,
                "Snooze 1 Day",
                snoozePendingIntent
            )
            .build()

        return try {
            NotificationManagerCompat.from(context)
                .notify(notificationIdForDog(dogId), notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancelReminderNotification(context: Context, dogId: Long) {
        NotificationManagerCompat.from(context).cancel(notificationIdForDog(dogId))
    }
}
