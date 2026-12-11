package com.example.data.autodetect

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import com.example.data.model.PaymentMode
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thread-safe app-private store for pending auto-detected UPI & Bank transaction alerts.
 * Keeps alerts persisted across process restarts until the student confirms or dismisses them.
 */
object DetectedAlertStore {

    private const val PREFS_NAME = "campus_ledger_detected_alerts"
    private const val KEY_ALERTS_JSON = "pending_alerts_json"
    private const val KEY_AUTO_DETECT_ENABLED = "auto_detect_enabled"
    private const val MAX_STORED_ALERTS = 25

    private val lock = Any()
    private var initialized = false

    private val _pendingAlerts = MutableStateFlow<List<PendingTransactionAlert>>(emptyList())
    val pendingAlerts: StateFlow<List<PendingTransactionAlert>> = _pendingAlerts.asStateFlow()

    private val _autoDetectEnabled = MutableStateFlow(true)
    val autoDetectEnabled: StateFlow<Boolean> = _autoDetectEnabled.asStateFlow()

    fun ensureLoaded(context: Context) {
        synchronized(lock) {
            if (initialized) return
            val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            _autoDetectEnabled.value = prefs.getBoolean(KEY_AUTO_DETECT_ENABLED, true)
            _pendingAlerts.value = deserializeAlerts(prefs.getString(KEY_ALERTS_JSON, null))
            initialized = true
        }
    }

    fun setAutoDetectEnabled(context: Context, enabled: Boolean) {
        synchronized(lock) {
            ensureLoaded(context)
            _autoDetectEnabled.value = enabled
            context.applicationContext
                .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_AUTO_DETECT_ENABLED, enabled)
                .apply()
        }
    }

    fun addAlert(context: Context, alert: PendingTransactionAlert): Boolean {
        synchronized(lock) {
            ensureLoaded(context)
            if (_pendingAlerts.value.any { it.dedupKey == alert.dedupKey }) {
                return false
            }
            val updated = (listOf(alert) + _pendingAlerts.value).take(MAX_STORED_ALERTS)
            _pendingAlerts.value = updated
            persistLocked(context, updated)
            return true
        }
    }

    fun updateAlertCategory(context: Context, alertId: String, newCategoryId: String) {
        synchronized(lock) {
            ensureLoaded(context)
            val updated = _pendingAlerts.value.map {
                if (it.id == alertId) it.copy(suggestedCategoryId = newCategoryId) else it
            }
            _pendingAlerts.value = updated
            persistLocked(context, updated)
        }
    }

    fun removeAlert(context: Context, alertId: String) {
        synchronized(lock) {
            ensureLoaded(context)
            val updated = _pendingAlerts.value.filterNot { it.id == alertId }
            _pendingAlerts.value = updated
            persistLocked(context, updated)
        }
    }

    fun clearAll(context: Context) {
        synchronized(lock) {
            ensureLoaded(context)
            _pendingAlerts.value = emptyList()
            persistLocked(context, emptyList())
        }
    }

    fun isNotificationAccessEnabled(context: Context): Boolean {
        val enabledListeners = Settings.Secure.getString(
            context.contentResolver,
            "enabled_notification_listeners"
        ) ?: return false
        val expectedComponent = ComponentName(
            context,
            TransactionNotificationListenerService::class.java
        ).flattenToString()
        return enabledListeners.split(":").any {
            it.equals(expectedComponent, ignoreCase = true) ||
                it.contains(context.packageName, ignoreCase = true)
        }
    }

    private fun persistLocked(context: Context, alerts: List<PendingTransactionAlert>) {
        val array = JSONArray()
        alerts.forEach { alert ->
            val obj = JSONObject().apply {
                put("id", alert.id)
                put("dedupKey", alert.dedupKey)
                put("source", alert.source.label)
                put("amount", alert.amount)
                put("currencyCode", alert.currencyCode)
                put("merchant", alert.merchant)
                put("paymentMode", alert.paymentMode.label)
                put("suggestedCategoryId", alert.suggestedCategoryId)
                put("rawSnippet", alert.rawSnippet)
                put("detectedAtMillis", alert.detectedAtMillis)
            }
            array.put(obj)
        }
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ALERTS_JSON, array.toString())
            .apply()
    }

    private fun deserializeAlerts(raw: String?): List<PendingTransactionAlert> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    add(
                        PendingTransactionAlert(
                            id = obj.getString("id"),
                            dedupKey = obj.getString("dedupKey"),
                            source = AlertSource.fromLabel(obj.getString("source")),
                            amount = obj.getDouble("amount"),
                            currencyCode = obj.getString("currencyCode"),
                            merchant = obj.getString("merchant"),
                            paymentMode = PaymentMode.fromLabel(obj.getString("paymentMode")),
                            suggestedCategoryId = obj.getString("suggestedCategoryId"),
                            rawSnippet = obj.optString("rawSnippet", ""),
                            detectedAtMillis = obj.getLong("detectedAtMillis")
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
