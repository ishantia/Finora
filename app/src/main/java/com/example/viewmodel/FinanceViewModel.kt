package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceDataSource
import com.example.data.EntitlementUnavailable
import com.example.data.LedgerPersistenceUncertain
import com.example.data.TransactionQuotaExceeded
import com.example.entitlement.ProNotice
import com.example.model.AccountType
import com.example.model.AccountWithBalance
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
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
import com.example.model.OVERALL_BUDGET_CATEGORY_ID
import com.example.model.OverallBudgetStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.util.AppLanguage
import com.example.util.AppPreferences
import com.example.util.BudgetAlertPreferences
import com.example.util.PersianCalendarUtils
import com.example.util.localizedLabel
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
import kotlin.math.abs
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
        val allTransactions: List<FinanceTransaction>,
        val monthTransactions: List<FinanceTransaction>,
        val filteredTransactions: List<FinanceTransaction>,
        val recentTransactions: List<FinanceTransaction>,
        val monthlyReport: MonthlyReportSummary,
        val expenseBreakdown: List<CategoryBreakdownItem>,
        val incomeBreakdown: List<CategoryBreakdownItem>,
        val sixMonthTrends: List<MonthlyTrendPoint>,
        val dailySpendingPoints: List<DailySpendPoint>,
        val overallBudgetStatus: OverallBudgetStatus,
        val budgetWarningThresholdPercent: Int,
        val activeBudgetAlerts: List<BudgetAlertItem>,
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
    private val alertPreferences: BudgetAlertPreferences,
    private val appPreferences: AppPreferences,
    private val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _selectedYearMonth = MutableStateFlow(PersianCalendarUtils.currentYearMonthKey())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _filterState = MutableStateFlow(FilterState())
    val filterState: StateFlow<FilterState> = _filterState.asStateFlow()

    private val _warningThresholdPercent = MutableStateFlow(alertPreferences.getWarningThresholdPercent())
    val warningThresholdPercent: StateFlow<Int> = _warningThresholdPercent.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _feedbackMessages = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val feedbackMessages: SharedFlow<String> = _feedbackMessages.asSharedFlow()

    private val _proNotices = MutableSharedFlow<ProNotice>(extraBufferCapacity = 4)
    val proNotices: SharedFlow<ProNotice> = _proNotices.asSharedFlow()

    private fun reportProFailure(error: Throwable): Boolean {
        val notice = when (error) {
            is TransactionQuotaExceeded -> ProNotice.QUOTA
            is EntitlementUnavailable, is LedgerPersistenceUncertain -> ProNotice.RECOVERY
            else -> return false
        }
        _proNotices.tryEmit(notice)
        return true
    }

    private val _budgetAlertEvents = MutableSharedFlow<BudgetAlertItem>(extraBufferCapacity = 4)
    val budgetAlertEvents: SharedFlow<BudgetAlertItem> = _budgetAlertEvents.asSharedFlow()

    init {
        viewModelScope.launch {
            val prefsState = appPreferences.load()
            repository.ensureInitialUserSetup(
                userId = currentUserId,
                displayName = userDisplayName,
                initialCurrency = prefsState.preferredCurrency,
                forceUpdateCurrency = prefsState.hasExplicitOnboardingCurrency
            )
            if (prefsState.hasExplicitOnboardingCurrency) {
                appPreferences.consumeExplicitOnboardingCurrency()
            }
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
        _filterState,
        _warningThresholdPercent
    ) { bundle, yearMonth, filters, thresholdPct ->
        buildReadyState(bundle, yearMonth, filters, thresholdPct) as FinanceUiState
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

    private fun computeSeverity(percentUsed: Int, thresholdPercent: Int): BudgetAlertSeverity =
        when {
            percentUsed >= 100 -> BudgetAlertSeverity.EXCEEDED
            percentUsed >= thresholdPercent -> BudgetAlertSeverity.WARNING
            else -> BudgetAlertSeverity.SAFE
        }

    private fun buildReadyState(
        bundle: FirestoreBundle,
        yearMonth: String,
        filters: FilterState,
        warningThresholdPercent: Int
    ): FinanceUiState.Ready {
        val profile = bundle.profile ?: UserProfile(
            userId = currentUserId,
            displayName = userDisplayName,
            currency = CurrencyUnit.TOMAN.raw
        )
        val currency = profile.currencyUnit()
        val allTransactions = bundle.transactions
        val monthTransactions = allTransactions.filter { it.yearMonth == yearMonth }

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
        val remainingDays = if (today.year == jYear && today.month == jMonth) {
            (totalDaysInMonth - today.day + 1).coerceAtLeast(1)
        } else {
            1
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

        // Budgets for selected month: split Overall Cap vs Per-Category Caps
        val monthBudgets = bundle.budgets.filter { it.yearMonth == yearMonth }
        val overallBudget = monthBudgets.firstOrNull { it.categoryId == OVERALL_BUDGET_CATEGORY_ID }
        val categoryBudgets = monthBudgets.filter { it.categoryId != OVERALL_BUDGET_CATEGORY_ID }

        val overallRatio = if (overallBudget != null && overallBudget.limitAmount > 0L) {
            totalExpense.toFloat() / overallBudget.limitAmount.toFloat()
        } else {
            0f
        }
        val overallPct = (overallRatio * 100f).roundToInt()
        val overallRemaining = (overallBudget?.limitAmount ?: 0L) - totalExpense
        val overallSeverity = if (overallBudget != null) {
            computeSeverity(overallPct, warningThresholdPercent)
        } else {
            BudgetAlertSeverity.SAFE
        }
        val dailySafeAllowance = if (overallBudget != null && overallRemaining > 0L) {
            overallRemaining / remainingDays
        } else {
            0L
        }

        val overallBudgetStatus = OverallBudgetStatus(
            budget = overallBudget,
            spentAmount = totalExpense,
            remainingAmount = overallRemaining,
            progressRatio = overallRatio,
            percentUsed = overallPct,
            severity = overallSeverity,
            dailySafeAllowance = dailySafeAllowance,
            remainingDays = remainingDays
        )

        val budgetProgressList = categoryBudgets.map { budget ->
            val spent = expenseTx.filter { it.categoryId == budget.categoryId }.sumOf { it.amount }
            val ratio = if (budget.limitAmount > 0L) spent.toFloat() / budget.limitAmount.toFloat() else 0f
            val pct = (ratio * 100f).roundToInt()
            BudgetProgressItem(
                budget = budget,
                category = CategoryCatalog.byId(budget.categoryId),
                spentAmount = spent,
                remainingAmount = budget.limitAmount - spent,
                progressRatio = ratio,
                severity = computeSeverity(pct, warningThresholdPercent)
            )
        }.sortedByDescending { it.progressRatio }

        // Build active budget alerts (Overall Cap first, then approaching/exceeded category budgets)
        val alerts = mutableListOf<BudgetAlertItem>()
        if (overallBudget != null && overallSeverity != BudgetAlertSeverity.SAFE) {
            alerts.add(
                buildOverallAlertItem(
                    yearMonth = yearMonth,
                    limitAmount = overallBudget.limitAmount,
                    spentAmount = totalExpense,
                    percentUsed = overallPct,
                    severity = overallSeverity,
                    currency = currency
                )
            )
        }
        budgetProgressList
            .filter { it.severity != BudgetAlertSeverity.SAFE }
            .forEach { item ->
                val pct = (item.progressRatio * 100f).roundToInt()
                alerts.add(
                    buildCategoryAlertItem(
                        yearMonth = yearMonth,
                        categoryName = item.category.nameFa,
                        categoryId = item.category.id,
                        limitAmount = item.budget.limitAmount,
                        spentAmount = item.spentAmount,
                        percentUsed = pct,
                        severity = item.severity,
                        currency = currency
                    )
                )
            }

        val totalBudgetLimit = overallBudget?.limitAmount ?: budgetProgressList.sumOf { it.budget.limitAmount }
        val totalBudgetSpent = if (overallBudget != null) totalExpense else budgetProgressList.sumOf { it.spentAmount }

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
            allTransactions = allTransactions,
            monthTransactions = monthTransactions,
            filteredTransactions = filteredTransactions,
            recentTransactions = monthTransactions.take(6),
            monthlyReport = report,
            expenseBreakdown = expenseBreakdown,
            incomeBreakdown = incomeBreakdown,
            sixMonthTrends = sixMonthTrends,
            dailySpendingPoints = dailySpendingPoints,
            overallBudgetStatus = overallBudgetStatus,
            budgetWarningThresholdPercent = warningThresholdPercent,
            activeBudgetAlerts = alerts,
            budgetProgressList = budgetProgressList,
            totalBudgetLimit = totalBudgetLimit,
            totalBudgetSpent = totalBudgetSpent
        )
    }

    private fun buildOverallAlertItem(
        yearMonth: String,
        limitAmount: Long,
        spentAmount: Long,
        percentUsed: Int,
        severity: BudgetAlertSeverity,
        currency: CurrencyUnit
    ): BudgetAlertItem {
        val pctFa = PersianCalendarUtils.toPersianDigits(percentUsed.toString())
        val diff = limitAmount - spentAmount
        val title = if (severity == BudgetAlertSeverity.EXCEEDED) {
            "عبور از سقف بودجه ماهانه!"
        } else {
            "نزدیک شدن به سقف بودجه ماهانه ($pctFa٪)"
        }
        val message = if (severity == BudgetAlertSeverity.EXCEEDED) {
            "هزینه‌های این ماه ${PersianCalendarUtils.formatAmount(abs(diff), currency.symbolFa)} از سقف کل بودجه (${PersianCalendarUtils.formatAmount(limitAmount, currency.symbolFa)}) فراتر رفته است."
        } else {
            "$pctFa٪ از سقف کل بودجه ماهانه مصرف شده و فقط ${PersianCalendarUtils.formatAmount(diff.coerceAtLeast(0L), currency.symbolFa)} باقی مانده است."
        }
        return BudgetAlertItem(
            id = "overall_$yearMonth",
            title = title,
            message = message,
            severity = severity,
            percentUsed = percentUsed
        )
    }

    private fun buildCategoryAlertItem(
        yearMonth: String,
        categoryName: String,
        categoryId: String,
        limitAmount: Long,
        spentAmount: Long,
        percentUsed: Int,
        severity: BudgetAlertSeverity,
        currency: CurrencyUnit
    ): BudgetAlertItem {
        val pctFa = PersianCalendarUtils.toPersianDigits(percentUsed.toString())
        val diff = limitAmount - spentAmount
        val title = if (severity == BudgetAlertSeverity.EXCEEDED) {
            "عبور از بودجه $categoryName"
        } else {
            "نزدیک به سقف بودجه $categoryName ($pctFa٪)"
        }
        val message = if (severity == BudgetAlertSeverity.EXCEEDED) {
            "هزینه دسته‌بندی «$categoryName» ${PersianCalendarUtils.formatAmount(abs(diff), currency.symbolFa)} بیش از بودجه تعیین‌شده است."
        } else {
            "$pctFa٪ از بودجه «$categoryName» مصرف شده و ${PersianCalendarUtils.formatAmount(diff.coerceAtLeast(0L), currency.symbolFa)} باقی مانده است."
        }
        return BudgetAlertItem(
            id = "cat_${yearMonth}_$categoryId",
            title = title,
            message = message,
            severity = severity,
            percentUsed = percentUsed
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

    fun goToCurrentMonth() {
        _selectedYearMonth.value = PersianCalendarUtils.currentYearMonthKey()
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

    fun updateBudgetWarningThreshold(percent: Int) {
        val safePct = percent.coerceIn(50, 95)
        alertPreferences.setWarningThresholdPercent(safePct)
        _warningThresholdPercent.value = safePct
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
        persist: (suspend () -> Result<Unit>)? = null,
        onComplete: () -> Unit
    ) {
        val jalaliYearMonth = PersianCalendarUtils.epochMillisToJalali(dateEpochMillis).toYearMonthKey()
        val preSaveState = uiState.value as? FinanceUiState.Ready
        val existingTx = preSaveState?.monthTransactions?.firstOrNull { it.id == existingId }

        viewModelScope.launch {
            _isSubmitting.value = true
            val result = if (persist != null) {
                persist()
            } else if (existingId.isNullOrBlank()) {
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
                _feedbackMessages.tryEmit(
                    if (existingId.isNullOrBlank()) "تراکنش با موفقیت ثبت شد" else "تراکنش بروزرسانی شد"
                )
                if (type == TransactionType.EXPENSE && preSaveState != null && preSaveState.selectedYearMonth == jalaliYearMonth) {
                    evaluatePostExpenseAlerts(
                        preSaveState = preSaveState,
                        previousExpenseAmount = if (existingTx?.parsedType() == TransactionType.EXPENSE) existingTx.amount else 0L,
                        previousCategoryId = existingTx?.categoryId,
                        newAmount = amount,
                        newCategoryId = categoryId,
                        yearMonth = jalaliYearMonth
                    )
                }
                onComplete()
            }.onFailure { err ->
                if (!reportProFailure(err)) _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره تراکنش")
            }
        }
    }

    private fun evaluatePostExpenseAlerts(
        preSaveState: FinanceUiState.Ready,
        previousExpenseAmount: Long,
        previousCategoryId: String?,
        newAmount: Long,
        newCategoryId: String,
        yearMonth: String
    ) {
        val threshold = preSaveState.budgetWarningThresholdPercent
        val currency = preSaveState.currency

        // 1. Check Overall Monthly Budget Cap
        val overallBudget = preSaveState.overallBudgetStatus.budget
        if (overallBudget != null && overallBudget.limitAmount > 0L) {
            val projectedTotal = (preSaveState.overallBudgetStatus.spentAmount - previousExpenseAmount + newAmount).coerceAtLeast(0L)
            val projectedPct = ((projectedTotal.toFloat() / overallBudget.limitAmount.toFloat()) * 100f).roundToInt()
            val projectedSeverity = computeSeverity(projectedPct, threshold)
            if (projectedSeverity != BudgetAlertSeverity.SAFE) {
                _budgetAlertEvents.tryEmit(
                    buildOverallAlertItem(
                        yearMonth = yearMonth,
                        limitAmount = overallBudget.limitAmount,
                        spentAmount = projectedTotal,
                        percentUsed = projectedPct,
                        severity = projectedSeverity,
                        currency = currency
                    )
                )
                return
            }
        }

        // 2. Check Category Budget Cap
        val catBudgetItem = preSaveState.budgetProgressList.firstOrNull { it.budget.categoryId == newCategoryId }
        if (catBudgetItem != null && catBudgetItem.budget.limitAmount > 0L) {
            val prevCatAmount = if (previousCategoryId == newCategoryId) previousExpenseAmount else 0L
            val projectedCatSpent = (catBudgetItem.spentAmount - prevCatAmount + newAmount).coerceAtLeast(0L)
            val projectedPct = ((projectedCatSpent.toFloat() / catBudgetItem.budget.limitAmount.toFloat()) * 100f).roundToInt()
            val projectedSeverity = computeSeverity(projectedPct, threshold)
            if (projectedSeverity != BudgetAlertSeverity.SAFE) {
                _budgetAlertEvents.tryEmit(
                    buildCategoryAlertItem(
                        yearMonth = yearMonth,
                        categoryName = catBudgetItem.category.nameFa,
                        categoryId = newCategoryId,
                        limitAmount = catBudgetItem.budget.limitAmount,
                        spentAmount = projectedCatSpent,
                        percentUsed = projectedPct,
                        severity = projectedSeverity,
                        currency = currency
                    )
                )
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
                if (!reportProFailure(err)) _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در انتقال وجه")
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

    fun saveOverallMonthlyBudget(
        limitAmount: Long,
        warningThresholdPercent: Int,
        onComplete: () -> Unit
    ) {
        updateBudgetWarningThreshold(warningThresholdPercent)
        val ym = _selectedYearMonth.value
        val currentState = uiState.value as? FinanceUiState.Ready
        viewModelScope.launch {
            _isSubmitting.value = true
            val result = repository.upsertBudget(
                userId = currentUserId,
                categoryId = OVERALL_BUDGET_CATEGORY_ID,
                yearMonth = ym,
                limitAmount = limitAmount
            )
            _isSubmitting.value = false
            result.onSuccess {
                _feedbackMessages.tryEmit("سقف بودجه ماهانه با موفقیت ذخیره شد")
                if (currentState != null && limitAmount > 0L) {
                    val spent = currentState.monthlyReport.totalExpense
                    val pct = ((spent.toFloat() / limitAmount.toFloat()) * 100f).roundToInt()
                    val sev = computeSeverity(pct, warningThresholdPercent)
                    if (sev != BudgetAlertSeverity.SAFE) {
                        _budgetAlertEvents.tryEmit(
                            buildOverallAlertItem(
                                yearMonth = ym,
                                limitAmount = limitAmount,
                                spentAmount = spent,
                                percentUsed = pct,
                                severity = sev,
                                currency = currentState.currency
                            )
                        )
                    }
                }
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره سقف بودجه ماهانه")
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
                _feedbackMessages.tryEmit("بودجه دسته‌بندی ذخیره شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در ذخیره بودجه")
            }
        }
    }

    fun deleteBudget(budgetId: String, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            val result = repository.deleteBudget(currentUserId, budgetId)
            result.onSuccess {
                _feedbackMessages.tryEmit("بودجه حذف شد")
                onComplete()
            }.onFailure { err ->
                _feedbackMessages.tryEmit(err.localizedMessage ?: "خطا در حذف بودجه")
            }
        }
    }

    fun updateCurrency(currency: CurrencyUnit) {
        val currentState = uiState.value as? FinanceUiState.Ready ?: return
        appPreferences.setPreferredCurrency(currency, fromOnboarding = false)
        viewModelScope.launch {
            val result = repository.updateUserSettings(
                userId = currentUserId,
                displayName = currentState.userProfile.displayName.ifBlank { userDisplayName },
                currency = currency,
                monthlySavingsGoal = currentState.userProfile.monthlySavingsGoal
            )
            val lang = appPreferences.load().language
            result.onSuccess {
                val msg = if (lang == AppLanguage.EN) {
                    "Currency changed to ${currency.localizedLabel(AppLanguage.EN)}"
                } else {
                    "واحد پول به ${currency.labelFa} تغییر یافت"
                }
                _feedbackMessages.tryEmit(msg)
            }.onFailure { err ->
                val fallback = if (lang == AppLanguage.EN) "Failed to update currency" else "خطا در تغییر واحد پول"
                _feedbackMessages.tryEmit(err.localizedMessage ?: fallback)
            }
        }
    }

    fun updateDisplayName(newName: String) {
        val currentState = uiState.value as? FinanceUiState.Ready ?: return
        val trimmed = newName.trim()
        appPreferences.setUserDisplayName(trimmed)
        viewModelScope.launch {
            val effectiveName = trimmed.ifBlank {
                if (appPreferences.load().language == AppLanguage.EN) "Finora User" else "کاربر فینورا"
            }
            val result = repository.updateUserSettings(
                userId = currentUserId,
                displayName = effectiveName,
                currency = currentState.currency,
                monthlySavingsGoal = currentState.userProfile.monthlySavingsGoal
            )
            val lang = appPreferences.load().language
            result.onSuccess {
                _feedbackMessages.tryEmit(
                    if (lang == AppLanguage.EN) "Display name updated" else "نام نمایشی ذخیره شد"
                )
            }
        }
    }

    fun showFeedback(message: String) {
        _feedbackMessages.tryEmit(message)
    }

    fun buildShareableReportText(state: FinanceUiState.Ready): String {
        val report = state.monthlyReport
        val cur = state.currency.symbolFa
        val monthTitle = PersianCalendarUtils.formatYearMonthTitle(report.yearMonth)
        val sb = StringBuilder()
        sb.appendLine("📊 گزارش مالی ماهانه فینورا — $monthTitle")
        sb.appendLine("────────────────────")
        sb.appendLine("💰 کل درآمد: ${PersianCalendarUtils.formatAmount(report.totalIncome, cur)}")
        sb.appendLine("💸 کل هزینه: ${PersianCalendarUtils.formatAmount(report.totalExpense, cur)}")
        sb.appendLine("⚖️ تراز ماهانه: ${PersianCalendarUtils.formatAmount(report.netBalance, cur, includeSign = true)}")
        sb.appendLine("📈 نرخ پس‌انداز: ${PersianCalendarUtils.toPersianDigits(report.savingsRatePercent.toString())}٪")
        state.overallBudgetStatus.budget?.let { overall ->
            val pctFa = PersianCalendarUtils.toPersianDigits(state.overallBudgetStatus.percentUsed.toString())
            sb.appendLine("🎯 سقف بودجه ماهانه: ${PersianCalendarUtils.formatAmount(overall.limitAmount, cur)} ($pctFa٪ مصرف‌شده)")
        }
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
