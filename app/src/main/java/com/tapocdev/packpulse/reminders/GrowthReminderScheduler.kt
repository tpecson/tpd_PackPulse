package com.tapocdev.packpulse.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import java.util.concurrent.TimeUnit

enum class AlarmDeliveryMode {
    EXACT_ALLOW_WHILE_IDLE,
    INEXACT_ALLOW_WHILE_IDLE
}

class GrowthReminderScheduler(
    private val context: Context,
    val settingsStore: GrowthReminderSettingsStore,
    private val databaseProvider: () -> PackPulseDatabase = { PackPulseDatabase.getInstance(context) }
) {
    private val appContext = context.applicationContext
    private val alarmManager: AlarmManager?
        get() = appContext.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean {
        return alarmManager?.canScheduleExactAlarms() == true
    }

    fun createExactAlarmSettingsIntent(): Intent {
        return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM).apply {
            data = Uri.parse("package:${appContext.packageName}")
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun scheduleReminder(
        dogId: Long,
        intervalDays: Int,
        hourOfDay: Int = GrowthReminderConfig.DEFAULT_HOUR_OF_DAY,
        minute: Int = GrowthReminderConfig.DEFAULT_MINUTE,
        anchorEpochMs: Long? = null,
        nowEpochMs: Long = System.currentTimeMillis()
    ): GrowthReminderConfig {
        GrowthReminderNotificationManager.ensureNotificationChannel(appContext)
        val existing = settingsStore.getConfig(dogId)
        val nextTriggerMs = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = nowEpochMs,
            intervalDays = intervalDays,
            hourOfDay = hourOfDay,
            minute = minute,
            anchorEpochMs = anchorEpochMs
        )

        val saved = settingsStore.saveConfig(
            existing.copy(
                dogId = dogId,
                enabled = true,
                intervalDays = intervalDays,
                hourOfDay = hourOfDay,
                minute = minute,
                nextTriggerEpochMs = nextTriggerMs
            )
        )

        armAlarmAndWorkFallback(dogId = dogId, triggerAtEpochMs = nextTriggerMs, nowEpochMs = nowEpochMs)
        ensurePeriodicBackupWork()
        return saved
    }

    fun cancelReminder(dogId: Long): GrowthReminderConfig {
        val existing = settingsStore.getConfig(dogId)
        val updated = settingsStore.saveConfig(
            existing.copy(
                enabled = false,
                nextTriggerEpochMs = null
            )
        )
        cancelAlarm(dogId)
        cancelDogWork(dogId)
        GrowthReminderNotificationManager.cancelReminderNotification(appContext, dogId)

        if (settingsStore.getEnabledConfigs().isEmpty()) {
            cancelPeriodicBackupWork()
        }
        return updated
    }

    fun snoozeReminder(
        dogId: Long,
        snoozeHours: Long = 24L,
        nowEpochMs: Long = System.currentTimeMillis()
    ): GrowthReminderConfig? {
        val existing = settingsStore.getConfig(dogId)
        if (!existing.enabled) {
            GrowthReminderNotificationManager.cancelReminderNotification(appContext, dogId)
            return null
        }

        val snoozeTriggerMs = GrowthReminderScheduleCalculator.computeSnoozeTriggerEpochMs(
            nowEpochMs = nowEpochMs,
            snoozeHours = snoozeHours
        )
        val updated = settingsStore.saveConfig(
            existing.copy(nextTriggerEpochMs = snoozeTriggerMs)
        )
        GrowthReminderNotificationManager.cancelReminderNotification(appContext, dogId)
        armAlarmAndWorkFallback(dogId = dogId, triggerAtEpochMs = snoozeTriggerMs, nowEpochMs = nowEpochMs)
        ensurePeriodicBackupWork()
        return updated
    }

    fun onGrowthPhotoLogged(
        dogId: Long,
        photoTimestampEpochMs: Long = System.currentTimeMillis()
    ) {
        GrowthReminderNotificationManager.cancelReminderNotification(appContext, dogId)
        val existing = settingsStore.getConfig(dogId)
        if (!existing.enabled) {
            settingsStore.saveConfig(existing.copy(lastPhotoLoggedEpochMs = photoTimestampEpochMs))
            return
        }

        val nextTriggerMs = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
            nowEpochMs = photoTimestampEpochMs,
            intervalDays = existing.intervalDays,
            hourOfDay = existing.hourOfDay,
            minute = existing.minute,
            anchorEpochMs = photoTimestampEpochMs
        )
        settingsStore.saveConfig(
            existing.copy(
                lastPhotoLoggedEpochMs = photoTimestampEpochMs,
                nextTriggerEpochMs = nextTriggerMs
            )
        )
        armAlarmAndWorkFallback(
            dogId = dogId,
            triggerAtEpochMs = nextTriggerMs,
            nowEpochMs = photoTimestampEpochMs
        )
        ensurePeriodicBackupWork()
    }

    fun rescheduleAllEnabledReminders(nowEpochMs: Long = System.currentTimeMillis()) {
        val enabled = settingsStore.getEnabledConfigs()
        if (enabled.isEmpty()) {
            cancelPeriodicBackupWork()
            return
        }

        GrowthReminderNotificationManager.ensureNotificationChannel(appContext)
        enabled.forEach { config ->
            val triggerMs = config.nextTriggerEpochMs?.takeIf { it > nowEpochMs }
                ?: GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
                    nowEpochMs = nowEpochMs,
                    intervalDays = config.intervalDays,
                    hourOfDay = config.hourOfDay,
                    minute = config.minute,
                    anchorEpochMs = config.lastPhotoLoggedEpochMs
                )
            settingsStore.saveConfig(config.copy(nextTriggerEpochMs = triggerMs))
            armAlarmAndWorkFallback(dogId = config.dogId, triggerAtEpochMs = triggerMs, nowEpochMs = nowEpochMs)
        }
        ensurePeriodicBackupWork()
    }

    fun enqueueImmediateTriggerWork(dogId: Long) {
        val workManager = workManagerOrNull() ?: return
        val request = OneTimeWorkRequestBuilder<GrowthReminderWorker>()
            .setInputData(
                Data.Builder()
                    .putLong(GrowthReminderWorker.KEY_DOG_ID, dogId)
                    .putString(GrowthReminderWorker.KEY_ACTION, GrowthReminderWorker.ACTION_TRIGGER)
                    .build()
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(WORK_TAG_REMINDERS)
            .build()
        workManager.enqueueUniqueWork(
            uniqueImmediateWorkName(dogId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    suspend fun handleReminderDue(
        dogId: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        forceNotify: Boolean = false
    ): Boolean {
        val config = settingsStore.getConfig(dogId)
        if (!config.enabled && !forceNotify) return false

        val recentlyNotified = config.lastNotifiedEpochMs != null &&
            (nowEpochMs - config.lastNotifiedEpochMs) < DEDUPE_WINDOW_MS
        val photoAlreadyLoggedSinceLastDue = !forceNotify &&
            config.lastPhotoLoggedEpochMs != null &&
            config.nextTriggerEpochMs != null &&
            config.lastPhotoLoggedEpochMs >= (config.nextTriggerEpochMs - PHOTO_GRACE_BEFORE_DUE_MS)

        val dogName = runCatching {
            databaseProvider().dogProfileDao().getById(dogId)?.name
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "your dog"

        val notified = if (!recentlyNotified && !photoAlreadyLoggedSinceLastDue) {
            GrowthReminderNotificationManager.showReminderNotification(
                context = appContext,
                dogId = dogId,
                dogName = dogName,
                intervalDays = config.intervalDays
            )
        } else {
            false
        }

        if (config.enabled) {
            val nextTriggerMs = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
                nowEpochMs = nowEpochMs,
                intervalDays = config.intervalDays,
                hourOfDay = config.hourOfDay,
                minute = config.minute,
                anchorEpochMs = nowEpochMs
            )
            settingsStore.saveConfig(
                config.copy(
                    nextTriggerEpochMs = nextTriggerMs,
                    lastNotifiedEpochMs = if (notified) nowEpochMs else config.lastNotifiedEpochMs
                )
            )
            armAlarmAndWorkFallback(dogId = dogId, triggerAtEpochMs = nextTriggerMs, nowEpochMs = nowEpochMs)
            ensurePeriodicBackupWork()
        }
        return notified
    }

    suspend fun checkAndFireOverdueReminders(nowEpochMs: Long = System.currentTimeMillis()): Int {
        var firedCount = 0
        val enabled = settingsStore.getEnabledConfigs()
        for (config in enabled) {
            val triggerMs = config.nextTriggerEpochMs
            if (triggerMs == null) {
                val recomputed = GrowthReminderScheduleCalculator.computeNextTriggerEpochMs(
                    nowEpochMs = nowEpochMs,
                    intervalDays = config.intervalDays,
                    hourOfDay = config.hourOfDay,
                    minute = config.minute,
                    anchorEpochMs = config.lastPhotoLoggedEpochMs
                )
                settingsStore.saveConfig(config.copy(nextTriggerEpochMs = recomputed))
                armAlarmAndWorkFallback(config.dogId, recomputed, nowEpochMs)
            } else if (triggerMs <= nowEpochMs) {
                if (handleReminderDue(config.dogId, nowEpochMs = nowEpochMs)) {
                    firedCount++
                }
            } else {
                // Re-arm AlarmManager in case One UI deep-sleep cleared pending alarms
                armAlarm(config.dogId, triggerMs)
            }
        }
        return firedCount
    }

    internal fun armAlarm(dogId: Long, triggerAtEpochMs: Long): AlarmDeliveryMode {
        val manager = alarmManager ?: return AlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
        val pendingIntent = buildAlarmPendingIntent(dogId)
        val preferExact = canScheduleExactAlarms()
        return if (preferExact) {
            try {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    pendingIntent
                )
                AlarmDeliveryMode.EXACT_ALLOW_WHILE_IDLE
            } catch (_: SecurityException) {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    pendingIntent
                )
                AlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
            }
        } else {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtEpochMs,
                pendingIntent
            )
            AlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
        }
    }

    private fun armAlarmAndWorkFallback(
        dogId: Long,
        triggerAtEpochMs: Long,
        nowEpochMs: Long
    ) {
        armAlarm(dogId, triggerAtEpochMs)
        scheduleDogFallbackWork(dogId = dogId, triggerAtEpochMs = triggerAtEpochMs, nowEpochMs = nowEpochMs)
    }

    private fun scheduleDogFallbackWork(
        dogId: Long,
        triggerAtEpochMs: Long,
        nowEpochMs: Long
    ) {
        val workManager = workManagerOrNull() ?: return
        // Give AlarmManager a 2-minute head start; WorkManager acts as resilient Doze/One UI catch-up.
        val delayMs = (triggerAtEpochMs - nowEpochMs + FALLBACK_WORK_GRACE_MS).coerceAtLeast(15_000L)
        val request = OneTimeWorkRequestBuilder<GrowthReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(
                Data.Builder()
                    .putLong(GrowthReminderWorker.KEY_DOG_ID, dogId)
                    .putString(GrowthReminderWorker.KEY_ACTION, GrowthReminderWorker.ACTION_FALLBACK_CHECK)
                    .build()
            )
            .addTag(WORK_TAG_REMINDERS)
            .build()

        workManager.enqueueUniqueWork(
            uniqueScheduledWorkName(dogId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun ensurePeriodicBackupWork() {
        val workManager = workManagerOrNull() ?: return
        val periodicRequest = PeriodicWorkRequestBuilder<GrowthReminderWorker>(
            PERIODIC_SWEEP_HOURS,
            TimeUnit.HOURS
        )
            .setInputData(
                Data.Builder()
                    .putString(GrowthReminderWorker.KEY_ACTION, GrowthReminderWorker.ACTION_PERIODIC_SWEEP)
                    .build()
            )
            .addTag(WORK_TAG_REMINDERS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicRequest
        )
    }

    private fun cancelAlarm(dogId: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(dogId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun cancelDogWork(dogId: Long) {
        val workManager = workManagerOrNull() ?: return
        workManager.cancelUniqueWork(uniqueScheduledWorkName(dogId))
        workManager.cancelUniqueWork(uniqueImmediateWorkName(dogId))
    }

    private fun cancelPeriodicBackupWork() {
        workManagerOrNull()?.cancelUniqueWork(PERIODIC_BACKUP_WORK_NAME)
    }

    private fun buildAlarmPendingIntent(dogId: Long): PendingIntent {
        val intent = GrowthReminderReceiver.createTriggerIntent(appContext, dogId)
        return PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE_BASE + (dogId.toInt() and 0x0FFF),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun workManagerOrNull(): WorkManager? {
        return try {
            if (WorkManager.isInitialized()) WorkManager.getInstance(appContext) else null
        } catch (_: Exception) {
            null
        }
    }

    companion object {
        const val WORK_TAG_REMINDERS = "packpulse_growth_reminders"
        const val PERIODIC_BACKUP_WORK_NAME = "packpulse_growth_reminder_periodic_sweep"

        private const val ALARM_REQUEST_CODE_BASE = 71_000
        private const val PERIODIC_SWEEP_HOURS = 12L
        private const val FALLBACK_WORK_GRACE_MS = 120_000L
        private const val DEDUPE_WINDOW_MS = 15 * 60_000L
        private const val PHOTO_GRACE_BEFORE_DUE_MS = 12 * 3_600_000L

        fun uniqueScheduledWorkName(dogId: Long): String = "packpulse_growth_reminder_due_$dogId"
        fun uniqueImmediateWorkName(dogId: Long): String = "packpulse_growth_reminder_now_$dogId"
    }
}
