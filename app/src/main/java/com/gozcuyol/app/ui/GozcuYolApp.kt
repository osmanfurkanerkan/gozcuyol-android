package com.gozcuyol.app.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.gozcuyol.app.data.local.DrivingPreferencesStore
import com.gozcuyol.app.ui.cockpit.CockpitRoute
import com.gozcuyol.app.ui.history.HistoryScreen
import com.gozcuyol.app.ui.onboarding.SafetyOnboardingScreen
import com.gozcuyol.app.ui.settings.SettingsScreen
import com.gozcuyol.app.ui.theme.AmoledBlack
import com.gozcuyol.app.ui.theme.CockpitSurface

private enum class TopDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    COCKPIT("cockpit", "Kokpit", Icons.Filled.DirectionsCar),
    HISTORY("history", "Raporlar", Icons.Filled.Assessment),
    SETTINGS("settings", "Ayarlar", Icons.Filled.Settings)
}

@Composable
fun GozcuYolApp(
    isInPipMode: Boolean = false,
    onAutoPipEligibleChanged: (Boolean) -> Unit = {},
    onEnterPipRequested: () -> Unit = {}
) {
    val context = LocalContext.current
    val prefsStore = remember { DrivingPreferencesStore(context) }
    val prefs by prefsStore.preferences.collectAsStateWithLifecycle()

    if (!prefs.safetyDisclaimerAccepted && !isInPipMode) {
        SafetyOnboardingScreen(
            onAccept = {
                prefsStore.update { it.copy(safetyDisclaimerAccepted = true) }
            }
        )
        return
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    Scaffold(
        containerColor = AmoledBlack,
        bottomBar = {
            if (!isInPipMode) {
                NavigationBar(containerColor = CockpitSurface) {
                    TopDestination.entries.forEach { destination ->
                        NavigationBarItem(
                            selected = currentRoute == destination.route,
                            onClick = {
                                navController.navigate(destination.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(destination.icon, contentDescription = destination.label) },
                            label = { Text(destination.label) }
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopDestination.COCKPIT.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TopDestination.COCKPIT.route) {
                CockpitRoute(
                    isInPipMode = isInPipMode,
                    onAutoPipEligibleChanged = onAutoPipEligibleChanged,
                    onEnterPipRequested = onEnterPipRequested
                )
            }
            composable(TopDestination.HISTORY.route) { HistoryScreen() }
            composable(TopDestination.SETTINGS.route) { SettingsScreen() }
        }
    }
}
