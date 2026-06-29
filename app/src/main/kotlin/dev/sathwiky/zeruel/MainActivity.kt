package dev.sathwiky.zeruel

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import dagger.hilt.android.AndroidEntryPoint
import dev.sathwiky.zeruel.core.designsystem.theme.ZeruelTheme
import dev.sathwiky.zeruel.feature.assistant.ui.ZeruelApp

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            ZeruelTheme {
                ZeruelApp()
            }
        }
    }
}
