package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.ui.theme.FinoraSpacing
import com.example.data.SavingsGoal
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.util.LocalHideBalances
import com.example.viewmodel.FinanceUiState

@Composable
fun DashboardScreen(
    state: FinanceUiState.Ready,
    savingsGoals: List<SavingsGoal>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onAddSavingsGoal: () -> Unit,
    onContributeSavingsGoal: (SavingsGoal) -> Unit,
    onDeleteSavingsGoal: (SavingsGoal) -> Unit,
    onQuickAddTransaction: (TransactionType) -> Unit,
    onOpenTransfer: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    onViewAllTransactions: () -> Unit,
    onOpenReports: () -> Unit,
    onOpenVisualPieReport: () -> Unit,
    onOpenBudgets: () -> Unit,
    onOpenOverallBudgetEditor: () -> Unit,
    onAccountClick: (FinanceAccount) -> Unit,
    onToggleHideBalances: () -> Unit,
    activeDebtsCount: Int = 0,
    portfolioTotalValue: Long = 0L,
    onOpenFinancialTool: (FinancialToolTab) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val hideBalances = LocalHideBalances.current
    val hasRecurringBills = state.allTransactions.any {
        it.recurring && it.parsedType() == TransactionType.EXPENSE
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(
                start = 19.dp,
                end = 19.dp,
                top = FinoraSpacing.x2,
                bottom = FinoraSpacing.x5
            ),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x4)
        ) {
            item(key = "dashboard_header") {
                DashboardGreetingHeader(
                    state = state,
                    onOpenVisualPieReport = onOpenVisualPieReport,
                    onOpenReports = onOpenReports
                )
            }

            item(key = "dashboard_month") {
                DashboardMonthBar(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrentMonth = onJumpToCurrentMonth
                )
            }

            // Active Budget Alert Banner (approaching or exceeded cap)
            if (state.activeBudgetAlerts.isNotEmpty()) {
                item(key = "dashboard_budget_alert") {
                    DashboardBudgetAlertBanner(
                        alerts = state.activeBudgetAlerts,
                        onClick = onOpenBudgets
                    )
                }
            }

            // Finora Emerald summary; the selected month controls its secondary metrics.
            item(key = "dashboard_balance_hero") {
                DashboardBalanceHero(
                    state = state,
                    hideBalances = hideBalances,
                    onToggleHideBalances = onToggleHideBalances,
                    onOpenReports = onOpenReports
                )
            }

            item(key = "dashboard_daily_cash_flow") {
                DashboardDailyCashFlowChart(
                    selectedYearMonth = state.selectedYearMonth,
                    points = state.dailySpendingPoints,
                    totalIncome = state.monthlyReport.totalIncome,
                    totalExpense = state.monthlyReport.totalExpense,
                    currency = state.currency
                )
            }

            // Compact Quick Actions
            item(key = "dashboard_quick_actions") {
                DashboardQuickActions(
                    onQuickAddTransaction = onQuickAddTransaction,
                    onOpenTransfer = onOpenTransfer
                )
            }

            // Wallet-style account passes
            if (state.accountsWithBalance.isNotEmpty()) {
                item(key = "dashboard_accounts") {
                    DashboardAccountsSection(
                        accounts = state.accountsWithBalance,
                        currency = state.currency,
                        hideBalances = hideBalances,
                        onAccountClick = onAccountClick,
                        onManageAccounts = onOpenBudgets
                    )
                }
            }

            // Grouped recent transactions
            item(key = "dashboard_recent_transactions") {
                DashboardRecentTransactionsSection(
                    transactions = state.recentTransactions,
                    accounts = state.accountsWithBalance,
                    currency = state.currency,
                    hideBalances = hideBalances,
                    onTransactionClick = onTransactionClick,
                    onViewAllTransactions = onViewAllTransactions,
                    onAddTransaction = { onQuickAddTransaction(TransactionType.EXPENSE) }
                )
            }

            // Monthly Budget Goal Card (overall cap + daily safe spend)
            item(key = "dashboard_overall_budget") {
                DashboardOverallBudgetCard(
                    status = state.overallBudgetStatus,
                    warningThresholdPercent = state.budgetWarningThresholdPercent,
                    currency = state.currency,
                    yearMonth = state.selectedYearMonth,
                    onEditClick = onOpenOverallBudgetEditor
                )
            }

            // Savings Goals Card
            item(key = "dashboard_savings_goals") {
                DashboardSavingsGoalsSection(
                    goals = savingsGoals,
                    currency = state.currency,
                    onAddGoal = onAddSavingsGoal,
                    onContributeGoal = onContributeSavingsGoal,
                    onDeleteGoal = onDeleteSavingsGoal
                )
            }

            // Recurring Bills & Subscriptions Overview
            if (hasRecurringBills) {
                item(key = "dashboard_recurring_bills") {
                    DashboardRecurringBillsCard(
                        allTransactions = state.allTransactions,
                        currency = state.currency,
                        onTransactionClick = onTransactionClick
                    )
                }
            }

            // Smart Financial Tools Strip (Debts/Checks, Gold & Assets, Recurring, Split Bill, Categories)
            item(key = "dashboard_financial_tools") {
                DashboardFinancialToolsSection(
                    activeDebtsCount = activeDebtsCount,
                    portfolioTotalValue = portfolioTotalValue,
                    currency = state.currency,
                    hideBalances = hideBalances,
                    onOpenTool = onOpenFinancialTool
                )
            }
        }
    }
}
