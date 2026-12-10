package com.tapocdev.packpulse

import android.app.Application
import com.tapocdev.packpulse.data.ai.AiApiConfigStore
import com.tapocdev.packpulse.data.ai.GeminiPrescriptionTranscriber
import com.tapocdev.packpulse.data.ai.PrescriptionTranscriber
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.repository.PackPulseRepository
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

    val repository: PackPulseRepository by lazy {
        PackPulseRepository(
            database = database,
            onDataChanged = {
                widgetRefreshScope.launch {
                    PackPulseWidgetUpdater.refreshAll(this@PackPulseApplication)
                }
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
}
