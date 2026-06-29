package dev.sathwiky.zeruel.feature.assistant.ui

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
import dev.sathwiky.zeruel.feature.assistant.ui.activity.ActivityScreen
import dev.sathwiky.zeruel.feature.assistant.ui.chat.ConversationScreen
import dev.sathwiky.zeruel.feature.assistant.ui.home.HomeScreen
import dev.sathwiky.zeruel.feature.assistant.ui.memory.MemoryScreen
import dev.sathwiky.zeruel.feature.assistant.ui.settings.SettingsScreen

/** The whole Zeruel UI: a bottom-nav scaffold over the five companion screens. */
@Composable
fun ZeruelApp() {
    val navController = rememberNavController()
    Scaffold(
        bottomBar = {
            NavigationBar {
                val backStackEntry by navController.currentBackStackEntryAsState()
                val current = backStackEntry?.destination?.route
                ZeruelDestination.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = current == dest.route,
                        onClick = {
                            navController.navigate(dest.route) {
                                launchSingleTop = true
                                restoreState = true
                                popUpTo(ZeruelDestination.HOME.route) { saveState = true }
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
            startDestination = ZeruelDestination.HOME.route,
            modifier = Modifier.padding(padding),
        ) {
            composable(ZeruelDestination.HOME.route) { HomeScreen() }
            composable(ZeruelDestination.CHAT.route) { ConversationScreen() }
            composable(ZeruelDestination.MEMORY.route) { MemoryScreen() }
            composable(ZeruelDestination.ACTIVITY.route) { ActivityScreen() }
            composable(ZeruelDestination.SETTINGS.route) { SettingsScreen() }
        }
    }
}
