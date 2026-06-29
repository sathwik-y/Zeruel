package dev.sathwiky.zeruel

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import dev.sathwiky.zeruel.core.designsystem.theme.ZeruelTheme
import dev.sathwiky.zeruel.feature.assistant.ui.ZeruelApp

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    // Results are ignored: every feature degrades gracefully if its permission is denied.
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestRuntimePermissions()
        setContent {
            ZeruelTheme {
                ZeruelApp()
            }
        }
    }

    private fun requestRuntimePermissions() {
        val wanted = listOf(
            Manifest.permission.RECORD_AUDIO,
            Manifest.permission.READ_SMS,
            Manifest.permission.POST_NOTIFICATIONS,
        )
        val missing = wanted.filter {
            ContextCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) permissionLauncher.launch(missing.toTypedArray())
    }
}
