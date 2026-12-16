package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavingsGoal
import com.example.model.AccountWithBalance
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.OverallBudgetGoalCard
import com.example.ui.components.RecurringBillsSummaryCard
import com.example.ui.components.SavingsGoalsSectionCard
import com.example.ui.components.TransactionItemRow
import com.example.ui.components.parseHexColor
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.LocalHideBalances
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.util.localizedLabel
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
    val accountMap = state.accountsWithBalance.associateBy { it.account.id }
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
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
            item {
                DashboardGreetingHeader(
                    state = state,
                    onOpenVisualPieReport = onOpenVisualPieReport,
                    onOpenReports = onOpenReports
                )
            }

            item {
                DashboardMonthBar(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrentMonth = onJumpToCurrentMonth
                )
            }

            // Finora Obsidian-Emerald & Gold balance hero (Wallet-style top pass)
            item {
                DashboardBalanceHero(
                    state = state,
                    hideBalances = hideBalances,
                    onToggleHideBalances = onToggleHideBalances,
                    onOpenReports = onOpenReports
                )
            }

            // Active Budget Alert Banner (approaching or exceeded cap)
            if (state.activeBudgetAlerts.isNotEmpty()) {
                item {
                    DashboardBudgetAlertBanner(
                        alerts = state.activeBudgetAlerts,
                        onClick = onOpenBudgets
                    )
                }
            }

            // Compact Quick Actions
            item {
                DashboardQuickActions(
                    onQuickAddTransaction = onQuickAddTransaction,
                    onOpenTransfer = onOpenTransfer
                )
            }

            // Smart Financial Tools Strip (Debts/Checks, Gold & Assets, Recurring, Split Bill, Categories)
            item {
                FinancialToolsQuickStrip(
                    activeDebtsCount = activeDebtsCount,
                    portfolioTotalValue = portfolioTotalValue,
                    currency = state.currency,
                    hideBalances = hideBalances,
                    onOpenTool = onOpenFinancialTool
                )
            }

            // Accounts Carousel
            if (state.accountsWithBalance.isNotEmpty()) {
                item {
                    SectionHeaderRow(
                        title = strings.accountsSection,
                        actionLabel = if (language == AppLanguage.EN) "Manage" else "مدیریت",
                        onAction = onOpenBudgets
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(state.accountsWithBalance, key = { it.account.id }) { item ->
                            AccountCompactCard(
                                item = item,
                                currency = state.currency,
                                hideBalances = hideBalances,
                                onClick = { onAccountClick(item.account) }
                            )
                        }
                    }
                }
            }

            // Monthly Budget Goal Card (overall cap + daily safe spend)
            item {
                OverallBudgetGoalCard(
                    status = state.overallBudgetStatus,
                    warningThresholdPercent = state.budgetWarningThresholdPercent,
                    currency = state.currency,
                    yearMonth = state.selectedYearMonth,
                    onEditClick = onOpenOverallBudgetEditor
                )
            }

            // Savings Goals Card
            item {
                SavingsGoalsSectionCard(
                    goals = savingsGoals,
                    currency = state.currency,
                    onAddGoal = onAddSavingsGoal,
                    onContributeGoal = onContributeSavingsGoal,
                    onDeleteGoal = onDeleteSavingsGoal
                )
            }

            // Recurring Bills & Subscriptions Overview
            item {
                RecurringBillsSummaryCard(
                    allTransactions = state.allTransactions,
                    currency = state.currency,
                    onTransactionClick = onTransactionClick
                )
            }

            // Recent Transactions
            item {
                SectionHeaderRow(
                    title = strings.recentTransactionsSection,
                    actionLabel = strings.viewAll,
                    onAction = onViewAllTransactions
                )
            }

            if (state.recentTransactions.isEmpty()) {
                item {
                    EmptyLedgerCard(
                        title = stringResource(R.string.no_transactions_title),
                        subtitle = stringResource(R.string.no_transactions_subtitle),
                        ctaLabel = stringResource(R.string.add_transaction),
                        onCtaClick = { onQuickAddTransaction(TransactionType.EXPENSE) }
                    )
                }
            } else {
                items(state.recentTransactions, key = { it.id }) { tx ->
                    TransactionItemRow(
                        transaction = tx,
                        account = accountMap[tx.accountId]?.account,
                        currency = state.currency,
                        onClick = { onTransactionClick(tx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun AccountCompactCard(
    item: AccountWithBalance,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onClick: () -> Unit
) {
    val accent = parseHexColor(item.account.colorHex)
    val language = LocalAppLanguage.current
    Surface(
        modifier = Modifier
            .width(172.dp)
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.account.parsedType().icon,
                        contentDescription = item.account.name,
                        tint = accent,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Text(
                    text = item.account.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = formatLocalizedAmount(
                    amount = item.currentBalance,
                    currency = currency,
                    language = language,
                    masked = hideBalances
                ),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = item.account.parsedType().localizedLabel(language),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SectionHeaderRow(
    title: String,
    actionLabel: String,
    onAction: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        TextButton(onClick = onAction) {
            Text(text = actionLabel, fontWeight = FontWeight.SemiBold)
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
