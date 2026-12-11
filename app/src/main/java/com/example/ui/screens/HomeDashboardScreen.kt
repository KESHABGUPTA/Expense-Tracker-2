package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.autodetect.PendingTransactionAlert
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.model.CategoryIconCatalog
import com.example.data.model.CurrencyFormatter
import com.example.data.model.ThemeMode
import com.example.ui.components.BudgetAlertBanner
import com.example.ui.components.ExpenseRowCard
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.HeroForestDarkEnd
import com.example.ui.theme.HeroForestDarkStart
import com.example.ui.theme.HeroForestEnd
import com.example.ui.theme.HeroForestStart
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.PositiveMint
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.LedgerUiState

@Composable
fun HomeDashboardScreen(
    uiState: LedgerUiState,
    onQuickAddClick: (preselectedCategoryId: String?) -> Unit,
    onAddIncomeClick: () -> Unit,
    onOpenAutoDetect: () -> Unit,
    onConfirmAlert: (PendingTransactionAlert) -> Unit,
    onDismissAlert: (String) -> Unit,
    onChangeAlertCategory: (String, String) -> Unit,
    onOpenGoals: () -> Unit,
    onExpenseClick: (ExpenseWithCategory) -> Unit,
    onSettleSplit: (String) -> Unit,
    onViewAllHistory: () -> Unit,
    onToggleTheme: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val prefs = uiState.preferences
    val analytics = uiState.analytics
    val currency = prefs.currency
    val isDark = when (prefs.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val progressAnim by animateFloatAsState(
        targetValue = analytics.budgetUsedFraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600),
        label = "heroProgress"
    )
    val barColor = when {
        analytics.budgetUsedFraction >= 1f -> DangerCoral
        analytics.budgetUsedFraction >= 0.8f -> WarningAmber
        else -> PositiveMint
    }

    val pendingSplits = uiState.allExpenses.filter { it.expense.split && !it.expense.splitSettled }

    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top Editorial Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_student_avatar_1797000889510),
                        contentDescription = "Student profile avatar",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(46.dp)
                            .clip(CircleShape)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Hi, ${prefs.studentName}",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${prefs.universityName} • Cloud Synced",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        IconButton(
                            onClick = {
                                onToggleTheme(if (isDark) ThemeMode.LIGHT else ThemeMode.DARK)
                            },
                            modifier = Modifier.testTag("home_theme_toggle")
                        ) {
                            Icon(
                                imageVector = if (isDark) Icons.Rounded.LightMode else Icons.Rounded.DarkMode,
                                contentDescription = "Switch theme",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }

            if (!uiState.errorMessage.isNullOrBlank()) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.errorContainer
                    ) {
                        Text(
                            text = "Sync notice: ${uiState.errorMessage}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }

            // Hero Daily Safe-to-Spend & Budget Card
            item {
                val heroGradient = Brush.linearGradient(
                    colors = if (isDark) listOf(HeroForestDarkStart, HeroForestDarkEnd)
                    else listOf(HeroForestStart, HeroForestEnd)
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .background(heroGradient)
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawCircle(
                            color = Color.White.copy(alpha = 0.06f),
                            radius = size.width * 0.42f,
                            center = Offset(size.width * 0.92f, size.height * 0.14f)
                        )
                        drawCircle(
                            color = Color.White.copy(alpha = 0.05f),
                            radius = size.width * 0.32f,
                            center = Offset(size.width * 0.88f, size.height * 0.18f),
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
                            Text(
                                text = stringResource(R.string.label_daily_safe_to_spend),
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.82f),
                                modifier = Modifier.weight(1f)
                            )
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = "${analytics.daysRemainingInPeriod}d left • ${prefs.budgetPeriodMode.label}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        Text(
                            text = CurrencyFormatter.format(analytics.dailySafeToSpend, currency),
                            style = MaterialTheme.typography.displayLarge.copy(fontFamily = JetBrainsMonoFont),
                            color = Color.White,
                            modifier = Modifier.testTag("hero_safe_to_spend")
                        )

                        if (analytics.recurringMonthlyTotal > 0.0) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color.White.copy(alpha = 0.13f),
                                modifier = Modifier.testTag("hero_fixed_variable_pill")
                            ) {
                                Text(
                                    text = if (analytics.variableMonthlyBudget <= 0.0) {
                                        "${CurrencyFormatter.format(analytics.recurringMonthlyTotal, currency)} Recurring / Fixed exceeds monthly limit"
                                    } else {
                                        "${CurrencyFormatter.format(analytics.recurringMonthlyTotal, currency)} Fixed set aside • ${CurrencyFormatter.format(analytics.remainingVariableBudget.coerceAtLeast(0.0), currency)} variable left"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Budget progress bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (analytics.remainingBudget >= 0) {
                                    "${CurrencyFormatter.format(analytics.remainingBudget, currency)} left"
                                } else {
                                    "Over by ${CurrencyFormatter.format(-analytics.remainingBudget, currency)}"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                            Text(
                                text = "${(analytics.budgetUsedFraction * 100).toInt()}% of ${CurrencyFormatter.formatCompact(analytics.activeBudgetLimit, currency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.78f)
                            )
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
                                    .fillMaxWidth(progressAnim)
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(barColor)
                            )
                        }

                        Spacer(modifier = Modifier.height(16.dp))

                        // 3 Mini KPIs inside hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HeroMiniStat(
                                label = "Month Spent",
                                value = CurrencyFormatter.formatCompact(analytics.totalSpentMonth, currency),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStat(
                                label = "Income",
                                value = CurrencyFormatter.formatCompact(analytics.totalIncomeMonth, currency),
                                modifier = Modifier.weight(1f)
                            )
                            HeroMiniStat(
                                label = "Owed to You",
                                value = CurrencyFormatter.formatCompact(analytics.pendingSplitTotal, currency),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Fast Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = { onQuickAddClick(null) },
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_quick_add_button"),
                        shape = MaterialTheme.shapes.medium,
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Log Expense", style = MaterialTheme.typography.labelLarge)
                    }
                    FilledTonalButton(
                        onClick = onAddIncomeClick,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("home_add_income_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Income", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // UPI & Bank Alert Auto-Detection Quick Banner
            item {
                val pendingCount = uiState.pendingAlerts.size
                Surface(
                    onClick = onOpenAutoDetect,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_upi_autodetect_banner"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (pendingCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Bolt,
                                contentDescription = "UPI and Bank SMS Auto-Detect",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (pendingCount > 0) {
                                    "$pendingCount UPI / Bank Alert${if (pendingCount > 1) "s" else ""} Ready"
                                } else {
                                    "UPI & Bank SMS Auto-Detect"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (pendingCount > 0) {
                                    "Confirm below or open inbox for 1-tap logging"
                                } else {
                                    "Auto-parse GPay, PhonePe, Paytm & Bank SMS alerts"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Auto-Detect",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 1-Tap Pending UPI/Bank Confirmation Card (directly on Home!)
            if (uiState.pendingAlerts.isNotEmpty()) {
                val topAlert = uiState.pendingAlerts.first()
                item(key = "home_pending_alert_${topAlert.id}") {
                    PendingAlertConfirmCard(
                        alert = topAlert,
                        categories = uiState.categories,
                        onSelectCategory = { catId -> onChangeAlertCategory(topAlert.id, catId) },
                        onConfirm = { onConfirmAlert(topAlert) },
                        onDismiss = { onDismissAlert(topAlert.id) }
                    )
                }
            }

            // Dynamic Budget Threshold Alerts (80% / 100%)
            if (analytics.activeAlerts.isNotEmpty()) {
                items(analytics.activeAlerts.take(2), key = { it.id }) { alert ->
                    BudgetAlertBanner(alert = alert)
                }
            }

            // Piggy Bank Savings Goal Preview Card
            item {
                val nextGoal = uiState.savingsGoals.firstOrNull { !it.goal.completed } ?: uiState.savingsGoals.firstOrNull()
                Surface(
                    onClick = onOpenGoals,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_piggy_bank_preview"),
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val goalAccent = nextGoal?.let { Color(it.goal.colorHex) } ?: PositiveMint
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(goalAccent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (nextGoal != null) goalIconForKey(nextGoal.goal.iconKey) else Icons.Rounded.Savings,
                                contentDescription = "Piggy Bank Goals",
                                tint = goalAccent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (nextGoal != null) "Piggy Bank • ${nextGoal.goal.title}" else "Piggy Bank Savings Goals",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    nextGoal == null -> "Save for a laptop, concert, or trip with auto weekly plans"
                                    nextGoal.goal.completed -> "Goal reached! Tap to manage your Piggy Bank"
                                    else -> "Set aside ${CurrencyFormatter.formatCompact(nextGoal.weeklyRequired, currency)}/wk • ${(nextGoal.progressFraction * 100).toInt()}% saved"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Open Goals",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 2-Tap Quick Category Strip
            if (uiState.categories.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "Tap a category to log in 2 taps",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(uiState.categories, key = { it.id }) { cat ->
                                val catColor = Color(cat.colorHex)
                                Surface(
                                    modifier = Modifier
                                        .testTag("quick_cat_${cat.id}")
                                        .clickable { onQuickAddClick(cat.id) },
                                    shape = MaterialTheme.shapes.medium,
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(84.dp)
                                            .padding(vertical = 12.dp, horizontal = 6.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(38.dp)
                                                .clip(RoundedCornerShape(12.dp))
                                                .background(catColor.copy(alpha = 0.14f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = CategoryIconCatalog.iconForKey(cat.iconKey),
                                                contentDescription = cat.name,
                                                tint = catColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Text(
                                            text = cat.name.substringBefore("/"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Burn Rate Preview Pill (when data exists)
            analytics.burnRate?.let { burn ->
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(
                            containerColor = if (burn.isOverPace) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                            }
                        )
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = if (burn.isOverPace) {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                },
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = burn.headline,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = if (burn.isOverPace) {
                                        MaterialTheme.colorScheme.onTertiaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    }
                                )
                                Text(
                                    text = burn.detail,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (burn.isOverPace) {
                                        MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Pending Splits / IOUs Card
            if (pendingSplits.isNotEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.medium,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.Group,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Pending IOUs (${pendingSplits.size})",
                                    style = MaterialTheme.typography.titleSmall,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = CurrencyFormatter.format(analytics.pendingSplitTotal, currency),
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFont),
                                    color = MaterialTheme.colorScheme.tertiary
                                )
                            }
                            pendingSplits.take(2).forEach { splitItem ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = splitItem.expense.title.ifBlank { splitItem.category.name },
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Medium
                                        )
                                        Text(
                                            text = "With ${splitItem.expense.splitWith.ifBlank { "Friend" }} • Owed ${CurrencyFormatter.format(splitItem.expense.splitOwedAmount, currency)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    TextButton(onClick = { onSettleSplit(splitItem.expense.id) }) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Settle")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Recent Activity Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.label_recent_activity),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    if (uiState.allExpenses.isNotEmpty()) {
                        TextButton(onClick = onViewAllHistory) {
                            Text("See All")
                        }
                    }
                }
            }

            if (uiState.allExpenses.isEmpty()) {
                item {
                    Card(
                        shape = MaterialTheme.shapes.large,
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.img_empty_ledger_1797000892816),
                                contentDescription = "Clean campus ledger illustration",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(150.dp)
                                    .clip(MaterialTheme.shapes.medium)
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = stringResource(R.string.empty_expenses_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_expenses_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(uiState.allExpenses.take(6), key = { it.expense.id }) { item ->
                    ExpenseRowCard(
                        item = item,
                        currency = currency,
                        showFullDate = true,
                        onClick = { onExpenseClick(item) }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroMiniStat(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color.White.copy(alpha = 0.11f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.74f),
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFont),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
        }
    }
}
