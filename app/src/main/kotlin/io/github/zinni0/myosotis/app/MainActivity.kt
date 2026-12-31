package io.github.zinni0.myosotis.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import io.github.zinni0.myosotis.app.ui.MyosotisScreen

class MainActivity : ComponentActivity() {
    private val viewModel by viewModels<MainViewModel>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val state by viewModel.model.state.collectAsState()
            MaterialTheme {
                MyosotisScreen(state, viewModel.model)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.model.refresh()
    }
}
