package com.mirnasir.myaudiovideoplayer.navigation

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalView
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.mirnasir.myaudiovideoplayer.accessibility.Announcer
import com.mirnasir.myaudiovideoplayer.ui.AboutScreen
import com.mirnasir.myaudiovideoplayer.ui.BrowserCategoryScreen
import com.mirnasir.myaudiovideoplayer.ui.BrowserFoldersScreen
import com.mirnasir.myaudiovideoplayer.ui.DeleteConfirmDialog
import com.mirnasir.myaudiovideoplayer.ui.EffectsScreen
import com.mirnasir.myaudiovideoplayer.ui.LogsScreen
import com.mirnasir.myaudiovideoplayer.ui.MainScreen
import com.mirnasir.myaudiovideoplayer.ui.MainViewModel
import com.mirnasir.myaudiovideoplayer.ui.ManagementScreen
import com.mirnasir.myaudiovideoplayer.ui.PlaybackOptionsScreen
import com.mirnasir.myaudiovideoplayer.ui.SettingsScreen
import com.mirnasir.myaudiovideoplayer.ui.VideoScreen

object Routes {
    const val MAIN = "main"
    const val VIDEO = "video"
    const val SETTINGS = "settings"
    const val BROWSER = "browser"
    const val BROWSER_FOLDERS = "browser_folders"
    const val EFFECTS = "effects"
    const val OPTIONS = "options"
    const val MANAGE = "manage"
    const val LOGS = "logs"
    const val ABOUT = "about"
}

@Composable
fun AppRoot(
    vm: MainViewModel,
    onPickTree: () -> Unit,
    onRequestPermission: () -> Unit,
    onRequestNotifications: () -> Unit
) {
    val nav = rememberNavController()
    val view = LocalView.current

    LaunchedEffect(Unit) {
        Announcer.events.collect { text -> view.announceForAccessibility(text) }
    }
    LaunchedEffect(Unit) {
        vm.navigateTo.collect { route ->
            if (route == Routes.MAIN) {
                nav.popBackStack(Routes.MAIN, false)
            } else {
                nav.navigate(route) { launchSingleTop = true }
            }
        }
    }

    NavHost(
        navController = nav,
        startDestination = Routes.MAIN,
        enterTransition = { EnterTransition.None },
        exitTransition = { ExitTransition.None },
        popEnterTransition = { EnterTransition.None },
        popExitTransition = { ExitTransition.None }
    ) {
        composable(Routes.MAIN) {
            MainScreen(
                vm = vm,
                onOpenSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } },
                onOpenVideo = { nav.navigate(Routes.VIDEO) { launchSingleTop = true } },
                onOpenEffects = { nav.navigate(Routes.EFFECTS) { launchSingleTop = true } },
                onOpenBrowser = { nav.navigate(Routes.BROWSER) { launchSingleTop = true } },
                onRequestPermission = onRequestPermission
            )
        }
        composable(Routes.VIDEO) {
            VideoScreen(
                vm = vm,
                onBack = { nav.popBackStack() },
                onOpenEffects = { nav.navigate(Routes.EFFECTS) { launchSingleTop = true } },
                onOpenSettings = { nav.navigate(Routes.SETTINGS) { launchSingleTop = true } }
            )
        }
        composable(Routes.SETTINGS) {
            SettingsScreen(
                vm = vm,
                onBack = { nav.popBackStack() },
                onBrowse = { nav.navigate(Routes.BROWSER) { launchSingleTop = true } },
                onPlaybackOptions = { nav.navigate(Routes.OPTIONS) { launchSingleTop = true } },
                onEffects = { nav.navigate(Routes.EFFECTS) { launchSingleTop = true } },
                onManage = { nav.navigate(Routes.MANAGE) { launchSingleTop = true } },
                onLogs = { nav.navigate(Routes.LOGS) { launchSingleTop = true } },
                onAbout = { nav.navigate(Routes.ABOUT) { launchSingleTop = true } },
                onRequestNotifications = onRequestNotifications,
                onRequestPermission = onRequestPermission
            )
        }
        composable(Routes.BROWSER) {
            BrowserCategoryScreen(vm, onBack = { nav.popBackStack() }) {
                nav.navigate(Routes.BROWSER_FOLDERS) { launchSingleTop = true }
            }
        }
        composable(Routes.BROWSER_FOLDERS) {
            BrowserFoldersScreen(
                vm = vm,
                onBack = { nav.popBackStack() },
                onPickTree = onPickTree,
                onRequestPermission = onRequestPermission,
                onSelected = { nav.popBackStack(Routes.MAIN, false) }
            )
        }
        composable(Routes.EFFECTS) { EffectsScreen(vm) { nav.popBackStack() } }
        composable(Routes.OPTIONS) { PlaybackOptionsScreen(vm) { nav.popBackStack() } }
        composable(Routes.MANAGE) {
            ManagementScreen(vm, onBack = { nav.popBackStack() }, onDone = { nav.popBackStack(Routes.MAIN, false) })
        }
        composable(Routes.LOGS) { LogsScreen(vm) { nav.popBackStack() } }
        composable(Routes.ABOUT) { AboutScreen { nav.popBackStack() } }
    }

    DeleteConfirmDialog(vm)
}
