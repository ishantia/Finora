package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceDataSource
import com.example.model.AccountType
import com.example.model.AccountWithBalance
import com.example.model.BudgetProgressItem
import com.example.model.CategoryBreakdownItem
import com.example.model.CategoryBudget
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.DailySpendPoint
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.MonthlyReportSummary
import com.example.model.MonthlyTrendPoint
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.util.PersianCalendarUtils
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

sealed interface FinanceUiState {
    data object Loading : FinanceUiState
    data class Error(val message: String) : FinanceUiState
    data class Ready(
        val selectedYearMonth: String,
        val userProfile: UserProfile,
        val currency: CurrencyUnit,
        val accountsWithBalance: List<AccountWithBalance>,
        val totalNetBalance: Long,
        val monthTransactions: List<FinanceTransaction>,
        val filteredTransactions: List<FinanceTransaction>,
        val recentTransactions: List<FinanceTransaction>,
        val monthlyReport: MonthlyReportSummary,
        val expenseBreakdown: List<CategoryBreakdownItem>,
        val incomeBreakdown: List<CategoryBreakdownItem>,
        val sixMonthTrends: List<MonthlyTrendPoint>,
        val dailySpendingPoints: List<DailySpendPoint>,
        val budgetProgressList: List<BudgetProgressItem>,
        val totalBudgetLimit: Long,
        val totalBudgetSpent: Long
    ) : FinanceUiState
}

enum class TransactionFilterType { ALL, EXPENSE, INCOME }

data class FilterState(
    val searchQuery: String = "",
    val typeFilter: TransactionFilterType = TransactionFilterType.ALL,
    val categoryIdFilter: String? = null,
    val accountIdFilter: String? = null
)

private data class FirestoreBundle(
    val profile: UserProfile?,
    val accounts: List<FinanceAccount>,
    val transactions: List<FinanceTransaction>,
    val budgets: List<CategoryBudget>
)

class FinanceViewModel(
    private val repository: FinanceDataSource,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _selectedYearMonth = MutableStateFlow(PersianCalendarUtils.currentYearMonthKey())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureInitialUserSetup(currentUserId, userDisplayName)
        }
    }

    private val firestoreBundleFlow = combine(
        repository.observeUserProfile(currentUserId),
        repository.observeAccounts(currentUserId),
        repository.observeTransactions(currentUserId),
        repository.observeBudgets(currentUserId)
    ) { profile, accounts, transactions, budgets ->
        FirestoreBundle(profile, accounts, transactions, budgets)
    }

    val uiState: StateFlow<FinanceUiState> = combine(
        firestoreBundleFlow,
        _selectedYearMonth,
        _filterState
    ) { bundle, yearMonth, filters ->
        buildReadyState(bundle, yearMonth, filters) as FinanceUiState
    }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing finance data", rootError)
            emit(
                FinanceUiState.Error(
                    rootError.localizedMessage ?: "خطا در دریافت اطلاعات از سرور ابری."
                )
            )
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = FinanceUiState.Loading
        )

    private fun buildReadyState(
        bundle: FirestoreBundle,
        yearMonth: String,
        filters: FilterState
    ): FinanceUiState.Ready {
        val profile = bundle.profile ?: UserProfile(
            userId = currentUserId,
            displayName = userDisplayName,
            currency = CurrencyUnit.TOMAN.raw
        )
        val currency = profile.currencyUnit()
        val allTransactions = bundle.transactions
        val monthTransactions = allTransactions.filter { it.yearMonth == yearMonth }

        // Compute per-account balances across all time + month flows
        val accountsWithBalance = bundle.accounts.map { account ->
            val accountAllTx = allTransactions.filter { it.accountId == account.id }
            val allIncome = accountAllTx.filter { it.parsedType() == TransactionType.INCOME }.sumOf { it.amount }
            val allExpense = accountAllTx.filter { it.parsedType() == TransactionType.EXPENSE }.sumOf { it.amount }
            val accMonthTx = monthTransactions.filter { it.accountId == account.id }
            AccountWithBalance(
                account = account,
                currentBalance = account.initialBalance + allIncome - allExpense,
                monthIncome = accMonthTx.filter { it.parsedType() == TransactionType.INCOME }.sumOf { it.amount },
                monthExpense = accMonthTx.filter { it.parsedType() == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }
        val totalNetBalance = accountsWithBalance.sumOf { it.currentBalance }

        // Filtered transactions for Transactions tab
        val query = filters.searchQuery.trim()
        val filteredTransactions = monthTransactions.filter { tx ->
            val matchesType = when (filters.typeFilter) {
                TransactionFilterType.ALL -> true
                TransactionFilterType.EXPENSE -> tx.parsedType() == TransactionType.EXPENSE
                TransactionFilterType.INCOME -> tx.parsedType() == TransactionType.INCOME
            }
            val matchesCategory = filters.categoryIdFilter == null || tx.categoryId == filters.categoryIdFilter
            val matchesAccount = filters.accountIdFilter == null || tx.accountId == filters.accountIdFilter
            val matchesQuery = query.isEmpty() ||
                tx.title.contains(query, ignoreCase = true) ||
                (tx.note?.contains(query, ignoreCase = true) == true) ||
                CategoryCatalog.byId(tx.categoryId).nameFa.contains(query, ignoreCase = true)
            matchesType && matchesCategory && matchesAccount && matchesQuery
        }

        // Breakdowns
        val expenseTx = monthTransactions.filter { it.parsedType() == TransactionType.EXPENSE }
        val incomeTx = monthTransactions.filter { it.parsedType() == TransactionType.INCOME }
        val totalExpense = expenseTx.sumOf { it.amount }
        val totalIncome = incomeTx.sumOf { it.amount }
        val netBalance = totalIncome - totalExpense
        val savingsRate = if (totalIncome > 0L) {
            ((netBalance.toDouble() / totalIncome.toDouble()) * 100.0).roundToInt().coerceIn(-999, 100)
        } else {
            0
        }

        val expenseBreakdown = computeBreakdown(expenseTx, totalExpense)
        val incomeBreakdown = computeBreakdown(incomeTx, totalIncome)

        // Month-over-Month comparison
        val prevYearMonth = PersianCalendarUtils.shiftYearMonth(yearMonth, -1)
        val prevMonthTx = allTransactions.filter { it.yearMonth == prevYearMonth }
        val prevExpense = prevMonthTx.filter { it.parsedType() == TransactionType.EXPENSE }.sumOf { it.amount }
        val prevIncome = prevMonthTx.filter { it.parsedType() == TransactionType.INCOME }.sumOf { it.amount }

        val momExpenseChange = if (prevExpense > 0L) {
            (((totalExpense - prevExpense).toDouble() / prevExpense.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }
        val momIncomeChange = if (prevIncome > 0L) {
            (((totalIncome - prevIncome).toDouble() / prevIncome.toDouble()) * 100.0).roundToInt()
        } else {
            null
        }

        // Daily average spend & daily points
        val ymParts = yearMonth.split("-")
        val jYear = ymParts.getOrNull(0)?.toIntOrNull() ?: PersianCalendarUtils.currentJalaliDate().year
        val jMonth = ymParts.getOrNull(1)?.toIntOrNull() ?: PersianCalendarUtils.currentJalaliDate().month
        val totalDaysInMonth = PersianCalendarUtils.daysInJalaliMonth(jYear, jMonth)
        val today = PersianCalendarUtils.currentJalaliDate()
        val elapsedDays = if (today.year == jYear && today.month == jMonth) {
            today.day.coerceAtLeast(1)
        } else {
            totalDaysInMonth
        }
        val dailyAverageExpense = if (elapsedDays > 0) totalExpense / elapsedDays else 0L

        val dailyExpenseMap = mutableMapOf<Int, Long>()
        val dailyIncomeMap = mutableMapOf<Int, Long>()
        monthTransactions.forEach { tx ->
            val jDate = PersianCalendarUtils.epochMillisToJalali(tx.dateEpochMillis)
            if (tx.parsedType() == TransactionType.EXPENSE) {
                dailyExpenseMap[jDate.day] = (dailyExpenseMap[jDate.day] ?: 0L) + tx.amount
            } else {
                dailyIncomeMap[jDate.day] = (dailyIncomeMap[jDate.day] ?: 0L) + tx.amount
            }
        }
        val dailySpendingPoints = (1..totalDaysInMonth).map { day ->
            DailySpendPoint(
                day = day,
                expense = dailyExpenseMap[day] ?: 0L,
                income = dailyIncomeMap[day] ?: 0L
            )
        }

        // 6-Month trends
        val lastSixKeys = PersianCalendarUtils.lastNMonths(yearMonth, 6)
        val sixMonthTrends = lastSixKeys.map { ymKey ->
            val mTx = allTransactions.filter { it.yearMonth == ymKey }
            MonthlyTrendPoint(
                yearMonth = ymKey,
                shortLabel = PersianCalendarUtils.formatYearMonthShort(ymKey),
                income = mTx.filter { it.parsedType() == TransactionType.INCOME }.sumOf { it.amount },
                expense = mTx.filter { it.parsedType() == TransactionType.EXPENSE }.sumOf { it.amount }
            )
        }

        // Budgets for selected month
        val monthBudgets = bundle.budgets.filter { it.yearMonth == yearMonth }
        val budgetProgressList = monthBudgets.map { budget ->
            val spent = expenseTx.filter { it.categoryId == budget.categoryId }.sumOf { it.amount }
            val ratio = if (budget.limitAmount > 0L) spent.toFloat() / budget.limitAmount.toFloat() else 0f
            BudgetProgressItem(
                budget = budget,
                category = CategoryCatalog.byId(budget.categoryId),
                spentAmount = spent,
                remainingAmount = budget.limitAmount - spent,
                progressRatio = ratio
            )
        }.sortedByDescending { it.progressRatio }

        val totalBudgetLimit = budgetProgressList.sumOf { it.budget.limitAmount }
        val totalBudgetSpent = budgetProgressList.sumOf { it.spentAmount }

        val report = MonthlyReportSummary(
            yearMonth = yearMonth,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            netBalance = netBalance,
            savingsRatePercent = savingsRate,
            transactionCount = monthTransactions.size,
            dailyAverageExpense = dailyAverageExpense,
            topExpenseCategory = expenseBreakdown.firstOrNull(),
            largestExpense = expenseTx.maxByOrNull { it.amount },
            momExpenseChangePercent = momExpenseChange,
            momIncomeChangePercent = momIncomeChange
        )

        return FinanceUiState.Ready(
            selectedYearMonth = yearMonth,
            userProfile = profile,
            currency = currency,
            accountsWithBalance = accountsWithBalance,
            totalNetBalance = totalNetBalance,
            monthTransactions = monthTransactions,
            filteredTransactions = filteredTransactions,
            recentTransactions = monthTransactions.take(6),
            monthlyReport = report,
            expenseBreakdown = expenseBreakdown,
            incomeBreakdown = incomeBreakdown,
            sixMonthTrends = sixMonthTrends,
            dailySpendingPoints = dailySpendingPoints,
            budgetProgressList = budgetProgressList,
            totalBudgetLimit = totalBudgetLimit,
            totalBudgetSpent = totalBudgetSpent
        )
    }

    private fun computeBreakdown(
        transactions: List<FinanceTransaction>,
        total: Long
    ): List<CategoryBreakdownItem> {
        if (transactions.isEmpty() || total <= 0L) return emptyList()
        return transactions.groupBy { it.categoryId }
            .map { (catId, list) ->
                val sum = list.sumOf { it.amount }
                CategoryBreakdownItem(
                    category = CategoryCatalog.byId(catId),
                    totalAmount = sum,
                    percentage = (sum.toFloat() / total.toFloat()) * 100f,
                    transactionCount = list.size
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    fun goToPreviousMonth() {
        _selectedYearMonth.value = PersianCalendarUtils.shiftYearMonth(_selectedYearMonth.value, -1)
    }

    fun goToNextMonth() {
        _selectedYearMonth.value = PersianCalendarUtils.shiftYearMonth(_selectedYearMonth.value, 1)
    }

    fun selectMonth(yearMonth: String) {
        _selectedYearMonth.value = yearMonth
    }

    fun updateSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun updateTypeFilter(type: TransactionFilterType) {
        _filterState.value = _filterState.value.copy(typeFilter = type)
    }

    fun updateCategoryFilter(categoryId: String?) {
        _filterState.value = _filterState.value.copy(categoryIdFilter = categoryId)
    }

    fun updateAccountFilter(accountId: String?) {
        _filterState.value = _filterState.value.copy(accountIdFilter = accountId)
    }

    fun clearFilters() {
        _filterState.value = FilterState()
    }

    fun saveTransaction(
        existingId: String?,
        title: String,
        amount: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        dateEpochMillis: Long,
        note: String?,
        recurring: Boolean,
        onComplete: () -> Unit
    ) {
        val jalaliYearMonth = PersianCalendarUtils.epochMillisToJalali(dateEpochMillis).toYearMonthKey()
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = if (existingId.isNullOrBlank()) {
                repository.addTransaction(
                    userId = currentUserId,
                    title = title,
                    amount = amount,
                    type = type,
                    categoryId = categoryId,
                    accountId = accountId,
                    yearMonth = jalaliYearMonth,
                    dateEpochMillis = dateEpochMillis,
                    note = note,
                    recurring = recurring
                )
            } else {
                repository.updateTransaction(
                    userId = currentUserId,
                    transactionId = existingId,
                    title = title,
                    amount = amount,
                    type = type,
                    categoryId = categoryId,
                    accountId = accountId,
                    yearMonth = jalaliYearMonth,
                    dateEpochMillis = dateEpochMillis,
                    note = note,
                    recurring = recurring
                )
            }
            _isSubmitting.value = false
            result.onSuccess {
                _selectedYearMonth.value = jalaliYearMonth
                _feedbackMessages.tryEmit(if (existingId.isNullOrBlank()) "تراکنش با موفقیت ثبت شد" else "تراکنش بروزرسانی شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره تراکنش")
            }
        }
    }

    fun deleteTransaction(transactionId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteTransaction(currentUserId, transactionId)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit("تراکنش حذف شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در حذف تراکنش")
            }
        }
    }

    fun transferMoney(
        fromAccount: FinanceAccount,
        toAccount: FinanceAccount,
        amount: Long,
        note: String?,
        onComplete: () -> Unit
    ) {
        val now = System.currentTimeMillis()
        val ym = PersianCalendarUtils.epochMillisToJalali(now).toYearMonthKey()
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.transferBetweenAccounts(
                userId = currentUserId,
                fromAccount = fromAccount,
                toAccount = toAccount,
                amount = amount,
                yearMonth = ym,
                dateEpochMillis = now,
                note = note
            )
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit("انتقال وجه با موفقیت ثبت شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در انتقال وجه")
            }
        }
    }

    fun saveAccount(
        accountId: String?,
        name: String,
        accountType: AccountType,
        initialBalance: Long,
        colorHex: String,
        onComplete: () -> Unit
    ) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.saveAccount(
                userId = currentUserId,
                accountId = accountId,
                name = name,
                accountType = accountType,
                initialBalance = initialBalance,
                colorHex = colorHex
            )
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit(if (accountId.isNullOrBlank()) "حساب جدید اضافه شد" else "اطلاعات حساب ذخیره شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره حساب")
            }
        }
    }

    fun deleteAccount(accountId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.deleteAccount(currentUserId, accountId)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit("حساب حذف شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در حذف حساب")
            }
        }
    }

    fun saveBudget(categoryId: String, limitAmount: Long, onComplete: () -> Unit) {
        val ym = _selectedYearMonth.value
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.upsertBudget(currentUserId, categoryId, ym, limitAmount)
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit("بودجه ماهانه ذخیره شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره بودجه")
            }
        }
    }

    fun deleteBudget(budgetId: String) {
        viewModelScope.launch {
            val result = repository.deleteBudget(currentUserId, budgetId)
            result.onSuccess {
                _feedbackMessages.tryEmit("بودجه حذف شد")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در حذف بودجه")
            }
        }
    }

    fun updateCurrency(currency: CurrencyUnit) {
        val currentState = uiState.value as? FinanceUiState.Ready ?: return
        viewModelScope.launch {
            val result = repository.updateUserSettings(
                userId = currentUserId,
                displayName = currentState.userProfile.displayName.ifBlank { userDisplayName },
                currency = currency,
                monthlySavingsGoal = currentState.userProfile.monthlySavingsGoal
            )
            result.onSuccess {
                _feedbackMessages.tryEmit("واحد پول به ${currency.labelFa} تغییر یافت")
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در تغییر واحد پول")
            }
        }
    }

    fun buildShareableReportText(state: FinanceUiState.Ready): String {
        val report = state.monthlyReport
        val cur = state.currency.symbolFa
        val monthTitle = PersianCalendarUtils.formatYearMonthTitle(report.yearMonth)
        val sb = StringBuilder()
        sb.appendLine("📊 گزارش مالی ماهانه کیف حساب — $monthTitle")
        sb.appendLine("────────────────────")
        sb.appendLine("💰 کل درآمد: ${PersianCalendarUtils.formatAmount(report.totalIncome, cur)}")
        sb.appendLine("💸 کل هزینه: ${PersianCalendarUtils.formatAmount(report.totalExpense, cur)}")
        sb.appendLine("⚖️ تراز ماهانه: ${PersianCalendarUtils.formatAmount(report.netBalance, cur, includeSign = true)}")
        sb.appendLine("📈 نرخ پس‌انداز: ${PersianCalendarUtils.toPersianDigits(report.savingsRatePercent.toString())}٪")
        sb.appendLine("📅 میانگین هزینه روزانه: ${PersianCalendarUtils.formatAmount(report.dailyAverageExpense, cur)}")
        sb.appendLine("🧾 تعداد تراکنش‌ها: ${PersianCalendarUtils.toPersianDigits(report.transactionCount.toString())}")
        if (state.expenseBreakdown.isNotEmpty()) {
            sb.appendLine()
            sb.appendLine("🏷️ تفکیک هزینه‌ها:")
            state.expenseBreakdown.take(5).forEach { item ->
                val pct = PersianCalendarUtils.toPersianDigits(item.percentage.roundToInt().toString())
                sb.appendLine("• ${item.category.nameFa}: ${PersianCalendarUtils.formatAmount(item.totalAmount, cur)} ($pct٪)")
            }
        }
        return sb.toString().trim()
    }

    private companion object {
        const val TAG = "FinanceVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
