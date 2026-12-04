package com.campusconnect

import android.Manifest
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.Bundle
import android.os.CancellationSignal
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.campusconnect.ui.accounts.AccountsScreen
import com.campusconnect.ui.accounts.AccountsViewModel
import com.campusconnect.ui.activity.ActivityScreen
import com.campusconnect.ui.activity.ActivityViewModel
import com.campusconnect.ui.dashboard.DashboardScreen
import com.campusconnect.ui.dashboard.DashboardViewModel
import com.campusconnect.ui.navigation.TopLevelDestination
import com.campusconnect.ui.settings.SettingsScreen
import com.campusconnect.ui.settings.SettingsViewModel
import com.campusconnect.ui.theme.CampusConnectTheme
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settingsViewModel: SettingsViewModel = hiltViewModel()
            val settingsState by settingsViewModel.uiState.collectAsStateWithLifecycle()

            CampusConnectTheme(themeMode = settingsState.settings.themeMode) {
                val biometricRequired = settingsState.settings.biometricLockEnabled
                var isUnlocked by remember(biometricRequired) { mutableStateOf(!biometricRequired) }

                if (biometricRequired && !isUnlocked) {
                    BiometricLockGate(
                        onAuthenticated = { isUnlocked = true }
                    )
                } else {
                    CampusConnectScaffold(settingsViewModel = settingsViewModel)
                }
            }
        }
    }
}

@Composable
private fun CampusConnectScaffold(settingsViewModel: SettingsViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val dashboardViewModel: DashboardViewModel = hiltViewModel()
    var showSettingsDialog by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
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

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(
                containerColor = MaterialTheme.colorScheme.background,
                tonalElevation = 0.dp
            ) {
                TopLevelDestination.entries.forEach { dest ->
                    val selected = currentDestination?.hierarchy?.any { it.route == dest.route } == true
                    NavigationBarItem(
                        selected = selected,
                        onClick = { navigateTopLevel(dest.route) },
                        icon = {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label
                            )
                        },
                        label = { Text(dest.label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = TopLevelDestination.HOME.route,
            enterTransition = { EnterTransition.None },
            exitTransition = { ExitTransition.None },
            popEnterTransition = { EnterTransition.None },
            popExitTransition = { ExitTransition.None },
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(TopLevelDestination.HOME.route) {
                val state by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                DashboardScreen(
                    uiState = state,
                    onToggleAutoLogin = dashboardViewModel::toggleAutoLogin,
                    onAuthenticateClick = dashboardViewModel::onAuthenticateClicked,
                    onDisconnectClick = dashboardViewModel::onDisconnectClicked,
                    onSelectAccount = dashboardViewModel::authenticateWithAccount,
                    onDismissAccountPicker = dashboardViewModel::dismissAccountPicker,
                    onOpenManualPortal = dashboardViewModel::openManualPortal,
                    onCloseManualPortal = dashboardViewModel::closeManualPortal,
                    onManualPortalDone = dashboardViewModel::onManualPortalDone,
                    onRefreshNetwork = dashboardViewModel::refreshNetwork,
                    onOpenSettings = { showSettingsDialog = true },
                    onNavigateToActivity = { navigateTopLevel(TopLevelDestination.ACTIVITY.route) },
                    viewModel = dashboardViewModel
                )
            }

            composable(TopLevelDestination.ACCOUNTS.route) {
                val vm: AccountsViewModel = hiltViewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                AccountsScreen(
                    uiState = state,
                    onSetSelectionMode = vm::setSelectionMode,
                    onAddAccount = vm::addAccount,
                    onUpdateAccount = vm::updateAccount,
                    onSetEnabled = vm::setAccountEnabled,
                    onSetDefault = vm::setDefaultAccount,
                    onMoveUp = vm::movePriorityUp,
                    onMoveDown = vm::movePriorityDown,
                    onDeleteAccount = vm::deleteAccount,
                    onTestCredentials = vm::testCredentials,
                    onClearMessages = vm::clearMessages
                )
            }

            composable(TopLevelDestination.ACTIVITY.route) {
                val vm: ActivityViewModel = hiltViewModel()
                val state by vm.uiState.collectAsStateWithLifecycle()
                ActivityScreen(
                    uiState = state,
                    onSelectFilter = vm::setFilter,
                    onSelectEvent = vm::selectEvent,
                    onClearHistory = vm::clearHistory,
                    onBuildDiagnosticsReport = vm::buildDiagnosticsReport
                )
            }
        }
    }

    if (showSettingsDialog) {
        val state by settingsViewModel.uiState.collectAsStateWithLifecycle()
        Dialog(
            onDismissRequest = { showSettingsDialog = false },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            androidx.compose.material3.Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    SettingsScreen(
                        uiState = state,
                        onSetAutoLogin = settingsViewModel::setAutoLogin,
                        onSetPersistentMonitor = settingsViewModel::setPersistentMonitoring,
                        onTogglePauseAutomation = settingsViewModel::togglePauseAutomation,
                        onSetSelectionMode = settingsViewModel::setAccountSelectionMode,
                        onSetDefaultAccount = settingsViewModel::setDefaultAccount,
                        onSetRetryLimit = settingsViewModel::setRetryLimit,
                        onSetRetryCooldown = settingsViewModel::setRetryCooldown,
                        onSetNotifySuccess = settingsViewModel::setNotifySuccess,
                        onSetNotifyFailure = settingsViewModel::setNotifyFailure,
                        onSetNotifyDetection = settingsViewModel::setNotifyDetection,
                        onSetNotifyManual = settingsViewModel::setNotifyManual,
                        onSetRetentionDays = settingsViewModel::setRetentionDays,
                        onSetProbeUrl = settingsViewModel::setProbeUrl,
                        onSetThemeMode = settingsViewModel::setThemeMode,
                        onTestConnectivityProbe = settingsViewModel::testConnectivityProbe,
                        onClearCredentials = settingsViewModel::clearAllCredentials,
                        onClearHistory = settingsViewModel::clearActivityHistory,
                        onBuildDiagnosticsReport = settingsViewModel::buildDiagnosticsReport,
                        onDismissBanner = settingsViewModel::dismissBanner,
                        onSetBiometricLock = settingsViewModel::setBiometricLock,
                        onSetMuteAllNotifications = settingsViewModel::setMuteAllNotifications,
                        onClose = { showSettingsDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun BiometricLockGate(onAuthenticated: () -> Unit) {
    val context = LocalContext.current
    var errorText by remember { mutableStateOf<String?>(null) }

    fun triggerPrompt() {
        val builder = BiometricPrompt.Builder(context)
            .setTitle("Unlock gimmewifi")
            .setSubtitle("Verify your identity to continue")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }

        val prompt = builder.build()
        prompt.authenticate(
            CancellationSignal(),
            ContextCompat.getMainExecutor(context),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                    onAuthenticated()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                    errorText = errString?.toString() ?: "Authentication required"
                }

                override fun onAuthenticationFailed() {
                    errorText = "Authentication failed. Try again."
                }
            }
        )
    }

    LaunchedEffect(Unit) {
        triggerPrompt()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "LOCKED",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.primary
        )
        errorText?.let {
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(20.dp))
        OutlinedButton(
            onClick = { triggerPrompt() },
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        ) {
            Text("UNLOCK")
        }
    }
}
