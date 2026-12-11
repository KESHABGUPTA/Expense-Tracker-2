package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.BudgetPeriodMode
import com.example.data.model.CurrencyOption
import com.example.data.model.PaymentMode
import com.example.data.model.ThemeMode
import com.example.data.model.UserPreferences
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.userPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "campus_ledger_prefs"
)

class UserPreferencesRepository(private val context: Context) {

    private object Keys {
        val STUDENT_NAME = stringPreferencesKey("student_name")
        val UNIVERSITY_NAME = stringPreferencesKey("university_name")
        val CURRENCY_CODE = stringPreferencesKey("currency_code")
        val MONTHLY_BUDGET_LIMIT = doublePreferencesKey("monthly_budget_limit")
        val SEMESTER_BUDGET_LIMIT = doublePreferencesKey("semester_budget_limit")
        val BUDGET_PERIOD_MODE = stringPreferencesKey("budget_period_mode")
        val SEMESTER_MONTHS = intPreferencesKey("semester_months")
        val ALERT_80 = booleanPreferencesKey("alert_80")
        val ALERT_100 = booleanPreferencesKey("alert_100")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_PAYMENT_MODE = stringPreferencesKey("default_payment_mode")
    }

    val preferencesFlow: Flow<UserPreferences> = context.userPreferencesDataStore.data.map { prefs ->
        UserPreferences(
            studentName = prefs[Keys.STUDENT_NAME] ?: "Student",
            universityName = prefs[Keys.UNIVERSITY_NAME] ?: "My Campus",
            currency = CurrencyOption.fromCode(prefs[Keys.CURRENCY_CODE] ?: CurrencyOption.USD.code),
            monthlyBudgetLimit = prefs[Keys.MONTHLY_BUDGET_LIMIT] ?: 600.0,
            semesterBudgetLimit = prefs[Keys.SEMESTER_BUDGET_LIMIT] ?: 2400.0,
            budgetPeriodMode = BudgetPeriodMode.fromName(prefs[Keys.BUDGET_PERIOD_MODE] ?: BudgetPeriodMode.MONTHLY.name),
            semesterMonths = prefs[Keys.SEMESTER_MONTHS] ?: 4,
            alertAt80Percent = prefs[Keys.ALERT_80] ?: true,
            alertAt100Percent = prefs[Keys.ALERT_100] ?: true,
            themeMode = ThemeMode.fromName(prefs[Keys.THEME_MODE] ?: ThemeMode.SYSTEM.name),
            defaultPaymentMode = PaymentMode.fromLabel(prefs[Keys.DEFAULT_PAYMENT_MODE] ?: PaymentMode.UPI.label)
        )
    }

    suspend fun updateProfile(studentName: String, universityName: String) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.STUDENT_NAME] = studentName.trim().ifBlank { "Student" }
            prefs[Keys.UNIVERSITY_NAME] = universityName.trim().ifBlank { "My Campus" }
        }
    }

    suspend fun updateCurrency(currency: CurrencyOption) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.CURRENCY_CODE] = currency.code
        }
    }

    suspend fun updateBudgets(
        monthlyLimit: Double,
        semesterLimit: Double,
        periodMode: BudgetPeriodMode,
        semesterMonths: Int
    ) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.MONTHLY_BUDGET_LIMIT] = monthlyLimit.coerceAtLeast(0.0)
            prefs[Keys.SEMESTER_BUDGET_LIMIT] = semesterLimit.coerceAtLeast(0.0)
            prefs[Keys.BUDGET_PERIOD_MODE] = periodMode.name
            prefs[Keys.SEMESTER_MONTHS] = semesterMonths.coerceIn(2, 6)
        }
    }

    suspend fun updateAlertSettings(alert80: Boolean, alert100: Boolean) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.ALERT_80] = alert80
            prefs[Keys.ALERT_100] = alert100
        }
    }

    suspend fun updateThemeMode(themeMode: ThemeMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = themeMode.name
        }
    }

    suspend fun updateDefaultPaymentMode(paymentMode: PaymentMode) {
        context.userPreferencesDataStore.edit { prefs ->
            prefs[Keys.DEFAULT_PAYMENT_MODE] = paymentMode.label
        }
    }
}
