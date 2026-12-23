package com.cryptoearnhub.app

import android.Manifest
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.cryptoearnhub.app.ui.CryptoEarnViewModel
import com.cryptoearnhub.app.ui.screens.*
import com.cryptoearnhub.app.ui.theme.*

private enum class NavTab(val route: String, val label: String, val icon: ImageVector) {
    DASHBOARD("dashboard", "Home", Icons.Rounded.Dashboard),
    MINER("miner", "Mine", Icons.Rounded.Memory),
    STAKING("staking", "Stake", Icons.Rounded.TrendingUp),
    REWARDS("rewards", "LNURL", Icons.Rounded.Bolt),
    SETTINGS("settings", "Wallets", Icons.Rounded.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CryptoEarnTheme {
                val vm: CryptoEarnViewModel = viewModel()
                val uiState by vm.uiState.collectAsStateWithLifecycle()
                val telemetry by vm.minerTelemetry.collectAsStateWithLifecycle()

                val notifPerm = rememberLauncherForActivityResult(
                    ActivityResultContracts.RequestPermission()
                ) { }
                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifPerm.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }

                val navController = rememberNavController()
                val backStack by navController.currentBackStackEntryAsState()
                val currentRoute = backStack?.destination?.route

                Scaffold(
                    containerColor = ObsidianBg,
                    bottomBar = {
                        NavigationBar(containerColor = CardSurface) {
                            NavTab.entries.forEach { tab ->
                                NavigationBarItem(
                                    selected = currentRoute == tab.route,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(NavTab.DASHBOARD.route) { saveState = true }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = { Icon(tab.icon, contentDescription = tab.label) },
                                    label = { Text(tab.label) },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = ElectricCyan,
                                        selectedTextColor = ElectricCyan,
                                        indicatorColor = ElectricCyan.copy(alpha = 0.14f)
                                    )
                                )
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = NavTab.DASHBOARD.route,
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable(NavTab.DASHBOARD.route) {
                            DashboardScreen(
                                uiState = uiState,
                                telemetry = telemetry,
                                onRefresh = vm::refreshAllLive
                            )
                        }
                        composable(NavTab.MINER.route) {
                            MinerScreen(
                                uiState = uiState,
                                telemetry = telemetry,
                                onToggleMining = vm::toggleMining,
                                onOpenSettings = { navController.navigate(NavTab.SETTINGS.route) }
                            )
                        }
                        composable(NavTab.STAKING.route) {
                            StakingScreen(
                                uiState = uiState,
                                onOpenSettings = { navController.navigate(NavTab.SETTINGS.route) }
                            )
                        }
                        composable(NavTab.REWARDS.route) {
                            RewardsScreen(
                                uiState = uiState,
                                onInspectLnurl = vm::inspectLnurl,
                                onClaimWithdraw = vm::claimLnurlWithdraw
                            )
                        }
                        composable(NavTab.SETTINGS.route) {
                            SettingsScreen(
                                uiState = uiState,
                                onSave = vm::saveSettings
                            )
                        }
                    }
                }
            }
        }
    }
}
