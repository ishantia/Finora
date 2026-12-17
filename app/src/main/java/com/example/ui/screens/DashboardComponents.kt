package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavingsGoal
import com.example.model.AccountWithBalance
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.OverallBudgetStatus
import com.example.model.TransactionType
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.FinoraEmptyState
import com.example.ui.components.FinoraMonthSelector
import com.example.ui.components.FinoraStatusBadge
import com.example.ui.components.FinoraStatusTone
import com.example.ui.components.parseHexColor
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.blendOpaque
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.LocalHideBalances
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.util.localizedName
import com.example.util.localizedLabel
import com.example.viewmodel.FinanceUiState
import kotlin.math.abs

// =========================================================================
// Dashboard components — Apple Wallet-first overview building blocks.
// Opaque Finora surfaces, emerald/gold identity, RTL-aware and masked.
// =========================================================================

// ---- Dashboard interaction grammar --------------------------------------
// Restrained pressed-state feedback (no Material ripple) and shared icon
// button/action primitives used across every dashboard section.

@Composable
private fun Modifier.dashboardClickable(
    onClick: () -> Unit,
    enabled: Boolean = true,
    role: Role? = Role.Button
): Modifier {
    val surfaces = FinoraTheme.surfaces
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val overlay = if (surfaces.isDark) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color.Black.copy(alpha = 0.06f)
    }
    return this
        .clickable(
            interactionSource = interactionSource,
            indication = null,
            enabled = enabled,
            role = role,
            onClick = onClick
        )
        .drawWithContent {
            drawContent()
            if (pressed) {
                drawRect(color = overlay)
            }
        }
}

@Composable
private fun DashboardIconButton(
    icon: ImageVector,
    contentDescription: String?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    iconSize: Dp = FinoraSpacing.iconSize
) {
    Box(
        modifier = modifier
            .size(FinoraSpacing.touchTarget)
            .clip(CircleShape)
            .dashboardClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

@Composable
private fun DashboardTextAction(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = modifier
            .heightIn(min = FinoraSpacing.touchTarget)
            .clip(shapes.control)
            .dashboardClickable(onClick = onClick)
            .padding(horizontal = FinoraSpacing.x2),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
            color = scheme.primary,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DashboardActionButton(
    text: String,
    onClick: () -> Unit,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    leadingIcon: (@Composable () -> Unit)? = null
) {
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    Row(
        modifier = modifier
            .heightIn(min = FinoraSpacing.touchTarget)
            .clip(shapes.control)
            .background(containerColor)
            .dashboardClickable(onClick = onClick)
            .padding(horizontal = FinoraSpacing.x5, vertical = FinoraSpacing.x3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        if (leadingIcon != null) {
            CompositionLocalProvider(LocalContentColor provides contentColor) {
                leadingIcon()
            }
            Spacer(modifier = Modifier.width(FinoraSpacing.x2))
        }
        Text(
            text = text,
            style = styles.button,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private val PERSIAN_MONTH_NAMES_EN = listOf(
    "Farvardin", "Ordibehesht", "Khordad",
    "Tir", "Mordad", "Shahrivar",
    "Mehr", "Aban", "Azar",
    "Dey", "Bahman", "Esfand"
)

private fun localizedYearMonthTitle(yearMonth: String, language: AppLanguage): String {
    if (language != AppLanguage.EN) return PersianCalendarUtils.formatYearMonthTitle(yearMonth)
    val parts = yearMonth.split("-")
    if (parts.size != 2) return yearMonth
    val year = parts[0].toIntOrNull() ?: return yearMonth
    val month = parts[1].toIntOrNull() ?: return yearMonth
    val monthName = PERSIAN_MONTH_NAMES_EN.getOrElse(month - 1) { PERSIAN_MONTH_NAMES_EN[0] }
    return "$monthName $year"
}

private fun localizedShortJalaliDate(epochMillis: Long, language: AppLanguage): String {
    val date = PersianCalendarUtils.epochMillisToJalali(epochMillis)
    if (language != AppLanguage.EN) return date.formatShort()
    val monthName = PERSIAN_MONTH_NAMES_EN.getOrElse(date.month - 1) { PERSIAN_MONTH_NAMES_EN[0] }
    return "${date.day} $monthName"
}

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
            DashboardIconButton(
                icon = Icons.Outlined.PieChart,
                contentDescription = strings.visualPieTitle,
                onClick = onOpenVisualPieReport,
                tint = scheme.primary,
                iconSize = 22.dp,
                modifier = Modifier.testTag("dashboard_open_visual_pie_button")
            )
        }
        Row(
            modifier = Modifier
                .clip(CircleShape)
                .background(scheme.tertiaryContainer)
                .dashboardClickable(onClick = onOpenReports)
                .heightIn(min = 44.dp)
                .padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.TrendingUp,
                contentDescription = null,
                tint = scheme.onTertiaryContainer,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "${strings.savingsBadgePrefix} $savingsPct$pctSym",
                style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                color = scheme.onTertiaryContainer,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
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
        monthLabel = localizedYearMonthTitle(yearMonth, language),
        onPreviousMonth = onPreviousMonth,
        onNextMonth = onNextMonth,
        previousContentDescription = if (isEn) "Previous month" else "ماه قبل",
        nextContentDescription = if (isEn) "Next month" else "ماه بعد",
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
        Icons.Outlined.ChevronLeft
    } else {
        Icons.Outlined.ChevronRight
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
            .dashboardClickable(onClick = onOpenReports)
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
            DashboardIconButton(
                icon = if (hideBalances) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                contentDescription = if (hideBalances) strings.showBalancesCd else strings.hideBalancesCd,
                onClick = onToggleHideBalances,
                tint = Color.White.copy(alpha = 0.90f),
                modifier = Modifier.testTag("dashboard_toggle_privacy_button")
            )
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
                icon = Icons.Outlined.ArrowDownward,
                iconTint = Color(0xFF8CF7B8),
                containerColor = tileColor,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            )
            HeroMetricTile(
                label = strings.monthExpenseLabel,
                amountText = expenseText,
                icon = Icons.Outlined.ArrowUpward,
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
                    maxLines = 2,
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
        Icons.Outlined.ChevronLeft
    } else {
        Icons.Outlined.ChevronRight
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
            .dashboardClickable(onClick = onClick)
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
                    imageVector = if (isExceeded) Icons.Outlined.ReportProblem else Icons.Outlined.NotificationsActive,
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
                        maxLines = 2,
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
                    maxLines = 3,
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
            icon = Icons.Outlined.Remove,
            accent = financeColors.expense,
            onClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
            modifier = Modifier
                .weight(1f)
                .testTag("quick_add_expense_button")
        )
        DashboardQuickAction(
            label = strings.addIncome,
            icon = Icons.Outlined.Add,
            accent = financeColors.income,
            onClick = { onQuickAddTransaction(TransactionType.INCOME) },
            modifier = Modifier
                .weight(1f)
                .testTag("quick_add_income_button")
        )
        DashboardQuickAction(
            label = strings.transferAction,
            icon = Icons.Outlined.SwapHoriz,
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
            .dashboardClickable(onClick = onClick),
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
            DashboardTextAction(
                text = actionLabel,
                onClick = onAction
            )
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
            .dashboardClickable(onClick = onClick)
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
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val emptyTitle = if (isEn) "No transactions yet" else "هنوز تراکنشی ثبت نشده است"
    val emptyMessage = if (isEn) {
        "Add your first income or expense to build your charts and monthly report."
    } else {
        "اولین درآمد یا هزینه خود را ثبت کنید تا نمودارها و گزارش ماهانه شما ساخته شود."
    }
    val emptyAction = if (isEn) "Add transaction" else "ثبت تراکنش"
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
                    title = emptyTitle,
                    message = emptyMessage,
                    icon = Icons.Outlined.ReceiptLong,
                    modifier = Modifier.fillMaxWidth(),
                    action = {
                        DashboardActionButton(
                            text = emptyAction,
                            onClick = onAddTransaction,
                            containerColor = scheme.primary,
                            contentColor = scheme.onPrimary,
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
    val isEn = language == AppLanguage.EN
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
    val dateText = localizedShortJalaliDate(transaction.dateEpochMillis, language)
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
    // At large font scales the inline amount squeezes the title/subtitle column,
    // so the amount moves below the text instead of truncating labels.
    val stackAmount = LocalDensity.current.fontScale >= 1.2f

    Row(
        modifier = modifier
            .fillMaxWidth()
            .dashboardClickable(onClick = onClick)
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
                    maxLines = if (stackAmount) 2 else 1,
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
                            imageVector = Icons.Outlined.Repeat,
                            contentDescription = if (isEn) "Recurring monthly transaction" else "تراکنش تکراری ماهانه",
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
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (stackAmount) {
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = amountText,
                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = amountColor,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
        if (!stackAmount) {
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
}

// ---- Monthly overall budget card ---------------------------------------

@Composable
internal fun DashboardOverallBudgetCard(
    status: OverallBudgetStatus,
    warningThresholdPercent: Int,
    currency: CurrencyUnit,
    yearMonth: String,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val hideBalances = LocalHideBalances.current
    val isEn = language == AppLanguage.EN
    val monthTitle = localizedYearMonthTitle(yearMonth, language)
    val budgetTitle = if (isEn) "Monthly Budget Cap" else "سقف کل بودجه ماهانه"
    val budget = status.budget

    if (budget == null) {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .testTag("overall_budget_empty_card"),
            shape = shapes.card,
            color = surfaces.card,
            contentColor = scheme.onSurface,
            border = BorderStroke(1.dp, surfaces.hairline),
            tonalElevation = 0.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(FinoraSpacing.x4),
                verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(shapes.compact)
                            .background(
                                blendOpaque(
                                    over = scheme.primary,
                                    under = surfaces.card,
                                    fraction = if (surfaces.isDark) 0.24f else 0.10f
                                )
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.TrackChanges,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(FinoraSpacing.iconSize)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = budgetTitle,
                            style = styles.headline,
                            color = scheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isEn) {
                                "Set a monthly spending cap for $monthTitle and get alerted before you reach it."
                            } else {
                                "برای هزینه‌های $monthTitle سقف تعیین کنید تا هنگام نزدیک شدن به آن هشدار بگیرید."
                            },
                            style = styles.footnote,
                            color = scheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                DashboardActionButton(
                    text = if (isEn) "Set Monthly Budget" else "تعیین سقف بودجه ماهانه",
                    onClick = onEditClick,
                    containerColor = surfaces.grouped,
                    contentColor = scheme.onSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("set_overall_budget_button"),
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Outlined.Flag,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                )
            }
        }
        return
    }

    val statusColor = when (status.severity) {
        BudgetAlertSeverity.EXCEEDED -> financeColors.expense
        BudgetAlertSeverity.WARNING -> financeColors.warning
        BudgetAlertSeverity.SAFE -> financeColors.income
    }
    val statusTone = when (status.severity) {
        BudgetAlertSeverity.EXCEEDED -> FinoraStatusTone.NEGATIVE
        BudgetAlertSeverity.WARNING -> FinoraStatusTone.WARNING
        BudgetAlertSeverity.SAFE -> FinoraStatusTone.POSITIVE
    }
    val statusText = when (status.severity) {
        BudgetAlertSeverity.EXCEEDED -> if (isEn) "Over cap" else "عبور از سقف"
        BudgetAlertSeverity.WARNING -> if (isEn) "Near cap" else "نزدیک سقف"
        BudgetAlertSeverity.SAFE -> if (isEn) "Within budget" else "در محدوده مجاز"
    }
    val pctSym = if (isEn) "%" else "٪"
    val pctText = formatLocalizedDigits(status.percentUsed.toString(), language) + pctSym
    val thresholdText = formatLocalizedDigits(warningThresholdPercent.toString(), language) + pctSym
    val remainingDaysText = formatLocalizedDigits(status.remainingDays.toString(), language)
    val spentText = formatLocalizedAmount(status.spentAmount, currency, language, masked = hideBalances)
    val limitText = formatLocalizedAmount(budget.limitAmount, currency, language, masked = hideBalances)
    val remainingText = formatLocalizedAmount(status.remainingAmount, currency, language, masked = hideBalances)
    val overText = formatLocalizedAmount(abs(status.remainingAmount), currency, language, masked = hideBalances)
    val dailyText = formatLocalizedAmount(status.dailySafeAllowance, currency, language, masked = hideBalances)
    val rimColor = if (status.severity == BudgetAlertSeverity.SAFE) {
        surfaces.hairline
    } else {
        blendOpaque(over = statusColor, under = surfaces.card, fraction = 0.55f)
    }
    val iconContainer = blendOpaque(
        over = statusColor,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.24f else 0.12f
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.card)
            .dashboardClickable(onClick = onEditClick)
            .testTag("overall_budget_goal_card"),
        shape = shapes.card,
        color = surfaces.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, rimColor),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinoraSpacing.x4),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(shapes.compact)
                        .background(iconContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.TrackChanges,
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = budgetTitle,
                        style = styles.headline,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = statusText,
                        style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                        color = statusColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                DashboardIconButton(
                    icon = Icons.Outlined.Edit,
                    contentDescription = if (isEn) "Edit monthly budget" else "ویرایش سقف بودجه",
                    onClick = onEditClick,
                    tint = scheme.onSurfaceVariant,
                    modifier = Modifier.testTag("edit_overall_budget_button")
                )
            }

            DashboardBudgetThresholdBar(
                progressRatio = status.progressRatio,
                thresholdRatio = warningThresholdPercent / 100f,
                progressColor = statusColor,
                trackColor = blendOpaque(
                    over = scheme.onSurfaceVariant,
                    under = surfaces.card,
                    fraction = if (surfaces.isDark) 0.20f else 0.12f
                ),
                markerColor = blendOpaque(
                    over = scheme.onSurfaceVariant,
                    under = surfaces.card,
                    fraction = 0.70f
                )
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
            ) {
                FinoraStatusBadge(text = pctText, tone = statusTone)
                Text(
                    text = if (isEn) "Alert at $thresholdText" else "آستانه هشدار $thresholdText",
                    style = styles.caption,
                    color = scheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x4)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isEn) "Spent" else "خرج‌شده",
                        style = styles.caption,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = spentText,
                        style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = if (isEn) "Monthly cap" else "سقف کل",
                        style = styles.caption,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = limitText,
                        style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = shapes.control,
                color = surfaces.grouped,
                contentColor = scheme.onSurface,
                tonalElevation = 0.dp
            ) {
                if (status.remainingAmount >= 0L) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FinoraSpacing.x3, vertical = FinoraSpacing.x3),
                        horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEn) "Remaining" else "باقی‌مانده تا سقف",
                                style = styles.caption,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = remainingText,
                                style = styles.subhead.copy(fontWeight = FontWeight.Bold),
                                color = statusColor,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = if (isEn) {
                                    "Daily safe spend ($remainingDaysText days)"
                                } else {
                                    "سقف خرج روزانه ($remainingDaysText روز)"
                                },
                                style = styles.caption,
                                color = scheme.onSurfaceVariant,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = dailyText,
                                style = styles.subhead.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface,
                                textAlign = TextAlign.End,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = FinoraSpacing.x3, vertical = FinoraSpacing.x3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ReportProblem,
                            contentDescription = null,
                            tint = financeColors.expense,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isEn) "Over monthly cap" else "اضافه‌خرج نسبت به سقف ماه",
                            style = styles.caption.copy(fontWeight = FontWeight.SemiBold),
                            color = financeColors.expense,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = overText,
                            style = styles.subhead.copy(fontWeight = FontWeight.Bold),
                            color = financeColors.expense,
                            textAlign = TextAlign.End,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DashboardBudgetThresholdBar(
    progressRatio: Float,
    thresholdRatio: Float,
    progressColor: Color,
    trackColor: Color,
    markerColor: Color,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progressRatio.coerceIn(0f, 1f)
    val clampedThreshold = thresholdRatio.coerceIn(0.5f, 0.95f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val barHeight = 10.dp.toPx()
        val barTop = (size.height - barHeight) / 2f
        val cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)

        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barHeight),
            cornerRadius = cornerRadius
        )

        val fillWidth = size.width * clampedProgress
        if (fillWidth > 0f) {
            val fillLeft = if (layoutDirection == LayoutDirection.Rtl) {
                size.width - fillWidth
            } else {
                0f
            }
            drawRoundRect(
                color = progressColor,
                topLeft = Offset(fillLeft, barTop),
                size = Size(fillWidth, barHeight),
                cornerRadius = cornerRadius
            )
        }

        val markerX = if (layoutDirection == LayoutDirection.Rtl) {
            size.width * (1f - clampedThreshold)
        } else {
            size.width * clampedThreshold
        }
        val markerWidth = 2.5.dp.toPx()
        drawRoundRect(
            color = markerColor,
            topLeft = Offset(markerX - markerWidth / 2f, 0f),
            size = Size(markerWidth, size.height),
            cornerRadius = CornerRadius(markerWidth / 2f, markerWidth / 2f)
        )
    }
}

// ---- Savings goals card -------------------------------------------------

@Composable
internal fun DashboardSavingsGoalsSection(
    goals: List<SavingsGoal>,
    currency: CurrencyUnit,
    onAddGoal: () -> Unit,
    onContributeGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (SavingsGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val hideBalances = LocalHideBalances.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    var pendingDeleteGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("savings_goals_section_card"),
        shape = shapes.card,
        color = surfaces.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, surfaces.hairline),
        tonalElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(FinoraSpacing.x4),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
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
                        .background(
                            blendOpaque(
                                over = scheme.primary,
                                under = surfaces.card,
                                fraction = if (surfaces.isDark) 0.24f else 0.10f
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Savings,
                        contentDescription = null,
                        tint = scheme.primary,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEn) "Savings Goals" else "اهداف پس‌انداز",
                        style = styles.headline,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (goals.isNotEmpty()) {
                        Text(
                            text = if (isEn) {
                                val unit = if (goals.size == 1) "goal" else "goals"
                                "${formatLocalizedDigits(goals.size.toString(), language)} active $unit"
                            } else {
                                "${formatLocalizedDigits(goals.size.toString(), language)} هدف فعال"
                            },
                            style = styles.caption,
                            color = scheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .heightIn(min = FinoraSpacing.touchTarget)
                        .clip(CircleShape)
                        .dashboardClickable(onClick = onAddGoal)
                        .testTag("add_savings_goal_button"),
                    shape = CircleShape,
                    color = surfaces.grouped,
                    contentColor = scheme.onSurface,
                    tonalElevation = 0.dp
                ) {
                    Row(
                        modifier = Modifier
                            .heightIn(min = FinoraSpacing.touchTarget)
                            .padding(horizontal = FinoraSpacing.x3),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Add,
                            contentDescription = null,
                            tint = scheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (isEn) "New Goal" else "هدف جدید",
                            style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                            color = scheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            if (goals.isEmpty()) {
                SavingsGoalsEmptyBlock(isEn = isEn)
            } else {
                goals.forEachIndexed { index, goal ->
                    SavingsGoalRow(
                        goal = goal,
                        currency = currency,
                        language = language,
                        hideBalances = hideBalances,
                        onClick = { onContributeGoal(goal) },
                        onDeleteClick = { pendingDeleteGoal = goal }
                    )
                    if (index < goals.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 48.dp),
                            thickness = FinoraSpacing.hairline,
                            color = surfaces.hairline
                        )
                    }
                }
            }
        }
    }

    pendingDeleteGoal?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Savings Goal" else "حذف هدف پس‌انداز",
            message = if (isEn) {
                "Are you sure you want to delete \"${target.title}\"? This cannot be undone."
            } else {
                "آیا از حذف هدف پس‌انداز «${target.title}» مطمئن هستید؟ این عمل قابل بازگشت نیست."
            },
            onConfirm = {
                pendingDeleteGoal = null
                onDeleteGoal(target)
            },
            onDismiss = { pendingDeleteGoal = null }
        )
    }
}

@Composable
private fun SavingsGoalsEmptyBlock(isEn: Boolean) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(shapes.control)
            .background(surfaces.grouped)
            .padding(FinoraSpacing.x3),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
    ) {
        Icon(
            imageVector = Icons.Outlined.Flag,
            contentDescription = null,
            tint = scheme.onSurfaceVariant,
            modifier = Modifier.size(FinoraSpacing.iconSize)
        )
        Text(
            text = if (isEn) {
                "Set targets like an Emergency Fund, Travel, or New Laptop and track every deposit toward them."
            } else {
                "اهداف مالی خود (مثل صندوق اضطراری، سفر یا خرید جدید) را ثبت کنید و پیشرفت پس‌اندازتان را ببینید."
            },
            style = styles.footnote,
            color = scheme.onSurfaceVariant
        )
    }
}

@Composable
private fun SavingsGoalRow(
    goal: SavingsGoal,
    currency: CurrencyUnit,
    language: AppLanguage,
    hideBalances: Boolean,
    onClick: () -> Unit,
    onDeleteClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val isEn = language == AppLanguage.EN
    val accent = parseHexColor(goal.colorHex, scheme.primary)
    val accentContainer = blendOpaque(
        over = accent,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.24f else 0.12f
    )
    val trackColor = blendOpaque(
        over = scheme.onSurfaceVariant,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.18f else 0.10f
    )
    val pctText = formatLocalizedDigits(goal.percentComplete.toString(), language) +
        if (isEn) "%" else "٪"
    val savedText = formatLocalizedAmount(goal.savedAmount, currency, language, masked = hideBalances)
    val targetText = formatLocalizedAmount(goal.targetAmount, currency, language, masked = hideBalances)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shapes.control)
            .dashboardClickable(onClick = onClick)
            .testTag("savings_goal_item_${goal.id}")
            .padding(vertical = FinoraSpacing.x2),
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(shapes.compact)
                    .background(accentContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Flag,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = goal.title,
                        style = styles.rowTitle.copy(fontWeight = FontWeight.SemiBold),
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        shape = CircleShape,
                        color = accentContainer,
                        contentColor = scheme.onSurface,
                        tonalElevation = 0.dp
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = FinoraSpacing.x2, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(accent)
                            )
                            Text(
                                text = pctText,
                                style = styles.caption.copy(fontWeight = FontWeight.Bold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
                if (goal.targetDateLabel.isNotBlank()) {
                    Text(
                        text = goal.targetDateLabel,
                        style = styles.caption,
                        color = scheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            DashboardIconButton(
                icon = Icons.Outlined.DeleteOutline,
                contentDescription = if (isEn) "Delete goal" else "حذف هدف",
                onClick = onDeleteClick,
                tint = scheme.onSurfaceVariant,
                modifier = Modifier.testTag("delete_savings_goal_${goal.id}")
            )
        }
        LinearProgressIndicator(
            progress = { goal.progressRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(CircleShape),
            color = accent,
            trackColor = trackColor,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "$savedText / $targetText",
                style = styles.caption,
                color = scheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = if (isEn) "+ Deposit" else "+ واریز به هدف",
                style = styles.caption.copy(fontWeight = FontWeight.Bold),
                color = scheme.primary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

// ---- Recurring bills card -----------------------------------------------

@Composable
internal fun DashboardRecurringBillsCard(
    allTransactions: List<FinanceTransaction>,
    currency: CurrencyUnit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val hideBalances = LocalHideBalances.current
    val financeColors = LocalFinanceColors.current
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val recurringExpenses = remember(allTransactions) {
        allTransactions
            .filter { it.recurring && it.parsedType() == TransactionType.EXPENSE }
            .distinctBy { "${it.title.trim().lowercase()}_${it.categoryId}_${it.amount}" }
    }
    if (recurringExpenses.isEmpty()) return
    val totalRecurring = recurringExpenses.sumOf { it.amount }
    val totalText = formatLocalizedAmount(totalRecurring, currency, language, masked = hideBalances)
    val countText = formatLocalizedDigits(recurringExpenses.size.toString(), language)
    val accent = scheme.tertiary
    val accentContainer = blendOpaque(
        over = accent,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.24f else 0.12f
    )
    val visibleItems = recurringExpenses.take(4)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("recurring_bills_summary_card"),
        shape = shapes.card,
        color = surfaces.card,
        contentColor = scheme.onSurface,
        border = BorderStroke(1.dp, surfaces.hairline),
        tonalElevation = 0.dp
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = FinoraSpacing.x4,
                        end = FinoraSpacing.x4,
                        top = FinoraSpacing.x4,
                        bottom = FinoraSpacing.x2
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(shapes.compact)
                        .background(accentContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Repeat,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEn) "Recurring Bills & Subscriptions" else "قبض‌ها و اشتراک‌های دوره‌ای",
                        style = styles.headline,
                        color = scheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (isEn) {
                            val unit = if (recurringExpenses.size == 1) "commitment" else "commitments"
                            "$countText active monthly $unit"
                        } else {
                            "$countText پرداخت تکرارشونده ثبت‌شده"
                        },
                        style = styles.caption,
                        color = scheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = FinoraSpacing.x4,
                        end = FinoraSpacing.x4,
                        bottom = FinoraSpacing.x3
                    ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
            ) {
                Text(
                    text = if (isEn) "Monthly total" else "جمع ماهانه",
                    style = styles.caption,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = totalText,
                    style = styles.subhead.copy(fontWeight = FontWeight.Bold),
                    color = financeColors.expense,
                    textAlign = TextAlign.End,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            visibleItems.forEachIndexed { index, tx ->
                RecurringBillRow(
                    transaction = tx,
                    currency = currency,
                    language = language,
                    hideBalances = hideBalances,
                    onClick = { onTransactionClick(tx) },
                    showDivider = index < visibleItems.lastIndex
                )
            }
            Spacer(modifier = Modifier.height(FinoraSpacing.x1))
        }
    }
}

@Composable
private fun RecurringBillRow(
    transaction: FinanceTransaction,
    currency: CurrencyUnit,
    language: AppLanguage,
    hideBalances: Boolean,
    onClick: () -> Unit,
    showDivider: Boolean
) {
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val financeColors = LocalFinanceColors.current
    val category = CategoryCatalog.byId(transaction.categoryId)
    val iconContainer = blendOpaque(
        over = category.color,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.22f else 0.12f
    )

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .dashboardClickable(onClick = onClick)
                .testTag("recurring_bill_item_${transaction.id}")
                .heightIn(min = 56.dp)
                .padding(horizontal = FinoraSpacing.x4, vertical = FinoraSpacing.x2),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(shapes.compact)
                    .background(iconContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = null,
                    tint = category.color,
                    modifier = Modifier.size(18.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = transaction.title,
                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = category.localizedName(language),
                    style = styles.caption,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatLocalizedAmount(
                    amount = transaction.amount,
                    currency = currency,
                    language = language,
                    masked = hideBalances
                ),
                style = styles.subhead.copy(fontWeight = FontWeight.Bold),
                color = financeColors.expense,
                textAlign = TextAlign.End,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 60.dp, end = FinoraSpacing.x4),
                thickness = FinoraSpacing.hairline,
                color = surfaces.hairline
            )
        }
    }
}

// ---- Smart financial tools ---------------------------------------------

@Composable
internal fun DashboardFinancialToolsSection(
    activeDebtsCount: Int,
    portfolioTotalValue: Long,
    currency: CurrencyUnit,
    hideBalances: Boolean,
    onOpenTool: (FinancialToolTab) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val surfaces = FinoraTheme.surfaces
    val shapes = FinoraTheme.shapes
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val iconContainer = blendOpaque(
        over = scheme.primary,
        under = surfaces.card,
        fraction = if (surfaces.isDark) 0.24f else 0.10f
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
    ) {
        DashboardSectionHeader(
            title = if (isEn) "Smart Financial Tools" else "ابزارهای پیشرفته مالی"
        )
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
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
                    shape = shapes.control,
                    color = surfaces.card,
                    contentColor = scheme.onSurface,
                    border = BorderStroke(1.dp, surfaces.hairline),
                    tonalElevation = 0.dp,
                    modifier = Modifier
                        .width(148.dp)
                        .clip(shapes.control)
                        .dashboardClickable(onClick = { onOpenTool(tab) })
                        .testTag("dashboard_tool_card_${tab.key}")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 112.dp)
                            .padding(FinoraSpacing.x3),
                        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(shapes.compact)
                                .background(iconContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = scheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = if (isEn) tab.labelEn else tab.labelFa,
                                style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                color = scheme.onSurface,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = subtitle,
                                style = styles.caption,
                                color = scheme.onSurfaceVariant,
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
