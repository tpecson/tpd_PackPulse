package com.tapocdev.packpulse

import android.app.Application
import com.tapocdev.packpulse.data.local.PackPulseDatabase
import com.tapocdev.packpulse.data.repository.PackPulseRepository
import com.tapocdev.packpulse.ui.viewmodel.SelectedDogStore

class PackPulseApplication : Application() {
    val database: PackPulseDatabase by lazy {
        PackPulseDatabase.getInstance(this)
    }

    val repository: PackPulseRepository by lazy {
        PackPulseRepository(database)
    }

    val selectedDogStore: SelectedDogStore by lazy {
        SelectedDogStore()
    }
}
