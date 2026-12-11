package com.tapocdev.packpulse.reminders

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.tapocdev.packpulse.PackPulseApplication

class MedicationReminderWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val scheduler = (applicationContext as? PackPulseApplication)?.medicationReminderScheduler
            ?: MedicationReminderScheduler(applicationContext)

        val action = inputData.getString(KEY_ACTION) ?: ACTION_FALLBACK_CHECK
        val medicationId = inputData.getLong(KEY_MEDICATION_ID, NO_MEDICATION_ID)

        return try {
            when (action) {
                ACTION_TRIGGER -> {
                    if (medicationId != NO_MEDICATION_ID) {
                        scheduler.handleReminderDue(medicationId)
                    }
                }

                ACTION_FALLBACK_CHECK -> {
                    if (medicationId != NO_MEDICATION_ID) {
                        scheduler.handleReminderDue(medicationId)
                    } else {
                        scheduler.rescheduleAllEnabledReminders()
                    }
                }

                ACTION_SNOOZE -> {
                    if (medicationId != NO_MEDICATION_ID) {
                        scheduler.snoozeMedication(medicationId)
                    }
                }

                ACTION_MARK_GIVEN -> {
                    if (medicationId != NO_MEDICATION_ID) {
                        scheduler.markMedicationGivenFromNotification(medicationId)
                    }
                }

                ACTION_PERIODIC_SWEEP -> {
                    scheduler.rescheduleAllEnabledReminders()
                }
            }
            Result.success()
        } catch (_: Exception) {
            Result.retry()
        }
    }

    companion object {
        const val KEY_MEDICATION_ID = "medication_id"
        const val KEY_ACTION = "action"

        const val ACTION_TRIGGER = "trigger"
        const val ACTION_FALLBACK_CHECK = "fallback_check"
        const val ACTION_SNOOZE = "snooze"
        const val ACTION_MARK_GIVEN = "mark_given"
        const val ACTION_PERIODIC_SWEEP = "periodic_sweep"

        private const val NO_MEDICATION_ID = -1L
    }
}
