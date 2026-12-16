package com.example.navigation

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import com.example.ui.components.FinoraContentCard
import com.example.ui.components.FinoraScreenHeader
import com.example.ui.components.FinoraStatusBadge
import com.example.ui.components.FinoraStatusTone
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.FinoraSpacing
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage

// =========================================================================
// Compose previews for the app shell, navigation chrome and detail headers.
// Covers light/dark and Persian RTL / English LTR.
// =========================================================================

internal data class ShellPreviewCopy(
    val pageTitle: String,
    val pageSubtitle: String,
    val balanceLabel: String,
    val balanceValue: String,
    val statusBadge: String,
    val activityTitle: String,
    val activityValue: String,
    val activityMeta: String,
    val detailTitle: String,
    val detailSubtitle: String,
    val toolsTitle: String,
    val toolsSubtitle: String,
    val backDescription: String,
    val shareDescription: String
)

internal val ShellPreviewEnglish = ShellPreviewCopy(
    pageTitle = "Overview",
    pageSubtitle = "Your money at a glance",
    balanceLabel = "Net balance",
    balanceValue = "$12,480.50",
    statusBadge = "On track",
    activityTitle = "Recent activity",
    activityValue = "Coffee",
    activityMeta = "Today · -$4.50",
    detailTitle = "Monthly Report",
    detailSubtitle = "Spending breakdown by category",
    toolsTitle = "Financial Tools",
    toolsSubtitle = "Debts & receivables",
    backDescription = "Back",
    shareDescription = "Share report"
)

internal val ShellPreviewPersian = ShellPreviewCopy(
    pageTitle = "نمای کلی",
    pageSubtitle = "یک نگاه به وضعیت مالی شما",
    balanceLabel = "موجودی خالص",
    balanceValue = "۱۲٬۴۸۰٬۵۰۰ تومان",
    statusBadge = "طبق برنامه",
    activityTitle = "فعالیت‌های اخیر",
    activityValue = "قهوه",
    activityMeta = "امروز · ۴۵٬۰۰۰ تومان",
    detailTitle = "گزارش ماهانه",
    detailSubtitle = "تفکیک دایره‌ای هزینه‌های ماهانه",
    toolsTitle = "ابزارهای پیشرفته مالی",
    toolsSubtitle = "بدهی‌ها و مطالبات",
    backDescription = "بازگشت",
    shareDescription = "اشتراک‌گذاری گزارش"
)

@Composable
private fun PreviewCardColumn(copy: ShellPreviewCopy) {
    val styles = FinoraTheme.textStyles
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = FinoraSpacing.gutter),
        verticalArrangement = Arrangement.spacedBy(FinoraSpacing.x3)
    ) {
        FinoraContentCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = copy.balanceLabel,
                style = styles.footnote,
                color = scheme.onSurfaceVariant
            )
            Text(
                text = copy.balanceValue,
                style = styles.metricLarge,
                color = scheme.onSurface
            )
            FinoraStatusBadge(text = copy.statusBadge, tone = FinoraStatusTone.POSITIVE)
        }
        FinoraContentCard(modifier = Modifier.fillMaxWidth()) {
            Text(
                text = copy.activityTitle,
                style = styles.sectionTitle,
                color = scheme.onSurface
            )
            Text(
                text = copy.activityValue,
                style = styles.rowTitle,
                color = scheme.onSurface
            )
            Text(
                text = copy.activityMeta,
                style = styles.footnote,
                color = scheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.height(FinoraSpacing.x8))
    }
}

@Composable
internal fun FinoraPhoneShellGallery(copy: ShellPreviewCopy) {
    val surfaces = FinoraTheme.surfaces
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.page)
    ) {
        FinoraScreenHeader(
            title = copy.pageTitle,
            subtitle = copy.pageSubtitle
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(top = FinoraSpacing.x2)
        ) {
            PreviewCardColumn(copy = copy)
        }
        FinoraBottomNavBar(
            selectedRoute = FinoraRoutes.ROUTE_DASHBOARD,
            onTabSelected = {}
        )
    }
}

@Composable
internal fun FinoraDetailShellGallery(copy: ShellPreviewCopy) {
    val surfaces = FinoraTheme.surfaces
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.page)
            .verticalScroll(rememberScrollState())
    ) {
        FinoraScreenHeader(
            title = copy.detailTitle,
            subtitle = copy.detailSubtitle,
            navigationIcon = {
                FinoraBackButton(
                    onClick = {},
                    contentDescription = copy.backDescription
                )
            },
            actions = {
                FinoraHeaderIconButton(
                    icon = Icons.Rounded.Share,
                    contentDescription = copy.shareDescription,
                    onClick = {}
                )
            }
        )
        PreviewCardColumn(copy = copy)
    }
}

@Composable
internal fun FinoraToolsDetailGallery(copy: ShellPreviewCopy) {
    val surfaces = FinoraTheme.surfaces
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.page)
    ) {
        FinoraScreenHeader(
            title = copy.toolsTitle,
            subtitle = copy.toolsSubtitle,
            navigationIcon = {
                FinoraBackButton(
                    onClick = {},
                    contentDescription = copy.backDescription
                )
            }
        )
        PreviewCardColumn(copy = copy)
    }
}

@Composable
internal fun FinoraWideShellGallery(copy: ShellPreviewCopy, expanded: Boolean) {
    val surfaces = FinoraTheme.surfaces
    Row(
        modifier = Modifier
            .fillMaxSize()
            .background(surfaces.page)
    ) {
        FinoraWideNavigation(
            expanded = expanded,
            selectedRoute = FinoraRoutes.ROUTE_DASHBOARD,
            onTabSelected = {},
            modifier = Modifier.fillMaxHeight()
        )
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
        ) {
            FinoraScreenHeader(
                title = copy.pageTitle,
                subtitle = copy.pageSubtitle
            )
            PreviewCardColumn(copy = copy)
        }
    }
}

// ---- Phone bottom navigation: light/dark × EN/FA -------------------------

@Preview(name = "Phone • Light • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraPhoneLightEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraPhoneShellGallery(ShellPreviewEnglish)
    }
}

@Preview(name = "Phone • Dark • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraPhoneDarkEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraPhoneShellGallery(ShellPreviewEnglish)
    }
}

@Preview(name = "Phone • Light • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraPhoneLightPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraPhoneShellGallery(ShellPreviewPersian)
    }
}

@Preview(name = "Phone • Dark • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraPhoneDarkPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraPhoneShellGallery(ShellPreviewPersian)
    }
}

// ---- Detail headers: light/dark × EN/FA ----------------------------------

@Preview(name = "Detail • Light • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraDetailLightEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraDetailShellGallery(ShellPreviewEnglish)
    }
}

@Preview(name = "Detail • Dark • English LTR", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraDetailDarkEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraDetailShellGallery(ShellPreviewEnglish)
    }
}

@Preview(name = "Detail • Light • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraDetailLightPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraDetailShellGallery(ShellPreviewPersian)
    }
}

@Preview(name = "Detail • Dark • Persian RTL", widthDp = 390, heightDp = 844, showBackground = true)
@Composable
private fun FinoraDetailDarkPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraDetailShellGallery(ShellPreviewPersian)
    }
}

// ---- Wide navigation rail: light/dark × EN/FA ----------------------------

@Preview(name = "Rail • Light • English LTR", widthDp = 720, heightDp = 844, showBackground = true)
@Composable
private fun FinoraRailLightEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraWideShellGallery(ShellPreviewEnglish, expanded = false)
    }
}

@Preview(name = "Rail • Dark • English LTR", widthDp = 720, heightDp = 844, showBackground = true)
@Composable
private fun FinoraRailDarkEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraWideShellGallery(ShellPreviewEnglish, expanded = false)
    }
}

@Preview(name = "Rail • Light • Persian RTL", widthDp = 720, heightDp = 844, showBackground = true)
@Composable
private fun FinoraRailLightPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraWideShellGallery(ShellPreviewPersian, expanded = false)
    }
}

@Preview(name = "Rail • Dark • Persian RTL", widthDp = 720, heightDp = 844, showBackground = true)
@Composable
private fun FinoraRailDarkPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraWideShellGallery(ShellPreviewPersian, expanded = false)
    }
}

// ---- Wide navigation sidebar: light/dark × EN/FA -------------------------

@Preview(name = "Sidebar • Light • English LTR", widthDp = 1040, heightDp = 844, showBackground = true)
@Composable
private fun FinoraSidebarLightEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraWideShellGallery(ShellPreviewEnglish, expanded = true)
    }
}

@Preview(name = "Sidebar • Dark • English LTR", widthDp = 1040, heightDp = 844, showBackground = true)
@Composable
private fun FinoraSidebarDarkEnglishPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.EN
    ) {
        FinoraWideShellGallery(ShellPreviewEnglish, expanded = true)
    }
}

@Preview(name = "Sidebar • Light • Persian RTL", widthDp = 1040, heightDp = 844, showBackground = true)
@Composable
private fun FinoraSidebarLightPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.LIGHT,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraWideShellGallery(ShellPreviewPersian, expanded = true)
    }
}

@Preview(name = "Sidebar • Dark • Persian RTL", widthDp = 1040, heightDp = 844, showBackground = true)
@Composable
private fun FinoraSidebarDarkPersianPreview() {
    FinoraTheme(
        themeMode = ThemeMode.DARK,
        themePalette = AppThemePalette.FINORA_EMERALD,
        language = AppLanguage.FA
    ) {
        FinoraWideShellGallery(ShellPreviewPersian, expanded = true)
    }
}
