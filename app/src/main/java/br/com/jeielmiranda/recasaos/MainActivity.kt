package br.com.jeielmiranda.recasaos

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Dns
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import br.com.jeielmiranda.recasaos.ui.screens.ContainersScreen
import br.com.jeielmiranda.recasaos.ui.screens.DashboardScreen
import br.com.jeielmiranda.recasaos.ui.screens.LogsScreen
import br.com.jeielmiranda.recasaos.ui.screens.OnboardingScreen
import br.com.jeielmiranda.recasaos.ui.screens.ServersScreen
import br.com.jeielmiranda.recasaos.ui.screens.SettingsScreen
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlue
import br.com.jeielmiranda.recasaos.ui.theme.ElectricBlueSoft
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBg
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteBorder
import br.com.jeielmiranda.recasaos.ui.theme.GraphiteSurface
import br.com.jeielmiranda.recasaos.ui.theme.ReCasaOsTheme
import br.com.jeielmiranda.recasaos.ui.theme.TextSecondary
import br.com.jeielmiranda.recasaos.viewmodel.ControlCenterViewModel

enum class AppDestination(
    val route: String,
    @param:StringRes val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD("dashboard", R.string.nav_dashboard, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
    CONTAINERS("containers", R.string.nav_containers, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
    LOGS("logs", R.string.nav_logs, Icons.Filled.Terminal, Icons.Outlined.Terminal),
    SERVERS("servers", R.string.nav_servers, Icons.Filled.Dns, Icons.Outlined.Dns),
    SETTINGS("settings", R.string.nav_settings, Icons.Filled.Settings, Icons.Outlined.Settings)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)

        setContent {
            ReCasaOsTheme {
                val vm: ControlCenterViewModel = viewModel()
                ReCasaOsApp(viewModel = vm)
            }
        }
    }
}

@Composable
private fun ReCasaOsApp(viewModel: ControlCenterViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by rememberSaveable { mutableStateOf(AppDestination.DASHBOARD) }
    val density = LocalDensity.current
    val isImeVisible = WindowInsets.ime.getBottom(density) > 0

    // Polling ciente do ciclo de vida (pausa automaticamente em segundo plano)
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        viewModel.setForegroundActive(true)
    }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) {
        viewModel.setForegroundActive(false)
    }

    LaunchedEffect(currentTab) {
        viewModel.setLogsScreenVisible(currentTab == AppDestination.LOGS)
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    if (!state.serversLoaded) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = GraphiteBg
        ) {
            Box(contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = ElectricBlue)
            }
        }
        return
    }

    // Usa WindowInsets.systemBars no Scaffold + imePadding único no conteúdo (evita salto duplo do teclado)
    if (state.servers.isEmpty()) {
        Scaffold(
            containerColor = GraphiteBg,
            contentWindowInsets = WindowInsets.systemBars,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                OnboardingScreen(
                    addressCheck = state.addressCheck,
                    loginAttempt = state.loginAttempt,
                    onCheckAddress = viewModel::checkServerAddress,
                    onLoginAndConnect = { name, url, username, password ->
                        viewModel.loginAndSaveServer(
                            editingId = null,
                            name = name,
                            rawUrl = url,
                            username = username,
                            password = password,
                            activateImmediately = true,
                            onSaved = { currentTab = AppDestination.DASHBOARD }
                        )
                    },
                    onResetForm = viewModel::resetServerFormState,
                    onResetLoginError = viewModel::resetLoginError,
                    onSubmitTwoFactor = viewModel::submitTwoFactorCode
                )
            }
        }
        return
    }

    BackHandler(enabled = currentTab != AppDestination.DASHBOARD) {
        currentTab = AppDestination.DASHBOARD
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(GraphiteBg)
    ) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            containerColor = GraphiteBg,
            contentWindowInsets = WindowInsets.systemBars,
            snackbarHost = {
                SnackbarHost(snackbarHostState) { data ->
                    Snackbar(
                        snackbarData = data,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurface
                    )
                }
            },
            bottomBar = {
                if (!useRail) {
                    // Oculta a barra inferior enquanto o teclado está aberto para não empurrar a lista
                    AnimatedVisibility(
                        visible = !isImeVisible,
                        enter = expandVertically(tween(150)),
                        exit = shrinkVertically(tween(150))
                    ) {
                        Surface(color = GraphiteSurface) {
                            Box {
                                HorizontalDivider(color = GraphiteBorder)
                                NavigationBar(
                                    containerColor = GraphiteSurface,
                                    tonalElevation = 0.dp
                                ) {
                                    AppDestination.entries.forEach { dest ->
                                        val selected = currentTab == dest
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { currentTab = dest },
                                            icon = {
                                                Icon(
                                                    imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                    contentDescription = stringResource(dest.labelRes)
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = stringResource(dest.labelRes),
                                                    maxLines = 1,
                                                    style = MaterialTheme.typography.labelSmall
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = ElectricBlue,
                                                selectedTextColor = ElectricBlue,
                                                indicatorColor = ElectricBlueSoft,
                                                unselectedIconColor = TextSecondary,
                                                unselectedTextColor = TextSecondary
                                            ),
                                            modifier = Modifier.testTag("nav_${dest.route}")
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .imePadding()
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = GraphiteSurface
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = currentTab == dest
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(dest.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = ElectricBlue,
                                    selectedTextColor = ElectricBlue,
                                    indicatorColor = ElectricBlueSoft,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                    VerticalDivider(color = GraphiteBorder)
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = currentTab,
                        animationSpec = tween(durationMillis = 180),
                        label = "tab_crossfade",
                        modifier = Modifier
                            .widthIn(max = 840.dp)
                            .fillMaxSize()
                    ) { tab ->
                        when (tab) {
                            AppDestination.DASHBOARD -> DashboardScreen(
                                state = state,
                                onRefresh = { viewModel.refreshNow(silent = false) },
                                onOpenServers = { currentTab = AppDestination.SERVERS },
                                onOpenContainers = { currentTab = AppDestination.CONTAINERS },
                                onOpenLogsForContainer = { container ->
                                    viewModel.selectLogContainer(container.id)
                                    currentTab = AppDestination.LOGS
                                }
                            )
                            AppDestination.CONTAINERS -> ContainersScreen(
                                state = state,
                                onSearchChange = viewModel::updateContainerSearch,
                                onFilterChange = viewModel::updateContainerFilter,
                                onRefresh = { viewModel.refreshNow(silent = false) },
                                onAction = viewModel::executeContainerAction,
                                onOpenLogs = { container ->
                                    viewModel.selectLogContainer(container.id)
                                    currentTab = AppDestination.LOGS
                                },
                                onOpenCompose = viewModel::openComposeEditor,
                                onComposeDraftChange = viewModel::updateComposeDraft,
                                onComposeReload = viewModel::reloadComposeYaml,
                                onComposeDiscard = viewModel::discardComposeChanges,
                                onComposeSave = viewModel::saveComposeYaml,
                                onComposeClose = viewModel::closeComposeEditor,
                                onNotify = viewModel::emitMessage
                            )
                            AppDestination.LOGS -> LogsScreen(
                                state = state,
                                onSelectContainer = viewModel::selectLogContainer,
                                onSearchChange = viewModel::updateLogSearch,
                                onToggleAutoRefresh = viewModel::toggleLogsAutoRefresh,
                                onRefreshLogs = viewModel::refreshLogs,
                                onNotify = viewModel::emitMessage
                            )
                            AppDestination.SERVERS -> ServersScreen(
                                state = state,
                                onActivate = { server ->
                                    viewModel.activateServer(server)
                                    currentTab = AppDestination.DASHBOARD
                                },
                                onDelete = viewModel::deleteServer,
                                onCheckAddress = viewModel::checkServerAddress,
                                onLoginAndSave = viewModel::loginAndSaveServer,
                                onResetForm = viewModel::resetServerFormState,
                                onResetLoginError = viewModel::resetLoginError,
                                onSubmitTwoFactor = viewModel::submitTwoFactorCode
                            )
                            AppDestination.SETTINGS -> SettingsScreen(
                                state = state,
                                onPollingIntervalChange = viewModel::setPollingInterval,
                                onConfirmBeforeStopChange = viewModel::setConfirmBeforeStop,
                                onCompactCardsChange = viewModel::setCompactCards,
                                onAutoScrollLogsChange = viewModel::setAutoScrollLogs,
                                onClearHistory = viewModel::clearMetricHistory
                            )
                        }
                    }
                }
            }
        }
    }
}
