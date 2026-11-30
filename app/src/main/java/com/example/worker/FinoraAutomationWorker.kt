package com.example.worker

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.MainActivity
import com.example.R
import com.example.data.DebtsAndInstallmentsStore
import com.example.data.FinanceDataSource
import com.example.data.FinanceRepository
import com.example.data.LocalGuestFinanceRepository
import com.example.data.RecurringSchedulesStore
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import com.example.util.AppPreferences
import com.example.util.BudgetAlertNotifier
import com.example.util.PersianCalendarUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.firstOrNull
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

data class AutomationRunSummary(
    val autoRecordedCount: Int = 0,
    val debtRemindersSent: Int = 0
)

object FinoraAutomationEngine {
    private const val TAG = "FinoraAutomation"
    private const val WORK_NAME = "finora_due_reminders_and_recurring"
    private const val CHANNEL_ID = "finora_reminders"

    fun schedulePeriodicChecks(context: Context) {
        val request = PeriodicWorkRequestBuilder<FinoraAutomationWorker>(12, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context.applicationContext).enqueueUniquePeriodicWork(
            WORK_NAME,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "یادآور اقساط، چک‌ها و تراکنش‌های تکرارشونده",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "اعلان سررسید چک، قسط، بدهی و ثبت خودکار تراکنش‌های تکرارشونده فینورا"
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
            manager?.createNotificationChannel(channel)
        }
    }

    suspend fun runDueChecksForSession(
        context: Context,
        userId: String,
        dataSource: FinanceDataSource,
        currency: CurrencyUnit = AppPreferences(context).load().preferredCurrency
    ): AutomationRunSummary {
        val now = System.currentTimeMillis()
        val todayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(now))
        val recurringStore = RecurringSchedulesStore(context)
        val debtsStore = DebtsAndInstallmentsStore(context)

        var recordedCount = 0
        var remindersSent = 0

        // 1. Process due recurring schedules
        val dueSchedules = recurringStore.findDueSchedules(userId, now)
        if (dueSchedules.isNotEmpty()) {
            val accounts = runCatching { dataSource.observeAccounts(userId).firstOrNull().orEmpty() }
                .getOrElse { emptyList() }
            val fallbackAccountId = accounts.firstOrNull()?.id.orEmpty()

            dueSchedules.forEach { schedule ->
                val targetAccountId = schedule.accountId.takeIf { id ->
                    id.isNotBlank() && accounts.any { it.id == id }
                } ?: fallbackAccountId

                if (schedule.autoRecord && targetAccountId.isNotBlank()) {
                    val result = dataSource.addTransaction(
                        userId = userId,
                        title = schedule.title,
                        amount = schedule.amount,
                        type = schedule.type,
                        categoryId = schedule.categoryId,
                        accountId = targetAccountId,
                        dateEpochMillis = now,
                        yearMonth = PersianCalendarUtils.epochMillisToJalali(now).toYearMonthKey(),
                        note = schedule.note.ifBlank { "ثبت خودکار تراکنش تکرارشونده (${schedule.frequency.labelFa})" },
                        recurring = true
                    )
                    if (result.isSuccess) {
                        recurringStore.markExecutedAndAdvance(userId, schedule.id, now)
                        recordedCount++
                        val amountText = PersianCalendarUtils.formatAmount(schedule.amount, currency.symbolFa)
                        val typeWord = if (schedule.type == TransactionType.INCOME) "درآمد" else "هزینه"
                        postNotification(
                            context = context,
                            notificationId = 86000 + (schedule.id.hashCode() and 0x0FFF),
                            title = "تراکنش تکرارشونده ثبت شد",
                            body = "$typeWord «${schedule.title}» به مبلغ $amountText به‌صورت خودکار ثبت شد."
                        )
                    }
                } else {
                    val amountText = PersianCalendarUtils.formatAmount(schedule.amount, currency.symbolFa)
                    postNotification(
                        context = context,
                        notificationId = 86000 + (schedule.id.hashCode() and 0x0FFF),
                        title = "یادآور سررسید تراکنش تکرارشونده",
                        body = "موعد «${schedule.title}» ($amountText) فرا رسیده است. برای ثبت وارد فینورا شوید."
                    )
                    recurringStore.markExecutedAndAdvance(userId, schedule.id, now)
                    remindersSent++
                }
            }
        }

        // 2. Process due debts / installments / checks reminders
        val dueDebts = debtsStore.findDueForReminder(userId, now, todayKey)
        dueDebts.forEach { rec ->
            val dueDateFa = PersianCalendarUtils.epochMillisToJalali(rec.dueDateEpochMillis).formatFull()
            val amountText = PersianCalendarUtils.formatAmount(rec.suggestedSingleInstallmentAmount, currency.symbolFa)
            val partyPart = if (rec.counterparty.isNotBlank()) " (${rec.counterparty})" else ""
            postNotification(
                context = context,
                notificationId = 87000 + (rec.id.hashCode() and 0x0FFF),
                title = "یادآور ${rec.kind.labelFa}: ${rec.title}",
                body = "سررسید $dueDateFa$partyPart • مبلغ $amountText"
            )
            debtsStore.markReminded(userId, rec.id, todayKey)
            remindersSent++
        }

        return AutomationRunSummary(
            autoRecordedCount = recordedCount,
            debtRemindersSent = remindersSent
        )
    }

    private fun postNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!BudgetAlertNotifier.hasNotificationPermission(context)) return
        ensureChannel(context)
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(notificationId, notification)
        } catch (_: SecurityException) {
            // Permission revoked
        }
    }
}

class FinoraAutomationWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        return try {
            val prefs = AppPreferences(applicationContext)
            val firebaseUser = runCatching { Firebase.auth.currentUser }.getOrNull()
            val (userId, dataSource) = when {
                firebaseUser != null -> {
                    val dbId = applicationContext.getString(R.string.firestore_database_id)
                    firebaseUser.uid to FinanceRepository(FirebaseFirestore.getInstance(dbId))
                }
                prefs.isGuestSessionActive() -> {
                    LocalGuestFinanceRepository.GUEST_UID to LocalGuestFinanceRepository.getInstance(applicationContext)
                }
                else -> return Result.success()
            }
            FinoraAutomationEngine.runDueChecksForSession(
                context = applicationContext,
                userId = userId,
                dataSource = dataSource,
                currency = prefs.load().preferredCurrency
            )
            Result.success()
        } catch (e: Exception) {
            Log.w("FinoraAutomationWorker", "Automation worker failed", e)
            Result.retry()
        }
    }
}
