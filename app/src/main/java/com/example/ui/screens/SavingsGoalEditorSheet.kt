package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DirectionsBike
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HealthAndSafety
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.firebase.SavingsGoalCalculator
import com.example.data.firebase.SavingsGoalDoc
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.ui.theme.JetBrainsMonoFont
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

data class GoalPresetTemplate(
    val title: String,
    val iconKey: String,
    val colorHex: Long,
    val monthsAhead: Int
)

val GOAL_PRESET_TEMPLATES = listOf(
    GoalPresetTemplate("New Laptop", "laptop", 0xFF2563EB, 6),
    GoalPresetTemplate("Concert Ticket", "concert", 0xFFDB2777, 2),
    GoalPresetTemplate("Semester Trip", "trip", 0xFF0F766E, 4),
    GoalPresetTemplate("Headphones", "headphones", 0xFF7C3AED, 2),
    GoalPresetTemplate("Emergency Fund", "emergency", 0xFF059669, 6),
    GoalPresetTemplate("New Phone", "phone", 0xFFD97706, 5)
)

private val GOAL_COLORS = listOf(
    0xFF0F766E, 0xFF2563EB, 0xFFDB2777, 0xFF7C3AED, 0xFFD97706, 0xFF059669, 0xFFEA580C
)

private val GOAL_ICON_KEYS = listOf(
    "laptop", "concert", "trip", "headphones", "phone", "bike", "emergency", "savings"
)

fun goalIconForKey(key: String): ImageVector = when (key) {
    "laptop" -> Icons.Rounded.LaptopMac
    "concert" -> Icons.Rounded.ConfirmationNumber
    "trip" -> Icons.Rounded.Flight
    "headphones" -> Icons.Rounded.Headphones
    "phone" -> Icons.Rounded.Smartphone
    "bike" -> Icons.Rounded.DirectionsBike
    "emergency" -> Icons.Rounded.HealthAndSafety
    else -> Icons.Rounded.Savings
}

private fun monthsFromNowMillis(months: Int): Long {
    val cal = Calendar.getInstance()
    cal.add(Calendar.MONTH, months)
    return cal.timeInMillis
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalEditorSheet(
    currency: CurrencyOption,
    editingGoal: SavingsGoalDoc? = null,
    initialPreset: GoalPresetTemplate? = null,
    onSave: (
        existingId: String?,
        title: String,
        iconKey: String,
        colorHex: Long,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        notes: String
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }

    var title by remember(editingGoal, initialPreset) {
        mutableStateOf(editingGoal?.title ?: initialPreset?.title ?: "")
    }
    var targetInput by remember(editingGoal) {
        mutableStateOf(
            if (editingGoal != null && editingGoal.targetAmount > 0.0) {
                if (editingGoal.targetAmount % 1.0 == 0.0) editingGoal.targetAmount.toInt().toString()
                else String.format(Locale.US, "%.2f", editingGoal.targetAmount)
            } else ""
        )
    }
    var savedInput by remember(editingGoal) {
        mutableStateOf(
            if (editingGoal != null && editingGoal.savedAmount > 0.0) {
                if (editingGoal.savedAmount % 1.0 == 0.0) editingGoal.savedAmount.toInt().toString()
                else String.format(Locale.US, "%.2f", editingGoal.savedAmount)
            } else ""
        )
    }
    var iconKey by remember(editingGoal, initialPreset) {
        mutableStateOf(editingGoal?.iconKey ?: initialPreset?.iconKey ?: "savings")
    }
    var colorHex by remember(editingGoal, initialPreset) {
        mutableLongStateOf(editingGoal?.colorHex ?: initialPreset?.colorHex ?: 0xFF0F766E)
    }
    var targetDateMillis by remember(editingGoal, initialPreset) {
        mutableLongStateOf(
            editingGoal?.targetDateMillis
                ?: monthsFromNowMillis(initialPreset?.monthsAhead ?: 3)
        )
    }
    var notes by remember(editingGoal) { mutableStateOf(editingGoal?.notes ?: "") }
    var showDatePicker by remember { mutableStateOf(false) }

    val parsedTarget = targetInput.toDoubleOrNull() ?: 0.0
    val parsedSaved = savedInput.toDoubleOrNull() ?: 0.0
    val canSave = title.isNotBlank() && parsedTarget > 0.0

    val previewMetrics = remember(parsedTarget, parsedSaved, targetDateMillis) {
        if (parsedTarget > 0.0) {
            SavingsGoalCalculator.evaluate(
                SavingsGoalDoc(
                    title = title,
                    targetAmount = parsedTarget,
                    savedAmount = parsedSaved.coerceAtLeast(0.0),
                    targetDateMillis = targetDateMillis
                )
            )
        } else null
    }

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
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (editingGoal == null) "New Piggy Bank Goal" else "Edit Savings Goal",
                        style = MaterialTheme.typography.titleLarge
                    )
                    Text(
                        text = "We automatically calculate your weekly savings pace",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (editingGoal != null && onDelete != null) {
                    IconButton(
                        onClick = {
                            onDelete(editingGoal.id)
                            onDismiss()
                        },
                        modifier = Modifier.testTag("delete_goal_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Delete goal",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close")
                }
            }

            if (editingGoal == null) {
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    GOAL_PRESET_TEMPLATES.forEach { preset ->
                        FilterChip(
                            selected = title == preset.title && iconKey == preset.iconKey,
                            onClick = {
                                title = preset.title
                                iconKey = preset.iconKey
                                colorHex = preset.colorHex
                                targetDateMillis = monthsFromNowMillis(preset.monthsAhead)
                            },
                            label = { Text(preset.title, style = MaterialTheme.typography.labelSmall) },
                            leadingIcon = {
                                Icon(
                                    imageVector = goalIconForKey(preset.iconKey),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text("Goal name (e.g., New Laptop, Concert Ticket)") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_title_input"),
                shape = MaterialTheme.shapes.small
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = targetInput,
                    onValueChange = { targetInput = it },
                    label = { Text("Target (${currency.symbol})") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_target_input"),
                    shape = MaterialTheme.shapes.small
                )
                OutlinedTextField(
                    value = savedInput,
                    onValueChange = { savedInput = it },
                    label = { Text("Saved so far") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_saved_input"),
                    shape = MaterialTheme.shapes.small
                )
            }

            // Target Date Selector + Fast Horizon Chips
            Text(
                text = "Target Date",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            OutlinedButton(
                onClick = { showDatePicker = true },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("goal_date_picker_button"),
                shape = MaterialTheme.shapes.small
            ) {
                Icon(Icons.Rounded.CalendarToday, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(dateFmt.format(Date(targetDateMillis)), fontWeight = FontWeight.SemiBold)
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(1 to "+1 mo", 3 to "+3 mo", 6 to "+6 mo", 12 to "+1 yr").forEach { (months, label) ->
                    Surface(
                        onClick = { targetDateMillis = monthsFromNowMillis(months) },
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1f)
                            .height(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }

            // Icon & Color Pickers
            Text(
                text = "Icon & Accent",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GOAL_ICON_KEYS.forEach { key ->
                    val selected = iconKey == key
                    val accent = Color(colorHex)
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) accent else MaterialTheme.colorScheme.surfaceVariant)
                            .clickable { iconKey = key },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = goalIconForKey(key),
                            contentDescription = key,
                            tint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                GOAL_COLORS.forEach { hex ->
                    val selected = colorHex == hex
                    Box(
                        modifier = Modifier
                            .size(if (selected) 34.dp else 28.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .clickable { colorHex = hex }
                    )
                }
            }

            OutlinedTextField(
                value = notes,
                onValueChange = { notes = it },
                label = { Text("Motivation note (optional)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.small
            )

            // Live Weekly Target Calculation Preview
            if (previewMetrics != null) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color(colorHex).copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, Color(colorHex).copy(alpha = 0.28f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "AUTO-CALCULATED WEEKLY PLAN",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(colorHex),
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (previewMetrics.remainingAmount <= 0.0) {
                                    "Already 100% funded!"
                                } else {
                                    "Set aside ${CurrencyFormatter.format(previewMetrics.weeklyRequired, currency)} / week"
                                },
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Bold
                            )
                            if (previewMetrics.remainingAmount > 0.0) {
                                Text(
                                    text = "${CurrencyFormatter.format(previewMetrics.dailyRequired, currency)}/day • ${previewMetrics.daysLeft} days until ${dateFmt.format(Date(targetDateMillis))}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = {
                    onSave(
                        editingGoal?.id?.takeIf { it.isNotBlank() },
                        title.trim(),
                        iconKey,
                        colorHex,
                        parsedTarget,
                        parsedSaved.coerceAtLeast(0.0),
                        targetDateMillis,
                        notes.trim()
                    )
                    onDismiss()
                },
                enabled = canSave,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_goal_button"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text(
                    text = if (editingGoal == null) "Create Savings Goal" else "Update Goal",
                    fontWeight = FontWeight.Bold
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = targetDateMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    datePickerState.selectedDateMillis?.let { targetDateMillis = it }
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
}
