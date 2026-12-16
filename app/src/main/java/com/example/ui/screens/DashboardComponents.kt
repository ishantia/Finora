package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccountWithBalance
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.FinoraEmptyState
import com.example.ui.components.FinoraMonthSelector
import com.example.ui.components.FinoraPrimaryButton
import com.example.ui.components.parseHexColor
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.blendOpaque
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.util.localizedName
import com.example.util.localizedLabel
import com.example.viewmodel.FinanceUiState

// =========================================================================
// Dashboard components — Apple Wallet-first overview building blocks.
// Opaque Finora surfaces, emerald/gold identity, RTL-aware and masked.
// =========================================================================

@Composable
internal fun DashboardGreetingHeader(
    state: FinanceUiState.Ready,
    onOpenVisualPieReport: () -> Unit,
    onOpenReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val greetingName = state.userProfile.displayName.takeIf { it.isNotBlank() } ?: strings.defaultUserName
    val savingsPct = formatLocalizedDigits(state.monthlyReport.savingsRatePercent.toString(), language)
    val pctSym = if (language == AppLanguage.FA) "٪" else "%"

    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_finora_logo),
            contentDescription = strings.brandName,
            modifier = Modifier
                .size(40.dp)
                .clip(shapes.compact),
            contentScale = ContentScale.Fit
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "${strings.greetingPrefix} $greetingName",
                style = styles.caption,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = strings.brandName,
                style = styles.title,
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Surface(
            shape = CircleShape,
            color = scheme.primaryContainer,
            contentColor = scheme.onPrimaryContainer,
            tonalElevation = 0.dp
        ) {
            IconButton(
                onClick = onOpenVisualPieReport,
                modifier = Modifier
                    .size(FinoraSpacing.touchTarget)
                    .testTag("dashboard_open_visual_pie_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.PieChart,
                    contentDescription = strings.visualPieTitle,
                    tint = scheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Surface(
            shape = CircleShape,
            color = scheme.tertiaryContainer,
            contentColor = scheme.onTertiaryContainer,
            tonalElevation = 0.dp
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .clickable(role = Role.Button, onClick = onOpenReports)
                    .heightIn(min = 44.dp)
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.TrendingUp,
                    contentDescription = null,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = "${strings.savingsBadgePrefix} $savingsPct$pctSym",
                    style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
internal fun DashboardMonthBar(
    yearMonth: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val isCurrentMonth = yearMonth == PersianCalendarUtils.currentYearMonthKey()

    FinoraMonthSelector(
        monthLabel = PersianCalendarUtils.formatYearMonthTitle(yearMonth),
        onPreviousMonth = onPreviousMonth,
        onNextMonth = onNextMonth,
        previousContentDescription = stringResource(R.string.previous_month_cd),
        nextContentDescription = stringResource(R.string.next_month_cd),
        modifier = modifier,
        onJumpToCurrentMonth = if (isCurrentMonth) null else onJumpToCurrentMonth,
        jumpContentDescription = if (isCurrentMonth) {
            null
        } else if (isEn) {
            "Back to this month"
        } else {
            "برگشت به این ماه"
        },
        previousModifier = Modifier.testTag("month_previous_button"),
        jumpModifier = Modifier.testTag("month_jump_today_button"),
        nextModifier = Modifier.testTag("month_next_button")
    )
}

@Composable
internal fun DashboardBalanceHero(
    state: FinanceUiState.Ready,
    hideBalances: Boolean,
    onToggleHideBalances: () -> Unit,
    onOpenReports: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val layoutDirection = LocalLayoutDirection.current
    val forwardChevron = if (layoutDirection == LayoutDirection.Rtl) {
        Icons.Rounded.ChevronLeft
    } else {
        Icons.Rounded.ChevronRight
    }
    val netText = if (hideBalances) {
        "••••"
    } else if (language == AppLanguage.FA) {
        "تراز ماه: ${PersianCalendarUtils.formatCompactAmount(state.monthlyReport.netBalance)}"
    } else {
        "Net: ${formatLocalizedAmount(state.monthlyReport.netBalance, state.currency, language, includeSign = true)}"
    }
    val tileColor = blendOpaque(over = Color.White, under = financeColors.heroMid, fraction = 0.10f)
    val totalText = formatLocalizedAmount(
        amount = state.totalNetBalance,
        currency = state.currency,
        language = language,
        masked = hideBalances
    )
    val incomeText = formatLocalizedAmount(
        amount = state.monthlyReport.totalIncome,
        currency = state.currency,
        language = language,
        masked = hideBalances
    )
    val expenseText = formatLocalizedAmount(
        amount = state.monthlyReport.totalExpense,
        currency = state.currency,
        language = language,
        masked = hideBalances
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.hero)
            .background(
                Brush.linearGradient(
                    colors = listOf(
                        financeColors.heroStart,
                        financeColors.heroMid,
                        financeColors.heroEnd
                    )
                )
            )
            .border(
                BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shapes.hero
            )
            .clickable(role = Role.Button, onClick = onOpenReports)
            .padding(horizontal = FinoraSpacing.x5, vertical = FinoraSpacing.x4)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.totalBalanceLabel,
                style = styles.subhead,
                color = Color.White.copy(alpha = 0.80f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            IconButton(
                onClick = onToggleHideBalances,
                modifier = Modifier
                    .size(FinoraSpacing.touchTarget)
                    .testTag("dashboard_toggle_privacy_button")
            ) {
                Icon(
                    imageVector = if (hideBalances) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                    contentDescription = if (hideBalances) strings.showBalancesCd else strings.hideBalancesCd,
                    tint = Color.White.copy(alpha = 0.90f),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Text(
            text = totalText,
            style = styles.largeTitle.copy(fontWeight = FontWeight.SemiBold),
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(FinoraSpacing.x4))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(IntrinsicSize.Min),
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            HeroMetricTile(
                label = strings.monthIncomeLabel,
                amountText = incomeText,
                icon = Icons.Rounded.ArrowDownward,
                iconTint = Color(0xFF8CF7B8),
                containerColor = tileColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            HeroMetricTile(
                label = strings.monthExpenseLabel,
                amountText = expenseText,
                icon = Icons.Rounded.ArrowUpward,
                iconTint = Color(0xFFFFB2A8),
                containerColor = tileColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
        }
        Spacer(modifier = Modifier.height(FinoraSpacing.x3))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(financeColors.heroGold)
            )
            Spacer(modifier = Modifier.width(FinoraSpacing.x2))
            Text(
                text = netText,
                style = styles.footnote.copy(fontWeight = FontWeight.SemiBold),
                color = financeColors.heroGold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = forwardChevron,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.72f),
                modifier = Modifier.size(FinoraSpacing.iconSize)
            )
        }
    }
}

@Composable
private fun HeroMetricTile(
    label: String,
    amountText: String,
    icon: ImageVector,
    iconTint: Color,
    containerColor: Color,
    modifier: Modifier = Modifier
) {
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    Surface(
        modifier = modifier,
        shape = shapes.control,
        color = containerColor,
        contentColor = Color.White,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinoraSpacing.x3, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x1)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = iconTint,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = label,
                    style = styles.caption,
                    color = Color.White.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = amountText,
                style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun DashboardBudgetAlertBanner(
    alerts: List<BudgetAlertItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return
    val financeColors = LocalFinanceColors.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val layoutDirection = LocalLayoutDirection.current
    val primaryAlert = alerts.firstOrNull { it.severity == BudgetAlertSeverity.EXCEEDED } ?: alerts.first()
    val isExceeded = primaryAlert.severity == BudgetAlertSeverity.EXCEEDED
    val accent = if (isExceeded) financeColors.expense else financeColors.warning
    val containerColor = blendOpaque(
        over = accent,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.22f else 0.10f
    )
    val iconContainer = blendOpaque(over = accent, under = containerColor, fraction = 0.18f)
    val forwardChevron = if (layoutDirection == LayoutDirection.Rtl) {
        Icons.Rounded.ChevronLeft
    } else {
        Icons.Rounded.ChevronRight
    }
    val extraCount = alerts.size - 1
    val extraLabel = if (language == AppLanguage.FA) {
        "+${PersianCalendarUtils.toPersianDigits(extraCount.toString())} هشدار"
    } else {
        "+$extraCount more"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("budget_alert_banner"),
        shape = shapes.card,
        color = containerColor,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinoraSpacing.x3, vertical = FinoraSpacing.x3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isExceeded) Icons.Rounded.ReportProblem else Icons.Rounded.NotificationsActive,
                    contentDescription = primaryAlert.title,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(FinoraSpacing.x3))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
                ) {
                    Text(
                        text = primaryAlert.title,
                        style = styles.rowTitle,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (extraCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = iconContainer,
                            tonalElevation = 0.dp
                        ) {
                            Text(
                                text = extraLabel,
                                style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                                color = accent,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(
                    text = primaryAlert.message,
                    style = styles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(FinoraSpacing.x1))
            Icon(
                imageVector = forwardChevron,
                contentDescription = null,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.size(FinoraSpacing.iconSize)
            )
        }
    }
}

@Composable
internal fun DashboardQuickActions(
    onQuickAddTransaction: (TransactionType) -> Unit,
    onOpenTransfer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val financeColors = LocalFinanceColors.current
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
    ) {
        DashboardQuickAction(
            label = strings.addExpense,
            icon = Icons.Rounded.Remove,
            accent = financeColors.expense,
            onClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
            modifier = Modifier
                .weight(1f)
                .testTag("quick_add_expense_button")
        )
        DashboardQuickAction(
            label = strings.addIncome,
            icon = Icons.Rounded.Add,
            accent = financeColors.income,
            onClick = { onQuickAddTransaction(TransactionType.INCOME) },
            modifier = Modifier
                .weight(1f)
                .testTag("quick_add_income_button")
        )
        DashboardQuickAction(
            label = strings.transferAction,
            icon = Icons.Rounded.SwapHoriz,
            accent = scheme.primary,
            onClick = onOpenTransfer,
            modifier = Modifier
                .weight(1f)
                .testTag("quick_transfer_button")
        )
    }
}

@Composable
private fun DashboardQuickAction(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val container = blendOpaque(
        over = accent,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.20f else 0.10f
    )

    Surface(
        modifier = modifier
            .heightIn(min = 56.dp)
            .clip(shapes.control)
            .clickable(role = Role.Button, onClick = onClick),
        shape = shapes.control,
        color = container,
        contentColor = scheme.onSurface,
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinoraSpacing.x2, vertical = FinoraSpacing.x2),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(20.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun DashboardSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null
) {
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = FinoraSpacing.touchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
    ) {
        Text(
            text = title,
            style = styles.headline,
            color = scheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .weight(1f)
                .semantics { heading() }
        )
        if (actionLabel != null && onAction != null) {
            TextButton(
                onClick = onAction,
                modifier = Modifier.heightIn(min = FinoraSpacing.touchTarget),
                contentPadding = PaddingValues(horizontal = FinoraSpacing.x2, vertical = 0.dp)
            ) {
                Text(
                    text = actionLabel,
                    style = styles.subhead,
                    fontWeight = FontWeight.SemiBold,
                    color = scheme.primary,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

// ---- Wallet-style account passes -----------------------------------------

@Composable
internal fun DashboardAccountsSection(
    accounts: List<AccountWithBalance>,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onAccountClick: (FinanceAccount) -> Unit,
    onManageAccounts: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (accounts.isEmpty()) return
    val strings = LocalAppStrings.current
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
    ) {
        DashboardSectionHeader(
            title = strings.accountsSection,
            actionLabel = if (isEn) "Manage" else "مدیریت",
            onAction = onManageAccounts
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            items(accounts, key = { it.account.id }) { item ->
                AccountWalletPass(
                    item = item,
                    currency = currency,
                    hideBalances = hideBalances,
                    onClick = { onAccountClick(item.account) }
                )
            }
        }
    }
}

@Composable
private fun AccountWalletPass(
    item: AccountWithBalance,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val language = LocalAppLanguage.current
    val accent = parseHexColor(item.account.colorHex, MaterialTheme.colorScheme.primary)
    val startColor = blendOpaque(
        over = accent,
        under = financeColors.heroStart,
        fraction = 0.46f
    )
    val endColor = blendOpaque(
        over = accent,
        under = financeColors.heroStart,
        fraction = 0.24f
    )
    val onPass = readableOnPass(startColor, endColor)
    val secondaryOnPass = blendOpaque(over = onPass, under = startColor, fraction = 0.78f)
    val chipColor = blendOpaque(over = onPass, under = startColor, fraction = 0.14f)
    val rimColor = blendOpaque(over = onPass, under = startColor, fraction = 0.18f)
    val accountType = item.account.parsedType()
    val balanceText = formatLocalizedAmount(
        amount = item.currentBalance,
        currency = currency,
        language = language,
        masked = hideBalances
    )

    Column(
        modifier = modifier
            .width(264.dp)
            .heightIn(min = 150.dp)
            .clip(shapes.card)
            .background(Brush.linearGradient(colors = listOf(startColor, endColor)))
            .border(BorderStroke(1.dp, rimColor), shapes.card)
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("dashboard_account_card_${item.account.id}")
            .padding(FinoraSpacing.x4),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(shapes.compact)
                    .background(chipColor),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = accountType.icon,
                    contentDescription = null,
                    tint = onPass,
                    modifier = Modifier.size(FinoraSpacing.iconSize)
                )
            }
            Text(
                text = accountType.localizedLabel(language),
                style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                color = secondaryOnPass,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(modifier = Modifier.height(FinoraSpacing.x4))
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = item.account.name,
                style = styles.headline,
                color = onPass,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = balanceText,
                style = styles.title.copy(fontWeight = FontWeight.SemiBold),
                color = onPass,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun readableOnPass(start: Color, end: Color): Color {
    val white = Color.White
    val ink = Color(0xFF07110C)
    val whiteContrast = minOf(
        contrastRatio(white.luminance(), start.luminance()),
        contrastRatio(white.luminance(), end.luminance())
    )
    val inkContrast = minOf(
        contrastRatio(ink.luminance(), start.luminance()),
        contrastRatio(ink.luminance(), end.luminance())
    )
    return if (inkContrast > whiteContrast) ink else white
}

private fun contrastRatio(first: Float, second: Float): Float {
    val lighter = maxOf(first, second)
    val darker = minOf(first, second)
    return (lighter + 0.05f) / (darker + 0.05f)
}

// ---- Grouped recent transactions -----------------------------------------

@Composable
internal fun DashboardRecentTransactionsSection(
    transactions: List<FinanceTransaction>,
    accounts: List<AccountWithBalance>,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onTransactionClick: (FinanceTransaction) -> Unit,
    onViewAllTransactions: () -> Unit,
    onAddTransaction: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val scheme = MaterialTheme.colorScheme
    val accountById = remember(accounts) { accounts.associate { it.account.id to it.account } }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
    ) {
        DashboardSectionHeader(
            title = strings.recentTransactionsSection,
            actionLabel = strings.viewAll,
            onAction = onViewAllTransactions
        )
        if (transactions.isEmpty()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.card,
                color = surfaces.card,
                contentColor = scheme.onSurface,
                tonalElevation = 0.dp
            ) {
                FinoraEmptyState(
                    title = stringResource(R.string.no_transactions_title),
                    message = stringResource(R.string.no_transactions_subtitle),
                    icon = Icons.Rounded.ReceiptLong,
                    modifier = Modifier.fillMaxWidth(),
                    action = {
                        FinoraPrimaryButton(
                            text = stringResource(R.string.add_transaction),
                            onClick = onAddTransaction,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_state_cta_button")
                        )
                    }
                )
            }
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.grouped,
                color = surfaces.card,
                contentColor = scheme.onSurface,
                tonalElevation = 0.dp
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    transactions.forEachIndexed { index, transaction ->
                        DashboardTransactionRow(
                            transaction = transaction,
                            account = accountById[transaction.accountId],
                            currency = currency,
                            hideBalances = hideBalances,
                            onClick = { onTransactionClick(transaction) }
                        )
                        if (index < transactions.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(
                                    start = 68.dp,
                                    end = FinoraSpacing.gutter
                                ),
                                thickness = FinoraSpacing.hairline,
                                color = surfaces.hairline
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardTransactionRow(
    transaction: FinanceTransaction,
    account: FinanceAccount?,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = CategoryCatalog.byId(transaction.categoryId)
    val financeColors = LocalFinanceColors.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val isIncome = transaction.parsedType() == TransactionType.INCOME
    val amountColor = if (isIncome) financeColors.income else financeColors.expense
    val signedAmount = if (isIncome) transaction.amount else -transaction.amount
    val amountText = formatLocalizedAmount(
        amount = signedAmount,
        currency = currency,
        language = language,
        includeSign = true,
        masked = hideBalances
    )
    val dateText = PersianCalendarUtils.epochMillisToJalali(transaction.dateEpochMillis).formatShort()
    val subtitle = buildString {
        append(category.localizedName(language))
        if (account != null) {
            append(" • ")
            append(account.name)
        }
        append(" • ")
        append(dateText)
    }
    val iconContainer = blendOpaque(
        over = category.color,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.22f else 0.14f
    )

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .testTag("transaction_item_${transaction.id}")
            .heightIn(min = 64.dp)
            .padding(horizontal = FinoraSpacing.gutter, vertical = FinoraSpacing.x3),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(shapes.compact)
                .background(iconContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = category.icon,
                contentDescription = null,
                tint = category.color,
                modifier = Modifier.size(20.dp)
            )
        }
        Spacer(modifier = Modifier.width(FinoraSpacing.x3))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = transaction.title,
                    style = styles.rowTitle,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (transaction.recurring) {
                    Surface(
                        shape = CircleShape,
                        color = scheme.tertiaryContainer,
                        contentColor = scheme.onTertiaryContainer,
                        tonalElevation = 0.dp
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.recurring_label),
                            tint = scheme.onTertiaryContainer,
                            modifier = Modifier
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                                .size(12.dp)
                        )
                    }
                }
            }
            Text(
                text = subtitle,
                style = styles.footnote,
                color = scheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(FinoraSpacing.x2))
        Text(
            text = amountText,
            style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
            color = amountColor,
            maxLines = 1,
            softWrap = false
        )
    }
}
