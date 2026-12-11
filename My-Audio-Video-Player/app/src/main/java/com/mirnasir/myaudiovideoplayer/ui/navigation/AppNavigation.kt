package com.mirnasir.myaudiovideoplayer.ui.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mirnasir.myaudiovideoplayer.ui.browser.FolderBrowserScreen
import com.mirnasir.myaudiovideoplayer.ui.effects.AudioEffectsScreen
import com.mirnasir.myaudiovideoplayer.ui.logging.LogsScreen
import com.mirnasir.myaudiovideoplayer.ui.player.MainPlayerScreen
import com.mirnasir.myaudiovideoplayer.ui.player.PlayerViewModel
import com.mirnasir.myaudiovideoplayer.ui.settings.AboutScreen
import com.mirnasir.myaudiovideoplayer.ui.settings.SettingsScreen

object Routes {
    const val MAIN = "main"
    const val SETTINGS = "settings"
    const val BROWSER = "browser"
    const val LOGS = "logs"
    const val ABOUT = "about"
    const val EFFECTS = "effects"
}

@Composable
fun AppNavigation(
    playerViewModel: PlayerViewModel,
    navController: NavHostController = rememberNavController()
) {
    NavHost(
        navController = navController,
        startDestination = Routes.MAIN
    ) {
        composable(Routes.MAIN) {
            MainPlayerScreen(
                viewModel = playerViewModel,
                onOpenSettings = { navController.navigate(Routes.SETTINGS) },
                onOpenEffects = { navController.navigate(Routes.EFFECTS) }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                viewModel = playerViewModel,
                onBack = { navController.popBackStack() },
                onBrowseFolders = { navController.navigate(Routes.BROWSER) },
                onOpenLogs = { navController.navigate(Routes.LOGS) },
                onOpenAbout = { navController.navigate(Routes.ABOUT) }
            )
        }
        composable(Routes.BROWSER) {
            FolderBrowserScreen(
                viewModel = playerViewModel,
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.LOGS) {
            LogsScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.ABOUT) {
            AboutScreen(
                onBack = { navController.popBackStack() }
            )
        }
        composable(Routes.EFFECTS) {
            AudioEffectsScreen(
                onBack = { navController.popBackStack() }
            )
        }
    }
}
