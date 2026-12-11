package com.example.data.firebase

import androidx.annotation.Keep
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMode
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserProfileDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val studentName: String = "Student",
    val universityName: String = "My Campus",
    val currencyCode: String = CurrencyOption.INR.code,
    val monthlyBudgetLimit: Double = 15000.0,
    val semesterBudgetLimit: Double = 60000.0,
    val budgetPeriodMode: String = BudgetPeriodMode.MONTHLY.name,
    val semesterMonths: Int = 4,
    val alertAt80Percent: Boolean = true,
    val alertAt100Percent: Boolean = true,
    val themeMode: String = ThemeMode.SYSTEM.name,
    val defaultPaymentMode: String = PaymentMode.UPI.label,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun toUserPreferences(): UserPreferences = UserPreferences(
        studentName = studentName.ifBlank { "Student" },
        universityName = universityName.ifBlank { "My Campus" },
        currency = CurrencyOption.INR,
        monthlyBudgetLimit = monthlyBudgetLimit,
        semesterBudgetLimit = semesterBudgetLimit,
        budgetPeriodMode = BudgetPeriodMode.fromName(budgetPeriodMode),
        semesterMonths = semesterMonths.coerceIn(2, 6),
        alertAt80Percent = alertAt80Percent,
        alertAt100Percent = alertAt100Percent,
        themeMode = ThemeMode.fromName(themeMode),
        defaultPaymentMode = PaymentMode.fromLabel(defaultPaymentMode)
    )
}

@Keep
@IgnoreExtraProperties
data class CategoryDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val iconKey: String = "misc",
    val colorHex: Long = 0xFF475569,
    val monthlyBudgetCap: Double = 0.0,
    val custom: Boolean = false,
    val sortOrder: Int = 0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ExpenseDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val currencyCode: String = CurrencyOption.INR.code,
    val categoryId: String = "cat_misc",
    val timestampMillis: Long = 0L,
    val paymentMode: String = PaymentMode.UPI.label,
    val title: String = "",
    val notes: String = "",
    val tagsCsv: String = "",
    val receiptUri: String? = null,
    val recurring: Boolean = false,
    val split: Boolean = false,
    val splitWith: String = "",
    val splitOwedAmount: Double = 0.0,
    val splitSettled: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedTags(): List<String> = tagsCsv
        .split(",")
        .map { it.trim() }
        .filter { it.isNotBlank() }
        .map { if (it.startsWith("#")) it else "#$it" }
}

@Keep
@IgnoreExtraProperties
data class IncomeDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val amount: Double = 0.0,
    val currencyCode: String = CurrencyOption.INR.code,
    val sourceType: String = "Pocket Money",
    val title: String = "",
    val notes: String = "",
    val timestampMillis: Long = 0L,
    val recurring: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ExpenseWithCategory(
    val expense: ExpenseDoc,
    val category: CategoryDoc
)

@Keep
@IgnoreExtraProperties
data class SavingsGoalDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val iconKey: String = "savings",
    val colorHex: Long = 0xFF0F766E,
    val targetAmount: Double = 0.0,
    val savedAmount: Double = 0.0,
    val currencyCode: String = CurrencyOption.INR.code,
    val targetDateMillis: Long = 0L,
    val notes: String = "",
    val completed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class SavingsGoalMetrics(
    val goal: SavingsGoalDoc,
    val remainingAmount: Double,
    val progressFraction: Float,
    val daysLeft: Int,
    val weeksLeft: Double,
    val weeklyRequired: Double,
    val dailyRequired: Double,
    val overdue: Boolean
)

object SavingsGoalCalculator {
    private const val DAY_MILLIS = 86_400_000.0

    fun evaluate(goal: SavingsGoalDoc, nowMillis: Long = System.currentTimeMillis()): SavingsGoalMetrics {
        val target = goal.targetAmount.coerceAtLeast(0.01)
        val saved = goal.savedAmount.coerceAtLeast(0.0)
        val remaining = (target - saved).coerceAtLeast(0.0)
        val progress = (saved / target).toFloat().coerceIn(0f, 1f)

        val diffMillis = goal.targetDateMillis - nowMillis
        val overdue = remaining > 0.0 && diffMillis <= 0L
        val daysLeft = if (diffMillis <= 0L) 0 else kotlin.math.ceil(diffMillis / DAY_MILLIS).toInt()
        val weeksLeft = if (daysLeft <= 0) 1.0 else kotlin.math.max(1.0, daysLeft / 7.0)
        val weeklyRequired = if (remaining <= 0.0) 0.0 else remaining / weeksLeft
        val dailyRequired = if (remaining <= 0.0) 0.0 else remaining / kotlin.math.max(1, daysLeft)

        return SavingsGoalMetrics(
            goal = goal,
            remainingAmount = remaining,
            progressFraction = progress,
            daysLeft = daysLeft,
            weeksLeft = weeksLeft,
            weeklyRequired = weeklyRequired,
            dailyRequired = dailyRequired,
            overdue = overdue
        )
    }
}
