package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.autodetect.DetectedAlertStore
import com.example.data.autodetect.PendingTransactionAlert
import com.example.data.autodetect.UpiTransactionParser
import com.example.data.firebase.CategoryDoc
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.firebase.FirestoreLedgerRepository
import com.example.data.firebase.IncomeDoc
import com.example.data.firebase.SavingsGoalCalculator
import com.example.data.firebase.SavingsGoalDoc
import com.example.data.firebase.SavingsGoalMetrics
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CurrencyOption
import com.example.data.model.DateRangePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.IncomeSourceType
import com.example.data.model.PaymentMode
import com.example.data.model.ThemeMode
import com.example.data.model.TrendTimeframe
import com.example.data.model.UserPreferences
import com.example.domain.AnalyticsEngine
import com.example.domain.AnalyticsSnapshot
import com.example.domain.ExportManager
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LedgerUiState(
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val userEmail: String? = null,
    val preferences: UserPreferences = UserPreferences(),
    val categories: List<CategoryDoc> = emptyList(),
    val allExpenses: List<ExpenseWithCategory> = emptyList(),
    val filteredExpenses: List<ExpenseWithCategory> = emptyList(),
    val incomes: List<IncomeDoc> = emptyList(),
    val savingsGoals: List<SavingsGoalMetrics> = emptyList(),
    val pendingAlerts: List<PendingTransactionAlert> = emptyList(),
    val autoDetectEnabled: Boolean = true,
    val filterState: ExpenseFilterState = ExpenseFilterState(),
    val selectedTrendTimeframe: TrendTimeframe = TrendTimeframe.WEEKLY,
    val analytics: AnalyticsSnapshot = AnalyticsSnapshot()
)

class LedgerViewModel(
    private val repository: FirestoreLedgerRepository,
    private val appContext: Context,
    private val currentUserId: String,
    initialDisplayName: String?,
    private val userEmail: String?
) : ViewModel() {

    private val filterStateFlow = MutableStateFlow(ExpenseFilterState())
    private val trendTimeframeFlow = MutableStateFlow(TrendTimeframe.WEEKLY)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    init {
        DetectedAlertStore.ensureLoaded(appContext)
        viewModelScope.launch {
            repository.ensureInitialUserSetup(currentUserId, initialDisplayName)
                .onFailure { err ->
                    _snackbarMessages.tryEmit(err.localizedMessage ?: "Could not initialize cloud profile")
                }
        }
    }

    private val extraFeaturesFlow = combine(
        repository.observeSavingsGoals(currentUserId),
        DetectedAlertStore.pendingAlerts,
        DetectedAlertStore.autoDetectEnabled
    ) { goals, alerts, autoEnabled ->
        Triple(goals, alerts, autoEnabled)
    }

    val uiState: StateFlow<LedgerUiState> = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeCategories(currentUserId),
        repository.observeExpenses(currentUserId),
        repository.observeIncomes(currentUserId),
        combine(filterStateFlow, trendTimeframeFlow, extraFeaturesFlow) { f, t, extra ->
            Triple(f, t, extra)
        }
    ) { profileDoc, categories, expenses, incomes, (filter, timeframe, extra) ->
        val (goals, pendingAlerts, autoDetectEnabled) = extra
        val prefs = profileDoc?.toUserPreferences() ?: UserPreferences(
            studentName = initialDisplayName?.ifBlank { "Student" } ?: "Student"
        )
        val catById = categories.associateBy { it.id }
        val fallbackCategory = catById[FirestoreLedgerRepository.FALLBACK_CATEGORY_ID]
            ?: categories.lastOrNull()
            ?: CategoryDoc(
                id = FirestoreLedgerRepository.FALLBACK_CATEGORY_ID,
                userId = currentUserId,
                name = "Miscellaneous",
                iconKey = "misc",
                colorHex = 0xFF475569
            )

        val expensesWithCat = expenses.map { exp ->
            ExpenseWithCategory(
                expense = exp,
                category = catById[exp.categoryId] ?: fallbackCategory
            )
        }
        val filtered = AnalyticsEngine.filterExpenses(expensesWithCat, filter)
        val analytics = AnalyticsEngine.compute(
            allExpenses = expensesWithCat,
            allIncomes = incomes,
            categories = categories,
            prefs = prefs
        )
        val nowMillis = System.currentTimeMillis()
        val evaluatedGoals = goals.map { SavingsGoalCalculator.evaluate(it, nowMillis) }

        LedgerUiState(
            isLoading = false,
            errorMessage = null,
            userEmail = userEmail,
            preferences = prefs,
            categories = categories,
            allExpenses = expensesWithCat,
            filteredExpenses = filtered,
            incomes = incomes,
            savingsGoals = evaluatedGoals,
            pendingAlerts = pendingAlerts,
            autoDetectEnabled = autoDetectEnabled,
            filterState = filter,
            selectedTrendTimeframe = timeframe,
            analytics = analytics
        )
    }
        .catch { error ->
            // Two-tier Flow unwrapping: unwrap CancellationException causes down to FirebaseFirestoreException
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing Firestore ledger streams", rootError)
            emit(
                LedgerUiState(
                    isLoading = false,
                    errorMessage = rootError.localizedMessage ?: "Failed to sync cloud ledger",
                    userEmail = userEmail
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LedgerUiState(isLoading = true, userEmail = userEmail)
        )

    fun saveExpense(
        existingId: String?,
        amount: Double,
        categoryId: String,
        timestampMillis: Long,
        paymentMode: PaymentMode,
        title: String,
        notes: String,
        tags: List<String>,
        receiptUri: String?,
        recurring: Boolean,
        split: Boolean,
        splitWith: String,
        splitOwedAmount: Double,
        splitSettled: Boolean
    ) {
        if (amount <= 0.0) return
        val normalizedTags = tags
            .map { it.trim().removePrefix("#").lowercase() }
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(",") { "#$it" }
        val currencyCode = CurrencyOption.INR.code

        viewModelScope.launch {
            repository.saveExpense(
                userId = currentUserId,
                existingId = existingId,
                amount = amount,
                currencyCode = currencyCode,
                categoryId = categoryId,
                timestampMillis = timestampMillis,
                paymentMode = paymentMode,
                title = title,
                notes = notes,
                tagsCsv = normalizedTags,
                receiptUri = receiptUri,
                recurring = recurring,
                split = split,
                splitWith = splitWith,
                splitOwedAmount = splitOwedAmount,
                splitSettled = splitSettled
            ).onSuccess {
                _snackbarMessages.tryEmit(if (existingId.isNullOrBlank()) "Expense saved to cloud" else "Expense updated")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Save failed: ${err.localizedMessage ?: "Please try again"}")
            }
        }
    }

    fun deleteExpense(expenseId: String, receiptUri: String? = null) {
        viewModelScope.launch {
            repository.deleteExpense(currentUserId, expenseId, receiptUri)
                .onSuccess { _snackbarMessages.tryEmit("Expense deleted") }
                .onFailure { err -> _snackbarMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun toggleSplitSettled(expenseId: String, settled: Boolean) {
        viewModelScope.launch {
            repository.setSplitSettled(currentUserId, expenseId, settled)
                .onSuccess { _snackbarMessages.tryEmit(if (settled) "IOU marked settled" else "IOU marked pending") }
                .onFailure { err -> _snackbarMessages.tryEmit("Update failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun saveIncome(
        amount: Double,
        sourceType: IncomeSourceType,
        title: String,
        notes: String,
        timestampMillis: Long,
        recurring: Boolean
    ) {
        if (amount <= 0.0) return
        val currencyCode = CurrencyOption.INR.code
        viewModelScope.launch {
            repository.saveIncome(
                userId = currentUserId,
                amount = amount,
                currencyCode = currencyCode,
                sourceType = sourceType,
                title = title,
                notes = notes,
                timestampMillis = timestampMillis,
                recurring = recurring
            ).onSuccess {
                _snackbarMessages.tryEmit("Income added")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Could not save income: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    fun deleteIncome(incomeId: String) {
        viewModelScope.launch {
            repository.deleteIncome(currentUserId, incomeId)
                .onSuccess { _snackbarMessages.tryEmit("Income deleted") }
                .onFailure { err -> _snackbarMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun addCustomCategory(name: String, iconKey: String, colorHex: Long, monthlyCap: Double) {
        if (name.isBlank()) return
        val nextSortOrder = uiState.value.categories.size
        viewModelScope.launch {
            repository.addCustomCategory(currentUserId, name, iconKey, colorHex, monthlyCap, nextSortOrder)
                .onSuccess { _snackbarMessages.tryEmit("Category \"$name\" created") }
                .onFailure { err -> _snackbarMessages.tryEmit("Category creation failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun updateCategoryCap(categoryId: String, cap: Double) {
        viewModelScope.launch {
            repository.updateCategoryCap(currentUserId, categoryId, cap)
                .onSuccess { _snackbarMessages.tryEmit("Category cap updated") }
                .onFailure { err -> _snackbarMessages.tryEmit("Update failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun deleteCustomCategory(category: CategoryDoc) {
        viewModelScope.launch {
            repository.deleteCustomCategory(currentUserId, category)
                .onSuccess { _snackbarMessages.tryEmit("Category removed") }
                .onFailure { err -> _snackbarMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun updateSearchQuery(query: String) {
        filterStateFlow.update { it.copy(searchQuery = query) }
    }

    fun updateDatePreset(preset: DateRangePreset, customStart: Long? = null, customEnd: Long? = null) {
        filterStateFlow.update {
            it.copy(
                datePreset = preset,
                customStartMillis = if (preset == DateRangePreset.CUSTOM) customStart else null,
                customEndMillis = if (preset == DateRangePreset.CUSTOM) customEnd else null
            )
        }
    }

    fun toggleCategoryFilter(categoryId: String) {
        filterStateFlow.update { state ->
            val updated = state.selectedCategoryIds.toMutableSet().apply {
                if (!add(categoryId)) remove(categoryId)
            }
            state.copy(selectedCategoryIds = updated)
        }
    }

    fun togglePaymentModeFilter(mode: PaymentMode) {
        filterStateFlow.update { state ->
            val updated = state.selectedPaymentModes.toMutableSet().apply {
                if (!add(mode)) remove(mode)
            }
            state.copy(selectedPaymentModes = updated)
        }
    }

    fun updateAmountRange(min: Double?, max: Double?) {
        filterStateFlow.update { it.copy(minAmount = min, maxAmount = max) }
    }

    fun selectTagFilter(tag: String?) {
        filterStateFlow.update { it.copy(selectedTag = if (it.selectedTag == tag) null else tag) }
    }

    fun toggleRecurringFilter() {
        filterStateFlow.update { it.copy(onlyRecurring = !it.onlyRecurring) }
    }

    fun toggleSplitsFilter() {
        filterStateFlow.update { it.copy(onlySplits = !it.onlySplits) }
    }

    fun clearAllFilters() {
        filterStateFlow.value = ExpenseFilterState()
    }

    fun setTrendTimeframe(timeframe: TrendTimeframe) {
        trendTimeframeFlow.value = timeframe
    }

    fun updateProfile(studentName: String, universityName: String) {
        viewModelScope.launch {
            repository.updateUserPreferencesFields(
                currentUserId,
                mapOf(
                    "studentName" to studentName.trim().ifBlank { "Student" }.take(80),
                    "universityName" to universityName.trim().ifBlank { "My Campus" }.take(120)
                )
            ).onSuccess { _snackbarMessages.tryEmit("Profile saved") }
                .onFailure { err -> _snackbarMessages.tryEmit("Profile update failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun updateBudgets(
        monthlyLimit: Double,
        semesterLimit: Double,
        periodMode: BudgetPeriodMode,
        semesterMonths: Int
    ) {
        viewModelScope.launch {
            repository.updateUserPreferencesFields(
                currentUserId,
                mapOf(
                    "monthlyBudgetLimit" to monthlyLimit.coerceIn(0.0, 10_000_000.0),
                    "semesterBudgetLimit" to semesterLimit.coerceIn(0.0, 100_000_000.0),
                    "budgetPeriodMode" to periodMode.name,
                    "semesterMonths" to semesterMonths.coerceIn(2, 6)
                )
            ).onSuccess { _snackbarMessages.tryEmit("Budget limits synced") }
                .onFailure { err -> _snackbarMessages.tryEmit("Update failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun updateAlerts(alert80: Boolean, alert100: Boolean) {
        viewModelScope.launch {
            repository.updateUserPreferencesFields(
                currentUserId,
                mapOf(
                    "alertAt80Percent" to alert80,
                    "alertAt100Percent" to alert100
                )
            )
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            repository.updateUserPreferencesFields(
                currentUserId,
                mapOf("themeMode" to themeMode.name)
            )
        }
    }

    fun updateDefaultPaymentMode(mode: PaymentMode) {
        viewModelScope.launch {
            repository.updateUserPreferencesFields(
                currentUserId,
                mapOf("defaultPaymentMode" to mode.label)
            )
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            repository.clearAllTransactions(currentUserId)
                .onSuccess { _snackbarMessages.tryEmit("All transactions cleared") }
                .onFailure { err -> _snackbarMessages.tryEmit("Clear failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    suspend fun persistReceiptImage(sourceUri: Uri): String? =
        repository.persistReceiptImage(sourceUri)

    fun createCameraReceiptUri(): Uri = repository.createCameraReceiptUri()

    fun exportFilteredCsv(context: Context, targetUri: Uri, useFiltered: Boolean = true) {
        val state = uiState.value
        val items = if (useFiltered) state.filteredExpenses else state.allExpenses
        viewModelScope.launch {
            val result = ExportManager.exportCsv(context.applicationContext, targetUri, items)
            result.onSuccess { count ->
                _snackbarMessages.tryEmit("Exported $count expenses to CSV")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("CSV export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }

    fun exportMonthlyPdf(context: Context, targetUri: Uri, useFiltered: Boolean = false) {
        val state = uiState.value
        val items = if (useFiltered) state.filteredExpenses else state.allExpenses
        viewModelScope.launch {
            val result = ExportManager.exportPdf(
                context = context.applicationContext,
                targetUri = targetUri,
                expenses = items,
                analytics = state.analytics,
                prefs = state.preferences
            )
            result.onSuccess { count ->
                _snackbarMessages.tryEmit("Exported PDF report ($count entries)")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("PDF export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }

    fun saveSavingsGoal(
        existingId: String?,
        title: String,
        iconKey: String,
        colorHex: Long,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        notes: String
    ) {
        if (title.isBlank() || targetAmount <= 0.0) return
        val currencyCode = CurrencyOption.INR.code
        viewModelScope.launch {
            repository.saveSavingsGoal(
                userId = currentUserId,
                existingId = existingId,
                title = title,
                iconKey = iconKey,
                colorHex = colorHex,
                targetAmount = targetAmount,
                savedAmount = savedAmount,
                currencyCode = currencyCode,
                targetDateMillis = targetDateMillis,
                notes = notes
            ).onSuccess {
                _snackbarMessages.tryEmit(
                    if (existingId.isNullOrBlank()) "Savings goal created" else "Savings goal updated"
                )
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Goal save failed: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    fun addGoalDeposit(goal: SavingsGoalDoc, amount: Double) {
        if (amount <= 0.0) return
        viewModelScope.launch {
            repository.addSavingsDeposit(currentUserId, goal, amount)
                .onSuccess {
                    val reachedNow = (goal.savedAmount + amount) >= goal.targetAmount && !goal.completed
                    _snackbarMessages.tryEmit(
                        if (reachedNow) "Goal reached: ${goal.title}!" else "Added to ${goal.title}"
                    )
                }
                .onFailure { err ->
                    _snackbarMessages.tryEmit("Deposit failed: ${err.localizedMessage ?: "error"}")
                }
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(currentUserId, goalId)
                .onSuccess { _snackbarMessages.tryEmit("Savings goal deleted") }
                .onFailure { err -> _snackbarMessages.tryEmit("Delete failed: ${err.localizedMessage ?: "error"}") }
        }
    }

    fun setAutoDetectEnabled(enabled: Boolean) {
        DetectedAlertStore.setAutoDetectEnabled(appContext, enabled)
        _snackbarMessages.tryEmit(
            if (enabled) "UPI & Bank alert detection enabled" else "Auto-detection paused"
        )
    }

    fun parseIncomingAlertText(rawText: String, sourceTitle: String = ""): Boolean {
        val parsed = UpiTransactionParser.parseAlert(
            rawText = rawText,
            title = sourceTitle,
            fallbackCurrency = uiState.value.preferences.currency
        )
        return if (parsed != null) {
            DetectedAlertStore.addAlert(appContext, parsed)
            _snackbarMessages.tryEmit("Detected ${parsed.source.label} payment — tap Confirm to log")
            true
        } else {
            _snackbarMessages.tryEmit("Could not detect a debit amount in that alert")
            false
        }
    }

    fun updateDetectedAlertCategory(alertId: String, categoryId: String) {
        DetectedAlertStore.updateAlertCategory(appContext, alertId, categoryId)
    }

    fun confirmDetectedAlert(alert: PendingTransactionAlert) {
        val validCategoryId = uiState.value.categories
            .firstOrNull { it.id == alert.suggestedCategoryId }?.id
            ?: uiState.value.categories.firstOrNull()?.id
            ?: FirestoreLedgerRepository.FALLBACK_CATEGORY_ID
        val sourceTag = "#${alert.source.label.lowercase().replace(" ", "-")}"

        viewModelScope.launch {
            repository.saveExpense(
                userId = currentUserId,
                existingId = null,
                amount = alert.amount,
                currencyCode = CurrencyOption.INR.code,
                categoryId = validCategoryId,
                timestampMillis = alert.detectedAtMillis,
                paymentMode = alert.paymentMode,
                title = alert.merchant,
                notes = "Auto-detected from ${alert.source.label}",
                tagsCsv = "#auto-detected,$sourceTag",
                receiptUri = null,
                recurring = false,
                split = false,
                splitWith = "",
                splitOwedAmount = 0.0,
                splitSettled = false
            ).onSuccess {
                DetectedAlertStore.removeAlert(appContext, alert.id)
                _snackbarMessages.tryEmit("Logged ${alert.merchant} automatically")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("Could not log alert: ${err.localizedMessage ?: "error"}")
            }
        }
    }

    fun dismissDetectedAlert(alertId: String) {
        DetectedAlertStore.removeAlert(appContext, alertId)
    }

    private companion object {
        const val TAG = "LedgerVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
