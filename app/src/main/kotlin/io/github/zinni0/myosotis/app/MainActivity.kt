package io.github.zinni0.myosotis.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import io.github.zinni0.myosotis.core.AppInfo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyosotisApp()
        }
    }
}

@Composable
private fun MyosotisApp() {
    MaterialTheme {
        StartScreen()
    }
}

@Preview(showBackground = true)
@Composable
private fun MyosotisAppPreview() {
    MyosotisApp()
}

@Composable
private fun StartScreen() {
    Scaffold { padding ->
        Text(text = startText(), modifier = Modifier.padding(padding))
    }
}

internal fun startText(): String = "${AppInfo.NAME} ist bereit."
