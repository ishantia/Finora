package com.example.util

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity

class BudgetAlertPreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun getWarningThresholdPercent(): Int {
        return prefs.getInt(KEY_THRESHOLD, DEFAULT_THRESHOLD_PERCENT).coerceIn(50, 95)
    }

    fun setWarningThresholdPercent(percent: Int) {
        prefs.edit().putInt(KEY_THRESHOLD, percent.coerceIn(50, 95)).apply()
    }

    companion object {
        const val DEFAULT_THRESHOLD_PERCENT = 80
        private const val PREFS_NAME = "finora_budget_alert_prefs"
        private const val KEY_THRESHOLD = "warning_threshold_percent"
    }
}

object BudgetAlertNotifier {
    private const val CHANNEL_ID = "finora_budget_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "هشدارهای بودجه ماهانه",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان هنگام نزدیک شدن یا عبور از سقف بودجه ماهانه"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun notifyBudgetAlert(context: Context, alert: BudgetAlertItem) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val priority = if (alert.severity == BudgetAlertSeverity.EXCEEDED) {
            NotificationCompat.PRIORITY_HIGH
        } else {
            NotificationCompat.PRIORITY_DEFAULT
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(alert.title)
            .setContentText(alert.message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
            .setPriority(priority)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(alert.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // Gracefully ignore if notification permission was revoked
        }
    }

    fun notifyAutoSmsTransaction(
        context: Context,
        title: String,
        body: String,
        notificationId: Int
    ) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Gracefully ignore if notification permission was revoked
        }
    }
}
