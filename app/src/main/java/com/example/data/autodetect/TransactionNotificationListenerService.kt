package com.example.data.autodetect

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.model.CurrencyFormatter
import com.example.data.model.CurrencyOption

/**
 * Play-policy-compliant NotificationListenerService that listens for real incoming
 * GPay, PhonePe, Paytm, BHIM, and Bank SMS notifications to parse debit alerts
 * without requiring restricted READ_SMS permissions.
 */
class TransactionNotificationListenerService : NotificationListenerService() {

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        if (sbn == null) return
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return
        if (!UpiTransactionParser.isCandidatePackage(pkg)) return

        DetectedAlertStore.ensureLoaded(applicationContext)
        if (!DetectedAlertStore.autoDetectEnabled.value) return

        val extras = sbn.notification?.extras ?: return
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()
        val body = bigText ?: extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (body.isBlank() && title.isBlank()) return

        val parsed = UpiTransactionParser.parseAlert(
            rawText = body,
            title = title,
            packageName = pkg,
            fallbackCurrency = CurrencyOption.INR,
            timestampMillis = sbn.postTime.takeIf { it > 0L } ?: System.currentTimeMillis()
        ) ?: return

        val added = DetectedAlertStore.addAlert(applicationContext, parsed)
        if (added) {
            postConfirmationPromptNotification(parsed)
        }
    }

    private fun postConfirmationPromptNotification(alert: PendingTransactionAlert) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                applicationContext,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        ensureChannel()
        val launchIntent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_OPEN_DETECTED_ALERTS, true)
        }
        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            alert.id.hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val formattedAmount = CurrencyFormatter.format(
            alert.amount,
            CurrencyOption.fromCode(alert.currencyCode)
        )
        val notification = NotificationCompat.Builder(applicationContext, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("${alert.source.label} spend detected: $formattedAmount")
            .setContentText("Tap to confirm and log ${alert.merchant} in CampusLedger")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            NotificationManagerCompat.from(applicationContext).notify(alert.id.hashCode(), notification)
        }
    }

    private fun ensureChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = getSystemService(NotificationManager::class.java) ?: return
            if (nm.getNotificationChannel(CHANNEL_ID) == null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "UPI & Bank Spend Alerts",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "One-tap prompts to confirm auto-detected UPI and bank expenses."
                }
                nm.createNotificationChannel(channel)
            }
        }
    }

    companion object {
        const val CHANNEL_ID = "campus_ledger_upi_alerts"
        const val EXTRA_OPEN_DETECTED_ALERTS = "extra_open_detected_alerts"
    }
}
