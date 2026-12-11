package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.local.ExpenseWithCategory
import com.example.ui.screens.AddIncomeSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.BudgetProfileScreen
import com.example.ui.screens.ExpenseHistoryScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.QuickAddExpenseSheet
import com.example.ui.theme.CampusLedgerTheme
import com.example.ui.viewmodel.LedgerViewModel
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROUTE_HOME = "home"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_ANALYTICS = "analytics"
private const val ROUTE_BUDGET = "budget"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_DESTINATIONS = listOf(
    NavDestination(ROUTE_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(ROUTE_HISTORY, "History", Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong),
    NavDestination(ROUTE_ANALYTICS, "Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    NavDestination(ROUTE_BUDGET, "Budget", Icons.Rounded.Tune, Icons.Outlined.Tune)
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CampusLedgerApp()
        }
    }
}

@Composable
fun CampusLedgerApp(viewModel: LedgerViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }

    var showQuickAdd by remember { mutableStateOf(false) }
    var quickAddCategoryId by remember { mutableStateOf<Long?>(null) }
    var editingExpense by remember { mutableStateOf<ExpenseWithCategory?>(null) }
    var showAddIncome by remember { mutableStateOf(false) }
    var exportFilteredOnly by remember { mutableStateOf(false) }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportFilteredCsv(uri, useFiltered = exportFilteredOnly)
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMonthlyPdf(uri, useFiltered = exportFilteredOnly)
        }
    }

    fun launchCsvExport(filteredOnly: Boolean) {
        exportFilteredOnly = filteredOnly
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        csvExportLauncher.launch("CampusLedger_Expenses_$stamp.csv")
    }

    fun launchPdfExport(filteredOnly: Boolean) {
        exportFilteredOnly = filteredOnly
        val stamp = SimpleDateFormat("yyyyMMdd_HHmm", Locale.US).format(Date())
        pdfExportLauncher.launch("CampusLedger_Report_$stamp.pdf")
    }

    fun navigateToTab(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) {
                saveState = true
            }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    CampusLedgerTheme(themeMode = uiState.preferences.themeMode) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp
                        ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label, style = MaterialTheme.typography.labelSmall) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    if (!useNavigationRail) {
                        ExtendedFloatingActionButton(
                            onClick = {
                                editingExpense = null
                                quickAddCategoryId = null
                                showQuickAdd = true
                            },
                            icon = { Icon(Icons.Rounded.Add, contentDescription = "Quick add expense") },
                            text = { Text("Quick Add") },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_quick_add")
                        )
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                FloatingActionButton(
                                    onClick = {
                                        editingExpense = null
                                        quickAddCategoryId = null
                                        showQuickAdd = true
                                    },
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier
                                        .padding(vertical = 8.dp)
                                        .testTag("rail_quick_add")
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Quick add expense")
                                }
                            }
                        ) {
                            TOP_DESTINATIONS.forEach { dest ->
                                val selected = currentRoute == dest.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(dest.route) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = dest.label
                                        )
                                    },
                                    label = { Text(dest.label) },
                                    modifier = Modifier.testTag("nav_${dest.route}")
                                )
                            }
                        }
                    }

                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_HOME,
                        modifier = Modifier.weight(1f)
                    ) {
                        composable(ROUTE_HOME) {
                            HomeDashboardScreen(
                                uiState = uiState,
                                onQuickAddClick = { catId ->
                                    editingExpense = null
                                    quickAddCategoryId = catId
                                    showQuickAdd = true
                                },
                                onAddIncomeClick = { showAddIncome = true },
                                onExpenseClick = { item ->
                                    editingExpense = item
                                    quickAddCategoryId = item.expense.categoryId
                                    showQuickAdd = true
                                },
                                onSettleSplit = { id -> viewModel.toggleSplitSettled(id, true) },
                                onViewAllHistory = { navigateToTab(ROUTE_HISTORY) },
                                onToggleTheme = { mode -> viewModel.updateThemeMode(mode) }
                            )
                        }

                        composable(ROUTE_HISTORY) {
                            ExpenseHistoryScreen(
                                uiState = uiState,
                                onSearchChange = viewModel::updateSearchQuery,
                                onDatePresetChange = viewModel::updateDatePreset,
                                onToggleCategoryFilter = viewModel::toggleCategoryFilter,
                                onTogglePaymentFilter = viewModel::togglePaymentModeFilter,
                                onAmountRangeChange = viewModel::updateAmountRange,
                                onSelectTagFilter = viewModel::selectTagFilter,
                                onToggleRecurringFilter = viewModel::toggleRecurringFilter,
                                onToggleSplitsFilter = viewModel::toggleSplitsFilter,
                                onClearFilters = viewModel::clearAllFilters,
                                onExpenseClick = { item ->
                                    editingExpense = item
                                    quickAddCategoryId = item.expense.categoryId
                                    showQuickAdd = true
                                },
                                onAddIncomeClick = { showAddIncome = true },
                                onDeleteIncome = viewModel::deleteIncome,
                                onToggleSplitSettled = viewModel::toggleSplitSettled,
                                onExportCsv = { launchCsvExport(filteredOnly = true) },
                                onExportPdf = { launchPdfExport(filteredOnly = true) }
                            )
                        }

                        composable(ROUTE_ANALYTICS) {
                            AnalyticsScreen(
                                uiState = uiState,
                                onSelectTimeframe = viewModel::setTrendTimeframe,
                                onExportCsv = { launchCsvExport(filteredOnly = false) },
                                onExportPdf = { launchPdfExport(filteredOnly = false) }
                            )
                        }

                        composable(ROUTE_BUDGET) {
                            BudgetProfileScreen(
                                uiState = uiState,
                                onUpdateProfile = viewModel::updateProfile,
                                onUpdateTheme = viewModel::updateThemeMode,
                                onUpdateCurrency = viewModel::updateCurrency,
                                onUpdateDefaultPayment = viewModel::updateDefaultPaymentMode,
                                onUpdateBudgets = viewModel::updateBudgets,
                                onUpdateAlerts = viewModel::updateAlerts,
                                onAddCustomCategory = viewModel::addCustomCategory,
                                onUpdateCategoryCap = viewModel::updateCategoryCap,
                                onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                onAddIncomeClick = { showAddIncome = true },
                                onExportAllCsv = { launchCsvExport(filteredOnly = false) },
                                onExportMonthlyPdf = { launchPdfExport(filteredOnly = false) },
                                onClearAllData = viewModel::clearAllTransactions
                            )
                        }
                    }
                }
            }
        }

        if (showQuickAdd) {
            QuickAddExpenseSheet(
                categories = uiState.categories,
                currency = uiState.preferences.currency,
                defaultPaymentMode = uiState.preferences.defaultPaymentMode,
                preselectedCategoryId = quickAddCategoryId,
                editingItem = editingExpense,
                onCreateCameraUri = viewModel::createCameraReceiptUri,
                onPersistReceipt = viewModel::persistReceiptImage,
                onSave = viewModel::saveExpense,
                onDelete = viewModel::deleteExpense,
                onDismiss = {
                    showQuickAdd = false
                    editingExpense = null
                    quickAddCategoryId = null
                }
            )
        }

        if (showAddIncome) {
            AddIncomeSheet(
                currency = uiState.preferences.currency,
                onSave = { amount, source, title, notes, ts, recurring ->
                    viewModel.saveIncome(
                        amount = amount,
                        sourceType = source,
                        title = title,
                        notes = notes,
                        timestamp = ts,
                        isRecurring = recurring
                    )
                },
                onDismiss = { showAddIncome = false }
            )
        }
    }
}
