package dev.sathwik.atlas.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import dev.sathwik.atlas.ui.home.HomePlaceholderScreen

@Composable
fun AtlasNavHost() {
    val navController = rememberNavController()
    NavHost(navController = navController, startDestination = AtlasDestination.HOME.route) {
        composable(AtlasDestination.HOME.route) { HomePlaceholderScreen() }
    }
}
