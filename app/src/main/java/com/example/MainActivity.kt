package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.outlined.Analytics
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Savings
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
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.autodetect.TransactionNotificationListenerService
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.firebase.FirestoreLedgerRepository
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.authStateFlow
import com.example.ui.auth.signOutFromFirebase
import com.example.ui.screens.AddIncomeSheet
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.AutoDetectAlertsSheet
import com.example.ui.screens.BudgetProfileScreen
import com.example.ui.screens.ExpenseHistoryScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.QuickExpenseScreen
import com.example.ui.theme.CampusLedgerTheme
import com.example.ui.viewmodel.LedgerViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.MutableStateFlow
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val ROUTE_HOME = "home"
private const val ROUTE_HISTORY = "history"
private const val ROUTE_GOALS = "goals"
private const val ROUTE_ANALYTICS = "analytics"
private const val ROUTE_BUDGET = "budget"
private const val ROUTE_QUICK_LOG = "quick_log"

private data class NavDestination(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

private val TOP_DESTINATIONS = listOf(
    NavDestination(ROUTE_HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home),
    NavDestination(
        ROUTE_HISTORY,
        "History",
        Icons.AutoMirrored.Rounded.ReceiptLong,
        Icons.AutoMirrored.Outlined.ReceiptLong
    ),
    NavDestination(ROUTE_GOALS, "Goals", Icons.Rounded.Savings, Icons.Outlined.Savings),
    NavDestination(ROUTE_ANALYTICS, "Analytics", Icons.Rounded.Analytics, Icons.Outlined.Analytics),
    NavDestination(ROUTE_BUDGET, "Budget", Icons.Rounded.Tune, Icons.Outlined.Tune)
)

data class IncomingAlertTrigger(
    val sharedText: String? = null,
    val openSheet: Boolean = false,
    val eventId: Long = System.nanoTime()
)

class MainActivity : ComponentActivity() {
    private val incomingTrigger = MutableStateFlow<IncomingAlertTrigger?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        consumeIntent(intent)
        setContent {
            val trigger by incomingTrigger.collectAsStateWithLifecycle()
            AppNavigation(
                incomingAlertTrigger = trigger,
                onConsumeTrigger = { incomingTrigger.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        consumeIntent(intent)
    }

    private fun consumeIntent(intent: Intent?) {
        if (intent == null) return
        when {
            intent.action == Intent.ACTION_SEND && intent.type == "text/plain" -> {
                val text = intent.getStringExtra(Intent.EXTRA_TEXT)
                if (!text.isNullOrBlank()) {
                    incomingTrigger.value = IncomingAlertTrigger(sharedText = text, openSheet = true)
                }
            }
            intent.getBooleanExtra(TransactionNotificationListenerService.EXTRA_OPEN_DETECTED_ALERTS, false) -> {
                incomingTrigger.value = IncomingAlertTrigger(openSheet = true)
            }
        }
    }
}

@Composable
fun AppNavigation(
    incomingAlertTrigger: IncomingAlertTrigger? = null,
    onConsumeTrigger: () -> Unit = {}
) {
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (user == null) {
        CampusLedgerTheme {
            AuthScreen(onAuthSuccess = { /* AuthStateListener updates currentUser reactively */ })
        }
    } else {
        key(user.uid) {
            val viewModel: LedgerViewModel = viewModel(
                key = user.uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        LedgerViewModel(
                            repository = FirestoreLedgerRepository(db = db, appContext = app),
                            appContext = app,
                            currentUserId = user.uid,
                            initialDisplayName = user.displayName,
                            userEmail = user.email
                        )
                    }
                }
            )
            AuthenticatedCampusLedgerApp(
                viewModel = viewModel,
                incomingAlertTrigger = incomingAlertTrigger,
                onConsumeTrigger = onConsumeTrigger
            )
        }
    }
}

@Composable
private fun AuthenticatedCampusLedgerApp(
    viewModel: LedgerViewModel,
    incomingAlertTrigger: IncomingAlertTrigger?,
    onConsumeTrigger: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: ROUTE_HOME
    val snackbarHostState = remember { SnackbarHostState() }

    var quickAddCategoryId by remember { mutableStateOf<String?>(null) }
    var editingExpense by remember { mutableStateOf<ExpenseWithCategory?>(null) }
    var showAddIncome by remember { mutableStateOf(false) }
    var showAutoDetectSheet by remember { mutableStateOf(false) }
    var exportFilteredOnly by remember { mutableStateOf(false) }

    LaunchedEffect(incomingAlertTrigger?.eventId) {
        val trigger = incomingAlertTrigger ?: return@LaunchedEffect
        if (!trigger.sharedText.isNullOrBlank()) {
            viewModel.parseIncomingAlertText(trigger.sharedText)
        }
        if (trigger.openSheet) {
            showAutoDetectSheet = true
        }
        onConsumeTrigger()
    }

    fun openQuickExpense(categoryId: String? = null, editing: ExpenseWithCategory? = null) {
        editingExpense = editing
        quickAddCategoryId = categoryId
        navController.navigate(ROUTE_QUICK_LOG) {
            launchSingleTop = true
        }
    }

    val csvExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        if (uri != null) {
            viewModel.exportFilteredCsv(context, uri, useFiltered = exportFilteredOnly)
        }
    }

    val pdfExportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            viewModel.exportMonthlyPdf(context, uri, useFiltered = exportFilteredOnly)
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
            val isQuickLogScreen = currentRoute == ROUTE_QUICK_LOG

            Scaffold(
                modifier = Modifier.fillMaxSize(),
                containerColor = MaterialTheme.colorScheme.background,
                contentWindowInsets = if (isQuickLogScreen) WindowInsets(0, 0, 0, 0) else WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail && !isQuickLogScreen) {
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
                    if (!useNavigationRail && !isQuickLogScreen) {
                        ExtendedFloatingActionButton(
                            onClick = { openQuickExpense() },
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
                    if (useNavigationRail && !isQuickLogScreen) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            header = {
                                FloatingActionButton(
                                    onClick = { openQuickExpense() },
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
                                onQuickAddClick = { catId -> openQuickExpense(categoryId = catId) },
                                onAddIncomeClick = { showAddIncome = true },
                                onOpenAutoDetect = { showAutoDetectSheet = true },
                                onConfirmAlert = viewModel::confirmDetectedAlert,
                                onDismissAlert = viewModel::dismissDetectedAlert,
                                onChangeAlertCategory = viewModel::updateDetectedAlertCategory,
                                onOpenGoals = { navigateToTab(ROUTE_GOALS) },
                                onExpenseClick = { item ->
                                    openQuickExpense(categoryId = item.expense.categoryId, editing = item)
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
                                    openQuickExpense(categoryId = item.expense.categoryId, editing = item)
                                },
                                onAddIncomeClick = { showAddIncome = true },
                                onDeleteIncome = viewModel::deleteIncome,
                                onToggleSplitSettled = viewModel::toggleSplitSettled,
                                onExportCsv = { launchCsvExport(filteredOnly = true) },
                                onExportPdf = { launchPdfExport(filteredOnly = true) }
                            )
                        }

                        composable(ROUTE_GOALS) {
                            GoalsScreen(
                                uiState = uiState,
                                onSaveGoal = viewModel::saveSavingsGoal,
                                onAddDeposit = viewModel::addGoalDeposit,
                                onDeleteGoal = viewModel::deleteSavingsGoal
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
                                onUpdateDefaultPayment = viewModel::updateDefaultPaymentMode,
                                onUpdateBudgets = viewModel::updateBudgets,
                                onUpdateAlerts = viewModel::updateAlerts,
                                onAddCustomCategory = viewModel::addCustomCategory,
                                onUpdateCategoryCap = viewModel::updateCategoryCap,
                                onDeleteCustomCategory = viewModel::deleteCustomCategory,
                                onAddIncomeClick = { showAddIncome = true },
                                onExportAllCsv = { launchCsvExport(filteredOnly = false) },
                                onExportMonthlyPdf = { launchPdfExport(filteredOnly = false) },
                                onClearAllData = viewModel::clearAllTransactions,
                                onSignOut = {
                                    signOutFromFirebase(
                                        credentialManager = credentialManager,
                                        scope = scope
                                    )
                                }
                            )
                        }

                        composable(
                            route = ROUTE_QUICK_LOG,
                            enterTransition = {
                                slideIntoContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.Up,
                                    animationSpec = tween(260)
                                ) + fadeIn(tween(220))
                            },
                            exitTransition = {
                                slideOutOfContainer(
                                    towards = AnimatedContentTransitionScope.SlideDirection.Down,
                                    animationSpec = tween(220)
                                ) + fadeOut(tween(180))
                            }
                        ) {
                            QuickExpenseScreen(
                                categories = uiState.categories,
                                categoryBudgetStats = uiState.analytics.budgetVsActual,
                                dailySafeToSpend = uiState.analytics.dailySafeToSpend,
                                defaultPaymentMode = uiState.preferences.defaultPaymentMode,
                                preselectedCategoryId = quickAddCategoryId,
                                editingItem = editingExpense,
                                onCreateCameraUri = viewModel::createCameraReceiptUri,
                                onPersistReceipt = viewModel::persistReceiptImage,
                                onSave = viewModel::saveExpense,
                                onDelete = viewModel::deleteExpense,
                                onClose = {
                                    navController.popBackStack()
                                    editingExpense = null
                                    quickAddCategoryId = null
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showAddIncome) {
            AddIncomeSheet(
                onSave = { amount, source, title, notes, ts, recurring ->
                    viewModel.saveIncome(
                        amount = amount,
                        sourceType = source,
                        title = title,
                        notes = notes,
                        timestampMillis = ts,
                        recurring = recurring
                    )
                },
                onDismiss = { showAddIncome = false }
            )
        }

        if (showAutoDetectSheet) {
            AutoDetectAlertsSheet(
                pendingAlerts = uiState.pendingAlerts,
                categories = uiState.categories,
                autoDetectEnabled = uiState.autoDetectEnabled,
                onToggleAutoDetect = viewModel::setAutoDetectEnabled,
                onParseManualText = { text -> viewModel.parseIncomingAlertText(text) },
                onChangeAlertCategory = viewModel::updateDetectedAlertCategory,
                onConfirmAlert = viewModel::confirmDetectedAlert,
                onDismissAlert = viewModel::dismissDetectedAlert,
                onDismissSheet = { showAutoDetectSheet = false }
            )
        }
    }
}
