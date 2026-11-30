package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.SplitBillCalculator
import com.example.data.SplitExpenseItem
import com.example.data.SplitParticipant
import com.example.data.SplitTransfer
import com.example.model.CurrencyUnit
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SplitBillCalculatorSection(
    currency: CurrencyUnit,
    onRecordMyShareExpense: (title: String, amount: Long) -> Unit,
    onRecordReceivablesToDebts: (List<SplitTransfer>) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current

    val selfParticipant = remember(isEn) {
        SplitParticipant(id = "self", name = if (isEn) "Me" else "من", isSelf = true)
    }
    var participants by remember(selfParticipant) {
        mutableStateOf(
            listOf(
                selfParticipant,
                SplitParticipant(name = if (isEn) "Friend 1" else "دوست ۱"),
                SplitParticipant(name = if (isEn) "Friend 2" else "دوست ۲")
            )
        )
    }
    var newFriendName by remember { mutableStateOf("") }

    var expenses by remember { mutableStateOf<List<SplitExpenseItem>>(emptyList()) }
    var expenseTitle by remember { mutableStateOf("") }
    var expenseAmountInput by remember { mutableStateOf("") }
    var selectedPayerId by remember { mutableStateOf("self") }
    var includedIds by remember { mutableStateOf(participants.map { it.id }.toSet()) }

    val splitResult = remember(participants, expenses) {
        SplitBillCalculator.calculate(participants, expenses)
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Group Members Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Rounded.Groups, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text(
                        text = if (isEn) "Trip / Group Members" else "اعضای جمع یا سفر",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    participants.forEach { member ->
                        InputChip(
                            selected = true,
                            onClick = {
                                if (!member.isSelf && participants.size > 2) {
                                    participants = participants.filterNot { it.id == member.id }
                                    includedIds = (includedIds - member.id).ifEmpty { setOf("self") }
                                    if (selectedPayerId == member.id) selectedPayerId = "self"
                                }
                            },
                            label = { Text(member.name) },
                            trailingIcon = if (!member.isSelf && participants.size > 2) {
                                {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = if (isEn) "Remove" else "حذف",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            } else null
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newFriendName,
                        onValueChange = { newFriendName = it.take(30) },
                        label = { Text(if (isEn) "Add person name" else "نام همسفر / دوست جدید") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            val clean = newFriendName.trim()
                            if (clean.isNotEmpty()) {
                                val added = SplitParticipant(name = clean)
                                participants = participants + added
                                includedIds = includedIds + added.id
                                newFriendName = ""
                            }
                        },
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        modifier = Modifier.heightIn(min = 52.dp)
                    ) {
                        Icon(Icons.Rounded.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }

        // 2. Add Shared Expense Card
        Surface(
            shape = MaterialTheme.shapes.large,
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = if (isEn) "Add Shared Expense" else "ثبت هزینه مشترک",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )

                OutlinedTextField(
                    value = expenseTitle,
                    onValueChange = { expenseTitle = it.take(60) },
                    label = { Text(if (isEn) "Expense (e.g., Dinner, Fuel)" else "عنوان (مثلاً: شام، بنزین، ویلا)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = expenseAmountInput,
                    onValueChange = {
                        expenseAmountInput = PersianCalendarUtils.toEnglishDigits(it).filter(Char::isDigit).take(13)
                    },
                    label = { Text(if (isEn) "Amount (${currency.symbolFa})" else "مبلغ کل (${currency.symbolFa})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (isEn) "Paid by:" else "چه کسی پرداخت کرد؟",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    participants.forEach { member ->
                        FilterChip(
                            selected = selectedPayerId == member.id,
                            onClick = { selectedPayerId = member.id },
                            label = { Text(member.name) }
                        )
                    }
                }

                Text(
                    text = if (isEn) "Split between:" else "تقسیم بین چه کسانی؟",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    participants.forEach { member ->
                        val isIncluded = includedIds.contains(member.id)
                        FilterChip(
                            selected = isIncluded,
                            onClick = {
                                val next = if (isIncluded) includedIds - member.id else includedIds + member.id
                                if (next.isNotEmpty()) includedIds = next
                            },
                            label = { Text(member.name) }
                        )
                    }
                }

                Button(
                    onClick = {
                        val amt = expenseAmountInput.toLongOrNull() ?: 0L
                        if (amt > 0L && includedIds.isNotEmpty()) {
                            expenses = expenses + SplitExpenseItem(
                                title = expenseTitle.trim().ifBlank { if (isEn) "Shared Expense" else "هزینه مشترک" },
                                amount = amt,
                                paidById = selectedPayerId,
                                participantIds = includedIds
                            )
                            expenseTitle = ""
                            expenseAmountInput = ""
                        }
                    },
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("split_add_expense_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Add to Split" else "افزودن به محاسبه دُنگ",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 3. Recorded Shared Expenses & Settlement Plan
        if (expenses.isNotEmpty()) {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isEn) "Settlement Summary" else "تسویه نهایی دُنگ",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = formatLocalizedAmount(splitResult.totalSpent, currency, language),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    expenses.forEach { item ->
                        val payerName = participants.firstOrNull { it.id == item.paidById }?.name ?: ""
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    text = if (isEn) "Paid by $payerName" else "پرداخت‌کننده: $payerName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = formatLocalizedAmount(item.amount, currency, language),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            IconButton(
                                onClick = { expenses = expenses.filterNot { it.id == item.id } },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Icon(Icons.Rounded.DeleteOutline, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                    if (splitResult.settlements.isEmpty()) {
                        Text(
                            text = if (isEn) "Everyone is even! No transfers needed." else "حساب همه اعضای جمع کاملاً تسویه است!",
                            style = MaterialTheme.typography.bodySmall,
                            color = financeColors.income,
                            fontWeight = FontWeight.SemiBold
                        )
                    } else {
                        splitResult.settlements.forEach { transfer ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(transfer.fromParticipant.name, fontWeight = FontWeight.Bold)
                                        Icon(Icons.AutoMirrored.Rounded.ArrowForward, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Text(transfer.toParticipant.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.primary)
                                    }
                                    Text(
                                        text = formatLocalizedAmount(transfer.amount, currency, language),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }

                    // One-tap integration buttons into Finora ledger & debts
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (splitResult.selfShare > 0L) {
                            Button(
                                onClick = {
                                    val label = if (isEn) "My Split Bill Share" else "سهم دُنگ من"
                                    onRecordMyShareExpense(label, splitResult.selfShare)
                                },
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isEn) "Log My Share" else "ثبت سهم من در خرج",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val owedToMe = splitResult.settlements.filter { it.toParticipant.isSelf }
                        if (owedToMe.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { onRecordReceivablesToDebts(owedToMe) },
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = if (isEn) "Save Receivables" else "ثبت طلب در بدهی/طلب",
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
}
