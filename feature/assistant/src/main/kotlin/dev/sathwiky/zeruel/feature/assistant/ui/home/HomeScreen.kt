package dev.sathwiky.zeruel.feature.assistant.ui.home

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle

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
