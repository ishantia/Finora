package com.example.data

import com.example.model.AccountType
import com.example.model.CategoryBudget
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface FinanceDataSource {
    fun observeUserProfile(userId: String): Flow<UserProfile?>
    fun observeAccounts(userId: String): Flow<List<FinanceAccount>>
    fun observeTransactions(userId: String): Flow<List<FinanceTransaction>>
    fun observeBudgets(userId: String): Flow<List<CategoryBudget>>

    suspend fun ensureInitialUserSetup(
        userId: String,
        displayName: String,
        initialCurrency: CurrencyUnit = CurrencyUnit.TOMAN,
        forceUpdateCurrency: Boolean = false
    ): Result<Unit>

    suspend fun updateUserSettings(
        userId: String,
        displayName: String,
        currency: CurrencyUnit,
        monthlySavingsGoal: Long
    ): Result<Unit>

    suspend fun addTransaction(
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
    ): Result<Unit>

    suspend fun updateTransaction(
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
    ): Result<Unit>

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit>

    suspend fun transferBetweenAccounts(
        userId: String,
        fromAccount: FinanceAccount,
        toAccount: FinanceAccount,
        amount: Long,
        yearMonth: String,
        dateEpochMillis: Long,
        note: String?
    ): Result<Unit>

    suspend fun saveAccount(
        userId: String,
        accountId: String?,
        name: String,
        accountType: AccountType,
        initialBalance: Long,
        colorHex: String
    ): Result<Unit>

    suspend fun deleteAccount(userId: String, accountId: String): Result<Unit>

    suspend fun upsertBudget(
        userId: String,
        categoryId: String,
        yearMonth: String,
        limitAmount: Long
    ): Result<Unit>

    suspend fun deleteBudget(userId: String, budgetId: String): Result<Unit>
}
