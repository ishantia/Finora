package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.ReportProblem
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.isFirebaseConfigured
import com.example.auth.signOutUser
import com.example.data.FinanceDataSource
import com.example.data.FinanceRepository
import com.example.data.LocalGuestFinanceRepository
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
import com.example.model.BudgetProgressItem
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.ui.components.AccountEditorSheet
import com.example.ui.components.BudgetEditorSheet
import com.example.ui.components.CsvExportSheet
import com.example.ui.components.OverallBudgetEditorSheet
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.components.TransferMoneySheet
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BudgetsAccountsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.ReportsScreen
import com.example.ui.screens.TransactionsScreen
import com.example.ui.screens.VisualPieReportScreen
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ThemeMode
import com.example.util.BudgetAlertNotifier
import com.example.util.BudgetAlertPreferences
import com.example.util.CsvExporter
import com.example.util.PersianCalendarUtils
import com.example.viewmodel.FinanceUiState
import com.example.viewmodel.FinanceViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class MainTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    DASHBOARD(R.string.nav_dashboard, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard, "nav_tab_dashboard"),
    TRANSACTIONS(R.string.nav_transactions, Icons.Rounded.ReceiptLong, Icons.Outlined.ReceiptLong, "nav_tab_transactions"),
    REPORTS(R.string.nav_reports, Icons.Rounded.PieChart, Icons.Outlined.PieChart, "nav_tab_reports"),
    BUDGETS(R.string.nav_budgets, Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_tab_budgets")
}

private sealed interface ActiveDestination {
    data class Tab(val tab: MainTab) : ActiveDestination
    data object VisualPieReport : ActiveDestination
}

private enum class RootSessionState { AUTH, GOOGLE_USER, GUEST }

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            var themeMode by rememberSaveable { mutableStateOf(ThemeMode.SYSTEM) }
            FinoraTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(
                        themeMode = themeMode,
                        onThemeModeChange = { themeMode = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
    val isFirebaseReady = remember(context) { isFirebaseConfigured(context) }
    var currentUser by remember(isFirebaseReady) {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }
    var isGuestMode by rememberSaveable { mutableStateOf(false) }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    isGuestMode = false
                }
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    val user = currentUser
    val sessionState = when {
        user != null -> RootSessionState.GOOGLE_USER
        isGuestMode -> RootSessionState.GUEST
        else -> RootSessionState.AUTH
    }

    AnimatedContent(
        targetState = sessionState,
        transitionSpec = {
            (fadeIn(animationSpec = tween(320, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.97f, animationSpec = tween(320, easing = FastOutSlowInEasing)))
                .togetherWith(
                    fadeOut(animationSpec = tween(220, easing = FastOutSlowInEasing))
                )
        },
        label = "root_session_transition"
    ) { targetSession ->
        when (targetSession) {
            RootSessionState.GOOGLE_USER -> {
                val activeUser = currentUser
                if (activeUser != null) {
                    val uid = activeUser.uid
                    key(uid) {
                        AuthenticatedFinanceApp(
                            currentUserId = uid,
                            userDisplayName = activeUser.displayName ?: "",
                            userEmail = activeUser.email,
                            isGuestMode = false,
                            themeMode = themeMode,
                            onThemeModeChange = onThemeModeChange,
                            onExitGuestMode = {}
                        )
                    }
                }
            }
            RootSessionState.GUEST -> {
                key(LocalGuestFinanceRepository.GUEST_UID) {
                    AuthenticatedFinanceApp(
                        currentUserId = LocalGuestFinanceRepository.GUEST_UID,
                        userDisplayName = "کاربر مهمان",
                        userEmail = null,
                        isGuestMode = true,
                        themeMode = themeMode,
                        onThemeModeChange = onThemeModeChange,
                        onExitGuestMode = { isGuestMode = false }
                    )
                }
            }
            RootSessionState.AUTH -> {
                AuthScreen(
                    onAuthSuccess = {
                        isGuestMode = false
                        if (isFirebaseReady) {
                            currentUser = Firebase.auth.currentUser
                        }
                    },
                    onGuestSignIn = {
                        isGuestMode = true
                    }
                )
            }
        }
    }
}

@Composable
private fun AuthenticatedFinanceApp(
    currentUserId: String,
    userDisplayName: String,
    userEmail: String?,
    isGuestMode: Boolean,
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
    onExitGuestMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: FinanceViewModel = viewModel(
        key = if (isGuestMode) "guest_${LocalGuestFinanceRepository.GUEST_UID}" else currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dataSource: FinanceDataSource = if (isGuestMode) {
                    LocalGuestFinanceRepository(app)
                } else {
                    val databaseId = app.getString(R.string.firestore_database_id)
                    val db = FirebaseFirestore.getInstance(databaseId)
                    FinanceRepository(db)
                }
                FinanceViewModel(
                    repository = dataSource,
                    alertPreferences = BudgetAlertPreferences(app),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    var activeTab by rememberSaveable { mutableStateOf(MainTab.DASHBOARD) }
    var showVisualPieReport by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Notification permission state (Android 13+)
    var hasNotificationPermission by remember {
        mutableStateOf(BudgetAlertNotifier.hasNotificationPermission(context))
    }
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted || BudgetAlertNotifier.hasNotificationPermission(context)
    }
    val requestNotificationPermission: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            hasNotificationPermission = true
        }
    }

    LaunchedEffect(Unit) {
        BudgetAlertNotifier.ensureChannel(context)
    }

    // Modal Sheet & Alert states
    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }

    var showTransferSheet by remember { mutableStateOf(false) }

    var showOverallBudgetSheet by remember { mutableStateOf(false) }
    var activePopupAlert by remember { mutableStateOf<BudgetAlertItem?>(null) }

    var showCsvExportSheet by remember { mutableStateOf(false) }
    var pendingCsvContent by remember { mutableStateOf<String?>(null) }
    var pendingCsvRowCount by remember { mutableIntStateOf(0) }

    val createCsvDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        val content = pendingCsvContent
        val rowCount = pendingCsvRowCount
        pendingCsvContent = null
        pendingCsvRowCount = 0
        if (uri != null && content != null) {
            scope.launch {
                val writeResult = CsvExporter.writeCsvToUri(context, uri, content)
                writeResult.onSuccess {
                    val countFa = PersianCalendarUtils.toPersianDigits(rowCount.toString())
                    viewModel.showFeedback("فایل CSV با $countFa ردیف با موفقیت ذخیره شد")
                }.onFailure { err ->
                    viewModel.showFeedback(err.localizedMessage ?: "خطا در ذخیره فایل CSV")
                }
            }
        }
    }

    var showBudgetSheet by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<BudgetProgressItem?>(null) }

    var showAccountSheet by remember { mutableStateOf(false) }
    var editingAccount by remember { mutableStateOf<FinanceAccount?>(null) }

    LaunchedEffect(viewModel) {
        viewModel.feedbackMessages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.budgetAlertEvents.collect { alert ->
            activePopupAlert = alert
            BudgetAlertNotifier.notifyBudgetAlert(context, alert)
        }
    }

    // Back press on secondary tabs returns cleanly to Dashboard
    BackHandler(enabled = activeTab != MainTab.DASHBOARD) {
        activeTab = MainTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = !useNavigationRail && !showVisualPieReport,
                    enter = fadeIn(tween(220)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            },
            floatingActionButton = {
                if (uiState is FinanceUiState.Ready) {
                    FloatingActionButton(
                        onClick = {
                            editingTransaction = null
                            initialTxType = TransactionType.EXPENSE
                            showTransactionSheet = true
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.testTag("add_transaction_fab")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.add_transaction),
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavigationRail && !showVisualPieReport) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes)
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (val state = uiState) {
                        is FinanceUiState.Loading -> {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "در حال بارگذاری اطلاعات مالی...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        is FinanceUiState.Error -> {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "خطا در اتصال به پایگاه داده",
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.error
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }

                        is FinanceUiState.Ready -> {
                            val shareMonthlyReport: () -> Unit = {
                                val reportText = viewModel.buildShareableReportText(state)
                                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, "گزارش مالی ماهانه فینورا")
                                    putExtra(Intent.EXTRA_TEXT, reportText)
                                }
                                context.startActivity(
                                    Intent.createChooser(shareIntent, "اشتراک‌گذاری گزارش مالی")
                                )
                            }

                            val activeDestination: ActiveDestination = if (showVisualPieReport) {
                                ActiveDestination.VisualPieReport
                            } else {
                                ActiveDestination.Tab(activeTab)
                            }

                            AnimatedContent(
                                targetState = activeDestination,
                                transitionSpec = {
                                    when {
                                        targetState is ActiveDestination.VisualPieReport -> {
                                            (slideInVertically(
                                                animationSpec = tween(300, easing = FastOutSlowInEasing),
                                                initialOffsetY = { it / 10 }
                                            ) + fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                                scaleIn(initialScale = 0.96f, animationSpec = tween(280, easing = FastOutSlowInEasing)))
                                                .togetherWith(
                                                    fadeOut(tween(180, easing = FastOutSlowInEasing))
                                                )
                                        }
                                        initialState is ActiveDestination.VisualPieReport -> {
                                            (fadeIn(tween(240, easing = FastOutSlowInEasing)) +
                                                scaleIn(initialScale = 0.98f, animationSpec = tween(240, easing = FastOutSlowInEasing)))
                                                .togetherWith(
                                                    slideOutVertically(
                                                        animationSpec = tween(240, easing = FastOutSlowInEasing),
                                                        targetOffsetY = { it / 10 }
                                                    ) + fadeOut(tween(200, easing = FastOutSlowInEasing)) +
                                                        scaleOut(targetScale = 0.96f, animationSpec = tween(220))
                                                )
                                        }
                                        initialState is ActiveDestination.Tab && targetState is ActiveDestination.Tab -> {
                                            val fromIdx = (initialState as ActiveDestination.Tab).tab.ordinal
                                            val toIdx = (targetState as ActiveDestination.Tab).tab.ordinal
                                            // RTL directional slide: advancing to next tab glides from left (-x)
                                            val enterDir = if (toIdx >= fromIdx) -1 else 1
                                            val exitDir = -enterDir
                                            (slideInHorizontally(
                                                animationSpec = tween(280, easing = FastOutSlowInEasing),
                                                initialOffsetX = { fullWidth -> (fullWidth / 8) * enterDir }
                                            ) + fadeIn(tween(240, easing = FastOutSlowInEasing)))
                                                .togetherWith(
                                                    slideOutHorizontally(
                                                        animationSpec = tween(220, easing = FastOutSlowInEasing),
                                                        targetOffsetX = { fullWidth -> (fullWidth / 10) * exitDir }
                                                    ) + fadeOut(tween(180, easing = FastOutSlowInEasing))
                                                )
                                        }
                                        else -> {
                                            fadeIn(tween(240)).togetherWith(fadeOut(tween(180)))
                                        }
                                    }
                                },
                                label = "main_screen_transition"
                            ) { destination ->
                                when (destination) {
                                    is ActiveDestination.VisualPieReport -> VisualPieReportScreen(
                                        state = state,
                                        onBack = { showVisualPieReport = false },
                                        onPreviousMonth = viewModel::goToPreviousMonth,
                                        onNextMonth = viewModel::goToNextMonth,
                                        onShareReport = shareMonthlyReport,
                                        onTransactionClick = { tx ->
                                            editingTransaction = tx
                                            initialTxType = tx.parsedType()
                                            showTransactionSheet = true
                                        },
                                        onAddExpenseClick = {
                                            editingTransaction = null
                                            initialTxType = TransactionType.EXPENSE
                                            showTransactionSheet = true
                                        }
                                    )

                                    is ActiveDestination.Tab -> when (destination.tab) {
                                        MainTab.DASHBOARD -> DashboardScreen(
                                            state = state,
                                            onPreviousMonth = viewModel::goToPreviousMonth,
                                            onNextMonth = viewModel::goToNextMonth,
                                            onQuickAddTransaction = { type ->
                                                editingTransaction = null
                                                initialTxType = type
                                                showTransactionSheet = true
                                            },
                                            onOpenTransfer = { showTransferSheet = true },
                                            onTransactionClick = { tx ->
                                                editingTransaction = tx
                                                initialTxType = tx.parsedType()
                                                showTransactionSheet = true
                                            },
                                            onViewAllTransactions = { activeTab = MainTab.TRANSACTIONS },
                                            onOpenReports = { activeTab = MainTab.REPORTS },
                                            onOpenVisualPieReport = { showVisualPieReport = true },
                                            onOpenBudgets = { activeTab = MainTab.BUDGETS },
                                            onOpenOverallBudgetEditor = { showOverallBudgetSheet = true },
                                            onAccountClick = { acc ->
                                                editingAccount = acc
                                                showAccountSheet = true
                                            }
                                        )

                                        MainTab.TRANSACTIONS -> TransactionsScreen(
                                            state = state,
                                            filterState = filterState,
                                            onPreviousMonth = viewModel::goToPreviousMonth,
                                            onNextMonth = viewModel::goToNextMonth,
                                            onSearchQueryChange = viewModel::updateSearchQuery,
                                            onTypeFilterChange = viewModel::updateTypeFilter,
                                            onCategoryFilterChange = viewModel::updateCategoryFilter,
                                            onClearFilters = viewModel::clearFilters,
                                            onTransactionClick = { tx ->
                                                editingTransaction = tx
                                                initialTxType = tx.parsedType()
                                                showTransactionSheet = true
                                            },
                                            onAddTransactionClick = {
                                                editingTransaction = null
                                                initialTxType = TransactionType.EXPENSE
                                                showTransactionSheet = true
                                            },
                                            onExportCsvClick = { showCsvExportSheet = true }
                                        )

                                        MainTab.REPORTS -> ReportsScreen(
                                            state = state,
                                            onPreviousMonth = viewModel::goToPreviousMonth,
                                            onNextMonth = viewModel::goToNextMonth,
                                            onOpenVisualPieReport = { showVisualPieReport = true },
                                            onExportCsvClick = { showCsvExportSheet = true },
                                            onShareReport = shareMonthlyReport,
                                            onAddTransactionClick = {
                                                editingTransaction = null
                                                initialTxType = TransactionType.EXPENSE
                                                showTransactionSheet = true
                                            }
                                        )

                                        MainTab.BUDGETS -> BudgetsAccountsScreen(
                                            state = state,
                                            userEmail = userEmail,
                                            isGuestMode = isGuestMode,
                                            themeMode = themeMode,
                                            hasNotificationPermission = hasNotificationPermission,
                                            onRequestNotificationPermission = requestNotificationPermission,
                                            onPreviousMonth = viewModel::goToPreviousMonth,
                                            onNextMonth = viewModel::goToNextMonth,
                                            onOpenOverallBudgetEditor = { showOverallBudgetSheet = true },
                                            onAddBudget = {
                                                editingBudget = null
                                                showBudgetSheet = true
                                            },
                                            onEditBudget = { budgetItem ->
                                                editingBudget = budgetItem
                                                showBudgetSheet = true
                                            },
                                            onDeleteBudget = { id -> viewModel.deleteBudget(id) },
                                            onAddAccount = {
                                                editingAccount = null
                                                showAccountSheet = true
                                            },
                                            onEditAccount = { acc ->
                                                editingAccount = acc
                                                showAccountSheet = true
                                            },
                                            onCurrencySelected = viewModel::updateCurrency,
                                            onThemeModeSelected = onThemeModeChange,
                                            onExportCsvClick = { showCsvExportSheet = true },
                                            onSignOutClick = {
                                                if (isGuestMode) {
                                                    onExitGuestMode()
                                                } else {
                                                    signOutUser(credentialManager, scope)
                                                }
                                            }
                                        )
                                    }
                                }
                            }

                            // Modal Bottom Sheets
                            if (showTransactionSheet) {
                                TransactionEditorSheet(
                                    existingTransaction = editingTransaction,
                                    initialType = initialTxType,
                                    accounts = state.accountsWithBalance.map { it.account },
                                    currency = state.currency,
                                    isSubmitting = isSubmitting,
                                    onDismiss = { showTransactionSheet = false },
                                    onSave = { id, title, amount, type, catId, accId, epoch, note, recurring ->
                                        viewModel.saveTransaction(
                                            existingId = id,
                                            title = title,
                                            amount = amount,
                                            type = type,
                                            categoryId = catId,
                                            accountId = accId,
                                            dateEpochMillis = epoch,
                                            note = note,
                                            recurring = recurring
                                        ) {
                                            showTransactionSheet = false
                                        }
                                    },
                                    onDelete = { txId ->
                                        viewModel.deleteTransaction(txId) {
                                            showTransactionSheet = false
                                        }
                                    }
                                )
                            }

                            if (showTransferSheet) {
                                TransferMoneySheet(
                                    accounts = state.accountsWithBalance.map { it.account },
                                    currency = state.currency,
                                    isSubmitting = isSubmitting,
                                    onDismiss = { showTransferSheet = false },
                                    onTransfer = { fromAcc, toAcc, amount, note ->
                                        viewModel.transferMoney(fromAcc, toAcc, amount, note) {
                                            showTransferSheet = false
                                        }
                                    }
                                )
                            }

                            if (showBudgetSheet) {
                                BudgetEditorSheet(
                                    initialCategoryId = editingBudget?.budget?.categoryId,
                                    initialLimit = editingBudget?.budget?.limitAmount,
                                    yearMonth = state.selectedYearMonth,
                                    currency = state.currency,
                                    isSubmitting = isSubmitting,
                                    onDismiss = { showBudgetSheet = false },
                                    onSave = { catId, limit ->
                                        viewModel.saveBudget(catId, limit) {
                                            showBudgetSheet = false
                                        }
                                    }
                                )
                            }

                            if (showOverallBudgetSheet) {
                                OverallBudgetEditorSheet(
                                    existingBudget = state.overallBudgetStatus.budget,
                                    currentSpent = state.overallBudgetStatus.spentAmount,
                                    initialThresholdPercent = state.budgetWarningThresholdPercent,
                                    yearMonth = state.selectedYearMonth,
                                    currency = state.currency,
                                    hasNotificationPermission = hasNotificationPermission,
                                    isSubmitting = isSubmitting,
                                    onRequestNotificationPermission = requestNotificationPermission,
                                    onDismiss = { showOverallBudgetSheet = false },
                                    onSave = { limitAmount, thresholdPct ->
                                        viewModel.saveOverallMonthlyBudget(limitAmount, thresholdPct) {
                                            showOverallBudgetSheet = false
                                        }
                                    },
                                    onDelete = state.overallBudgetStatus.budget?.let {
                                        { budgetId ->
                                            viewModel.deleteBudget(budgetId) {
                                                showOverallBudgetSheet = false
                                            }
                                        }
                                    }
                                )
                            }

                            if (showCsvExportSheet) {
                                CsvExportSheet(
                                    selectedYearMonth = state.selectedYearMonth,
                                    monthTransactions = state.monthTransactions,
                                    allTransactions = state.allTransactions,
                                    currency = state.currency,
                                    onDismiss = { showCsvExportSheet = false },
                                    onConfirmExport = { exportScope ->
                                        val rows = CsvExporter.filterTransactionsForScope(
                                            scope = exportScope,
                                            monthTransactions = state.monthTransactions,
                                            allTransactions = state.allTransactions
                                        )
                                        val csvContent = CsvExporter.generateCsvContent(
                                            transactions = rows,
                                            accounts = state.accountsWithBalance,
                                            currency = state.currency
                                        )
                                        val fileName = CsvExporter.suggestFileName(
                                            scope = exportScope,
                                            selectedYearMonth = state.selectedYearMonth
                                        )
                                        pendingCsvContent = csvContent
                                        pendingCsvRowCount = rows.size
                                        showCsvExportSheet = false
                                        createCsvDocumentLauncher.launch(fileName)
                                    }
                                )
                            }

                            if (showAccountSheet) {
                                AccountEditorSheet(
                                    existingAccount = editingAccount,
                                    currency = state.currency,
                                    isSubmitting = isSubmitting,
                                    onDismiss = { showAccountSheet = false },
                                    onSave = { accId, name, type, balance, colorHex ->
                                        viewModel.saveAccount(accId, name, type, balance, colorHex) {
                                            showAccountSheet = false
                                        }
                                    },
                                    onDelete = if (state.accountsWithBalance.size > 1) {
                                        { accId ->
                                            viewModel.deleteAccount(accId) {
                                                showAccountSheet = false
                                            }
                                        }
                                    } else null
                                )
                            }

                            activePopupAlert?.let { alert ->
                                val financeColors = LocalFinanceColors.current
                                val isExceeded = alert.severity == BudgetAlertSeverity.EXCEEDED
                                val accentColor = if (isExceeded) financeColors.expense else financeColors.warning
                                AlertDialog(
                                    onDismissRequest = { activePopupAlert = null },
                                    icon = {
                                        Icon(
                                            imageVector = if (isExceeded) Icons.Rounded.ReportProblem else Icons.Rounded.NotificationsActive,
                                            contentDescription = alert.title,
                                            tint = accentColor,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    },
                                    title = {
                                        Text(
                                            text = alert.title,
                                            fontWeight = FontWeight.Bold,
                                            textAlign = TextAlign.Center
                                        )
                                    },
                                    text = {
                                        Text(
                                            text = alert.message,
                                            style = MaterialTheme.typography.bodyMedium
                                        )
                                    },
                                    confirmButton = {
                                        Button(
                                            onClick = {
                                                activePopupAlert = null
                                                showVisualPieReport = false
                                                activeTab = MainTab.BUDGETS
                                            },
                                            modifier = Modifier.testTag("budget_alert_view_button")
                                        ) {
                                            Text("مشاهده بودجه")
                                        }
                                    },
                                    dismissButton = {
                                        TextButton(
                                            onClick = { activePopupAlert = null },
                                            modifier = Modifier.testTag("budget_alert_dismiss_button")
                                        ) {
                                            Text("متوجه شدم")
                                        }
                                    },
                                    modifier = Modifier.testTag("budget_alert_dialog")
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
