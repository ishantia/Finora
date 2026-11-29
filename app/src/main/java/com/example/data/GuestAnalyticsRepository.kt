package com.example.data

import android.content.Context
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.example.R
import com.example.model.AccountType
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import com.example.util.AppLanguage
import com.example.util.GuestProfile
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.tasks.await

/**
 * Handles write-once analytics submission for Guest registrations into `/guest_analytics/{guestId}`
 * and safe one-time migration of locally entered guest records when a guest upgrades to Google Sign-In.
 */
class GuestAnalyticsRepository(private val context: Context) {

    private val db: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    }

    suspend fun submitGuestAnalytics(
        profile: GuestProfile,
        language: AppLanguage,
        currency: CurrencyUnit
    ): Result<Unit> {
        val safeGuestId = profile.guestId
            .replace(Regex("[^a-zA-Z0-9_\\-]"), "")
            .take(128)
            .ifBlank { "guest_${System.currentTimeMillis()}" }
        val path = "guest_analytics/$safeGuestId"
        return try {
            val safeName = profile.fullName.trim().take(100).ifBlank { "Guest" }
            val safePhone = normalizePhoneDigits(profile.phoneNumber).take(25)
            require(safePhone.length >= 6) { "شماره موبایل معتبر نیست." }

            val deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}"
                .trim()
                .take(80)
                .ifBlank { "Android" }
            val appVersion = BuildConfig.VERSION_NAME.take(30).ifBlank { "1.0.0" }

            val payload = mutableMapOf<String, Any>(
                "guestId" to safeGuestId,
                "fullName" to safeName,
                "phoneNumber" to safePhone,
                "language" to language.code,
                "currency" to currency.raw,
                "appVersion" to appVersion,
                "deviceModel" to deviceModel,
                "createdAt" to FieldValue.serverTimestamp()
            )
            profile.city.trim().take(60).takeIf { it.isNotEmpty() }?.let {
                payload["city"] = it
            }
            profile.financialGoal.trim().take(80).takeIf { it.isNotEmpty() }?.let {
                payload["financialGoal"] = it
            }

            db.collection("guest_analytics")
                .document(safeGuestId)
                .set(payload)
                .await()

            Result.success(Unit)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Log.w(TAG, "Guest analytics sync deferred (will retry when online): ${e.message}")
            Result.failure(e)
        }
    }

    /**
     * When a guest upgrades to Google Sign-In, preserves any local transactions, budgets,
     * and custom accounts into the user's cloud Firestore account if the cloud account has
     * no transactions yet.
     */
    suspend fun migrateLocalGuestDataIfCloudEmpty(
        googleUid: String,
        googleDisplayName: String,
        preferredCurrency: CurrencyUnit
    ): Result<Boolean> {
        return try {
            val localRepo = LocalGuestFinanceRepository.getInstance(context.applicationContext)
            val localTransactions = localRepo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first()
            val localBudgets = localRepo.observeBudgets(LocalGuestFinanceRepository.GUEST_UID).first()
            val localAccounts = localRepo.observeAccounts(LocalGuestFinanceRepository.GUEST_UID).first()

            if (localTransactions.isEmpty() && localBudgets.isEmpty()) {
                return Result.success(false)
            }

            val cloudRepo = FinanceRepository(db)
            cloudRepo.ensureInitialUserSetup(
                userId = googleUid,
                displayName = googleDisplayName,
                initialCurrency = preferredCurrency,
                forceUpdateCurrency = false
            )

            val existingCloudTransactions = cloudRepo.observeTransactions(googleUid).first()
            if (existingCloudTransactions.isNotEmpty()) {
                // Cloud account already has its own ledger; avoid duplicating records.
                return Result.success(false)
            }

            val cloudAccounts = cloudRepo.observeAccounts(googleUid).first()
            val accountIdMapping = mutableMapOf<String, String>()
            val defaultBankId = cloudAccounts.firstOrNull { it.accountType == AccountType.BANK.raw }?.id
                ?: cloudAccounts.firstOrNull()?.id.orEmpty()
            val defaultCashId = cloudAccounts.firstOrNull { it.accountType == AccountType.CASH.raw }?.id
                ?: defaultBankId

            localAccounts.forEach { localAcc ->
                when (localAcc.id) {
                    "guest_acc_bank" -> {
                        if (defaultBankId.isNotBlank()) {
                            accountIdMapping[localAcc.id] = defaultBankId
                            if (localAcc.initialBalance != 0L) {
                                cloudRepo.saveAccount(
                                    userId = googleUid,
                                    accountId = defaultBankId,
                                    name = localAcc.name,
                                    accountType = localAcc.parsedType(),
                                    initialBalance = localAcc.initialBalance,
                                    colorHex = localAcc.colorHex
                                )
                            }
                        }
                    }
                    "guest_acc_cash" -> {
                        if (defaultCashId.isNotBlank()) {
                            accountIdMapping[localAcc.id] = defaultCashId
                            if (localAcc.initialBalance != 0L) {
                                cloudRepo.saveAccount(
                                    userId = googleUid,
                                    accountId = defaultCashId,
                                    name = localAcc.name,
                                    accountType = localAcc.parsedType(),
                                    initialBalance = localAcc.initialBalance,
                                    colorHex = localAcc.colorHex
                                )
                            }
                        }
                    }
                    else -> {
                        cloudRepo.saveAccount(
                            userId = googleUid,
                            accountId = null,
                            name = localAcc.name,
                            accountType = localAcc.parsedType(),
                            initialBalance = localAcc.initialBalance,
                            colorHex = localAcc.colorHex
                        )
                    }
                }
            }

            val updatedCloudAccounts = cloudRepo.observeAccounts(googleUid).first()
            localAccounts.forEach { localAcc ->
                if (!accountIdMapping.containsKey(localAcc.id)) {
                    val matched = updatedCloudAccounts.firstOrNull { it.name == localAcc.name }
                    accountIdMapping[localAcc.id] = matched?.id ?: defaultBankId
                }
            }

            localTransactions.forEach { tx ->
                val targetAccountId = accountIdMapping[tx.accountId].orEmpty().ifBlank { defaultBankId }
                if (targetAccountId.isNotBlank()) {
                    cloudRepo.addTransaction(
                        userId = googleUid,
                        title = tx.title,
                        amount = tx.amount,
                        type = tx.parsedType(),
                        categoryId = tx.categoryId,
                        accountId = targetAccountId,
                        yearMonth = tx.yearMonth,
                        dateEpochMillis = tx.dateEpochMillis,
                        note = tx.note,
                        recurring = tx.recurring
                    )
                }
            }

            localBudgets.forEach { b ->
                cloudRepo.upsertBudget(
                    userId = googleUid,
                    categoryId = b.categoryId,
                    yearMonth = b.yearMonth,
                    limitAmount = b.limitAmount
                )
            }

            val goalsStore = SavingsGoalsStore(context.applicationContext)
            val guestGoals = goalsStore.loadGoals(LocalGuestFinanceRepository.GUEST_UID)
            if (guestGoals.isNotEmpty() && goalsStore.loadGoals(googleUid).isEmpty()) {
                goalsStore.saveGoals(googleUid, guestGoals)
            }

            Result.success(true)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Guest data migration skipped: ${e.message}")
            Result.failure(e)
        }
    }

    companion object {
        private const val TAG = "GuestAnalyticsRepo"

        fun normalizePhoneDigits(raw: String): String {
            val sb = StringBuilder()
            raw.trim().forEach { ch ->
                when (ch) {
                    in '۰'..'۹' -> sb.append(('0'.code + (ch.code - '۰'.code)).toChar())
                    in '٠'..'٩' -> sb.append(('0'.code + (ch.code - '٠'.code)).toChar())
                    in '0'..'9', '+' -> sb.append(ch)
                }
            }
            return sb.toString()
        }
    }
}
