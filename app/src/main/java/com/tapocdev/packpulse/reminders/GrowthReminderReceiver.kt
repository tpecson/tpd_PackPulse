package com.tapocdev.packpulse.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.tapocdev.packpulse.PackPulseApplication

class GrowthReminderReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        val dogId = intent.getLongExtra(EXTRA_DOG_ID, NO_DOG_ID)
        if (dogId == NO_DOG_ID) return

        val scheduler = (context.applicationContext as? PackPulseApplication)?.growthReminderScheduler
            ?: GrowthReminderScheduler(context, GrowthReminderSettingsStore(context))

        when (action) {
            ACTION_TRIGGER -> {
                scheduler.enqueueImmediateTriggerWork(dogId)
            }

            ACTION_SNOOZE -> {
                scheduler.snoozeReminder(dogId)
            }
        }
    }

    companion object {
        const val ACTION_TRIGGER = "com.tapocdev.packpulse.action.GROWTH_REMINDER_TRIGGER"
        const val ACTION_SNOOZE = "com.tapocdev.packpulse.action.GROWTH_REMINDER_SNOOZE"
        const val EXTRA_DOG_ID = "com.tapocdev.packpulse.extra.REMINDER_DOG_ID"
        private const val NO_DOG_ID = -1L

        fun createTriggerIntent(context: Context, dogId: Long): Intent {
            return Intent(context, GrowthReminderReceiver::class.java).apply {
                action = ACTION_TRIGGER
                data = Uri.parse("packpulse://growth-reminder/trigger/$dogId")
                putExtra(EXTRA_DOG_ID, dogId)
            }
        }

        fun createSnoozeIntent(context: Context, dogId: Long): Intent {
            return Intent(context, GrowthReminderReceiver::class.java).apply {
                action = ACTION_SNOOZE
                data = Uri.parse("packpulse://growth-reminder/snooze/$dogId")
                putExtra(EXTRA_DOG_ID, dogId)
            }
        }
    }
}
