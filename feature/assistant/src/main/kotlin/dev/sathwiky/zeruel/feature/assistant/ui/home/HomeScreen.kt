package dev.sathwiky.zeruel.feature.assistant.ui.home

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sathwiky.zeruel.feature.actions.service.ZeruelAccessibilityService

@Composable
fun HomeScreen(viewModel: HomeViewModel = hiltViewModel()) {
    val activityCount by viewModel.activityCount.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
    ) {
        Text("Zeruel", style = MaterialTheme.typography.displaySmall)
        Text(
            "Your fully on-device assistant.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(24.dp))

        AccessibilityBanner()

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Actions recorded", style = MaterialTheme.typography.labelLarge)
                Text("$activityCount", style = MaterialTheme.typography.displaySmall)
                Text(
                    "in the tamper-evident trust ledger",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Setup", style = MaterialTheme.typography.labelLarge)
                Spacer(Modifier.height(8.dp))
                Text(
                    "Voice model: " + if (status.voiceModel) "✓ ready" else "import in Settings",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Memory model: " + if (status.memoryModel) "✓ ready" else "keyword search only",
                    style = MaterialTheme.typography.bodyMedium,
                )
                Text(
                    "Indexed memory items: ${status.memoryItems}",
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
        Spacer(Modifier.height(24.dp))

        Text("Skills", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        if (viewModel.skills.isEmpty()) {
            Text("No skills registered yet.", style = MaterialTheme.typography.bodyMedium)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                viewModel.skills.forEach { skill ->
                    Text("•  $skill", style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Spacer(Modifier.height(24.dp))
        Text(
            "Everything runs locally — no cloud, no account. Connect Claude Code over your LAN " +
                "from the Settings tab (MCP server).",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * First-run gate: until the accessibility service is enabled, Zeruel can't drive apps like WhatsApp.
 * Shows a one-tap prompt to the system Accessibility screen and disappears once enabled (re-checked
 * every time the screen resumes, so it clears the moment the user returns from Settings).
 */
@Composable
private fun AccessibilityBanner() {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var enabled by remember { mutableStateOf(isAccessibilityEnabled(context)) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) enabled = isAccessibilityEnabled(context)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    if (enabled) return

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
    ) {
        Column(Modifier.padding(20.dp)) {
            Text(
                "Action automation is off",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                "Zeruel can't open or control apps like WhatsApp until you turn on its accessibility " +
                    "service. It's a one-time switch — Android won't let apps enable it for you.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                runCatching { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            }) { Text("Enable accessibility") }
        }
    }
    Spacer(Modifier.height(16.dp))
}

/** True when Zeruel's accessibility service is listed in the system's enabled-services setting. */
private fun isAccessibilityEnabled(context: android.content.Context): Boolean {
    val enabledServices = Settings.Secure.getString(
        context.contentResolver,
        Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
    ) ?: return false
    // Match by class FQN so it holds across the .debug applicationId suffix.
    return enabledServices.contains(ZeruelAccessibilityService::class.java.name, ignoreCase = true)
}
