package com.example.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.R
import com.example.auth.isFirebaseConfigured
import com.example.data.FinanceDataSource
import com.example.data.FinanceRepository
import com.example.data.LocalGuestFinanceRepository
import com.example.model.AccountType
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import com.example.util.AppPreferences
import com.example.util.BudgetAlertNotifier
import com.example.util.PersianCalendarUtils
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Listens for incoming bank SMS messages (when the user explicitly enables automatic bank SMS
 * tracking and grants RECEIVE_SMS), parses them against the user's configured bank sender rules
 * and deposit/withdrawal samples, and automatically records the transaction into the active ledger.
 */
class BankSmsReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val appContext = context.applicationContext
        val store = BankSmsStore(appContext)
        if (!store.isAutoTrackingEnabled()) return

        val rules = store.loadRules().filter { it.enabled }
        if (rules.isEmpty()) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isNullOrEmpty()) return

        // Concatenate multi-part SMS PDUs grouped by originating sender address
        val groupedBySender = LinkedHashMap<String, StringBuilder>()
        messages.forEach { sms ->
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: return@forEach
            val bodyPart = sms.displayMessageBody ?: sms.messageBody ?: ""
            groupedBySender.getOrPut(sender) { StringBuilder() }.append(bodyPart)
        }
        if (groupedBySender.isEmpty()) return

        val pendingResult = goAsync()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
        scope.launch {
            try {
                val appPrefs = AppPreferences(appContext)
                val customization = appPrefs.load()

                val firebaseUser = if (isFirebaseConfigured(appContext)) {
                    runCatching { Firebase.auth.currentUser }.getOrNull()
                } else null

                val targetSession: Pair<String, FinanceDataSource>? = when {
                    firebaseUser != null -> {
                        val dbId = appContext.getString(R.string.firestore_database_id)
                        firebaseUser.uid to FinanceRepository(FirebaseFirestore.getInstance(dbId))
                    }
                    appPrefs.isGuestSessionActive() -> {
                        LocalGuestFinanceRepository.GUEST_UID to LocalGuestFinanceRepository.getInstance(appContext)
                    }
                    else -> null
                }

                if (targetSession == null) return@launch
                val (userId, dataSource) = targetSession

                // Ensure active user's profile and starter accounts exist
                val profileCurrency = runCatching {
                    val raw = dataSource.observeUserProfile(userId).first()?.currency
                    if (raw.isNullOrBlank()) null else CurrencyUnit.fromRaw(raw)
                }.getOrNull() ?: customization.preferredCurrency

                val accounts = runCatching {
                    dataSource.observeAccounts(userId).first()
                }.getOrDefault(emptyList())

                val defaultBankAccountId = accounts.firstOrNull { it.accountType == AccountType.BANK.raw }?.id
                    ?: accounts.firstOrNull()?.id

                if (defaultBankAccountId.isNullOrBlank()) return@launch

                val nowMillis = System.currentTimeMillis()
                val yearMonth = PersianCalendarUtils.epochMillisToJalali(nowMillis).toYearMonthKey()

                groupedBySender.forEach { (sender, bodyBuilder) ->
                    val fullBody = bodyBuilder.toString().trim()
                    val parsed = BankSmsParser.parseSms(
                        sender = sender,
                        body = fullBody,
                        rules = rules,
                        appCurrency = profileCurrency
                    ) ?: return@forEach

                    val fingerprint = "${BankSmsParser.normalizeSender(sender)}_${parsed.type.raw}_${parsed.rawAmount}"
                    if (store.isDuplicateAndRecord(fingerprint, nowMillis)) {
                        Log.d(TAG, "Skipping duplicate bank SMS: $fingerprint")
                        return@forEach
                    }

                    val chosenAccountId = parsed.rule.targetAccountId
                        ?.takeIf { id -> accounts.any { it.id == id } }
                        ?: defaultBankAccountId

                    val addResult = dataSource.addTransaction(
                        userId = userId,
                        title = parsed.title,
                        amount = parsed.finalAmount,
                        type = parsed.type,
                        categoryId = parsed.categoryId,
                        accountId = chosenAccountId,
                        yearMonth = yearMonth,
                        dateEpochMillis = nowMillis,
                        note = parsed.note,
                        recurring = false
                    )

                    if (addResult.isSuccess) {
                        store.incrementAutoImportedCount()
                        val amountText = PersianCalendarUtils.formatAmount(
                            parsed.finalAmount,
                            profileCurrency.symbolFa
                        )
                        val typeLabel = if (parsed.type == TransactionType.INCOME) "درآمد" else "هزینه"
                        BudgetAlertNotifier.notifyAutoSmsTransaction(
                            context = appContext,
                            title = "تراکنش خودکار ثبت شد (${parsed.rule.bankName})",
                            body = "$typeLabel: $amountText",
                            notificationId = fingerprint.hashCode()
                        )
                    } else {
                        Log.w(TAG, "Failed saving auto bank SMS tx: ${addResult.exceptionOrNull()?.message}")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling incoming bank SMS", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BankSmsReceiver"
    }
}
