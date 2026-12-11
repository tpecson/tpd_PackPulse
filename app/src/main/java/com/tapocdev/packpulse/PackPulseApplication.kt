package com.tapocdev.packpulse

import android.app.Application
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.ai.GeminiPrescriptionTranscriber
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryProvider
import com.tapocdev.packpulse.data.ai.MedicationAiSummaryRepositoryService
import com.tapocdev.packpulse.data.ai.PrescriptionTranscriber
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.medical.GeminiMedicalRecordAiParser
import com.tapocdev.packpulse.data.medical.MedicalRecordAiParser
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.data.settings.AppSettingsStore
import com.tapocdev.packpulse.reminders.GrowthReminderNotificationManager
import com.tapocdev.packpulse.reminders.GrowthReminderScheduler
import com.tapocdev.packpulse.reminders.GrowthReminderSettingsStore
import com.tapocdev.packpulse.reminders.MedicationReminderNotificationManager
import com.tapocdev.packpulse.reminders.MedicationReminderScheduler
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore
import com.tapocdev.packpulse.widget.PackPulseWidgetUpdater
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class PackPulseApplication : Application() {
    private val widgetRefreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: PackPulseDatabase by lazy {
        PackPulseDatabase.getInstance(this)
    }

    val appSettingsStore: AppSettingsStore by lazy {
        AppSettingsStore(this)
    }

    val growthReminderSettingsStore: GrowthReminderSettingsStore by lazy {
        GrowthReminderSettingsStore(this)
    }

    val growthReminderScheduler: GrowthReminderScheduler by lazy {
        GrowthReminderScheduler(
            context = this,
            settingsStore = growthReminderSettingsStore,
            databaseProvider = { database }
        )
    }

    val medicationReminderScheduler: MedicationReminderScheduler by lazy {
        MedicationReminderScheduler(
            context = this,
            databaseProvider = { database }
        )
    }

    val repository: PackPulseRepository by lazy {
        PackPulseRepository(
            database = database,
            onDataChanged = {
                widgetRefreshScope.launch {
                    PackPulseWidgetUpdater.refreshAll(this@PackPulseApplication)
                }
            },
            onGrowthPhotoAdded = { dogId, timestampEpochMs ->
                growthReminderScheduler.onGrowthPhotoLogged(dogId, timestampEpochMs)
            }
        )
    }

    val selectedDogStore: SelectedDogStore by lazy {
        SelectedDogStore()
    }

    val aiApiConfigStore: AiApiConfigStore by lazy {
        AiApiConfigStore(this)
    }

    val prescriptionTranscriber: PrescriptionTranscriber by lazy {
        GeminiPrescriptionTranscriber(aiApiConfigStore)
    }

    val medicalRecordAiParser: MedicalRecordAiParser by lazy {
        GeminiMedicalRecordAiParser(aiApiConfigStore)
    }

    val medicationAiSummaryService: MedicationAiSummaryProvider by lazy {
        MedicationAiSummaryRepositoryService(
            repository = repository,
            configStore = aiApiConfigStore
        )
    }

    override fun onCreate() {
        super.onCreate()
        GrowthReminderNotificationManager.ensureNotificationChannel(this)
        MedicationReminderNotificationManager.ensureNotificationChannels(this)
        growthReminderScheduler.rescheduleAllEnabledReminders()
        widgetRefreshScope.launch {
            medicationReminderScheduler.rescheduleAllEnabledReminders()
        }
    }
}
