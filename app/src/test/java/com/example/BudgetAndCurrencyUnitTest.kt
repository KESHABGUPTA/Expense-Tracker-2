package com.example

import com.example.data.firebase.CategoryDoc
import com.example.data.firebase.ExpenseDoc
import com.example.data.firebase.ExpenseWithCategory
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMode
import com.example.data.model.UserPreferences
import com.example.domain.AnalyticsEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BudgetAndCurrencyUnitTest {

    private val rentCategory = CategoryDoc(
        id = "cat_rent",
        name = "Rent / Hostel",
        iconKey = "home",
        monthlyBudgetCap = 6000.0
    )

    private val foodCategory = CategoryDoc(
        id = "cat_food",
        name = "Food / Canteen",
        iconKey = "food",
        monthlyBudgetCap = 4500.0
    )

    private val categories = listOf(rentCategory, foodCategory)

    private fun millisFor(year: Int, monthZeroBased: Int, day: Int, hour: Int = 12): Long =
        Calendar.getInstance().apply {
            set(year, monthZeroBased, day, hour, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun expense(
        id: String,
        amount: Double,
        category: CategoryDoc,
        timestampMillis: Long,
        recurring: Boolean = false
    ): ExpenseWithCategory = ExpenseWithCategory(
        expense = ExpenseDoc(
            id = id,
            amount = amount,
            currencyCode = CurrencyOption.INR.code,
            categoryId = category.id,
            timestampMillis = timestampMillis,
            paymentMode = PaymentMode.UPI.label,
            title = if (recurring) "Fixed ${category.name}" else "Daily ${category.name}",
            recurring = recurring
        ),
        category = category
    )

    @Test
    fun currencyFormatter_usesIndianNumberingAndLocksToInr() {
        assertEquals(CurrencyOption.INR, CurrencyOption.fromCode("USD"))
        assertEquals(CurrencyOption.INR, CurrencyOption.fromCode("EUR"))
        assertEquals(CurrencyOption.INR, CurrencyOption.fromCode("INR"))

        assertEquals("₹0", CurrencyFormatter.format(0.0))
        assertEquals("₹450", CurrencyFormatter.format(450.0))
        assertEquals("₹1,500", CurrencyFormatter.format(1500.0))
        assertEquals("₹15,000", CurrencyFormatter.format(15000.0))
        assertEquals("₹1,20,000", CurrencyFormatter.format(120000.0))
        assertEquals("₹12,34,567.50", CurrencyFormatter.format(1234567.5))
        assertEquals("-₹2,500", CurrencyFormatter.format(-2500.0))
        assertEquals("+₹500", CurrencyFormatter.format(500.0, showSign = true))

        assertEquals("₹15k", CurrencyFormatter.formatCompact(15000.0))
        assertEquals("₹1.2L", CurrencyFormatter.formatCompact(120000.0))
        assertEquals("₹1.25Cr", CurrencyFormatter.formatCompact(12500000.0))
    }

    @Test
    fun analyticsEngine_excludesRecurringFromDailyRecommendedAndAverage_butKeepsInTotalAndBreakdown() {
        // April 2026 has 30 days. Day 10 => 21 days remaining inclusive (10..30).
        val now = millisFor(2026, Calendar.APRIL, 10)
        val prefs = UserPreferences(monthlyBudgetLimit = 15000.0)

        val expenses = listOf(
            expense("e1", 6000.0, rentCategory, millisFor(2026, Calendar.APRIL, 1), recurring = true),
            expense("e2", 3000.0, foodCategory, millisFor(2026, Calendar.APRIL, 2), recurring = true),
            expense("e3", 1200.0, foodCategory, millisFor(2026, Calendar.APRIL, 8), recurring = false)
        )

        val snapshot = AnalyticsEngine.compute(expenses, emptyList(), categories, prefs, nowMillis = now)

        assertEquals(10200.0, snapshot.totalSpentMonth, 0.001)
        assertEquals(9000.0, snapshot.recurringMonthlyTotal, 0.001)
        assertEquals(2, snapshot.recurringMonthlyCount)
        assertEquals(1200.0, snapshot.variableMonthlySpent, 0.001)
        assertEquals(6000.0, snapshot.variableMonthlyBudget, 0.001)
        assertEquals(4800.0, snapshot.remainingVariableBudget, 0.001)
        assertFalse(snapshot.isVariableBudgetExceeded)
        assertEquals(21, snapshot.daysRemainingInPeriod)
        assertEquals(4800.0 / 21.0, snapshot.dailySafeToSpend, 0.001)
        assertEquals(120.0, snapshot.dailyAverageSpend, 0.001)

        // Category breakdown still includes both fixed and variable spend with recurring flag
        val rentBreakdown = snapshot.categoryBreakdown.first { it.category.id == rentCategory.id }
        val foodBreakdown = snapshot.categoryBreakdown.first { it.category.id == foodCategory.id }
        assertEquals(6000.0, rentBreakdown.spent, 0.001)
        assertTrue(rentBreakdown.hasRecurring)
        assertEquals(4200.0, foodBreakdown.spent, 0.001)
        assertEquals(3000.0, foodBreakdown.recurringSpent, 0.001)
        assertTrue(foodBreakdown.hasRecurring)
    }

    @Test
    fun analyticsEngine_clampsDailyRecommendedToZero_whenVariableBudgetExceeded() {
        val now = millisFor(2026, Calendar.APRIL, 15)
        val prefs = UserPreferences(monthlyBudgetLimit = 15000.0)

        val expenses = listOf(
            expense("e1", 10000.0, rentCategory, millisFor(2026, Calendar.APRIL, 1), recurring = true),
            expense("e2", 6200.0, foodCategory, millisFor(2026, Calendar.APRIL, 10), recurring = false)
        )

        val snapshot = AnalyticsEngine.compute(expenses, emptyList(), categories, prefs, nowMillis = now)

        assertEquals(5000.0, snapshot.variableMonthlyBudget, 0.001)
        assertEquals(-1200.0, snapshot.remainingVariableBudget, 0.001)
        assertTrue(snapshot.isVariableBudgetExceeded)
        assertEquals(0.0, snapshot.dailySafeToSpend, 0.001)
        assertNotNull(snapshot.burnRate)
        assertTrue(snapshot.burnRate!!.isOverPace)
    }

    @Test
    fun analyticsEngine_handlesRecurringExceedingTotalMonthlyBudget() {
        val now = millisFor(2026, Calendar.APRIL, 5)
        val prefs = UserPreferences(monthlyBudgetLimit = 10000.0)

        val expenses = listOf(
            expense("e1", 11000.0, rentCategory, millisFor(2026, Calendar.APRIL, 1), recurring = true)
        )

        val snapshot = AnalyticsEngine.compute(expenses, emptyList(), categories, prefs, nowMillis = now)

        assertEquals(-1000.0, snapshot.variableMonthlyBudget, 0.001)
        assertEquals(-1000.0, snapshot.remainingVariableBudget, 0.001)
        assertTrue(snapshot.isVariableBudgetExceeded)
        assertEquals(0.0, snapshot.dailySafeToSpend, 0.001)
        assertEquals(0.0, snapshot.dailyAverageSpend, 0.001)
        assertNotNull(snapshot.burnRate)
        assertTrue(snapshot.burnRate!!.isOverPace)
        assertTrue(snapshot.burnRate!!.headline.contains("Fixed bills", ignoreCase = true))
    }

    @Test
    fun analyticsEngine_handlesLastDayOfMonthWithoutDivideByZero() {
        // April 30 is the final day of April (30 days) => daysRemainingInPeriod == 1
        val now = millisFor(2026, Calendar.APRIL, 30)
        val prefs = UserPreferences(monthlyBudgetLimit = 15000.0)

        val expenses = listOf(
            expense("e1", 7000.0, rentCategory, millisFor(2026, Calendar.APRIL, 1), recurring = true),
            expense("e2", 6500.0, foodCategory, millisFor(2026, Calendar.APRIL, 20), recurring = false)
        )

        val snapshot = AnalyticsEngine.compute(expenses, emptyList(), categories, prefs, nowMillis = now)

        assertEquals(1, snapshot.daysRemainingInPeriod)
        assertEquals(1500.0, snapshot.remainingVariableBudget, 0.001)
        assertEquals(1500.0, snapshot.dailySafeToSpend, 0.001)
    }

    @Test
    fun analyticsEngine_onlyRecurringLogged_keepsDailyAverageAtZero() {
        val now = millisFor(2026, Calendar.APRIL, 10)
        val prefs = UserPreferences(monthlyBudgetLimit = 15000.0)

        val expenses = listOf(
            expense("e1", 6000.0, rentCategory, millisFor(2026, Calendar.APRIL, 1), recurring = true)
        )

        val snapshot = AnalyticsEngine.compute(expenses, emptyList(), categories, prefs, nowMillis = now)

        assertEquals(6000.0, snapshot.totalSpentMonth, 0.001)
        assertEquals(0.0, snapshot.variableMonthlySpent, 0.001)
        assertEquals(0.0, snapshot.dailyAverageSpend, 0.001)
        assertEquals(9000.0 / 21.0, snapshot.dailySafeToSpend, 0.001)
        assertEquals(1, snapshot.categoryBreakdown.size)
        assertTrue(snapshot.categoryBreakdown.first().hasRecurring)
    }
}
