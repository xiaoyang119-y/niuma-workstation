package com.niuma.workstation

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.fragment.app.FragmentActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.niuma.workstation.ui.LinkViewModel
import com.niuma.workstation.ui.components.GlassBackground
import com.niuma.workstation.ui.components.glassCard
import com.niuma.workstation.ui.editor.LinkEditorSheet
import com.niuma.workstation.ui.home.HomeScreen
import com.niuma.workstation.ui.schedule.ScheduleScreen
import com.niuma.workstation.ui.security.AppLockGate
import com.niuma.workstation.ui.settings.SettingsScreen
import com.niuma.workstation.ui.stats.StatsScreen
import com.niuma.workstation.ui.theme.NiumaTheme
import com.niuma.workstation.ui.update.UpdateHost
import com.niuma.workstation.ui.web.WebScreen

class MainActivity : FragmentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NiumaTheme {
                NiumaApp()
            }
        }
    }
}

private data class BottomDestination(
    val route: String,
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector
)

private val bottomDestinations = listOf(
    BottomDestination("home", "工位", Icons.Rounded.Home),
    BottomDestination("schedule", "日程", Icons.Rounded.CalendarMonth),
    BottomDestination("stats", "统计", Icons.Rounded.BarChart),
    BottomDestination("settings", "设置", Icons.Rounded.Settings)
)

@Composable
private fun NiumaApp() {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    val viewModel: LinkViewModel = viewModel(factory = LinkViewModel.Factory)
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }

    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route
    val showBottomBar = bottomDestinations.any { it.route == currentRoute }

    val appLockEnabled by viewModel.appLockEnabled.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.checkAppUpdate(silent = true)
        viewModel.messageFlow.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    AppLockGate(enabled = appLockEnabled) {
    GlassBackground(dark = dark) {
        Box(modifier = Modifier.fillMaxSize()) {
            NavHost(
                navController = navController,
                startDestination = "home",
                modifier = Modifier.fillMaxSize()
            ) {
                composable("home") {
                    HomeScreen(
                        viewModel = viewModel,
                        dark = dark,
                        onOpenInternal = { id -> navController.navigate("web/$id") },
                        onOpenSchedule = { navController.navigate("schedule") }
                    )
                }
                composable("schedule") {
                    ScheduleScreen(viewModel = viewModel, dark = dark)
                }
                composable("stats") {
                    StatsScreen(viewModel = viewModel, dark = dark)
                }
                composable("settings") {
                    SettingsScreen(viewModel = viewModel, dark = dark)
                }
                composable("web/{linkId}") { entry ->
                    val linkId = entry.arguments?.getString("linkId")?.toLongOrNull() ?: -1L
                    WebScreen(
                        linkId = linkId,
                        viewModel = viewModel,
                        dark = dark,
                        onClose = { navController.popBackStack() }
                    )
                }
            }

            if (showBottomBar) {
                GlassBottomBar(
                    currentRoute = currentRoute,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(navController.graph.findStartDestination().id) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                )
            }

            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 18.dp)
                    .padding(bottom = if (showBottomBar) 96.dp else 24.dp)
            )
        }
    }

        // 添加/编辑使用底部弹窗，任何主 Tab 都可由首页按钮唤起。
        LinkEditorSheet(viewModel = viewModel, dark = dark)
        UpdateHost(viewModel = viewModel)
    }
}

@Composable
private fun GlassBottomBar(
    currentRoute: String?,
    onNavigate: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val dark = androidx.compose.foundation.isSystemInDarkTheme()
    NavigationBar(
        modifier = modifier
            .fillMaxWidth()
            .glassCard(dark, 28.dp),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp
    ) {
        bottomDestinations.forEach { destination ->
            val selected = currentRoute == destination.route
            NavigationBarItem(
                selected = selected,
                onClick = { onNavigate(destination.route) },
                icon = {
                    Icon(
                        destination.icon,
                        contentDescription = destination.label,
                        modifier = Modifier.padding(bottom = 2.dp)
                    )
                },
                label = { Text(destination.label, style = MaterialTheme.typography.labelSmall) },
                colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    unselectedIconColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f),
                    unselectedTextColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.52f)
                )
            )
        }
    }
}
