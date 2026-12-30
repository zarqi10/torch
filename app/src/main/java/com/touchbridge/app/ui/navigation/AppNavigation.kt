package com.touchbridge.app.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Gamepad
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.touchbridge.app.ui.screens.ControllerScreen
import com.touchbridge.app.ui.screens.GamesScreen
import com.touchbridge.app.ui.screens.HomeScreen
import com.touchbridge.app.ui.screens.MappingStudioScreen
import com.touchbridge.app.ui.screens.ProfilesScreen
import com.touchbridge.app.ui.screens.SettingsScreen
import com.touchbridge.app.ui.theme.TbBg
import com.touchbridge.app.ui.theme.TbSurface
import com.touchbridge.app.ui.viewmodel.MainViewModel

enum class AppRoute(val route: String, val label: String, val icon: ImageVector) {
    HOME("home", "Home", Icons.Default.Dashboard),
    GAMES("games", "Games", Icons.Default.SportsEsports),
    CONTROLLER("controller", "Pad", Icons.Default.Gamepad),
    STUDIO("studio", "Studio", Icons.Default.TouchApp),
    PROFILES("profiles", "Profiles", Icons.Default.Bookmarks),
    SETTINGS("settings", "Settings", Icons.Default.Settings)
}

@Composable
fun TouchBridgeRoot(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val backStack by navController.currentBackStackEntryAsState()
    val currentRoute = backStack?.destination?.route
    val snackbarHostState = remember { SnackbarHostState() }
    val banner by viewModel.statusBanner.collectAsState()

    LaunchedEffect(banner) {
        val msg = banner ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBanner()
    }

    Scaffold(
        containerColor = TbBg,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            NavigationBar(containerColor = TbSurface) {
                AppRoute.entries.forEach { dest ->
                    NavigationBarItem(
                        selected = currentRoute == dest.route,
                        onClick = {
                            navController.navigate(dest.route) {
                                popUpTo(AppRoute.HOME.route) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        icon = { Icon(dest.icon, contentDescription = dest.label) },
                        label = { Text(dest.label) }
                    )
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = navController,
            startDestination = AppRoute.HOME.route,
            modifier = Modifier.padding(padding)
        ) {
            composable(AppRoute.HOME.route) {
                HomeScreen(
                    viewModel = viewModel,
                    onOpenStudio = { navController.navigate(AppRoute.STUDIO.route) },
                    onOpenController = { navController.navigate(AppRoute.CONTROLLER.route) },
                    onOpenSettings = { navController.navigate(AppRoute.SETTINGS.route) }
                )
            }
            composable(AppRoute.GAMES.route) { GamesScreen(viewModel = viewModel) }
            composable(AppRoute.CONTROLLER.route) { ControllerScreen(viewModel = viewModel) }
            composable(AppRoute.STUDIO.route) { MappingStudioScreen(viewModel = viewModel) }
            composable(AppRoute.PROFILES.route) { ProfilesScreen(viewModel = viewModel) }
            composable(AppRoute.SETTINGS.route) { SettingsScreen(viewModel = viewModel) }
        }
    }
}
