package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SavingsGoal
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.OverallBudgetGoalCard
import com.example.ui.components.RecurringBillsSummaryCard
import com.example.ui.components.SavingsGoalsSectionCard
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalHideBalances
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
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

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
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

            // Finora Obsidian-Emerald & Gold balance hero (Wallet-style top pass)
            item(key = "dashboard_balance_hero") {
                DashboardBalanceHero(
                    state = state,
                    hideBalances = hideBalances,
                    onToggleHideBalances = onToggleHideBalances,
                    onOpenReports = onOpenReports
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
                OverallBudgetGoalCard(
                    status = state.overallBudgetStatus,
                    warningThresholdPercent = state.budgetWarningThresholdPercent,
                    currency = state.currency,
                    yearMonth = state.selectedYearMonth,
                    onEditClick = onOpenOverallBudgetEditor
                )
            }

            // Savings Goals Card
            item(key = "dashboard_savings_goals") {
                SavingsGoalsSectionCard(
                    goals = savingsGoals,
                    currency = state.currency,
                    onAddGoal = onAddSavingsGoal,
                    onContributeGoal = onContributeSavingsGoal,
                    onDeleteGoal = onDeleteSavingsGoal
                )
            }

            // Recurring Bills & Subscriptions Overview
            item(key = "dashboard_recurring_bills") {
                RecurringBillsSummaryCard(
                    allTransactions = state.allTransactions,
                    currency = state.currency,
                    onTransactionClick = onTransactionClick
                )
            }

            // Smart Financial Tools Strip (Debts/Checks, Gold & Assets, Recurring, Split Bill, Categories)
            item(key = "dashboard_financial_tools") {
                FinancialToolsQuickStrip(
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

@Composable
private fun FinancialToolsQuickStrip(
    activeDebtsCount: Int,
    portfolioTotalValue: Long,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onOpenTool: (FinancialToolTab) -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = if (isEn) "Smart Financial Tools" else "ابزارهای پیشرفته مالی",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            items(FinancialToolTab.entries, key = { it.key }) { tab ->
                val subtitle = when (tab) {
                    FinancialToolTab.DEBTS -> if (activeDebtsCount > 0) {
                        val c = formatLocalizedDigits(activeDebtsCount.toString(), language)
                        if (isEn) "$c active" else "$c مورد فعال"
                    } else {
                        if (isEn) "Loans & checks" else "قسط، چک، بدهی"
                    }
                    FinancialToolTab.ASSETS -> if (portfolioTotalValue > 0L) {
                        if (hideBalances) "••••" else formatLocalizedAmount(portfolioTotalValue, currency, language)
                    } else {
                        if (isEn) "Gold, FX, crypto" else "طلا، سکه، ارز"
                    }
                    FinancialToolTab.RECURRING -> if (isEn) "Auto monthly" else "ثبت خودکار ماهانه"
                    FinancialToolTab.SPLIT_BILL -> if (isEn) "Group trips" else "حساب دُنگ گروهی"
                    FinancialToolTab.CATEGORIES -> if (isEn) "Custom icons" else "دسته و آیکون دلخواه"
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .width(142.dp)
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onOpenTool(tab) }
                        .testTag("dashboard_tool_card_${tab.key}")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isEn) tab.labelEn else tab.labelFa,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
