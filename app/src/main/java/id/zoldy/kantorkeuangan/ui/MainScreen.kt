package id.zoldy.kantorkeuangan.ui

import android.widget.Toast
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument

private data class NavItem(val route: String, val label: String, val icon: ImageVector)

private val NAV_ITEMS = listOf(
    NavItem("dashboard", "Ringkasan", Icons.Default.Home),
    NavItem("transactions", "Transaksi", Icons.Default.List),
    NavItem("export", "Ekspor", Icons.Default.Share),
    NavItem("settings", "Atur", Icons.Default.Settings)
)

@Composable
fun MainScreen(vm: FinanceViewModel = viewModel()) {
    val updateVm: UpdateViewModel = viewModel()
    val settingsVm: SettingsViewModel = viewModel()
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = route in NAV_ITEMS.map { it.route }
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(Unit) {
        updateVm.checkIfNeeded()
        vm.runDueRecurring()
    }

    val updateInfo by updateVm.available.collectAsStateWithLifecycle()
    val updateMessage by updateVm.message.collectAsStateWithLifecycle()
    LaunchedEffect(updateMessage) {
        val msg = updateMessage ?: return@LaunchedEffect
        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
        updateVm.clearMessage()
    }
    updateInfo?.let { info ->
        UpdateDialog(
            info = info,
            onDownload = { updateVm.download() },
            onSnooze = { updateVm.snooze() },
            onOpenBrowser = { updateVm.openInBrowser() },
            onDismiss = { updateVm.dismiss() }
        )
    }

    val pendingUndo by vm.pendingUndo.collectAsStateWithLifecycle()
    LaunchedEffect(pendingUndo?.id) {
        if (pendingUndo == null) return@LaunchedEffect
        val result = snackbarHostState.showSnackbar(
            message = "Transaksi dihapus",
            actionLabel = "Urungkan",
            duration = SnackbarDuration.Long
        )
        if (result == SnackbarResult.ActionPerformed) vm.undoDelete() else vm.commitDelete()
    }

    val notice by vm.notice.collectAsStateWithLifecycle()
    LaunchedEffect(notice) {
        val msg = notice ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        vm.clearNotice()
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                    NAV_ITEMS.forEach { item ->
                        NavigationBarItem(
                            selected = route == item.route,
                            onClick = {
                                nav.navigate(item.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(item.icon, contentDescription = item.label) },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = "splash",
            modifier = Modifier.padding(padding)
        ) {
            composable("splash") {
                SplashScreen {
                    nav.navigate("dashboard") {
                        popUpTo("splash") { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }
            composable("dashboard") {
                DashboardScreen(
                    vm = vm,
                    onAdd = { nav.navigate("add") },
                    onOpen = { nav.navigate("edit/${it.id}") }
                )
            }
            composable("transactions") {
                TransactionsScreen(
                    vm = vm,
                    onAdd = { nav.navigate("add") },
                    onOpen = { nav.navigate("edit/${it.id}") }
                )
            }
            composable("export") {
                ExportScreen(vm = vm)
            }
            composable("settings") {
                SettingsScreen(
                    vm = vm,
                    settingsVm = settingsVm,
                    updateVm = updateVm,
                    onOpenBudgets = { nav.navigate("budgets") },
                    onOpenRecurring = { nav.navigate("recurring") },
                    onOpenCategories = { nav.navigate("categories") },
                    onOpenBackup = { nav.navigate("backup") },
                    onOpenReport = { nav.navigate("report") }
                )
            }
            composable("budgets") {
                BudgetsScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("recurring") {
                RecurringScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onEdit = { id -> nav.navigate(if (id == null) "recurring/edit" else "recurring/edit?id=$id") }
                )
            }
            composable(
                route = "recurring/edit?id={id}",
                arguments = listOf(navArgument("id") {
                    type = NavType.LongType
                    defaultValue = 0L
                })
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                RecurringEditScreen(
                    vm = vm,
                    templateId = id.takeIf { it != 0L },
                    onBack = { nav.popBackStack() }
                )
            }
            composable("categories") {
                CategoriesScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("backup") {
                BackupScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable("report") {
                ReportScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable(
                route = "add?duplicateId={duplicateId}",
                arguments = listOf(navArgument("duplicateId") {
                    type = NavType.LongType
                    defaultValue = 0L
                })
            ) { entry ->
                val duplicateId = entry.arguments?.getLong("duplicateId") ?: 0L
                AddEditScreen(
                    vm = vm,
                    transactionId = null,
                    duplicateId = duplicateId.takeIf { it != 0L },
                    onBack = { nav.popBackStack() },
                    onSaved = {
                        // Setelah duplikat disimpan, kembali ke layar sebelum edit sumber.
                        if (nav.previousBackStackEntry?.destination?.route == "edit/{id}") {
                            nav.popBackStack()
                        }
                        nav.popBackStack()
                    },
                    onDuplicate = { nav.navigate("add?duplicateId=$it") }
                )
            }
            composable(
                route = "edit/{id}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                val id = entry.arguments?.getLong("id") ?: 0L
                AddEditScreen(
                    vm = vm,
                    transactionId = id,
                    onBack = { nav.popBackStack() },
                    onSaved = { nav.popBackStack() },
                    onDuplicate = { nav.navigate("add?duplicateId=$it") }
                )
            }
        }
    }
}
