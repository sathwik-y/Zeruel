package dev.sathwik.atlas.feature.assistant.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import dev.sathwik.atlas.feature.assistant.ui.activity.ActivityScreen
import dev.sathwik.atlas.feature.assistant.ui.chat.ConversationScreen
import dev.sathwik.atlas.feature.assistant.ui.home.HomeScreen
import dev.sathwik.atlas.feature.assistant.ui.memory.MemoryScreen
import dev.sathwik.atlas.feature.assistant.ui.settings.SettingsScreen

/** The whole Atlas UI: a bottom-nav scaffold over the five companion screens. */
@Composable
fun AtlasApp() {
    val navController = rememberNavController()
    Scaffold(
        bottomBar = {
            NavigationBar {
                val backStackEntry by navController.currentBackStackEntryAsState()
                val current = backStackEntry?.destination?.route
                AtlasDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = current == dest.route,
                        onClick = {
                            navController.navigate(dest.route) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(AtlasDestination.HOME.route) { saveState = true }
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) },
                    )
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = AtlasDestination.HOME.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(AtlasDestination.HOME.route) { HomeScreen() }
            composable(AtlasDestination.CHAT.route) { ConversationScreen() }
            composable(AtlasDestination.MEMORY.route) { MemoryScreen() }
            composable(AtlasDestination.ACTIVITY.route) { ActivityScreen() }
            composable(AtlasDestination.SETTINGS.route) { SettingsScreen() }
        }
    }
}
