package com.ori.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.ori.app.ui.OriAppShell
import com.ori.app.ui.OriViewModel
import com.ori.app.ui.theme.OriTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OriTheme {
                val oriViewModel: OriViewModel = viewModel()
                OriAppShell(viewModel = oriViewModel)
            }
        }
    }
}
