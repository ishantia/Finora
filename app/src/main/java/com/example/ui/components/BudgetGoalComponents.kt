package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
import com.example.model.CategoryBudget
import com.example.model.CurrencyUnit
import com.example.model.OverallBudgetStatus
import com.example.ui.theme.LocalFinanceColors
import com.example.util.PersianCalendarUtils
import kotlin.math.abs

@Composable
fun BudgetAlertBannerCard(
    alerts: List<BudgetAlertItem>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (alerts.isEmpty()) return
    val financeColors = LocalFinanceColors.current
    val primaryAlert = alerts.firstOrNull { it.severity == BudgetAlertSeverity.EXCEEDED } ?: alerts.first()
    val isExceeded = primaryAlert.severity == BudgetAlertSeverity.EXCEEDED

    val containerColor = if (isExceeded) {
        MaterialTheme.colorScheme.errorContainer
    } else {
        MaterialTheme.colorScheme.tertiaryContainer
    }
    val contentColor = if (isExceeded) {
        MaterialTheme.colorScheme.onErrorContainer
    } else {
        MaterialTheme.colorScheme.onTertiaryContainer
    }
    val accentColor = if (isExceeded) financeColors.expense else financeColors.warning
    val icon = if (isExceeded) Icons.Rounded.ReportProblem else Icons.Rounded.NotificationsActive

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        border = BorderStroke(1.2.dp, accentColor.copy(alpha = 0.55f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag("budget_alert_banner")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accentColor.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = primaryAlert.title,
                    tint = accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = primaryAlert.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = contentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (alerts.size > 1) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = CircleShape,
                            color = accentColor.copy(alpha = 0.2f)
                        ) {
                            val extraCount = PersianCalendarUtils.toPersianDigits((alerts.size - 1).toString())
                            Text(
                                text = "+$extraCount هشدار",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = contentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = primaryAlert.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = contentColor.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun OverallBudgetGoalCard(
    status: OverallBudgetStatus,
    warningThresholdPercent: Int,
    currency: CurrencyUnit,
    yearMonth: String,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val financeColors = LocalFinanceColors.current
    val budget = status.budget

    if (budget == null) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = modifier
                .fillMaxWidth()
                .testTag("overall_budget_empty_card")
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.TrackChanges,
                            contentDescription = stringResource(R.string.overall_budget_title),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.overall_budget_title),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "برای هزینه‌های ${PersianCalendarUtils.formatYearMonthTitle(yearMonth)} سقف تعیین کنید تا هنگام نزدیک شدن به آن هشدار بگیرید.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onEditClick,
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("set_overall_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.set_overall_budget),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                    )
                }
            }
        }
        return
    }

    val statusColor = when (status.severity) {
        BudgetAlertSeverity.EXCEEDED -> financeColors.expense
        BudgetAlertSeverity.WARNING -> financeColors.warning
        BudgetAlertSeverity.SAFE -> financeColors.income
    }
    val statusBadgeText = when (status.severity) {
        BudgetAlertSeverity.EXCEEDED -> "عبور از سقف"
        BudgetAlertSeverity.WARNING -> "نزدیک سقف"
        BudgetAlertSeverity.SAFE -> "در محدوده مجاز"
    }
    val pctText = PersianCalendarUtils.toPersianDigits(status.percentUsed.toString())
    val thresholdFa = PersianCalendarUtils.toPersianDigits(warningThresholdPercent.toString())
    val remainingDaysFa = PersianCalendarUtils.toPersianDigits(status.remainingDays.toString())

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (status.severity == BudgetAlertSeverity.SAFE) 1.dp else 1.4.dp,
            color = if (status.severity == BudgetAlertSeverity.SAFE) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                statusColor.copy(alpha = 0.55f)
            }
        ),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClick = onEditClick)
            .testTag("overall_budget_goal_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TrackChanges,
                        contentDescription = stringResource(R.string.overall_budget_title),
                        tint = statusColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.overall_budget_title),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "$statusBadgeText • آستانه هشدار $thresholdFa٪",
                        style = MaterialTheme.typography.labelSmall,
                        color = statusColor,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = CircleShape,
                    color = statusColor.copy(alpha = 0.16f)
                ) {
                    Text(
                        text = "$pctText٪",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                IconButton(
                    onClick = onEditClick,
                    modifier = Modifier.testTag("edit_overall_budget_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.edit_overall_budget),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            BudgetThresholdProgressBar(
                progressRatio = status.progressRatio,
                thresholdRatio = warningThresholdPercent / 100f,
                progressColor = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                markerColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "خرج‌شده: ${PersianCalendarUtils.formatAmount(status.spentAmount, currency.symbolFa)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "سقف کل: ${PersianCalendarUtils.formatAmount(budget.limitAmount, currency.symbolFa)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (status.remainingAmount >= 0L) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "باقی‌مانده تا سقف",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = PersianCalendarUtils.formatAmount(status.remainingAmount, currency.symbolFa),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusColor
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = "سقف خرج روزانه ($remainingDaysFa روز)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = PersianCalendarUtils.formatAmount(status.dailySafeAllowance, currency.symbolFa),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.ReportProblem,
                                contentDescription = null,
                                tint = financeColors.expense,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "اضافه‌خرج نسبت به سقف ماه",
                                style = MaterialTheme.typography.labelMedium,
                                color = financeColors.expense,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Text(
                            text = PersianCalendarUtils.formatAmount(abs(status.remainingAmount), currency.symbolFa),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = financeColors.expense
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BudgetThresholdProgressBar(
    progressRatio: Float,
    thresholdRatio: Float,
    progressColor: Color,
    trackColor: Color,
    markerColor: Color,
    modifier: Modifier = Modifier
) {
    val clampedProgress = progressRatio.coerceIn(0f, 1f)
    val clampedThreshold = thresholdRatio.coerceIn(0.5f, 0.95f)

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(14.dp)
    ) {
        val barHeight = 10.dp.toPx()
        val barTop = (size.height - barHeight) / 2f
        val cornerRadius = CornerRadius(barHeight / 2f, barHeight / 2f)

        // Track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset(0f, barTop),
            size = Size(size.width, barHeight),
            cornerRadius = cornerRadius
        )

        // Fill (RTL-aware so progress flows from right to left in Persian UI)
        val fillWidth = size.width * clampedProgress
        if (fillWidth > 0f) {
            val fillLeft = if (layoutDirection == LayoutDirection.Rtl) {
                size.width - fillWidth
            } else {
                0f
            }
            drawRoundRect(
                color = progressColor,
                topLeft = Offset(fillLeft, barTop),
                size = Size(fillWidth, barHeight),
                cornerRadius = cornerRadius
            )
        }

        // Alert threshold marker tick
        val markerX = if (layoutDirection == LayoutDirection.Rtl) {
            size.width * (1f - clampedThreshold)
        } else {
            size.width * clampedThreshold
        }
        val markerWidth = 2.5.dp.toPx()
        drawRoundRect(
            color = markerColor,
            topLeft = Offset(markerX - markerWidth / 2f, 0f),
            size = Size(markerWidth, size.height),
            cornerRadius = CornerRadius(markerWidth / 2f, markerWidth / 2f)
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OverallBudgetEditorSheet(
    existingBudget: CategoryBudget?,
    currentSpent: Long,
    initialThresholdPercent: Int,
    yearMonth: String,
    currency: CurrencyUnit,
    hasNotificationPermission: Boolean,
    isSubmitting: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (limitAmount: Long, warningThresholdPercent: Int) -> Unit,
    onDelete: ((String) -> Unit)?
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var limitInput by remember { mutableStateOf(existingBudget?.limitAmount?.toString() ?: "") }
    var selectedThreshold by remember { mutableIntStateOf(initialThresholdPercent) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var showDeleteConfirm by remember { mutableStateOf(false) }

    val parsedLimit = PersianCalendarUtils.toEnglishDigits(limitInput)
        .filter { it.isDigit() }
        .toLongOrNull() ?: 0L

    val presetAmounts: List<Pair<String, Long>> = remember(currency) {
        when (currency) {
            CurrencyUnit.TOMAN -> listOf(
                "۵ میلیون" to 5_000_000L,
                "۱۰ میلیون" to 10_000_000L,
                "۲۰ میلیون" to 20_000_000L,
                "۳۰ میلیون" to 30_000_000L,
                "۵۰ میلیون" to 50_000_000L
            )
            CurrencyUnit.RIAL -> listOf(
                "۵۰ میلیون" to 50_000_000L,
                "۱۰۰ میلیون" to 100_000_000L,
                "۲۰۰ میلیون" to 200_000_000L,
                "۵۰۰ میلیون" to 500_000_000L
            )
            CurrencyUnit.USD, CurrencyUnit.EUR -> listOf(
                "۵۰۰" to 500L,
                "۱,۰۰۰" to 1_000L,
                "۲,۰۰۰" to 2_000L,
                "۵,۰۰۰" to 5_000L
            )
        }
    }

    val thresholdOptions = listOf(60, 70, 80, 90)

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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (existingBudget == null) {
                            stringResource(R.string.set_overall_budget)
                        } else {
                            stringResource(R.string.edit_overall_budget)
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = PersianCalendarUtils.formatYearMonthTitle(yearMonth),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (existingBudget != null && onDelete != null) {
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        enabled = !isSubmitting,
                        modifier = Modifier.testTag("delete_overall_budget_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = stringResource(R.string.delete),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Current month spent summary pill
            Surface(
                shape = RoundedCornerShape(14.dp),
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
                    Text(
                        text = "مجموع هزینه فعلی این ماه:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = PersianCalendarUtils.formatAmount(currentSpent, currency.symbolFa),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedTextField(
                value = limitInput,
                onValueChange = {
                    limitInput = PersianCalendarUtils.toEnglishDigits(it).filter { c -> c.isDigit() }.take(13)
                    errorMsg = null
                },
                label = { Text("مبلغ سقف کل بودجه (${currency.symbolFa})") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                supportingText = if (parsedLimit > 0L) {
                    { Text(PersianCalendarUtils.formatAmount(parsedLimit, currency.symbolFa)) }
                } else null,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("overall_budget_limit_input")
            )

            Spacer(modifier = Modifier.height(8.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                presetAmounts.forEach { (label, amount) ->
                    AssistChip(
                        onClick = {
                            limitInput = amount.toString()
                            errorMsg = null
                        },
                        label = { Text(label) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(R.string.budget_alert_threshold_label),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "وقتی هزینه‌ها به این درصد از سقف بودجه برسد، هشدار نمایش داده می‌شود.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                thresholdOptions.forEach { pct ->
                    val pctFa = PersianCalendarUtils.toPersianDigits(pct.toString())
                    FilterChip(
                        selected = selectedThreshold == pct,
                        onClick = { selectedThreshold = pct },
                        label = { Text("$pctFa٪", fontWeight = FontWeight.Bold) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("threshold_chip_$pct")
                    )
                }
            }

            if (parsedLimit > 0L) {
                val warnAmount = (parsedLimit * selectedThreshold) / 100L
                val pctFa = PersianCalendarUtils.toPersianDigits(selectedThreshold.toString())
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "هشدار در $pctFa٪ معادل ${PersianCalendarUtils.formatAmount(warnAmount, currency.symbolFa)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = LocalFinanceColors.current.warning,
                    fontWeight = FontWeight.SemiBold
                )
            }

            if (!hasNotificationPermission) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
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
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsNone,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "برای دریافت نوتیفیکیشن هشدار بودجه، دسترسی اعلان را فعال کنید.",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        FilledTonalButton(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("sheet_enable_notifications_button")
                        ) {
                            Text("فعال‌سازی")
                        }
                    }
                }
            }

            if (errorMsg != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = errorMsg!!,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            Button(
                onClick = {
                    if (parsedLimit <= 0L) {
                        errorMsg = "لطفاً مبلغ سقف بودجه معتبر وارد کنید."
                    } else {
                        onSave(parsedLimit, selectedThreshold)
                    }
                },
                enabled = !isSubmitting,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("save_overall_budget_button")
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

    if (showDeleteConfirm && existingBudget != null && onDelete != null) {
        DeleteConfirmationDialog(
            title = "حذف بودجه کل ماه",
            message = "آیا از حذف سقف بودجه کل ماه مطمئن هستید؟",
            onConfirm = {
                showDeleteConfirm = false
                onDelete(existingBudget.id)
            },
            onDismiss = { showDeleteConfirm = false }
        )
    }
}
