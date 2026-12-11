package com.tapocdev.packpulse.reminders

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.content.edit
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.tapocdev.packpulse.MainActivity
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.local.entity.MedicationDoseLog
import com.tapocdev.packpulse.data.local.entity.MedicationSchedule
import com.tapocdev.packpulse.widget.PackPulseWidgetUpdater
import java.time.ZoneId
import java.util.concurrent.TimeUnit

enum class MedicationAlarmDeliveryMode {
    ALARM_CLOCK,
    EXACT_ALLOW_WHILE_IDLE,
    INEXACT_ALLOW_WHILE_IDLE
}

class MedicationReminderScheduler(
    private val context: Context,
    private val databaseProvider: () -> PackPulseDatabase = { PackPulseDatabase.getInstance(context) },
    private val onWidgetRefreshRequested: suspend () -> Unit = {
        PackPulseWidgetUpdater.refreshAll(context.applicationContext)
    }
) {
    private val appContext = context.applicationContext
    private val prefs by lazy {
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }
    private val alarmManager: AlarmManager?
        get() = appContext.getSystemService(AlarmManager::class.java)

    fun canScheduleExactAlarms(): Boolean {
        return alarmManager?.canScheduleExactAlarms() == true
    }

    fun scheduleOrCancelForMedication(
        schedule: MedicationSchedule,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Long? {
        if (schedule.id <= 0L || !schedule.hasActiveReminderSchedule()) {
            if (schedule.id > 0L) {
                cancelForMedication(schedule.id)
            }
            return null
        }

        val nextTriggerMs = MedicationReminderScheduleCalculator.computeNextTriggerEpochMs(
            schedule = schedule,
            nowEpochMs = nowEpochMs,
            zoneId = zoneId
        ) ?: run {
            cancelForMedication(schedule.id)
            return null
        }

        MedicationReminderNotificationManager.ensureNotificationChannels(appContext)
        armAlarm(
            medicationId = schedule.id,
            dogId = schedule.dogId,
            triggerAtEpochMs = nextTriggerMs,
            useAlarmClock = schedule.reminderAlarmEnabled
        )
        scheduleFallbackWork(
            medicationId = schedule.id,
            triggerAtEpochMs = nextTriggerMs,
            nowEpochMs = nowEpochMs
        )
        ensurePeriodicBackupWork()
        return nextTriggerMs
    }

    fun cancelForMedication(medicationId: Long) {
        if (medicationId <= 0L) return
        cancelAlarm(medicationId)
        cancelMedicationWork(medicationId)
        MedicationReminderNotificationManager.cancelMedicationNotification(appContext, medicationId)
        clearLastNotified(medicationId)
    }

    suspend fun snoozeMedication(
        medicationId: Long,
        snoozeMinutes: Long = DEFAULT_SNOOZE_MINUTES,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Long? {
        MedicationReminderNotificationManager.cancelMedicationNotification(appContext, medicationId)
        val schedule = databaseProvider().medicationScheduleDao().getById(medicationId) ?: return null
        if (!schedule.hasActiveReminderSchedule()) return null

        val triggerAtMs = nowEpochMs + snoozeMinutes.coerceAtLeast(1L) * 60_000L
        clearLastNotified(medicationId)
        armAlarm(
            medicationId = schedule.id,
            dogId = schedule.dogId,
            triggerAtEpochMs = triggerAtMs,
            useAlarmClock = schedule.reminderAlarmEnabled
        )
        scheduleFallbackWork(
            medicationId = schedule.id,
            triggerAtEpochMs = triggerAtMs,
            nowEpochMs = nowEpochMs
        )
        return triggerAtMs
    }

    suspend fun markMedicationGivenFromNotification(
        medicationId: Long,
        nowEpochMs: Long = System.currentTimeMillis()
    ): Boolean {
        MedicationReminderNotificationManager.cancelMedicationNotification(appContext, medicationId)
        val db = databaseProvider()
        val schedule = db.medicationScheduleDao().getById(medicationId) ?: return false
        db.medicationDoseLogDao().insert(
            MedicationDoseLog(
                medicationId = schedule.id,
                dogId = schedule.dogId,
                timestampEpochMs = nowEpochMs
            )
        )
        runCatching { onWidgetRefreshRequested() }
        if (schedule.hasActiveReminderSchedule()) {
            scheduleOrCancelForMedication(schedule, nowEpochMs = nowEpochMs)
        }
        return true
    }

    suspend fun handleReminderDue(
        medicationId: Long,
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Boolean {
        val db = databaseProvider()
        val schedule = db.medicationScheduleDao().getById(medicationId)
        if (schedule == null || !schedule.hasActiveReminderSchedule()) {
            cancelForMedication(medicationId)
            return false
        }

        val lastNotified = getLastNotifiedEpochMs(medicationId)
        val recentlyNotified = lastNotified != null && (nowEpochMs - lastNotified) < DEDUPE_WINDOW_MS

        val dogName = runCatching {
            db.dogProfileDao().getById(schedule.dogId)?.name
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: "your dog"

        val notified = if (!recentlyNotified) {
            MedicationReminderNotificationManager.showMedicationReminderNotification(
                context = appContext,
                schedule = schedule,
                dogName = dogName
            ).also { shown ->
                if (shown) {
                    setLastNotifiedEpochMs(medicationId, nowEpochMs)
                }
            }
        } else {
            false
        }

        scheduleOrCancelForMedication(
            schedule = schedule,
            nowEpochMs = nowEpochMs + 1_000L,
            zoneId = zoneId
        )
        return notified
    }

    suspend fun rescheduleAllEnabledReminders(
        nowEpochMs: Long = System.currentTimeMillis(),
        zoneId: ZoneId = ZoneId.systemDefault()
    ): Int {
        val enabled = runCatching {
            databaseProvider().medicationScheduleDao().getReminderEnabledSchedules()
        }.getOrDefault(emptyList())

        val activeScheduled = enabled.filter { it.hasActiveReminderSchedule() }
        if (activeScheduled.isEmpty()) {
            cancelPeriodicBackupWork()
            return 0
        }

        MedicationReminderNotificationManager.ensureNotificationChannels(appContext)
        var scheduledCount = 0
        activeScheduled.forEach { schedule ->
            if (scheduleOrCancelForMedication(schedule, nowEpochMs = nowEpochMs, zoneId = zoneId) != null) {
                scheduledCount++
            }
        }
        return scheduledCount
    }

    fun enqueueImmediateTriggerWork(medicationId: Long) {
        enqueueMedicationActionWork(
            medicationId = medicationId,
            action = MedicationReminderWorker.ACTION_TRIGGER,
            workName = uniqueImmediateWorkName(medicationId)
        )
    }

    fun enqueueSnoozeWork(medicationId: Long) {
        enqueueMedicationActionWork(
            medicationId = medicationId,
            action = MedicationReminderWorker.ACTION_SNOOZE,
            workName = "packpulse_med_reminder_snooze_$medicationId"
        )
    }

    fun enqueueMarkGivenWork(medicationId: Long) {
        enqueueMedicationActionWork(
            medicationId = medicationId,
            action = MedicationReminderWorker.ACTION_MARK_GIVEN,
            workName = "packpulse_med_reminder_given_$medicationId"
        )
    }

    internal fun armAlarm(
        medicationId: Long,
        dogId: Long,
        triggerAtEpochMs: Long,
        useAlarmClock: Boolean
    ): MedicationAlarmDeliveryMode {
        val manager = alarmManager ?: return MedicationAlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
        val triggerIntent = buildAlarmPendingIntent(medicationId)
        val canExact = canScheduleExactAlarms()

        if (useAlarmClock && canExact) {
            return try {
                val showIntent = PendingIntent.getActivity(
                    appContext,
                    SHOW_INTENT_REQUEST_CODE_BASE + (medicationId.toInt() and 0x0FFF),
                    MainActivity.createIntent(appContext, dogId),
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                manager.setAlarmClock(
                    AlarmManager.AlarmClockInfo(triggerAtEpochMs, showIntent),
                    triggerIntent
                )
                MedicationAlarmDeliveryMode.ALARM_CLOCK
            } catch (_: SecurityException) {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    triggerIntent
                )
                MedicationAlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
            }
        }

        return if (canExact) {
            try {
                manager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    triggerIntent
                )
                MedicationAlarmDeliveryMode.EXACT_ALLOW_WHILE_IDLE
            } catch (_: SecurityException) {
                manager.setAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtEpochMs,
                    triggerIntent
                )
                MedicationAlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
            }
        } else {
            manager.setAndAllowWhileIdle(
                AlarmManager.RTC_WAKEUP,
                triggerAtEpochMs,
                triggerIntent
            )
            MedicationAlarmDeliveryMode.INEXACT_ALLOW_WHILE_IDLE
        }
    }

    private fun enqueueMedicationActionWork(
        medicationId: Long,
        action: String,
        workName: String
    ) {
        val workManager = workManagerOrNull() ?: return
        val request = OneTimeWorkRequestBuilder<MedicationReminderWorker>()
            .setInputData(
                Data.Builder()
                    .putLong(MedicationReminderWorker.KEY_MEDICATION_ID, medicationId)
                    .putString(MedicationReminderWorker.KEY_ACTION, action)
                    .build()
            )
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .addTag(WORK_TAG_MEDICATION_REMINDERS)
            .build()
        workManager.enqueueUniqueWork(
            workName,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun scheduleFallbackWork(
        medicationId: Long,
        triggerAtEpochMs: Long,
        nowEpochMs: Long
    ) {
        val workManager = workManagerOrNull() ?: return
        val delayMs = (triggerAtEpochMs - nowEpochMs + FALLBACK_WORK_GRACE_MS).coerceAtLeast(15_000L)
        val request = OneTimeWorkRequestBuilder<MedicationReminderWorker>()
            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
            .setInputData(
                Data.Builder()
                    .putLong(MedicationReminderWorker.KEY_MEDICATION_ID, medicationId)
                    .putString(MedicationReminderWorker.KEY_ACTION, MedicationReminderWorker.ACTION_FALLBACK_CHECK)
                    .build()
            )
            .addTag(WORK_TAG_MEDICATION_REMINDERS)
            .build()

        workManager.enqueueUniqueWork(
            uniqueScheduledWorkName(medicationId),
            ExistingWorkPolicy.REPLACE,
            request
        )
    }

    private fun ensurePeriodicBackupWork() {
        val workManager = workManagerOrNull() ?: return
        val periodicRequest = PeriodicWorkRequestBuilder<MedicationReminderWorker>(
            PERIODIC_SWEEP_HOURS,
            TimeUnit.HOURS
        )
            .setInputData(
                Data.Builder()
                    .putString(MedicationReminderWorker.KEY_ACTION, MedicationReminderWorker.ACTION_PERIODIC_SWEEP)
                    .build()
            )
            .addTag(WORK_TAG_MEDICATION_REMINDERS)
            .build()

        workManager.enqueueUniquePeriodicWork(
            PERIODIC_BACKUP_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            periodicRequest
        )
    }

    private fun cancelAlarm(medicationId: Long) {
        val manager = alarmManager ?: return
        val pendingIntent = buildAlarmPendingIntent(medicationId)
        manager.cancel(pendingIntent)
        pendingIntent.cancel()
    }

    private fun cancelMedicationWork(medicationId: Long) {
        val workManager = workManagerOrNull() ?: return
        workManager.cancelUniqueWork(uniqueScheduledWorkName(medicationId))
        workManager.cancelUniqueWork(uniqueImmediateWorkName(medicationId))
    }

    private fun cancelPeriodicBackupWork() {
        workManagerOrNull()?.cancelUniqueWork(PERIODIC_BACKUP_WORK_NAME)
    }

    private fun buildAlarmPendingIntent(medicationId: Long): PendingIntent {
        val intent = MedicationReminderReceiver.createTriggerIntent(appContext, medicationId)
        return PendingIntent.getBroadcast(
            appContext,
            ALARM_REQUEST_CODE_BASE + (medicationId.toInt() and 0x0FFF),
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

    private fun getLastNotifiedEpochMs(medicationId: Long): Long? {
        val key = "$KEY_LAST_NOTIFIED_PREFIX$medicationId"
        return if (prefs.contains(key)) prefs.getLong(key, 0L) else null
    }

    private fun setLastNotifiedEpochMs(medicationId: Long, epochMs: Long) {
        prefs.edit { putLong("$KEY_LAST_NOTIFIED_PREFIX$medicationId", epochMs) }
    }

    private fun clearLastNotified(medicationId: Long) {
        prefs.edit { remove("$KEY_LAST_NOTIFIED_PREFIX$medicationId") }
    }

    companion object {
        const val WORK_TAG_MEDICATION_REMINDERS = "packpulse_medication_reminders"
        const val PERIODIC_BACKUP_WORK_NAME = "packpulse_medication_reminder_periodic_sweep"

        private const val PREFS_NAME = "packpulse_medication_reminder_state"
        private const val KEY_LAST_NOTIFIED_PREFIX = "last_notified_"
        private const val ALARM_REQUEST_CODE_BASE = 95_000
        private const val SHOW_INTENT_REQUEST_CODE_BASE = 99_000
        private const val PERIODIC_SWEEP_HOURS = 12L
        private const val FALLBACK_WORK_GRACE_MS = 120_000L
        private const val DEDUPE_WINDOW_MS = 10 * 60_000L
        private const val DEFAULT_SNOOZE_MINUTES = 15L

        fun uniqueScheduledWorkName(medicationId: Long): String =
            "packpulse_medication_reminder_due_$medicationId"

        fun uniqueImmediateWorkName(medicationId: Long): String =
            "packpulse_medication_reminder_now_$medicationId"
    }
}
