package com.example.periodtracker

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.periodtracker.ui.PeriodTrackerApp
import com.example.periodtracker.ui.PeriodTrackerViewModel
import com.example.periodtracker.ui.PeriodTrackerViewModelFactory
import com.example.periodtracker.ui.theme.PeriodTrackerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PeriodTrackerTheme {
                val viewModel: PeriodTrackerViewModel = viewModel(
                    factory = PeriodTrackerViewModelFactory(applicationContext)
                )
                PeriodTrackerApp(viewModel = viewModel)
            }
        }
    }
}
