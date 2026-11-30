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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomCategorySpec
import com.example.data.DebtRecord
import com.example.data.PortfolioAsset
import com.example.data.RecurringSchedule
import com.example.data.SplitTransfer
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.ui.components.AssetsPortfolioSection
import com.example.ui.components.CustomCategoriesSection
import com.example.ui.components.CustomCategoryEditorSheet
import com.example.ui.components.DebtPaymentDialog
import com.example.ui.components.DebtRecordEditorSheet
import com.example.ui.components.DebtsAndInstallmentsSection
import com.example.ui.components.PortfolioAssetEditorSheet
import com.example.ui.components.RecurringScheduleEditorSheet
import com.example.ui.components.RecurringSchedulesSection
import com.example.ui.components.SplitBillCalculatorSection
import com.example.ui.components.UpdateAssetPriceDialog
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage

enum class FinancialToolTab(
    val key: String,
    val labelFa: String,
    val labelEn: String,
    val icon: ImageVector
) {
    DEBTS("debts", "اقساط و چک", "Debts & Loans", Icons.Rounded.Receipt),
    ASSETS("assets", "طلا و دارایی", "Assets & Gold", Icons.Rounded.TrendingUp),
    RECURRING("recurring", "تکرارشونده", "Recurring", Icons.Rounded.Repeat),
    SPLIT_BILL("split", "دُنگ سفر", "Split Bill", Icons.Rounded.Groups),
    CATEGORIES("categories", "دسته‌بندی‌ها", "Categories", Icons.Rounded.Category);

    companion object {
        fun fromKey(key: String?): FinancialToolTab =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEBTS
    }
}

@Composable
fun FinancialToolsScreen(
    initialTab: FinancialToolTab,
    currency: CurrencyUnit,
    accounts: List<FinanceAccount>,
    accountsNetBalance: Long,
    debtRecords: List<DebtRecord>,
    portfolioAssets: List<PortfolioAsset>,
    recurringSchedules: List<RecurringSchedule>,
    customCategories: List<CustomCategorySpec>,
    onBack: () -> Unit,
    onSaveDebtRecord: (DebtRecord) -> Unit,
    onRecordDebtPayment: (DebtRecord, Long, Boolean) -> Unit,
    onDeleteDebtRecord: (DebtRecord) -> Unit,
    onSavePortfolioAsset: (PortfolioAsset) -> Unit,
    onUpdateAssetUnitPrice: (PortfolioAsset, Long) -> Unit,
    onDeletePortfolioAsset: (PortfolioAsset) -> Unit,
    onSaveRecurringSchedule: (RecurringSchedule) -> Unit,
    onToggleRecurringEnabled: (RecurringSchedule, Boolean) -> Unit,
    onRunRecurringNow: (RecurringSchedule) -> Unit,
    onDeleteRecurringSchedule: (RecurringSchedule) -> Unit,
    onSaveCustomCategory: (CustomCategorySpec) -> Unit,
    onDeleteCustomCategory: (CustomCategorySpec) -> Unit,
    onRecordSplitMyShare: (String, Long) -> Unit,
    onRecordSplitReceivables: (List<SplitTransfer>) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    var activeTab by remember(initialTab) { mutableStateOf(initialTab) }

    // Sheet & Dialog states local to tools screen
    var showDebtEditor by remember { mutableStateOf(false) }
    var editingDebt by remember { mutableStateOf<DebtRecord?>(null) }
    var paymentTargetDebt by remember { mutableStateOf<DebtRecord?>(null) }

    var showAssetEditor by remember { mutableStateOf(false) }
    var editingAsset by remember { mutableStateOf<PortfolioAsset?>(null) }
    var priceTargetAsset by remember { mutableStateOf<PortfolioAsset?>(null) }

    var showRecurringEditor by remember { mutableStateOf(false) }
    var editingRecurring by remember { mutableStateOf<RecurringSchedule?>(null) }

    var showCategoryEditor by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("tools_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = if (isEn) "Back" else "بازگشت"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEn) "Financial Tools" else "ابزارهای پیشرفته مالی",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (isEn) activeTab.labelEn else activeTab.labelFa,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(FinancialToolTab.entries, key = { it.key }) { tab ->
                        FilterChip(
                            selected = activeTab == tab,
                            onClick = { activeTab = tab },
                            leadingIcon = {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = if (isEn) tab.labelEn else tab.labelFa,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            },
                            modifier = Modifier.testTag("tool_tab_${tab.key}")
                        )
                    }
                }
            }

            item {
                when (activeTab) {
                    FinancialToolTab.DEBTS -> {
                        DebtsAndInstallmentsSection(
                            records = debtRecords,
                            currency = currency,
                            onAddClick = {
                                editingDebt = null
                                showDebtEditor = true
                            },
                            onRecordPayment = { paymentTargetDebt = it },
                            onEditClick = {
                                editingDebt = it
                                showDebtEditor = true
                            },
                            onDeleteConfirmed = onDeleteDebtRecord
                        )
                    }

                    FinancialToolTab.ASSETS -> {
                        AssetsPortfolioSection(
                            assets = portfolioAssets,
                            accountsNetBalance = accountsNetBalance,
                            currency = currency,
                            onAddAssetClick = {
                                editingAsset = null
                                showAssetEditor = true
                            },
                            onEditAssetClick = {
                                editingAsset = it
                                showAssetEditor = true
                            },
                            onQuickUpdatePrice = { priceTargetAsset = it },
                            onDeleteAssetConfirmed = onDeletePortfolioAsset
                        )
                    }

                    FinancialToolTab.RECURRING -> {
                        RecurringSchedulesSection(
                            schedules = recurringSchedules,
                            currency = currency,
                            onAddClick = {
                                editingRecurring = null
                                showRecurringEditor = true
                            },
                            onEditClick = {
                                editingRecurring = it
                                showRecurringEditor = true
                            },
                            onToggleEnabled = onToggleRecurringEnabled,
                            onRunNow = onRunRecurringNow,
                            onDeleteConfirmed = onDeleteRecurringSchedule
                        )
                    }

                    FinancialToolTab.SPLIT_BILL -> {
                        SplitBillCalculatorSection(
                            currency = currency,
                            onRecordMyShareExpense = onRecordSplitMyShare,
                            onRecordReceivablesToDebts = onRecordSplitReceivables
                        )
                    }

                    FinancialToolTab.CATEGORIES -> {
                        CustomCategoriesSection(
                            categories = customCategories,
                            onAddClick = { showCategoryEditor = true },
                            onDeleteConfirmed = onDeleteCustomCategory
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (showDebtEditor) {
        DebtRecordEditorSheet(
            existing = editingDebt,
            currency = currency,
            onSave = { saved ->
                onSaveDebtRecord(saved)
                showDebtEditor = false
                editingDebt = null
            },
            onDismiss = {
                showDebtEditor = false
                editingDebt = null
            }
        )
    }

    paymentTargetDebt?.let { rec ->
        DebtPaymentDialog(
            record = rec,
            currency = currency,
            onConfirm = { amount, alsoCreateTx ->
                onRecordDebtPayment(rec, amount, alsoCreateTx)
                paymentTargetDebt = null
            },
            onDismiss = { paymentTargetDebt = null }
        )
    }

    if (showAssetEditor) {
        PortfolioAssetEditorSheet(
            existing = editingAsset,
            currency = currency,
            onSave = { saved ->
                onSavePortfolioAsset(saved)
                showAssetEditor = false
                editingAsset = null
            },
            onDismiss = {
                showAssetEditor = false
                editingAsset = null
            }
        )
    }

    priceTargetAsset?.let { asset ->
        UpdateAssetPriceDialog(
            asset = asset,
            currency = currency,
            onConfirm = { newPrice ->
                onUpdateAssetUnitPrice(asset, newPrice)
                priceTargetAsset = null
            },
            onDismiss = { priceTargetAsset = null }
        )
    }

    if (showRecurringEditor) {
        RecurringScheduleEditorSheet(
            existing = editingRecurring,
            accounts = accounts,
            currency = currency,
            onSave = { saved ->
                onSaveRecurringSchedule(saved)
                showRecurringEditor = false
                editingRecurring = null
            },
            onDismiss = {
                showRecurringEditor = false
                editingRecurring = null
            }
        )
    }

    if (showCategoryEditor) {
        CustomCategoryEditorSheet(
            onSave = { saved ->
                onSaveCustomCategory(saved)
                showCategoryEditor = false
            },
            onDismiss = { showCategoryEditor = false }
        )
    }
}
