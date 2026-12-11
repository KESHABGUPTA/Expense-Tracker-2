package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DateRangePicker
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDateRangePickerState
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.CategoryDoc
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.firebase.IncomeDoc
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.DateRangePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.PaymentMode
import com.example.ui.components.ExpenseRowCard
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.viewmodel.LedgerUiState
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExpenseHistoryScreen(
    uiState: LedgerUiState,
    onSearchChange: (String) -> Unit,
    onDatePresetChange: (DateRangePreset, Long?, Long?) -> Unit,
    onToggleCategoryFilter: (String) -> Unit,
    onTogglePaymentFilter: (PaymentMode) -> Unit,
    onAmountRangeChange: (Double?, Double?) -> Unit,
    onSelectTagFilter: (String?) -> Unit,
    onToggleRecurringFilter: () -> Unit,
    onToggleSplitsFilter: () -> Unit,
    onClearFilters: () -> Unit,
    onExpenseClick: (ExpenseWithCategory) -> Unit,
    onAddIncomeClick: () -> Unit,
    onDeleteIncome: (String) -> Unit,
    onToggleSplitSettled: (String, Boolean) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedTab by remember { mutableIntStateOf(0) } // 0=Expenses, 1=Income, 2=Splits
    var showFilterSheet by remember { mutableStateOf(false) }
    var showDateRangeDialog by remember { mutableStateOf(false) }

    val currency = uiState.preferences.currency
    val filter = uiState.filterState

    val groupedExpenses = remember(uiState.filteredExpenses) {
        groupExpensesByDay(uiState.filteredExpenses)
    }
    val splitExpenses = remember(uiState.allExpenses) {
        uiState.allExpenses.filter { it.expense.split }
    }

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            // Header + CSV/PDF export actions
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ledger History",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${uiState.filteredExpenses.size} expenses • ${CurrencyFormatter.format(uiState.filteredExpenses.sumOf { it.expense.amount }, currency)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onExportCsv,
                    modifier = Modifier.testTag("history_export_csv")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = "Export filtered CSV",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(
                    onClick = onExportPdf,
                    modifier = Modifier.testTag("history_export_pdf")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PictureAsPdf,
                        contentDescription = "Export PDF summary",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Segmented Tabs
            val tabLabels = listOf("Expenses", "Income", "Splits (${uiState.analytics.pendingSplitCount})")
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                tabLabels.forEachIndexed { idx, label ->
                    SegmentedButton(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        shape = SegmentedButtonDefaults.itemShape(index = idx, count = tabLabels.size),
                        modifier = Modifier.testTag("history_tab_$idx")
                    ) {
                        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            when (selectedTab) {
                0 -> {
                    // Search + Filters row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = filter.searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text("Search merchant, #tag, notes...") },
                            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                            trailingIcon = {
                                if (filter.searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { onSearchChange("") }) {
                                        Icon(Icons.Rounded.Close, contentDescription = "Clear search")
                                    }
                                }
                            },
                            singleLine = true,
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("history_search_input")
                        )

                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (filter.activeFilterCount > 0) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            IconButton(
                                onClick = { showFilterSheet = true },
                                modifier = Modifier
                                    .size(54.dp)
                                    .testTag("open_filters_button")
                            ) {
                                BadgedBox(
                                    badge = {
                                        if (filter.activeFilterCount > 0) {
                                            Badge { Text("${filter.activeFilterCount}") }
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterList,
                                        contentDescription = "Open filters",
                                        tint = if (filter.activeFilterCount > 0) {
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Quick Date Preset Strip
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        DateRangePreset.entries.forEach { preset ->
                            FilterChip(
                                selected = filter.datePreset == preset,
                                onClick = {
                                    if (preset == DateRangePreset.CUSTOM) {
                                        showDateRangeDialog = true
                                    } else {
                                        onDatePresetChange(preset, null, null)
                                    }
                                },
                                label = { Text(preset.label, style = MaterialTheme.typography.labelMedium) }
                            )
                        }
                        if (filter.activeFilterCount > 0) {
                            TextButton(onClick = onClearFilters) {
                                Text("Reset")
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // Grouped Expense List
                    if (uiState.filteredExpenses.isEmpty()) {
                        EmptyHistoryPlaceholder(
                            title = if (uiState.allExpenses.isEmpty()) "No expenses logged yet" else "No matching expenses",
                            subtitle = if (uiState.allExpenses.isEmpty()) {
                                "Tap the + button to log your first expense."
                            } else {
                                "Try clearing or adjusting your active search and filters."
                            },
                            actionLabel = if (filter.activeFilterCount > 0 || filter.searchQuery.isNotEmpty()) "Clear Filters" else null,
                            onAction = onClearFilters
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            groupedExpenses.forEach { (dateLabel, items) ->
                                item(key = "header_$dateLabel") {
                                    val dayTotal = items.sumOf { it.expense.amount }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 8.dp, bottom = 2.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = dateLabel,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = CurrencyFormatter.format(dayTotal, currency),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                items(items, key = { it.expense.id }) { item ->
                                    ExpenseRowCard(
                                        item = item,
                                        currency = currency,
                                        onClick = { onExpenseClick(item) }
                                    )
                                }
                            }
                        }
                    }
                }

                1 -> {
                    // Income & Allowance Tab
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Total Income Logged",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = CurrencyFormatter.format(uiState.analytics.totalIncomeAllTime, currency),
                                style = MaterialTheme.typography.headlineSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Button(
                            onClick = onAddIncomeClick,
                            modifier = Modifier.testTag("history_add_income_btn"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Add Income")
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (uiState.incomes.isEmpty()) {
                        EmptyHistoryPlaceholder(
                            title = "No income logged yet",
                            subtitle = "Track monthly pocket money, allowances, scholarships, stipends, or part-time pay.",
                            actionLabel = "Add Allowance / Income",
                            onAction = onAddIncomeClick
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(uiState.incomes, key = { it.id }) { income ->
                                IncomeRowCard(
                                    income = income,
                                    currency = currency,
                                    onDelete = { onDeleteIncome(income.id) }
                                )
                            }
                        }
                    }
                }

                2 -> {
                    // Splits & IOUs Tab
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Group,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pending IOUs Owed to You",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                                Text(
                                    text = CurrencyFormatter.format(uiState.analytics.pendingSplitTotal, currency),
                                    style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFont),
                                    color = MaterialTheme.colorScheme.onTertiaryContainer
                                )
                            }
                            Text(
                                text = "${uiState.analytics.pendingSplitCount} open",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    if (splitExpenses.isEmpty()) {
                        EmptyHistoryPlaceholder(
                            title = "No shared bills tracked",
                            subtitle = "Enable the Split Expense toggle when logging a shared meal, cab, or hostel bill to track roommate IOUs."
                        )
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(splitExpenses, key = { it.expense.id }) { item ->
                                val e = item.expense
                                Card(
                                    shape = MaterialTheme.shapes.medium,
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { onExpenseClick(item) }
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        IconButton(
                                            onClick = { onToggleSplitSettled(e.id, !e.splitSettled) }
                                        ) {
                                            Icon(
                                                imageVector = if (e.splitSettled) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                                contentDescription = if (e.splitSettled) "Mark pending" else "Mark settled",
                                                tint = if (e.splitSettled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = e.title.ifBlank { item.category.name },
                                                style = MaterialTheme.typography.titleMedium
                                            )
                                            Text(
                                                text = "With ${e.splitWith.ifBlank { "Friend" }} • Total ${CurrencyFormatter.format(e.amount, currency)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            Text(
                                                text = CurrencyFormatter.format(e.splitOwedAmount, currency),
                                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                                                color = if (e.splitSettled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
                                            )
                                            Text(
                                                text = if (e.splitSettled) "Settled" else "Pending",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        FilterModalSheet(
            filter = filter,
            categories = uiState.categories,
            allTags = uiState.analytics.allTags,
            currency = currency,
            onToggleCategory = onToggleCategoryFilter,
            onTogglePaymentMode = onTogglePaymentFilter,
            onAmountRangeChange = onAmountRangeChange,
            onSelectTag = onSelectTagFilter,
            onToggleRecurring = onToggleRecurringFilter,
            onToggleSplits = onToggleSplitsFilter,
            onReset = onClearFilters,
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showDateRangeDialog) {
        val rangeState = rememberDateRangePickerState(
            initialSelectedStartDateMillis = filter.customStartMillis,
            initialSelectedEndDateMillis = filter.customEndMillis
        )
        DatePickerDialog(
            onDismissRequest = { showDateRangeDialog = false },
            confirmButton = {
                TextButton(onClick = {
                    val start = rangeState.selectedStartDateMillis
                    val end = rangeState.selectedEndDateMillis?.let { it + 86_399_999L }
                    onDatePresetChange(DateRangePreset.CUSTOM, start, end)
                    showDateRangeDialog = false
                }) { Text("Apply Range") }
            },
            dismissButton = {
                TextButton(onClick = { showDateRangeDialog = false }) { Text("Cancel") }
            }
        ) {
            DateRangePicker(state = rangeState, modifier = Modifier.height(440.dp))
        }
    }
}

@Composable
private fun IncomeRowCard(
    income: IncomeDoc,
    currency: CurrencyOption,
    onDelete: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.AccountBalanceWallet,
                    contentDescription = income.sourceType,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(income.title, style = MaterialTheme.typography.titleMedium)
                Text(
                    text = "${income.sourceType} • ${fmt.format(Date(income.timestampMillis))}${if (income.recurring) " • Recurring" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = CurrencyFormatter.format(income.amount, currency, showSign = true),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
            IconButton(onClick = onDelete) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete income",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun FilterModalSheet(
    filter: ExpenseFilterState,
    categories: List<CategoryDoc>,
    allTags: List<String>,
    currency: CurrencyOption,
    onToggleCategory: (String) -> Unit,
    onTogglePaymentMode: (PaymentMode) -> Unit,
    onAmountRangeChange: (Double?, Double?) -> Unit,
    onSelectTag: (String?) -> Unit,
    onToggleRecurring: () -> Unit,
    onToggleSplits: () -> Unit,
    onReset: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var minText by remember(filter.minAmount) { mutableStateOf(filter.minAmount?.toString() ?: "") }
    var maxText by remember(filter.maxAmount) { mutableStateOf(filter.maxAmount?.toString() ?: "") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Filter Expenses", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                TextButton(onClick = {
                    minText = ""
                    maxText = ""
                    onReset()
                }) {
                    Text("Reset All")
                }
            }

            // Categories
            Text("Categories", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                categories.forEach { cat ->
                    FilterChip(
                        selected = filter.selectedCategoryIds.contains(cat.id),
                        onClick = { onToggleCategory(cat.id) },
                        label = { Text(cat.name) }
                    )
                }
            }

            // Payment Modes
            Text("Payment Mode", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                PaymentMode.entries.forEach { mode ->
                    FilterChip(
                        selected = filter.selectedPaymentModes.contains(mode),
                        onClick = { onTogglePaymentMode(mode) },
                        label = { Text(mode.label) }
                    )
                }
            }

            // Amount range
            Text("Amount Range (${currency.symbol})", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = minText,
                    onValueChange = {
                        minText = it
                        onAmountRangeChange(it.toDoubleOrNull(), maxText.toDoubleOrNull())
                    },
                    label = { Text("Min") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small
                )
                OutlinedTextField(
                    value = maxText,
                    onValueChange = {
                        maxText = it
                        onAmountRangeChange(minText.toDoubleOrNull(), it.toDoubleOrNull())
                    },
                    label = { Text("Max") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                    shape = MaterialTheme.shapes.small
                )
            }

            // Tags
            if (allTags.isNotEmpty()) {
                Text("Tags", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    allTags.forEach { tag ->
                        FilterChip(
                            selected = filter.selectedTag == tag,
                            onClick = { onSelectTag(tag) },
                            label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
            }

            // Special toggles
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = filter.onlyRecurring,
                    onClick = onToggleRecurring,
                    label = { Text("Recurring Only") }
                )
                FilterChip(
                    selected = filter.onlySplits,
                    onClick = onToggleSplits,
                    label = { Text("Shared / Splits Only") }
                )
            }

            Button(
                onClick = onDismiss,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Apply Filters", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun EmptyHistoryPlaceholder(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (actionLabel != null && onAction != null) {
                Spacer(modifier = Modifier.height(14.dp))
                OutlinedButton(onClick = onAction) {
                    Text(actionLabel)
                }
            }
        }
    }
}

private fun groupExpensesByDay(items: List<ExpenseWithCategory>): List<Pair<String, List<ExpenseWithCategory>>> {
    val now = Calendar.getInstance()
    val todayYear = now.get(Calendar.YEAR)
    val todayDoy = now.get(Calendar.DAY_OF_YEAR)
    val fullFmt = SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault())
    val cal = Calendar.getInstance()

    val grouped = linkedMapOf<String, MutableList<ExpenseWithCategory>>()
    items.forEach { item ->
        cal.timeInMillis = item.expense.timestampMillis
        val label = when {
            cal.get(Calendar.YEAR) == todayYear && cal.get(Calendar.DAY_OF_YEAR) == todayDoy -> "Today"
            cal.get(Calendar.YEAR) == todayYear && cal.get(Calendar.DAY_OF_YEAR) == todayDoy - 1 -> "Yesterday"
            else -> fullFmt.format(Date(item.expense.timestampMillis))
        }
        grouped.getOrPut(label) { mutableListOf() }.add(item)
    }
    return grouped.entries.map { it.key to it.value }
}
