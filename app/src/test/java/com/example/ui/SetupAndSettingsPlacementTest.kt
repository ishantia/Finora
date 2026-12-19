package com.example.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.test.core.app.ApplicationProvider
import com.example.backup.DriveBackupStatus
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementStore
import com.example.model.BudgetAlertSeverity
import com.example.model.CurrencyUnit
import com.example.model.MonthlyReportSummary
import com.example.model.OverallBudgetStatus
import com.example.model.UserProfile
import com.example.ui.screens.BudgetsAccountsScreen
import com.example.ui.screens.OnboardingTutorialScreen
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.CornerStyle
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.ThemeMode
import com.example.util.AppLanguage
import com.example.util.ProText
import com.example.viewmodel.FinanceUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class SetupAndSettingsPlacementTest {
    @get:Rule val compose = createComposeRule()

    @Test fun introductionDoesNotInitializeAnEntitlement() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        compose.setContent {
            FinoraTheme(language = AppLanguage.EN) {
                OnboardingTutorialScreen(
                    selectedLanguage = AppLanguage.EN, selectedCurrency = CurrencyUnit.TOMAN,
                    initialDisplayName = "", onLanguageSelected = {}, onCurrencySelected = {}, onComplete = {}
                )
            }
        }
        compose.onNodeWithTag("onboarding_trial_intro").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText(ProText.TRIAL_INTRO_ACCESS.localized(AppLanguage.EN)).assertIsDisplayed()
        assertEquals(EntitlementRead.Missing, EntitlementStore(context).read())
    }

    @Test fun proEntryIsAtTopOfBudgetsAndSettings() {
        val state = FinanceUiState.Ready(
            selectedYearMonth = "1405-01", userProfile = UserProfile(displayName = "Test"),
            currency = CurrencyUnit.TOMAN, accountsWithBalance = emptyList(), totalNetBalance = 0,
            allTransactions = emptyList(), monthTransactions = emptyList(), filteredTransactions = emptyList(),
            recentTransactions = emptyList(),
            monthlyReport = MonthlyReportSummary("1405-01", 0, 0, 0, 0, 0, 0, null, null, null, null),
            expenseBreakdown = emptyList(), incomeBreakdown = emptyList(), sixMonthTrends = emptyList(),
            dailySpendingPoints = emptyList(),
            overallBudgetStatus = OverallBudgetStatus(null, 0, 0, 0f, 0, BudgetAlertSeverity.SAFE, 0, 0),
            budgetWarningThresholdPercent = 80, activeBudgetAlerts = emptyList(), budgetProgressList = emptyList(),
            totalBudgetLimit = 0, totalBudgetSpent = 0
        )
        compose.setContent {
            FinoraTheme(language = AppLanguage.EN) {
                BudgetsAccountsScreen(
                    state = state, displayName = "Test", themeMode = ThemeMode.LIGHT,
                    themePalette = AppThemePalette.FINORA_EMERALD, cornerStyle = CornerStyle.ROUNDED,
                    language = AppLanguage.EN, hideBalances = false, hasNotificationPermission = true,
                    driveStatus = DriveBackupStatus(false, false, "", 0, ""),
                    isDriveBusy = false, isCheckingUpdate = false, availableUpdate = null,
                    bankSmsAutoEnabled = false, hasSmsPermission = false, bankSmsRules = emptyList(),
                    bankSmsImportedCount = 0, onRequestNotificationPermission = {}, onPreviousMonth = {},
                    onNextMonth = {}, onJumpToCurrentMonth = {}, onOpenOverallBudgetEditor = {},
                    onAddBudget = {}, onEditBudget = {}, onDeleteBudget = {}, onAddAccount = {},
                    onEditAccount = {}, onCurrencySelected = {}, onLanguageSelected = {},
                    onThemeModeSelected = {}, onThemePaletteSelected = {}, onCornerStyleSelected = {},
                    onHideBalancesChanged = {}, onToggleBankSmsAutoEnabled = {}, onRequestSmsPermission = {},
                    onAddBankSmsRule = {}, onEditBankSmsRule = {}, onToggleBankSmsRuleEnabled = { _, _ -> },
                    onDeleteBankSmsRule = {}, onOpenTestBankSmsSheet = {}, onToggleMidnightAutoBackup = {},
                    onBackupNowToDrive = {}, onRestoreFromDrive = {}, onCheckForUpdates = {},
                    onDownloadUpdateInBrowser = {}, onExportCsvClick = {}, onUpdateDisplayName = {},
                    onOpenTutorial = {}, onOpenPro = {}
                )
            }
        }
        compose.onNodeWithTag("settings_finora_pro").assertIsDisplayed()
    }
}
