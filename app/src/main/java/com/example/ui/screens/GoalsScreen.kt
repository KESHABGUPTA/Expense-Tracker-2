package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.firebase.SavingsGoalDoc
import com.example.data.firebase.SavingsGoalMetrics
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.ThemeMode
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HeroForestDarkEnd
import com.example.ui.theme.HeroForestDarkStart
import com.example.ui.theme.HeroForestEnd
import com.example.ui.theme.HeroForestStart
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.PositiveMint
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.LedgerUiState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val QUICK_DEPOSITS = listOf(100, 250, 500)

@Composable
fun GoalsScreen(
    uiState: LedgerUiState,
    onSaveGoal: (
        existingId: String?,
        title: String,
        iconKey: String,
        colorHex: Long,
        targetAmount: Double,
        savedAmount: Double,
        targetDateMillis: Long,
        notes: String
    ) -> Unit,
    onAddDeposit: (SavingsGoalDoc, Double) -> Unit,
    onDeleteGoal: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val currency = CurrencyOption.INR
    val goals = uiState.savingsGoals
    val isDark = when (uiState.preferences.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    var showEditor by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoalDoc?>(null) }
    var selectedPreset by remember { mutableStateOf<GoalPresetTemplate?>(null) }
    var customDepositTarget by remember { mutableStateOf<SavingsGoalDoc?>(null) }

    val totalSaved = remember(goals) { goals.sumOf { it.goal.savedAmount } }
    val totalTarget = remember(goals) { goals.sumOf { it.goal.targetAmount } }
    val totalWeeklyRequired = remember(goals) {
        goals.filter { !it.goal.completed && it.remainingAmount > 0.0 }.sumOf { it.weeklyRequired }
    }
    val activeGoalsCount = remember(goals) { goals.count { !it.goal.completed } }
    val overallProgress = if (totalTarget > 0.0) (totalSaved / totalTarget).toFloat().coerceIn(0f, 1f) else 0f

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Piggy Bank Goals",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Weekly set-aside targets synced to your account",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    FilledTonalButton(
                        onClick = {
                            editingGoal = null
                            selectedPreset = null
                            showEditor = true
                        },
                        modifier = Modifier
                            .height(44.dp)
                            .testTag("add_savings_goal_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("New Goal", fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            // Hero Piggy Bank Summary Card
            item {
                PiggyBankHeroCard(
                    totalSaved = totalSaved,
                    totalTarget = totalTarget,
                    overallProgress = overallProgress,
                    totalWeeklyRequired = totalWeeklyRequired,
                    activeCount = activeGoalsCount,
                    currency = currency,
                    isDark = isDark
                )
            }

            if (goals.isEmpty()) {
                item {
                    EmptyGoalsStarterCard(
                        onPickTemplate = { preset ->
                            editingGoal = null
                            selectedPreset = preset
                            showEditor = true
                        },
                        onCreateCustom = {
                            editingGoal = null
                            selectedPreset = null
                            showEditor = true
                        }
                    )
                }
            } else {
                items(goals, key = { it.goal.id }) { metrics ->
                    SavingsGoalCard(
                        metrics = metrics,
                        currency = currency,
                        onQuickDeposit = { amount -> onAddDeposit(metrics.goal, amount) },
                        onCustomDeposit = { customDepositTarget = metrics.goal },
                        onEdit = {
                            editingGoal = metrics.goal
                            selectedPreset = null
                            showEditor = true
                        }
                    )
                }
            }
        }
    }

    if (showEditor) {
        SavingsGoalEditorSheet(
            currency = currency,
            editingGoal = editingGoal,
            initialPreset = selectedPreset,
            onSave = onSaveGoal,
            onDelete = onDeleteGoal,
            onDismiss = {
                showEditor = false
                editingGoal = null
                selectedPreset = null
            }
        )
    }

    customDepositTarget?.let { goal ->
        CustomDepositDialog(
            goal = goal,
            currency = currency,
            onConfirm = { amount ->
                onAddDeposit(goal, amount)
                customDepositTarget = null
            },
            onDismiss = { customDepositTarget = null }
        )
    }
}

@Composable
private fun PiggyBankHeroCard(
    totalSaved: Double,
    totalTarget: Double,
    overallProgress: Float,
    totalWeeklyRequired: Double,
    activeCount: Int,
    currency: CurrencyOption,
    isDark: Boolean
) {
    val animProgress by animateFloatAsState(
        targetValue = overallProgress,
        animationSpec = tween(650, easing = FastOutSlowInEasing),
        label = "piggyProgress"
    )
    val gradient = Brush.linearGradient(
        colors = if (isDark) listOf(HeroForestDarkStart, HeroForestDarkEnd)
        else listOf(HeroForestStart, HeroForestEnd)
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .background(gradient)
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            drawCircle(
                color = Color.White.copy(alpha = 0.06f),
                radius = size.width * 0.38f,
                center = Offset(size.width * 0.90f, size.height * 0.16f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.05f),
                radius = size.width * 0.28f,
                center = Offset(size.width * 0.85f, size.height * 0.20f),
                style = Stroke(width = 1.5.dp.toPx())
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Savings,
                    contentDescription = null,
                    tint = PositiveMint,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Total Piggy Bank Saved",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White.copy(alpha = 0.84f),
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    shape = CircleShape,
                    color = Color.White.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = "$activeCount active",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = CurrencyFormatter.format(totalSaved, currency),
                style = MaterialTheme.typography.displayMedium.copy(fontFamily = JetBrainsMonoFont),
                color = Color.White,
                modifier = Modifier.testTag("piggy_bank_total_saved")
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (totalTarget > 0.0) {
                        "${(overallProgress * 100).roundToInt()}% of ${CurrencyFormatter.formatCompact(totalTarget, currency)} target"
                    } else {
                        "Set your first target below"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.82f)
                )
                if (totalWeeklyRequired > 0.0) {
                    Text(
                        text = "Need ${CurrencyFormatter.formatCompact(totalWeeklyRequired, currency)}/wk",
                        style = MaterialTheme.typography.labelSmall,
                        color = PositiveMint,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            Spacer(modifier = Modifier.height(7.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White.copy(alpha = 0.18f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animProgress)
                        .height(8.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(PositiveMint)
                )
            }
        }
    }
}

@Composable
private fun SavingsGoalCard(
    metrics: SavingsGoalMetrics,
    currency: CurrencyOption,
    onQuickDeposit: (Double) -> Unit,
    onCustomDeposit: () -> Unit,
    onEdit: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val goal = metrics.goal
    val accent = Color(goal.colorHex)
    val dateFmt = remember { SimpleDateFormat("MMM d, yyyy", Locale.getDefault()) }
    val animProgress by animateFloatAsState(
        targetValue = metrics.progressFraction,
        animationSpec = tween(580, easing = FastOutSlowInEasing),
        label = "goalProgress"
    )
    val isReached = goal.completed || metrics.remainingAmount <= 0.0

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_card_${goal.id}"),
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isReached) 1.5.dp else 1.dp,
            color = if (isReached) PositiveMint else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = goalIconForKey(goal.iconKey),
                        contentDescription = goal.title,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (isReached) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = "Goal reached",
                                tint = PositiveMint,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append("Target: ${dateFmt.format(Date(goal.targetDateMillis))}")
                            if (!isReached) {
                                append(if (metrics.overdue) " • Past due" else " • ${metrics.daysLeft}d left")
                            }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (metrics.overdue && !isReached) DangerCoral else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onEdit,
                    modifier = Modifier.size(40.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = "Edit goal",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            // Progress Readout + Bar
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = CurrencyFormatter.format(goal.savedAmount, currency),
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFont),
                            color = MaterialTheme.colorScheme.onSurface,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "of ${CurrencyFormatter.formatCompact(goal.targetAmount, currency)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Text(
                        text = "${(metrics.progressFraction * 100).roundToInt()}%",
                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                        color = if (isReached) PositiveMint else accent,
                        fontWeight = FontWeight.Bold
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animProgress.coerceAtLeast(0.02f))
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (isReached) PositiveMint else accent)
                    )
                }
            }

            // Auto-Calculated Weekly Set-Aside Banner
            val bannerTint = when {
                isReached -> PositiveMint
                metrics.overdue -> DangerCoral
                metrics.daysLeft <= 14 -> WarningAmber
                else -> accent
            }
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = bannerTint.copy(alpha = 0.11f),
                border = BorderStroke(1.dp, bannerTint.copy(alpha = 0.22f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = if (isReached) Icons.Rounded.CheckCircle else Icons.Rounded.Schedule,
                        contentDescription = null,
                        tint = bannerTint,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isReached -> "Goal funded! You hit your savings target."
                            metrics.overdue -> "Target date passed • ${CurrencyFormatter.format(metrics.remainingAmount, currency)} left to finish"
                            else -> "Set aside ${CurrencyFormatter.format(metrics.weeklyRequired, currency)}/week (${CurrencyFormatter.formatCompact(metrics.dailyRequired, currency)}/day)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // 1-Tap Quick Deposit Row
            if (!isReached) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    QUICK_DEPOSITS.forEach { preset ->
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onQuickDeposit(preset.toDouble())
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = accent.copy(alpha = 0.12f),
                            modifier = Modifier
                                .weight(1f)
                                .height(40.dp)
                                .testTag("goal_deposit_${goal.id}_$preset")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "+${currency.symbol}$preset",
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFont),
                                    color = accent,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                    Surface(
                        onClick = onCustomDeposit,
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .weight(1.1f)
                            .height(40.dp)
                            .testTag("goal_deposit_custom_${goal.id}")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = "+ Custom",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyGoalsStarterCard(
    onPickTemplate: (GoalPresetTemplate) -> Unit,
    onCreateCustom: () -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Start your first Piggy Bank goal",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Pick a campus goal below or create your own. We'll calculate exactly how much to save every week to reach it on time.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GOAL_PRESET_TEMPLATES.take(3).forEach { template ->
                    val accent = Color(template.colorHex)
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onPickTemplate(template) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(11.dp))
                                    .background(accent.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = goalIconForKey(template.iconKey),
                                    contentDescription = template.title,
                                    tint = accent,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(template.title, style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Suggested timeline: ${template.monthsAhead} months",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Start ${template.title}",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            Button(
                onClick = onCreateCustom,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("create_custom_goal_cta"),
                shape = MaterialTheme.shapes.medium
            ) {
                Text("Create Custom Goal", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun CustomDepositDialog(
    goal: SavingsGoalDoc,
    currency: CurrencyOption,
    onConfirm: (Double) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to ${goal.title}") },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                label = { Text("Deposit amount (${currency.symbol})") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val amount = input.toDoubleOrNull() ?: 0.0
                    if (amount > 0.0) onConfirm(amount)
                }
            ) { Text("Add Savings") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
