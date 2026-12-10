package com.tapocdev.packpulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapocdev.packpulse.ui.PackPulseApp
import com.tapocdev.packpulse.ui.theme.PackPulseTheme
import com.tapocdev.packpulse.ui.viewmodel.DogHistoryViewModel
import com.tapocdev.packpulse.ui.viewmodel.DogProfileViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PackPulseApplication

        setContent {
            PackPulseTheme {
                val profileViewModel: DogProfileViewModel = viewModel(
                    factory = DogProfileViewModel.Factory(app.repository, app.selectedDogStore)
                )
                val historyViewModel: DogHistoryViewModel = viewModel(
                    factory = DogHistoryViewModel.Factory(app.repository, app.selectedDogStore)
                )
                PackPulseApp(
                    profileViewModel = profileViewModel,
                    historyViewModel = historyViewModel
                )
            }
        }
    }
}
