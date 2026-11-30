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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DebtRecord
import com.example.data.DebtRecordKind
import com.example.model.CurrencyUnit
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits

@Composable
fun DebtsAndInstallmentsSection(
    records: List<DebtRecord>,
    currency: CurrencyUnit,
    onAddClick: () -> Unit,
    onRecordPayment: (DebtRecord) -> Unit,
    onEditClick: (DebtRecord) -> Unit,
    onDeleteConfirmed: (DebtRecord) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current
    var pendingDelete by remember { mutableStateOf<DebtRecord?>(null) }

    val activeOutgoing = records.filter { !it.isSettled && it.kind.isOutgoingMoney }.sumOf { it.remainingAmount }
    val activeIncoming = records.filter { !it.isSettled && !it.kind.isOutgoingMoney }.sumOf { it.remainingAmount }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Summary KPI Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = financeColors.expense.copy(alpha = 0.12f),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isEn) "Total Payable" else "بدهی، قسط و چک دادنی",
                        style = MaterialTheme.typography.labelSmall,
                        color = financeColors.expense,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatLocalizedAmount(activeOutgoing, currency, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = financeColors.income.copy(alpha = 0.12f),
                modifier = Modifier.weight(1f)
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = if (isEn) "Total Receivable" else "طلب و چک دریافتی",
                        style = MaterialTheme.typography.labelSmall,
                        color = financeColors.income,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = formatLocalizedAmount(activeIncoming, currency, language),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Button(
            onClick = onAddClick,
            shape = MaterialTheme.shapes.small,
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag("add_debt_record_button")
        ) {
            Icon(imageVector = Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = if (isEn) "Add Debt, Check or Installment" else "افزودن قسط، چک یا بدهی/طلب",
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (records.isEmpty()) {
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
                        imageVector = Icons.Rounded.Receipt,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (isEn) "No debts, checks, or loans yet" else "هنوز قسط، چک یا بدهی ثبت نشده است",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEn) {
                            "Track loans, checks, and who owes whom with automatic due-date reminders."
                        } else {
                            "اقساط وام، چک‌های صیادی و حساب‌کتاب با اطرافیان را ثبت کنید تا قبل از سررسید به شما یادآوری شود."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            records.forEach { rec ->
                val accent = if (rec.isSettled) {
                    MaterialTheme.colorScheme.primary
                } else if (rec.kind.isOutgoingMoney) {
                    financeColors.expense
                } else {
                    financeColors.income
                }
                val dueDateFa = PersianCalendarUtils.epochMillisToJalali(rec.dueDateEpochMillis).formatFull()
                val isOverdue = !rec.isSettled && rec.dueDateEpochMillis < System.currentTimeMillis()

                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(
                        1.dp,
                        if (isOverdue) financeColors.expense.copy(alpha = 0.6f)
                        else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable { onEditClick(rec) }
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
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = accent.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        text = if (isEn) rec.kind.labelEn else rec.kind.labelFa,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                                Text(
                                    text = rec.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = { pendingDelete = rec },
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

                        if (rec.counterparty.isNotBlank()) {
                            Text(
                                text = if (isEn) "Party: ${rec.counterparty}" else "طرف حساب / بانک: ${rec.counterparty}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (rec.isSettled) {
                                    if (isEn) "Settled" else "تسویه کامل شد"
                                } else {
                                    if (isEn) "Remaining: ${formatLocalizedAmount(rec.remainingAmount, currency, language)}"
                                    else "مانده: ${formatLocalizedAmount(rec.remainingAmount, currency, language)}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = accent
                            )
                            Text(
                                text = if (isEn) "Due: $dueDateFa" else "سررسید: $dueDateFa",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isOverdue) financeColors.expense else MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = if (isOverdue) FontWeight.Bold else FontWeight.Normal
                            )
                        }

                        LinearProgressIndicator(
                            progress = { rec.progressRatio },
                            color = accent,
                            trackColor = accent.copy(alpha = 0.16f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append(formatLocalizedDigits("${rec.percentComplete}", language))
                                    append(if (isEn) "% paid" else "٪ تسویه شده")
                                    if (rec.kind == DebtRecordKind.INSTALLMENT && rec.installmentCount > 1) {
                                        val paidF = formatLocalizedDigits("${rec.paidInstallments}", language)
                                        val totF = formatLocalizedDigits("${rec.installmentCount}", language)
                                        append(if (isEn) " • $paidF/$totF inst." else " • قسط $paidF از $totF")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!rec.isSettled) {
                                OutlinedButton(
                                    onClick = { onRecordPayment(rec) },
                                    shape = MaterialTheme.shapes.small,
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.heightIn(min = 40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Payments,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (rec.kind.isOutgoingMoney) {
                                            if (isEn) "Record Payment" else "ثبت پرداخت"
                                        } else {
                                            if (isEn) "Mark Received" else "ثبت وصول"
                                        },
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = financeColors.income,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (isEn) "Completed" else "تسویه‌شده",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = financeColors.income
                                    )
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
            title = if (isEn) "Delete Record" else "حذف رکورد بدهی / قسط",
            message = if (isEn) {
                "Are you sure you want to delete \"${target.title}\"?"
            } else {
                "آیا از حذف «${target.title}» مطمئن هستید؟ این عمل قابل بازگشت نیست."
            },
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
fun DebtRecordEditorSheet(
    existing: DebtRecord?,
    currency: CurrencyUnit,
    onSave: (DebtRecord) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedKind by remember { mutableStateOf(existing?.kind ?: DebtRecordKind.INSTALLMENT) }
    var title by remember { mutableStateOf(existing?.title ?: "") }
    var counterparty by remember { mutableStateOf(existing?.counterparty ?: "") }
    var totalInput by remember { mutableStateOf(existing?.totalAmount?.toString() ?: "") }
    var paidInput by remember { mutableStateOf(existing?.paidAmount?.takeIf { it > 0L }?.toString() ?: "") }
    var installmentCountInput by remember { mutableStateOf((existing?.installmentCount ?: 12).toString()) }
    var remindDaysInput by remember { mutableStateOf((existing?.remindDaysBefore ?: 2).toString()) }
    var dueDateMillis by remember {
        mutableLongStateOf(existing?.dueDateEpochMillis ?: (System.currentTimeMillis() + 7L * 86400_000L))
    }
    var note by remember { mutableStateOf(existing?.note ?: "") }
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
                    if (isEn) "New Debt, Check or Loan" else "ثبت قسط، چک یا بدهی/طلب جدید"
                } else {
                    if (isEn) "Edit Record" else "ویرایش رکورد"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                DebtRecordKind.entries.forEach { kind ->
                    FilterChip(
                        selected = selectedKind == kind,
                        onClick = { selectedKind = kind },
                        label = { Text(if (isEn) kind.labelEn else kind.labelFa) }
                    )
                }
            }

            OutlinedTextField(
                value = title,
                onValueChange = { title = it.take(80); error = null },
                label = { Text(if (isEn) "Title" else "عنوان (مثلاً: قسط وام مسکن، چک اجاره)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = counterparty,
                onValueChange = { counterparty = it.take(60) },
                label = { Text(if (isEn) "Person / Bank (Optional)" else "طرف حساب یا نام بانک (اختیاری)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = totalInput,
                onValueChange = {
                    totalInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                    error = null
                },
                label = { Text(if (isEn) "Total Amount (${currency.symbolFa})" else "مبلغ کل (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = paidInput,
                    onValueChange = {
                        paidInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                    },
                    label = { Text(if (isEn) "Already Paid" else "پرداخت‌شده فعلی") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                if (selectedKind == DebtRecordKind.INSTALLMENT) {
                    OutlinedTextField(
                        value = installmentCountInput,
                        onValueChange = {
                            installmentCountInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(3)
                        },
                        label = { Text(if (isEn) "Total Inst." else "تعداد اقساط") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(0.75f)
                    )
                }
            }

            // Due Date stepper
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
                    IconButton(onClick = { dueDateMillis -= 86400_000L }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "${if (isEn) "Due" else "سررسید"}: ${PersianCalendarUtils.epochMillisToJalali(dueDateMillis).formatFull()}",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    IconButton(onClick = { dueDateMillis += 86400_000L }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                OutlinedTextField(
                    value = remindDaysInput,
                    onValueChange = {
                        remindDaysInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(2)
                    },
                    label = { Text(if (isEn) "Remind days before" else "یادآوری (چند روز قبل)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(120) },
                    label = { Text(if (isEn) "Note" else "یادداشت") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.weight(1.2f)
                )
            }

            if (error != null) {
                Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }

            Button(
                onClick = {
                    val total = totalInput.toLongOrNull() ?: 0L
                    val paid = paidInput.toLongOrNull() ?: 0L
                    val instCount = (installmentCountInput.toIntOrNull() ?: 1).coerceAtLeast(1)
                    val remindDays = (remindDaysInput.toIntOrNull() ?: 2).coerceIn(0, 30)
                    when {
                        title.trim().isEmpty() -> error = if (isEn) "Enter a title" else "عنوان را وارد کنید"
                        total <= 0L -> error = if (isEn) "Enter a valid amount" else "مبلغ معتبر وارد کنید"
                        else -> onSave(
                            DebtRecord(
                                id = existing?.id ?: java.util.UUID.randomUUID().toString(),
                                kind = selectedKind,
                                title = title.trim(),
                                counterparty = counterparty.trim(),
                                totalAmount = total,
                                paidAmount = paid.coerceIn(0L, total),
                                installmentCount = if (selectedKind == DebtRecordKind.INSTALLMENT) instCount else 1,
                                paidInstallments = existing?.paidInstallments ?: 0,
                                dueDateEpochMillis = dueDateMillis,
                                remindDaysBefore = remindDays,
                                note = note.trim(),
                                isSettled = paid >= total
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
                    text = if (isEn) "Save Record" else "ذخیره",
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
fun DebtPaymentDialog(
    record: DebtRecord,
    currency: CurrencyUnit,
    onConfirm: (paymentAmount: Long, alsoCreateTransaction: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    var amountInput by remember { mutableStateOf(record.suggestedSingleInstallmentAmount.toString()) }
    var alsoAddTx by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (record.kind.isOutgoingMoney) {
                    if (isEn) "Record Payment" else "ثبت پرداخت برای «${record.title}»"
                } else {
                    if (isEn) "Record Receipt" else "ثبت وصول برای «${record.title}»"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isEn) {
                        "Remaining: ${formatLocalizedAmount(record.remainingAmount, currency, language)}"
                    } else {
                        "مبلغ باقی‌مانده: ${formatLocalizedAmount(record.remainingAmount, currency, language)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                        error = null
                    },
                    label = { Text(if (isEn) "Payment Amount (${currency.symbolFa})" else "مبلغ پرداختی (${currency.symbolFa})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { alsoAddTx = !alsoAddTx }
                ) {
                    Checkbox(checked = alsoAddTx, onCheckedChange = { alsoAddTx = it })
                    Text(
                        text = if (record.kind.isOutgoingMoney) {
                            if (isEn) "Also record as Expense transaction" else "به‌صورت خودکار در هزینه‌های ماه ثبت شود"
                        } else {
                            if (isEn) "Also record as Income transaction" else "به‌صورت خودکار در درآمدهای ماه ثبت شود"
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (error != null) {
                    Text(text = error!!, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amt = amountInput.toLongOrNull() ?: 0L
                    if (amt <= 0L) {
                        error = if (isEn) "Enter a valid amount" else "مبلغ معتبر وارد کنید"
                    } else {
                        onConfirm(amt, alsoAddTx)
                    }
                },
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(
                    text = if (isEn) "Confirm" else "ثبت",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Cancel" else "انصراف")
            }
        }
    )
}
