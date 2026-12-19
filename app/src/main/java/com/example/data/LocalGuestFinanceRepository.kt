package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.entitlement.DeviceIdentity
import com.example.entitlement.EntitlementState
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementStore
import com.example.entitlement.BetaOwnerAccess
import com.example.entitlement.BetaOwnerGrant
import com.example.model.AccountType
import com.example.model.CategoryBudget
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.google.firebase.Timestamp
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
 * Stores all guest financial data on-device in SharedPreferences JSON without touching
 * Firestore or Firebase Anonymous Auth.
 */
class LocalGuestFinanceRepository internal constructor(
    private val prefs: SharedPreferences,
    private val quota: RepositoryQuota?,
    private val commitEditor: (SharedPreferences.Editor) -> Boolean = { it.commit() }
) : FinanceDataSource {
    private constructor(context: Context) : this(
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        BetaOwnerAccess.repositoryQuota(context)
    )

    private val mutex = Mutex()
    private var writeBlocked = false
    private var ledgerReadable = true

    private val _profile = MutableStateFlow(loadProfile())
    private val _accounts = MutableStateFlow(loadAccounts())
    private val _transactions = MutableStateFlow(loadTransactions())
    private val _budgets = MutableStateFlow(loadBudgets())

    private suspend fun writeLocked(block: () -> Result<Unit>): Result<Unit> = mutex.withLock {
        if (writeBlocked) Result.failure(LedgerPersistenceUncertain())
        else if (!ledgerReadable) Result.failure(IllegalStateException("Stored ledger is unreadable"))
        else block()
    }

    /** A failed commit may have changed the preferences cache without a durable write. */
    internal suspend fun readEntitlementForPresentation(store: EntitlementStore): EntitlementRead = mutex.withLock {
        if (writeBlocked || !ledgerReadable) EntitlementRead.Unavailable else store.read()
    }

    /** First-run only. Existing ledger or entitlement history is never replaced. */
    internal suspend fun grantBetaOwnerDuringSetup(
        grant: BetaOwnerGrant, store: EntitlementStore
    ): Result<Boolean> = mutex.withLock {
        runCatching {
            check(BetaOwnerAccess.supported) { "Beta owner access unavailable" }
            if (writeBlocked || !ledgerReadable) throw LedgerPersistenceUncertain()
            when (store.read()) {
                EntitlementRead.Unavailable -> throw EntitlementUnavailable()
                is EntitlementRead.Available -> return@runCatching false
                EntitlementRead.Missing -> Unit
            }
            if (_profile.value != null || _accounts.value.isNotEmpty() || _transactions.value.isNotEmpty()) {
                return@runCatching false
            }
            commitOrThrow(store.prepareWrite(prefs.edit(), EntitlementState(betaOwnerGrant = grant)))
            true
        }
    }

    private fun commitOrThrow(editor: SharedPreferences.Editor) {
        try {
            if (!commitEditor(editor)) throw LedgerPersistenceUncertain()
        } catch (e: Exception) {
            // SharedPreferences may already have changed its process-local cache. No subsequent
            // editor from this repository may commit it before a cold process reload.
            writeBlocked = true
            throw if (e is LedgerPersistenceUncertain) e else LedgerPersistenceUncertain(e)
        }
    }

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = _profile.asStateFlow()
    override fun observeAccounts(userId: String): Flow<List<FinanceAccount>> = _accounts.asStateFlow()
    override fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = _transactions.asStateFlow()
    override fun observeBudgets(userId: String): Flow<List<CategoryBudget>> = _budgets.asStateFlow()

    override suspend fun ensureInitialUserSetup(
        userId: String,
        displayName: String,
        initialCurrency: CurrencyUnit,
        forceUpdateCurrency: Boolean
    ): Result<Unit> =
        writeLocked {
            try {
                val now = Timestamp.now()
                val existingProfile = _profile.value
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
                    persistProfile(created)
                    _profile.value = created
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
                        persistProfile(updated)
                        _profile.value = updated
                    }
                }
                if (_accounts.value.isEmpty()) {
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
                    persistAccounts(starterAccounts)
                    _accounts.value = starterAccounts
                }
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun updateUserSettings(
        userId: String,
        displayName: String,
        currency: CurrencyUnit,
        monthlySavingsGoal: Long
    ): Result<Unit> = writeLocked {
        try {
            val now = Timestamp.now()
            val current = _profile.value
            val updated = UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = displayName.trim().take(100).ifBlank { "کاربر مهمان" },
                currency = currency.raw,
                monthlySavingsGoal = monthlySavingsGoal.coerceIn(0L, 10_000_000_000_000L),
                createdAt = current?.createdAt ?: now,
                updatedAt = now
            )
            persistProfile(updated)
            _profile.value = updated
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
    ): Result<Unit> = addTransactionsAtomically(listOf(LocalTransactionDraft(
        title, amount, type, categoryId, accountId, yearMonth, dateEpochMillis, note, recurring
    )))

    internal suspend fun addTransactionsAtomically(drafts: List<LocalTransactionDraft>): Result<Unit> =
        insertBatch(drafts, chargeable = true)

    /** A committed marker remains authoritative even if the transaction was later deleted. */
    internal suspend fun hasCommittedOperation(id: String): Result<Boolean> = mutex.withLock {
        runCatching {
            if (writeBlocked) throw LedgerPersistenceUncertain()
            check(ledgerReadable) { "Stored ledger is unreadable" }
            require(id.isNotBlank() && id.length <= 256)
            loadOperationMarkers().containsKey(DeviceIdentity.sha256(id))
        }
    }

    /** Reserved for backup restoration. No quota is consumed. */
    internal suspend fun restoreTransactionsAtomically(drafts: List<LocalTransactionDraft>): Result<Unit> =
        insertBatch(drafts, chargeable = false)

    private suspend fun insertBatch(drafts: List<LocalTransactionDraft>, chargeable: Boolean): Result<Unit> = writeLocked {
        try {
            if (drafts.isEmpty()) return@writeLocked Result.success(Unit)
            val markers = if (drafts.any { it.operationId != null }) loadOperationMarkers() else null
            val additions = mutableListOf<FinanceTransaction>()
            for (draft in drafts) {
                val cleanTitle = draft.title.trim().take(100)
                require(cleanTitle.isNotEmpty()) { "عنوان تراکنش نمی‌تواند خالی باشد." }
                require(draft.amount in 1L..10_000_000_000_000L) { "مبلغ باید بزرگ‌تر از صفر باشد." }
                require(draft.accountId.isNotBlank()) { "لطفاً یک حساب انتخاب کنید." }
                val cleanNote = draft.note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
                if (draft.operationId != null) {
                    val payload = JSONObject().apply {
                        put("kind", if (chargeable) "transaction" else "restore")
                        put("title", cleanTitle)
                        put("amount", draft.amount)
                        put("type", draft.type.raw)
                        put("category", draft.categoryId.trim().take(40))
                        put("account", draft.accountId.trim().take(128))
                        put("month", draft.yearMonth)
                        put("date", draft.dateEpochMillis)
                        put("note", cleanNote ?: JSONObject.NULL)
                        put("recurring", draft.recurring)
                    }.toString()
                    if (!claimOperation(checkNotNull(markers), draft.operationId, payload)) continue
                }
                val now = Timestamp.now()
                additions += FinanceTransaction(
                    id = newTransactionId(), userId = GUEST_UID, title = cleanTitle,
                    amount = draft.amount, type = draft.type.raw,
                    categoryId = draft.categoryId.trim().take(40), accountId = draft.accountId.trim().take(128),
                    yearMonth = draft.yearMonth, dateEpochMillis = draft.dateEpochMillis,
                    note = cleanNote, recurring = draft.recurring, createdAt = now, updatedAt = now
                )
            }
            if (additions.isNotEmpty()) {
                val nextQuota = if (chargeable) quota?.propose(additions.size) else null
                commitLedger(sortTransactions(_transactions.value + additions), nextQuota, markers)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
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
    ): Result<Unit> = writeLocked {
        try {
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "عنوان تراکنش نمی‌تواند خالی باشد." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ باید بزرگ‌تر از صفر باشد." }

            val now = Timestamp.now()
            val updated = sortTransactions(
                _transactions.value.map { tx ->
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
            commitLedger(updated)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> =
        writeLocked {
            try {
                val updated = _transactions.value.filterNot { it.id == transactionId }
                commitLedger(updated)
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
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
    ): Result<Unit> = transferWithOperationId(fromAccount, toAccount, amount, yearMonth, dateEpochMillis, note, null)

    internal suspend fun transferWithOperationId(
        fromAccount: FinanceAccount,
        toAccount: FinanceAccount,
        amount: Long,
        yearMonth: String,
        dateEpochMillis: Long,
        note: String?,
        operationId: String?
    ): Result<Unit> = writeLocked {
        try {
            require(fromAccount.id != toAccount.id) { "حساب مبدا و مقصد نمی‌توانند یکسان باشند." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ انتقال باید بزرگ‌تر از صفر باشد." }

            val now = Timestamp.now()
            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() } ?: "انتقال وجه بین حساب‌ها"
            val markers = if (operationId != null) loadOperationMarkers() else null
            if (operationId != null) {
                val payload = JSONObject().apply {
                    put("kind", "transfer")
                    put("from", fromAccount.id)
                    put("to", toAccount.id)
                    put("amount", amount)
                    put("month", yearMonth)
                    put("date", dateEpochMillis)
                    put("note", cleanNote)
                }.toString()
                if (!claimOperation(checkNotNull(markers), operationId, payload)) return@writeLocked Result.success(Unit)
            }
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
            val updated = sortTransactions(_transactions.value + outTx + inTx)
            commitLedger(updated, quota?.propose(1), markers)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun saveAccount(
        userId: String,
        accountId: String?,
        name: String,
        accountType: AccountType,
        initialBalance: Long,
        colorHex: String
    ): Result<Unit> = writeLocked {
        try {
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "نام حساب نمی‌تواند خالی باشد." }
            val safeBalance = initialBalance.coerceIn(-10_000_000_000_000L, 10_000_000_000_000L)
            val safeColor = if (colorHex.length in 7..9) colorHex else "#0D5C4D"
            val now = Timestamp.now()

            val updated = if (accountId.isNullOrBlank()) {
                _accounts.value + FinanceAccount(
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
                _accounts.value.map { acc ->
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
            persistAccounts(updated)
            _accounts.value = updated
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> =
        writeLocked {
            try {
                val updated = _accounts.value.filterNot { it.id == accountId }
                persistAccounts(updated)
                _accounts.value = updated
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    override suspend fun upsertBudget(
        userId: String,
        categoryId: String,
        yearMonth: String,
        limitAmount: Long
    ): Result<Unit> = writeLocked {
        try {
            require(limitAmount in 1L..10_000_000_000_000L) { "سقف بودجه باید بزرگ‌تر از صفر باشد." }
            val safeCat = categoryId.trim().take(40)
            val docId = "${yearMonth}_${safeCat}"
            val now = Timestamp.now()
            val existing = _budgets.value.firstOrNull { it.id == docId }
            val updated = if (existing != null) {
                _budgets.value.map { b ->
                    if (b.id == docId) b.copy(limitAmount = limitAmount, updatedAt = now) else b
                }
            } else {
                _budgets.value + CategoryBudget(
                    id = docId,
                    userId = GUEST_UID,
                    categoryId = safeCat,
                    yearMonth = yearMonth,
                    limitAmount = limitAmount,
                    createdAt = now,
                    updatedAt = now
                )
            }
            persistBudgets(updated)
            _budgets.value = updated
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> =
        writeLocked {
            try {
                val updated = _budgets.value.filterNot { it.id == budgetId }
                persistBudgets(updated)
                _budgets.value = updated
                Result.success(Unit)
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun sortTransactions(list: List<FinanceTransaction>): List<FinanceTransaction> =
        list.sortedWith(
            compareByDescending<FinanceTransaction> { it.dateEpochMillis }
                .thenByDescending { it.createdAt?.seconds ?: 0L }
        )

    private fun loadProfile(): UserProfile? {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return null
        return try {
            val obj = JSONObject(raw)
            UserProfile(
                id = GUEST_UID,
                userId = GUEST_UID,
                displayName = obj.optString("displayName", "کاربر مهمان"),
                currency = obj.optString("currency", CurrencyUnit.TOMAN.raw),
                monthlySavingsGoal = obj.optLong("monthlySavingsGoal", 0L),
                createdAt = Timestamp(obj.optLong("createdAtSec", 0L), 0),
                updatedAt = Timestamp(obj.optLong("updatedAtSec", 0L), 0)
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun persistProfile(profile: UserProfile) {
        val obj = JSONObject().apply {
            put("displayName", profile.displayName)
            put("currency", profile.currency)
            put("monthlySavingsGoal", profile.monthlySavingsGoal)
            put("createdAtSec", profile.createdAt?.seconds ?: 0L)
            put("updatedAtSec", profile.updatedAt?.seconds ?: 0L)
        }
        commitOrThrow(prefs.edit().putString(KEY_PROFILE, obj.toString()))
    }

    private fun loadAccounts(): List<FinanceAccount> {
        val raw = prefs.getString(KEY_ACCOUNTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                FinanceAccount(
                    id = o.optString("id"),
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
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistAccounts(accounts: List<FinanceAccount>) {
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
        commitOrThrow(prefs.edit().putString(KEY_ACCOUNTS, arr.toString()))
    }

    private fun loadTransactions(): List<FinanceTransaction> {
        return try {
            val raw = prefs.getString(KEY_TRANSACTIONS, null) ?: return emptyList()
            val arr = JSONArray(raw)
            sortTransactions(
                (0 until arr.length()).map { idx ->
                    val o = arr.getJSONObject(idx)
                    FinanceTransaction(
                        id = o.optString("id"),
                        userId = GUEST_UID,
                        title = o.optString("title"),
                        amount = o.optLong("amount", 0L),
                        type = o.optString("type", TransactionType.EXPENSE.raw),
                        categoryId = o.optString("categoryId", "other_expense"),
                        accountId = o.optString("accountId"),
                        yearMonth = o.optString("yearMonth"),
                        dateEpochMillis = o.optLong("dateEpochMillis", System.currentTimeMillis()),
                        note = if (o.has("note") && !o.isNull("note")) o.optString("note") else null,
                        recurring = o.optBoolean("recurring", false),
                        createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                        updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0)
                    )
                }
            )
        } catch (_: Exception) {
            // Never replace an unreadable ledger with an empty list on the next write.
            ledgerReadable = false
            emptyList()
        }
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

    /** Called under mutex. All values share one editor and one checked disk commit. */
    private fun commitLedger(
        transactions: List<FinanceTransaction>,
        nextQuota: EntitlementState? = null,
        markers: Map<String, String>? = null
    ) {
        val editor = prefs.edit().putString(KEY_TRANSACTIONS, serializeTransactions(transactions))
        if (nextQuota != null) checkNotNull(quota).prepare(editor, nextQuota)
        if (markers != null) {
            val json = JSONObject()
            markers.forEach { (id, payload) -> json.put(id, payload) }
            editor.putString(KEY_OPERATION_MARKERS, json.toString())
        }
        commitOrThrow(editor)
        _transactions.value = transactions
        if (nextQuota != null) quota?.publish(nextQuota)
    }

    private fun loadOperationMarkers(): MutableMap<String, String> {
        val raw = prefs.getString(KEY_OPERATION_MARKERS, null) ?: return mutableMapOf()
        val json = JSONObject(raw)
        val result = mutableMapOf<String, String>()
        val keys = json.keys()
        val digest = Regex("[0-9a-f]{64}")
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.get(key) as? String ?: error("Invalid operation marker")
            require(digest.matches(key) && digest.matches(value)) { "Invalid operation marker" }
            result[key] = value
        }
        return result
    }

    /** Returns false for an identical committed occurrence. Markers survive ledger deletion. */
    private fun claimOperation(markers: MutableMap<String, String>, id: String, payload: String): Boolean {
        require(id.isNotBlank() && id.length <= 256) { "Invalid operation identifier" }
        val key = DeviceIdentity.sha256(id)
        val fingerprint = DeviceIdentity.sha256(payload)
        val previous = markers[key]
        if (previous != null) {
            if (previous != fingerprint) throw OperationIdConflict()
            return false
        }
        markers[key] = fingerprint
        return true
    }

    private fun newTransactionId(): String = "guest_tx_${UUID.randomUUID().toString().replace("-", "").take(16)}"

    private fun loadBudgets(): List<CategoryBudget> {
        val raw = prefs.getString(KEY_BUDGETS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { idx ->
                val o = arr.getJSONObject(idx)
                CategoryBudget(
                    id = o.optString("id"),
                    userId = GUEST_UID,
                    categoryId = o.optString("categoryId"),
                    yearMonth = o.optString("yearMonth"),
                    limitAmount = o.optLong("limitAmount", 0L),
                    createdAt = Timestamp(o.optLong("createdAtSec", 0L), 0),
                    updatedAt = Timestamp(o.optLong("updatedAtSec", 0L), 0)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun persistBudgets(budgets: List<CategoryBudget>) {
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
        commitOrThrow(prefs.edit().putString(KEY_BUDGETS, arr.toString()))
    }

    companion object {
        const val GUEST_UID = "guest_local"
        private const val PREFS_NAME = "finora_guest_local_store"
        private const val KEY_PROFILE = "guest_profile"
        private const val KEY_ACCOUNTS = "guest_accounts"
        private const val KEY_TRANSACTIONS = "guest_transactions"
        private const val KEY_OPERATION_MARKERS = "finora_ledger_operation_markers_v1"
        private const val KEY_BUDGETS = "guest_budgets"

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
