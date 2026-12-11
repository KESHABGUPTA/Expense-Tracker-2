package com.example.ui.viewmodel

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.CampusLedgerDatabase
import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseEntity
import com.example.data.local.ExpenseWithCategory
import com.example.data.local.IncomeEntity
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CurrencyOption
import com.example.data.model.DateRangePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.IncomeSourceType
import com.example.data.model.PaymentMode
import com.example.data.model.ThemeMode
import com.example.data.model.TrendTimeframe
import com.example.data.model.UserPreferences
import com.example.data.preferences.UserPreferencesRepository
import com.example.data.repository.LedgerRepository
import com.example.domain.AnalyticsEngine
import com.example.domain.AnalyticsSnapshot
import com.example.domain.ExportManager
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LedgerUiState(
    val isReady: Boolean = false,
    val preferences: UserPreferences = UserPreferences(),
    val categories: List<CategoryEntity> = emptyList(),
    val allExpenses: List<ExpenseWithCategory> = emptyList(),
    val filteredExpenses: List<ExpenseWithCategory> = emptyList(),
    val incomes: List<IncomeEntity> = emptyList(),
    val filterState: ExpenseFilterState = ExpenseFilterState(),
    val selectedTrendTimeframe: TrendTimeframe = TrendTimeframe.WEEKLY,
    val analytics: AnalyticsSnapshot = AnalyticsSnapshot()
)

class LedgerViewModel(application: Application) : AndroidViewModel(application) {

    private val database = CampusLedgerDatabase.getInstance(application)
    private val repository = LedgerRepository(application, database)
    private val preferencesRepo = UserPreferencesRepository(application)

    private val filterStateFlow = MutableStateFlow(ExpenseFilterState())
    private val trendTimeframeFlow = MutableStateFlow(TrendTimeframe.WEEKLY)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarMessages = _snackbarMessages.asSharedFlow()

    val uiState: StateFlow<LedgerUiState> = combine(
        preferencesRepo.preferencesFlow,
        repository.categories,
        repository.expensesWithCategory,
        repository.incomes,
        combine(filterStateFlow, trendTimeframeFlow) { f, t -> f to t }
    ) { prefs, categories, expenses, incomes, (filter, timeframe) ->
        val filtered = AnalyticsEngine.filterExpenses(expenses, filter)
        val analytics = AnalyticsEngine.compute(
            allExpenses = expenses,
            allIncomes = incomes,
            categories = categories,
            prefs = prefs
        )
        LedgerUiState(
            isReady = true,
            preferences = prefs,
            categories = categories,
            allExpenses = expenses,
            filteredExpenses = filtered,
            incomes = incomes,
            filterState = filter,
            selectedTrendTimeframe = timeframe,
            analytics = analytics
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LedgerUiState()
    )

    init {
        viewModelScope.launch {
            repository.ensureDefaultCategoriesSeeded()
        }
    }

    fun saveExpense(
        existingId: Long = 0L,
        amount: Double,
        categoryId: Long,
        timestamp: Long,
        paymentMode: PaymentMode,
        title: String,
        notes: String,
        tags: List<String>,
        receiptUri: String?,
        isRecurring: Boolean,
        isSplit: Boolean,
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
        val currencyCode = uiState.value.preferences.currency.code

        viewModelScope.launch {
            repository.saveExpense(
                ExpenseEntity(
                    id = existingId,
                    amount = amount,
                    currencyCode = currencyCode,
                    categoryId = categoryId,
                    timestamp = timestamp,
                    paymentMode = paymentMode.label,
                    title = title.trim(),
                    notes = notes.trim(),
                    tagsCsv = normalizedTags,
                    receiptUri = receiptUri,
                    isRecurring = isRecurring,
                    isSplit = isSplit,
                    splitWith = if (isSplit) splitWith.trim() else "",
                    splitOwedAmount = if (isSplit) splitOwedAmount.coerceAtLeast(0.0) else 0.0,
                    splitSettled = if (isSplit) splitSettled else false
                )
            )
            _snackbarMessages.tryEmit(if (existingId == 0L) "Expense logged" else "Expense updated")
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            repository.deleteExpense(expenseId)
            _snackbarMessages.tryEmit("Expense deleted")
        }
    }

    fun toggleSplitSettled(expenseId: Long, settled: Boolean) {
        viewModelScope.launch {
            repository.setSplitSettled(expenseId, settled)
            _snackbarMessages.tryEmit(if (settled) "IOU marked settled" else "IOU marked pending")
        }
    }

    fun saveIncome(
        existingId: Long = 0L,
        amount: Double,
        sourceType: IncomeSourceType,
        title: String,
        notes: String,
        timestamp: Long,
        isRecurring: Boolean
    ) {
        if (amount <= 0.0) return
        val currencyCode = uiState.value.preferences.currency.code
        viewModelScope.launch {
            repository.saveIncome(
                IncomeEntity(
                    id = existingId,
                    amount = amount,
                    currencyCode = currencyCode,
                    sourceType = sourceType.label,
                    title = title.trim().ifBlank { sourceType.label },
                    notes = notes.trim(),
                    timestamp = timestamp,
                    isRecurring = isRecurring
                )
            )
            _snackbarMessages.tryEmit("Income added")
        }
    }

    fun deleteIncome(incomeId: Long) {
        viewModelScope.launch {
            repository.deleteIncome(incomeId)
            _snackbarMessages.tryEmit("Income deleted")
        }
    }

    fun addCustomCategory(name: String, iconKey: String, colorHex: Long, monthlyCap: Double) {
        if (name.isBlank()) return
        viewModelScope.launch {
            repository.addCustomCategory(name, iconKey, colorHex, monthlyCap)
            _snackbarMessages.tryEmit("Category \"$name\" created")
        }
    }

    fun updateCategoryCap(categoryId: Long, cap: Double) {
        viewModelScope.launch {
            repository.updateCategoryCap(categoryId, cap)
            _snackbarMessages.tryEmit("Category cap updated")
        }
    }

    fun deleteCustomCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.deleteCustomCategory(category)
            _snackbarMessages.tryEmit("Category removed")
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

    fun toggleCategoryFilter(categoryId: Long) {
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
            preferencesRepo.updateProfile(studentName, universityName)
            _snackbarMessages.tryEmit("Profile saved")
        }
    }

    fun updateCurrency(currency: CurrencyOption) {
        viewModelScope.launch {
            preferencesRepo.updateCurrency(currency)
            _snackbarMessages.tryEmit("Currency set to ${currency.code}")
        }
    }

    fun updateBudgets(
        monthlyLimit: Double,
        semesterLimit: Double,
        periodMode: BudgetPeriodMode,
        semesterMonths: Int
    ) {
        viewModelScope.launch {
            preferencesRepo.updateBudgets(monthlyLimit, semesterLimit, periodMode, semesterMonths)
            _snackbarMessages.tryEmit("Budget limits updated")
        }
    }

    fun updateAlerts(alert80: Boolean, alert100: Boolean) {
        viewModelScope.launch {
            preferencesRepo.updateAlertSettings(alert80, alert100)
        }
    }

    fun updateThemeMode(themeMode: ThemeMode) {
        viewModelScope.launch {
            preferencesRepo.updateThemeMode(themeMode)
        }
    }

    fun updateDefaultPaymentMode(mode: PaymentMode) {
        viewModelScope.launch {
            preferencesRepo.updateDefaultPaymentMode(mode)
        }
    }

    fun clearAllTransactions() {
        viewModelScope.launch {
            repository.clearAllTransactions()
            _snackbarMessages.tryEmit("All local transactions cleared")
        }
    }

    suspend fun persistReceiptImage(sourceUri: Uri): String? =
        repository.persistReceiptImage(sourceUri)

    fun createCameraReceiptUri(): Uri = repository.createCameraReceiptUri()

    fun exportFilteredCsv(targetUri: Uri, useFiltered: Boolean = true) {
        val state = uiState.value
        val items = if (useFiltered) state.filteredExpenses else state.allExpenses
        viewModelScope.launch {
            val result = ExportManager.exportCsv(getApplication(), targetUri, items)
            result.onSuccess { count ->
                _snackbarMessages.tryEmit("Exported $count expenses to CSV")
            }.onFailure { err ->
                _snackbarMessages.tryEmit("CSV export failed: ${err.localizedMessage ?: "unknown error"}")
            }
        }
    }

    fun exportMonthlyPdf(targetUri: Uri, useFiltered: Boolean = false) {
        val state = uiState.value
        val items = if (useFiltered) state.filteredExpenses else state.allExpenses
        viewModelScope.launch {
            val result = ExportManager.exportPdf(
                context = getApplication(),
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
}
