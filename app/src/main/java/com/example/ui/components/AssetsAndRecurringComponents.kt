package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomCategoryIcons
import com.example.data.CustomCategorySpec
import com.example.data.PortfolioAsset
import com.example.data.PortfolioAssetKind
import com.example.data.RecurrenceFrequency
import com.example.data.RecurringSchedule
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.TransactionType
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import java.util.Locale

// =========================================================================
// 1. ASSETS & INVESTMENT PORTFOLIO (GOLD, COINS, FX, FUNDS, CRYPTO)
// =========================================================================

@Composable
fun AssetsPortfolioSection(
    assets: List<PortfolioAsset>,
    accountsNetBalance: Long,
    currency: CurrencyUnit,
    onAddAssetClick: () -> Unit,
    onEditAssetClick: (PortfolioAsset) -> Unit,
    onQuickUpdatePrice: (PortfolioAsset) -> Unit,
    onDeleteAssetConfirmed: (PortfolioAsset) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current
    var pendingDelete by remember { mutableStateOf<PortfolioAsset?>(null) }

    val totalPortfolioValue = assets.sumOf { it.currentValue }
    val totalPortfolioCost = assets.sumOf { it.totalCost }
    val totalProfit = totalPortfolioValue - totalPortfolioCost
    val combinedRealNetWorth = accountsNetBalance + totalPortfolioValue

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = if (isEn) "Total Real Net Worth (Accounts + Assets)" else "ثروت خالص کل (حساب‌ها + دارایی‌ها)",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                )
                Text(
                    text = formatLocalizedAmount(combinedRealNetWorth, currency, language),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onPrimaryContainer
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isEn) {
                            "Assets: ${formatLocalizedAmount(totalPortfolioValue, currency, language)}"
                        } else {
                            "ارزش دارایی‌ها: ${formatLocalizedAmount(totalPortfolioValue, currency, language)}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    if (totalPortfolioCost > 0L) {
                        val sign = if (totalProfit >= 0L) "+" else ""
                        Text(
                            text = "$sign${formatLocalizedAmount(totalProfit, currency, language)}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (totalProfit >= 0L) financeColors.income else financeColors.expense
                        )
                    }
                }
            }
        }

        Button(
            onClick = onAddAssetClick,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("add_portfolio_asset_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isEn) "Add Gold, Currency or Fund" else "افزودن طلا، سکه، ارز یا صندوق",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (assets.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrendingUp,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (isEn) "No investments tracked yet" else "هنوز دارایی غیرنقدی ثبت نشده است",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEn) {
                            "Record gold grams, coins, USD/EUR, or funds to track your real wealth and profit/loss."
                        } else {
                            "طلا (گرم یا سکه)، دلار، یورو یا صندوق‌های سرمایه‌گذاری خود را ثبت کنید تا ارزش روز و سود و زیان کل را ببینید."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            assets.forEach { asset ->
                val isProfit = asset.profitOrLoss >= 0L
                val deltaColor = if (isProfit) financeColors.income else financeColors.expense
                val qtyStr = if (asset.quantity % 1.0 == 0.0) {
                    asset.quantity.toLong().toString()
                } else {
                    String.format(Locale.US, "%.2f", asset.quantity)
                }

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onEditAssetClick(asset) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = asset.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${if (isEn) asset.kind.labelEn else asset.kind.labelFa} • ${formatLocalizedDigits(qtyStr, language)} ${asset.unitLabel}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = asset },
                                modifier = Modifier.size(40.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = if (isEn) "Delete" else "حذف",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = formatLocalizedAmount(asset.currentValue, currency, language),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                if (asset.totalCost > 0L) {
                                    val sign = if (isProfit) "+" else ""
                                    Text(
                                        text = "$sign${formatLocalizedAmount(asset.profitOrLoss, currency, language)} ($sign${formatLocalizedDigits("${asset.profitPercent}", language)}${if (isEn) "%" else "٪"})",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = deltaColor
                                    )
                                }
                            }

                            OutlinedButton(
                                onClick = { onQuickUpdatePrice(asset) },
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                modifier = Modifier.heightIn(min = 40.dp)
                            ) {
                                Icon(Icons.Rounded.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isEn) "Update Price" else "قیمت روز",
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

    pendingDelete?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Asset" else "حذف دارایی",
            message = if (isEn) "Delete \"${target.title}\" from your portfolio?" else "آیا از حذف «${target.title}» از سبد دارایی مطمئن هستید؟",
            onConfirm = {
                pendingDelete = null
                onDeleteAssetConfirmed(target)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PortfolioAssetEditorSheet(
    existing: PortfolioAsset?,
    currency: CurrencyUnit,
    onSave: (PortfolioAsset) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var kind by remember { mutableStateOf(existing?.kind ?: PortfolioAssetKind.GOLD_GRAM) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var quantityInput by remember { mutableStateOf(existing?.quantity?.toString() ?: "") }
    var unitLabel by remember { mutableStateOf(existing?.unitLabel ?: kind.defaultUnitFa) }
    var buyPriceInput by remember { mutableStateOf(existing?.buyUnitPrice?.takeIf { it > 0L }?.toString() ?: "") }
    var currentPriceInput by remember { mutableStateOf(existing?.currentUnitPrice?.takeIf { it > 0L }?.toString() ?: "") }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) {
                    if (isEn) "Add Asset" else "افزودن دارایی جدید"
                } else {
                    if (isEn) "Edit Asset" else "ویرایش دارایی"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PortfolioAssetKind.entries.forEach { option ->
                    FilterChip(
                        selected = kind == option,
                        onClick = {
                            kind = option
                            unitLabel = if (isEn) option.defaultUnitEn else option.defaultUnitFa
                            if (title.isBlank()) {
                                title = if (isEn) option.labelEn else option.labelFa
                            }
                        },
                        label = { Text(if (isEn) option.labelEn else option.labelFa) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(60); error = null },
                label = { Text(if (isEn) "Asset Name" else "نام دارایی (مثلاً: طلای آبشده، دلار نقدی)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = quantityInput,
                    onValueChange = { raw ->
                        quantityInput = PersianCalendarUtils.toEnglishDigits(raw)
                            .replace("٫", ".")
                            .replace(",", ".")
                            .filter { it.isDigit() || it == '.' }
                            .take(12)
                        error = null
                    },
                    label = { Text(if (isEn) "Quantity" else "مقدار / تعداد") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = unitLabel,
                    onValueChange = { unitLabel = it.take(16) },
                    label = { Text(if (isEn) "Unit" else "واحد") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(0.75f)
                )
            }

            OutlinedTextField(
                value = buyPriceInput,
                onValueChange = {
                    buyPriceInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                },
                label = { Text(if (isEn) "Buy Price per Unit (${currency.symbolFa})" else "قیمت خرید هر واحد (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = currentPriceInput,
                onValueChange = {
                    currentPriceInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                    error = null
                },
                label = { Text(if (isEn) "Current Market Price (${currency.symbolFa})" else "قیمت روز هر واحد (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            if (error != null) {
                Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val qty = quantityInput.toDoubleOrNull() ?: 0.0
                    val curPrice = currentPriceInput.toLongOrNull() ?: 0L
                    val buyPrice = buyPriceInput.toLongOrNull() ?: curPrice
                    when {
                        title.trim().isEmpty() -> error = if (isEn) "Enter asset name" else "نام دارایی را وارد کنید"
                        qty <= 0.0 -> error = if (isEn) "Enter valid quantity" else "مقدار معتبر وارد کنید"
                        curPrice <= 0L -> error = if (isEn) "Enter current price" else "قیمت روز را وارد کنید"
                        else -> onSave(
                            PortfolioAsset(
                                id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                                kind = kind,
                                title = title.trim(),
                                quantity = qty,
                                unitLabel = unitLabel.trim().ifBlank { kind.defaultUnitFa },
                                buyUnitPrice = buyPrice,
                                currentUnitPrice = curPrice
                            )
                        )
                    }
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Text(
                    text = if (isEn) "Save Asset" else "ذخیره دارایی",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@Composable
fun UpdateAssetPriceDialog(
    asset: PortfolioAsset,
    currency: CurrencyUnit,
    onConfirm: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    var input by remember { mutableStateOf(asset.currentUnitPrice.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEn) "Update Price: ${asset.title}" else "بروزرسانی قیمت روز «${asset.title}»", fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = { input = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13) },
                label = { Text(if (isEn) "Price per ${asset.unitLabel} (${currency.symbolFa})" else "قیمت هر ${asset.unitLabel} (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            Button(
                onClick = { input.toLongOrNull()?.takeIf { it > 0L }?.let(onConfirm) },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isEn) "Update" else "بروزرسانی", maxLines = 1, softWrap = false)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isEn) "Cancel" else "انصراف") }
        }
    )
}

// =========================================================================
// 2. RECURRING AUTO-TRANSACTIONS SCHEDULER
// =========================================================================

@Composable
fun RecurringSchedulesSection(
    schedules: List<RecurringSchedule>,
    currency: CurrencyUnit,
    onAddClick: () -> Unit,
    onEditClick: (RecurringSchedule) -> Unit,
    onToggleEnabled: (RecurringSchedule, Boolean) -> Unit,
    onRunNow: (RecurringSchedule) -> Unit,
    onDeleteConfirmed: (RecurringSchedule) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current
    var pendingDelete by remember { mutableStateOf<RecurringSchedule?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onAddClick,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("add_recurring_schedule_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isEn) "Add Recurring Schedule" else "افزودن تراکنش تکرارشونده خودکار",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (schedules.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Repeat, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    Text(
                        text = if (isEn) "No recurring schedules yet" else "هنوز زمان‌بندی تکرارشونده‌ای ثبت نشده",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEn) {
                            "Automate monthly rent, internet bills, subscriptions, or salary."
                        } else {
                            "اجاره خانه، اینترنت، اشتراک‌ها یا حقوق ماهانه را تعریف کنید تا سر موعد به‌صورت خودکار ثبت یا یادآوری شوند."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            schedules.forEach { schedule ->
                val cat = CategoryCatalog.byId(schedule.categoryId)
                val accent = if (schedule.type == TransactionType.INCOME) financeColors.income else financeColors.expense
                val nextDateFa = PersianCalendarUtils.epochMillisToJalali(schedule.nextDueEpochMillis).formatFull()

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onEditClick(schedule) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(cat.icon, contentDescription = null, tint = cat.color, modifier = Modifier.size(20.dp))
                                Column {
                                    Text(
                                        text = schedule.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${if (isEn) schedule.frequency.labelEn else schedule.frequency.labelFa} • ${if (schedule.autoRecord) (if (isEn) "Auto-record" else "ثبت خودکار") else (if (isEn) "Reminder" else "یادآوری")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = schedule.enabled,
                                onCheckedChange = { onToggleEnabled(schedule, it) }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = formatLocalizedAmount(schedule.amount, currency, language),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = accent
                                )
                                Text(
                                    text = if (isEn) "Next run: $nextDateFa" else "اجرای بعدی: $nextDateFa",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalAlignment = Alignment.CenterVertically) {
                                OutlinedButton(
                                    onClick = { onRunNow(schedule) },
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(if (isEn) "Run Now" else "ثبت الان", maxLines = 1, softWrap = false)
                                }
                                IconButton(
                                    onClick = { pendingDelete = schedule },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(20.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Recurring Rule" else "حذف تراکنش تکرارشونده",
            message = if (isEn) "Delete \"${target.title}\"?" else "آیا از حذف زمان‌بندی «${target.title}» مطمئن هستید؟",
            onConfirm = {
                pendingDelete = null
                onDeleteConfirmed(target)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RecurringScheduleEditorSheet(
    existing: RecurringSchedule?,
    accounts: List<FinanceAccount>,
    currency: CurrencyUnit,
    onSave: (RecurringSchedule) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var type by remember { mutableStateOf(existing?.type ?: TransactionType.EXPENSE) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var amountInput by remember { mutableStateOf(existing?.amount?.toString() ?: "") }
    var categoryId by remember {
        mutableStateOf(existing?.categoryId ?: CategoryCatalog.forType(type).first().id)
    }
    var accountId by remember {
        mutableStateOf(existing?.accountId?.takeIf { id -> accounts.any { it.id == id } } ?: accounts.firstOrNull()?.id.orEmpty())
    }
    var frequency by remember { mutableStateOf(existing?.frequency ?: RecurrenceFrequency.MONTHLY) }
    var nextDueMillis by remember {
        mutableLongStateOf(existing?.nextDueEpochMillis ?: frequency.nextDueMillis(System.currentTimeMillis()))
    }
    var autoRecord by remember { mutableStateOf(existing?.autoRecord ?: true) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (existing == null) {
                    if (isEn) "New Recurring Schedule" else "زمان‌بندی تکرارشونده جدید"
                } else {
                    if (isEn) "Edit Recurring Schedule" else "ویرایش زمان‌بندی"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = {
                            type = t
                            categoryId = CategoryCatalog.forType(t).first().id
                        },
                        label = { Text(t.labelFa) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80); error = null },
                label = { Text(if (isEn) "Title" else "عنوان (مثلاً: اجاره، اینترنت، حقوق)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = amountInput,
                onValueChange = {
                    amountInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                    error = null
                },
                label = { Text(if (isEn) "Amount (${currency.symbolFa})" else "مبلغ (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                RecurrenceFrequency.entries.forEach { freq ->
                    FilterChip(
                        selected = frequency == freq,
                        onClick = { frequency = freq },
                        label = { Text(if (isEn) freq.labelEn else freq.labelFa) }
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(CategoryCatalog.forType(type), key = { it.id }) { cat ->
                    FilterChip(
                        selected = categoryId == cat.id,
                        onClick = { categoryId = cat.id },
                        label = { Text(cat.nameFa) }
                    )
                }
            }

            if (accounts.isNotEmpty()) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(accounts, key = { it.id }) { acc ->
                        FilterChip(
                            selected = accountId == acc.id,
                            onClick = { accountId = acc.id },
                            label = { Text(acc.name) }
                        )
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = { nextDueMillis -= 86400_000L }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${if (isEn) "Next" else "موعد بعدی"}: ${PersianCalendarUtils.epochMillisToJalali(nextDueMillis).formatFull()}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { nextDueMillis += 86400_000L }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEn) "Auto-record on due date" else "ثبت خودکار در تاریخ سررسید",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = if (isEn) "If off, sends a reminder notification only" else "در صورت خاموش بودن فقط یادآوری ارسال می‌شود",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(checked = autoRecord, onCheckedChange = { autoRecord = it })
            }

            if (error != null) {
                Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val amt = amountInput.toLongOrNull() ?: 0L
                    when {
                        title.trim().isEmpty() -> error = if (isEn) "Enter a title" else "عنوان را وارد کنید"
                        amt <= 0L -> error = if (isEn) "Enter a valid amount" else "مبلغ معتبر وارد کنید"
                        else -> onSave(
                            RecurringSchedule(
                                id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                                title = title.trim(),
                                amount = amt,
                                type = type,
                                categoryId = categoryId,
                                accountId = accountId,
                                frequency = frequency,
                                nextDueEpochMillis = nextDueMillis,
                                autoRecord = autoRecord,
                                enabled = existing?.enabled ?: true
                            )
                        )
                    }
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Text(if (isEn) "Save Schedule" else "ذخیره زمان‌بندی", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

// =========================================================================
// 3. CUSTOM CATEGORIES MANAGER & CREATOR
// =========================================================================

@Composable
fun CustomCategoriesSection(
    categories: List<CustomCategorySpec>,
    onAddClick: () -> Unit,
    onDeleteConfirmed: (CustomCategorySpec) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    var pendingDelete by remember { mutableStateOf<CustomCategorySpec?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Button(
            onClick = onAddClick,
            shape = MaterialTheme.shapes.small,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("add_custom_category_button")
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isEn) "Create Custom Category" else "ساخت دسته‌بندی سفارشی جدید",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (categories.isEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Category, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                    Text(
                        text = if (isEn) "No custom categories yet" else "هنوز دسته‌بندی سفارشی نساخته‌اید",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEn) {
                            "Add personalized income or expense categories with custom icons and colors."
                        } else {
                            "دسته‌بندی‌های دلخواه خود (مثل حیوان خانگی، سفر، کافه، باشگاه...) را با آیکون و رنگ اختصاصی بسازید تا در تمام بخش‌های برنامه نمایش داده شوند."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            categories.forEach { spec ->
                val color = CustomCategorySpec.parseColorHex(spec.colorHex)
                val icon = CustomCategoryIcons.iconForKey(spec.iconKey)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(color.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
                            }
                            Column {
                                Text(spec.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    text = spec.type.labelFa,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { pendingDelete = spec }) {
                            Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            }
        }
    }

    pendingDelete?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Category" else "حذف دسته‌بندی سفارشی",
            message = if (isEn) "Delete custom category \"${target.name}\"?" else "آیا از حذف دسته‌بندی «${target.name}» مطمئن هستید؟",
            onConfirm = {
                pendingDelete = null
                onDeleteConfirmed(target)
            },
            onDismiss = { pendingDelete = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CustomCategoryEditorSheet(
    initialType: TransactionType = TransactionType.EXPENSE,
    onSave: (CustomCategorySpec) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var name by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(initialType) }
    var selectedIconKey by remember { mutableStateOf("star") }
    var selectedColorHex by remember { mutableStateOf(CustomCategoryIcons.paletteHexes.first()) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .imePadding(),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEn) "New Custom Category" else "ساخت دسته‌بندی سفارشی",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TransactionType.entries.forEach { t ->
                    FilterChip(
                        selected = type == t,
                        onClick = { type = t },
                        label = { Text(t.labelFa) }
                    )
                }
            }

            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(36); error = null },
                label = { Text(if (isEn) "Category Name" else "نام دسته‌بندی (مثلاً: کافه، باشگاه، حیوان خانگی)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = if (isEn) "Choose Icon" else "انتخاب آیکون",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            val activeColor = CustomCategorySpec.parseColorHex(selectedColorHex)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomCategoryIcons.options.forEach { (key, icon) ->
                    val isSel = key == selectedIconKey
                    Surface(
                        shape = CircleShape,
                        color = if (isSel) activeColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(if (isSel) 2.dp else 1.dp, if (isSel) activeColor else MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { selectedIconKey = key }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(icon, contentDescription = null, tint = if (isSel) activeColor else MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }

            Text(
                text = if (isEn) "Choose Color" else "انتخاب رنگ",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CustomCategoryIcons.paletteHexes.forEach { hex ->
                    val c = CustomCategorySpec.parseColorHex(hex)
                    val isSel = hex == selectedColorHex
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(c)
                            .clickable { selectedColorHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSel) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }

            if (error != null) {
                Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    if (name.trim().isEmpty()) {
                        error = if (isEn) "Enter category name" else "نام دسته‌بندی را وارد کنید"
                    } else {
                        onSave(
                            CustomCategorySpec(
                                name = name.trim(),
                                type = type,
                                iconKey = selectedIconKey,
                                colorHex = selectedColorHex
                            )
                        )
                    }
                },
                shape = MaterialTheme.shapes.small,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
            ) {
                Text(if (isEn) "Create Category" else "ذخیره دسته‌بندی", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
