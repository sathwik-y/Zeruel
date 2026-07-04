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
import dev.sathwiky.zeruel.app.provision.BundledModelInstaller
import dev.sathwiky.zeruel.core.designsystem.theme.ZeruelTheme
import dev.sathwiky.zeruel.feature.assistant.ui.ZeruelApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var modelInstaller: BundledModelInstaller

    // App-lifetime scope: indexing must outlive this Activity so rotation/recreation can't cancel a
    // half-finished first index (which the completion flag would then never re-run).
    @Inject lateinit var appScope: CoroutineScope

    // Index SMS as soon as access is granted; other denials just degrade the matching feature.
    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
            if (result[Manifest.permission.READ_SMS] == true) {
                appScope.launch { modelInstaller.maybeIndexMemory() }
            }
        }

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
