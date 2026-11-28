package com.example.ui.screens

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CategoryBreakdownItem
import com.example.model.CurrencyUnit
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.InteractiveExpensePieChart
import com.example.ui.components.JalaliMonthSelector
import com.example.ui.components.PieChartDisplayMode
import com.example.ui.components.TransactionItemRow
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianCalendarUtils
import com.example.viewmodel.FinanceUiState
import kotlin.math.roundToInt

@Composable
fun VisualPieReportScreen(
    state: FinanceUiState.Ready,
    onBack: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onShareReport: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    onAddExpenseClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBack)

    var displayMode by remember { mutableStateOf(PieChartDisplayMode.FULL_PIE) }
    var selectedIndex by remember(state.selectedYearMonth, state.expenseBreakdown) {
        mutableIntStateOf(-1)
    }

    val financeColors = LocalFinanceColors.current
    val cur = state.currency.symbolFa
    val breakdown = state.expenseBreakdown
    val selectedCategoryItem = breakdown.getOrNull(selectedIndex)
    val accountMap = remember(state.accountsWithBalance) {
        state.accountsWithBalance.associateBy { it.account.id }
    }

    val drillDownTransactions = remember(state.monthTransactions, selectedCategoryItem) {
        val monthExpenses = state.monthTransactions.filter { it.parsedType() == TransactionType.EXPENSE }
        if (selectedCategoryItem != null) {
            monthExpenses
                .filter { it.categoryId == selectedCategoryItem.category.id }
                .sortedByDescending { it.amount }
        } else {
            monthExpenses
                .sortedByDescending { it.amount }
                .take(5)
        }
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Top App Bar Row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("visual_pie_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back_cd),
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.width(4.dp))
                        Column {
                            Text(
                                text = stringResource(R.string.visual_pie_report_title),
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "تفکیک دایره‌ای هزینه‌های ماهانه",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    IconButton(
                        onClick = onShareReport,
                        modifier = Modifier.testTag("visual_pie_share_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = stringResource(R.string.share_report),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Month Switcher
            item {
                JalaliMonthSelector(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrentMonth = onJumpToCurrentMonth
                )
            }

            // Monthly Expense Summary Strip
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1.25f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "کل هزینه ماه",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = PersianCalendarUtils.formatAmount(state.monthlyReport.totalExpense, cur),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.expense,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.weight(1f)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "بیشترین سهم",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val top = breakdown.firstOrNull()
                            Text(
                                text = if (top != null) {
                                    "${top.category.nameFa} (${PersianCalendarUtils.toPersianDigits(top.percentage.roundToInt().toString())}٪)"
                                } else {
                                    "—"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = top?.category?.color ?: MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            if (breakdown.isEmpty()) {
                item {
                    EmptyLedgerCard(
                        title = "هزینه‌ای در ${PersianCalendarUtils.formatYearMonthTitle(state.selectedYearMonth)} ثبت نشده",
                        subtitle = "با ثبت اولین هزینه در این ماه، نمودار دایره‌ای و سهم هر دسته‌بندی به صورت تصویری نمایش داده می‌شود.",
                        ctaLabel = stringResource(R.string.add_expense),
                        onCtaClick = onAddExpenseClick
                    )
                }
            } else {
                // Hero Pie Chart Card
                item {
                    Surface(
                        shape = RoundedCornerShape(26.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(18.dp)) {
                            // Mode toggle (Pie vs Donut)
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(4.dp),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    PieModeToggleButton(
                                        label = stringResource(R.string.chart_mode_pie),
                                        icon = Icons.Rounded.PieChart,
                                        selected = displayMode == PieChartDisplayMode.FULL_PIE,
                                        onClick = { displayMode = PieChartDisplayMode.FULL_PIE },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pie_mode_full_button")
                                    )
                                    PieModeToggleButton(
                                        label = stringResource(R.string.chart_mode_donut),
                                        icon = Icons.Rounded.DonutLarge,
                                        selected = displayMode == PieChartDisplayMode.DONUT,
                                        onClick = { displayMode = PieChartDisplayMode.DONUT },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("pie_mode_donut_button")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            InteractiveExpensePieChart(
                                items = breakdown,
                                selectedIndex = selectedIndex,
                                onSelectIndex = { selectedIndex = it },
                                displayMode = displayMode,
                                currency = state.currency
                            )
                        }
                    }
                }

                // Category Share Legend & Breakdown Section
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "سهم دسته‌بندی‌های هزینه",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${PersianCalendarUtils.toPersianDigits(breakdown.size.toString())} دسته‌بندی",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                itemsIndexed(breakdown, key = { _, item -> item.category.id }) { idx, item ->
                    PieCategoryBreakdownRow(
                        item = item,
                        currency = state.currency,
                        isSelected = idx == selectedIndex,
                        onClick = {
                            selectedIndex = if (selectedIndex == idx) -1 else idx
                        }
                    )
                }

                // Drill-down Transactions Section
                if (drillDownTransactions.isNotEmpty()) {
                    item {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (selectedCategoryItem != null) {
                                "تراکنش‌های «${selectedCategoryItem.category.nameFa}»"
                            } else {
                                "بزرگ‌ترین هزینه‌های این ماه"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    items(drillDownTransactions, key = { it.id }) { tx ->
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
}

@Composable
private fun PieModeToggleButton(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 8.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PieCategoryBreakdownRow(
    item: CategoryBreakdownItem,
    currency: CurrencyUnit,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    val pctText = PersianCalendarUtils.toPersianDigits(
        String.format("%.1f", item.percentage)
    )
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isSelected) {
            item.category.color.copy(alpha = 0.12f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) item.category.color else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("pie_legend_row_${item.category.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(item.category.color)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(item.category.color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.category.icon,
                        contentDescription = item.category.nameFa,
                        tint = item.category.color,
                        modifier = Modifier.size(19.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = item.category.nameFa,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${PersianCalendarUtils.toPersianDigits(item.transactionCount.toString())} تراکنش",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = PersianCalendarUtils.formatAmount(item.totalAmount, currency.symbolFa),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "$pctText٪",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = item.category.color
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { (item.percentage / 100f).coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = item.category.color,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
        }
    }
}
