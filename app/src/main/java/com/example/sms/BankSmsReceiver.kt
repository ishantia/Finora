package com.example.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.data.LocalGuestFinanceRepository
import com.example.model.AccountType
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import com.example.util.AppPreferences
import com.example.util.BudgetAlertNotifier
import com.example.util.PersianCalendarUtils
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

                val userId = LocalGuestFinanceRepository.GUEST_UID
                val dataSource = LocalGuestFinanceRepository.getInstance(appContext)
                dataSource.ensureInitialUserSetup(
                    userId = userId,
                    displayName = appPrefs.getUserDisplayName(),
                    initialCurrency = customization.preferredCurrency
                )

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

                    if (store.isDuplicateAndRecord(
                            sender = sender,
                            type = parsed.type,
                            rawAmount = parsed.rawAmount,
                            messageBody = fullBody,
                            nowMillis = nowMillis
                        )
                    ) {
                        Log.d(TAG, "Skipping duplicate bank SMS from $sender with amount ${parsed.rawAmount}")
                        return@forEach
                    }

                    val chosenAccountId = parsed.rule.targetAccountId
                        ?.takeIf { id -> accounts.any { it.id == id } }
                        ?: defaultBankAccountId
                    val notificationId = listOf(
                        BankSmsParser.normalizeSender(sender),
                        parsed.type.raw,
                        parsed.rawAmount.toString(),
                        BankSmsParser.normalizeText(fullBody).hashCode().toString()
                    ).joinToString("_").hashCode()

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
                            notificationId = notificationId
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
