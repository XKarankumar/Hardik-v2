package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.automirrored.rounded.BluetoothSearching
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.NoiseControlOff
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.NoiseControlOff
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.ThemeMode
import com.example.ota.OtaManagerState
import com.example.ota.OtaNotificationConstants
import com.example.ota.OtaStatus
import com.example.ui.HardikViewModel
import com.example.ui.components.StudioBackdrop
import com.example.ui.screens.AppUpdateScreen
import com.example.ui.screens.ConnectUpdateScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DeviceDetailScreen
import com.example.ui.screens.NoiseControlScreen
import com.example.ui.theme.HardikAudioTheme
import com.example.ui.theme.LocalStudioGlass

const val ROUTE_DASHBOARD = "dashboard"
const val ROUTE_NOISE_CONTROL = "noise_control"
const val ROUTE_CONNECT_UPDATE = "connect_update"
const val ROUTE_DEVICE_DETAIL = "device_detail"
const val ROUTE_APP_UPDATE = "app_update"

private data class NavDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TopDestinations = listOf(
    NavDestination(
        route = ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Headphones,
        unselectedIcon = Icons.Outlined.Headphones,
        testTag = "nav_dashboard",
    ),
    NavDestination(
        route = ROUTE_NOISE_CONTROL,
        labelRes = R.string.nav_noise,
        selectedIcon = Icons.Rounded.NoiseControlOff,
        unselectedIcon = Icons.Outlined.NoiseControlOff,
        testTag = "nav_noise_control",
    ),
    NavDestination(
        route = ROUTE_CONNECT_UPDATE,
        labelRes = R.string.nav_connect,
        selectedIcon = Icons.AutoMirrored.Rounded.BluetoothSearching,
        unselectedIcon = Icons.AutoMirrored.Outlined.BluetoothSearching,
        testTag = "nav_connect_update",
    ),
    NavDestination(
        route = ROUTE_DEVICE_DETAIL,
        labelRes = R.string.nav_device,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_device_detail",
    ),
)

class MainActivity : ComponentActivity() {
    private var openUpdatesSignal by mutableIntStateOf(0)
    private var startDownloadFromNotification by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        consumeOtaIntent(intent)
        enableEdgeToEdge()
        setContent {
            val context = LocalContext.current
            val viewModel: HardikViewModel = viewModel(factory = HardikViewModel.Factory(context))
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            val appOtaState by viewModel.appOtaState.collectAsStateWithLifecycle()

            val systemDark = isSystemInDarkTheme()
            val isDark = when (uiState.themeMode) {
                ThemeMode.AUTO -> systemDark
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }

            DisposableEffect(isDark) {
                enableEdgeToEdge(
                    statusBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                    navigationBarStyle = if (isDark) {
                        SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
                    },
                )
                onDispose {}
            }

            HardikAudioTheme(themeMode = uiState.themeMode) {
                HardikAudioApp(
                    viewModel = viewModel,
                    uiState = uiState,
                    appOtaState = appOtaState,
                    openUpdatesSignal = openUpdatesSignal,
                    startDownloadFromNotification = startDownloadFromNotification,
                    onConsumeDownloadFlag = { startDownloadFromNotification = false },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeOtaIntent(intent)
    }

    private fun consumeOtaIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.getBooleanExtra(OtaNotificationConstants.EXTRA_OPEN_UPDATES, false)) {
            openUpdatesSignal += 1
        }
        if (intent.getBooleanExtra(OtaNotificationConstants.ACTION_DOWNLOAD_NOW, false)) {
            startDownloadFromNotification = true
        }
    }
}

@Composable
private fun HardikAudioApp(
    viewModel: HardikViewModel,
    uiState: com.example.data.HardikUiState,
    appOtaState: OtaManagerState,
    openUpdatesSignal: Int,
    startDownloadFromNotification: Boolean,
    onConsumeDownloadFlag: () -> Unit,
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_DASHBOARD
    val glass = LocalStudioGlass.current
    val context = LocalContext.current

    val hasPendingAppUpdate = appOtaState.status is OtaStatus.UpdateAvailable ||
        appOtaState.status is OtaStatus.ReadyToInstall ||
        appOtaState.status is OtaStatus.DownloadPaused

    LaunchedEffect(openUpdatesSignal) {
        if (openUpdatesSignal > 0) {
            navController.navigate(ROUTE_APP_UPDATE) {
                launchSingleTop = true
            }
        }
    }

    LaunchedEffect(startDownloadFromNotification) {
        if (startDownloadFromNotification) {
            onConsumeDownloadFlag()
            viewModel.startOrResumeAppDownload(context as? android.app.Activity)
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    StudioBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 700.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets.statusBars,
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = glass.glassSurfaceElevated,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            windowInsets = WindowInsets.navigationBars,
                            modifier = Modifier.border(
                                width = 1.dp,
                                color = glass.glassBorder,
                            ),
                        ) {
                            TopDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest.route == ROUTE_CONNECT_UPDATE && currentRoute == ROUTE_APP_UPDATE)
                                val label = stringResource(id = dest.labelRes)
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        val showBadge = dest.route == ROUTE_CONNECT_UPDATE && hasPendingAppUpdate
                                        BadgedBox(
                                            badge = {
                                                if (showBadge) {
                                                    Badge(containerColor = MaterialTheme.colorScheme.primary)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label,
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = glass.glassSurfaceElevated,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.navigationBars),
                        ) {
                            TopDestinations.forEach { dest ->
                                val selected = currentRoute == dest.route ||
                                    (dest.route == ROUTE_CONNECT_UPDATE && currentRoute == ROUTE_APP_UPDATE)
                                val label = stringResource(id = dest.labelRes)
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateTopLevel(dest.route) },
                                    icon = {
                                        val showBadge = dest.route == ROUTE_CONNECT_UPDATE && hasPendingAppUpdate
                                        BadgedBox(
                                            badge = {
                                                if (showBadge) {
                                                    Badge(containerColor = MaterialTheme.colorScheme.primary)
                                                }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = label,
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            style = MaterialTheme.typography.labelSmall,
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag(dest.testTag),
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        HardikNavHost(
                            navController = navController,
                            viewModel = viewModel,
                            uiState = uiState,
                            appOtaState = appOtaState,
                            hasPendingAppUpdate = hasPendingAppUpdate,
                            onNavigateTopLevel = ::navigateTopLevel,
                            onOpenAppUpdates = {
                                navController.navigate(ROUTE_APP_UPDATE) {
                                    launchSingleTop = true
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 600.dp)
                                .fillMaxHeight(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HardikNavHost(
    navController: NavHostController,
    viewModel: HardikViewModel,
    uiState: com.example.data.HardikUiState,
    appOtaState: OtaManagerState,
    hasPendingAppUpdate: Boolean,
    onNavigateTopLevel: (String) -> Unit,
    onOpenAppUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    NavHost(
        navController = navController,
        startDestination = ROUTE_DASHBOARD,
        modifier = modifier,
    ) {
        composable(ROUTE_DASHBOARD) {
            DashboardScreen(
                uiState = uiState,
                onCycleTheme = viewModel::cycleThemeMode,
                onSelectListeningMode = viewModel::setListeningMode,
                onSelectAncDepth = viewModel::setAncDepth,
                onToggleVocalEnhancement = viewModel::toggleVocalEnhancement,
                onToggleSpatialAudio = viewModel::toggleSpatialAudio,
                onSelectSpatialStage = viewModel::setSpatialStage,
                onToggleDynamicHeadTracking = viewModel::toggleDynamicHeadTracking,
                onSelectEqPreset = viewModel::selectEqPreset,
                onUpdateEqBand = viewModel::updateEqBand,
                onCycleGesture = viewModel::cycleGestureAction,
                onToggleRingBud = viewModel::toggleRingBud,
                onRunFitTest = viewModel::runEarTipFitTest,
                onToggleMultipoint = viewModel::toggleMultipoint,
                onSwitchMultipointDevice = viewModel::switchActiveMultipointDevice,
                onOpenNoiseControlScreen = { onNavigateTopLevel(ROUTE_NOISE_CONTROL) },
                onOpenDeviceDetailScreen = { onNavigateTopLevel(ROUTE_DEVICE_DETAIL) },
            )
        }

        composable(ROUTE_NOISE_CONTROL) {
            NoiseControlScreen(
                uiState = uiState,
                onBack = { onNavigateTopLevel(ROUTE_DASHBOARD) },
                onSelectListeningMode = viewModel::setListeningMode,
                onSelectAncDepth = viewModel::setAncDepth,
                onCustomAncDbChange = viewModel::setCustomAncDb,
                onToggleWindNoiseReduction = viewModel::toggleWindNoiseReduction,
                onToggleConversationAwareness = viewModel::toggleConversationAwareness,
                onRunCalibration = viewModel::runEarCanalCalibration,
            )
        }

        composable(ROUTE_CONNECT_UPDATE) {
            ConnectUpdateScreen(
                uiState = uiState,
                appOtaState = appOtaState,
                hasBluetoothPermission = viewModel.hasBluetoothPermission(),
                onBack = { onNavigateTopLevel(ROUTE_DASHBOARD) },
                onSelectDevice = viewModel::selectDevice,
                onReplayAnimation = viewModel::replayConnectAnimation,
                onSyncBluetooth = viewModel::syncBluetoothAudioDevices,
                onInstallOta = viewModel::installOtaUpdate,
                onOpenAppUpdates = onOpenAppUpdates,
            )
        }

        composable(ROUTE_DEVICE_DETAIL) {
            DeviceDetailScreen(
                uiState = uiState,
                appVersionName = appOtaState.installedVersionName,
                hasPendingAppUpdate = hasPendingAppUpdate,
                onBack = { onNavigateTopLevel(ROUTE_DASHBOARD) },
                onRunFitTest = viewModel::runEarTipFitTest,
                onToggleRingBud = viewModel::toggleRingBud,
                onCheckFirmware = {
                    viewModel.checkFirmwareStatus()
                    if (!uiState.otaState.isInstalled) {
                        onNavigateTopLevel(ROUTE_CONNECT_UPDATE)
                    }
                },
                onOpenAppUpdates = onOpenAppUpdates,
                onUnpairDevice = viewModel::unpairCurrentDevice,
                onReconnectDevice = viewModel::reconnectCurrentDevice,
            )
        }

        composable(ROUTE_APP_UPDATE) {
            AppUpdateScreen(
                otaState = appOtaState,
                onBack = { navController.popBackStack() },
                onCheckAgain = viewModel::checkAppUpdatesManual,
                onStartOrResumeDownload = viewModel::startOrResumeAppDownload,
                onPauseDownload = viewModel::pauseAppDownload,
                onInstallVerified = viewModel::installVerifiedAppUpdate,
                onRemindLater = viewModel::remindAppUpdateLater,
                onOpenUnknownSourcesSettings = {
                    runCatching { context.startActivity(viewModel.unknownSourcesSettingsIntent()) }
                },
                onToggleAutoUpdate = viewModel::setAutoAppUpdateEnabled,
                onSelectCheckInterval = viewModel::setAppUpdateInterval,
                onSaveManifestUrl = viewModel::saveAppManifestUrl,
                onRefreshPermissions = viewModel::refreshAppUpdatePermissions,
            )
        }
    }
}
