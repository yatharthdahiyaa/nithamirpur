package com.example.netprismm.ui.navigation

import android.view.HapticFeedbackConstants
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Hub
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.netprismm.AlertsScreen
import com.example.netprismm.AppTrafficScreen
import com.example.netprismm.BrowserGuardScreen
import com.example.netprismm.ConnectionDetailScreen
import com.example.netprismm.DashboardScreen

object Routes {
    const val ONBOARDING    = "onboarding"
    const val INIT          = "init"
    const val DASHBOARD     = "dashboard"
    const val APPS          = "apps"
    const val NODES         = "nodes"
    const val PACKETS       = "packets"
    const val PACKET_DETAIL = "packet_detail/{packetId}"
    const val BROWSER       = "browser"
    const val AUDIT         = "audit"
    const val ALERTS        = "alerts"
    const val DETAIL        = "detail/{appPackageName}"
    const val APP_ANALYSIS  = "app_analysis/{packageName}"
    const val SETTINGS      = "settings"
}

data class BottomNavItem(
    val route: String,
    val title: String,
    val icon: ImageVector
)

private val bottomNavItems = listOf(
    BottomNavItem(Routes.DASHBOARD, "Home",     Icons.Filled.Home),
    BottomNavItem(Routes.APPS,      "Apps",     Icons.Filled.Apps),
    BottomNavItem(Routes.NODES,     "Nodes",    Icons.Filled.Hub),
    BottomNavItem(Routes.PACKETS,   "Packets",  Icons.Filled.Analytics),
    BottomNavItem(Routes.ALERTS,    "Alerts",   Icons.Filled.NotificationsActive)
)

@Composable
fun NetGuardApp(
    onboardingCompleted: Boolean,
    onFinishOnboarding: () -> Unit,
    viewModel: com.example.netprismm.viewmodel.NetGuardViewModel
) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            val showBottomBar = currentRoute in listOf(
                Routes.DASHBOARD, Routes.APPS, Routes.NODES, Routes.PACKETS, Routes.ALERTS
            )
            if (showBottomBar) {
                NetGuardBottomBar(navController = navController)
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (onboardingCompleted) Routes.INIT else Routes.ONBOARDING,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                androidx.compose.animation.slideInHorizontally(
                    animationSpec = tween(300),
                    initialOffsetX = { it }
                ) + fadeIn(animationSpec = tween(300))
            },
            exitTransition = {
                fadeOut(animationSpec = tween(200))
            },
            popEnterTransition = {
                androidx.compose.animation.slideInHorizontally(
                    animationSpec = tween(300),
                    initialOffsetX = { -it }
                ) + fadeIn(animationSpec = tween(300))
            },
            popExitTransition = {
                androidx.compose.animation.slideOutHorizontally(
                    animationSpec = tween(300),
                    targetOffsetX = { it }
                ) + fadeOut(animationSpec = tween(200))
            }
        ) {
            composable(Routes.ONBOARDING) {
                com.example.netprismm.ui.screens.OnboardingScreen(
                    onFinish = {
                        onFinishOnboarding() 
                        navController.navigate(Routes.INIT) {
                            popUpTo(Routes.ONBOARDING) { inclusive = true }
                        }
                    },
                    viewModel = viewModel
                )
            }
            composable(Routes.INIT) {
                com.example.netprismm.ui.screens.InitializationScreen(
                    onInitializationComplete = {
                        navController.navigate(Routes.DASHBOARD) {
                            popUpTo(Routes.INIT) { inclusive = true }
                        }
                    },
                    viewModel = viewModel
                )
            }
            composable(Routes.DASHBOARD) { DashboardScreen(navController, viewModel) }
            composable(Routes.APPS)      { AppTrafficScreen(navController, viewModel) }
            composable(Routes.NODES)     { com.example.netprismm.ui.screens.NodeMapScreen(viewModel) }
            composable(Routes.PACKETS)   { com.example.netprismm.ui.screens.PacketInspectorScreen(navController, viewModel) }
            composable(Routes.PACKET_DETAIL) { backStackEntry ->
                val id = backStackEntry.arguments?.getString("packetId") ?: "p1"
                com.example.netprismm.ui.screens.PacketDetailScreen(navController, id, viewModel)
            }
            composable(Routes.BROWSER)   { BrowserGuardScreen(viewModel) }
            composable(Routes.AUDIT)     { com.example.netprismm.ui.screens.SecurityAuditScreen(viewModel) }
            composable(Routes.ALERTS)    { AlertsScreen(viewModel) }
            composable(Routes.DETAIL)    { backStackEntry ->
                val pkg = backStackEntry.arguments?.getString("appPackageName") ?: ""
                ConnectionDetailScreen(navController, pkg, viewModel)
            }
            composable(Routes.APP_ANALYSIS) { backStackEntry ->
                val pkg = backStackEntry.arguments?.getString("packageName") ?: ""
                com.example.netprismm.ui.screens.UnknownAppReportScreen(pkg, navController, viewModel)
            }
            composable(Routes.SETTINGS)  { com.example.netprismm.ui.screens.SettingsScreen(navController, viewModel) }
        }
    }
}

@Composable
fun NetGuardBottomBar(navController: NavHostController) {
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val view = LocalView.current

    NavigationBar(
        containerColor = MaterialTheme.colorScheme.surface,
        tonalElevation = 0.dp,
    ) {
        bottomNavItems.forEach { item ->
            val selected = currentDestination?.hierarchy?.any { it.route == item.route } == true

            NavigationBarItem(
                selected = selected,
                onClick = {
                    if (!selected) {
                        view.performHapticFeedback(HapticFeedbackConstants.CONTEXT_CLICK)
                        navController.navigate(item.route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                },
                icon = { Icon(item.icon, contentDescription = item.title) },
                label = { Text(item.title, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.inversePrimary,
                    selectedTextColor = MaterialTheme.colorScheme.inversePrimary,
                    indicatorColor = MaterialTheme.colorScheme.surfaceVariant,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            )
        }
    }
}
