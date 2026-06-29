package dev.sathwiky.zeruel.feature.assistant.ui

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.Settings
import androidx.compose.ui.graphics.vector.ImageVector

/** Top-level bottom-nav destinations for the Zeruel companion app. */
enum class ZeruelDestination(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Filled.Home),
    CHAT("chat", "Chat", Icons.AutoMirrored.Filled.Chat),
    MEMORY("memory", "Memory", Icons.Filled.Memory),
    ACTIVITY("activity", "Activity", Icons.Filled.History),
    SETTINGS("settings", "Settings", Icons.Filled.Settings),
}
