package com.tapocdev.packpulse

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.tapocdev.packpulse.ui.PackPulseApp
import com.tapocdev.packpulse.ui.PackPulseViewModel
import com.tapocdev.packpulse.ui.theme.PackPulseTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val app = application as PackPulseApplication

        setContent {
            PackPulseTheme {
                val viewModel: PackPulseViewModel = viewModel(
                    factory = PackPulseViewModel.Factory(app.repository)
                )
                PackPulseApp(viewModel = viewModel)
            }
        }
    }
}
