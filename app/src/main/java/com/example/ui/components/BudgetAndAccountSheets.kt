package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccountType
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.util.PersianCalendarUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BudgetEditorSheet(
    initialCategoryId: String?,
    initialLimit: Long?,
    yearMonth: String,
    currency: CurrencyUnit,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (categoryId: String, limitAmount: Long) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedCategoryId by remember {
        mutableStateOf(initialCategoryId ?: CategoryCatalog.expenseCategories.first().id)
    }
    var limitInput by remember {
        mutableStateOf(initialLimit?.toString() ?: "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val parsedLimit = PersianCalendarUtils.toEnglishDigits(limitInput)
        .filter { it.isDigit() }
        .toLongOrNull() ?: 0L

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
                .imePadding()
        ) {
            Text(
                text = "تنظیم بودجه ${PersianCalendarUtils.formatYearMonthTitle(yearMonth)}",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "انتخاب دسته‌بندی هزینه",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CategoryCatalog.expenseCategories.forEach { cat ->
                    val isSelected = selectedCategoryId == cat.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isSelected) cat.color.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(
                            if (isSelected) 1.5.dp else 1.dp,
                            if (isSelected) cat.color else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable(enabled = initialCategoryId == null) {
                                selectedCategoryId = cat.id
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = cat.icon,
                                contentDescription = null,
                                tint = cat.color,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = cat.nameFa,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
            OutlinedTextField(
                value = limitInput,
                onValueChange = {
                    limitInput = PersianCalendarUtils.toEnglishDigits(it).filter { c -> c.isDigit() }.take(13)
                    errorMsg = null
                },
                label = { Text("سقف بودجه ماهانه (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = if (parsedLimit > 0L) {
                    { Text(PersianCalendarUtils.formatAmount(parsedLimit, currency.symbolFa)) }
                } else null,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("budget_limit_input")
            )

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Text(text = errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = {
                    if (parsedLimit <= 0L) {
                        errorMsg = "لطفاً سقف بودجه معتبر وارد کنید."
                    } else {
                        onSave(selectedCategoryId, parsedLimit)
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_budget_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AccountEditorSheet(
    existingAccount: FinanceAccount?,
    currency: CurrencyUnit,
    isSubmitting: Boolean,
    onDismiss: () -> Unit,
    onSave: (
        accountId: String?,
        name: String,
        accountType: AccountType,
        initialBalance: Long,
        colorHex: String
    ) -> Unit,
    onDelete: ((String) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val swatchHexes = listOf("#0D5C4D", "#C68B2C", "#2C6E9B", "#C84336", "#7A4E8C", "#2D8A68")

    var nameInput by remember { mutableStateOf(existingAccount?.name ?: "") }
    var selectedType by remember { mutableStateOf(existingAccount?.parsedType() ?: AccountType.BANK) }
    var balanceInput by remember { mutableStateOf(existingAccount?.initialBalance?.toString() ?: "0") }
    var selectedColorHex by remember { mutableStateOf(existingAccount?.colorHex ?: swatchHexes.first()) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val parsedBalance = PersianCalendarUtils.toEnglishDigits(balanceInput)
        .filter { it.isDigit() || it == '-' }
        .toLongOrNull() ?: 0L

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
                .imePadding()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (existingAccount == null) "افزودن حساب جدید" else "ویرایش حساب",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                if (existingAccount != null && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isSubmitting
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = nameInput,
                onValueChange = { nameInput = it.take(60); errorMsg = null },
                label = { Text("نام حساب یا کارت") },
                placeholder = { Text("مثلاً: کارت بانک سامان، پس‌انداز سفر") },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_name_input")
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "نوع حساب", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                AccountType.entries.forEach { type ->
                    FilterChip(
                        selected = selectedType == type,
                        onClick = { selectedType = type },
                        label = { Text(type.labelFa) },
                        leadingIcon = {
                            Icon(
                                imageVector = type.icon,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            OutlinedTextField(
                value = balanceInput,
                onValueChange = {
                    balanceInput = PersianCalendarUtils.toEnglishDigits(it)
                        .filter { c -> c.isDigit() || c == '-' }
                        .take(14)
                },
                label = { Text("موجودی اولیه (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = {
                    Text(PersianCalendarUtils.formatAmount(parsedBalance, currency.symbolFa))
                },
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("account_balance_input")
            )

            Spacer(modifier = Modifier.height(14.dp))
            Text(text = "رنگ کارت", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                swatchHexes.forEach { hex ->
                    val swatchColor = parseHexColor(hex)
                    val isSelected = selectedColorHex.equals(hex, ignoreCase = true)
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(swatchColor)
                            .then(
                                if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                            .clickable { selectedColorHex = hex },
                        contentAlignment = Alignment.Center
                    ) {
                        if (isSelected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(text = errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = {
                    if (nameInput.trim().isEmpty()) {
                        errorMsg = "لطفاً نام حساب را وارد کنید."
                    } else {
                        onSave(
                            existingAccount?.id,
                            nameInput.trim(),
                            selectedType,
                            parsedBalance,
                            selectedColorHex
                        )
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_account_button")
            ) {
                if (isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.onPrimary,
                        strokeWidth = 2.dp
                    )
                } else {
                    Text(stringResource(R.string.save), fontWeight = FontWeight.Bold)
                }
            }
            Spacer(modifier = Modifier.height(20.dp))
        }
    }

    if (showDeleteConfirm && existingAccount != null && onDelete != null) {
        DeleteConfirmationDialog(
            title = "حذف حساب",
            message = "آیا از حذف حساب «${existingAccount.name}» مطمئن هستید؟ این عمل قابل بازگشت نیست.",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingAccount.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
