package com.example.ui.screens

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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CategoryCatalog
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.FinoraContentCard
import com.example.ui.components.FinoraGroupedSection
import com.example.ui.components.FinoraSearchField
import com.example.ui.components.FinoraSecondaryButton
import com.example.ui.components.FinoraSectionHeader
import com.example.ui.components.JalaliMonthSelector
import com.example.ui.components.TransactionItemRow
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.util.localizedName
import com.example.util.localizedRelativeDayHeader
import com.example.viewmodel.FilterState
import com.example.viewmodel.FinanceUiState
import com.example.viewmodel.TransactionFilterType

@Composable
fun TransactionsScreen(
    state: FinanceUiState.Ready,
    filterState: FilterState,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TransactionFilterType) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    onAddTransactionClick: () -> Unit,
    onExportCsvClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accountMap = remember(state.accountsWithBalance) {
        state.accountsWithBalance.associateBy { it.account.id }
    }
    val financeColors = LocalFinanceColors.current
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val fontScale = LocalDensity.current.fontScale

    val groupedByDay = remember(state.filteredTransactions) {
        state.filteredTransactions.groupBy { tx ->
            PersianCalendarUtils.epochMillisToJalali(tx.dateEpochMillis).formatNumeric()
        }.entries.toList()
    }

    val filteredIncome = remember(state.filteredTransactions) {
        state.filteredTransactions.filter { it.parsedType() == TransactionType.INCOME }.sumOf { it.amount }
    }
    val filteredExpense = remember(state.filteredTransactions) {
        state.filteredTransactions.filter { it.parsedType() == TransactionType.EXPENSE }.sumOf { it.amount }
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
                bottom = 96.dp
            ),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            item(key = "transactions_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_transactions),
                        style = styles.largeTitle,
                        color = scheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .semantics { heading() }
                    )
                    FinoraSecondaryButton(
                        text = stringResource(R.string.export_csv),
                        onClick = onExportCsvClick,
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        modifier = Modifier.testTag("transactions_export_csv_button")
                    )
                }
            }

            item(key = "transactions_month") {
                JalaliMonthSelector(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrentMonth = onJumpToCurrentMonth
                )
            }

            item(key = "transactions_search") {
                FinoraSearchField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = stringResource(R.string.search_transactions_hint),
                    clearContentDescription = if (isEn) "Clear search" else "پاک کردن جستجو",
                    modifier = Modifier.testTag("transactions_search_input")
                )
            }

            // Type Filter Chips
            item(key = "transactions_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)) {
                    item {
                        FilterChip(
                            selected = filterState.typeFilter == TransactionFilterType.ALL,
                            onClick = { onTypeFilterChange(TransactionFilterType.ALL) },
                            label = { Text(stringResource(R.string.filter_all)) },
                            modifier = Modifier.heightIn(min = FinoraSpacing.touchTarget)
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.typeFilter == TransactionFilterType.EXPENSE,
                            onClick = { onTypeFilterChange(TransactionFilterType.EXPENSE) },
                            label = { Text(stringResource(R.string.filter_expense)) },
                            modifier = Modifier.heightIn(min = FinoraSpacing.touchTarget)
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.typeFilter == TransactionFilterType.INCOME,
                            onClick = { onTypeFilterChange(TransactionFilterType.INCOME) },
                            label = { Text(stringResource(R.string.filter_income)) },
                            modifier = Modifier.heightIn(min = FinoraSpacing.touchTarget)
                        )
                    }
                    items(CategoryCatalog.allCategories, key = { it.id }) { cat ->
                        FilterChip(
                            selected = filterState.categoryIdFilter == cat.id,
                            onClick = {
                                onCategoryFilterChange(
                                    if (filterState.categoryIdFilter == cat.id) null else cat.id
                                )
                            },
                            label = { Text(cat.localizedName(language)) },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = cat.color,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            modifier = Modifier.heightIn(min = FinoraSpacing.touchTarget)
                        )
                    }
                }
            }

            // Summary strip for current filtered view.
            // Privacy behavior is unchanged: filtered totals are never masked here.
            item(key = "transactions_summary") {
                FinoraContentCard(
                    contentPadding = PaddingValues(
                        horizontal = FinoraSpacing.x4,
                        vertical = FinoraSpacing.x3
                    )
                ) {
                    val countText = if (isEn) {
                        "${state.filteredTransactions.size} transactions"
                    } else {
                        "تعداد: ${formatLocalizedDigits(state.filteredTransactions.size.toString(), language)} مورد"
                    }
                    val incomeText = "+${formatLocalizedAmount(filteredIncome, state.currency, language)}"
                    val expenseText = "−${formatLocalizedAmount(filteredExpense, state.currency, language)}"
                    if (fontScale >= 1.3f) {
                        Column(verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)) {
                            Text(
                                text = countText,
                                style = styles.footnote,
                                color = scheme.onSurfaceVariant
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x4)) {
                                Text(
                                    text = incomeText,
                                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = financeColors.income,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = expenseText,
                                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = financeColors.expense,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = countText,
                                style = styles.footnote,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)) {
                                Text(
                                    text = incomeText,
                                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = financeColors.income,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Text(
                                    text = expenseText,
                                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = financeColors.expense,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
            }

            if (groupedByDay.isEmpty()) {
                item(key = "transactions_empty") {
                    val hasActiveFilters = filterState.searchQuery.isNotBlank() ||
                        filterState.typeFilter != TransactionFilterType.ALL ||
                        filterState.categoryIdFilter != null
                    EmptyLedgerCard(
                        title = if (hasActiveFilters) {
                            if (isEn) "No results found" else "نتیجه‌ای یافت نشد"
                        } else {
                            stringResource(R.string.no_transactions_title)
                        },
                        subtitle = if (hasActiveFilters) {
                            if (isEn) {
                                "Change or clear the filters to see all transactions for this month."
                            } else {
                                "فیلترها را تغییر دهید یا پاک کنید تا همه تراکنش‌های این ماه نمایش داده شوند."
                            }
                        } else {
                            stringResource(R.string.no_transactions_subtitle)
                        },
                        ctaLabel = if (hasActiveFilters) {
                            if (isEn) "Clear filters" else "پاک کردن فیلترها"
                        } else {
                            stringResource(R.string.add_transaction)
                        },
                        onCtaClick = if (hasActiveFilters) onClearFilters else onAddTransactionClick,
                        ctaIcon = if (hasActiveFilters) null else Icons.Rounded.Add
                    )
                }
            } else {
                groupedByDay.forEach { (dayKey, dayTransactions) ->
                    val sampleEpoch = dayTransactions.first().dateEpochMillis
                    val dayNet = dayTransactions.sumOf { tx ->
                        if (tx.parsedType() == TransactionType.INCOME) tx.amount else -tx.amount
                    }
                    item(key = "header_$dayKey") {
                        FinoraSectionHeader(
                            title = localizedRelativeDayHeader(sampleEpoch, language),
                            trailing = {
                                Text(
                                    text = formatLocalizedAmount(
                                        amount = dayNet,
                                        currency = state.currency,
                                        language = language,
                                        includeSign = true
                                    ),
                                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (dayNet >= 0) financeColors.income else financeColors.expense,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                    item(key = "group_$dayKey") {
                        FinoraGroupedSection {
                            dayTransactions.forEachIndexed { index, tx ->
                                TransactionItemRow(
                                    transaction = tx,
                                    account = accountMap[tx.accountId]?.account,
                                    currency = state.currency,
                                    onClick = { onTransactionClick(tx) },
                                    showContainer = false,
                                    showDivider = index < dayTransactions.lastIndex
                                )
                            }
                        }
                    }
                }
            }

            item(key = "transactions_bottom_spacer") {
                Spacer(modifier = Modifier.height(8.dp))
            }
        }
    }
}