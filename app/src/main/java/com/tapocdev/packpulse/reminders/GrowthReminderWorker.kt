package com.tapocdev.packpulse.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tapocdev.packpulse.PackPulseApplication

class GrowthReminderWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val scheduler = resolveScheduler(applicationContext)
        val action = inputData.getString(KEY_ACTION) ?: ACTION_PERIODIC_SWEEP
        val dogId = inputData.getLong(KEY_DOG_ID, NO_DOG_ID)

        return when (action) {
            ACTION_TRIGGER -> {
                if (dogId != NO_DOG_ID) {
                    scheduler.handleReminderDue(dogId = dogId)
                }
                Result.success()
            }

            ACTION_FALLBACK_CHECK -> {
                if (dogId != NO_DOG_ID) {
                    val config = scheduler.settingsStore.getConfig(dogId)
                    val now = System.currentTimeMillis()
                    if (config.enabled && config.nextTriggerEpochMs != null && config.nextTriggerEpochMs <= now) {
                        scheduler.handleReminderDue(dogId = dogId, nowEpochMs = now)
                    }
                }
                Result.success()
            }

            ACTION_SNOOZE -> {
                if (dogId != NO_DOG_ID) {
                    scheduler.snoozeReminder(dogId = dogId)
                }
                Result.success()
            }

            else -> {
                scheduler.checkAndFireOverdueReminders()
                Result.success()
            }
        }
    }

    private fun resolveScheduler(context: Context): GrowthReminderScheduler {
        val app = context.applicationContext as? PackPulseApplication
        return app?.growthReminderScheduler
            ?: GrowthReminderScheduler(context, GrowthReminderSettingsStore(context))
    }

    companion object {
        const val KEY_DOG_ID = "dog_id"
        const val KEY_ACTION = "reminder_action"

        const val ACTION_TRIGGER = "trigger"
        const val ACTION_FALLBACK_CHECK = "fallback_check"
        const val ACTION_PERIODIC_SWEEP = "periodic_sweep"
        const val ACTION_SNOOZE = "snooze"

        private const val NO_DOG_ID = -1L
    }
}
