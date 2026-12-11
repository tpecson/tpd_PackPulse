package com.tapocdev.packpulse

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapocdev.packpulse.ui.PackPulseApp
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryViewModel
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel
import com.tapocdev.packpulse.ui.viewmodel.TodayViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PackPulseApplication
        applyDogExtraIfPresent(intent, app)

        setContent {
            PackPulseTheme {
                val todayViewModel: TodayViewModel = viewModel(
                    factory = TodayViewModel.Factory(
                        repository = app.repository,
                        selectedDogStore = app.selectedDogStore,
                        reminderSettingsStore = app.growthReminderSettingsStore
                    )
                )
                val profileViewModel: DogProfileViewModel = viewModel(
                    factory = DogProfileViewModel.Factory(
                        repository = app.repository,
                        selectedDogStore = app.selectedDogStore,
                        appSettingsStore = app.appSettingsStore,
                        reminderScheduler = app.growthReminderScheduler,
                        medicationReminderScheduler = app.medicationReminderScheduler
                    )
                )
                val historyViewModel: DogHistoryViewModel = viewModel(
                    factory = DogHistoryViewModel.Factory(
                        repository = app.repository,
                        selectedDogStore = app.selectedDogStore,
                        reminderScheduler = app.growthReminderScheduler
                    )
                )
                PackPulseApp(
                    todayViewModel = todayViewModel,
                    profileViewModel = profileViewModel,
                    historyViewModel = historyViewModel,
                    prescriptionTranscriber = app.prescriptionTranscriber,
                    medicalRecordAiParser = app.medicalRecordAiParser,
                    medicationAiSummaryService = app.medicationAiSummaryService,
                    aiApiConfigStore = app.aiApiConfigStore,
                    onOpenExactAlarmSettings = {
                        startActivity(app.growthReminderScheduler.createExactAlarmSettingsIntent())
                    }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyDogExtraIfPresent(intent, application as PackPulseApplication)
    }

    private fun applyDogExtraIfPresent(intent: Intent?, app: PackPulseApplication) {
        val dogId = intent?.getLongExtra(EXTRA_DOG_ID, NO_DOG_ID) ?: NO_DOG_ID
        if (dogId != NO_DOG_ID) {
            app.selectedDogStore.selectDog(dogId)
        }
    }

    companion object {
        const val EXTRA_DOG_ID = "com.tapocdev.packpulse.extra.MAIN_DOG_ID"
        private const val NO_DOG_ID = -1L

        fun createIntent(context: Context, dogId: Long? = null): Intent {
            return Intent(context, MainActivity::class.java).apply {
                if (dogId != null) {
                    data = Uri.parse("packpulse://main/$dogId")
                    putExtra(EXTRA_DOG_ID, dogId)
                }
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
        }
    }
}
