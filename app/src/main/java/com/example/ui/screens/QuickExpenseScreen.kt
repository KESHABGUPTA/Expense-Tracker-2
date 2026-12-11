package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.firebase.CategoryDoc
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.firebase.FirestoreLedgerRepository
import com.example.data.model.CategoryIconCatalog
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMode
import com.example.domain.CategoryBreakdownItem
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.PositiveMint
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val QUICK_INR_PRESETS = listOf(50, 100, 200, 500)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QuickExpenseScreen(
    categories: List<CategoryDoc>,
    categoryBudgetStats: List<CategoryBreakdownItem>,
    dailySafeToSpend: Double,
    defaultPaymentMode: PaymentMode,
    preselectedCategoryId: String? = null,
    editingItem: ExpenseWithCategory? = null,
    onCreateCameraUri: () -> Uri,
    onPersistReceipt: suspend (Uri) -> String?,
    onSave: (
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
    ) -> Unit,
    onDelete: ((String, String?) -> Unit)? = null,
    onClose: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val focusManager = LocalFocusManager.current
    val initialExpense = editingItem?.expense

    var amountInput by remember(editingItem) {
        mutableStateOf(
            if (initialExpense != null) {
                if (initialExpense.amount % 1.0 == 0.0) initialExpense.amount.toLong().toString()
                else String.format(Locale.US, "%.2f", initialExpense.amount)
            } else ""
        )
    }

    var selectedCategoryId by remember(editingItem, preselectedCategoryId, categories) {
        mutableStateOf(
            initialExpense?.categoryId
                ?: preselectedCategoryId
                ?: categories.firstOrNull()?.id
                ?: FirestoreLedgerRepository.FALLBACK_CATEGORY_ID
        )
    }

    var detailsState by remember(editingItem, defaultPaymentMode) {
        mutableStateOf(
            ExpenseFormDetailsState(
                paymentMode = initialExpense?.let { PaymentMode.fromLabel(it.paymentMode) } ?: defaultPaymentMode,
                timestampMillis = initialExpense?.timestampMillis ?: System.currentTimeMillis(),
                title = initialExpense?.title ?: "",
                notes = initialExpense?.notes ?: "",
                tags = initialExpense?.parsedTags() ?: emptyList(),
                receiptUri = initialExpense?.receiptUri,
                isRecurring = initialExpense?.recurring ?: false,
                isSplit = initialExpense?.split ?: false,
                splitWith = initialExpense?.splitWith ?: "",
                splitOwedInput = if (initialExpense != null && initialExpense.splitOwedAmount > 0.0) {
                    if (initialExpense.splitOwedAmount % 1.0 == 0.0) initialExpense.splitOwedAmount.toLong().toString()
                    else String.format(Locale.US, "%.2f", initialExpense.splitOwedAmount)
                } else "",
                splitSettled = initialExpense?.splitSettled ?: false
            )
        )
    }

    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val selectedCategory = remember(categories, selectedCategoryId) {
        categories.firstOrNull { it.id == selectedCategoryId } ?: categories.firstOrNull()
    }
    val categoryProgressMap = remember(categoryBudgetStats) {
        categoryBudgetStats.associateBy { it.category.id }
    }

    val targetAccent = selectedCategory?.let { Color(it.colorHex) } ?: MaterialTheme.colorScheme.primary
    val animatedAccent by animateColorAsState(
        targetValue = targetAccent,
        animationSpec = tween(durationMillis = 240),
        label = "categoryAccent"
    )

    val parsedAmount = amountInput.toDoubleOrNull() ?: 0.0
    val canSave = parsedAmount > 0.0 && categories.isNotEmpty()

    val dateFmt = remember { SimpleDateFormat("EEE, MMM d", Locale.getDefault()) }
    val timeFmt = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    fun updateAmountInput(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '.' }
        val dotIndex = cleaned.indexOf('.')
        val normalized = if (dotIndex >= 0) {
            val beforeDot = cleaned.substring(0, dotIndex).take(8)
            val afterDot = cleaned.substring(dotIndex + 1).replace(".", "").take(2)
            "$beforeDot.$afterDot"
        } else {
            cleaned.take(8)
        }
        amountInput = normalized
    }

    fun applyQuickPreset(preset: Int) {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        val next = (amountInput.toDoubleOrNull() ?: 0.0) + preset
        amountInput = if (next % 1.0 == 0.0) next.toLong().toString()
        else String.format(Locale.US, "%.2f", next)
    }

    fun triggerSave() {
        if (!canSave) return
        focusManager.clearFocus()
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        val owed = detailsState.splitOwedInput.toDoubleOrNull()
            ?: (if (detailsState.isSplit) parsedAmount / 2.0 else 0.0)
        onSave(
            initialExpense?.id?.takeIf { it.isNotBlank() },
            parsedAmount,
            selectedCategory?.id ?: selectedCategoryId,
            detailsState.timestampMillis,
            detailsState.paymentMode,
            detailsState.title,
            detailsState.notes,
            detailsState.tags,
            detailsState.receiptUri,
            detailsState.isRecurring,
            detailsState.isSplit,
            detailsState.splitWith,
            owed,
            detailsState.splitSettled
        )
        onClose()
    }

    val bgColor = MaterialTheme.colorScheme.background

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(color = bgColor)
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            animatedAccent.copy(alpha = 0.12f),
                            Color.Transparent
                        ),
                        center = Offset(size.width * 0.5f, size.height * 0.14f),
                        radius = size.width * 0.9f
                    )
                )
            },
        containerColor = Color.Transparent,
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            AddExpenseTopBar(
                isEditing = editingItem != null,
                onBack = onClose,
                onDelete = if (editingItem != null && onDelete != null) {
                    {
                        onDelete(editingItem.expense.id, editingItem.expense.receiptUri)
                        onClose()
                    }
                } else null
            )
        },
        bottomBar = {
            StickySaveFooter(
                canSave = canSave,
                isEditing = editingItem != null,
                parsedAmount = parsedAmount,
                categoryName = selectedCategory?.name?.substringBefore("/") ?: "Expense",
                isRecurring = detailsState.isRecurring,
                accentColor = animatedAccent,
                onClick = ::triggerSave
            )
        }
    ) { innerPadding ->
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentAlignment = Alignment.TopCenter
        ) {
            val isExpanded = maxWidth >= 680.dp

            if (isExpanded) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 980.dp)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CoreExpenseFieldsColumn(
                            amountInput = amountInput,
                            parsedAmount = parsedAmount,
                            dailySafeToSpend = dailySafeToSpend,
                            isRecurring = detailsState.isRecurring,
                            accentColor = animatedAccent,
                            categories = categories,
                            selectedCategoryId = selectedCategory?.id ?: selectedCategoryId,
                            categoryProgressMap = categoryProgressMap,
                            selectedPaymentMode = detailsState.paymentMode,
                            dateLabel = dateFmt.format(Date(detailsState.timestampMillis)),
                            timeLabel = timeFmt.format(Date(detailsState.timestampMillis)),
                            onAmountChange = ::updateAmountInput,
                            onPresetClick = ::applyQuickPreset,
                            onClearAmount = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                amountInput = ""
                            },
                            onDoneAmount = { focusManager.clearFocus() },
                            onSelectCategory = { id ->
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                selectedCategoryId = id
                            },
                            onSelectPaymentMode = { mode ->
                                detailsState = detailsState.copy(paymentMode = mode)
                            },
                            onOpenDatePicker = { showDatePicker = true },
                            onOpenTimePicker = { showTimePicker = true }
                        )
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                            .padding(bottom = 16.dp)
                    ) {
                        ExpenseInlineDetailsSection(
                            state = detailsState,
                            currentAmount = parsedAmount,
                            onCreateCameraUri = onCreateCameraUri,
                            onPersistReceipt = onPersistReceipt,
                            onStateChange = { detailsState = it }
                        )
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 680.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .padding(bottom = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    // Core Fields: Amount, Category, Payment Mode, Date & Time
                    CoreExpenseFieldsColumn(
                        amountInput = amountInput,
                        parsedAmount = parsedAmount,
                        dailySafeToSpend = dailySafeToSpend,
                        isRecurring = detailsState.isRecurring,
                        accentColor = animatedAccent,
                        categories = categories,
                        selectedCategoryId = selectedCategory?.id ?: selectedCategoryId,
                        categoryProgressMap = categoryProgressMap,
                        selectedPaymentMode = detailsState.paymentMode,
                        dateLabel = dateFmt.format(Date(detailsState.timestampMillis)),
                        timeLabel = timeFmt.format(Date(detailsState.timestampMillis)),
                        onAmountChange = ::updateAmountInput,
                        onPresetClick = ::applyQuickPreset,
                        onClearAmount = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            amountInput = ""
                        },
                        onDoneAmount = { focusManager.clearFocus() },
                        onSelectCategory = { id ->
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            selectedCategoryId = id
                        },
                        onSelectPaymentMode = { mode ->
                            detailsState = detailsState.copy(paymentMode = mode)
                        },
                        onOpenDatePicker = { showDatePicker = true },
                        onOpenTimePicker = { showTimePicker = true }
                    )

                    // Optional Details Directly Inline (No extra tab or collapsed drawer!)
                    ExpenseInlineDetailsSection(
                        state = detailsState,
                        currentAmount = parsedAmount,
                        onCreateCameraUri = onCreateCameraUri,
                        onPersistReceipt = onPersistReceipt,
                        onStateChange = { detailsState = it }
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = detailsState.timestampMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { pickedDate ->
                        val oldCal = Calendar.getInstance().apply { timeInMillis = detailsState.timestampMillis }
                        val newCal = Calendar.getInstance().apply {
                            timeInMillis = pickedDate
                            set(Calendar.HOUR_OF_DAY, oldCal.get(Calendar.HOUR_OF_DAY))
                            set(Calendar.MINUTE, oldCal.get(Calendar.MINUTE))
                        }
                        detailsState = detailsState.copy(timestampMillis = newCal.timeInMillis)
                    }
                    showDatePicker = false
                }) { Text("Set Date") }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) { Text("Cancel") }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }

    if (showTimePicker) {
        val cal = remember(detailsState.timestampMillis) {
            Calendar.getInstance().apply { timeInMillis = detailsState.timestampMillis }
        }
        val timePickerState = rememberTimePickerState(
            initialHour = cal.get(Calendar.HOUR_OF_DAY),
            initialMinute = cal.get(Calendar.MINUTE)
        )
        AlertDialog(
            onDismissRequest = { showTimePicker = false },
            title = { Text("Select Time") },
            text = { TimePicker(state = timePickerState) },
            confirmButton = {
                TextButton(onClick = {
                    val updated = Calendar.getInstance().apply {
                        timeInMillis = detailsState.timestampMillis
                        set(Calendar.HOUR_OF_DAY, timePickerState.hour)
                        set(Calendar.MINUTE, timePickerState.minute)
                    }
                    detailsState = detailsState.copy(timestampMillis = updated.timeInMillis)
                    showTimePicker = false
                }) { Text("Set Time") }
            },
            dismissButton = {
                TextButton(onClick = { showTimePicker = false }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun AddExpenseTopBar(
    isEditing: Boolean,
    onBack: () -> Unit,
    onDelete: (() -> Unit)?
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier
                .size(48.dp)
                .testTag("close_quick_add_button")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                contentDescription = stringResource(R.string.quick_log_back_cd),
                tint = MaterialTheme.colorScheme.onBackground
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isEditing) "Edit Expense" else "Add Expense",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
            Text(
                text = "Save immediately or fill optional details below",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (onDelete != null) {
            IconButton(
                onClick = onDelete,
                modifier = Modifier
                    .size(48.dp)
                    .testTag("delete_expense_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Delete expense",
                    tint = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}

@Composable
private fun CoreExpenseFieldsColumn(
    amountInput: String,
    parsedAmount: Double,
    dailySafeToSpend: Double,
    isRecurring: Boolean,
    accentColor: Color,
    categories: List<CategoryDoc>,
    selectedCategoryId: String,
    categoryProgressMap: Map<String, CategoryBreakdownItem>,
    selectedPaymentMode: PaymentMode,
    dateLabel: String,
    timeLabel: String,
    onAmountChange: (String) -> Unit,
    onPresetClick: (Int) -> Unit,
    onClearAmount: () -> Unit,
    onDoneAmount: () -> Unit,
    onSelectCategory: (String) -> Unit,
    onSelectPaymentMode: (PaymentMode) -> Unit,
    onOpenDatePicker: () -> Unit,
    onOpenTimePicker: () -> Unit
) {
    // 1. Amount Stage (INR Numeric Input + Quick INR Presets)
    AmountEntryCard(
        amountInput = amountInput,
        parsedAmount = parsedAmount,
        dailySafeToSpend = dailySafeToSpend,
        isRecurring = isRecurring,
        accentColor = accentColor,
        onAmountChange = onAmountChange,
        onPresetClick = onPresetClick,
        onClearAmount = onClearAmount,
        onDone = onDoneAmount
    )

    // 2. Category Selection Grid
    TwoRowCategoryGrid(
        categories = categories,
        selectedCategoryId = selectedCategoryId,
        progressMap = categoryProgressMap,
        onSelectCategory = onSelectCategory
    )

    // 3. Payment Mode + Date/Time Compact Core Card
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Payment Mode",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PaymentMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedPaymentMode == mode,
                        onClick = { onSelectPaymentMode(mode) },
                        label = { Text(mode.label, style = MaterialTheme.typography.labelMedium) },
                        leadingIcon = {
                            Icon(
                                imageVector = CategoryIconCatalog.iconForPaymentMode(mode),
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("payment_mode_${mode.name}")
                    )
                }
            }

            Text(
                text = "Date & Time",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenDatePicker,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("expense_date_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(dateLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = onOpenTimePicker,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("expense_time_button"),
                    shape = MaterialTheme.shapes.small
                ) {
                    Icon(Icons.Rounded.Schedule, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(timeLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun AmountEntryCard(
    amountInput: String,
    parsedAmount: Double,
    dailySafeToSpend: Double,
    isRecurring: Boolean,
    accentColor: Color,
    onAmountChange: (String) -> Unit,
    onPresetClick: (Int) -> Unit,
    onClearAmount: () -> Unit,
    onDone: () -> Unit
) {
    val remainingAfterSpend = dailySafeToSpend - parsedAmount
    val safeChipColor = when {
        isRecurring -> MaterialTheme.colorScheme.primary
        dailySafeToSpend <= 0.0 -> DangerCoral
        parsedAmount <= 0.0 -> MaterialTheme.colorScheme.onSurfaceVariant
        remainingAfterSpend < 0.0 -> DangerCoral
        remainingAfterSpend < dailySafeToSpend * 0.25 -> WarningAmber
        else -> PositiveMint
    }
    val safeLabel = when {
        isRecurring -> "Recurring / Fixed • excluded from daily safe-to-spend"
        dailySafeToSpend <= 0.0 -> "Daily variable budget reached (₹0 safe today)"
        parsedAmount <= 0.0 -> "Safe today: ${CurrencyFormatter.format(dailySafeToSpend, CurrencyOption.INR)}"
        remainingAfterSpend >= 0.0 -> "Left today: ${CurrencyFormatter.format(remainingAfterSpend, CurrencyOption.INR)}"
        else -> "Over daily safe by ${CurrencyFormatter.format(-remainingAfterSpend, CurrencyOption.INR)}"
    }

    val amountFontSize = when {
        amountInput.length >= 8 -> 34.sp
        amountInput.length >= 6 -> 40.sp
        else -> 46.sp
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.30f)),
        tonalElevation = 1.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "AMOUNT (INR)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )

            Spacer(modifier = Modifier.height(6.dp))

            // Prominent Numeric Keyboard Amount Input with ₹ Prefix
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                Text(
                    text = CurrencyFormatter.INR_SYMBOL,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold
                    ),
                    color = accentColor
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.widthIn(min = 120.dp, max = 260.dp)
                ) {
                    if (amountInput.isEmpty()) {
                        Text(
                            text = "0",
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = JetBrainsMonoFont,
                                fontSize = amountFontSize,
                                lineHeight = (amountFontSize.value + 4f).sp,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.34f),
                            textAlign = TextAlign.Center
                        )
                    }
                    BasicTextField(
                        value = amountInput,
                        onValueChange = onAmountChange,
                        singleLine = true,
                        textStyle = MaterialTheme.typography.displayLarge.copy(
                            fontFamily = JetBrainsMonoFont,
                            fontSize = amountFontSize,
                            lineHeight = (amountFontSize.value + 4f).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        ),
                        cursorBrush = SolidColor(accentColor),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onDone() }),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_add_amount_input")
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Live Safe-to-Spend Impact Chip
            Surface(
                shape = CircleShape,
                color = safeChipColor.copy(alpha = 0.12f)
            ) {
                Text(
                    text = safeLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = safeChipColor,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // One-Tap INR Quick Amount Chips
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                QUICK_INR_PRESETS.forEach { preset ->
                    Surface(
                        onClick = { onPresetClick(preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.12f),
                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.24f)),
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("quick_preset_$preset")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Text(
                                text = "+${CurrencyFormatter.INR_SYMBOL}$preset",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFont),
                                color = accentColor,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                if (amountInput.isNotEmpty()) {
                    Surface(
                        onClick = onClearAmount,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .height(38.dp)
                            .testTag("quick_clear_amount")
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp)
                        ) {
                            Text(
                                text = "C",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TwoRowCategoryGrid(
    categories: List<CategoryDoc>,
    selectedCategoryId: String,
    progressMap: Map<String, CategoryBreakdownItem>,
    onSelectCategory: (String) -> Unit
) {
    val columns = remember(categories) { categories.chunked(2) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Category",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                fontWeight = FontWeight.SemiBold
            )
            val chosenName = categories.firstOrNull { it.id == selectedCategoryId }?.name
            if (chosenName != null) {
                Text(
                    text = chosenName,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (columns.size <= 4) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                columns.forEach { pair ->
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { cat ->
                            CategoryGridTile(
                                category = cat,
                                isSelected = cat.id == selectedCategoryId,
                                progress = progressMap[cat.id],
                                onClick = { onSelectCategory(cat.id) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.height(64.dp))
                        }
                    }
                }
            }
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(columns) { pair ->
                    Column(
                        modifier = Modifier.width(86.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { cat ->
                            CategoryGridTile(
                                category = cat,
                                isSelected = cat.id == selectedCategoryId,
                                progress = progressMap[cat.id],
                                onClick = { onSelectCategory(cat.id) },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryGridTile(
    category: CategoryDoc,
    isSelected: Boolean,
    progress: CategoryBreakdownItem?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val catColor = Color(category.colorHex)
    val scale by animateFloatAsState(
        targetValue = if (isSelected) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "catTileScale"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isSelected) catColor else MaterialTheme.colorScheme.surface,
        animationSpec = tween(180),
        label = "catTileBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isSelected) catColor else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "catTileBorder"
    )
    val capWarningColor = when {
        progress != null && progress.budgetCap > 0.0 && progress.capRatio >= 1.0 -> DangerCoral
        progress != null && progress.budgetCap > 0.0 && progress.capRatio >= 0.8 -> WarningAmber
        else -> null
    }
    val shortName = remember(category.name) {
        category.name.substringBefore("/").trim().ifEmpty { category.name }
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .scale(scale)
            .height(64.dp)
            .testTag("category_chip_${category.id}"),
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, borderColor),
        tonalElevation = if (isSelected) 3.dp else 0.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (isSelected) Color.White.copy(alpha = 0.22f)
                            else catColor.copy(alpha = 0.14f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = CategoryIconCatalog.iconForKey(category.iconKey),
                        contentDescription = category.name,
                        tint = if (isSelected) Color.White else catColor,
                        modifier = Modifier.size(17.dp)
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = shortName,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
            }

            if (capWarningColor != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(6.dp)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isSelected) Color.White else capWarningColor)
                )
            }
        }
    }
}

@Composable
private fun StickySaveFooter(
    canSave: Boolean,
    isEditing: Boolean,
    parsedAmount: Double,
    categoryName: String,
    isRecurring: Boolean,
    accentColor: Color,
    onClick: () -> Unit
) {
    val containerColor by animateColorAsState(
        targetValue = if (canSave) accentColor else MaterialTheme.colorScheme.surfaceVariant,
        animationSpec = tween(220),
        label = "saveBtnBg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (canSave) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220),
        label = "saveBtnFg"
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
        tonalElevation = 4.dp,
        shadowElevation = 8.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            contentAlignment = Alignment.Center
        ) {
            Button(
                onClick = onClick,
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
                    .height(54.dp)
                    .testTag("save_expense_button"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = containerColor,
                    contentColor = contentColor,
                    disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                    disabledContentColor = MaterialTheme.colorScheme.onSurfaceVariant
                )
            ) {
                Icon(
                    imageVector = if (canSave) Icons.Rounded.Bolt else Icons.Rounded.Check,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = when {
                        !canSave -> stringResource(R.string.quick_log_enter_amount_cta)
                        isEditing -> "Update ${CurrencyFormatter.format(parsedAmount, CurrencyOption.INR)}"
                        isRecurring -> "Save Fixed ${CurrencyFormatter.format(parsedAmount, CurrencyOption.INR)} • $categoryName"
                        else -> "Save ${CurrencyFormatter.format(parsedAmount, CurrencyOption.INR)} • $categoryName"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
