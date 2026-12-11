package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Star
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.TrendTimeframe
import com.example.domain.AnalyticsSnapshot
import com.example.domain.TrendPoint
import com.example.ui.components.CategoryDonutChart
import com.example.ui.components.PaymentModeDistribution
import com.example.ui.components.SpendingTrendChart
import com.example.ui.components.TrendChartStyle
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
    var chartStyle by remember { mutableStateOf(TrendChartStyle.BAR) }

    BoxWithConstraints(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.TopCenter
    ) {
        val isWide = maxWidth >= 680.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = if (isWide) 980.dp else 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Dashboard Header + Budget Health Pill
            item {
                AnalyticsHeader(
                    periodLabel = uiState.preferences.budgetPeriodMode.label,
                    budgetUsedFraction = analytics.budgetUsedFraction,
                    hasData = uiState.allExpenses.isNotEmpty()
                )
            }

            // 4 Overview KPI Cards: Total Spent, Remaining Budget, Total Income, Daily Average Spend
            item {
                OverviewMetricsGrid(
                    analytics = analytics,
                    currency = currency,
                    isWide = isWide
                )
            }

            if (uiState.allExpenses.isEmpty()) {
                item {
                    EmptyAnalyticsCard()
                }
            } else {
                // Primary Charts Section (Side-by-side on tablets, stacked on phones)
                if (isWide && analytics.categoryBreakdown.isNotEmpty()) {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            SpendingTrendsCard(
                                timeframe = timeframe,
                                chartStyle = chartStyle,
                                points = trendPoints,
                                currency = currency,
                                onSelectTimeframe = onSelectTimeframe,
                                onSelectStyle = { chartStyle = it },
                                modifier = Modifier.weight(1.1f)
                            )
                            CategoryBreakdownCard(
                                analytics = analytics,
                                currency = currency,
                                modifier = Modifier.weight(0.95f)
                            )
                        }
                    }
                } else {
                    item {
                        SpendingTrendsCard(
                            timeframe = timeframe,
                            chartStyle = chartStyle,
                            points = trendPoints,
                            currency = currency,
                            onSelectTimeframe = onSelectTimeframe,
                            onSelectStyle = { chartStyle = it }
                        )
                    }

                    if (analytics.categoryBreakdown.isNotEmpty()) {
                        item {
                            CategoryBreakdownCard(
                                analytics = analytics,
                                currency = currency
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

                item {
                    SmartInsightsSection(
                        analytics = analytics,
                        currency = currency
                    )
                }

                // Budget vs Actual Progress Bars per Category
                if (analytics.budgetVsActual.isNotEmpty()) {
                    item {
                        BudgetVsActualCard(
                            analytics = analytics,
                            currency = currency
                        )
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

            // Export Report Card
            item {
                ExportReportCard(
                    onExportCsv = onExportCsv,
                    onExportPdf = onExportPdf
                )
            }
        }
    }
}

@Composable
private fun AnalyticsHeader(
    periodLabel: String,
    budgetUsedFraction: Float,
    hasData: Boolean
) {
    val (statusLabel, statusColor) = when {
        !hasData -> "Ready" to MaterialTheme.colorScheme.primary
        budgetUsedFraction >= 1f -> "Over Budget" to DangerCoral
        budgetUsedFraction >= 0.8f -> "Watch Pace" to WarningAmber
        else -> "On Track" to PositiveMint
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Analytics Dashboard",
                style = MaterialTheme.typography.headlineMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(2.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CloudDone,
                    contentDescription = "Synced to cloud",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "Cloud-synced • $periodLabel view",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Surface(
            shape = CircleShape,
            color = statusColor.copy(alpha = 0.14f),
            border = BorderStroke(1.dp, statusColor.copy(alpha = 0.30f))
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = statusLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = statusColor,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun OverviewMetricsGrid(
    analytics: AnalyticsSnapshot,
    currency: CurrencyOption,
    isWide: Boolean
) {
    val mom = analytics.monthOverMonthPercent
    val spentBadge = when {
        analytics.recurringMonthlyTotal > 0.0 -> "Incl. ${CurrencyFormatter.formatCompact(analytics.recurringMonthlyTotal, currency)} fixed"
        mom == null -> "This month"
        mom > 0.0 -> "↑ ${String.format(Locale.US, "%.0f%%", mom)} vs last mo"
        mom < 0.0 -> "↓ ${String.format(Locale.US, "%.0f%%", abs(mom))} vs last mo"
        else -> "Same as last mo"
    }
    val remainingColor = when {
        analytics.remainingBudget < 0.0 -> DangerCoral
        analytics.budgetUsedFraction >= 0.8f -> WarningAmber
        else -> PositiveMint
    }
    val budgetPercentInt = (analytics.budgetUsedFraction * 100f).roundToInt().coerceAtLeast(0)
    val netFlow = analytics.totalIncomeMonth - analytics.totalSpentMonth
    val incomeSubtitle = if (analytics.totalIncomeMonth > 0.0) {
        val sign = if (netFlow >= 0.0) "+" else "-"
        "Net $sign${CurrencyFormatter.formatCompact(abs(netFlow), currency)}"
    } else {
        "Allowance & stipends"
    }
    val isDailyOverSafe = analytics.dailySafeToSpend > 0.0 && analytics.dailyAverageSpend > analytics.dailySafeToSpend
    val dailyAccent = if (isDailyOverSafe) WarningAmber else MaterialTheme.colorScheme.tertiary

    val spentCard: @Composable (Modifier) -> Unit = { mod ->
        OverviewKpiCard(
            label = stringResource(R.string.label_total_spent),
            value = CurrencyFormatter.format(analytics.totalSpentMonth, currency),
            subtitle = spentBadge,
            icon = Icons.Rounded.Payments,
            accent = DangerCoral,
            testTagName = "kpi_total_spent",
            modifier = mod
        )
    }
    val remainingCard: @Composable (Modifier) -> Unit = { mod ->
        OverviewKpiCard(
            label = stringResource(R.string.label_remaining_budget),
            value = CurrencyFormatter.format(analytics.remainingBudget, currency),
            subtitle = "$budgetPercentInt% of ${CurrencyFormatter.formatCompact(analytics.activeBudgetLimit, currency)}",
            icon = Icons.Rounded.AccountBalanceWallet,
            accent = remainingColor,
            progressFraction = analytics.budgetUsedFraction.coerceIn(0f, 1f),
            testTagName = "kpi_remaining_budget",
            modifier = mod
        )
    }
    val incomeCard: @Composable (Modifier) -> Unit = { mod ->
        OverviewKpiCard(
            label = stringResource(R.string.label_total_income),
            value = CurrencyFormatter.format(analytics.totalIncomeMonth, currency),
            subtitle = incomeSubtitle,
            icon = Icons.Rounded.Savings,
            accent = PositiveMint,
            testTagName = "kpi_total_income",
            modifier = mod
        )
    }
    val dailyAvgCard: @Composable (Modifier) -> Unit = { mod ->
        OverviewKpiCard(
            label = stringResource(R.string.label_daily_average),
            value = CurrencyFormatter.format(analytics.dailyAverageSpend, currency),
            subtitle = "Variable • Safe ${CurrencyFormatter.formatCompact(analytics.dailySafeToSpend, currency)}/d",
            icon = Icons.Rounded.Speed,
            accent = dailyAccent,
            testTagName = "kpi_daily_average",
            modifier = mod
        )
    }

    if (isWide) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            spentCard(Modifier.weight(1f))
            remainingCard(Modifier.weight(1f))
            incomeCard(Modifier.weight(1f))
            dailyAvgCard(Modifier.weight(1f))
        }
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                spentCard(Modifier.weight(1f))
                remainingCard(Modifier.weight(1f))
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                incomeCard(Modifier.weight(1f))
                dailyAvgCard(Modifier.weight(1f))
            }
        }
    }
}

@Composable
private fun OverviewKpiCard(
    label: String,
    value: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    testTagName: String,
    progressFraction: Float? = null,
    modifier: Modifier = Modifier
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val animatedProgress by animateFloatAsState(
        targetValue = progressFraction ?: 0f,
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "kpiProgress"
    )

    Surface(
        modifier = modifier.testTag(testTagName),
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    drawRect(color = surfaceColor)
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(accent.copy(alpha = 0.13f), Color.Transparent),
                            center = Offset(size.width * 0.92f, size.height * 0.08f),
                            radius = size.width * 0.78f
                        )
                    )
                }
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(accent.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = label,
                        tint = accent,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontFamily = JetBrainsMonoFont,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = accent,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            if (progressFraction != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedProgress.coerceIn(0.02f, 1f))
                            .height(5.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun SpendingTrendsCard(
    timeframe: TrendTimeframe,
    chartStyle: TrendChartStyle,
    points: List<TrendPoint>,
    currency: CurrencyOption,
    onSelectTimeframe: (TrendTimeframe) -> Unit,
    onSelectStyle: (TrendChartStyle) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.label_spending_trends),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap any bar or point to inspect",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Compact Bar vs Line style toggle
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        TrendChartStyle.entries.forEach { style ->
                            val selected = chartStyle == style
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
                                modifier = Modifier
                                    .testTag("chart_style_${style.name}")
                                    .clip(RoundedCornerShape(9.dp))
                                    .clickable { onSelectStyle(style) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                                ) {
                                    Icon(
                                        imageVector = if (style == TrendChartStyle.BAR) {
                                            Icons.Rounded.BarChart
                                        } else {
                                            Icons.AutoMirrored.Rounded.ShowChart
                                        },
                                        contentDescription = style.label,
                                        tint = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = style.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                }
                            }
                        }
                    }
                }
            }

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

            SpendingTrendChart(
                points = points,
                currency = currency,
                chartStyle = chartStyle
            )
        }
    }
}

@Composable
private fun CategoryBreakdownCard(
    analytics: AnalyticsSnapshot,
    currency: CurrencyOption,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column {
                Text(
                    text = stringResource(R.string.label_category_breakdown),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (analytics.recurringMonthlyTotal > 0.0) {
                        "Includes Recurring / Fixed bills • Tap slice to inspect"
                    } else {
                        "Tap a slice or row to highlight share"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            CategoryDonutChart(
                items = analytics.categoryBreakdown,
                totalSpent = analytics.totalSpentMonth,
                currency = currency
            )
        }
    }
}

@Composable
private fun SmartInsightsSection(
    analytics: AnalyticsSnapshot,
    currency: CurrencyOption
) {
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
            icon = if ((mom ?: 0.0) <= 0.0) {
                Icons.AutoMirrored.Rounded.TrendingDown
            } else {
                Icons.AutoMirrored.Rounded.TrendingUp
            },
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

@Composable
private fun BudgetVsActualCard(
    analytics: AnalyticsSnapshot,
    currency: CurrencyOption
) {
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
                val targetRatio = stat.capRatio.toFloat().coerceIn(0f, 1f)
                val animatedRatio by animateFloatAsState(
                    targetValue = targetRatio,
                    animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
                    label = "catBudgetRatio"
                )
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
                                    .fillMaxWidth(animatedRatio)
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

@Composable
private fun EmptyAnalyticsCard() {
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
                modifier = Modifier.size(44.dp)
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

@Composable
private fun ExportReportCard(
    onExportCsv: () -> Unit,
    onExportPdf: () -> Unit
) {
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
                "Save your expense logs as a spreadsheet CSV or formatted A4 PDF report directly to your device.",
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
    val animFrac by animateFloatAsState(
        targetValue = fraction.coerceIn(0.03f, 1f),
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "habitBar"
    )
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
                    .fillMaxWidth(animFrac)
                    .height(8.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(barColor)
            )
        }
    }
}
