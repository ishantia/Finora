package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage

// =========================================================================
// Compose previews for the isolated foundation layer.
// Covers light/dark and Persian RTL / English LTR.
// =========================================================================

private data class FoundationPreviewStrings(
    val headerTitle: String,
    val headerSubtitle: String,
    val sectionTitle: String,
    val sectionTrailing: String,
    val balanceLabel: String,
    val balanceValue: String,
    val badgePositive: String,
    val badgeNegative: String,
    val badgeWarning: String,
    val accountsGroupTitle: String,
    val accountsGroupFooter: String,
    val accountsRowTitle: String,
    val accountsRowSubtitle: String,
    val accountsRowValue: String,
    val securityRowTitle: String,
    val securityRowSubtitle: String,
    val appearanceRowTitle: String,
    val appearanceRowValue: String,
    val deleteRowTitle: String,
    val searchPlaceholder: String,
    val searchClearDescription: String,
    val searchValue: String,
    val segments: List<String>,
    val monthLabel: String,
    val previousMonthDescription: String,
    val nextMonthDescription: String,
    val jumpToCurrentDescription: String,
    val primaryAction: String,
    val secondaryAction: String,
    val destructiveAction: String,
    val emptyTitle: String,
    val emptyMessage: String,
    val emptyAction: String,
    val loadingMessage: String
)

private val EnglishPreviewStrings = FoundationPreviewStrings(
    headerTitle = "Overview",
    headerSubtitle = "A calm, native starting point",
    sectionTitle = "Accounts",
    sectionTrailing = "See All",
    balanceLabel = "Net balance",
    balanceValue = "$12,480.50",
    badgePositive = "On track",
    badgeNegative = "Over budget",
    badgeWarning = "Due soon",
    accountsGroupTitle = "Preferences",
    accountsGroupFooter = "Grouped rows use inset hairlines and one shared container.",
    accountsRowTitle = "Accounts",
    accountsRowSubtitle = "3 connected",
    accountsRowValue = "3",
    securityRowTitle = "App lock",
    securityRowSubtitle = "PIN and biometrics",
    appearanceRowTitle = "Appearance",
    appearanceRowValue = "Dark",
    deleteRowTitle = "Delete account",
    searchPlaceholder = "Search transactions",
    searchClearDescription = "Clear search",
    searchValue = "Coffee",
    segments = listOf("All", "Expenses", "Income"),
    monthLabel = "December 2026",
    previousMonthDescription = "Previous month",
    nextMonthDescription = "Next month",
    jumpToCurrentDescription = "Jump to current month",
    primaryAction = "Add transaction",
    secondaryAction = "Export",
    destructiveAction = "Delete account",
    emptyTitle = "No transactions yet",
    emptyMessage = "Your recorded activity will appear here.",
    emptyAction = "Add your first transaction",
    loadingMessage = "Loading your overview"
)

private val PersianPreviewStrings = FoundationPreviewStrings(
    headerTitle = "نمای کلی",
    headerSubtitle = "یک شروع آرام و بومی برای فینورا",
    sectionTitle = "حساب‌ها",
    sectionTrailing = "مشاهده همه",
    balanceLabel = "موجودی خالص",
    balanceValue = "۱۲٬۴۸۰٫۵۰ تومان",
    badgePositive = "طبق برنامه",
    badgeNegative = "فراتر از بودجه",
    badgeWarning = "سررسید نزدیک",
    accountsGroupTitle = "ترجیحات",
    accountsGroupFooter = "ردیف‌های گروهی با جداکنندهٔ نازک و یک ظرف مشترک.",
    accountsRowTitle = "حساب‌ها",
    accountsRowSubtitle = "۳ حساب متصل",
    accountsRowValue = "۳",
    securityRowTitle = "قفل برنامه",
    securityRowSubtitle = "پین و اثر انگشت",
    appearanceRowTitle = "ظاهر",
    appearanceRowValue = "تیره",
    deleteRowTitle = "حذف حساب",
    searchPlaceholder = "جستجوی تراکنش‌ها",
    searchClearDescription = "پاک کردن جستجو",
    searchValue = "قهوه",
    segments = listOf("همه", "هزینه‌ها", "درآمدها"),
    monthLabel = "آذر ۱۴۰۵",
    previousMonthDescription = "ماه قبل",
    nextMonthDescription = "ماه بعد",
    jumpToCurrentDescription = "رفتن به ماه جاری",
    primaryAction = "افزودن تراکنش",
    secondaryAction = "خروجی",
    destructiveAction = "حذف حساب",
    emptyTitle = "هنوز تراکنشی نیست",
    emptyMessage = "فعالیت‌های ثبت‌شدهٔ شما اینجا نمایش داده می‌شود.",
    emptyAction = "افزودن اولین تراکنش",
    loadingMessage = "در حال بارگذاری نمای کلی"
)

@Composable
private fun FinoraFoundationGallery(strings: FoundationPreviewStrings) {
    val surfaces = FinoraTheme.surfaces
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.page)
    ) {
        FinoraScreenHeader(
            title = strings.headerTitle,
            subtitle = strings.headerSubtitle
        )
        FinoraSectionHeader(
            title = strings.sectionTitle,
            trailing = {
                Text(
                    text = strings.sectionTrailing,
                    style = styles.subhead,
                    color = scheme.primary
                )
            }
        )
        FinoraContentCard(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinoraSpacing.gutter)
        ) {
            Text(
                text = strings.balanceLabel,
                style = styles.footnote,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = strings.balanceValue,
                style = styles.metricLarge,
                color = scheme.onSurface
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)) {
                FinoraStatusBadge(text = strings.badgePositive, tone = FinoraStatusTone.POSITIVE)
                FinoraStatusBadge(text = strings.badgeNegative, tone = FinoraStatusTone.NEGATIVE)
                FinoraStatusBadge(text = strings.badgeWarning, tone = FinoraStatusTone.WARNING)
            }
        }
        Spacer(modifier = Modifier.height(FinoraSpacing.x4))
        FinoraGroupedSection(
            modifier = Modifier.padding(horizontal = FinoraSpacing.gutter),
            title = strings.accountsGroupTitle,
            footer = strings.accountsGroupFooter
        ) {
            FinoraInsetRow(
                title = strings.accountsRowTitle,
                subtitle = strings.accountsRowSubtitle,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                },
                trailing = {
                    Text(
                        text = strings.accountsRowValue,
                        style = styles.subhead,
                        color = scheme.onSurfaceVariant
                    )
                },
                onClick = {},
                showDivider = true
            )
            FinoraInsetRow(
                title = strings.securityRowTitle,
                subtitle = strings.securityRowSubtitle,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                },
                onClick = {},
                showDivider = true
            )
            FinoraInsetRow(
                title = strings.appearanceRowTitle,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = null,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                },
                trailing = {
                    Text(
                        text = strings.appearanceRowValue,
                        style = styles.subhead,
                        color = scheme.onSurfaceVariant
                    )
                },
                onClick = {}
            )
            FinoraInsetRow(
                title = strings.deleteRowTitle,
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = null,
                        modifier = Modifier.size(FinoraSpacing.iconSize)
                    )
                },
                onClick = {},
                destructive = true,
                showChevron = false
            )
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = FinoraSpacing.gutter, vertical = FinoraSpacing.x4),
            verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
        ) {
            FinoraSearchField(
                value = strings.searchValue,
                onValueChange = {},
                placeholder = strings.searchPlaceholder,
                clearContentDescription = strings.searchClearDescription
            )
            FinoraSegmentedControl(
                options = strings.segments,
                selectedIndex = 1,
                onSelect = {}
            )
            FinoraMonthSelector(
                monthLabel = strings.monthLabel,
                onPreviousMonth = {},
                onNextMonth = {},
                previousContentDescription = strings.previousMonthDescription,
                nextContentDescription = strings.nextMonthDescription,
                onJumpToCurrentMonth = {},
                jumpContentDescription = strings.jumpToCurrentDescription
            )
            Row(horizontalArrangement = Arrangement.spacedBy(FinoraSpacing.x2)) {
                FinoraPrimaryButton(
                    text = strings.primaryAction,
                    onClick = {},
                    modifier = Modifier.weight(1f)
                )
                FinoraSecondaryButton(
                    text = strings.secondaryAction,
                    onClick = {}
                )
            }
            FinoraDestructiveButton(
                text = strings.destructiveAction,
                onClick = {},
                modifier = Modifier.fillMaxWidth()
            )
            FinoraEmptyState(
                title = strings.emptyTitle,
                message = strings.emptyMessage,
                action = {
                    FinoraPrimaryButton(
                        text = strings.emptyAction,
                        onClick = {}
                    )
                }
            )
            FinoraLoadingState(message = strings.loadingMessage)
        }
    }
}

@Preview(name = "Light • English LTR", widthDp = 390, heightDp = 1350, showBackground = true)
@Composable
private fun FinoraFoundationLightEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraFoundationGallery(strings = EnglishPreviewStrings)
    }
}

@Preview(name = "Dark • Persian RTL", widthDp = 390, heightDp = 1350, showBackground = true)
@Composable
private fun FinoraFoundationDarkPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraFoundationGallery(strings = PersianPreviewStrings)
    }
}

@Preview(name = "Light • Persian RTL", widthDp = 390, heightDp = 1350, showBackground = true)
@Composable
private fun FinoraFoundationLightPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraFoundationGallery(strings = PersianPreviewStrings)
    }
}

@Preview(name = "Dark • English LTR", widthDp = 390, heightDp = 1350, showBackground = true)
@Composable
private fun FinoraFoundationDarkEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraFoundationGallery(strings = EnglishPreviewStrings)
    }
}
