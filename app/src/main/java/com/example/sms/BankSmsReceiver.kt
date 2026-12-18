package com.example.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import android.util.Log
import com.example.data.LocalGuestFinanceRepository
import com.example.data.LocalTransactionDraft
import com.example.data.TransactionQuotaExceeded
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
import java.security.MessageDigest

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
        val groupedBySender = LinkedHashMap<String, IncomingSms>()
        val pdus = intent.extras?.get("pdus") as? Array<*>
        messages.forEachIndexed { index, sms ->
            val sender = sms.displayOriginatingAddress ?: sms.originatingAddress ?: return@forEachIndexed
            val bodyPart = sms.displayMessageBody ?: sms.messageBody ?: ""
            val group = groupedBySender.getOrPut(sender) { IncomingSms() }
            group.body.append(bodyPart)
            if (sms.timestampMillis > 0) {
                group.timestamp = minOf(group.timestamp ?: sms.timestampMillis, sms.timestampMillis)
            }
            (pdus?.getOrNull(index) as? ByteArray)?.let { group.pduDigest.update(it) }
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

                groupedBySender.forEach { (sender, incoming) ->
                    val fullBody = incoming.body.toString().trim()
                    val parsed = BankSmsParser.parseSms(
                        sender = sender,
                        body = fullBody,
                        rules = rules,
                        appCurrency = profileCurrency
                    ) ?: return@forEach

                    val chosenAccountId = parsed.rule.targetAccountId
                        ?.takeIf { id -> accounts.any { it.id == id } }
                        ?: defaultBankAccountId
                    val notificationId = listOf(
                        BankSmsParser.normalizeSender(sender),
                        parsed.type.raw,
                        parsed.rawAmount.toString(),
                        BankSmsParser.normalizeText(fullBody).hashCode().toString()
                    ).joinToString("_").hashCode()

                    val fingerprint = store.fingerprint(sender, parsed.type, parsed.rawAmount, fullBody)
                    val sourceToken = incoming.timestamp?.let { "timestamp:$it" }
                        ?: "pdu:" + incoming.pduDigest.digest().joinToString("") {
                            (it.toInt() and 0xff).toString(16).padStart(2, '0')
                        }
                    val addResult = BankSmsImportCoordinator.run(
                        store, dataSource, fingerprint, sourceToken, LocalTransactionDraft(
                            title = parsed.title,
                            amount = parsed.finalAmount,
                            type = parsed.type,
                            categoryId = parsed.categoryId,
                            accountId = chosenAccountId,
                            yearMonth = yearMonth,
                            dateEpochMillis = nowMillis,
                            note = parsed.note,
                            recurring = false
                        ), nowMillis
                    )

                    if (addResult.getOrNull() == SmsImportResult.RECORDED) {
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
                    } else if (addResult.exceptionOrNull() is TransactionQuotaExceeded) {
                        BudgetAlertNotifier.notifyAutoSmsTransaction(
                            context = appContext,
                            title = "ثبت پیامک انجام نشد",
                            body = "اعتبار کافی نیست. تراکنش ثبت نشده است.",
                            notificationId = 86001
                        )
                    } else if (addResult.isFailure) {
                        Log.w(TAG, "Bank SMS persistence failed")
                    }
                }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Bank SMS processing failed")
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        private const val TAG = "BankSmsReceiver"
    }

    private class IncomingSms {
        val body = StringBuilder()
        var timestamp: Long? = null
        val pduDigest: MessageDigest = MessageDigest.getInstance("SHA-256")
    }
}
