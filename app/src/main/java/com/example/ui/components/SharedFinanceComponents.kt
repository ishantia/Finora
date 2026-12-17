package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.blendOpaque
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.formatLocalizedAmount
import com.example.util.localizedName
import com.example.util.localizedShortJalaliDate
import com.example.util.localizedYearMonthTitle

fun parseHexColor(hex: String, fallback: Color = Color(0xFF0D5C4D)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val colorInt = clean.toLong(16)
        when (clean.length) {
            6 -> Color(colorInt or 0xFF000000L)
            8 -> Color(colorInt)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}

@Composable
fun JalaliMonthSelector(
    yearMonth: String,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val language = LocalAppLanguage.current
    val isCurrentMonth = yearMonth == PersianCalendarUtils.currentYearMonthKey()
    val showJump = !isCurrentMonth && onJumpToCurrentMonth != null
    FinoraMonthSelector(
        monthLabel = localizedYearMonthTitle(yearMonth, language),
        onPreviousMonth = onPreviousMonth,
        onNextMonth = onNextMonth,
        previousContentDescription = stringResource(R.string.previous_month_cd),
        nextContentDescription = stringResource(R.string.next_month_cd),
        modifier = modifier,
        onJumpToCurrentMonth = if (showJump) onJumpToCurrentMonth else null,
        jumpContentDescription = if (showJump) {
            if (language == AppLanguage.EN) "Back to this month" else "برگشت به این ماه"
        } else null,
        previousModifier = Modifier.testTag("month_previous_button"),
        jumpModifier = Modifier.testTag("month_jump_today_button"),
        nextModifier = Modifier.testTag("month_next_button")
    )
}

@Composable
fun TransactionItemRow(
    transaction: FinanceTransaction,
    account: FinanceAccount?,
    currency: CurrencyUnit,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    showContainer: Boolean = true,
    showDivider: Boolean = false
) {
    val category = CategoryCatalog.byId(transaction.categoryId)
    val financeColors = LocalFinanceColors.current
    val surfaces = FinoraTheme.surfaces
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    val language = LocalAppLanguage.current
    val isIncome = transaction.parsedType() == TransactionType.INCOME
    val amountColor = if (isIncome) financeColors.income else financeColors.expense
    val signedAmount = if (isIncome) transaction.amount else -transaction.amount
    // Privacy behavior is unchanged from the legacy ledger row: amounts are never masked here.
    val amountText = formatLocalizedAmount(
        amount = signedAmount,
        currency = currency,
        language = language,
        includeSign = true,
        masked = false
    )
    val dateText = localizedShortJalaliDate(transaction.dateEpochMillis, language)
    val subtitle = buildString {
        append(category.localizedName(language))
        if (account != null) {
            append(" • ")
            append(account.name)
        }
        append(" • ")
        append(dateText)
    }
    // At large font scales the inline amount squeezes the title/subtitle column,
    // so the amount moves below the text instead of truncating labels.
    val stackAmount = LocalDensity.current.fontScale >= 1.2f

    val rowContent: @Composable () -> Unit = {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .testTag("transaction_item_${transaction.id}")
                .heightIn(min = 64.dp)
                .padding(horizontal = FinoraSpacing.gutter, vertical = FinoraSpacing.x3),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(FinoraTheme.shapes.control)
                    .background(
                        blendOpaque(
                            over = category.color,
                            under = surfaces.card,
                            fraction = if (surfaces.isDark) 0.18f else 0.12f
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = category.icon,
                    contentDescription = category.localizedName(language),
                    tint = category.color,
                    modifier = Modifier.size(FinoraSpacing.iconSize)
                )
            }

            Spacer(modifier = Modifier.width(FinoraSpacing.x3))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = transaction.title,
                        style = styles.rowTitle,
                        color = scheme.onSurface,
                        maxLines = if (stackAmount) 2 else 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (transaction.recurring) {
                        Icon(
                            imageVector = Icons.Rounded.Repeat,
                            contentDescription = stringResource(R.string.recurring_label),
                            tint = scheme.onSurfaceVariant,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = subtitle,
                    style = styles.footnote,
                    color = scheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (stackAmount) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = amountText,
                        style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                        color = amountColor,
                        textAlign = TextAlign.End,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            if (!stackAmount) {
                Spacer(modifier = Modifier.width(FinoraSpacing.x2))
                Text(
                    text = amountText,
                    style = styles.subhead.copy(fontWeight = FontWeight.SemiBold),
                    color = amountColor,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }

    if (showContainer) {
        Surface(
            modifier = modifier.fillMaxWidth(),
            shape = FinoraTheme.shapes.card,
            color = surfaces.card,
            contentColor = scheme.onSurface,
            tonalElevation = 0.dp
        ) {
            rowContent()
        }
    } else {
        Column(modifier = modifier.fillMaxWidth()) {
            rowContent()
            if (showDivider) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = 68.dp),
                    thickness = FinoraSpacing.hairline,
                    color = surfaces.hairline
                )
            }
        }
    }
}

@Composable
fun EmptyLedgerCard(
    title: String,
    subtitle: String,
    ctaLabel: String? = null,
    onCtaClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    ctaIcon: ImageVector? = Icons.Rounded.Add
) {
    FinoraContentCard(modifier = modifier) {
        FinoraEmptyState(
            title = title,
            message = subtitle,
            icon = Icons.Rounded.ReceiptLong,
            action = if (ctaLabel != null && onCtaClick != null) {
                {
                    FinoraPrimaryButton(
                        text = ctaLabel,
                        onClick = onCtaClick,
                        leadingIcon = if (ctaIcon != null) {
                            {
                                Icon(
                                    imageVector = ctaIcon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        } else null,
                        modifier = Modifier.testTag("empty_state_cta_button")
                    )
                }
            } else null
        )
    }
}

@Composable
fun DeleteConfirmationDialog(
    title: String,
    message: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val isEn = LocalAppLanguage.current == AppLanguage.EN
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismiss,
        shape = FinoraTheme.shapes.card,
        containerColor = FinoraTheme.surfaces.elevated,
        tonalElevation = 0.dp,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = scheme.error,
                modifier = Modifier.size(24.dp)
            )
        },
        title = {
            Text(
                text = title,
                style = styles.title,
                color = scheme.onSurface,
                textAlign = TextAlign.Center
            )
        },
        text = {
            Text(
                text = message,
                style = styles.callout,
                color = scheme.onSurfaceVariant
            )
        },
        confirmButton = {
            FinoraDestructiveButton(
                text = if (isEn) "Delete" else "حذف شود",
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_delete_dialog_button")
            )
        },
        dismissButton = {
            FinoraSecondaryButton(
                text = if (isEn) "Cancel" else "انصراف",
                onClick = onDismiss,
                modifier = Modifier.testTag("cancel_delete_dialog_button")
            )
        }
    )
}