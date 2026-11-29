package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.FinancialHealthMetrics
import com.example.data.SavingsGoal
import com.example.model.CurrencyUnit
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.theme.LocalFinanceColors
import com.example.update.AppUpdateInfo
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalHideBalances
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits

@Composable
fun FinancialHealthScoreCard(
    metrics: FinancialHealthMetrics,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val financeColors = LocalFinanceColors.current

    val scoreColor = when {
        !metrics.hasData -> MaterialTheme.colorScheme.outline
        metrics.score >= 75 -> financeColors.income
        metrics.score >= 45 -> financeColors.warning
        else -> financeColors.expense
    }
    val statusText = when {
        !metrics.hasData -> if (isEn) {
            "Add transactions this month to calculate your score"
        } else {
            "برای محاسبه امتیاز، حداقل یک تراکنش در این ماه ثبت کنید"
        }
        metrics.score >= 80 -> if (isEn) "Excellent Financial Pulse" else "سلامت مالی عالی"
        metrics.score >= 60 -> if (isEn) "Healthy & Steady" else "وضعیت مالی متعادل"
        metrics.score >= 40 -> if (isEn) "Room to Optimize" else "نیازمند بهینه‌سازی بودجه"
        else -> if (isEn) "Needs Immediate Attention" else "هشدار کنترل هزینه‌ها"
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("financial_health_score_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(72.dp)) {
                    CircularProgressIndicator(
                        progress = { if (metrics.hasData) metrics.score / 100f else 0f },
                        modifier = Modifier.size(72.dp),
                        color = scoreColor,
                        trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        strokeWidth = 7.dp
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (metrics.hasData) {
                                formatLocalizedDigits(metrics.score.toString(), language)
                            } else {
                                "—"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = if (metrics.hasData) scoreColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (isEn) "/100" else "از ۱۰۰",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = scoreColor,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = if (isEn) "Financial Health Score" else "امتیاز سلامت مالی",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = if (metrics.hasData) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (metrics.hasData) scoreColor else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (metrics.hasData) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            HealthPill(
                                label = if (isEn) "Savings" else "پس‌انداز",
                                score = "${metrics.savingsComponent}/35",
                                modifier = Modifier.weight(1f)
                            )
                            HealthPill(
                                label = if (isEn) "Budget" else "بودجه",
                                score = "${metrics.budgetComponent}/30",
                                modifier = Modifier.weight(1f)
                            )
                            HealthPill(
                                label = if (isEn) "Reserve" else "ذخیره",
                                score = "${metrics.liquidityComponent}/20",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HealthPill(
    label: String,
    score: String,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = formatLocalizedDigits(score, language),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun SavingsGoalsSectionCard(
    goals: List<SavingsGoal>,
    currency: CurrencyUnit,
    onAddGoal: () -> Unit,
    onContributeGoal: (SavingsGoal) -> Unit,
    onDeleteGoal: (SavingsGoal) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val hideBalances = LocalHideBalances.current
    var pendingDeleteGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("savings_goals_section_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (isEn) "Savings Goals" else "اهداف پس‌انداز",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                FilledTonalButton(
                    onClick = onAddGoal,
                    shape = MaterialTheme.shapes.small,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    modifier = Modifier
                        .heightIn(min = 44.dp)
                        .testTag("add_savings_goal_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isEn) "New Goal" else "هدف جدید",
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (goals.isEmpty()) {
                Text(
                    text = if (isEn) {
                        "Set targets like an Emergency Fund, Travel, or New Laptop and track every deposit toward them."
                    } else {
                        "اهداف مالی خود (مثل صندوق اضطراری، سفر یا خرید جدید) را ثبت کنید و پیشرفت پس‌اندازتان را ببینید."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                goals.forEach { goal ->
                    val accent = parseHexColor(goal.colorHex, MaterialTheme.colorScheme.primary)
                    val pctText = formatLocalizedDigits(goal.percentComplete.toString(), language)
                    val pctSym = if (isEn) "%" else "٪"

                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(MaterialTheme.shapes.medium)
                            .clickable { onContributeGoal(goal) }
                            .testTag("savings_goal_item_${goal.id}")
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(accent.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Flag,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = goal.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (goal.targetDateLabel.isNotBlank()) {
                                        Text(
                                            text = goal.targetDateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = "$pctText$pctSym",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accent
                                )
                                IconButton(
                                    onClick = { pendingDeleteGoal = goal },
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = if (isEn) "Delete goal" else "حذف هدف",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = { goal.progressRatio },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = accent,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${formatLocalizedAmount(goal.savedAmount, currency, language, masked = hideBalances)} / ${formatLocalizedAmount(goal.targetAmount, currency, language, masked = hideBalances)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = if (isEn) "+ Deposit" else "+ واریز به هدف",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pendingDeleteGoal?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Savings Goal" else "حذف هدف پس‌انداز",
            message = if (isEn) {
                "Are you sure you want to delete \"${target.title}\"? This cannot be undone."
            } else {
                "آیا از حذف هدف پس‌انداز «${target.title}» مطمئن هستید؟ این عمل قابل بازگشت نیست."
            },
            onConfirm = {
                pendingDeleteGoal = null
                onDeleteGoal(target)
            },
            onDismiss = { pendingDeleteGoal = null }
        )
    }
}

@Composable
fun RecurringBillsSummaryCard(
    allTransactions: List<FinanceTransaction>,
    currency: CurrencyUnit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val hideBalances = LocalHideBalances.current
    val financeColors = LocalFinanceColors.current

    val recurringExpenses = remember(allTransactions) {
        allTransactions
            .filter { it.recurring && it.parsedType() == TransactionType.EXPENSE }
            .distinctBy { "${it.title.trim().lowercase()}_${it.categoryId}_${it.amount}" }
    }
    if (recurringExpenses.isEmpty()) return

    val totalRecurring = recurringExpenses.sumOf { it.amount }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("recurring_bills_summary_card"),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Repeat,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                    Column {
                        Text(
                            text = if (isEn) "Recurring Bills & Subscriptions" else "قبض‌ها و اشتراک‌های دوره‌ای",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (isEn) {
                                "${recurringExpenses.size} active monthly commitments"
                            } else {
                                "${formatLocalizedDigits(recurringExpenses.size.toString(), language)} پرداخت تکرارشونده ثبت‌شده"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Text(
                    text = formatLocalizedAmount(totalRecurring, currency, language, masked = hideBalances),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = financeColors.expense
                )
            }

            recurringExpenses.take(4).forEach { tx ->
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.small)
                        .clickable { onTransactionClick(tx) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = tx.title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatLocalizedAmount(tx.amount, currency, language, masked = hideBalances),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = financeColors.expense
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavingsGoalEditorSheet(
    currency: CurrencyUnit,
    onSave: (title: String, targetAmount: Long, initialSaved: Long, targetDate: String) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var targetText by remember { mutableStateOf("") }
    var savedText by remember { mutableStateOf("") }
    var targetDate by remember { mutableStateOf("") }

    val targetLong = targetText.filter(Char::isDigit).toLongOrNull() ?: 0L
    val savedLong = savedText.filter(Char::isDigit).toLongOrNull() ?: 0L
    val canSave = title.trim().isNotEmpty() && targetLong > 0L

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = if (isEn) "Create Savings Goal" else "ساخت هدف پس‌انداز جدید",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            OutlinedTextField(
                value = title,
                onValueChange = { title = it },
                label = { Text(if (isEn) "Goal title (e.g. Emergency Fund)" else "عنوان هدف (مثلاً صندوق اضطراری یا سفر)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_title_input")
            )
            OutlinedTextField(
                value = targetText,
                onValueChange = { targetText = it.filter(Char::isDigit) },
                label = { Text(if (isEn) "Target amount (${currency.symbolFa})" else "مبلغ هدف (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("goal_target_input")
            )
            OutlinedTextField(
                value = savedText,
                onValueChange = { savedText = it.filter(Char::isDigit) },
                label = { Text(if (isEn) "Already saved (optional)" else "مبلغ پس‌انداز فعلی (اختیاری)") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = targetDate,
                onValueChange = { targetDate = it },
                label = { Text(if (isEn) "Target timeframe (optional)" else "بازه یا تاریخ هدف (اختیاری)") },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = { onSave(title.trim(), targetLong, savedLong, targetDate.trim()) },
                enabled = canSave,
                shape = MaterialTheme.shapes.medium,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 50.dp)
                    .testTag("save_savings_goal_button")
            ) {
                Text(
                    text = if (isEn) "Save Goal" else "ذخیره هدف پس‌انداز",
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
fun SavingsGoalDepositDialog(
    goal: SavingsGoal,
    currency: CurrencyUnit,
    onConfirmDeposit: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN
    var amountText by remember { mutableStateOf("") }
    val amount = amountText.filter(Char::isDigit).toLongOrNull() ?: 0L

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.Savings,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        title = {
            Text(
                text = if (isEn) "Deposit to ${goal.title}" else "واریز به هدف «${goal.title}»",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (isEn) {
                        "Remaining to reach target: ${formatLocalizedAmount(goal.remainingAmount, currency, language)}"
                    } else {
                        "مانده تا تکمیل هدف: ${formatLocalizedAmount(goal.remainingAmount, currency, language)}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter(Char::isDigit) },
                    label = { Text(if (isEn) "Amount to add" else "مبلغ واریز") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirmDeposit(amount) },
                enabled = amount > 0L
            ) {
                Text(if (isEn) "Add" else "افزودن")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Cancel" else "انصراف")
            }
        }
    )
}

@Composable
fun AppUpdateAvailableDialog(
    updateInfo: AppUpdateInfo,
    onDownloadInBrowser: () -> Unit,
    onDismiss: () -> Unit
) {
    val language = LocalAppLanguage.current
    val isEn = language == AppLanguage.EN

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
        },
        title = {
            Text(
                text = if (isEn) {
                    "Finora v${updateInfo.latestVersion} Available!"
                } else {
                    "نسخه جدید فینورا (${updateInfo.latestVersion}) منتشر شد!"
                },
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Memory,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Column {
                            Text(
                                text = if (isEn) {
                                    "Matched CPU build: ${updateInfo.matchedAbiLabel}"
                                } else {
                                    "نسخه بهینه پردازنده شما: ${updateInfo.matchedAbiLabel}"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = buildString {
                                    append(updateInfo.matchedAssetName)
                                    if (updateInfo.fileSizeMb.isNotBlank()) {
                                        append(" • ")
                                        append(updateInfo.fileSizeMb)
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                            )
                        }
                    }
                }
                Text(
                    text = if (isEn) {
                        "Tap below to download the matched APK directly in your browser and install it."
                    } else {
                        "با لمس دکمه زیر، لینک مستقیم فایل APK مناسب پردازنده گوشی شما در مرورگر باز می‌شود تا دانلود و نصب کنید."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (updateInfo.releaseNotes.isNotBlank()) {
                    Text(
                        text = updateInfo.releaseNotes.take(280),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = onDownloadInBrowser,
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("download_update_in_browser_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (isEn) "Download" else "دانلود مستقیم",
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(if (isEn) "Later" else "بعداً")
            }
        },
        modifier = Modifier.testTag("app_update_dialog")
    )
}
