package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Gesture
import androidx.compose.material.icons.outlined.GpsFixed
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Gesture
import androidx.compose.material.icons.rounded.GpsFixed
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color as ComposeColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.model.ThemeMode
import com.example.ui.AutoClickerViewModel
import com.example.ui.UiEvent
import com.example.ui.components.AmbientBackground
import com.example.ui.components.AppLogoMark
import com.example.ui.screens.HistoryScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PermissionWizardDialog
import com.example.ui.screens.RecorderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TargetsScreen
import com.example.ui.theme.AppTheme
import com.example.ui.theme.AutoClickerTheme

private enum class TopDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
    TARGETS("targets", R.string.nav_targets, Icons.Rounded.GpsFixed, Icons.Outlined.GpsFixed, "nav_targets"),
    RECORDER("recorder", R.string.nav_recorder, Icons.Rounded.Gesture, Icons.Outlined.Gesture, "nav_recorder"),
    HISTORY("history", R.string.nav_history, Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
    SETTINGS("settings", R.string.nav_settings, Icons.Rounded.Settings, Icons.Outlined.Settings, "nav_settings")
}

class MainActivity : ComponentActivity() {

    private val viewModel: AutoClickerViewModel by viewModels {
        AutoClickerViewModel.Factory(AutoClickerApp.from(this))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val useDark = when (uiState.settings.themeMode) {
                ThemeMode.DARK -> true
                ThemeMode.LIGHT -> false
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            LaunchedEffect(useDark) {
                if (useDark) {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
                    )
                } else {
                    enableEdgeToEdge(
                        statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
                        navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                    )
                }
            }

            // Refresh system permissions every time user returns from Android Settings
            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_RESUME) {
                        viewModel.refreshPermissions()
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            AutoClickerTheme(themeMode = uiState.settings.themeMode) {
                var splashDone by rememberSaveable { mutableStateOf(false) }

                when {
                    !splashDone -> {
                        SplashScreen(
                            readyToProceed = uiState.settingsLoaded,
                            onFinished = { splashDone = true }
                        )
                    }
                    !uiState.settings.onboardingCompleted -> {
                        OnboardingScreen(onComplete = viewModel::completeOnboarding)
                    }
                    else -> {
                        MainAppShell(viewModel = viewModel)
                    }
                }
            }
        }
    }
}

@Composable
private fun MainAppShell(viewModel: AutoClickerViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val showWizard by viewModel.showPermissionWizard.collectAsStateWithLifecycle()
    val targetTabMode by viewModel.targetTabMode.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: TopDestination.HOME.route
    val snackbarHostState = remember { SnackbarHostState() }
    val ext = AppTheme.colors

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.text)
                UiEvent.OpenPermissionWizard -> viewModel.openPermissionWizard()
            }
        }
    }

    fun navigateTo(dest: TopDestination) {
        navController.navigate(dest.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        AmbientBackground {
            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        containerColor = ext.navBarBg,
                        modifier = Modifier.fillMaxHeight().statusBarsPadding(),
                        header = {
                            Spacer(Modifier.height(8.dp))
                            AppLogoMark(size = 38.dp)
                            Spacer(Modifier.height(12.dp))
                        }
                    ) {
                        TopDestination.entries.forEach { dest ->
                            val selected = currentRoute == dest.route
                            val label = stringResource(dest.labelRes)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(dest) },
                                modifier = Modifier.testTag(dest.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = label
                                    )
                                },
                                label = { Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ext.neonCyan,
                                    selectedTextColor = ext.neonCyan,
                                    indicatorColor = ext.neonCyan.copy(alpha = 0.16f),
                                    unselectedIconColor = ext.subtleText,
                                    unselectedTextColor = ext.subtleText
                                )
                            )
                        }
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = ComposeColor.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!useRail) {
                            NavigationBar(
                                containerColor = ext.navBarBg,
                                tonalElevation = 0.dp
                            ) {
                                TopDestination.entries.forEach { dest ->
                                    val selected = currentRoute == dest.route
                                    val label = stringResource(dest.labelRes)
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { navigateTo(dest) },
                                        modifier = Modifier.testTag(dest.testTag),
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = label,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = ext.neonCyan,
                                            selectedTextColor = ext.neonCyan,
                                            indicatorColor = ext.neonCyan.copy(alpha = 0.16f),
                                            unselectedIconColor = ext.subtleText,
                                            unselectedTextColor = ext.subtleText
                                        )
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        NavHost(
                            navController = navController,
                            startDestination = TopDestination.HOME.route,
                            modifier = Modifier.fillMaxSize()
                        ) {
                            composable(TopDestination.HOME.route) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                    HomeScreen(
                                        state = uiState,
                                        onOpenPermissions = viewModel::openPermissionWizard,
                                        onQuickStart = { viewModel.launchOverlay(uiState.activeOverlayMode) },
                                        onCloseOverlay = viewModel::closeOverlay,
                                        onTogglePause = viewModel::togglePauseResume,
                                        onStopEngine = viewModel::stopEngine,
                                        onOpenMode = { mode ->
                                            viewModel.setTargetTabMode(mode)
                                            navigateTo(TopDestination.TARGETS)
                                        },
                                        onLaunchModeOverlay = { mode -> viewModel.launchOverlay(mode) },
                                        onOpenRecorder = { navigateTo(TopDestination.RECORDER) },
                                        onOpenHistory = { navigateTo(TopDestination.HISTORY) }
                                    )
                                }
                            }
                            composable(TopDestination.TARGETS.route) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                    TargetsScreen(
                                        state = uiState,
                                        selectedMode = targetTabMode,
                                        viewModel = viewModel
                                    )
                                }
                            }
                            composable(TopDestination.RECORDER.route) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                    RecorderScreen(
                                        recordings = uiState.recordings,
                                        onRecordOverApps = viewModel::launchOverlayRecorder,
                                        onSavePracticeRecording = viewModel::saveGesture,
                                        onPlayGesture = viewModel::playGesture,
                                        onRenameGesture = viewModel::renameGesture,
                                        onUpdatePlayback = viewModel::updateGesturePlayback,
                                        onDeleteGesture = viewModel::deleteGesture
                                    )
                                }
                            }
                            composable(TopDestination.HISTORY.route) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                    HistoryScreen(
                                        records = uiState.history,
                                        stats = uiState.stats,
                                        onDeleteRecord = viewModel::deleteHistoryRecord,
                                        onClearAll = viewModel::clearHistory
                                    )
                                }
                            }
                            composable(TopDestination.SETTINGS.route) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                                    SettingsScreen(
                                        settings = uiState.settings,
                                        viewModel = viewModel,
                                        onOpenPermissions = viewModel::openPermissionWizard
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showWizard) {
        PermissionWizardDialog(
            status = uiState.permissions,
            onRefresh = viewModel::refreshPermissions,
            onDismiss = viewModel::dismissPermissionWizard
        )
    }
}
