package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.TransactionType
import com.example.sms.BankSmsCurrencyMode
import com.example.sms.BankSmsParser
import com.example.sms.BankSmsRule
import com.example.sms.BankSmsStore
import com.example.sms.ParsedBankSms
import com.example.ui.theme.LocalFinanceColors
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits

@Composable
fun BankSmsAutoTrackCard(
    autoEnabled: Boolean,
    hasSmsPermission: Boolean,
    rules: List<BankSmsRule>,
    accounts: List<FinanceAccount>,
    importedCount: Int,
    onToggleAutoEnabled: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit,
    onAddRuleClick: () -> Unit,
    onEditRuleClick: (BankSmsRule) -> Unit,
    onToggleRuleEnabled: (BankSmsRule, Boolean) -> Unit,
    onDeleteRuleConfirmed: (String) -> Unit,
    onOpenTestSmsSheet: () -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current
    var pendingDeleteRule by remember { mutableStateOf<BankSmsRule?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("bank_sms_auto_track_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Sms,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isEn) "Automatic Bank SMS Tracking" else "ثبت خودکار از پیامک بانک",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isEn) {
                            "Add your bank sender number with sample deposit & withdrawal texts to auto-log transactions."
                        } else {
                            "سرشماره بانک و نمونه پیامک واریز و برداشت را وارد کنید تا تراکنش‌ها خودکار ثبت شوند."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Master Auto-Tracking Toggle
            Surface(
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isEn) "Auto-record incoming bank SMS" else "ثبت خودکار پیامک‌های بانکی",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                        val statusText = when {
                            autoEnabled && hasSmsPermission -> {
                                val countStr = formatLocalizedDigits(importedCount.toString(), language)
                                if (isEn) "Active • $countStr auto-recorded"
                                else "فعال • $countStr تراکنش ثبت‌شده"
                            }
                            autoEnabled && !hasSmsPermission -> {
                                if (isEn) "SMS receive permission required"
                                else "نیازمند دسترسی دریافت پیامک"
                            }
                            else -> {
                                if (isEn) "Paused — enable to listen for configured banks"
                                else "غیرفعال — برای ثبت خودکار فعال کنید"
                            }
                        }
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (autoEnabled && hasSmsPermission) {
                                financeColors.income
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Switch(
                        checked = autoEnabled && hasSmsPermission,
                        onCheckedChange = { checked ->
                            if (checked && !hasSmsPermission) {
                                onRequestSmsPermission()
                            } else {
                                onToggleAutoEnabled(checked)
                            }
                        },
                        modifier = Modifier.testTag("bank_sms_master_switch")
                    )
                }
            }

            if (autoEnabled && !hasSmsPermission) {
                OutlinedButton(
                    onClick = onRequestSmsPermission,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 44.dp)
                        .testTag("grant_sms_permission_button")
                ) {
                    Text(
                        text = if (isEn) "Grant SMS Receive Permission" else "اعطای دسترسی دریافت پیامک",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Configured Banks List
            if (rules.isEmpty()) {
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.6f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = if (isEn) {
                            "No bank rules yet. Tap \"Add Bank\" to set up BluBank or any other bank."
                        } else {
                            "هنوز هیچ سرشماره بانکی تعریف نشده است. با دکمه «افزودن بانک» سرشماره و نمونه متن بانکتان را اضافه کنید."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    rules.forEach { rule ->
                        val linkedAccount = accounts.firstOrNull { it.id == rule.targetAccountId }
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AccountBalance,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rule.bankName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = rule.senderNumbers.joinToString("، "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (linkedAccount != null) {
                                        Text(
                                            text = if (isEn) "Account: ${linkedAccount.name}" else "حساب: ${linkedAccount.name}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                Switch(
                                    checked = rule.enabled,
                                    onCheckedChange = { onToggleRuleEnabled(rule, it) }
                                )
                                IconButton(
                                    onClick = { onEditRuleClick(rule) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Edit,
                                        contentDescription = if (isEn) "Edit bank rule" else "ویرایش",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { pendingDeleteRule = rule },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isEn) "Delete bank rule" else "حذف",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = onAddRuleClick,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("add_bank_sms_rule_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Add Bank" else "افزودن بانک",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onOpenTestSmsSheet,
                    enabled = rules.isNotEmpty(),
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("test_bank_sms_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MarkEmailRead,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isEn) "Test SMS" else "تست پیامک",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }

    pendingDeleteRule?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Bank Rule" else "حذف سرشماره بانک",
            message = if (isEn) {
                "Are you sure you want to delete the auto-tracking rule for \"${target.bankName}\"?"
            } else {
                "آیا از حذف قانون پیامک خودکار «${target.bankName}» مطمئن هستید؟"
            },
            onConfirm = {
                pendingDeleteRule = null
                onDeleteRuleConfirmed(target.id)
            },
            onDismiss = { pendingDeleteRule = null }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankSmsRuleEditorSheet(
    existingRule: BankSmsRule?,
    accounts: List<FinanceAccount>,
    appCurrency: CurrencyUnit,
    onDismiss: () -> Unit,
    onSave: (BankSmsRule) -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var bankName by remember(existingRule) { mutableStateOf(existingRule?.bankName.orEmpty()) }
    var sendersText by remember(existingRule) {
        mutableStateOf(existingRule?.senderNumbers?.joinToString(", ").orEmpty())
    }
    var withdrawalSample by remember(existingRule) {
        mutableStateOf(existingRule?.withdrawalSample.orEmpty())
    }
    var depositSample by remember(existingRule) {
        mutableStateOf(existingRule?.depositSample.orEmpty())
    }
    var currencyMode by remember(existingRule) {
        mutableStateOf(existingRule?.currencyMode ?: BankSmsCurrencyMode.AUTO)
    }
    var selectedAccountId by remember(existingRule) {
        mutableStateOf(
            existingRule?.targetAccountId?.takeIf { id -> accounts.any { it.id == id } }
                ?: accounts.firstOrNull()?.id
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    // Live preview verification against both sample texts
    val draftRule = BankSmsRule(
        id = existingRule?.id ?: "preview",
        bankName = bankName.trim().ifBlank { "بانک" },
        senderNumbers = BankSmsStore.parseSenderInput(sendersText),
        depositSample = depositSample,
        withdrawalSample = withdrawalSample,
        currencyMode = currencyMode,
        targetAccountId = selectedAccountId,
        enabled = true
    )
    val withdrawalPreview = remember(withdrawalSample, depositSample, currencyMode, appCurrency) {
        if (withdrawalSample.isNotBlank()) {
            BankSmsParser.parseWithRule(withdrawalSample, draftRule, appCurrency)
        } else null
    }
    val depositPreview = remember(depositSample, withdrawalSample, currencyMode, appCurrency) {
        if (depositSample.isNotBlank()) {
            BankSmsParser.parseWithRule(depositSample, draftRule, appCurrency)
        } else null
    }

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
                text = if (existingRule == null) {
                    if (isEn) "Add Bank SMS Rule" else "افزودن سرشماره بانک"
                } else {
                    if (isEn) "Edit Bank SMS Rule" else "ویرایش سرشماره بانک"
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            // 1-tap BluBank quick template chip
            if (existingRule == null) {
                AssistChip(
                    onClick = {
                        bankName = BankSmsStore.BLUBANK_NAME
                        sendersText = BankSmsStore.BLUBANK_DEFAULT_SENDERS
                        withdrawalSample = BankSmsStore.BLUBANK_WITHDRAWAL_SAMPLE
                        depositSample = BankSmsStore.BLUBANK_DEPOSIT_SAMPLE
                        currencyMode = BankSmsCurrencyMode.AUTO
                        errorMsg = null
                    },
                    label = {
                        Text(
                            text = if (isEn) "Fill BluBank Sample" else "پر کردن سریع با نمونه بلوبانک",
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    },
                    modifier = Modifier.testTag("fill_blubank_template_chip")
                )
            }

            OutlinedTextField(
                value = bankName,
                onValueChange = { bankName = it.take(60); errorMsg = null },
                label = { Text(if (isEn) "Bank name *" else "نام بانک *") },
                placeholder = { Text(if (isEn) "e.g. BluBank, Mellat, Saman" else "مثلاً: بلوبانک، بانک ملت، سامان") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_sms_name_input")
            )

            OutlinedTextField(
                value = sendersText,
                onValueChange = { sendersText = it.take(180); errorMsg = null },
                label = { Text(if (isEn) "Sender number(s) or ID *" else "سرشماره یا نام فرستنده پیامک *") },
                placeholder = { Text(if (isEn) "e.g. Blu, +983000..." else "مثلاً: Blu, +983000... (چند مورد با ویرگول)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_sms_sender_input")
            )

            if (accounts.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isEn) "Linked Finora Account" else "حساب متصل در فینورا",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(accounts, key = { it.id }) { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = {
                                    Text(
                                        text = acc.name,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (isEn) "SMS Amount Unit" else "واحد مبلغ در پیامک بانک",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(BankSmsCurrencyMode.entries) { mode ->
                        FilterChip(
                            selected = currencyMode == mode,
                            onClick = { currencyMode = mode },
                            label = {
                                Text(
                                    text = if (isEn) mode.labelEn else mode.labelFa,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = withdrawalSample,
                onValueChange = { withdrawalSample = it.take(600); errorMsg = null },
                label = { Text(if (isEn) "Sample withdrawal SMS *" else "متن نمونه پیامک برداشت *") },
                placeholder = { Text(BankSmsStore.BLUBANK_WITHDRAWAL_SAMPLE) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_sms_withdrawal_sample_input")
            )

            OutlinedTextField(
                value = depositSample,
                onValueChange = { depositSample = it.take(600); errorMsg = null },
                label = { Text(if (isEn) "Sample deposit SMS *" else "متن نمونه پیامک واریز *") },
                placeholder = { Text(BankSmsStore.BLUBANK_DEPOSIT_SAMPLE) },
                minLines = 3,
                maxLines = 6,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bank_sms_deposit_sample_input")
            )

            // Live Sample Verification Feedback
            if (withdrawalSample.isNotBlank() || depositSample.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (isEn) "Smart Pattern Check" else "نتیجه یادگیری هوشمند الگو",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold
                        )
                        if (withdrawalSample.isNotBlank()) {
                            SampleCheckRow(
                                label = if (isEn) "Withdrawal" else "برداشت",
                                expectedType = TransactionType.EXPENSE,
                                parsed = withdrawalPreview,
                                appCurrency = appCurrency,
                                language = language,
                                okColor = financeColors.income
                            )
                        }
                        if (depositSample.isNotBlank()) {
                            SampleCheckRow(
                                label = if (isEn) "Deposit" else "واریز",
                                expectedType = TransactionType.INCOME,
                                parsed = depositPreview,
                                appCurrency = appCurrency,
                                language = language,
                                okColor = financeColors.income
                            )
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Text(
                    text = errorMsg!!,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.4f)
                        .heightIn(min = 50.dp)
                ) {
                    Text(
                        text = if (isEn) "Cancel" else "انصراف",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Button(
                    onClick = {
                        val senders = BankSmsStore.parseSenderInput(sendersText)
                        when {
                            bankName.trim().length < 2 -> {
                                errorMsg = if (isEn) "Enter bank name." else "لطفاً نام بانک را وارد کنید."
                            }
                            senders.isEmpty() -> {
                                errorMsg = if (isEn) "Enter at least one sender number or ID." else "لطفاً حداقل یک سرشماره یا نام فرستنده وارد کنید."
                            }
                            withdrawalSample.isBlank() && depositSample.isBlank() -> {
                                errorMsg = if (isEn) "Paste at least one sample SMS." else "لطفاً حداقل یک نمونه پیامک واریز یا برداشت وارد کنید."
                            }
                            else -> {
                                onSave(
                                    BankSmsRule(
                                        id = existingRule?.id ?: draftRule.id.takeIf { it != "preview" }
                                            ?: BankSmsRule(bankName = "", senderNumbers = emptyList(), depositSample = "", withdrawalSample = "").id,
                                        bankName = bankName.trim(),
                                        senderNumbers = senders,
                                        depositSample = depositSample.trim(),
                                        withdrawalSample = withdrawalSample.trim(),
                                        currencyMode = currencyMode,
                                        targetAccountId = selectedAccountId,
                                        enabled = existingRule?.enabled ?: true
                                    )
                                )
                            }
                        }
                    },
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    modifier = Modifier
                        .weight(0.6f)
                        .heightIn(min = 50.dp)
                        .testTag("save_bank_sms_rule_button")
                ) {
                    Text(
                        text = if (isEn) "Save Bank Rule" else "ذخیره قانون بانک",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SampleCheckRow(
    label: String,
    expectedType: TransactionType,
    parsed: ParsedBankSms?,
    appCurrency: CurrencyUnit,
    language: AppLanguage,
    okColor: androidx.compose.ui.graphics.Color
) {
    val isEn = language == AppLanguage.EN
    val isOk = parsed != null && parsed.type == expectedType && parsed.finalAmount > 0L
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = if (isOk) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
            contentDescription = null,
            tint = if (isOk) okColor else MaterialTheme.colorScheme.error,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = if (isOk && parsed != null) {
                val amt = formatLocalizedAmount(parsed.finalAmount, appCurrency, language, masked = false)
                if (isEn) "$label detected: $amt" else "$label تشخیص داده شد: $amt"
            } else {
                if (isEn) "Could not detect $label amount yet" else "مبلغ یا نوع $label هنوز تشخیص داده نشد"
            },
            style = MaterialTheme.typography.bodySmall,
            color = if (isOk) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.error
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TestBankSmsSheet(
    rules: List<BankSmsRule>,
    appCurrency: CurrencyUnit,
    onDismiss: () -> Unit,
    onImportParsed: (ParsedBankSms) -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var senderInput by remember {
        mutableStateOf(rules.firstOrNull()?.senderNumbers?.firstOrNull().orEmpty())
    }
    var smsBody by remember { mutableStateOf("") }

    val parsed = remember(senderInput, smsBody, rules, appCurrency) {
        if (smsBody.isBlank()) null
        else BankSmsParser.parseSms(
            sender = senderInput.trim().takeIf { it.isNotEmpty() },
            body = smsBody,
            rules = rules,
            appCurrency = appCurrency
        )
    }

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
                text = if (isEn) "Test or Import Bank SMS" else "تست و ثبت از متن پیامک بانک",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = senderInput,
                onValueChange = { senderInput = it.take(80) },
                label = { Text(if (isEn) "Sender number (optional)" else "سرشماره فرستنده (اختیاری)") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = smsBody,
                onValueChange = { smsBody = it.take(800) },
                label = { Text(if (isEn) "Paste bank SMS text" else "متن پیامک بانکی را اینجا پیست کنید") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("test_bank_sms_body_input")
            )

            if (smsBody.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(
                        1.dp,
                        if (parsed != null) financeColors.income.copy(alpha = 0.5f)
                        else MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (parsed != null) {
                            val typeText = if (parsed.type == TransactionType.INCOME) {
                                if (isEn) "Income (Deposit)" else "درآمد (واریز)"
                            } else {
                                if (isEn) "Expense (Withdrawal)" else "هزینه (برداشت)"
                            }
                            val amtText = formatLocalizedAmount(parsed.finalAmount, appCurrency, language, masked = false)
                            Text(
                                text = "${parsed.rule.bankName} • $typeText",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (parsed.type == TransactionType.INCOME) financeColors.income else financeColors.expense
                            )
                            Text(
                                text = amtText,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = parsed.note,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = if (isEn) {
                                    "This SMS did not match any active bank rule. Check sender number or sample keywords."
                                } else {
                                    "این پیامک با هیچ‌یک از قوانین فعال شما مطابقت نداشت. سرشماره یا متن نمونه بانک را بررسی کنید."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            Button(
                onClick = { parsed?.let(onImportParsed) },
                enabled = parsed != null,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("import_parsed_sms_button")
            ) {
                Text(
                    text = if (isEn) "Record This Transaction" else "ثبت این تراکنش در برنامه",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
