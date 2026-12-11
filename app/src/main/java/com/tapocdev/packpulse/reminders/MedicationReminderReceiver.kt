package com.tapocdev.packpulse.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tapocdev.packpulse.PackPulseApplication

class MedicationReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val medicationId = intent.getLongExtra(EXTRA_MEDICATION_ID, NO_MEDICATION_ID)
        if (medicationId == NO_MEDICATION_ID) return

        val scheduler = (context.applicationContext as? PackPulseApplication)?.medicationReminderScheduler
            ?: MedicationReminderScheduler(context)

        when (action) {
            ACTION_TRIGGER -> scheduler.enqueueImmediateTriggerWork(medicationId)
            ACTION_SNOOZE -> scheduler.enqueueSnoozeWork(medicationId)
            ACTION_MARK_GIVEN -> scheduler.enqueueMarkGivenWork(medicationId)
        }
    }

    companion object {
        const val ACTION_TRIGGER = "com.tapocdev.packpulse.action.MEDICATION_REMINDER_TRIGGER"
        const val ACTION_SNOOZE = "com.tapocdev.packpulse.action.MEDICATION_REMINDER_SNOOZE"
        const val ACTION_MARK_GIVEN = "com.tapocdev.packpulse.action.MEDICATION_REMINDER_MARK_GIVEN"
        const val EXTRA_MEDICATION_ID = "com.tapocdev.packpulse.extra.MEDICATION_ID"
        private const val NO_MEDICATION_ID = -1L

        fun createTriggerIntent(context: Context, medicationId: Long): Intent {
            return Intent(context, MedicationReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER
                data = Uri.parse("packpulse://medication-reminder/trigger/$medicationId")
                putExtra(EXTRA_MEDICATION_ID, medicationId)
            }
        }

        fun createSnoozeIntent(context: Context, medicationId: Long): Intent {
            return Intent(context, MedicationReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE
                data = Uri.parse("packpulse://medication-reminder/snooze/$medicationId")
                putExtra(EXTRA_MEDICATION_ID, medicationId)
            }
        }

        fun createMarkGivenIntent(context: Context, medicationId: Long): Intent {
            return Intent(context, MedicationReminderReceiver::class.java).apply {
                action = ACTION_MARK_GIVEN
                data = Uri.parse("packpulse://medication-reminder/mark-given/$medicationId")
                putExtra(EXTRA_MEDICATION_ID, medicationId)
            }
        }
    }
}
