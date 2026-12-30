package com.example.data

import android.content.Context
import com.example.entitlement.EntitlementRead
import com.example.entitlement.TrialActivationResult
import com.example.model.AccountType
import com.example.model.CategoryBudget
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Local-only persistent implementation of [FinanceDataSource] for Guest Mode.
 *
 * All reads and writes to `finora_guest_local_store` are routed exclusively through
 * [ProtectedStorageCoordinator], enforcing a single checked `Editor.commit()`, precommit guard,
 * fail-closed quarantine, quota enforcement, and operation idempotency.
 */
class LocalGuestFinanceRepository internal constructor(
    private val coordinator: ProtectedStorageCoordinator
) : FinanceDataSource {

    private constructor(context: Context) : this(
        ProtectedStorageCoordinator.getInstance(context.applicationContext)
    )

    private val mutex = Mutex()

    private val initialState = loadInitialSnapshot()
    private val _profile = MutableStateFlow(initialState.profile)
    private val _accounts = MutableStateFlow(initialState.accounts)
    private val _transactions = MutableStateFlow(initialState.transactions)
    private val _budgets = MutableStateFlow(initialState.budgets)

    val isStorageQuarantined: Boolean
        get() = coordinator.isQuarantined

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = _profile.asStateFlow()
    override fun observeAccounts(userId: String): Flow<List<FinanceAccount>> = _accounts.asStateFlow()
    override fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = _transactions.asStateFlow()
    override fun observeBudgets(userId: String): Flow<List<CategoryBudget>> = _budgets.asStateFlow()

    /** Safe entitlement read routed through the storage coordinator (never bypasses quarantine). */
    internal suspend fun readEntitlementForPresentation(): EntitlementRead = mutex.withLock {
        coordinator.readEntitlement()
    }

    /** Explicit foreground trial activation (Phase C only after user consent). */
    internal suspend fun activateTrialExplicitly(): Result<TrialActivationResult> = mutex.withLock {
        runCatchingCancellable { coordinator.activateTrialExplicitly() }
    }

    /** Marks historical restore without trustworthy entitlement continuity (Phase G). */
    internal suspend fun markRestoreContinuityUncertain(): Result<Unit> = mutex.withLock {
        runCatchingCancellable { coordinator.markRestoreContinuityUncertain() }
    }

    /** A committed marker remains authoritative even if the transaction was later deleted. */
    internal suspend fun hasCommittedOperation(operationId: String): Result<Boolean> = mutex.withLock {
        coordinator.hasCommittedOperation(operationId)
    }

    override suspend fun ensureInitialUserSetup(
        userId: String,
        displayName: String,
        initialCurrency: CurrencyUnit,
        forceUpdateCurrency: Boolean
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            var nextProfile: UserProfile? = null
            var nextAccounts: List<FinanceAccount>? = null

            val result = coordinator.mutate(
                changesBuilder = { before ->
                    val changes = mutableMapOf<String, String?>()
                    val now = Timestamp.now()
                    val existingProfile = parseProfile(before[KEY_PROFILE] as? String)
                    if (existingProfile == null) {
                        val created = UserProfile(
                            id = GUEST_UID,
                            userId = GUEST_UID,
                            displayName = displayName.ifBlank { "کاربر فینورا" },
                            currency = initialCurrency.raw,
                            monthlySavingsGoal = 0L,
                            createdAt = now,
                            updatedAt = now
                        )
                        nextProfile = created
                        changes[KEY_PROFILE] = serializeProfile(created)
                    } else {
                        val shouldUpdateName = displayName.isNotBlank() &&
                            displayName != "کاربر مهمان" &&
                            displayName != "کاربر فینورا" &&
                            displayName != "Guest User" &&
                            existingProfile.displayName != displayName
                        val shouldUpdateCurrency = forceUpdateCurrency && existingProfile.currency != initialCurrency.raw
                        if (shouldUpdateName || shouldUpdateCurrency) {
                            val updated = existingProfile.copy(
                                displayName = if (shouldUpdateName) displayName else existingProfile.displayName,
                                currency = if (shouldUpdateCurrency) initialCurrency.raw else existingProfile.currency,
                                updatedAt = now
                            )
                            nextProfile = updated
                            changes[KEY_PROFILE] = serializeProfile(updated)
                        }
                    }

                    val existingAccounts = parseAccounts(before[KEY_ACCOUNTS] as? String)
                    if (existingAccounts.isEmpty()) {
                        val starterAccounts = listOf(
                            FinanceAccount(
                                id = "guest_acc_bank",
                                userId = GUEST_UID,
                                name = "کارت بانکی اصلی",
                                accountType = AccountType.BANK.raw,
                                initialBalance = 0L,
                                colorHex = "#0D5C4D",
                                iconKey = "bank",
                                createdAt = now,
                                updatedAt = now
                            ),
                            FinanceAccount(
                                id = "guest_acc_cash",
                                userId = GUEST_UID,
                                name = "کیف پول نقدی",
                                accountType = AccountType.CASH.raw,
                                initialBalance = 0L,
                                colorHex = "#C68B2C",
                                iconKey = "wallet",
                                createdAt = now,
                                updatedAt = now
                            )
                        )
                        nextAccounts = starterAccounts
                        changes[KEY_ACCOUNTS] = serializeAccounts(starterAccounts)
                    }
                    changes
                },
                chargeCount = 0,
                allowInitFreeIfEligible = true,
                allowEmptyFreshInit = true,
                blockWhenEntitlementUnavailable = { before ->
                    parseAccounts(before[KEY_ACCOUNTS] as? String).isEmpty()
                }
            )

            if (result.status == MutationStatus.COMMITTED) {
                nextProfile?.let { _profile.value = it }
                nextAccounts?.let { _accounts.value = it }
            }
        }
    }

    override suspend fun updateUserSettings(
        userId: String,
        displayName: String,
        currency: CurrencyUnit,
        monthlySavingsGoal: Long
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            var nextProfile: UserProfile? = null
            val result = coordinator.mutate(
                changesBuilder = { before ->
                    val now = Timestamp.now()
                    val current = parseProfile(before[KEY_PROFILE] as? String)
                    val updated = UserProfile(
                        id = GUEST_UID,
                        userId = GUEST_UID,
                        displayName = displayName.trim().take(100).ifBlank { "کاربر مهمان" },
                        currency = currency.raw,
                        monthlySavingsGoal = monthlySavingsGoal.coerceIn(0L, 10_000_000_000_000L),
                        createdAt = current?.createdAt ?: now,
                        updatedAt = now
                    )
                    nextProfile = updated
                    mapOf(KEY_PROFILE to serializeProfile(updated))
                },
                chargeCount = 0
            )
            if (result.status == MutationStatus.COMMITTED) {
                nextProfile?.let { _profile.value = it }
            }
        }
    }

    override suspend fun addTransaction(
        userId: String,
        title: String,
        amount: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        yearMonth: String,
        dateEpochMillis: Long,
        note: String?,
        recurring: Boolean
    ): Result<Unit> = addTransactionsAtomically(
        listOf(
            LocalTransactionDraft(
                title = title,
                amount = amount,
                type = type,
                categoryId = categoryId,
                accountId = accountId,
                yearMonth = yearMonth,
                dateEpochMillis = dateEpochMillis,
                note = note,
                recurring = recurring
            )
        )
    )

    internal suspend fun addTransactionsAtomically(drafts: List<LocalTransactionDraft>): Result<Unit> =
        insertBatch(drafts, chargeable = true)

    /** Reserved for validated historical backup restoration (Phase G). Consumes zero quota. */
    internal suspend fun restoreTransactionsAtomically(drafts: List<LocalTransactionDraft>): Result<Unit> =
        insertBatch(drafts, chargeable = false)

    private suspend fun insertBatch(
        drafts: List<LocalTransactionDraft>,
        chargeable: Boolean
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            if (drafts.isEmpty()) return@runCatchingCancellable

            val prepared = drafts.map { draft ->
                val cleanTitle = draft.title.trim().take(100)
                require(cleanTitle.isNotEmpty()) { "عنوان تراکنش نمی‌تواند خالی باشد." }
                require(draft.amount in 1L..10_000_000_000_000L) { "مبلغ باید بزرگ‌تر از صفر باشد." }
                require(draft.accountId.isNotBlank()) { "لطفاً یک حساب انتخاب کنید." }
                val cleanCategory = draft.categoryId.trim().take(40)
                val cleanAccount = draft.accountId.trim().take(128)
                val cleanNote = draft.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
                draft.copy(
                    title = cleanTitle,
                    categoryId = cleanCategory,
                    accountId = cleanAccount,
                    note = cleanNote
                )
            }

            var nextTransactions: List<FinanceTransaction>? = null
            val hasAnyOpId = prepared.any { it.operationId != null }
            val result = if (hasAnyOpId) {
                require(prepared.all { it.operationId != null }) {
                    "All drafts in an idempotent batch must supply operationId"
                }
                val operations = prepared.map { draft ->
                    OperationRequest(
                        operationId = draft.operationId!!,
                        payload = buildDraftPayload(draft, chargeable)
                    )
                }
                coordinator.mutateWithOperations(
                    operations = operations,
                    changesBuilder = { before, newIndices ->
                        val now = Timestamp.now()
                        val existing = parseTransactions(before[KEY_TRANSACTIONS] as? String)
                        val additions = newIndices.map { idx ->
                            val draft = prepared[idx]
                            FinanceTransaction(
                                id = newTransactionId(),
                                userId = GUEST_UID,
                                title = draft.title,
                                amount = draft.amount,
                                type = draft.type.raw,
                                categoryId = draft.categoryId,
                                accountId = draft.accountId,
                                yearMonth = draft.yearMonth,
                                dateEpochMillis = draft.dateEpochMillis,
                                note = draft.note,
                                recurring = draft.recurring,
                                createdAt = now,
                                updatedAt = now
                            )
                        }
                        val updated = sortTransactions(existing + additions)
                        nextTransactions = updated
                        mapOf(KEY_TRANSACTIONS to serializeTransactions(updated))
                    },
                    chargeable = chargeable,
                    allowInitFreeIfEligible = chargeable,
                    allowEmptyFreshInit = false
                )
            } else {
                coordinator.mutate(
                    changesBuilder = { before ->
                        val now = Timestamp.now()
                        val existing = parseTransactions(before[KEY_TRANSACTIONS] as? String)
                        val additions = prepared.map { draft ->
                            FinanceTransaction(
                                id = newTransactionId(),
                                userId = GUEST_UID,
                                title = draft.title,
                                amount = draft.amount,
                                type = draft.type.raw,
                                categoryId = draft.categoryId,
                                accountId = draft.accountId,
                                yearMonth = draft.yearMonth,
                                dateEpochMillis = draft.dateEpochMillis,
                                note = draft.note,
                                recurring = draft.recurring,
                                createdAt = now,
                                updatedAt = now
                            )
                        }
                        val updated = sortTransactions(existing + additions)
                        nextTransactions = updated
                        mapOf(KEY_TRANSACTIONS to serializeTransactions(updated))
                    },
                    chargeCount = if (chargeable) prepared.size else 0,
                    allowInitFreeIfEligible = chargeable,
                    allowEmptyFreshInit = false
                )
            }

            if (result.status == MutationStatus.COMMITTED) {
                nextTransactions?.let { _transactions.value = it }
            }
        }
    }

    override suspend fun updateTransaction(
        userId: String,
        transactionId: String,
        title: String,
        amount: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        yearMonth: String,
        dateEpochMillis: Long,
        note: String?,
        recurring: Boolean
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "عنوان تراکنش نمی‌تواند خالی باشد." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ باید بزرگ‌تر از صفر باشد." }

            var nextTransactions: List<FinanceTransaction>? = null
            val result = coordinator.mutate(
                changesBuilder = { before ->
                    val now = Timestamp.now()
                    val existing = parseTransactions(before[KEY_TRANSACTIONS] as? String)
                    val updated = sortTransactions(
                        existing.map { tx ->
                            if (tx.id == transactionId) {
                                tx.copy(
                                    title = cleanTitle,
                                    amount = amount,
                                    type = type.raw,
                                    categoryId = categoryId.trim().take(40),
                                    accountId = accountId.trim().take(128),
                                    yearMonth = yearMonth,
                                    dateEpochMillis = dateEpochMillis,
                                    note = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() },
                                    recurring = recurring,
                                    updatedAt = now
                                )
                            } else tx
                        }
                    )
                    nextTransactions = updated
                    mapOf(KEY_TRANSACTIONS to serializeTransactions(updated))
                },
                chargeCount = 0
            )
            if (result.status == MutationStatus.COMMITTED) {
                nextTransactions?.let { _transactions.value = it }
            }
        }
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> =
        mutex.withLock {
            runCatchingCancellable {
                var nextTransactions: List<FinanceTransaction>? = null
                val result = coordinator.mutate(
                    changesBuilder = { before ->
                        val existing = parseTransactions(before[KEY_TRANSACTIONS] as? String)
                        val updated = existing.filterNot { it.id == transactionId }
                        nextTransactions = updated
                        mapOf(KEY_TRANSACTIONS to serializeTransactions(updated))
                    },
                    chargeCount = 0
                )
                if (result.status == MutationStatus.COMMITTED) {
                    nextTransactions?.let { _transactions.value = it }
                }
            }
        }

    override suspend fun transferBetweenAccounts(
        userId: String,
        fromAccount: FinanceAccount,
        toAccount: FinanceAccount,
        amount: Long,
        yearMonth: String,
        dateEpochMillis: Long,
        note: String?
    ): Result<Unit> = transferWithOperationId(
        fromAccount = fromAccount,
        toAccount = toAccount,
        amount = amount,
        yearMonth = yearMonth,
        dateEpochMillis = dateEpochMillis,
        note = note,
        operationId = null
    )

    internal suspend fun transferWithOperationId(
        fromAccount: FinanceAccount,
        toAccount: FinanceAccount,
        amount: Long,
        yearMonth: String,
        dateEpochMillis: Long,
        note: String?,
        operationId: String?
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            require(fromAccount.id != toAccount.id) { "حساب مبدا و مقصد نمی‌توانند یکسان باشند." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ انتقال باید بزرگ‌تر از صفر باشد." }

            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() } ?: "انتقال وجه بین حساب‌ها"
            val opPayload = if (operationId != null) {
                JSONObject().apply {
                    put("kind", "transfer")
                    put("from", fromAccount.id)
                    put("to", toAccount.id)
                    put("amount", amount)
                    put("month", yearMonth)
                    put("date", dateEpochMillis)
                    put("note", cleanNote)
                }.toString()
            } else null

            var nextTransactions: List<FinanceTransaction>? = null
            val result = coordinator.mutate(
                changesBuilder = { before ->
                    val now = Timestamp.now()
                    val existing = parseTransactions(before[KEY_TRANSACTIONS] as? String)
                    val outTx = FinanceTransaction(
                        id = newTransactionId(),
                        userId = GUEST_UID,
                        title = "انتقال به ${toAccount.name}".take(100),
                        amount = amount,
                        type = TransactionType.EXPENSE.raw,
                        categoryId = "other_expense",
                        accountId = fromAccount.id,
                        yearMonth = yearMonth,
                        dateEpochMillis = dateEpochMillis,
                        note = cleanNote,
                        recurring = false,
                        createdAt = now,
                        updatedAt = now
                    )
                    val inTx = FinanceTransaction(
                        id = newTransactionId(),
                        userId = GUEST_UID,
                        title = "انتقال از ${fromAccount.name}".take(100),
                        amount = amount,
                        type = TransactionType.INCOME.raw,
                        categoryId = "other_income",
                        accountId = toAccount.id,
                        yearMonth = yearMonth,
                        dateEpochMillis = dateEpochMillis,
                        note = cleanNote,
                        recurring = false,
                        createdAt = now,
                        updatedAt = now
                    )
                    val updated = sortTransactions(existing + outTx + inTx)
                    nextTransactions = updated
                    mapOf(KEY_TRANSACTIONS to serializeTransactions(updated))
                },
                chargeCount = 1, // A transfer always consumes exactly one logical credit.
                operationId = operationId,
                operationPayload = opPayload,
                allowInitFreeIfEligible = true,
                allowEmptyFreshInit = false
            )

            if (result.status == MutationStatus.COMMITTED) {
                nextTransactions?.let { _transactions.value = it }
            }
        }
    }

    override suspend fun saveAccount(
        userId: String,
        accountId: String?,
        name: String,
        accountType: AccountType,
        initialBalance: Long,
        colorHex: String
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "نام حساب نمی‌تواند خالی باشد." }
            val safeBalance = initialBalance.coerceIn(-10_000_000_000_000L, 10_000_000_000_000L)
            val safeColor = if (colorHex.length in 7..9) colorHex else "#0D5C4D"

            var nextAccounts: List<FinanceAccount>? = null
            val result = coordinator.mutate(
                changesBuilder = { before ->
                    val now = Timestamp.now()
                    val existing = parseAccounts(before[KEY_ACCOUNTS] as? String)
                    val updated = if (accountId.isNullOrBlank()) {
                        existing + FinanceAccount(
                            id = "guest_acc_${UUID.randomUUID().toString().replace("-", "").take(14)}",
                            userId = GUEST_UID,
                            name = cleanName,
                            accountType = accountType.raw,
                            initialBalance = safeBalance,
                            colorHex = safeColor,
                            iconKey = accountType.raw.lowercase(),
                            createdAt = now,
                            updatedAt = now
                        )
                    } else {
                        existing.map { acc ->
                            if (acc.id == accountId) {
                                acc.copy(
                                    name = cleanName,
                                    accountType = accountType.raw,
                                    initialBalance = safeBalance,
                                    colorHex = safeColor,
                                    iconKey = accountType.raw.lowercase(),
                                    updatedAt = now
                                )
                            } else acc
                        }
                    }
                    nextAccounts = updated
                    mapOf(KEY_ACCOUNTS to serializeAccounts(updated))
                },
                chargeCount = 0,
                allowInitFreeIfEligible = true,
                allowEmptyFreshInit = false,
                blockWhenEntitlementUnavailable = { before ->
                    accountId.isNullOrBlank() ||
                        parseAccounts(before[KEY_ACCOUNTS] as? String).none { it.id == accountId }
                }
            )
            if (result.status == MutationStatus.COMMITTED) {
                nextAccounts?.let { _accounts.value = it }
            }
        }
    }

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> =
        mutex.withLock {
            runCatchingCancellable {
                var nextAccounts: List<FinanceAccount>? = null
                val result = coordinator.mutate(
                    changesBuilder = { before ->
                        val existing = parseAccounts(before[KEY_ACCOUNTS] as? String)
                        val updated = existing.filterNot { it.id == accountId }
                        nextAccounts = updated
                        mapOf(KEY_ACCOUNTS to serializeAccounts(updated))
                    },
                    chargeCount = 0
                )
                if (result.status == MutationStatus.COMMITTED) {
                    nextAccounts?.let { _accounts.value = it }
                }
            }
        }

    override suspend fun upsertBudget(
        userId: String,
        categoryId: String,
        yearMonth: String,
        limitAmount: Long
    ): Result<Unit> = mutex.withLock {
        runCatchingCancellable {
            require(limitAmount in 1L..10_000_000_000_000L) { "سقف بودجه باید بزرگ‌تر از صفر باشد." }
            val safeCat = categoryId.trim().take(40)
            val docId = "${yearMonth}_${safeCat}"

            var nextBudgets: List<CategoryBudget>? = null
            val result = coordinator.mutate(
                changesBuilder = { before ->
                    val now = Timestamp.now()
                    val existingList = parseBudgets(before[KEY_BUDGETS] as? String)
                    val existing = existingList.firstOrNull { it.id == docId }
                    val updated = if (existing != null) {
                        existingList.map { b ->
                            if (b.id == docId) b.copy(limitAmount = limitAmount, updatedAt = now) else b
                        }
                    } else {
                        existingList + CategoryBudget(
                            id = docId,
                            userId = GUEST_UID,
                            categoryId = safeCat,
                            yearMonth = yearMonth,
                            limitAmount = limitAmount,
                            createdAt = now,
                            updatedAt = now
                        )
                    }
                    nextBudgets = updated
                    mapOf(KEY_BUDGETS to serializeBudgets(updated))
                },
                chargeCount = 0,
                allowInitFreeIfEligible = true,
                allowEmptyFreshInit = false,
                blockWhenEntitlementUnavailable = { before ->
                    parseBudgets(before[KEY_BUDGETS] as? String).none { it.id == docId }
                }
            )
            if (result.status == MutationStatus.COMMITTED) {
                nextBudgets?.let { _budgets.value = it }
            }
        }
    }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> =
        mutex.withLock {
            runCatchingCancellable {
                var nextBudgets: List<CategoryBudget>? = null
                val result = coordinator.mutate(
                    changesBuilder = { before ->
                        val existing = parseBudgets(before[KEY_BUDGETS] as? String)
                        val updated = existing.filterNot { it.id == budgetId }
                        nextBudgets = updated
                        mapOf(KEY_BUDGETS to serializeBudgets(updated))
                    },
                    chargeCount = 0
                )
                if (result.status == MutationStatus.COMMITTED) {
                    nextBudgets?.let { _budgets.value = it }
                }
            }
        }

    private data class LoadedSnapshot(
        val profile: UserProfile?,
        val accounts: List<FinanceAccount>,
        val transactions: List<FinanceTransaction>,
        val budgets: List<CategoryBudget>
    )

    /**
     * Never crashes app startup when storage is quarantined; exposes empty UI flows while the
     * coordinator blocks every write and preserves the underlying bytes untouched.
     */
    private fun loadInitialSnapshot(): LoadedSnapshot = try {
        val snap = coordinator.snapshot()
        LoadedSnapshot(
            profile = parseProfile(snap[KEY_PROFILE] as? String),
            accounts = parseAccounts(snap[KEY_ACCOUNTS] as? String),
            transactions = parseTransactions(snap[KEY_TRANSACTIONS] as? String),
            budgets = parseBudgets(snap[KEY_BUDGETS] as? String)
        )
    } catch (_: Exception) {
        LoadedSnapshot(null, emptyList(), emptyList(), emptyList())
    }

    private fun buildDraftPayload(draft: LocalTransactionDraft, chargeable: Boolean): String =
        JSONObject().apply {
            put("kind", if (chargeable) "transaction" else "restore")
            put("title", draft.title)
            put("amount", draft.amount)
            put("type", draft.type.raw)
            put("category", draft.categoryId)
            put("account", draft.accountId)
            put("month", draft.yearMonth)
            put("date", draft.dateEpochMillis)
            put("note", draft.note ?: JSONObject.NULL)
            put("recurring", draft.recurring)
        }.toString()

    private fun sortTransactions(list: List<FinanceTransaction>): List<FinanceTransaction> =
        list.sortedWith(
            compareByDescending<FinanceTransaction> { it.dateEpochMillis }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        )

    private fun parseProfile(raw: String?): UserProfile? {
        if (raw == null) return null
        val obj = JSONObject(raw)
        return UserProfile(
            id = GUEST_UID,
            userId = GUEST_UID,
            displayName = obj.optString("displayName", "کاربر مهمان"),
            currency = obj.optString("currency", CurrencyUnit.TOMAN.raw),
            monthlySavingsGoal = obj.optLong("monthlySavingsGoal", 0L),
            createdAt = Timestamp(obj.optLong("createdAtSec", 0L), 0),
            updatedAt = Timestamp(obj.optLong("updatedAtSec", 0L), 0)
        )
    }

    private fun serializeProfile(profile: UserProfile): String = JSONObject().apply {
        put("displayName", profile.displayName)
        put("currency", profile.currency)
        put("monthlySavingsGoal", profile.monthlySavingsGoal)
        put("createdAtSec", profile.createdAt?.seconds ?: 0L)
        put("updatedAtSec", profile.updatedAt?.seconds ?: 0L)
    }.toString()

    private fun parseAccounts(raw: String?): List<FinanceAccount> {
        if (raw == null) return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            FinanceAccount(
                id = o.getString("id"),
                userId = GUEST_UID,
                name = o.optString("name"),
                accountType = o.optString("accountType", AccountType.BANK.raw),
                initialBalance = o.optLong("initialBalance", 0L),
                colorHex = o.optString("colorHex", "#0D5C4D"),
                iconKey = o.optString("iconKey", "bank"),
                createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0)
            )
        }
    }

    private fun serializeAccounts(accounts: List<FinanceAccount>): String {
        val arr = JSONArray()
        accounts.forEach { acc ->
            arr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("accountType", acc.accountType)
                    put("initialBalance", acc.initialBalance)
                    put("colorHex", acc.colorHex)
                    put("iconKey", acc.iconKey)
                    put("createdAtSec", acc.createdAt?.seconds ?: 0L)
                    put("updatedAtSec", acc.updatedAt?.seconds ?: 0L)
                }
            )
        }
        return arr.toString()
    }

    private fun parseTransactions(raw: String?): List<FinanceTransaction> {
        if (raw == null) return emptyList()
        val arr = JSONArray(raw)
        return sortTransactions(
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                FinanceTransaction(
                    id = o.getString("id"),
                    userId = GUEST_UID,
                    title = o.optString("title"),
                    amount = o.optLong("amount", 0L),
                    type = o.optString("type", TransactionType.EXPENSE.raw),
                    categoryId = o.optString("categoryId", "other_expense"),
                    accountId = o.optString("accountId"),
                    yearMonth = o.optString("yearMonth"),
                    dateEpochMillis = o.optLong("dateEpochMillis", 0L),
                    note = if (o.has("note") && !o.isNull("note")) o.optString("note") else null,
                    recurring = o.optBoolean("recurring", false),
                    createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                    updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0)
                )
            }
        )
    }

    private fun serializeTransactions(transactions: List<FinanceTransaction>): String {
        val arr = JSONArray()
        transactions.forEach { tx ->
            arr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("title", tx.title)
                    put("amount", tx.amount)
                    put("type", tx.type)
                    put("categoryId", tx.categoryId)
                    put("accountId", tx.accountId)
                    put("yearMonth", tx.yearMonth)
                    put("dateEpochMillis", tx.dateEpochMillis)
                    if (tx.note != null) put("note", tx.note)
                    put("recurring", tx.recurring)
                    put("createdAtSec", tx.createdAt?.seconds ?: 0L)
                    put("updatedAtSec", tx.updatedAt?.seconds ?: 0L)
                }
            )
        }
        return arr.toString()
    }

    private fun parseBudgets(raw: String?): List<CategoryBudget> {
        if (raw == null) return emptyList()
        val arr = JSONArray(raw)
        return (0 until arr.length()).map { idx ->
            val o = arr.getJSONObject(idx)
            CategoryBudget(
                id = o.getString("id"),
                userId = GUEST_UID,
                categoryId = o.optString("categoryId"),
                yearMonth = o.optString("yearMonth"),
                limitAmount = o.optLong("limitAmount", 0L),
                createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0)
            )
        }
    }

    private fun serializeBudgets(budgets: List<CategoryBudget>): String {
        val arr = JSONArray()
        budgets.forEach { b ->
            arr.put(
                JSONObject().apply {
                    put("id", b.id)
                    put("categoryId", b.categoryId)
                    put("yearMonth", b.yearMonth)
                    put("limitAmount", b.limitAmount)
                    put("createdAtSec", b.createdAt?.seconds ?: 0L)
                    put("updatedAtSec", b.updatedAt?.seconds ?: 0L)
                }
            )
        }
        return arr.toString()
    }

    private fun newTransactionId(): String =
        "guest_tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    /**
     * Preserves structured coroutine cancellation by rethrowing [CancellationException]
     * while wrapping all other failures into [Result.failure].
     */
    private inline fun <T> runCatchingCancellable(block: () -> T): Result<T> = try {
        Result.success(block())
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    companion object {
        const val GUEST_UID = "guest_local"
        internal const val KEY_PROFILE = ProtectedStorageCoordinator.KEY_PROFILE
        internal const val KEY_ACCOUNTS = ProtectedStorageCoordinator.KEY_ACCOUNTS
        internal const val KEY_TRANSACTIONS = ProtectedStorageCoordinator.KEY_TRANSACTIONS
        internal const val KEY_BUDGETS = ProtectedStorageCoordinator.KEY_BUDGETS

        @Volatile
        private var instance: LocalGuestFinanceRepository? = null

        fun getInstance(context: Context): LocalGuestFinanceRepository {
            return instance ?: synchronized(this) {
                instance ?: LocalGuestFinanceRepository(context.applicationContext).also {
                    instance = it
                }
            }
        }
    }
}
