package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.OfflinePin
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.CategoryEntity
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CategoryIconCatalog
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMode
import com.example.data.model.ThemeMode
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.viewmodel.LedgerUiState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BudgetProfileScreen(
    uiState: LedgerUiState,
    onUpdateProfile: (String, String) -> Unit,
    onUpdateTheme: (ThemeMode) -> Unit,
    onUpdateCurrency: (CurrencyOption) -> Unit,
    onUpdateDefaultPayment: (PaymentMode) -> Unit,
    onUpdateBudgets: (Double, Double, BudgetPeriodMode, Int) -> Unit,
    onUpdateAlerts: (Boolean, Boolean) -> Unit,
    onAddCustomCategory: (String, String, Long, Double) -> Unit,
    onUpdateCategoryCap: (Long, Double) -> Unit,
    onDeleteCustomCategory: (CategoryEntity) -> Unit,
    onAddIncomeClick: () -> Unit,
    onExportAllCsv: () -> Unit,
    onExportMonthlyPdf: () -> Unit,
    onClearAllData: () -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val currency = prefs.currency

    var showProfileDialog by remember { mutableStateOf(false) }
    var showAddCategoryDialog by remember { mutableStateOf(false) }
    var editingCapCategory by remember { mutableStateOf<CategoryEntity?>(null) }
    var showClearConfirm by remember { mutableStateOf(false) }

    var monthlyText by remember(prefs.monthlyBudgetLimit) {
        mutableStateOf(prefs.monthlyBudgetLimit.toInt().toString())
    }
    var semesterText by remember(prefs.semesterBudgetLimit) {
        mutableStateOf(prefs.semesterBudgetLimit.toInt().toString())
    }
    var selectedPeriod by remember(prefs.budgetPeriodMode) {
        mutableStateOf(prefs.budgetPeriodMode)
    }

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = "Budget & Profile",
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }

            // Student Profile Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_student_avatar_1797000889510),
                            contentDescription = "Student avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(CircleShape)
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(prefs.studentName, style = MaterialTheme.typography.titleLarge)
                            Text(
                                prefs.universityName,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.OfflinePin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "100% Local On-Device Storage",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                        IconButton(
                            onClick = { showProfileDialog = true },
                            modifier = Modifier.testTag("edit_profile_button")
                        ) {
                            Icon(Icons.Rounded.Edit, contentDescription = "Edit profile")
                        }
                    }
                }
            }

            // Appearance, Currency & Default Payment Mode
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Preferences", style = MaterialTheme.typography.titleMedium)

                        Text("Theme", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            ThemeMode.entries.forEachIndexed { idx, mode ->
                                SegmentedButton(
                                    selected = prefs.themeMode == mode,
                                    onClick = { onUpdateTheme(mode) },
                                    shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                    modifier = Modifier.testTag("theme_mode_${mode.name}")
                                ) {
                                    Text(mode.label, style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }

                        Text("Default Currency", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            CurrencyOption.entries.forEach { opt ->
                                FilterChip(
                                    selected = prefs.currency == opt,
                                    onClick = { onUpdateCurrency(opt) },
                                    label = { Text("${opt.code} (${opt.symbol})") },
                                    modifier = Modifier.testTag("currency_${opt.code}")
                                )
                            }
                        }

                        Text("Default Payment Mode (for 3-Tap Quick Add)", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            PaymentMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = prefs.defaultPaymentMode == mode,
                                    onClick = { onUpdateDefaultPayment(mode) },
                                    label = { Text(mode.label) }
                                )
                            }
                        }
                    }
                }
            }

            // Overall Budget Controls
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Budget Limits & Alerts", style = MaterialTheme.typography.titleMedium)

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            BudgetPeriodMode.entries.forEachIndexed { idx, period ->
                                SegmentedButton(
                                    selected = selectedPeriod == period,
                                    onClick = {
                                        selectedPeriod = period
                                        onUpdateBudgets(
                                            monthlyText.toDoubleOrNull() ?: prefs.monthlyBudgetLimit,
                                            semesterText.toDoubleOrNull() ?: prefs.semesterBudgetLimit,
                                            period,
                                            prefs.semesterMonths
                                        )
                                    },
                                    shape = SegmentedButtonDefaults.itemShape(idx, BudgetPeriodMode.entries.size)
                                ) {
                                    Text("${period.label} Mode")
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = monthlyText,
                                onValueChange = { monthlyText = it },
                                label = { Text("Monthly (${currency.symbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("monthly_budget_input"),
                                shape = MaterialTheme.shapes.small
                            )
                            OutlinedTextField(
                                value = semesterText,
                                onValueChange = { semesterText = it },
                                label = { Text("Semester (${currency.symbol})") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("semester_budget_input"),
                                shape = MaterialTheme.shapes.small
                            )
                        }

                        Button(
                            onClick = {
                                onUpdateBudgets(
                                    monthlyText.toDoubleOrNull() ?: prefs.monthlyBudgetLimit,
                                    semesterText.toDoubleOrNull() ?: prefs.semesterBudgetLimit,
                                    selectedPeriod,
                                    prefs.semesterMonths
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                                .testTag("save_budget_limits_button"),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text("Save Budget Limits")
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("80% Threshold Alert", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("Warn before crossing monthly/category caps", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = prefs.alertAt80Percent,
                                onCheckedChange = { onUpdateAlerts(it, prefs.alertAt100Percent) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("100% Exceeded Alert", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                Text("Highlight caps that have been exceeded", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = prefs.alertAt100Percent,
                                onCheckedChange = { onUpdateAlerts(prefs.alertAt80Percent, it) }
                            )
                        }
                    }
                }
            }

            // Per-Category Caps & Custom Categories
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Category Caps & Custom", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    "Tap any category to set its monthly limit",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            OutlinedButton(
                                onClick = { showAddCategoryDialog = true },
                                modifier = Modifier.testTag("add_custom_category_button"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("New")
                            }
                        }

                        uiState.categories.forEach { cat ->
                            val catColor = Color(cat.colorHex)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { editingCapCategory = cat }
                                    .padding(vertical = 8.dp, horizontal = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(catColor.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = CategoryIconCatalog.iconForKey(cat.iconKey),
                                        contentDescription = cat.name,
                                        tint = catColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                                    Text(
                                        text = if (cat.monthlyBudgetCap > 0) {
                                            "Cap: ${CurrencyFormatter.format(cat.monthlyBudgetCap, currency)}/mo"
                                        } else "No monthly cap",
                                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMonoFont),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (cat.isCustom) {
                                    IconButton(onClick = { onDeleteCustomCategory(cat) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Delete custom category",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = "Edit cap",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Income & Data Export Actions
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Income & Local Data", style = MaterialTheme.typography.titleMedium)

                        OutlinedButton(
                            onClick = onAddIncomeClick,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp),
                            shape = MaterialTheme.shapes.small
                        ) {
                            Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Log Allowance, Scholarship, or Stipend")
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onExportAllCsv,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export CSV")
                            }
                            OutlinedButton(
                                onClick = onExportMonthlyPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Export PDF")
                            }
                        }

                        TextButton(
                            onClick = { showClearConfirm = true },
                            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                            modifier = Modifier.align(Alignment.End)
                        ) {
                            Text("Clear All Local Transactions")
                        }
                    }
                }
            }
        }
    }

    if (showProfileDialog) {
        var nameInput by remember { mutableStateOf(prefs.studentName) }
        var uniInput by remember { mutableStateOf(prefs.universityName) }
        AlertDialog(
            onDismissRequest = { showProfileDialog = false },
            title = { Text("Edit Student Profile") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Your Name") },
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = uniInput,
                        onValueChange = { uniInput = it },
                        label = { Text("College / University") },
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateProfile(nameInput, uniInput)
                    showProfileDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showProfileDialog = false }) { Text("Cancel") }
            }
        )
    }

    editingCapCategory?.let { cat ->
        var capInput by remember(cat) {
            mutableStateOf(if (cat.monthlyBudgetCap > 0) cat.monthlyBudgetCap.toInt().toString() else "")
        }
        AlertDialog(
            onDismissRequest = { editingCapCategory = null },
            title = { Text("${cat.name} Monthly Cap") },
            text = {
                OutlinedTextField(
                    value = capInput,
                    onValueChange = { capInput = it },
                    label = { Text("Monthly Limit (${currency.symbol}, 0 = no cap)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    onUpdateCategoryCap(cat.id, capInput.toDoubleOrNull() ?: 0.0)
                    editingCapCategory = null
                }) { Text("Save Cap") }
            },
            dismissButton = {
                TextButton(onClick = { editingCapCategory = null }) { Text("Cancel") }
            }
        )
    }

    if (showAddCategoryDialog) {
        AddCustomCategoryDialog(
            currency = currency,
            onConfirm = { name, iconKey, colorHex, cap ->
                onAddCustomCategory(name, iconKey, colorHex, cap)
                showAddCategoryDialog = false
            },
            onDismiss = { showAddCategoryDialog = false }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear all local data?") },
            text = { Text("This deletes all saved expenses, income entries, and local receipts from this device. Your categories remain intact.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearAllData()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) { Text("Clear All") }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddCustomCategoryDialog(
    currency: CurrencyOption,
    onConfirm: (name: String, iconKey: String, colorHex: Long, cap: Double) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember { mutableStateOf("") }
    var capText by remember { mutableStateOf("") }
    var selectedIconKey by remember { mutableStateOf("coffee") }
    var selectedColor by remember { mutableLongStateOf(CategoryIconCatalog.colorSwatches.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Custom Category") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Category Name (e.g., Campus Coffee)") },
                    singleLine = true
                )
                OutlinedTextField(
                    value = capText,
                    onValueChange = { capText = it },
                    label = { Text("Monthly Cap (${currency.symbol}, optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
                Text("Icon", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryIconCatalog.allChoices.forEach { choice ->
                        val isChosen = selectedIconKey == choice.key
                        Surface(
                            modifier = Modifier
                                .size(38.dp)
                                .clickable { selectedIconKey = choice.key },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isChosen) Color(selectedColor) else MaterialTheme.colorScheme.surfaceVariant
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = choice.icon,
                                    contentDescription = choice.label,
                                    tint = if (isChosen) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Text("Color", style = MaterialTheme.typography.labelMedium)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CategoryIconCatalog.colorSwatches.forEach { swatch ->
                        val isChosen = selectedColor == swatch
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(CircleShape)
                                .background(Color(swatch))
                                .clickable { selectedColor = swatch },
                            contentAlignment = Alignment.Center
                        ) {
                            if (isChosen) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(Color.White)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (name.isNotBlank()) {
                        onConfirm(name, selectedIconKey, selectedColor, capText.toDoubleOrNull() ?: 0.0)
                    }
                },
                enabled = name.isNotBlank()
            ) { Text("Create") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
