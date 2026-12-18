package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.RoundedCorner
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.backup.DriveBackupStatus
import com.example.model.AccountWithBalance
import com.example.model.BudgetAlertSeverity
import com.example.model.BudgetProgressItem
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import androidx.compose.material.icons.rounded.AutoAwesome
import com.example.security.AppLockState
import com.example.sms.BankSmsRule
import com.example.ui.components.AppLockSettingsCard
import com.example.ui.components.BankSmsAutoTrackCard
import com.example.ui.components.BudgetAlertBannerCard
import com.example.ui.components.DeleteConfirmationDialog
import com.example.ui.components.DeveloperAboutCreditCard
import com.example.ui.components.DriveBackupAndUpdatesSection
import com.example.ui.components.JalaliMonthSelector
import com.example.ui.components.OverallBudgetGoalCard
import com.example.ui.components.parseHexColor
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.CornerStyle
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ThemeMode
import com.example.update.AppUpdateInfo
import com.example.util.AppLanguage
import com.example.util.LocalAppLanguage
import com.example.util.LocalAppStrings
import com.example.util.LocalHideBalances
import com.example.util.formatLocalizedAmount
import com.example.util.formatLocalizedDigits
import com.example.util.localizedLabel
import com.example.util.localizedName
import com.example.viewmodel.FinanceUiState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun BudgetsAccountsScreen(
    state: FinanceUiState.Ready,
    displayName: String,
    themeMode: ThemeMode,
    themePalette: AppThemePalette,
    cornerStyle: CornerStyle,
    language: AppLanguage,
    hideBalances: Boolean,
    hasNotificationPermission: Boolean,
    driveStatus: DriveBackupStatus,
    isDriveBusy: Boolean,
    isCheckingUpdate: Boolean,
    availableUpdate: AppUpdateInfo?,
    bankSmsAutoEnabled: Boolean,
    hasSmsPermission: Boolean,
    bankSmsRules: List<BankSmsRule>,
    bankSmsImportedCount: Int,
    onRequestNotificationPermission: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onOpenOverallBudgetEditor: () -> Unit,
    onAddBudget: () -> Unit,
    onEditBudget: (BudgetProgressItem) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onAddAccount: () -> Unit,
    onEditAccount: (FinanceAccount) -> Unit,
    onCurrencySelected: (CurrencyUnit) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onThemePaletteSelected: (AppThemePalette) -> Unit,
    onCornerStyleSelected: (CornerStyle) -> Unit,
    onHideBalancesChanged: (Boolean) -> Unit,
    onToggleBankSmsAutoEnabled: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit,
    onAddBankSmsRule: () -> Unit,
    onEditBankSmsRule: (BankSmsRule) -> Unit,
    onToggleBankSmsRuleEnabled: (BankSmsRule, Boolean) -> Unit,
    onDeleteBankSmsRule: (String) -> Unit,
    onOpenTestBankSmsSheet: () -> Unit,
    onToggleMidnightAutoBackup: (Boolean) -> Unit,
    onBackupNowToDrive: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdateInBrowser: (AppUpdateInfo) -> Unit,
    onOpenUpdateDetails: (AppUpdateInfo) -> Unit = onDownloadUpdateInBrowser,
    onViewWhatsNew: () -> Unit = {},
    onExportCsvClick: () -> Unit,
    onUpdateDisplayName: (String) -> Unit,
    onOpenTutorial: () -> Unit,
    lockState: AppLockState = AppLockState(),
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleAppLockBiometric: (Boolean) -> Unit = {},
    onOpenPinSetup: () -> Unit = {},
    onOpenFinancialTools: () -> Unit = {},
    onOpenPro: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val isEn = language == AppLanguage.EN
    var pendingDeleteBudget by remember { mutableStateOf<BudgetProgressItem?>(null) }
    var showEditNameDialog by remember { mutableStateOf(false) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = strings.navBudgets,
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            item {
                JalaliMonthSelector(
                    yearMonth = state.selectedYearMonth,
                    onPreviousMonth = onPreviousMonth,
                    onNextMonth = onNextMonth,
                    onJumpToCurrentMonth = onJumpToCurrentMonth
                )
            }

            if (state.activeBudgetAlerts.isNotEmpty()) {
                item {
                    BudgetAlertBannerCard(
                        alerts = state.activeBudgetAlerts,
                        onClick = onOpenOverallBudgetEditor
                    )
                }
            }

            item {
                OverallBudgetGoalCard(
                    status = state.overallBudgetStatus,
                    warningThresholdPercent = state.budgetWarningThresholdPercent,
                    currency = state.currency,
                    yearMonth = state.selectedYearMonth,
                    onEditClick = onOpenOverallBudgetEditor
                )
            }

            if (!hasNotificationPermission) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NotificationsActive,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = strings.enableNotificationsTitle,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            FilledTonalButton(
                                onClick = onRequestNotificationPermission,
                                shape = MaterialTheme.shapes.small,
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = 44.dp)
                                    .testTag("enable_notifications_button")
                            ) {
                                Text(
                                    text = strings.enableButton,
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            // Monthly Category Budgets Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.budgetsSection,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onAddBudget,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("add_budget_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.addBudget,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (state.budgetProgressList.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = strings.noBudgetsTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = strings.noBudgetsSubtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            } else {
                items(state.budgetProgressList, key = { it.budget.id }) { item ->
                    BudgetProgressCard(
                        item = item,
                        currency = state.currency,
                        onEdit = { onEditBudget(item) },
                        onDelete = { pendingDeleteBudget = item }
                    )
                }
            }

            // Accounts & Wallets Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.accountsSection,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    FilledTonalButton(
                        onClick = onAddAccount,
                        shape = MaterialTheme.shapes.small,
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 44.dp)
                            .testTag("add_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = strings.addAccount,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            items(state.accountsWithBalance, key = { it.account.id }) { accItem ->
                AccountDetailRowCard(
                    item = accItem,
                    currency = state.currency,
                    onClick = { onEditAccount(accItem.account) }
                )
            }

            // Settings & Personalization Card
            item {
                Text(
                    text = strings.settingsSection,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                if (onOpenPro != null) {
                    FinoraProSettingsEntry(onClick = onOpenPro)
                    Spacer(modifier = Modifier.height(8.dp))
                }
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        // Profile identity row (offline on-device, optional display name)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Person,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                val resolvedName = displayName.ifBlank {
                                    state.userProfile.displayName.ifBlank { strings.defaultUserName }
                                }
                                Text(
                                    text = resolvedName,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isEn) {
                                        "Secure offline on-device storage"
                                    } else {
                                        "ذخیره‌سازی امن و آفلاین روی گوشی"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { showEditNameDialog = true },
                                modifier = Modifier.testTag("settings_edit_display_name_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = if (isEn) "Edit display name" else "ویرایش نام نمایشی",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // Language selection
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Language,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.languageLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                AppLanguage.entries.forEach { lang ->
                                    FilterChip(
                                        selected = language == lang,
                                        onClick = { onLanguageSelected(lang) },
                                        label = { Text(lang.nativeLabel) },
                                        modifier = Modifier.testTag("settings_lang_${lang.code}")
                                    )
                                }
                            }
                        }

                        // Currency selection
                        Column {
                            Text(
                                text = strings.currencyLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CurrencyUnit.entries) { unit ->
                                    FilterChip(
                                        selected = state.currency == unit,
                                        onClick = { onCurrencySelected(unit) },
                                        label = { Text(unit.localizedLabel(language)) },
                                        modifier = Modifier.testTag("settings_currency_${unit.raw}")
                                    )
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        // Appearance Mode selection
                        Column {
                            Text(
                                text = strings.themeModeLabel,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf(
                                    ThemeMode.SYSTEM to strings.themeSystem,
                                    ThemeMode.LIGHT to strings.themeLight,
                                    ThemeMode.DARK to strings.themeDark
                                ).forEach { (mode, label) ->
                                    FilterChip(
                                        selected = themeMode == mode,
                                        onClick = { onThemeModeSelected(mode) },
                                        label = { Text(label) },
                                        modifier = Modifier.testTag("settings_theme_${mode.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Accent Color Theme Palette Customization
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Palette,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.accentPaletteLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(AppThemePalette.entries) { palette ->
                                    val isSelected = themePalette == palette
                                    Surface(
                                        shape = MaterialTheme.shapes.medium,
                                        color = if (isSelected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        },
                                        border = BorderStroke(
                                            width = if (isSelected) 2.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            }
                                        ),
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.medium)
                                            .clickable { onThemePaletteSelected(palette) }
                                            .testTag("settings_palette_${palette.name.lowercase()}")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(26.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        Brush.linearGradient(
                                                            listOf(palette.previewPrimary, palette.previewAccent)
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                if (isSelected) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Check,
                                                        contentDescription = null,
                                                        tint = Color.White,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = palette.localizedName(language),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // Card Corner Style Customization
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.RoundedCorner,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings.cornerStyleLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CornerStyle.entries.forEach { style ->
                                    FilterChip(
                                        selected = cornerStyle == style,
                                        onClick = { onCornerStyleSelected(style) },
                                        label = { Text(style.localizedName(language)) },
                                        modifier = Modifier.testTag("settings_corner_${style.name.lowercase()}")
                                    )
                                }
                            }
                        }

                        // Privacy Mode (Hide Balances) Toggle
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onHideBalancesChanged(!hideBalances) }
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Column {
                                        Text(
                                            text = strings.privacyModeTitle,
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = strings.privacyModeSubtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                Switch(
                                    checked = hideBalances,
                                    onCheckedChange = onHideBalancesChanged,
                                    modifier = Modifier.testTag("settings_privacy_switch")
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))

                        FilledTonalButton(
                            onClick = onExportCsvClick,
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_export_csv_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FileDownload,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.exportCsvButton,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        OutlinedButton(
                            onClick = onOpenTutorial,
                            shape = MaterialTheme.shapes.small,
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("settings_open_tutorial_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MenuBook,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (isEn) "App Usage Tutorial" else "راهنمای کار با برنامه (آموزش)",
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Quick Entry to Smart Financial Tools (Debts, Gold/Assets, Recurring, Split Bill, Custom Categories)
            item {
                val isEn = language == AppLanguage.EN
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.large)
                        .clickable(onClick = onOpenFinancialTools)
                        .testTag("settings_open_financial_tools_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (isEn) "Smart Financial Tools" else "ابزارهای پیشرفته مالی فینورا",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (isEn) {
                                    "Debts & checks, gold/FX portfolio, recurring automation, split bill & custom categories"
                                } else {
                                    "مدیریت اقساط و چک، دارایی طلا و ارز، تراکنش تکرارشونده، دُنگ سفر و دسته‌بندی سفارشی"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // App Security Lock (4-digit PIN + Biometric Unlock)
            item {
                AppLockSettingsCard(
                    lockState = lockState,
                    onToggleLock = onToggleAppLock,
                    onToggleBiometric = onToggleAppLockBiometric,
                    onSetOrChangePin = onOpenPinSetup
                )
            }

            // Automatic Bank SMS Transaction Tracking
            item {
                BankSmsAutoTrackCard(
                    autoEnabled = bankSmsAutoEnabled,
                    hasSmsPermission = hasSmsPermission,
                    rules = bankSmsRules,
                    accounts = state.accountsWithBalance.map { it.account },
                    importedCount = bankSmsImportedCount,
                    onToggleAutoEnabled = onToggleBankSmsAutoEnabled,
                    onRequestSmsPermission = onRequestSmsPermission,
                    onAddRuleClick = onAddBankSmsRule,
                    onEditRuleClick = onEditBankSmsRule,
                    onToggleRuleEnabled = onToggleBankSmsRuleEnabled,
                    onDeleteRuleConfirmed = onDeleteBankSmsRule,
                    onOpenTestSmsSheet = onOpenTestBankSmsSheet
                )
            }

            // Google Drive Automatic Midnight Backup & CPU-Matched App Updates
            item {
                DriveBackupAndUpdatesSection(
                    driveStatus = driveStatus,
                    isDriveBusy = isDriveBusy,
                    isCheckingUpdate = isCheckingUpdate,
                    availableUpdate = availableUpdate,
                    onToggleMidnightAutoBackup = onToggleMidnightAutoBackup,
                    onBackupNowToDrive = onBackupNowToDrive,
                    onRestoreFromDrive = onRestoreFromDrive,
                    onCheckForUpdates = onCheckForUpdates,
                    onDownloadUpdateInBrowser = onDownloadUpdateInBrowser,
                    onOpenUpdateDetails = onOpenUpdateDetails,
                    onViewWhatsNew = onViewWhatsNew
                )
            }

            // Developer Credits (ishantia.ir & GitHub @ishantia) & Home Widget Tip
            item {
                DeveloperAboutCreditCard()
            }
        }
    }

    pendingDeleteBudget?.let { target ->
        DeleteConfirmationDialog(
            title = if (isEn) "Delete Category Budget" else "حذف بودجه دسته‌بندی",
            message = if (isEn) {
                "Are you sure you want to delete the budget for \"${target.category.nameFa}\"?"
            } else {
                "آیا از حذف بودجه دسته‌بندی «${target.category.nameFa}» مطمئن هستید؟"
            },
            onConfirm = {
                pendingDeleteBudget = null
                onDeleteBudget(target.budget.id)
            },
            onDismiss = { pendingDeleteBudget = null }
        )
    }

    if (showEditNameDialog) {
        var nameInput by remember(displayName, state.userProfile.displayName) {
            mutableStateOf(displayName.ifBlank { state.userProfile.displayName })
        }
        AlertDialog(
            onDismissRequest = { showEditNameDialog = false },
            title = {
                Text(
                    text = if (isEn) "Display Name (Optional)" else "نام نمایشی شما (اختیاری)",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    singleLine = true,
                    label = { Text(if (isEn) "Your name" else "نام شما") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_display_name_input")
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateDisplayName(nameInput.trim())
                        showEditNameDialog = false
                    },
                    modifier = Modifier.testTag("confirm_display_name_button")
                ) {
                    Text(if (isEn) "Save" else "ذخیره")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditNameDialog = false }) {
                    Text(if (isEn) "Cancel" else "انصراف")
                }
            }
        )
    }
}

@Composable
private fun BudgetProgressCard(
    item: BudgetProgressItem,
    currency: CurrencyUnit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val financeColors = LocalFinanceColors.current
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val hideBalances = LocalHideBalances.current
    val statusColor = when (item.severity) {
        BudgetAlertSeverity.EXCEEDED -> financeColors.expense
        BudgetAlertSeverity.WARNING -> financeColors.warning
        BudgetAlertSeverity.SAFE -> financeColors.income
    }
    val pctText = formatLocalizedDigits((item.progressRatio * 100f).roundToInt().toString(), language)
    val pctSuffix = if (language == AppLanguage.FA) "٪" else "%"

    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(
            width = if (item.severity == BudgetAlertSeverity.SAFE) 1.dp else 1.3.dp,
            color = if (item.severity == BudgetAlertSeverity.SAFE) {
                MaterialTheme.colorScheme.outlineVariant
            } else {
                statusColor.copy(alpha = 0.55f)
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.large)
            .clickable(onClick = onEdit)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(item.category.color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = item.category.icon,
                        contentDescription = item.category.localizedName(language),
                        tint = item.category.color,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = item.category.localizedName(language),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        if (item.severity != BudgetAlertSeverity.SAFE) {
                            Surface(
                                shape = CircleShape,
                                color = statusColor.copy(alpha = 0.15f)
                            ) {
                                Text(
                                    text = if (item.severity == BudgetAlertSeverity.EXCEEDED) {
                                        strings.overBudgetTag
                                    } else {
                                        strings.nearBudgetTag
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = if (item.remainingAmount >= 0L) {
                            "${strings.remainingPrefix} ${formatLocalizedAmount(item.remainingAmount, currency, language, masked = hideBalances)}"
                        } else {
                            "${strings.overspentPrefix} ${formatLocalizedAmount(abs(item.remainingAmount), currency, language, masked = hideBalances)}"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = statusColor
                    )
                }
                Text(
                    text = "$pctText$pctSuffix",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = statusColor
                )
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = strings.deleteCd,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            LinearProgressIndicator(
                progress = { item.progressRatio.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = statusColor,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = formatLocalizedAmount(item.spentAmount, currency, language, masked = hideBalances),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${strings.capPrefix} ${formatLocalizedAmount(item.budget.limitAmount, currency, language, masked = hideBalances)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun AccountDetailRowCard(
    item: AccountWithBalance,
    currency: CurrencyUnit,
    onClick: () -> Unit
) {
    val accent = parseHexColor(item.account.colorHex)
    val language = LocalAppLanguage.current
    val strings = LocalAppStrings.current
    val hideBalances = LocalHideBalances.current

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.account.parsedType().icon,
                    contentDescription = item.account.name,
                    tint = accent,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.account.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = item.account.parsedType().localizedLabel(language),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = formatLocalizedAmount(item.currentBalance, currency, language, masked = hideBalances),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = strings.editAccountCd,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
