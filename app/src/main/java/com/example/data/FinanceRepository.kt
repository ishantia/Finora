package com.example.data

import android.content.Context
import com.example.R
import com.example.model.AccountType
import com.example.model.CategoryBudget
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : FinanceDataSource {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("کاربر باید ابتدا با حساب گوگل وارد شود.")
        }
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("حساب کاربری تغییر کرده است.")
        }
        return uid
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)
    private fun accountsCollection(uid: String) = userDoc(uid).collection("accounts")
    private fun transactionsCollection(uid: String) = userDoc(uid).collection("transactions")
    private fun budgetsCollection(uid: String) = userDoc(uid).collection("budgets")

    override fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    override fun observeAccounts(userId: String): Flow<List<FinanceAccount>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/accounts"
        emitAll(
            accountsCollection(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FinanceAccount::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeTransactions(userId: String): Flow<List<FinanceTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            transactionsCollection(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(FinanceTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedWith(
                            compareByDescending<FinanceTransaction> { it.dateEpochMillis }
                                .thenByDescending { it.createdAt?.seconds ?: 0L }
                        )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override fun observeBudgets(userId: String): Flow<List<CategoryBudget>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/budgets"
        emitAll(
            budgetsCollection(uid).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CategoryBudget::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    override suspend fun ensureInitialUserSetup(
        userId: String,
        displayName: String,
        initialCurrency: CurrencyUnit,
        forceUpdateCurrency: Boolean
    ): Result<Unit> {
        var activePath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val profileRef = userDoc(uid)
            activePath = profileRef.path
            val profileSnap = profileRef.get().await()
            if (!profileSnap.exists()) {
                val safeName = displayName.trim().take(100)
                val profilePayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "currency" to initialCurrency.raw,
                    "monthlySavingsGoal" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                profileRef.set(profilePayload).await()
            } else if (forceUpdateCurrency) {
                profileRef.update(
                    mapOf(
                        "currency" to initialCurrency.raw,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            activePath = "users/$uid/accounts"
            val accountsSnap = accountsCollection(uid).get().await()
            if (accountsSnap.isEmpty) {
                val bankRef = accountsCollection(uid).document("acc_bank_main")
                activePath = bankRef.path
                bankRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to "کارت بانکی اصلی",
                        "accountType" to AccountType.BANK.raw,
                        "initialBalance" to 0L,
                        "colorHex" to "#0D5C4D",
                        "iconKey" to "bank",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()

                val cashRef = accountsCollection(uid).document("acc_cash_wallet")
                activePath = cashRef.path
                cashRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to "کیف پول نقدی",
                        "accountType" to AccountType.CASH.raw,
                        "initialBalance" to 0L,
                        "colorHex" to "#C68B2C",
                        "iconKey" to "wallet",
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, activePath)
            Result.failure(e)
        }
    }

    override suspend fun updateUserSettings(
        userId: String,
        displayName: String,
        currency: CurrencyUnit,
        monthlySavingsGoal: Long
    ): Result<Unit> {
        var docPath = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val safeName = displayName.trim().take(100)
            val safeGoal = monthlySavingsGoal.coerceIn(0L, 10_000_000_000_000L)
            val ref = userDoc(uid)
            docPath = ref.path
            val snap = ref.get().await()
            if (snap.exists()) {
                ref.update(
                    mapOf(
                        "displayName" to safeName,
                        "currency" to currency.raw,
                        "monthlySavingsGoal" to safeGoal,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "currency" to currency.raw,
                        "monthlySavingsGoal" to safeGoal,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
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
    ): Result<Unit> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "عنوان تراکنش نمی‌تواند خالی باشد." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ باید بزرگ‌تر از صفر باشد." }
            require(accountId.isNotBlank() && accountId.length <= 128) { "لطفاً یک حساب انتخاب کنید." }
            require(yearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "فرمت ماه نامعتبر است." }
            require(dateEpochMillis > 0L) { "تاریخ تراکنش نامعتبر است." }

            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val docRef = transactionsCollection(uid).document()
            docPath = docRef.path

            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "amount" to amount,
                "type" to type.raw,
                "categoryId" to categoryId.trim().take(40),
                "accountId" to accountId.trim().take(128),
                "yearMonth" to yearMonth,
                "dateEpochMillis" to dateEpochMillis,
                "note" to cleanNote,
                "recurring" to recurring,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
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
    ): Result<Unit> {
        var docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "شناسه تراکنش نامعتبر است." }
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "عنوان تراکنش نمی‌تواند خالی باشد." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ باید بزرگ‌تر از صفر باشد." }
            require(accountId.isNotBlank() && accountId.length <= 128) { "لطفاً یک حساب انتخاب کنید." }
            require(yearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "فرمت ماه نامعتبر است." }
            require(dateEpochMillis > 0L) { "تاریخ تراکنش نامعتبر است." }

            val cleanNote = note?.trim()?.take(300) ?: ""
            val docRef = transactionsCollection(uid).document(transactionId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "title" to cleanTitle,
                    "amount" to amount,
                    "type" to type.raw,
                    "categoryId" to categoryId.trim().take(40),
                    "accountId" to accountId.trim().take(128),
                    "yearMonth" to yearMonth,
                    "dateEpochMillis" to dateEpochMillis,
                    "note" to cleanNote,
                    "recurring" to recurring,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        var docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "شناسه تراکنش نامعتبر است." }
            val docRef = transactionsCollection(uid).document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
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
    ): Result<Unit> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            require(fromAccount.id != toAccount.id) { "حساب مبدا و مقصد نمی‌توانند یکسان باشند." }
            require(amount in 1L..10_000_000_000_000L) { "مبلغ انتقال باید بزرگ‌تر از صفر باشد." }

            val cleanNote = note?.trim()?.take(300)?.takeIf { it.isNotEmpty() }
            val batch = db.batch()
            val outRef = transactionsCollection(uid).document()
            val inRef = transactionsCollection(uid).document()
            docPath = outRef.path

            val outPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to "انتقال به ${toAccount.name}".take(100),
                "amount" to amount,
                "type" to TransactionType.EXPENSE.raw,
                "categoryId" to "other_expense",
                "accountId" to fromAccount.id,
                "yearMonth" to yearMonth,
                "dateEpochMillis" to dateEpochMillis,
                "note" to (cleanNote ?: "انتقال وجه بین حساب‌ها"),
                "recurring" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            val inPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to "انتقال از ${fromAccount.name}".take(100),
                "amount" to amount,
                "type" to TransactionType.INCOME.raw,
                "categoryId" to "other_income",
                "accountId" to toAccount.id,
                "yearMonth" to yearMonth,
                "dateEpochMillis" to dateEpochMillis,
                "note" to (cleanNote ?: "انتقال وجه بین حساب‌ها"),
                "recurring" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            batch.set(outRef, outPayload)
            batch.set(inRef, inPayload)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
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
    ): Result<Unit> {
        var docPath = "users/$userId/accounts"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "نام حساب نمی‌تواند خالی باشد." }
            val safeBalance = initialBalance.coerceIn(-10_000_000_000_000L, 10_000_000_000_000L)
            val safeColor = if (colorHex.length in 7..9) colorHex else "#0D5C4D"
            val iconKey = accountType.raw.lowercase()

            if (accountId.isNullOrBlank()) {
                val docRef = accountsCollection(uid).document()
                docPath = docRef.path
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "name" to cleanName,
                        "accountType" to accountType.raw,
                        "initialBalance" to safeBalance,
                        "colorHex" to safeColor,
                        "iconKey" to iconKey,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = accountsCollection(uid).document(accountId)
                docPath = docRef.path
                docRef.update(
                    mapOf(
                        "name" to cleanName,
                        "accountType" to accountType.raw,
                        "initialBalance" to safeBalance,
                        "colorHex" to safeColor,
                        "iconKey" to iconKey,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (accountId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(userId: String, accountId: String): Result<Unit> {
        var docPath = "users/$userId/accounts/$accountId"
        return try {
            val uid = requireUserId(userId)
            require(accountId.isNotBlank()) { "شناسه حساب نامعتبر است." }
            val docRef = accountsCollection(uid).document(accountId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun upsertBudget(
        userId: String,
        categoryId: String,
        yearMonth: String,
        limitAmount: Long
    ): Result<Unit> {
        val safeCategoryId = categoryId.trim().take(40)
        val docId = "${yearMonth}_${safeCategoryId}"
        var docPath = "users/$userId/budgets/$docId"
        return try {
            val uid = requireUserId(userId)
            require(safeCategoryId.isNotEmpty()) { "دسته‌بندی نامعتبر است." }
            require(yearMonth.matches(Regex("^[0-9]{4}-[0-9]{2}$"))) { "فرمت ماه نامعتبر است." }
            require(limitAmount in 1L..10_000_000_000_000L) { "سقف بودجه باید بزرگ‌تر از صفر باشد." }

            val docRef = budgetsCollection(uid).document(docId)
            docPath = docRef.path
            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "limitAmount" to limitAmount,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                docRef.set(
                    mapOf(
                        "userId" to uid,
                        "categoryId" to safeCategoryId,
                        "yearMonth" to yearMonth,
                        "limitAmount" to limitAmount,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    override suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit> {
        var docPath = "users/$userId/budgets/$budgetId"
        return try {
            val uid = requireUserId(userId)
            require(budgetId.isNotBlank()) { "شناسه بودجه نامعتبر است." }
            val docRef = budgetsCollection(uid).document(budgetId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
