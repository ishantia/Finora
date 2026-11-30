package com.example.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.example.R
import com.example.ai.AiAdviceUiState
import com.example.backup.DriveBackupStatus
import com.example.data.CustomCategorySpec
import com.example.data.DebtRecord
import com.example.data.PortfolioAsset
import com.example.data.RecurringSchedule
import com.example.data.SavingsGoal
import com.example.data.SplitTransfer
import com.example.model.BudgetProgressItem
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.security.AppLockState
import com.example.sms.BankSmsRule
import com.example.ui.screens.BudgetsAccountsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FinancialToolTab
import com.example.ui.screens.FinancialToolsScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.VisualPieReportScreen
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.CornerStyle
import com.example.ui.theme.ThemeMode
import com.example.update.AppUpdateInfo
import com.example.util.AppLanguage
import com.example.util.AppStrings
import com.example.util.GuestProfile
import com.example.viewmodel.FilterState
import com.example.viewmodel.FinanceUiState
import com.example.viewmodel.TransactionFilterType

object FinoraRoutes {
    const val ROUTE_DASHBOARD = "dashboard"
    const val ROUTE_TRANSACTIONS = "transactions"
    const val ROUTE_REPORTS = "reports"
    const val ROUTE_BUDGETS = "budgets"
    const val ROUTE_VISUAL_PIE_REPORT = "visual_pie_report"
    const val ROUTE_TOOLS_PATTERN = "tools/{tab}"

    fun toolsRoute(tab: FinancialToolTab = FinancialToolTab.DEBTS): String = "tools/${tab.key}"

    fun tabIndexFor(route: String?): Int = when (route) {
        ROUTE_DASHBOARD -> 0
        ROUTE_TRANSACTIONS -> 1
        ROUTE_REPORTS -> 2
        ROUTE_BUDGETS -> 3
        else -> -1
    }
}

enum class MainTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(
        route = FinoraRoutes.ROUTE_DASHBOARD,
        labelRes = R.string.nav_dashboard,
        selectedIcon = Icons.Rounded.Dashboard,
        unselectedIcon = Icons.Outlined.Dashboard,
        testTag = "nav_tab_dashboard"
    ),
    TRANSACTIONS(
        route = FinoraRoutes.ROUTE_TRANSACTIONS,
        labelRes = R.string.nav_transactions,
        selectedIcon = Icons.Rounded.ReceiptLong,
        unselectedIcon = Icons.Outlined.ReceiptLong,
        testTag = "nav_tab_transactions"
    ),
    REPORTS(
        route = FinoraRoutes.ROUTE_REPORTS,
        labelRes = R.string.nav_reports,
        selectedIcon = Icons.Rounded.PieChart,
        unselectedIcon = Icons.Outlined.PieChart,
        testTag = "nav_tab_reports"
    ),
    BUDGETS(
        route = FinoraRoutes.ROUTE_BUDGETS,
        labelRes = R.string.nav_budgets,
        selectedIcon = Icons.Rounded.AccountBalanceWallet,
        unselectedIcon = Icons.Outlined.AccountBalanceWallet,
        testTag = "nav_tab_budgets"
    );

    fun localizedLabel(strings: AppStrings): String = when (this) {
        DASHBOARD -> strings.navDashboard
        TRANSACTIONS -> strings.navTransactions
        REPORTS -> strings.navReports
        BUDGETS -> strings.navBudgets
    }
}

fun NavHostController.navigateToFinoraTab(route: String) {
    if (currentDestination?.route == route) return
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

fun NavHostController.openVisualPieReport() {
    if (currentDestination?.route == FinoraRoutes.ROUTE_VISUAL_PIE_REPORT) return
    navigate(FinoraRoutes.ROUTE_VISUAL_PIE_REPORT) {
        launchSingleTop = true
    }
}

fun NavHostController.openFinancialTools(tab: FinancialToolTab = FinancialToolTab.DEBTS) {
    navigate(FinoraRoutes.toolsRoute(tab)) {
        launchSingleTop = true
    }
}

private const val TAB_SLIDE_DURATION_MS = 300
private const val TAB_FADE_IN_DURATION_MS = 260
private const val TAB_FADE_OUT_DURATION_MS = 200
private const val DETAIL_ENTER_DURATION_MS = 320
private const val DETAIL_EXIT_DURATION_MS = 240

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabEnterTransition(isRtl: Boolean): EnterTransition {
    val fromIdx = FinoraRoutes.tabIndexFor(initialState.destination.route)
    val toIdx = FinoraRoutes.tabIndexFor(targetState.destination.route)
    if (fromIdx == -1 || toIdx == -1) {
        return fadeIn(animationSpec = tween(TAB_FADE_IN_DURATION_MS, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.98f, animationSpec = tween(TAB_FADE_IN_DURATION_MS, easing = FastOutSlowInEasing))
    }
    val forwardDir = if (isRtl) -1 else 1
    val enterDir = if (toIdx >= fromIdx) forwardDir else -forwardDir
    return slideInHorizontally(
        animationSpec = tween(TAB_SLIDE_DURATION_MS, easing = FastOutSlowInEasing),
        initialOffsetX = { fullWidth -> (fullWidth / 5) * enterDir }
    ) + fadeIn(animationSpec = tween(TAB_FADE_IN_DURATION_MS, easing = FastOutSlowInEasing))
}

private fun AnimatedContentTransitionScope<NavBackStackEntry>.tabExitTransition(isRtl: Boolean): ExitTransition {
    val fromIdx = FinoraRoutes.tabIndexFor(initialState.destination.route)
    val toIdx = FinoraRoutes.tabIndexFor(targetState.destination.route)
    if (fromIdx == -1 || toIdx == -1) {
        return fadeOut(animationSpec = tween(TAB_FADE_OUT_DURATION_MS, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.98f, animationSpec = tween(TAB_FADE_OUT_DURATION_MS, easing = FastOutSlowInEasing))
    }
    val forwardExitDir = if (isRtl) 1 else -1
    val exitDir = if (toIdx >= fromIdx) forwardExitDir else -forwardExitDir
    return slideOutHorizontally(
        animationSpec = tween(TAB_SLIDE_DURATION_MS - 40, easing = FastOutSlowInEasing),
        targetOffsetX = { fullWidth -> (fullWidth / 7) * exitDir }
    ) + fadeOut(animationSpec = tween(TAB_FADE_OUT_DURATION_MS, easing = FastOutSlowInEasing))
}

private fun detailEnterTransition(): EnterTransition =
    slideInVertically(
        animationSpec = tween(DETAIL_ENTER_DURATION_MS, easing = FastOutSlowInEasing),
        initialOffsetY = { fullHeight -> fullHeight / 8 }
    ) + fadeIn(
        animationSpec = tween(DETAIL_ENTER_DURATION_MS - 40, easing = FastOutSlowInEasing)
    ) + scaleIn(
        initialScale = 0.96f,
        animationSpec = tween(DETAIL_ENTER_DURATION_MS, easing = FastOutSlowInEasing)
    )

private fun detailPopExitTransition(): ExitTransition =
    slideOutVertically(
        animationSpec = tween(DETAIL_EXIT_DURATION_MS, easing = FastOutSlowInEasing),
        targetOffsetY = { fullHeight -> fullHeight / 8 }
    ) + fadeOut(
        animationSpec = tween(DETAIL_EXIT_DURATION_MS - 20, easing = FastOutSlowInEasing)
    ) + scaleOut(
        targetScale = 0.96f,
        animationSpec = tween(DETAIL_EXIT_DURATION_MS, easing = FastOutSlowInEasing)
    )

@Composable
fun FinoraNavHost(
    navController: NavHostController,
    state: FinanceUiState.Ready,
    filterState: FilterState,
    userEmail: String?,
    isGuestMode: Boolean,
    guestProfile: GuestProfile?,
    isConnectingGoogle: Boolean,
    themeMode: ThemeMode,
    themePalette: AppThemePalette,
    cornerStyle: CornerStyle,
    language: AppLanguage,
    hideBalances: Boolean,
    hasNotificationPermission: Boolean,
    aiAdviceState: AiAdviceUiState,
    savingsGoals: List<SavingsGoal>,
    driveStatus: DriveBackupStatus,
    isDriveBusy: Boolean,
    isCheckingUpdate: Boolean,
    availableUpdate: AppUpdateInfo?,
    bankSmsAutoEnabled: Boolean,
    hasSmsPermission: Boolean,
    bankSmsRules: List<BankSmsRule>,
    bankSmsImportedCount: Int,
    onRequestNotificationPermission: () -> Unit,
    onToggleBankSmsAutoEnabled: (Boolean) -> Unit,
    onRequestSmsPermission: () -> Unit,
    onAddBankSmsRule: () -> Unit,
    onEditBankSmsRule: (BankSmsRule) -> Unit,
    onToggleBankSmsRuleEnabled: (BankSmsRule, Boolean) -> Unit,
    onDeleteBankSmsRule: (String) -> Unit,
    onOpenTestBankSmsSheet: () -> Unit,
    onPreviousMonth: () -> Unit,
    onNextMonth: () -> Unit,
    onJumpToCurrentMonth: () -> Unit,
    onRefreshAiAdvice: () -> Unit,
    onOpenAskAiSheet: () -> Unit,
    onPromptSignInForAi: () -> Unit,
    onAddSavingsGoal: () -> Unit,
    onContributeSavingsGoal: (SavingsGoal) -> Unit,
    onDeleteSavingsGoal: (SavingsGoal) -> Unit,
    onToggleMidnightAutoBackup: (Boolean) -> Unit,
    onBackupNowToDrive: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    onCheckForUpdates: () -> Unit,
    onDownloadUpdateInBrowser: (AppUpdateInfo) -> Unit,
    onOpenUpdateDetails: (AppUpdateInfo) -> Unit,
    onViewWhatsNew: () -> Unit,
    onQuickAddTransaction: (TransactionType) -> Unit,
    onOpenTransfer: () -> Unit,
    onTransactionClick: (FinanceTransaction) -> Unit,
    onOpenOverallBudgetEditor: () -> Unit,
    onAccountClick: (FinanceAccount) -> Unit,
    onAddAccount: () -> Unit,
    onAddBudget: () -> Unit,
    onEditBudget: (BudgetProgressItem) -> Unit,
    onDeleteBudget: (String) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onTypeFilterChange: (TransactionFilterType) -> Unit,
    onCategoryFilterChange: (String?) -> Unit,
    onClearFilters: () -> Unit,
    onExportCsvClick: () -> Unit,
    onShareReport: () -> Unit,
    onCurrencySelected: (CurrencyUnit) -> Unit,
    onLanguageSelected: (AppLanguage) -> Unit,
    onThemeModeSelected: (ThemeMode) -> Unit,
    onThemePaletteSelected: (AppThemePalette) -> Unit,
    onCornerStyleSelected: (CornerStyle) -> Unit,
    onHideBalancesChanged: (Boolean) -> Unit,
    onConnectGoogleAccount: () -> Unit,
    onSignOutClick: () -> Unit,
    lockState: AppLockState = AppLockState(),
    onToggleAppLock: (Boolean) -> Unit = {},
    onToggleAppLockBiometric: (Boolean) -> Unit = {},
    onOpenPinSetup: () -> Unit = {},
    debtRecords: List<DebtRecord> = emptyList(),
    portfolioAssets: List<PortfolioAsset> = emptyList(),
    recurringSchedules: List<RecurringSchedule> = emptyList(),
    customCategories: List<CustomCategorySpec> = emptyList(),
    onSaveDebtRecord: (DebtRecord) -> Unit = {},
    onRecordDebtPayment: (DebtRecord, Long, Boolean) -> Unit = { _, _, _ -> },
    onDeleteDebtRecord: (DebtRecord) -> Unit = {},
    onSavePortfolioAsset: (PortfolioAsset) -> Unit = {},
    onUpdateAssetUnitPrice: (PortfolioAsset, Long) -> Unit = { _, _ -> },
    onDeletePortfolioAsset: (PortfolioAsset) -> Unit = {},
    onSaveRecurringSchedule: (RecurringSchedule) -> Unit = {},
    onToggleRecurringEnabled: (RecurringSchedule, Boolean) -> Unit = { _, _ -> },
    onRunRecurringNow: (RecurringSchedule) -> Unit = {},
    onDeleteRecurringSchedule: (RecurringSchedule) -> Unit = {},
    onSaveCustomCategory: (CustomCategorySpec) -> Unit = {},
    onDeleteCustomCategory: (CustomCategorySpec) -> Unit = {},
    onRecordSplitMyShare: (String, Long) -> Unit = { _, _ -> },
    onRecordSplitReceivables: (List<SplitTransfer>) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val isRtl = language.isRtl

    NavHost(
        navController = navController,
        startDestination = FinoraRoutes.ROUTE_DASHBOARD,
        modifier = modifier,
        enterTransition = { tabEnterTransition(isRtl) },
        exitTransition = { tabExitTransition(isRtl) },
        popEnterTransition = { tabEnterTransition(isRtl) },
        popExitTransition = { tabExitTransition(isRtl) }
    ) {
        composable(route = FinoraRoutes.ROUTE_DASHBOARD) {
            DashboardScreen(
                state = state,
                isGuestMode = isGuestMode,
                isConnectingGoogle = isConnectingGoogle,
                userEmail = userEmail,
                aiAdviceState = aiAdviceState,
                savingsGoals = savingsGoals,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrentMonth = onJumpToCurrentMonth,
                onRefreshAiAdvice = onRefreshAiAdvice,
                onOpenAskAiSheet = onOpenAskAiSheet,
                onPromptSignInForAi = onPromptSignInForAi,
                onAddSavingsGoal = onAddSavingsGoal,
                onContributeSavingsGoal = onContributeSavingsGoal,
                onDeleteSavingsGoal = onDeleteSavingsGoal,
                onQuickAddTransaction = onQuickAddTransaction,
                onOpenTransfer = onOpenTransfer,
                onTransactionClick = onTransactionClick,
                onViewAllTransactions = {
                    navController.navigateToFinoraTab(FinoraRoutes.ROUTE_TRANSACTIONS)
                },
                onOpenReports = {
                    navController.navigateToFinoraTab(FinoraRoutes.ROUTE_REPORTS)
                },
                onOpenVisualPieReport = {
                    navController.openVisualPieReport()
                },
                onOpenBudgets = {
                    navController.navigateToFinoraTab(FinoraRoutes.ROUTE_BUDGETS)
                },
                onOpenOverallBudgetEditor = onOpenOverallBudgetEditor,
                onAccountClick = onAccountClick,
                onToggleHideBalances = { onHideBalancesChanged(!hideBalances) },
                activeDebtsCount = debtRecords.count { !it.isSettled },
                portfolioTotalValue = portfolioAssets.sumOf { it.currentValue },
                onOpenFinancialTool = { tab -> navController.openFinancialTools(tab) }
            )
        }

        composable(route = FinoraRoutes.ROUTE_TRANSACTIONS) {
            TransactionsScreen(
                state = state,
                filterState = filterState,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrentMonth = onJumpToCurrentMonth,
                onSearchQueryChange = onSearchQueryChange,
                onTypeFilterChange = onTypeFilterChange,
                onCategoryFilterChange = onCategoryFilterChange,
                onClearFilters = onClearFilters,
                onTransactionClick = onTransactionClick,
                onAddTransactionClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
                onExportCsvClick = onExportCsvClick
            )
        }

        composable(route = FinoraRoutes.ROUTE_REPORTS) {
            ReportsScreen(
                state = state,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrentMonth = onJumpToCurrentMonth,
                onOpenVisualPieReport = {
                    navController.openVisualPieReport()
                },
                onExportCsvClick = onExportCsvClick,
                onShareReport = onShareReport,
                onAddTransactionClick = { onQuickAddTransaction(TransactionType.EXPENSE) },
                onTransactionClick = onTransactionClick
            )
        }

        composable(route = FinoraRoutes.ROUTE_BUDGETS) {
            BudgetsAccountsScreen(
                state = state,
                userEmail = userEmail,
                isGuestMode = isGuestMode,
                guestProfile = guestProfile,
                isConnectingGoogle = isConnectingGoogle,
                themeMode = themeMode,
                themePalette = themePalette,
                cornerStyle = cornerStyle,
                language = language,
                hideBalances = hideBalances,
                hasNotificationPermission = hasNotificationPermission,
                driveStatus = driveStatus,
                isDriveBusy = isDriveBusy,
                isCheckingUpdate = isCheckingUpdate,
                availableUpdate = availableUpdate,
                bankSmsAutoEnabled = bankSmsAutoEnabled,
                hasSmsPermission = hasSmsPermission,
                bankSmsRules = bankSmsRules,
                bankSmsImportedCount = bankSmsImportedCount,
                onRequestNotificationPermission = onRequestNotificationPermission,
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrentMonth = onJumpToCurrentMonth,
                onOpenOverallBudgetEditor = onOpenOverallBudgetEditor,
                onAddBudget = onAddBudget,
                onEditBudget = onEditBudget,
                onDeleteBudget = onDeleteBudget,
                onAddAccount = onAddAccount,
                onEditAccount = onAccountClick,
                onCurrencySelected = onCurrencySelected,
                onLanguageSelected = onLanguageSelected,
                onThemeModeSelected = onThemeModeSelected,
                onThemePaletteSelected = onThemePaletteSelected,
                onCornerStyleSelected = onCornerStyleSelected,
                onHideBalancesChanged = onHideBalancesChanged,
                onToggleBankSmsAutoEnabled = onToggleBankSmsAutoEnabled,
                onRequestSmsPermission = onRequestSmsPermission,
                onAddBankSmsRule = onAddBankSmsRule,
                onEditBankSmsRule = onEditBankSmsRule,
                onToggleBankSmsRuleEnabled = onToggleBankSmsRuleEnabled,
                onDeleteBankSmsRule = onDeleteBankSmsRule,
                onOpenTestBankSmsSheet = onOpenTestBankSmsSheet,
                onToggleMidnightAutoBackup = onToggleMidnightAutoBackup,
                onBackupNowToDrive = onBackupNowToDrive,
                onRestoreFromDrive = onRestoreFromDrive,
                onCheckForUpdates = onCheckForUpdates,
                onDownloadUpdateInBrowser = onDownloadUpdateInBrowser,
                onOpenUpdateDetails = onOpenUpdateDetails,
                onViewWhatsNew = onViewWhatsNew,
                onExportCsvClick = onExportCsvClick,
                onConnectGoogleAccount = onConnectGoogleAccount,
                onSignOutClick = onSignOutClick,
                lockState = lockState,
                onToggleAppLock = onToggleAppLock,
                onToggleAppLockBiometric = onToggleAppLockBiometric,
                onOpenPinSetup = onOpenPinSetup,
                onOpenFinancialTools = { navController.openFinancialTools(FinancialToolTab.DEBTS) }
            )
        }

        composable(
            route = FinoraRoutes.ROUTE_VISUAL_PIE_REPORT,
            enterTransition = { detailEnterTransition() },
            exitTransition = { detailPopExitTransition() },
            popEnterTransition = { detailEnterTransition() },
            popExitTransition = { detailPopExitTransition() }
        ) {
            VisualPieReportScreen(
                state = state,
                onBack = { navController.popBackStack() },
                onPreviousMonth = onPreviousMonth,
                onNextMonth = onNextMonth,
                onJumpToCurrentMonth = onJumpToCurrentMonth,
                onShareReport = onShareReport,
                onTransactionClick = onTransactionClick,
                onAddExpenseClick = { onQuickAddTransaction(TransactionType.EXPENSE) }
            )
        }

        composable(
            route = FinoraRoutes.ROUTE_TOOLS_PATTERN,
            arguments = listOf(navArgument("tab") { type = NavType.StringType; defaultValue = FinancialToolTab.DEBTS.key }),
            enterTransition = { detailEnterTransition() },
            exitTransition = { detailPopExitTransition() },
            popEnterTransition = { detailEnterTransition() },
            popExitTransition = { detailPopExitTransition() }
        ) { backStackEntry ->
            val initialTab = FinancialToolTab.fromKey(backStackEntry.arguments?.getString("tab"))
            FinancialToolsScreen(
                initialTab = initialTab,
                currency = state.currency,
                accounts = state.accountsWithBalance.map { it.account },
                accountsNetBalance = state.totalNetBalance,
                debtRecords = debtRecords,
                portfolioAssets = portfolioAssets,
                recurringSchedules = recurringSchedules,
                customCategories = customCategories,
                onBack = { navController.popBackStack() },
                onSaveDebtRecord = onSaveDebtRecord,
                onRecordDebtPayment = onRecordDebtPayment,
                onDeleteDebtRecord = onDeleteDebtRecord,
                onSavePortfolioAsset = onSavePortfolioAsset,
                onUpdateAssetUnitPrice = onUpdateAssetUnitPrice,
                onDeletePortfolioAsset = onDeletePortfolioAsset,
                onSaveRecurringSchedule = onSaveRecurringSchedule,
                onToggleRecurringEnabled = onToggleRecurringEnabled,
                onRunRecurringNow = onRunRecurringNow,
                onDeleteRecurringSchedule = onDeleteRecurringSchedule,
                onSaveCustomCategory = onSaveCustomCategory,
                onDeleteCustomCategory = onDeleteCustomCategory,
                onRecordSplitMyShare = onRecordSplitMyShare,
                onRecordSplitReceivables = onRecordSplitReceivables
            )
        }
    }
}
