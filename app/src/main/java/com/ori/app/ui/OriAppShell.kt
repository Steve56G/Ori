package com.ori.app.ui

import android.Manifest
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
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
import androidx.compose.ui.platform.LocalContext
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
import com.ori.app.ui.components.AddMemberDialog
import com.ori.app.ui.navigation.OriDestination
import com.ori.app.ui.screens.CreateReminderScreen
import com.ori.app.ui.screens.HomeScreen
import com.ori.app.ui.screens.HouseSettingsScreen
import com.ori.app.ui.screens.RemindersScreen

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OriAppShell(viewModel: OriViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = OriDestination.fromRoute(navBackStackEntry?.destination?.route)

    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var showAddMemberDialog by rememberSaveable { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refreshPermissionsAndWifi()
    }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.refreshPermissionsAndWifi()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val requestMissingPermissions = {
        val toRequest = buildList {
            add(Manifest.permission.ACCESS_FINE_LOCATION)
            add(Manifest.permission.ACCESS_COARSE_LOCATION)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(toRequest)
    }

    val openLocationSettings = {
        context.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
    }

    val navigateTopLevel: (OriDestination) -> Unit = { target ->
        navController.navigate(target.route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    if (currentDestination == OriDestination.HOME) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Ori",
                                style = MaterialTheme.typography.headlineSmall
                            )
                        }
                    } else {
                        Text(
                            text = currentDestination.label,
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                },
                navigationIcon = {
                    if (!currentDestination.showsBottomBar) {
                        IconButton(onClick = { navController.popBackStack() }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Indietro"
                            )
                        }
                    }
                },
                actions = {
                    if (currentDestination.showsRefreshAction) {
                        IconButton(onClick = { viewModel.refreshData() }) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Ricarica dati e Wi-Fi"
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            if (currentDestination.showsBottomBar) {
                NavigationBar {
                    OriDestination.topLevelTabs.forEach { tab ->
                        val icon = when (tab) {
                            OriDestination.HOME -> Icons.Rounded.Home
                            OriDestination.REMINDERS -> Icons.Rounded.Checklist
                            OriDestination.HOUSE_SETTINGS -> Icons.Rounded.Router
                            OriDestination.CREATE_REMINDER -> Icons.Rounded.Add
                        }
                        NavigationBarItem(
                            selected = currentDestination == tab,
                            onClick = { navigateTopLevel(tab) },
                            icon = { Icon(imageVector = icon, contentDescription = null) },
                            label = { Text(tab.label) }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (currentDestination == OriDestination.REMINDERS) {
                FloatingActionButton(
                    onClick = { navController.navigate(OriDestination.CREATE_REMINDER.route) }
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Nuovo promemoria"
                    )
                }
            }
        },
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = OriDestination.HOME.route,
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            composable(OriDestination.HOME.route) {
                HomeScreen(
                    state = state,
                    onRefresh = { viewModel.refreshData() },
                    onRequestPermissions = requestMissingPermissions,
                    onOpenLocationSettings = openLocationSettings,
                    onSimulateReturnHome = { viewModel.simulateReturnHome() },
                    onStopSpeaking = { viewModel.stopSpeaking() },
                    onToggleReminderCompleted = { id, completed ->
                        viewModel.toggleReminderCompleted(id, completed)
                    },
                    onReturnToOwner = { viewModel.returnToOwnerProfile() },
                    onNavigateToReminders = { navigateTopLevel(OriDestination.REMINDERS) },
                    onNavigateToHouseSettings = { navigateTopLevel(OriDestination.HOUSE_SETTINGS) }
                )
            }

            composable(OriDestination.REMINDERS.route) {
                RemindersScreen(
                    state = state,
                    onSelectMemberFilter = { viewModel.setMemberFilter(it) },
                    onToggleShowCompleted = { viewModel.setShowCompletedReminders(it) },
                    onToggleReminderCompleted = { id, completed ->
                        viewModel.toggleReminderCompleted(id, completed)
                    },
                    onDeleteReminder = { viewModel.deleteReminder(it) }
                )
            }

            composable(OriDestination.HOUSE_SETTINGS.route) {
                HouseSettingsScreen(
                    state = state,
                    onRequestPermissions = requestMissingPermissions,
                    onOpenLocationSettings = openLocationSettings,
                    onSetHomeWifi = { viewModel.saveCurrentWifiAsHome() },
                    onAddMeshBssid = { viewModel.addCurrentBssidToMesh() },
                    onClearHomeWifi = { viewModel.clearHomeWifi() },
                    onSelectCooldown = { viewModel.setCooldownMinutes(it) },
                    onResetCooldown = { viewModel.resetCooldown() },
                    onAssumeMember = { viewModel.assumeMember(it) },
                    onReturnToOwner = { viewModel.returnToOwnerProfile() },
                    onDeleteMember = { viewModel.deleteMember(it) },
                    onOpenAddMember = { showAddMemberDialog = true },
                    onToggleChiefMode = { viewModel.toggleChiefMode() },
                    onDisableChiefMode = { viewModel.disableChiefMode() }
                )
            }

            composable(OriDestination.CREATE_REMINDER.route) {
                CreateReminderScreen(
                    members = state.members,
                    currentUser = state.currentUser,
                    onSaveReminder = { title, memberId, triggerOnReturn, privato ->
                        viewModel.addReminder(title, memberId, triggerOnReturn, privato)
                        navController.popBackStack()
                    }
                )
            }
        }
    }

    if (showAddMemberDialog) {
        AddMemberDialog(
            members = state.members,
            currentUser = state.currentUser,
            isChiefMode = state.isChiefMode,
            onDismiss = { showAddMemberDialog = false },
            onConfirm = { name, creatorIdOverride ->
                viewModel.addMember(name, creatorIdOverride)
                showAddMemberDialog = false
            }
        )
    }
}
