package dev.sathwiky.zeruel.feature.assistant.ui.settings

import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.sathwiky.zeruel.core.model.MemorySource

@Composable
fun SettingsScreen(viewModel: SettingsViewModel = hiltViewModel()) {
    val clientNames by viewModel.clientNames.collectAsStateWithLifecycle()
    val lastKey by viewModel.lastKey.collectAsStateWithLifecycle()
    val models by viewModel.models.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val voiceRunning by viewModel.voiceRunning.collectAsStateWithLifecycle()
    val mcpRunning by viewModel.mcpRunning.collectAsStateWithLifecycle()
    val skillList by viewModel.skillList.collectAsStateWithLifecycle()
    val suggestions by viewModel.suggestions.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var clientName by remember { mutableStateOf("") }

    val voicePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importVoiceModel(it) }
    }
    val memoryPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { viewModel.importMemoryModel(it) }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
    ) {
        Text("Models", style = MaterialTheme.typography.titleLarge)
        Text(
            "The voice and memory models are bundled in the app and install themselves on first launch — " +
                "nothing to download. Re-import below only if you want to replace them.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Voice (Vosk): " + if (models.voiceInstalled) "✓ installed" else "not installed",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(onClick = { voicePicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) {
            Text("Import voice model (.zip)")
        }
        Spacer(Modifier.height(4.dp))
        Text(
            "Memory (MiniLM): " + if (models.memoryInstalled) "✓ installed" else "not installed (keyword search still works)",
            style = MaterialTheme.typography.bodyMedium,
        )
        OutlinedButton(onClick = { memoryPicker.launch(arrayOf("application/zip", "application/octet-stream", "*/*")) }) {
            Text("Import memory model (.zip)")
        }
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = { viewModel.reindexMemory() }) { Text("Re-index my SMS") }
        status?.let {
            Spacer(Modifier.height(8.dp))
            Text(it, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text("Services & access", style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        ServiceToggle("Voice listening (Hey Zeruel)", voiceRunning) { viewModel.setVoiceRunning(it) }
        ServiceToggle("MCP server (LAN :8765)", mcpRunning) { viewModel.setMcpRunning(it) }
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }) {
            Text("Enable accessibility service")
        }
        OutlinedButton(onClick = {
            runCatching { context.startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
        }) { Text("Battery optimization settings") }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text("MCP server", style = MaterialTheme.typography.titleLarge)
        Text(
            "Register a client to let Claude Code drive Zeruel over your LAN. The key is shown once.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = clientName,
            onValueChange = { clientName = it },
            modifier = Modifier.fillMaxWidth(),
            label = { Text("Client name") },
            singleLine = true,
        )
        Spacer(Modifier.height(8.dp))
        Button(
            onClick = {
                viewModel.registerClient(clientName)
                clientName = ""
            },
        ) { Text("Register & generate key") }

        lastKey?.let { key ->
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text("API key (copy now — shown once):", style = MaterialTheme.typography.labelMedium)
                    Text(key, style = MaterialTheme.typography.bodyMedium, fontFamily = FontFamily.Monospace)
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { viewModel.dismissKey() }) { Text("Done") }
                }
            }
        }
        if (clientNames.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Text("Registered clients:", style = MaterialTheme.typography.labelLarge)
            clientNames.forEach { Text("•  $it", style = MaterialTheme.typography.bodyMedium) }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text("Memory", style = MaterialTheme.typography.titleLarge)
        Text(
            "Zeruel indexes your SMS on-device for search. You can forget it at any time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { viewModel.forget(MemorySource.SMS) }) { Text("Forget all SMS") }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text("Skills & trust", style = MaterialTheme.typography.titleLarge)
        Text(
            "Every skill starts at ASK_EVERY_TIME. Raise its trust to let it run without confirming " +
                "(AUTO_REMOTE is required for MCP).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        if (skillList.isEmpty()) {
            Text("No skills registered yet.", style = MaterialTheme.typography.bodyMedium)
        }
        skillList.forEach { skill ->
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(skill.displayName, style = MaterialTheme.typography.bodyLarge)
                    Text(
                        skill.trustLevel.name,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                OutlinedButton(onClick = { viewModel.cycleTrust(skill) }) { Text("Change") }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text("Improve", style = MaterialTheme.typography.titleLarge)
        Text(
            "Zeruel mines its own trust ledger for ways to improve (trust promotions, intent patterns).",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = { viewModel.analyzeActivity() }) { Text("Analyze my activity") }
        suggestions.forEach { suggestion ->
            Spacer(Modifier.height(8.dp))
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(16.dp)) {
                    Text(suggestion.suggestionType.name, style = MaterialTheme.typography.labelLarge)
                    Text(suggestion.rationale, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { viewModel.acceptSuggestion(suggestion.id) }) { Text("Accept") }
                        OutlinedButton(onClick = { viewModel.dismissSuggestion(suggestion.id) }) { Text("Dismiss") }
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Text("Privacy", style = MaterialTheme.typography.titleLarge)
        Text(
            "Zeruel is fully on-device: no cloud, no account, no telemetry. The trust ledger records " +
                "every action and is tamper-evident.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun ServiceToggle(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
