package com.example.ui.navigation

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ui.components.RolePillButton
import com.example.ui.screens.ArchitectureScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ModuleWorkspaceScreen
import com.example.ui.state.MarketsViewModel

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketsOsApp(viewModel: MarketsViewModel) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppRoutes.DASHBOARD
    val snackbarHostState = remember { SnackbarHostState() }
    var showResetConfirm by remember { mutableStateOf(false) }

    val primaryRoutes = remember { primaryNavItems.map { it.route }.toSet() }
    val isSecondary = currentRoute !in primaryRoutes

    LaunchedEffect(uiState.feedbackMessage) {
        val msg = uiState.feedbackMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearFeedback()
        }
    }

    val navigateTo: (String) -> Unit = { route ->
        if (route in primaryRoutes) {
            navController.navigate(route) {
                popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                launchSingleTop = true
                restoreState = true
            }
        } else {
            navController.navigate(route) { launchSingleTop = true }
        }
    }

    if (uiState.recoveryWarningMessage != null) {
        AlertDialog(
            onDismissRequest = { viewModel.dismissRecoveryWarning() },
            icon = {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "تحذير استعادة البيانات",
                    tint = MaterialTheme.colorScheme.error,
                )
            },
            title = { Text("تنبيه استعادة البيانات المحلية") },
            text = { Text(uiState.recoveryWarningMessage.orEmpty()) },
            confirmButton = {
                TextButton(
                    onClick = { viewModel.dismissRecoveryWarning() },
                    modifier = Modifier.testTag("dismiss_recovery_dialog_button"),
                ) { Text("فهمت") }
            },
        )
    }

    if (showResetConfirm) {
        AlertDialog(
            onDismissRequest = { showResetConfirm = false },
            title = { Text("إعادة ضبط البيانات التجريبية") },
            text = { Text("سيتم إرجاع جميع الأرصدة والعمليات إلى الأرصدة الافتتاحية المرجعية (القسم 6).") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showResetConfirm = false
                        viewModel.resetDemoData()
                    },
                    modifier = Modifier.testTag("confirm_reset_button"),
                ) { Text("تأكيد التصفير") }
            },
            dismissButton = {
                TextButton(onClick = { showResetConfirm = false }) { Text("إلغاء") }
            },
        )
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                    navigationIcon = {
                        if (isSecondary) {
                            IconButton(
                                onClick = { navController.popBackStack() },
                                modifier = Modifier.testTag("topbar_back_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = "رجوع",
                                )
                            }
                        }
                    },
                    title = {
                        Text(
                            text = if (isSecondary) "تفاصيل القسم" else "Markets OS",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        )
                    },
                    actions = {
                        RolePillButton(
                            role = uiState.snapshot.currentUser.role,
                            onClick = { viewModel.toggleRole() },
                        )
                        IconButton(
                            onClick = { showResetConfirm = true },
                            modifier = Modifier.testTag("topbar_reset_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "إعادة ضبط البيانات التجريبية",
                            )
                        }
                    },
                )
            },
            bottomBar = {
                if (!useRail && !isSecondary) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        primaryNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.labelAr,
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.labelAr,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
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
                if (useRail && !isSecondary) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        primaryNavItems.forEach { item ->
                            val selected = currentRoute == item.route
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navigateTo(item.route) },
                                modifier = Modifier.testTag(item.testTag),
                                icon = {
                                    Icon(
                                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                                        contentDescription = item.labelAr,
                                    )
                                },
                                label = { Text(item.labelAr, maxLines = 1) },
                            )
                        }
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = AppRoutes.DASHBOARD,
                    modifier = Modifier.weight(1f),
                ) {
                    composable(AppRoutes.DASHBOARD) {
                        DashboardScreen(
                            uiState = uiState,
                            onNavigate = navigateTo,
                            onRunScenario = { viewModel.runReferenceScenario() },
                            onResetDemo = { showResetConfirm = true },
                        )
                    }
                    composable(AppRoutes.ARCHITECTURE) {
                        ArchitectureScreen(
                            uiState = uiState,
                            onRunScenario = { viewModel.runReferenceScenario() },
                            onSimulateBackup = { viewModel.triggerSimulatedBackup() },
                        )
                    }
                    listOf(
                        AppRoutes.POS,
                        AppRoutes.INVENTORY,
                        AppRoutes.FINANCE,
                        AppRoutes.REPORTS,
                        AppRoutes.PURCHASES,
                        AppRoutes.CUSTOMERS,
                        AppRoutes.RETURNS,
                        AppRoutes.SHIFTS,
                    ).forEach { route ->
                        composable(route) {
                            ModuleWorkspaceScreen(route = route, uiState = uiState)
                        }
                    }
                }
            }
        }
    }
}
