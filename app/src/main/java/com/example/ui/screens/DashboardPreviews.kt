package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.data.SavingsGoal
import com.example.model.AccountWithBalance
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
import com.example.model.CategoryBreakdownItem
import com.example.model.CategoryBudget
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.MonthlyReportSummary
import com.example.model.OVERALL_BUDGET_CATEGORY_ID
import com.example.model.OverallBudgetStatus
import com.example.model.TransactionType
import com.example.model.UserProfile
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.viewmodel.FinanceUiState
import kotlin.math.abs
import kotlin.math.roundToInt

// =========================================================================
// Compose previews for the redesigned dashboard.
// Covers light/dark × Persian RTL / English LTR plus empty/masked and
// over-budget states using representative FinanceUiState.Ready fixtures.
// =========================================================================

internal enum class DashboardPreviewScenario {
    POPULATED,
    OVER_BUDGET,
    EMPTY_MASKED
}

internal data class DashboardPreviewData(
    val state: FinanceUiState.Ready,
    val savingsGoals: List<SavingsGoal>
)

internal fun dashboardPreviewData(
    language: AppLanguage,
    scenario: DashboardPreviewScenario = DashboardPreviewScenario.POPULATED
): DashboardPreviewData {
    val isEn = language == AppLanguage.EN
    val yearMonth = "1405-09"
    val currency = CurrencyUnit.TOMAN
    val userId = "preview_user"
    val remainingDays = 7
    val userProfile = UserProfile(
        id = userId,
        userId = userId,
        displayName = if (isEn) "Sara" else "سارا",
        currency = currency.raw
    )

    val bankAccount = FinanceAccount(
        id = "acc_bank",
        userId = userId,
        name = if (isEn) "Main Bank" else "حساب اصلی",
        accountType = "BANK",
        initialBalance = 0L,
        colorHex = "#0D5C4D"
    )
    val cashAccount = FinanceAccount(
        id = "acc_cash",
        userId = userId,
        name = if (isEn) "Cash Wallet" else "کیف پول",
        accountType = "CASH",
        initialBalance = 0L,
        colorHex = "#C58A1A"
    )
    val savingsAccount = FinanceAccount(
        id = "acc_savings",
        userId = userId,
        name = if (isEn) "Savings Vault" else "صندوق پس‌انداز",
        accountType = "SAVINGS",
        initialBalance = 0L,
        colorHex = "#1A84D8"
    )

    fun transaction(
        id: String,
        title: String,
        amount: Long,
        type: TransactionType,
        categoryId: String,
        accountId: String,
        day: Int,
        recurring: Boolean = false,
        month: Int = 9,
        year: Int = 1405
    ): FinanceTransaction = FinanceTransaction(
        id = id,
        userId = userId,
        title = title,
        amount = amount,
        type = type.raw,
        categoryId = categoryId,
        accountId = accountId,
        yearMonth = "$year-${month.toString().padStart(2, '0')}",
        dateEpochMillis = PersianCalendarUtils.jalaliToEpochMillis(year, month, day),
        recurring = recurring
    )

    val hasActivity = scenario != DashboardPreviewScenario.EMPTY_MASKED
    val monthTransactions: List<FinanceTransaction> = if (!hasActivity) {
        emptyList()
    } else {
        val salaryTitle = if (isEn) "Monthly Salary" else "حقوق ماهانه"
        val rentTitle = if (isEn) "Rent" else "اجاره خانه"
        val groceriesTitle = if (isEn) "Supermarket" else "خرید سوپرمارکت"
        val internetTitle = if (isEn) "Internet" else "اینترنت"
        val coffeeTitle = if (isEn) "Coffee" else "کافه"
        val gymTitle = if (isEn) "Gym" else "باشگاه ورزشی"
        listOf(
            transaction(
                id = "tx_salary",
                title = salaryTitle,
                amount = 145_000_000L,
                type = TransactionType.INCOME,
                categoryId = "salary",
                accountId = bankAccount.id,
                day = 26
            ),
            transaction(
                id = "tx_rent",
                title = rentTitle,
                amount = 18_000_000L,
                type = TransactionType.EXPENSE,
                categoryId = "housing",
                accountId = bankAccount.id,
                day = 25,
                recurring = true
            ),
            transaction(
                id = "tx_groceries",
                title = groceriesTitle,
                amount = 2_450_000L,
                type = TransactionType.EXPENSE,
                categoryId = "groceries",
                accountId = cashAccount.id,
                day = 24
            ),
            transaction(
                id = "tx_internet",
                title = internetTitle,
                amount = 850_000L,
                type = TransactionType.EXPENSE,
                categoryId = "bills",
                accountId = bankAccount.id,
                day = 22,
                recurring = true
            ),
            transaction(
                id = "tx_coffee",
                title = coffeeTitle,
                amount = 420_000L,
                type = TransactionType.EXPENSE,
                categoryId = "food",
                accountId = cashAccount.id,
                day = 21
            ),
            transaction(
                id = "tx_gym",
                title = gymTitle,
                amount = 1_500_000L,
                type = TransactionType.EXPENSE,
                categoryId = "health",
                accountId = bankAccount.id,
                day = 12,
                recurring = true
            )
        )
    }
    val previousMonthRecurring: List<FinanceTransaction> = if (!hasActivity) {
        emptyList()
    } else {
        listOf(
            transaction(
                id = "tx_rent_previous",
                title = if (isEn) "Rent" else "اجاره خانه",
                amount = 18_000_000L,
                type = TransactionType.EXPENSE,
                categoryId = "housing",
                accountId = bankAccount.id,
                day = 25,
                recurring = true,
                month = 8
            ),
            transaction(
                id = "tx_internet_previous",
                title = if (isEn) "Internet" else "اینترنت",
                amount = 850_000L,
                type = TransactionType.EXPENSE,
                categoryId = "bills",
                accountId = bankAccount.id,
                day = 22,
                recurring = true,
                month = 8
            )
        )
    }
    val allTransactions: List<FinanceTransaction> =
        if (!hasActivity) emptyList() else monthTransactions + previousMonthRecurring

    val accountsWithBalance = listOf(
        AccountWithBalance(
            account = bankAccount,
            currentBalance = 82_500_000L,
            monthIncome = if (hasActivity) 145_000_000L else 0L,
            monthExpense = if (hasActivity) 20_350_000L else 0L
        ),
        AccountWithBalance(
            account = cashAccount,
            currentBalance = 4_200_000L,
            monthIncome = 0L,
            monthExpense = if (hasActivity) 2_870_000L else 0L
        ),
        AccountWithBalance(
            account = savingsAccount,
            currentBalance = 25_000_000L,
            monthIncome = 0L,
            monthExpense = 0L
        )
    )

    val totalIncome = monthTransactions
        .filter { it.parsedType() == TransactionType.INCOME }
        .sumOf { it.amount }
    val totalExpense = monthTransactions
        .filter { it.parsedType() == TransactionType.EXPENSE }
        .sumOf { it.amount }
    val netBalance = totalIncome - totalExpense

    val expenseTransactions = monthTransactions.filter { it.parsedType() == TransactionType.EXPENSE }
    val expenseBreakdown = expenseTransactions
        .groupBy { it.categoryId }
        .map { (categoryId, transactions) ->
            val total = transactions.sumOf { it.amount }
            CategoryBreakdownItem(
                category = CategoryCatalog.byId(categoryId),
                totalAmount = total,
                percentage = if (totalExpense > 0L) (total.toFloat() / totalExpense.toFloat()) * 100f else 0f,
                transactionCount = transactions.size
            )
        }
        .sortedByDescending { it.totalAmount }
    val incomeBreakdown = monthTransactions
        .filter { it.parsedType() == TransactionType.INCOME }
        .groupBy { it.categoryId }
        .map { (categoryId, transactions) ->
            val total = transactions.sumOf { it.amount }
            CategoryBreakdownItem(
                category = CategoryCatalog.byId(categoryId),
                totalAmount = total,
                percentage = 100f,
                transactionCount = transactions.size
            )
        }

    val monthlyReport = MonthlyReportSummary(
        yearMonth = yearMonth,
        totalIncome = totalIncome,
        totalExpense = totalExpense,
        netBalance = netBalance,
        savingsRatePercent = if (totalIncome > 0L) {
            ((netBalance.toFloat() / totalIncome.toFloat()) * 100f).roundToInt().coerceAtLeast(0)
        } else {
            0
        },
        transactionCount = monthTransactions.size,
        dailyAverageExpense = if (monthTransactions.isNotEmpty()) totalExpense / 26 else 0L,
        topExpenseCategory = expenseBreakdown.firstOrNull(),
        largestExpense = expenseTransactions.maxByOrNull { it.amount },
        momExpenseChangePercent = if (hasActivity) -6 else null,
        momIncomeChangePercent = if (hasActivity) 12 else null
    )

    val budgetLimit = when (scenario) {
        DashboardPreviewScenario.POPULATED -> 28_000_000L
        DashboardPreviewScenario.OVER_BUDGET -> 20_000_000L
        DashboardPreviewScenario.EMPTY_MASKED -> 0L
    }
    val budget = if (scenario == DashboardPreviewScenario.EMPTY_MASKED) {
        null
    } else {
        CategoryBudget(
            id = "budget_overall",
            userId = userId,
            categoryId = OVERALL_BUDGET_CATEGORY_ID,
            yearMonth = yearMonth,
            limitAmount = budgetLimit
        )
    }
    val budgetSpent = if (budget != null) totalExpense else 0L
    val budgetRemaining = if (budget != null) budgetLimit - totalExpense else 0L
    val budgetRatio = if (budget != null && budgetLimit > 0L) {
        totalExpense.toFloat() / budgetLimit.toFloat()
    } else {
        0f
    }
    val budgetPercent = (budgetRatio * 100f).roundToInt()
    val budgetSeverity = when {
        budget == null -> BudgetAlertSeverity.SAFE
        budgetPercent >= 100 -> BudgetAlertSeverity.EXCEEDED
        budgetPercent >= 80 -> BudgetAlertSeverity.WARNING
        else -> BudgetAlertSeverity.SAFE
    }
    val overallBudgetStatus = OverallBudgetStatus(
        budget = budget,
        spentAmount = budgetSpent,
        remainingAmount = budgetRemaining,
        progressRatio = budgetRatio,
        percentUsed = budgetPercent,
        severity = budgetSeverity,
        dailySafeAllowance = if (budget != null && budgetRemaining > 0L) budgetRemaining / remainingDays else 0L,
        remainingDays = remainingDays
    )

    val percentText = formatLocalizedDigits(budgetPercent.toString(), language)
    val percentSymbol = if (isEn) "%" else "٪"
    val activeBudgetAlerts = when (scenario) {
        DashboardPreviewScenario.POPULATED -> listOf(
            BudgetAlertItem(
                id = "overall_$yearMonth",
                title = if (isEn) {
                    "Approaching monthly budget cap ($percentText$percentSymbol)"
                } else {
                    "نزدیک شدن به سقف بودجه ماهانه ($percentText$percentSymbol)"
                },
                message = if (isEn) {
                    "$percentText$percentSymbol of your monthly budget has been used and only " +
                        "${formatLocalizedAmount(budgetRemaining, currency, language)} remains."
                } else {
                    "$percentText$percentSymbol از سقف کل بودجه ماهانه مصرف شده و فقط " +
                        "${formatLocalizedAmount(budgetRemaining, currency, language)} باقی مانده است."
                },
                severity = BudgetAlertSeverity.WARNING,
                percentUsed = budgetPercent
            )
        )
        DashboardPreviewScenario.OVER_BUDGET -> listOf(
            BudgetAlertItem(
                id = "overall_$yearMonth",
                title = if (isEn) "Over monthly budget cap!" else "عبور از سقف بودجه ماهانه!",
                message = if (isEn) {
                    "This month's spending is ${formatLocalizedAmount(abs(budgetRemaining), currency, language)} " +
                        "over the monthly cap (${formatLocalizedAmount(budgetLimit, currency, language)})."
                } else {
                    "هزینه‌های این ماه ${formatLocalizedAmount(abs(budgetRemaining), currency, language)} " +
                        "از سقف کل بودجه (${formatLocalizedAmount(budgetLimit, currency, language)}) فراتر رفته است."
                },
                severity = BudgetAlertSeverity.EXCEEDED,
                percentUsed = budgetPercent
            )
        )
        DashboardPreviewScenario.EMPTY_MASKED -> emptyList()
    }

    val previewSavingsGoals: List<SavingsGoal> = if (scenario == DashboardPreviewScenario.EMPTY_MASKED) {
        emptyList()
    } else {
        listOf(
            SavingsGoal(
                id = "goal_emergency",
                title = if (isEn) "Emergency Fund" else "صندوق اضطراری",
                targetAmount = 60_000_000L,
                savedAmount = 42_000_000L,
                colorHex = "#16B374",
                targetDateLabel = if (isEn) "Dec 2026" else "آذر ۱۴۰۵"
            ),
            SavingsGoal(
                id = "goal_trip",
                title = if (isEn) "Trip to Kish" else "سفر کیش",
                targetAmount = 25_000_000L,
                savedAmount = 9_500_000L,
                colorHex = "#1A84D8",
                targetDateLabel = if (isEn) "Mar 2027" else "اسفند ۱۴۰۵"
            )
        )
    }

    val state = FinanceUiState.Ready(
        selectedYearMonth = yearMonth,
        userProfile = userProfile,
        currency = currency,
        accountsWithBalance = accountsWithBalance,
        totalNetBalance = accountsWithBalance.sumOf { it.currentBalance },
        allTransactions = allTransactions,
        monthTransactions = monthTransactions,
        filteredTransactions = monthTransactions,
        recentTransactions = monthTransactions,
        monthlyReport = monthlyReport,
        expenseBreakdown = expenseBreakdown,
        incomeBreakdown = incomeBreakdown,
        sixMonthTrends = emptyList(),
        dailySpendingPoints = emptyList(),
        overallBudgetStatus = overallBudgetStatus,
        budgetWarningThresholdPercent = 80,
        activeBudgetAlerts = activeBudgetAlerts,
        budgetProgressList = emptyList(),
        totalBudgetLimit = if (budget != null) budgetLimit else 0L,
        totalBudgetSpent = budgetSpent
    )

    return DashboardPreviewData(
        state = state,
        savingsGoals = previewSavingsGoals
    )
}

@Composable
private fun DashboardPreviewHost(
    scenario: DashboardPreviewScenario,
    language: AppLanguage,
    darkTheme: Boolean,
    hideBalances: Boolean = false
) {
    val preview = dashboardPreviewData(language = language, scenario = scenario)
    FinoraTheme(
        themeMode = if (darkTheme) ThemeMode.DARK else ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = language,
        hideBalances = hideBalances
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(FinoraTheme.surfaces.page)
        ) {
            DashboardScreen(
                state = preview.state,
                savingsGoals = preview.savingsGoals,
                onPreviousMonth = {},
                onNextMonth = {},
                onJumpToCurrentMonth = {},
                onAddSavingsGoal = {},
                onContributeSavingsGoal = {},
                onDeleteSavingsGoal = {},
                onQuickAddTransaction = {},
                onOpenTransfer = {},
                onTransactionClick = {},
                onViewAllTransactions = {},
                onOpenReports = {},
                onOpenVisualPieReport = {},
                onOpenBudgets = {},
                onOpenOverallBudgetEditor = {},
                onAccountClick = {},
                onToggleHideBalances = {},
                activeDebtsCount = 2,
                portfolioTotalValue = 185_000_000L,
                onOpenFinancialTool = {}
            )
        }
    }
}

@Preview(name = "Dashboard • Light • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun DashboardLightEnglishPreview() {
    DashboardPreviewHost(
        scenario = DashboardPreviewScenario.POPULATED,
        language = AppLanguage.EN,
        darkTheme = false
    )
}

@Preview(name = "Dashboard • Dark • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun DashboardDarkEnglishPreview() {
    DashboardPreviewHost(
        scenario = DashboardPreviewScenario.POPULATED,
        language = AppLanguage.EN,
        darkTheme = true
    )
}

@Preview(name = "Dashboard • Light • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun DashboardLightPersianPreview() {
    DashboardPreviewHost(
        scenario = DashboardPreviewScenario.POPULATED,
        language = AppLanguage.FA,
        darkTheme = false
    )
}

@Preview(name = "Dashboard • Dark • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun DashboardDarkPersianPreview() {
    DashboardPreviewHost(
        scenario = DashboardPreviewScenario.POPULATED,
        language = AppLanguage.FA,
        darkTheme = true
    )
}

@Preview(name = "Dashboard • Empty & Masked • Light • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun DashboardEmptyMaskedPersianPreview() {
    DashboardPreviewHost(
        scenario = DashboardPreviewScenario.EMPTY_MASKED,
        language = AppLanguage.FA,
        darkTheme = false,
        hideBalances = true
    )
}

@Preview(name = "Dashboard • Over Budget • Dark • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun DashboardOverBudgetEnglishPreview() {
    DashboardPreviewHost(
        scenario = DashboardPreviewScenario.OVER_BUDGET,
        language = AppLanguage.EN,
        darkTheme = true
    )
}
