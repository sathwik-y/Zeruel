package dev.sathwiky.zeruel.feature.assistant.ui.settings

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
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
            "Import the on-device models to enable voice and semantic memory. Nothing is downloaded — " +
                "pick the model zips you placed on the phone.",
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

        Text("Privacy", style = MaterialTheme.typography.titleLarge)
        Text(
            "Zeruel is fully on-device: no cloud, no account, no telemetry. The trust ledger records " +
                "every action and is tamper-evident.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
