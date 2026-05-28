package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.MusicViewModel
import com.example.ui.screens.MusicPlayerScreen
import com.example.ui.theme.MyApplicationTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Setup System UI Edge-to-Edge full screen draw
        enableEdgeToEdge()
        
        setContent {
            MyApplicationTheme {
                // Initialize modern Viewmodel safely
                val musicViewModel: MusicViewModel = viewModel(
                    factory = MusicViewModel.Factory(application)
                )

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    MusicPlayerScreen(
                        viewModel = musicViewModel,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
    }
}
