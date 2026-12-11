package com.example.data.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Celebration
import androidx.compose.material.icons.rounded.Coffee
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsBus
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material.icons.rounded.Flight
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LaptopMac
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Subscriptions
import androidx.compose.ui.graphics.vector.ImageVector
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

enum class PaymentMode(val label: String, val shortLabel: String) {
    UPI("UPI", "UPI"),
    CASH("Cash", "Cash"),
    DEBIT_CARD("Debit Card", "Debit"),
    CREDIT_CARD("Credit Card", "Credit"),
    DIGITAL_WALLET("Digital Wallet", "Wallet");

    companion object {
        fun fromLabel(label: String): PaymentMode =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) || it.name.equals(label, ignoreCase = true) }
                ?: UPI
    }
}

enum class IncomeSourceType(val label: String) {
    POCKET_MONEY("Pocket Money"),
    ALLOWANCE("Allowance"),
    SCHOLARSHIP("Scholarship"),
    PART_TIME("Part-Time Job"),
    FREELANCE("Freelance"),
    STIPEND("Stipend"),
    OTHER("Other");

    companion object {
        fun fromLabel(label: String): IncomeSourceType =
            entries.firstOrNull { it.label.equals(label, ignoreCase = true) || it.name.equals(label, ignoreCase = true) }
                ?: ALLOWANCE
    }
}

enum class CurrencyOption(val code: String, val symbol: String, val displayName: String) {
    INR("INR", "₹", "Indian Rupee (₹)");

    companion object {
        fun fromCode(code: String): CurrencyOption = INR
    }
}

enum class ThemeMode(val label: String) {
    SYSTEM("System"),
    LIGHT("Light"),
    DARK("Dark");

    companion object {
        fun fromName(name: String): ThemeMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: SYSTEM
    }
}

enum class BudgetPeriodMode(val label: String) {
    MONTHLY("Monthly"),
    SEMESTER("Semester");

    companion object {
        fun fromName(name: String): BudgetPeriodMode =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: MONTHLY
    }
}

enum class TrendTimeframe(val label: String) {
    WEEKLY("Weekly"),
    MONTHLY("Monthly"),
    SEMESTER("Semester")
}

enum class DateRangePreset(val label: String) {
    ALL("All Time"),
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    CUSTOM("Custom")
}

data class ExpenseFilterState(
    val searchQuery: String = "",
    val datePreset: DateRangePreset = DateRangePreset.ALL,
    val customStartMillis: Long? = null,
    val customEndMillis: Long? = null,
    val selectedCategoryIds: Set<String> = emptySet(),
    val selectedPaymentModes: Set<PaymentMode> = emptySet(),
    val minAmount: Double? = null,
    val maxAmount: Double? = null,
    val selectedTag: String? = null,
    val onlyRecurring: Boolean = false,
    val onlySplits: Boolean = false
) {
    val activeFilterCount: Int
        get() {
            var count = 0
            if (datePreset != DateRangePreset.ALL) count++
            if (selectedCategoryIds.isNotEmpty()) count++
            if (selectedPaymentModes.isNotEmpty()) count++
            if (minAmount != null || maxAmount != null) count++
            if (!selectedTag.isNullOrBlank()) count++
            if (onlyRecurring) count++
            if (onlySplits) count++
            return count
        }
}

data class UserPreferences(
    val studentName: String = "Student",
    val universityName: String = "My Campus",
    val currency: CurrencyOption = CurrencyOption.INR,
    val monthlyBudgetLimit: Double = 15000.0,
    val semesterBudgetLimit: Double = 60000.0,
    val budgetPeriodMode: BudgetPeriodMode = BudgetPeriodMode.MONTHLY,
    val semesterMonths: Int = 4,
    val alertAt80Percent: Boolean = true,
    val alertAt100Percent: Boolean = true,
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val defaultPaymentMode: PaymentMode = PaymentMode.UPI
)

object CategoryIconCatalog {
    data class IconChoice(val key: String, val label: String, val icon: ImageVector)

    val allChoices: List<IconChoice> = listOf(
        IconChoice("food", "Food", Icons.Rounded.Restaurant),
        IconChoice("home", "Rent", Icons.Rounded.Home),
        IconChoice("transport", "Transit", Icons.Rounded.DirectionsBus),
        IconChoice("books", "Books", Icons.Rounded.AutoStories),
        IconChoice("subscriptions", "Subs", Icons.Rounded.Subscriptions),
        IconChoice("social", "Social", Icons.Rounded.Celebration),
        IconChoice("personal", "Care", Icons.Rounded.Spa),
        IconChoice("misc", "Misc", Icons.Rounded.Category),
        IconChoice("coffee", "Coffee", Icons.Rounded.Coffee),
        IconChoice("fitness", "Gym", Icons.Rounded.FitnessCenter),
        IconChoice("tech", "Tech", Icons.Rounded.LaptopMac),
        IconChoice("shopping", "Shop", Icons.Rounded.ShoppingBag),
        IconChoice("health", "Health", Icons.Rounded.LocalHospital),
        IconChoice("music", "Music", Icons.Rounded.MusicNote),
        IconChoice("travel", "Trip", Icons.Rounded.Flight)
    )

    val colorSwatches: List<Long> = listOf(
        0xFF0F766E, // Emerald Teal
        0xFFEA580C, // Warm Terracotta
        0xFF2563EB, // Cobalt Blue
        0xFF7C3AED, // Academic Violet
        0xFFDB2777, // Berry Rose
        0xFFD97706, // Ochre Amber
        0xFF059669, // Forest Mint
        0xFF475569, // Slate Ink
        0xFFDC2626, // Crimson
        0xFF0891B2  // Cyan
    )

    fun iconForKey(key: String): ImageVector =
        allChoices.firstOrNull { it.key == key }?.icon ?: Icons.Rounded.Category

    fun iconForPaymentMode(mode: PaymentMode): ImageVector = when (mode) {
        PaymentMode.UPI -> Icons.Rounded.QrCode2
        PaymentMode.CASH -> Icons.Rounded.Payments
        PaymentMode.DEBIT_CARD -> Icons.Rounded.CreditCard
        PaymentMode.CREDIT_CARD -> Icons.Rounded.CreditCard
        PaymentMode.DIGITAL_WALLET -> Icons.Rounded.AccountBalanceWallet
    }
}

object CurrencyFormatter {
    const val INR_SYMBOL: String = "₹"
    const val INR_CODE: String = "INR"

    fun format(
        amount: Double,
        currency: CurrencyOption = CurrencyOption.INR,
        showSign: Boolean = false
    ): String {
        val safeAmount = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val totalPaise = (abs(safeAmount) * 100.0).roundToLong()
        val rupees = totalPaise / 100L
        val paise = (totalPaise % 100L).toInt()
        val grouped = groupIndianInteger(rupees)
        val numberPart = if (paise == 0) {
            grouped
        } else {
            String.format(Locale.US, "%s.%02d", grouped, paise)
        }
        val sign = when {
            safeAmount < 0.0 && totalPaise > 0L -> "-"
            showSign && safeAmount > 0.0 && totalPaise > 0L -> "+"
            else -> ""
        }
        return "$sign${currency.symbol}$numberPart"
    }

    fun formatCompact(
        amount: Double,
        currency: CurrencyOption = CurrencyOption.INR
    ): String {
        val safeAmount = if (amount.isNaN() || amount.isInfinite()) 0.0 else amount
        val absVal = abs(safeAmount)
        val sign = if (safeAmount < 0.0 && absVal >= 0.005) "-" else ""
        return when {
            absVal >= 10_000_000.0 -> {
                val cr = absVal / 10_000_000.0
                val formatted = trimTrailingZero(String.format(Locale.US, "%.2f", cr))
                "$sign${currency.symbol}${formatted}Cr"
            }
            absVal >= 100_000.0 -> {
                val lakhs = absVal / 100_000.0
                val formatted = trimTrailingZero(String.format(Locale.US, "%.2f", lakhs))
                "$sign${currency.symbol}${formatted}L"
            }
            absVal >= 10_000.0 -> {
                val k = absVal / 1_000.0
                val formatted = trimTrailingZero(String.format(Locale.US, "%.1f", k))
                "$sign${currency.symbol}${formatted}k"
            }
            else -> format(safeAmount, currency)
        }
    }

    private fun groupIndianInteger(value: Long): String {
        val digits = value.toString()
        if (digits.length <= 3) return digits
        val lastThree = digits.takeLast(3)
        val prefix = digits.dropLast(3)
        val sb = StringBuilder()
        var idx = prefix.length
        while (idx > 0) {
            val start = (idx - 2).coerceAtLeast(0)
            if (sb.isNotEmpty()) sb.insert(0, ',')
            sb.insert(0, prefix.substring(start, idx))
            idx = start
        }
        sb.append(',').append(lastThree)
        return sb.toString()
    }

    private fun trimTrailingZero(num: String): String =
        if (num.contains('.')) num.trimEnd('0').trimEnd('.') else num
}
