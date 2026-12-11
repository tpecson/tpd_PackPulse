package com.tapocdev.packpulse.reminders

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.tapocdev.packpulse.PackPulseApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GrowthReminderBootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent?) {
        val action = intent?.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) {
            val app = context.applicationContext as? PackPulseApplication
            val growthScheduler = app?.growthReminderScheduler
                ?: GrowthReminderScheduler(context, GrowthReminderSettingsStore(context))
            growthScheduler.rescheduleAllEnabledReminders()

            val medScheduler = app?.medicationReminderScheduler
                ?: MedicationReminderScheduler(context)
            val pendingResult = goAsync()
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                try {
                    medScheduler.rescheduleAllEnabledReminders()
                } finally {
                    pendingResult.finish()
                }
            }
        }
    }
}
