package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ai.AiAdviceUiState
import com.example.data.SavingsGoal
import com.example.model.AccountWithBalance
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.example.ui.components.AiDailyCoachCard
import com.example.ui.components.BudgetAlertBannerCard
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.GoogleSignInUpgradeBanner
import com.example.ui.components.JalaliMonthSelector
import com.example.ui.components.OverallBudgetGoalCard
import com.example.ui.components.RecurringBillsSummaryCard
import com.example.ui.components.SavingsGoalsSectionCard
import com.example.ui.components.TransactionItemRow
import com.example.ui.components.parseHexColor
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.LocalHideBalances
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.util.localizedLabel
import com.example.viewmodel.FinanceUiState

@Composable
fun DashboardScreen(
    state: FinanceUiState.Ready,
    isGuestMode: Boolean,
    isConnectingGoogle: Boolean,
    userEmail: String?,
    aiAdviceState: AiAdviceUiState,
    savingsGoals: List<SavingsGoal>,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onRefreshAiAdvice: () -> Unit,
    onOpenAskAiSheet: () -> Unit,
    onPromptSignInForAi: () -> Unit,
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
    val financeColors = LocalFinanceColors.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val hideBalances = LocalHideBalances.current
    var showGoogleUpgradeBanner by rememberSaveable(isGuestMode) { mutableStateOf(true) }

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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.ic_finora_logo),
                            contentDescription = strings.brandName,
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp)),
                            contentScale = ContentScale.Fit
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            val greetingName = state.userProfile.displayName.takeIf { it.isNotBlank() } ?: strings.defaultUserName
                            Text(
                                text = "${strings.greetingPrefix} $greetingName",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = strings.brandName,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(48.dp)
                        ) {
                            IconButton(
                                onClick = onOpenVisualPieReport,
                                modifier = Modifier.testTag("dashboard_open_visual_pie_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PieChart,
                                    contentDescription = strings.visualPieTitle,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Surface(
                            shape = MaterialTheme.shapes.small,
                            color = MaterialTheme.colorScheme.tertiaryContainer,
                            modifier = Modifier
                                .clip(MaterialTheme.shapes.small)
                                .clickable(onClick = onOpenReports)
                        ) {
                            val savingsPct = formatLocalizedDigits(
                                state.monthlyReport.savingsRatePercent.toString(),
                                language
                            )
                            val pctSymbol = if (language == AppLanguage.FA) "٪" else "%"
                            Text(
                                text = "${strings.savingsBadgePrefix} $savingsPct$pctSymbol",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }

            item {
                JalaliMonthSelector(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrentMonth = onJumpToCurrentMonth
                )
            }

            // Finora Obsidian-Emerald & Gold Balance Hero Card (adapts to selected theme palette)
            item {
                BalanceHeroCard(
                    state = state,
                    hideBalances = hideBalances,
                    onToggleHideBalances = onToggleHideBalances,
                    onOpenReports = onOpenReports
                )
            }

            // Offer Google Sign-In for Guest users (cloud backup, sync, AI Coach)
            if (isGuestMode && showGoogleUpgradeBanner) {
                item {
                    GoogleSignInUpgradeBanner(
                        isSigningIn = isConnectingGoogle,
                        onConnectGoogleClick = onPromptSignInForAi,
                        onDismiss = { showGoogleUpgradeBanner = false }
                    )
                }
            }

            // Active Budget Alert Banner (approaching or exceeded cap)
            if (state.activeBudgetAlerts.isNotEmpty()) {
                item {
                    BudgetAlertBannerCard(
                        alerts = state.activeBudgetAlerts,
                        onClick = onOpenBudgets
                    )
                }
            }

            // Quick Action Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    QuickActionTile(
                        label = strings.addExpense,
                        icon = Icons.Rounded.Remove,
                        accentColor = financeColors.expense,
                        onClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_expense_button")
                    )
                    QuickActionTile(
                        label = strings.addIncome,
                        icon = Icons.Rounded.Add,
                        accentColor = financeColors.income,
                        onClick = { onQuickAddTransaction(TransactionType.INCOME) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_add_income_button")
                    )
                    QuickActionTile(
                        label = strings.transferAction,
                        icon = Icons.Rounded.SwapHoriz,
                        accentColor = MaterialTheme.colorScheme.primary,
                        onClick = onOpenTransfer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("quick_transfer_button")
                    )
                }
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

            // Daily AI Financial Coach Card
            item {
                AiDailyCoachCard(
                    adviceState = aiAdviceState,
                    isGuestMode = isGuestMode,
                    userEmail = userEmail,
                    onGenerateOrRefresh = onRefreshAiAdvice,
                    onOpenAskAiSheet = onOpenAskAiSheet,
                    onPromptSignIn = onPromptSignInForAi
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
private fun BalanceHeroCard(
    state: FinanceUiState.Ready,
    hideBalances: Boolean,
    onToggleHideBalances: () -> Unit,
    onOpenReports: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.extraLarge)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        financeColors.heroStart,
                        financeColors.heroMid,
                        financeColors.heroEnd
                    )
                )
            )
            .clickable(onClick = onOpenReports)
            .padding(20.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = strings.totalBalanceLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White.copy(alpha = 0.84f)
                    )
                    IconButton(
                        onClick = onToggleHideBalances,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("dashboard_toggle_privacy_button")
                    ) {
                        Icon(
                            imageVector = if (hideBalances) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                            contentDescription = if (hideBalances) strings.showBalancesCd else strings.hideBalancesCd,
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = financeColors.heroGold.copy(alpha = 0.22f)
                ) {
                    val netText = if (hideBalances) {
                        "••••"
                    } else if (language == AppLanguage.FA) {
                        "تراز ماه: ${PersianCalendarUtils.formatCompactAmount(state.monthlyReport.netBalance)}"
                    } else {
                        "Net: ${formatLocalizedAmount(state.monthlyReport.netBalance, state.currency, language, includeSign = true)}"
                    }
                    Text(
                        text = netText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = financeColors.heroGold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = formatLocalizedAmount(
                    amount = state.totalNetBalance,
                    currency = state.currency,
                    language = language,
                    masked = hideBalances
                ),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )

            Spacer(modifier = Modifier.height(18.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                HeroFlowPill(
                    label = strings.monthIncomeLabel,
                    amountText = formatLocalizedAmount(
                        amount = state.monthlyReport.totalIncome,
                        currency = state.currency,
                        language = language,
                        masked = hideBalances
                    ),
                    icon = Icons.Rounded.ArrowDownward,
                    iconBg = Color(0xFF2CE584).copy(alpha = 0.24f),
                    iconTint = Color(0xFF8CF7B8),
                    modifier = Modifier.weight(1f)
                )
                HeroFlowPill(
                    label = strings.monthExpenseLabel,
                    amountText = formatLocalizedAmount(
                        amount = state.monthlyReport.totalExpense,
                        currency = state.currency,
                        language = language,
                        masked = hideBalances
                    ),
                    icon = Icons.Rounded.ArrowUpward,
                    iconBg = Color(0xFFFF7A6B).copy(alpha = 0.24f),
                    iconTint = Color(0xFFFFB2A8),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun HeroFlowPill(
    label: String,
    amountText: String,
    icon: ImageVector,
    iconBg: Color,
    iconTint: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        color = Color.White.copy(alpha = 0.12f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(iconBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = iconTint,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.78f)
                )
                Text(
                    text = amountText,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accentColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .heightIn(min = 64.dp)
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accentColor,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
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
