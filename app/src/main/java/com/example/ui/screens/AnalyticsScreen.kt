package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Weekend
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CurrencyFormatter
import com.example.data.model.TrendTimeframe
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.PaymentModeDistribution
import com.example.ui.components.SpendingTrendChart
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.PositiveMint
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.LedgerUiState
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun AnalyticsScreen(
    uiState: LedgerUiState,
    onSelectTimeframe: (TrendTimeframe) -> Unit,
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit,
    modifier: Modifier = Modifier
) {
    val analytics = uiState.analytics
    val currency = uiState.preferences.currency
    val timeframe = uiState.selectedTrendTimeframe
    val trendPoints = when (timeframe) {
        TrendTimeframe.WEEKLY -> analytics.weeklyTrend
        TrendTimeframe.MONTHLY -> analytics.monthlyTrend
        TrendTimeframe.SEMESTER -> analytics.semesterTrend
    }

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
                            text = "Insights & Analytics",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Live local calculations • ${uiState.preferences.budgetPeriodMode.label} view",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // 4 Overview KPI Cards (2x2 Grid)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewKpiCard(
                            label = stringResource(R.string.label_total_spent),
                            value = CurrencyFormatter.format(analytics.totalSpentMonth, currency),
                            subtitle = "This month",
                            accent = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        OverviewKpiCard(
                            label = stringResource(R.string.label_remaining_budget),
                            value = CurrencyFormatter.format(analytics.remainingBudget, currency),
                            subtitle = "Of ${CurrencyFormatter.formatCompact(analytics.activeBudgetLimit, currency)}",
                            accent = if (analytics.remainingBudget >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OverviewKpiCard(
                            label = stringResource(R.string.label_total_income),
                            value = CurrencyFormatter.format(analytics.totalIncomeMonth, currency),
                            subtitle = "This month",
                            accent = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                        OverviewKpiCard(
                            label = stringResource(R.string.label_daily_average),
                            value = CurrencyFormatter.format(analytics.dailyAverageSpend, currency),
                            subtitle = "Safe: ${CurrencyFormatter.formatCompact(analytics.dailySafeToSpend, currency)}/d",
                            accent = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Smart Insights Section
            item {
                Text(
                    text = stringResource(R.string.label_smart_insights),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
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
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoGraph,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(40.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.empty_analytics_title),
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.empty_analytics_subtitle),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                // Burn rate + Top category + MoM + Weekend vs Weekday cards
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        analytics.burnRate?.let { burn ->
                            SmartInsightTile(
                                icon = Icons.Rounded.LocalFireDepartment,
                                title = burn.headline,
                                description = burn.detail,
                                containerColor = if (burn.isOverPace) {
                                    MaterialTheme.colorScheme.errorContainer
                                } else {
                                    MaterialTheme.colorScheme.primaryContainer
                                },
                                contentColor = if (burn.isOverPace) {
                                    MaterialTheme.colorScheme.onErrorContainer
                                } else {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                }
                            )
                        }

                        analytics.topCategory?.let { top ->
                            SmartInsightTile(
                                icon = Icons.Rounded.Star,
                                title = "Top Category: ${top.category.name}",
                                description = "${CurrencyFormatter.format(top.spent, currency)} spent (${String.format(Locale.US, "%.1f%%", top.percentageOfTotal)} of monthly total across ${top.transactionCount} entries).",
                                containerColor = MaterialTheme.colorScheme.surface,
                                contentColor = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        val mom = analytics.monthOverMonthPercent
                        SmartInsightTile(
                            icon = if ((mom ?: 0.0) <= 0.0) Icons.Rounded.TrendingDown else Icons.Rounded.TrendingUp,
                            title = "Month-over-Month Change",
                            description = when {
                                mom == null -> "Log expenses across two months to compare month-over-month spending velocity."
                                mom > 0.0 -> "Spending is up ${String.format(Locale.US, "%.1f%%", mom)} compared to last month (${CurrencyFormatter.format(analytics.lastMonthSpent, currency)})."
                                else -> "Spending is down ${String.format(Locale.US, "%.1f%%", abs(mom))} compared to last month (${CurrencyFormatter.format(analytics.lastMonthSpent, currency)})."
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        )

                        analytics.weekendVsWeekday?.let { ww ->
                            Card(
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(
                                            imageVector = Icons.Rounded.Weekend,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.tertiary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Weekend vs. Weekday Habits", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Text(
                                        text = ww.summary,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    val maxAvg = max(1.0, max(ww.weekdayDailyAvg, ww.weekendDailyAvg))
                                    HabitBarRow(
                                        label = "Weekday Avg",
                                        valueText = "${CurrencyFormatter.format(ww.weekdayDailyAvg, currency)}/d",
                                        fraction = (ww.weekdayDailyAvg / maxAvg).toFloat(),
                                        barColor = MaterialTheme.colorScheme.primary
                                    )
                                    HabitBarRow(
                                        label = "Weekend Avg",
                                        valueText = "${CurrencyFormatter.format(ww.weekendDailyAvg, currency)}/d",
                                        fraction = (ww.weekendDailyAvg / maxAvg).toFloat(),
                                        barColor = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                            }
                        }
                    }
                }

                // Spending Trends Card (Weekly / Monthly / Semester)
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
                            Text(
                                text = stringResource(R.string.label_spending_trends),
                                style = MaterialTheme.typography.titleMedium
                            )
                            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                                TrendTimeframe.entries.forEachIndexed { idx, tf ->
                                    SegmentedButton(
                                        selected = timeframe == tf,
                                        onClick = { onSelectTimeframe(tf) },
                                        shape = SegmentedButtonDefaults.itemShape(
                                            index = idx,
                                            count = TrendTimeframe.entries.size
                                        ),
                                        modifier = Modifier.testTag("trend_tab_${tf.name}")
                                    ) {
                                        Text(tf.label, style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                            SpendingTrendChart(points = trendPoints, currency = currency)
                        }
                    }
                }

                // Category Breakdown Donut Chart Card
                if (analytics.categoryBreakdown.isNotEmpty()) {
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
                                Text(
                                    text = stringResource(R.string.label_category_breakdown),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                CategoryDonutChart(
                                    items = analytics.categoryBreakdown,
                                    totalSpent = analytics.totalSpentMonth,
                                    currency = currency
                                )
                            }
                        }
                    }
                }

                // Budget vs Actual Progress Bars per Category
                if (analytics.budgetVsActual.isNotEmpty()) {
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
                                Text(
                                    text = stringResource(R.string.label_budget_vs_actual),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                analytics.budgetVsActual.forEach { stat ->
                                    val ratio = stat.capRatio.toFloat().coerceIn(0f, 1f)
                                    val barTint = when {
                                        stat.capRatio >= 1.0 -> DangerCoral
                                        stat.capRatio >= 0.8 -> WarningAmber
                                        else -> PositiveMint
                                    }
                                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = stat.category.name,
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Text(
                                                text = if (stat.budgetCap > 0.0) {
                                                    "${CurrencyFormatter.formatCompact(stat.spent, currency)} / ${CurrencyFormatter.formatCompact(stat.budgetCap, currency)} (${(stat.capRatio * 100).roundToInt()}%)"
                                                } else {
                                                    "${CurrencyFormatter.formatCompact(stat.spent, currency)} (No cap)"
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (stat.capRatio >= 1.0) DangerCoral else MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant)
                                        ) {
                                            if (stat.budgetCap > 0.0) {
                                                Box(
                                                    modifier = Modifier
                                                        .fillMaxWidth(ratio)
                                                        .height(8.dp)
                                                        .clip(RoundedCornerShape(6.dp))
                                                        .background(barTint)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Payment Mode Distribution Card
                if (analytics.paymentModeStats.isNotEmpty()) {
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
                                Text(
                                    text = stringResource(R.string.label_payment_modes),
                                    style = MaterialTheme.typography.titleMedium
                                )
                                PaymentModeDistribution(
                                    stats = analytics.paymentModeStats,
                                    currency = currency
                                )
                            }
                        }
                    }
                }
            }

            // Export Report Row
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
                        Text("Export Monthly Report", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "Save your local logs as a spreadsheet CSV or formatted A4 PDF report directly to your device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(
                                onClick = onExportCsv,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("analytics_export_csv"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Rounded.Description, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.label_export_csv))
                            }
                            OutlinedButton(
                                onClick = onExportPdf,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("analytics_export_pdf"),
                                shape = MaterialTheme.shapes.small
                            ) {
                                Icon(Icons.Rounded.PictureAsPdf, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.label_export_pdf))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverviewKpiCard(
    label: String,
    value: String,
    subtitle: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFont),
                color = accent,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun SmartInsightTile(
    icon: ImageVector,
    title: String,
    description: String,
    containerColor: Color,
    contentColor: Color
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = contentColor,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = contentColor,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.86f)
                )
            }
        }
    }
}

@Composable
private fun HabitBarRow(
    label: String,
    valueText: String,
    fraction: Float,
    barColor: Color
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium)
            Text(valueText, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(6.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(fraction.coerceIn(0.03f, 1f))
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor)
            )
        }
    }
}
