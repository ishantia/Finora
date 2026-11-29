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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoGraph
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.SavingsGoalsStore
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.AnimatedCategoryDonutChart
import com.example.ui.components.DailySpendingTrendChart
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FinancialHealthScoreCard
import com.example.ui.components.JalaliMonthSelector
import com.example.ui.components.RecurringBillsSummaryCard
import com.example.ui.components.SixMonthIncomeExpenseBarChart
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianCalendarUtils
import com.example.viewmodel.FinanceUiState

@Composable
fun ReportsScreen(
    state: FinanceUiState.Ready,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onOpenVisualPieReport: () -> Unit,
    onExportCsvClick: () -> Unit,
    onShareReport: () -> Unit,
    onAddTransactionClick: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    var breakdownType by remember { mutableStateOf(TransactionType.EXPENSE) }
    val financeColors = LocalFinanceColors.current
    val report = state.monthlyReport
    val cur = state.currency.symbolFa

    val activeBreakdown = if (breakdownType == TransactionType.EXPENSE) {
        state.expenseBreakdown
    } else {
        state.incomeBreakdown
    }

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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.reports_title),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledTonalIconButton(
                            onClick = onExportCsvClick,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("reports_export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = stringResource(R.string.export_csv),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = onShareReport,
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("share_monthly_report_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "اشتراک",
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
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

            // Financial Health Score Card
            item {
                val healthMetrics = remember(state) {
                    SavingsGoalsStore.computeFinancialHealth(state)
                }
                FinancialHealthScoreCard(metrics = healthMetrics)
            }

            // Dedicated Visual Pie Chart Report Banner
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .clickable(onClick = onOpenVisualPieReport)
                        .testTag("open_visual_pie_report_button")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PieChart,
                                contentDescription = stringResource(R.string.visual_pie_report_title),
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(R.string.open_visual_pie_report),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "تحلیل تصویری هزینه‌های دسته‌بندی‌شده ماه با برش‌های تعاملی",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Monthly KPI Grid (Income, Expense, Net Balance, Savings Rate)
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportMetricCard(
                            label = stringResource(R.string.monthly_income),
                            value = PersianCalendarUtils.formatAmount(report.totalIncome, cur),
                            accentColor = financeColors.income,
                            subLabel = report.momIncomeChangePercent?.let { pct ->
                                val sign = if (pct >= 0) "+" else ""
                                "${sign}${PersianCalendarUtils.toPersianDigits(pct.toString())}٪ نسبت به ماه قبل"
                            },
                            modifier = Modifier.weight(1f)
                        )
                        ReportMetricCard(
                            label = stringResource(R.string.monthly_expense),
                            value = PersianCalendarUtils.formatAmount(report.totalExpense, cur),
                            accentColor = financeColors.expense,
                            subLabel = report.momExpenseChangePercent?.let { pct ->
                                val sign = if (pct >= 0) "+" else ""
                                "${sign}${PersianCalendarUtils.toPersianDigits(pct.toString())}٪ نسبت به ماه قبل"
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ReportMetricCard(
                            label = stringResource(R.string.net_monthly_balance),
                            value = PersianCalendarUtils.formatAmount(report.netBalance, cur, includeSign = true),
                            accentColor = if (report.netBalance >= 0) financeColors.income else financeColors.expense,
                            subLabel = "${PersianCalendarUtils.toPersianDigits(report.transactionCount.toString())} تراکنش ثبت‌شده",
                            modifier = Modifier.weight(1f)
                        )
                        ReportMetricCard(
                            label = stringResource(R.string.savings_rate),
                            value = "${PersianCalendarUtils.toPersianDigits(report.savingsRatePercent.toString())}٪",
                            accentColor = MaterialTheme.colorScheme.tertiary,
                            subLabel = "نسبت پس‌انداز به درآمد",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            // Interactive Donut Chart Card
            item {
                ReportCard(title = stringResource(R.string.category_breakdown)) {
                    // Expense / Income switch pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(TransactionType.EXPENSE, TransactionType.INCOME).forEach { type ->
                                val selected = breakdownType == type
                                val activeBg = if (type == TransactionType.EXPENSE) {
                                    financeColors.expense
                                } else {
                                    financeColors.income
                                }
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { breakdownType = type }
                                        .testTag("donut_toggle_${type.raw.lowercase()}"),
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (selected) activeBg else Color.Transparent
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = if (type == TransactionType.EXPENSE) "تفکیک هزینه‌ها" else "تفکیک درآمدها",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    if (activeBreakdown.isEmpty()) {
                        EmptyLedgerCard(
                            title = if (breakdownType == TransactionType.EXPENSE) "هزینه‌ای در این ماه ثبت نشده" else "درآمدی در این ماه ثبت نشده",
                            subtitle = "با ثبت تراکنش‌های این ماه، نمودار دایره‌ای و سهم هر دسته‌بندی اینجا نمایش داده می‌شود.",
                            ctaLabel = stringResource(R.string.add_transaction),
                            onCtaClick = onAddTransactionClick
                        )
                    } else {
                        AnimatedCategoryDonutChart(
                            items = activeBreakdown,
                            currency = state.currency,
                            totalLabel = if (breakdownType == TransactionType.EXPENSE) "جمع هزینه‌ها" else "جمع درآمدها"
                        )
                    }
                }
            }

            // 6-Month Income vs Expense Comparison Bar Chart
            item {
                ReportCard(title = stringResource(R.string.six_month_comparison)) {
                    SixMonthIncomeExpenseBarChart(
                        trends = state.sixMonthTrends,
                        currency = state.currency
                    )
                }
            }

            // Daily Spending Rhythm Line/Area Chart
            item {
                ReportCard(title = stringResource(R.string.daily_spending_trend)) {
                    DailySpendingTrendChart(
                        points = state.dailySpendingPoints,
                        currency = state.currency
                    )
                }
            }

            // Monthly Analytical Insights Card
            item {
                ReportCard(title = stringResource(R.string.monthly_insights)) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        InsightDetailRow(
                            icon = Icons.Rounded.CalendarToday,
                            iconColor = MaterialTheme.colorScheme.primary,
                            label = stringResource(R.string.daily_average_spend),
                            value = PersianCalendarUtils.formatAmount(report.dailyAverageExpense, cur)
                        )
                        InsightDetailRow(
                            icon = Icons.Rounded.Category,
                            iconColor = report.topExpenseCategory?.category?.color ?: MaterialTheme.colorScheme.tertiary,
                            label = stringResource(R.string.top_expense_category),
                            value = report.topExpenseCategory?.let {
                                "${it.category.nameFa} (${PersianCalendarUtils.formatCompactAmount(it.totalAmount)})"
                            } ?: "ثبت نشده"
                        )
                        InsightDetailRow(
                            icon = Icons.Rounded.AutoGraph,
                            iconColor = financeColors.expense,
                            label = stringResource(R.string.largest_expense),
                            value = report.largestExpense?.let {
                                "${it.title} • ${PersianCalendarUtils.formatAmount(it.amount, cur)}"
                            } ?: "ثبت نشده"
                        )
                        val momChange = report.momExpenseChangePercent
                        InsightDetailRow(
                            icon = if ((momChange ?: 0) <= 0) Icons.Rounded.TrendingDown else Icons.Rounded.TrendingUp,
                            iconColor = if ((momChange ?: 0) <= 0) financeColors.income else financeColors.expense,
                            label = stringResource(R.string.mom_comparison),
                            value = when {
                                momChange == null -> "داده‌ای از ماه قبل موجود نیست"
                                momChange > 0 -> "افزایش ${PersianCalendarUtils.toPersianDigits(momChange.toString())}٪ نسبت به ماه قبل"
                                momChange < 0 -> "کاهش ${PersianCalendarUtils.toPersianDigits((-momChange).toString())}٪ نسبت به ماه قبل"
                                else -> "بدون تغییر نسبت به ماه قبل"
                            }
                        )
                    }
                }
            }

            item {
                RecurringBillsSummaryCard(
                    allTransactions = state.allTransactions,
                    currency = state.currency,
                    onTransactionClick = onTransactionClick
                )
            }
        }
    }
}

@Composable
private fun ReportCard(
    title: String,
    content: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(14.dp))
            content()
        }
    }
}

@Composable
private fun ReportMetricCard(
    label: String,
    value: String,
    accentColor: Color,
    subLabel: String?,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = accentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subLabel.isNullOrBlank()) {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun InsightDetailRow(
    icon: ImageVector,
    iconColor: Color,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(CircleShape)
                .background(iconColor.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconColor,
                modifier = Modifier.size(19.dp)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}
