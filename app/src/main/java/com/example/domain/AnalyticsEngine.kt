package com.example.domain

import com.example.data.local.CategoryEntity
import com.example.data.local.ExpenseWithCategory
import com.example.data.local.IncomeEntity
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CurrencyFormatter
import com.example.data.model.DateRangePreset
import com.example.data.model.ExpenseFilterState
import com.example.data.model.PaymentMode
import com.example.data.model.TrendTimeframe
import com.example.data.model.UserPreferences
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.roundToInt

enum class AlertSeverity { WARNING_80, EXCEEDED_100 }

data class BudgetAlert(
    val id: String,
    val title: String,
    val message: String,
    val percentUsed: Int,
    val severity: AlertSeverity
)

data class CategoryBreakdownItem(
    val category: CategoryEntity,
    val spent: Double,
    val percentageOfTotal: Double,
    val budgetCap: Double,
    val capRatio: Double,
    val transactionCount: Int
)

data class PaymentModeStat(
    val mode: PaymentMode,
    val total: Double,
    val percentage: Double,
    val count: Int
)

data class TrendPoint(
    val label: String,
    val amount: Double,
    val isCurrentBucket: Boolean = false
)

data class BurnRateInsight(
    val dailyBurnRate: Double,
    val projectedMonthEndSpend: Double,
    val isOverPace: Boolean,
    val daysEarly: Int,
    val projectedSavings: Double,
    val headline: String,
    val detail: String
)

data class WeekendVsWeekdayInsight(
    val weekdayDailyAvg: Double,
    val weekendDailyAvg: Double,
    val weekendTotal: Double,
    val weekdayTotal: Double,
    val percentDifference: Double,
    val weekendHigher: Boolean,
    val summary: String
)

data class AnalyticsSnapshot(
    val totalSpentMonth: Double = 0.0,
    val totalSpentActivePeriod: Double = 0.0,
    val totalIncomeMonth: Double = 0.0,
    val totalIncomeAllTime: Double = 0.0,
    val activeBudgetLimit: Double = 600.0,
    val remainingBudget: Double = 600.0,
    val budgetUsedFraction: Float = 0f,
    val dailySafeToSpend: Double = 0.0,
    val daysRemainingInPeriod: Int = 1,
    val dailyAverageSpend: Double = 0.0,
    val pendingSplitTotal: Double = 0.0,
    val pendingSplitCount: Int = 0,
    val monthOverMonthPercent: Double? = null,
    val lastMonthSpent: Double = 0.0,
    val topCategory: CategoryBreakdownItem? = null,
    val categoryBreakdown: List<CategoryBreakdownItem> = emptyList(),
    val budgetVsActual: List<CategoryBreakdownItem> = emptyList(),
    val paymentModeStats: List<PaymentModeStat> = emptyList(),
    val weeklyTrend: List<TrendPoint> = emptyList(),
    val monthlyTrend: List<TrendPoint> = emptyList(),
    val semesterTrend: List<TrendPoint> = emptyList(),
    val burnRate: BurnRateInsight? = null,
    val weekendVsWeekday: WeekendVsWeekdayInsight? = null,
    val activeAlerts: List<BudgetAlert> = emptyList(),
    val allTags: List<String> = emptyList()
)

object AnalyticsEngine {

    fun filterExpenses(
        expenses: List<ExpenseWithCategory>,
        filter: ExpenseFilterState,
        nowMillis: Long = System.currentTimeMillis()
    ): List<ExpenseWithCategory> {
        val (startBound, endBound) = resolveDateBounds(filter.datePreset, filter.customStartMillis, filter.customEndMillis, nowMillis)
        val query = filter.searchQuery.trim().lowercase(Locale.getDefault())

        return expenses.filter { item ->
            val e = item.expense
            val matchesQuery = if (query.isEmpty()) true else {
                e.title.lowercase(Locale.getDefault()).contains(query) ||
                    e.notes.lowercase(Locale.getDefault()).contains(query) ||
                    e.tagsCsv.lowercase(Locale.getDefault()).contains(query) ||
                    item.category.name.lowercase(Locale.getDefault()).contains(query) ||
                    e.paymentMode.lowercase(Locale.getDefault()).contains(query) ||
                    e.splitWith.lowercase(Locale.getDefault()).contains(query)
            }
            val matchesDate = (startBound == null || e.timestamp >= startBound) &&
                (endBound == null || e.timestamp <= endBound)
            val matchesCategory = filter.selectedCategoryIds.isEmpty() || filter.selectedCategoryIds.contains(e.categoryId)
            val matchesPayment = filter.selectedPaymentModes.isEmpty() ||
                filter.selectedPaymentModes.contains(PaymentMode.fromLabel(e.paymentMode))
            val matchesMin = filter.minAmount == null || e.amount >= filter.minAmount
            val matchesMax = filter.maxAmount == null || e.amount <= filter.maxAmount
            val matchesTag = filter.selectedTag.isNullOrBlank() ||
                e.parsedTags().any { it.equals(filter.selectedTag, ignoreCase = true) }
            val matchesRecurring = !filter.onlyRecurring || e.isRecurring
            val matchesSplit = !filter.onlySplits || e.isSplit

            matchesQuery && matchesDate && matchesCategory && matchesPayment &&
                matchesMin && matchesMax && matchesTag && matchesRecurring && matchesSplit
        }
    }

    fun compute(
        allExpenses: List<ExpenseWithCategory>,
        allIncomes: List<IncomeEntity>,
        categories: List<CategoryEntity>,
        prefs: UserPreferences,
        nowMillis: Long = System.currentTimeMillis()
    ): AnalyticsSnapshot {
        val calNow = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentYear = calNow.get(Calendar.YEAR)
        val currentMonth = calNow.get(Calendar.MONTH)
        val dayOfMonth = calNow.get(Calendar.DAY_OF_MONTH)
        val totalDaysInMonth = calNow.getActualMaximum(Calendar.DAY_OF_MONTH)
        val daysLeftInMonth = max(1, totalDaysInMonth - dayOfMonth + 1)

        val monthStart = startOfMonthMillis(currentYear, currentMonth)
        val monthEnd = endOfMonthMillis(currentYear, currentMonth)

        val prevCal = Calendar.getInstance().apply {
            timeInMillis = monthStart
            add(Calendar.MONTH, -1)
        }
        val prevMonthStart = startOfMonthMillis(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH))
        val prevMonthEnd = endOfMonthMillis(prevCal.get(Calendar.YEAR), prevCal.get(Calendar.MONTH))

        val semesterStartCal = Calendar.getInstance().apply {
            timeInMillis = monthStart
            add(Calendar.MONTH, -(prefs.semesterMonths - 1))
        }
        val semesterStart = startOfMonthMillis(semesterStartCal.get(Calendar.YEAR), semesterStartCal.get(Calendar.MONTH))

        val monthExpenses = allExpenses.filter { it.expense.timestamp in monthStart..monthEnd }
        val prevMonthExpenses = allExpenses.filter { it.expense.timestamp in prevMonthStart..prevMonthEnd }
        val semesterExpenses = allExpenses.filter { it.expense.timestamp in semesterStart..monthEnd }

        val monthIncomes = allIncomes.filter { it.timestamp in monthStart..monthEnd }
        val totalIncomeMonth = monthIncomes.sumOf { it.amount }
        val totalIncomeAllTime = allIncomes.sumOf { it.amount }

        val totalSpentMonth = monthExpenses.sumOf { it.expense.amount }
        val totalSpentSemester = semesterExpenses.sumOf { it.expense.amount }
        val lastMonthSpent = prevMonthExpenses.sumOf { it.expense.amount }

        val isSemesterMode = prefs.budgetPeriodMode == BudgetPeriodMode.SEMESTER
        val activeBudgetLimit = if (isSemesterMode) prefs.semesterBudgetLimit else prefs.monthlyBudgetLimit
        val activePeriodSpent = if (isSemesterMode) totalSpentSemester else totalSpentMonth
        val remainingBudget = activeBudgetLimit - activePeriodSpent
        val budgetUsedFraction = if (activeBudgetLimit > 0.0) {
            (activePeriodSpent / activeBudgetLimit).toFloat().coerceAtLeast(0f)
        } else 0f

        val daysRemainingInPeriod = if (isSemesterMode) {
            // Remaining days in current month (semester ends at current month or estimated remaining)
            daysLeftInMonth
        } else {
            daysLeftInMonth
        }

        val dailySafeToSpend = if (remainingBudget > 0.0) {
            remainingBudget / daysRemainingInPeriod.toDouble()
        } else 0.0

        val dailyAverageSpend = if (dayOfMonth > 0) totalSpentMonth / dayOfMonth.toDouble() else 0.0

        val unsettledSplits = allExpenses.filter { it.expense.isSplit && !it.expense.splitSettled }
        val pendingSplitTotal = unsettledSplits.sumOf { it.expense.splitOwedAmount }

        val momPercent = if (lastMonthSpent > 0.0) {
            ((totalSpentMonth - lastMonthSpent) / lastMonthSpent) * 100.0
        } else null

        // Category breakdown for current month
        val spentByCategory = monthExpenses.groupBy { it.category.id }
        val allCategoryStats = categories.map { cat ->
            val items = spentByCategory[cat.id].orEmpty()
            val sum = items.sumOf { it.expense.amount }
            val pct = if (totalSpentMonth > 0.0) (sum / totalSpentMonth) * 100.0 else 0.0
            val capRatio = if (cat.monthlyBudgetCap > 0.0) sum / cat.monthlyBudgetCap else 0.0
            CategoryBreakdownItem(
                category = cat,
                spent = sum,
                percentageOfTotal = pct,
                budgetCap = cat.monthlyBudgetCap,
                capRatio = capRatio,
                transactionCount = items.size
            )
        }

        val nonZeroCategories = allCategoryStats
            .filter { it.spent > 0.0 }
            .sortedByDescending { it.spent }

        val budgetVsActual = allCategoryStats
            .filter { it.budgetCap > 0.0 || it.spent > 0.0 }
            .sortedByDescending { it.capRatio }

        // Payment mode distribution (month)
        val paymentStats = PaymentMode.entries.map { mode ->
            val matching = monthExpenses.filter { PaymentMode.fromLabel(it.expense.paymentMode) == mode }
            val sum = matching.sumOf { it.expense.amount }
            val pct = if (totalSpentMonth > 0.0) (sum / totalSpentMonth) * 100.0 else 0.0
            PaymentModeStat(mode = mode, total = sum, percentage = pct, count = matching.size)
        }.filter { it.count > 0 }.sortedByDescending { it.total }

        // Burn rate warning (monthly)
        val burnRateInsight = if (prefs.monthlyBudgetLimit > 0.0 && totalSpentMonth > 0.0) {
            val dailyRate = totalSpentMonth / max(1, dayOfMonth).toDouble()
            val projectedTotal = dailyRate * totalDaysInMonth
            if (projectedTotal > prefs.monthlyBudgetLimit) {
                val daysToExhaust = floor(prefs.monthlyBudgetLimit / dailyRate).toInt().coerceAtLeast(1)
                val daysEarly = max(1, totalDaysInMonth - daysToExhaust)
                BurnRateInsight(
                    dailyBurnRate = dailyRate,
                    projectedMonthEndSpend = projectedTotal,
                    isOverPace = true,
                    daysEarly = daysEarly,
                    projectedSavings = 0.0,
                    headline = "Budget burn rate warning",
                    detail = "At your current pace (${CurrencyFormatter.format(dailyRate, prefs.currency)}/day), you will exceed your monthly budget $daysEarly ${if (daysEarly == 1) "day" else "days"} early."
                )
            } else {
                val savings = prefs.monthlyBudgetLimit - projectedTotal
                BurnRateInsight(
                    dailyBurnRate = dailyRate,
                    projectedMonthEndSpend = projectedTotal,
                    isOverPace = false,
                    daysEarly = 0,
                    projectedSavings = savings,
                    headline = "Healthy spending pace",
                    detail = "At ${CurrencyFormatter.format(dailyRate, prefs.currency)}/day, you're on track to finish ${CurrencyFormatter.format(savings, prefs.currency)} under budget."
                )
            }
        } else null

        // Weekend vs Weekday spending habits (current month)
        val weekendVsWeekday = computeWeekendVsWeekday(monthExpenses, currentYear, currentMonth, dayOfMonth, prefs)

        // Alerts (80% and 100% thresholds)
        val alerts = buildList {
            if (activeBudgetLimit > 0.0) {
                val pct = ((activePeriodSpent / activeBudgetLimit) * 100.0).roundToInt()
                if (pct >= 100 && prefs.alertAt100Percent) {
                    add(
                        BudgetAlert(
                            id = "overall_100",
                            title = "${prefs.budgetPeriodMode.label} budget exceeded ($pct%)",
                            message = "You've spent ${CurrencyFormatter.format(activePeriodSpent, prefs.currency)} of your ${CurrencyFormatter.format(activeBudgetLimit, prefs.currency)} limit.",
                            percentUsed = pct,
                            severity = AlertSeverity.EXCEEDED_100
                        )
                    )
                } else if (pct >= 80 && prefs.alertAt80Percent) {
                    add(
                        BudgetAlert(
                            id = "overall_80",
                            title = "${prefs.budgetPeriodMode.label} budget at $pct%",
                            message = "Only ${CurrencyFormatter.format(remainingBudget.coerceAtLeast(0.0), prefs.currency)} left for $daysRemainingInPeriod days.",
                            percentUsed = pct,
                            severity = AlertSeverity.WARNING_80
                        )
                    )
                }
            }
            allCategoryStats.forEach { stat ->
                if (stat.budgetCap > 0.0) {
                    val pct = (stat.capRatio * 100.0).roundToInt()
                    if (pct >= 100 && prefs.alertAt100Percent) {
                        add(
                            BudgetAlert(
                                id = "cat_${stat.category.id}_100",
                                title = "${stat.category.name} cap exceeded ($pct%)",
                                message = "Spent ${CurrencyFormatter.format(stat.spent, prefs.currency)} vs ${CurrencyFormatter.format(stat.budgetCap, prefs.currency)} cap.",
                                percentUsed = pct,
                                severity = AlertSeverity.EXCEEDED_100
                            )
                        )
                    } else if (pct >= 80 && prefs.alertAt80Percent) {
                        add(
                            BudgetAlert(
                                id = "cat_${stat.category.id}_80",
                                title = "${stat.category.name} reached $pct%",
                                message = "${CurrencyFormatter.format((stat.budgetCap - stat.spent).coerceAtLeast(0.0), prefs.currency)} left in this category.",
                                percentUsed = pct,
                                severity = AlertSeverity.WARNING_80
                            )
                        )
                    }
                }
            }
        }

        val allTags = allExpenses
            .flatMap { it.expense.parsedTags() }
            .distinct()
            .sorted()

        return AnalyticsSnapshot(
            totalSpentMonth = totalSpentMonth,
            totalSpentActivePeriod = activePeriodSpent,
            totalIncomeMonth = totalIncomeMonth,
            totalIncomeAllTime = totalIncomeAllTime,
            activeBudgetLimit = activeBudgetLimit,
            remainingBudget = remainingBudget,
            budgetUsedFraction = budgetUsedFraction,
            dailySafeToSpend = dailySafeToSpend,
            daysRemainingInPeriod = daysRemainingInPeriod,
            dailyAverageSpend = dailyAverageSpend,
            pendingSplitTotal = pendingSplitTotal,
            pendingSplitCount = unsettledSplits.size,
            monthOverMonthPercent = momPercent,
            lastMonthSpent = lastMonthSpent,
            topCategory = nonZeroCategories.firstOrNull(),
            categoryBreakdown = nonZeroCategories,
            budgetVsActual = budgetVsActual,
            paymentModeStats = paymentStats,
            weeklyTrend = buildWeeklyTrend(allExpenses, nowMillis),
            monthlyTrend = buildMonthlyTrend(monthExpenses, currentYear, currentMonth, dayOfMonth),
            semesterTrend = buildSemesterTrend(allExpenses, currentYear, currentMonth, prefs.semesterMonths),
            burnRate = burnRateInsight,
            weekendVsWeekday = weekendVsWeekday,
            activeAlerts = alerts,
            allTags = allTags
        )
    }

    private fun computeWeekendVsWeekday(
        monthExpenses: List<ExpenseWithCategory>,
        year: Int,
        month: Int,
        elapsedDays: Int,
        prefs: UserPreferences
    ): WeekendVsWeekdayInsight? {
        if (monthExpenses.isEmpty()) return null
        var weekendDays = 0
        var weekdayDays = 0
        val iter = Calendar.getInstance().apply {
            set(year, month, 1, 12, 0, 0)
        }
        for (d in 1..elapsedDays) {
            iter.set(Calendar.DAY_OF_MONTH, d)
            val dow = iter.get(Calendar.DAY_OF_WEEK)
            if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) weekendDays++ else weekdayDays++
        }

        var weekendTotal = 0.0
        var weekdayTotal = 0.0
        val tempCal = Calendar.getInstance()
        monthExpenses.forEach { item ->
            tempCal.timeInMillis = item.expense.timestamp
            val dow = tempCal.get(Calendar.DAY_OF_WEEK)
            if (dow == Calendar.SATURDAY || dow == Calendar.SUNDAY) {
                weekendTotal += item.expense.amount
            } else {
                weekdayTotal += item.expense.amount
            }
        }

        val weekendAvg = if (weekendDays > 0) weekendTotal / weekendDays else 0.0
        val weekdayAvg = if (weekdayDays > 0) weekdayTotal / weekdayDays else 0.0
        val weekendHigher = weekendAvg >= weekdayAvg
        val base = if (weekendHigher) weekdayAvg else weekendAvg
        val pctDiff = if (base > 0.0) (abs(weekendAvg - weekdayAvg) / base) * 100.0 else 0.0

        val summary = when {
            weekendAvg == 0.0 && weekdayAvg == 0.0 -> "Not enough data yet"
            weekdayAvg == 0.0 -> "All current spending happened on weekends (${CurrencyFormatter.format(weekendAvg, prefs.currency)}/day)."
            weekendAvg == 0.0 -> "No weekend spending logged yet — weekday avg is ${CurrencyFormatter.format(weekdayAvg, prefs.currency)}/day."
            weekendHigher -> "You spend ${pctDiff.roundToInt()}% more per day on weekends (${CurrencyFormatter.format(weekendAvg, prefs.currency)}) than weekdays (${CurrencyFormatter.format(weekdayAvg, prefs.currency)})."
            else -> "Your weekday spending (${CurrencyFormatter.format(weekdayAvg, prefs.currency)}/day) is ${pctDiff.roundToInt()}% higher than weekends (${CurrencyFormatter.format(weekendAvg, prefs.currency)}/day)."
        }

        return WeekendVsWeekdayInsight(
            weekdayDailyAvg = weekdayAvg,
            weekendDailyAvg = weekendAvg,
            weekendTotal = weekendTotal,
            weekdayTotal = weekdayTotal,
            percentDifference = pctDiff,
            weekendHigher = weekendHigher,
            summary = summary
        )
    }

    private fun buildWeeklyTrend(
        allExpenses: List<ExpenseWithCategory>,
        nowMillis: Long
    ): List<TrendPoint> {
        val dayFormat = SimpleDateFormat("EEE", Locale.getDefault())
        return (6 downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                timeInMillis = nowMillis
                add(Calendar.DAY_OF_YEAR, -offset)
            }
            val start = startOfDayMillis(cal)
            val end = endOfDayMillis(cal)
            val sum = allExpenses.filter { it.expense.timestamp in start..end }.sumOf { it.expense.amount }
            TrendPoint(
                label = dayFormat.format(Date(start)),
                amount = sum,
                isCurrentBucket = offset == 0
            )
        }
    }

    private fun buildMonthlyTrend(
        monthExpenses: List<ExpenseWithCategory>,
        year: Int,
        month: Int,
        currentDayOfMonth: Int
    ): List<TrendPoint> {
        val cal = Calendar.getInstance().apply { set(year, month, 1) }
        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val totalWeeks = ceil(maxDay / 7.0).toInt().coerceIn(4, 5)
        val currentWeekIndex = ((currentDayOfMonth - 1) / 7).coerceAtMost(totalWeeks - 1)

        val buckets = DoubleArray(totalWeeks)
        val temp = Calendar.getInstance()
        monthExpenses.forEach { item ->
            temp.timeInMillis = item.expense.timestamp
            val dom = temp.get(Calendar.DAY_OF_MONTH)
            val idx = ((dom - 1) / 7).coerceIn(0, totalWeeks - 1)
            buckets[idx] += item.expense.amount
        }

        return (0 until totalWeeks).map { idx ->
            TrendPoint(
                label = "Wk ${idx + 1}",
                amount = buckets[idx],
                isCurrentBucket = idx == currentWeekIndex
            )
        }
    }

    private fun buildSemesterTrend(
        allExpenses: List<ExpenseWithCategory>,
        currentYear: Int,
        currentMonth: Int,
        semesterMonths: Int
    ): List<TrendPoint> {
        val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
        val count = semesterMonths.coerceIn(3, 6)
        return ((count - 1) downTo 0).map { offset ->
            val cal = Calendar.getInstance().apply {
                set(currentYear, currentMonth, 1, 0, 0, 0)
                add(Calendar.MONTH, -offset)
            }
            val start = startOfMonthMillis(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            val end = endOfMonthMillis(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            val sum = allExpenses.filter { it.expense.timestamp in start..end }.sumOf { it.expense.amount }
            TrendPoint(
                label = monthFormat.format(Date(start)),
                amount = sum,
                isCurrentBucket = offset == 0
            )
        }
    }

    private fun resolveDateBounds(
        preset: DateRangePreset,
        customStart: Long?,
        customEnd: Long?,
        nowMillis: Long
    ): Pair<Long?, Long?> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (preset) {
            DateRangePreset.ALL -> null to null
            DateRangePreset.TODAY -> startOfDayMillis(cal) to endOfDayMillis(cal)
            DateRangePreset.THIS_WEEK -> {
                val end = endOfDayMillis(cal)
                val startCal = Calendar.getInstance().apply {
                    timeInMillis = nowMillis
                    add(Calendar.DAY_OF_YEAR, -6)
                }
                startOfDayMillis(startCal) to end
            }
            DateRangePreset.THIS_MONTH -> {
                startOfMonthMillis(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)) to
                    endOfMonthMillis(cal.get(Calendar.YEAR), cal.get(Calendar.MONTH))
            }
            DateRangePreset.CUSTOM -> customStart to customEnd
        }
    }

    private fun startOfDayMillis(cal: Calendar): Long =
        (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun endOfDayMillis(cal: Calendar): Long =
        (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis

    private fun startOfMonthMillis(year: Int, month: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, 1, 0, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun endOfMonthMillis(year: Int, month: Int): Long =
        Calendar.getInstance().apply {
            set(year, month, 1, 23, 59, 59)
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.MILLISECOND, 999)
        }.timeInMillis
}
