package com.stillness.app.ui.nav

import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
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
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.stillness.app.data.Graph
import com.stillness.app.ui.dashboard.DashboardScreen
import com.stillness.app.ui.logs.LogsScreen
import com.stillness.app.ui.onboarding.OnboardingScreen
import com.stillness.app.ui.rules.AppPickerScreen
import com.stillness.app.ui.rules.RuleEditScreen
import com.stillness.app.ui.rules.RulesScreen
import com.stillness.app.ui.settings.SettingsScreen

private data class Tab(val route: String, val label: String, val icon: ImageVector)

private val tabs = listOf(
    Tab("dashboard", "Home", Icons.Default.Home),
    Tab("rules", "Rules", Icons.Default.Lock),
    Tab("logs", "History", Icons.AutoMirrored.Filled.List),
    Tab("settings", "Settings", Icons.Default.Settings),
)

@Composable
fun AppNav() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    val start = remember { if (Graph.prefs.onboarded) "dashboard" else "onboarding" }

    Scaffold(
        bottomBar = {
            if (tabs.any { it.route == route }) {
                NavigationBar {
                    tabs.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo("dashboard") { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        }
    ) { inner ->
        NavHost(nav, startDestination = start, modifier = Modifier.padding(inner)) {
            composable("onboarding") {
                OnboardingScreen(onDone = {
                    Graph.prefs.onboarded = true
                    nav.navigate("dashboard") { popUpTo("onboarding") { inclusive = true } }
                })
            }
            composable("dashboard") { DashboardScreen() }
            composable("rules") { RulesScreen(nav) }
            composable("logs") { LogsScreen() }
            composable("settings") { SettingsScreen(onReplayOnboarding = { nav.navigate("onboarding") }) }
            composable("picker") { AppPickerScreen(nav) }
            composable(
                "edit?id={id}&pkg={pkg}&target={target}&label={label}",
                arguments = listOf(
                    navArgument("id") { type = NavType.LongType; defaultValue = -1L },
                    navArgument("pkg") { type = NavType.StringType; defaultValue = "" },
                    navArgument("target") { type = NavType.StringType; defaultValue = "WHOLE_APP" },
                    navArgument("label") { type = NavType.StringType; defaultValue = "" },
                ),
            ) { e ->
                RuleEditScreen(
                    nav = nav,
                    id = e.arguments?.getLong("id") ?: -1L,
                    pkg = e.arguments?.getString("pkg") ?: "",
                    target = e.arguments?.getString("target") ?: "WHOLE_APP",
                    label = e.arguments?.getString("label") ?: "",
                )
            }
        }
    }
}
