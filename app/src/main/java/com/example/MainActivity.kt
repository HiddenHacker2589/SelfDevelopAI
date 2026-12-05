package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.sa4c.Sa4cApplication
import com.example.sa4c.ui.Sa4cApp
import com.example.sa4c.ui.Sa4cViewModel
import com.example.ui.theme.Sa4cTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as Sa4cApplication
        setContent {
            val vm: Sa4cViewModel = viewModel(
                factory = Sa4cViewModel.factory(app.coreEngine)
            )
            val darkTheme by vm.darkTheme.collectAsStateWithLifecycle()
            Sa4cTheme(darkTheme = darkTheme) {
                Sa4cApp(
                    viewModel = vm,
                    darkTheme = darkTheme,
                    onToggleTheme = vm::toggleDarkTheme
                )
            }
        }
    }
}
