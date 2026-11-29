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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CategoryCatalog
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.EmptyLedgerCard
import com.example.ui.components.JalaliMonthSelector
import com.example.ui.components.TransactionItemRow
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianCalendarUtils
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
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.nav_transactions),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onExportCsvClick,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("transactions_export_csv_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.export_csv),
                            maxLines = 1,
                            softWrap = false,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                        )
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

            item {
                OutlinedTextField(
                    value = filterState.searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text(stringResource(R.string.search_transactions_hint)) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null
                        )
                    },
                    trailingIcon = if (filterState.searchQuery.isNotEmpty()) {
                        {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "پاک کردن جستجو"
                                )
                            }
                        }
                    } else null,
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("transactions_search_input")
                )
            }

            // Type Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterState.typeFilter == TransactionFilterType.ALL,
                            onClick = { onTypeFilterChange(TransactionFilterType.ALL) },
                            label = { Text(stringResource(R.string.filter_all)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.typeFilter == TransactionFilterType.EXPENSE,
                            onClick = { onTypeFilterChange(TransactionFilterType.EXPENSE) },
                            label = { Text(stringResource(R.string.filter_expense)) }
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.typeFilter == TransactionFilterType.INCOME,
                            onClick = { onTypeFilterChange(TransactionFilterType.INCOME) },
                            label = { Text(stringResource(R.string.filter_income)) }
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
                            label = { Text(cat.nameFa) },
                            leadingIcon = {
                                Icon(
                                    imageVector = cat.icon,
                                    contentDescription = null,
                                    tint = cat.color,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        )
                    }
                }
            }

            // Summary strip for current filtered view
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "تعداد: ${PersianCalendarUtils.toPersianDigits(state.filteredTransactions.size.toString())} مورد",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                            Text(
                                text = "+${PersianCalendarUtils.formatCompactAmount(filteredIncome)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.income
                            )
                            Text(
                                text = "−${PersianCalendarUtils.formatCompactAmount(filteredExpense)}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = financeColors.expense
                            )
                        }
                    }
                }
            }

            if (groupedByDay.isEmpty()) {
                item {
                    val hasActiveFilters = filterState.searchQuery.isNotBlank() ||
                        filterState.typeFilter != TransactionFilterType.ALL ||
                        filterState.categoryIdFilter != null
                    EmptyLedgerCard(
                        title = if (hasActiveFilters) "نتیجه‌ای یافت نشد" else stringResource(R.string.no_transactions_title),
                        subtitle = if (hasActiveFilters) {
                            "فیلترها را تغییر دهید یا پاک کنید تا همه تراکنش‌های این ماه نمایش داده شوند."
                        } else {
                            stringResource(R.string.no_transactions_subtitle)
                        },
                        ctaLabel = if (hasActiveFilters) "پاک کردن فیلترها" else stringResource(R.string.add_transaction),
                        onCtaClick = if (hasActiveFilters) onClearFilters else onAddTransactionClick
                    )
                }
            } else {
                groupedByDay.forEach { (dayKey, dayTransactions) ->
                    val sampleEpoch = dayTransactions.first().dateEpochMillis
                    val dayNet = dayTransactions.sumOf { tx ->
                        if (tx.parsedType() == TransactionType.INCOME) tx.amount else -tx.amount
                    }
                    item(key = "header_$dayKey") {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp, bottom = 2.dp, start = 4.dp, end = 4.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = PersianCalendarUtils.relativeDayHeader(sampleEpoch),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = PersianCalendarUtils.formatAmount(dayNet, state.currency.symbolFa, includeSign = true),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = if (dayNet >= 0) financeColors.income else financeColors.expense
                            )
                        }
                    }
                    items(dayTransactions, key = { it.id }) { tx ->
                        TransactionItemRow(
                            transaction = tx,
                            account = accountMap[tx.accountId]?.account,
                            currency = state.currency,
                            onClick = { onTransactionClick(tx) }
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}
