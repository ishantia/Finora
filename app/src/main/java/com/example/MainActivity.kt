package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.NotificationsActive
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.ai.AiAdviceUiState
import com.example.ai.AiFinancialAdvisor
import com.example.ai.configureAppCheck
import com.example.auth.isFirebaseConfigured
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.backup.GoogleDriveBackupManager
import com.example.data.AssetsPortfolioStore
import com.example.data.CustomCategoriesStore
import com.example.data.DebtRecord
import com.example.data.DebtRecordKind
import com.example.data.DebtsAndInstallmentsStore
import com.example.data.FinanceDataSource
import com.example.data.FinanceRepository
import com.example.data.GuestAnalyticsRepository
import com.example.data.LocalGuestFinanceRepository
import com.example.data.RecurringSchedulesStore
import com.example.data.SavingsGoal
import com.example.data.SavingsGoalsStore
import com.example.data.TransactionReceiptsStore
import com.example.model.BudgetAlertItem
import com.example.model.BudgetAlertSeverity
import com.example.model.BudgetProgressItem
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import com.example.navigation.FinoraNavHost
import com.example.navigation.FinoraRoutes
import com.example.navigation.MainTab
import com.example.navigation.navigateToFinoraTab
import com.example.security.AppLockManager
import com.example.security.AppLockState
import com.example.sms.BankSmsRule
import com.example.sms.BankSmsStore
import com.example.ui.components.AccountEditorSheet
import com.example.ui.components.AppUpdateAvailableDialog
import com.example.ui.components.AskAiAdvisorSheet
import com.example.ui.components.BankSmsRuleEditorSheet
import com.example.ui.components.BudgetEditorSheet
import com.example.ui.components.CsvExportSheet
import com.example.ui.components.CustomCategoryEditorSheet
import com.example.ui.components.FinoraAppLockOverlay
import com.example.ui.components.OverallBudgetEditorSheet
import com.example.ui.components.SavingsGoalDepositDialog
import com.example.ui.components.SavingsGoalEditorSheet
import com.example.ui.components.SetupPinDialog
import com.example.ui.components.TestBankSmsSheet
import com.example.ui.components.TransactionEditorSheet
import com.example.ui.components.TransferMoneySheet
import com.example.ui.components.WhatsNewChangelogDialog
import com.example.ui.screens.AuthScreen
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.CornerStyle
import com.example.ui.theme.FinoraTheme
import com.example.ui.theme.LocalFinanceColors
import com.example.ui.theme.ThemeMode
import com.example.update.AppUpdateInfo
import com.example.update.AppUpdateManager
import com.example.update.ReleaseChangelog
import com.example.update.ReleaseNotesCatalog
import com.example.util.AppCustomizationState
import com.example.util.AppLanguage
import com.example.util.AppPreferences
import com.example.util.BudgetAlertNotifier
import com.example.util.BudgetAlertPreferences
import com.example.util.CsvExporter
import com.example.util.GuestProfile
import com.example.util.LocalAppStrings
import com.example.util.PersianCalendarUtils
import com.example.viewmodel.FinanceUiState
import com.example.viewmodel.FinanceViewModel
import com.example.widget.FinoraSummaryWidgetProvider
import com.example.worker.FinoraAutomationEngine
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private enum class RootSessionState { AUTH, GOOGLE_USER, GUEST }
private enum class PendingDriveAction { NONE, BACKUP_NOW, RESTORE, ENABLE_AUTO_BACKUP }

class MainActivity : ComponentActivity() {
    private val pendingWidgetQuickAction = mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.getStringExtra(FinoraSummaryWidgetProvider.EXTRA_QUICK_ACTION)?.let { action ->
            pendingWidgetQuickAction.value = action
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // STEP 1: Configure Firebase App Check BEFORE setContent, ViewModels, or any Firebase call
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        intent?.getStringExtra(FinoraSummaryWidgetProvider.EXTRA_QUICK_ACTION)?.let { action ->
            pendingWidgetQuickAction.value = action
        }
        // Capture prior install evidence before any first-run preference writes
        val hadPriorInstall = AppUpdateManager.hasPriorInstallEvidence(applicationContext)
        val appPreferences = AppPreferences(applicationContext)
        setContent {
            var customization by remember { mutableStateOf(appPreferences.load()) }
            var lockState by remember { mutableStateOf(AppLockManager.loadState(applicationContext)) }
            var isAppUnlocked by remember { mutableStateOf(!lockState.isEnabled) }
            var showSetupPinDialog by remember { mutableStateOf(false) }

            val lifecycleOwner = LocalLifecycleOwner.current
            DisposableEffect(lifecycleOwner, lockState.isEnabled) {
                val observer = LifecycleEventObserver { _, event ->
                    if (event == Lifecycle.Event.ON_STOP && lockState.isEnabled) {
                        isAppUnlocked = false
                    }
                }
                lifecycleOwner.lifecycle.addObserver(observer)
                onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
            }

            FinoraTheme(
                themeMode = customization.themeMode,
                themePalette = customization.themePalette,
                cornerStyle = customization.cornerStyle,
                language = customization.language,
                hideBalances = customization.hideBalances
            ) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AppRoot(
                            appPreferences = appPreferences,
                            hadPriorInstall = hadPriorInstall,
                            customization = customization,
                            lockState = lockState,
                            pendingWidgetQuickAction = pendingWidgetQuickAction.value,
                            onConsumeWidgetQuickAction = { pendingWidgetQuickAction.value = null },
                            onToggleAppLock = { enabled ->
                                lockState = AppLockManager.setLockEnabled(applicationContext, enabled)
                                if (!lockState.isEnabled) isAppUnlocked = true
                            },
                            onToggleAppLockBiometric = { enabled ->
                                lockState = AppLockManager.setBiometricEnabled(applicationContext, enabled)
                            },
                            onOpenPinSetup = { showSetupPinDialog = true },
                            onThemeModeChange = { mode ->
                                appPreferences.setThemeMode(mode)
                                customization = customization.copy(themeMode = mode)
                            },
                            onThemePaletteChange = { palette ->
                                appPreferences.setThemePalette(palette)
                                customization = customization.copy(themePalette = palette)
                            },
                            onCornerStyleChange = { style ->
                                appPreferences.setCornerStyle(style)
                                customization = customization.copy(cornerStyle = style)
                            },
                            onLanguageChange = { lang ->
                                appPreferences.setLanguage(lang)
                                customization = customization.copy(language = lang)
                            },
                            onHideBalancesChange = { hide ->
                                appPreferences.setHideBalances(hide)
                                customization = customization.copy(hideBalances = hide)
                            },
                            onOnboardingCurrencyChange = { currency ->
                                appPreferences.setPreferredCurrency(currency, fromOnboarding = true)
                                customization = customization.copy(
                                    preferredCurrency = currency,
                                    hasExplicitOnboardingCurrency = true
                                )
                            }
                        )

                        if (lockState.isEnabled && !isAppUnlocked) {
                            FinoraAppLockOverlay(
                                lockState = lockState,
                                onUnlocked = { isAppUnlocked = true }
                            )
                        }

                        if (showSetupPinDialog) {
                            SetupPinDialog(
                                hasExistingPin = lockState.hasPin,
                                onConfirmPin = { newPin ->
                                    lockState = AppLockManager.setPinAndEnable(applicationContext, newPin)
                                    isAppUnlocked = true
                                    showSetupPinDialog = false
                                },
                                onDismiss = { showSetupPinDialog = false }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    appPreferences: AppPreferences,
    hadPriorInstall: Boolean,
    customization: AppCustomizationState,
    lockState: AppLockState,
    pendingWidgetQuickAction: String?,
    onConsumeWidgetQuickAction: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleAppLockBiometric: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemePaletteChange: (AppThemePalette) -> Unit,
    onCornerStyleChange: (CornerStyle) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onHideBalancesChange: (Boolean) -> Unit,
    onOnboardingCurrencyChange: (CurrencyUnit) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val isFirebaseReady = remember(context) { isFirebaseConfigured(context) }
    val guestAnalyticsRepository = remember(context) {
        GuestAnalyticsRepository(context.applicationContext)
    }
    var currentUser by remember(isFirebaseReady) {
        mutableStateOf(if (isFirebaseReady) Firebase.auth.currentUser else null)
    }
    var isGuestMode by remember { mutableStateOf(appPreferences.isGuestSessionActive()) }
    var guestProfile by remember { mutableStateOf(appPreferences.loadGuestProfile()) }

    DisposableEffect(isFirebaseReady) {
        if (!isFirebaseReady) {
            onDispose { }
        } else {
            val listener = FirebaseAuth.AuthStateListener { auth ->
                currentUser = auth.currentUser
                if (auth.currentUser != null) {
                    isGuestMode = false
                    appPreferences.setGuestSessionActive(false)
                }
            }
            Firebase.auth.addAuthStateListener(listener)
            onDispose { Firebase.auth.removeAuthStateListener(listener) }
        }
    }

    // Retry deferred guest analytics submission once online / Firebase is available
    LaunchedEffect(isFirebaseReady, guestProfile?.guestId, guestProfile?.analyticsSynced) {
        val pending = guestProfile
        if (isFirebaseReady && pending != null && !pending.analyticsSynced) {
            guestAnalyticsRepository.submitGuestAnalytics(
                profile = pending,
                language = customization.language,
                currency = customization.preferredCurrency
            ).onSuccess {
                appPreferences.markGuestAnalyticsSynced()
                guestProfile = pending.copy(analyticsSynced = true)
            }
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
                            guestProfile = null,
                            hadPriorInstall = hadPriorInstall,
                            customization = customization,
                            lockState = lockState,
                            pendingWidgetQuickAction = pendingWidgetQuickAction,
                            onConsumeWidgetQuickAction = onConsumeWidgetQuickAction,
                            onToggleAppLock = onToggleAppLock,
                            onToggleAppLockBiometric = onToggleAppLockBiometric,
                            onOpenPinSetup = onOpenPinSetup,
                            onThemeModeChange = onThemeModeChange,
                            onThemePaletteChange = onThemePaletteChange,
                            onCornerStyleChange = onCornerStyleChange,
                            onLanguageChange = onLanguageChange,
                            onHideBalancesChange = onHideBalancesChange,
                            onExitGuestMode = {},
                            onGoogleAccountConnected = {}
                        )
                    }
                }
            }
            RootSessionState.GUEST -> {
                key(LocalGuestFinanceRepository.GUEST_UID) {
                    val activeGuestName = guestProfile?.fullName?.takeIf { it.isNotBlank() }
                        ?: if (customization.language == AppLanguage.EN) "Guest User" else "کاربر مهمان"
                    AuthenticatedFinanceApp(
                        currentUserId = LocalGuestFinanceRepository.GUEST_UID,
                        userDisplayName = activeGuestName,
                        userEmail = null,
                        isGuestMode = true,
                        guestProfile = guestProfile,
                        hadPriorInstall = hadPriorInstall,
                        customization = customization,
                        lockState = lockState,
                        pendingWidgetQuickAction = pendingWidgetQuickAction,
                        onConsumeWidgetQuickAction = onConsumeWidgetQuickAction,
                        onToggleAppLock = onToggleAppLock,
                        onToggleAppLockBiometric = onToggleAppLockBiometric,
                        onOpenPinSetup = onOpenPinSetup,
                        onThemeModeChange = onThemeModeChange,
                        onThemePaletteChange = onThemePaletteChange,
                        onCornerStyleChange = onCornerStyleChange,
                        onLanguageChange = onLanguageChange,
                        onHideBalancesChange = onHideBalancesChange,
                        onExitGuestMode = {
                            appPreferences.setGuestSessionActive(false)
                            isGuestMode = false
                        },
                        onGoogleAccountConnected = {
                            appPreferences.setGuestSessionActive(false)
                            isGuestMode = false
                            if (isFirebaseReady) {
                                currentUser = Firebase.auth.currentUser
                            }
                        }
                    )
                }
            }
            RootSessionState.AUTH -> {
                AuthScreen(
                    selectedLanguage = customization.language,
                    selectedCurrency = customization.preferredCurrency,
                    existingGuestProfile = guestProfile,
                    onLanguageSelected = onLanguageChange,
                    onCurrencySelected = onOnboardingCurrencyChange,
                    onAuthSuccess = {
                        appPreferences.setGuestSessionActive(false)
                        isGuestMode = false
                        if (isFirebaseReady) {
                            currentUser = Firebase.auth.currentUser
                        }
                    },
                    onGuestRegistered = { fullName, phoneNumber, city, financialGoal ->
                        val normalizedPhone = GuestAnalyticsRepository.normalizePhoneDigits(phoneNumber)
                        val previous = guestProfile
                        val reuseExistingId = previous != null &&
                            GuestAnalyticsRepository.normalizePhoneDigits(previous.phoneNumber) == normalizedPhone &&
                            previous.fullName.trim().equals(fullName.trim(), ignoreCase = true)
                        val profile = if (reuseExistingId && previous != null) {
                            previous.copy(
                                fullName = fullName.trim(),
                                phoneNumber = normalizedPhone,
                                city = city.trim(),
                                financialGoal = financialGoal.trim()
                            )
                        } else {
                            GuestProfile(
                                fullName = fullName.trim(),
                                phoneNumber = normalizedPhone,
                                city = city.trim(),
                                financialGoal = financialGoal.trim(),
                                analyticsSynced = false
                            )
                        }
                        appPreferences.saveGuestRegistration(profile)
                        guestProfile = profile
                        isGuestMode = true
                        if (isFirebaseReady && !profile.analyticsSynced) {
                            scope.launch {
                                guestAnalyticsRepository.submitGuestAnalytics(
                                    profile = profile,
                                    language = customization.language,
                                    currency = customization.preferredCurrency
                                ).onSuccess {
                                    appPreferences.markGuestAnalyticsSynced()
                                    guestProfile = profile.copy(analyticsSynced = true)
                                }
                            }
                        }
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
    guestProfile: GuestProfile?,
    hadPriorInstall: Boolean,
    customization: AppCustomizationState,
    lockState: AppLockState,
    pendingWidgetQuickAction: String?,
    onConsumeWidgetQuickAction: () -> Unit,
    onToggleAppLock: (Boolean) -> Unit,
    onToggleAppLockBiometric: (Boolean) -> Unit,
    onOpenPinSetup: () -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    onThemePaletteChange: (AppThemePalette) -> Unit,
    onCornerStyleChange: (CornerStyle) -> Unit,
    onLanguageChange: (AppLanguage) -> Unit,
    onHideBalancesChange: (Boolean) -> Unit,
    onExitGuestMode: () -> Unit,
    onGoogleAccountConnected: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val strings = LocalAppStrings.current

    val dataSourceForSession: FinanceDataSource = remember(currentUserId, isGuestMode) {
        if (isGuestMode) {
            LocalGuestFinanceRepository.getInstance(context.applicationContext)
        } else {
            val databaseId = context.applicationContext.getString(R.string.firestore_database_id)
            FinanceRepository(FirebaseFirestore.getInstance(databaseId))
        }
    }

    val viewModel: FinanceViewModel = viewModel(
        key = if (isGuestMode) "guest_${LocalGuestFinanceRepository.GUEST_UID}" else currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                FinanceViewModel(
                    repository = dataSourceForSession,
                    alertPreferences = BudgetAlertPreferences(app),
                    appPreferences = AppPreferences(app),
                    currentUserId = currentUserId,
                    userDisplayName = userDisplayName
                )
            }
        }
    )

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val isSubmitting by viewModel.isSubmitting.collectAsStateWithLifecycle()

    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route ?: FinoraRoutes.ROUTE_DASHBOARD
    val isDetailScreen = currentRoute == FinoraRoutes.ROUTE_VISUAL_PIE_REPORT || currentRoute.startsWith("tools")
    val snackbarHostState = remember { SnackbarHostState() }
    var isConnectingGoogle by remember { mutableStateOf(false) }

    val connectGoogleFromGuestMode: () -> Unit = {
        if (!isConnectingGoogle) {
            isConnectingGoogle = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    scope.launch {
                        val signedInUser = runCatching { Firebase.auth.currentUser }.getOrNull()
                        if (signedInUser != null) {
                            GuestAnalyticsRepository(context.applicationContext)
                                .migrateLocalGuestDataIfCloudEmpty(
                                    googleUid = signedInUser.uid,
                                    googleDisplayName = signedInUser.displayName
                                        ?: guestProfile?.fullName.orEmpty(),
                                    preferredCurrency = customization.preferredCurrency
                                )
                        }
                        isConnectingGoogle = false
                        onGoogleAccountConnected()
                    }
                },
                onAuthError = { errMsg ->
                    isConnectingGoogle = false
                    viewModel.showFeedback(errMsg)
                },
                onAuthCancelled = { cancelMsg ->
                    isConnectingGoogle = false
                    if (!cancelMsg.isNullOrBlank()) {
                        viewModel.showFeedback(cancelMsg)
                    }
                },
                scope = scope
            )
        }
    }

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

    // Automatic Bank SMS Tracking State & Runtime Permission (RECEIVE_SMS)
    val bankSmsStore = remember(context) { BankSmsStore(context.applicationContext) }
    var bankSmsAutoEnabled by remember { mutableStateOf(bankSmsStore.isAutoTrackingEnabled()) }
    var hasSmsPermission by remember { mutableStateOf(BankSmsStore.hasReceiveSmsPermission(context)) }
    var bankSmsRules by remember { mutableStateOf(bankSmsStore.loadRules()) }
    var bankSmsImportedCount by remember { mutableIntStateOf(bankSmsStore.getTotalAutoImportedCount()) }
    var showBankSmsEditor by remember { mutableStateOf(false) }
    var editingBankSmsRule by remember { mutableStateOf<BankSmsRule?>(null) }
    var showTestBankSmsSheet by remember { mutableStateOf(false) }

    val smsPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasSmsPermission = granted || BankSmsStore.hasReceiveSmsPermission(context)
        if (hasSmsPermission) {
            bankSmsStore.setAutoTrackingEnabled(true)
            bankSmsAutoEnabled = true
            viewModel.showFeedback(
                if (customization.language == AppLanguage.EN) {
                    "Automatic bank SMS tracking enabled"
                } else {
                    "ثبت خودکار از پیامک بانک فعال شد"
                }
            )
        } else {
            viewModel.showFeedback(
                if (customization.language == AppLanguage.EN) {
                    "SMS receive permission is needed for auto-tracking. You can still use Test SMS."
                } else {
                    "برای ثبت خودکار، دسترسی دریافت پیامک لازم است. می‌توانید از گزینه «تست پیامک» هم استفاده کنید."
                }
            )
        }
    }
    val requestSmsPermission: () -> Unit = {
        smsPermissionLauncher.launch(Manifest.permission.RECEIVE_SMS)
    }

    // Savings Goals Store
    val savingsGoalsStore = remember(context) { SavingsGoalsStore(context) }
    var savingsGoals by remember(currentUserId) {
        mutableStateOf(savingsGoalsStore.loadGoals(currentUserId))
    }
    var showSavingsGoalSheet by remember { mutableStateOf(false) }
    var depositTargetGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    // Smart Financial Tools Stores (Debts/Checks, Gold & Assets, Recurring, Custom Categories, Receipt Photos)
    val debtsStore = remember(context) { DebtsAndInstallmentsStore(context) }
    var debtRecords by remember(currentUserId) { mutableStateOf(debtsStore.loadRecords(currentUserId)) }

    val assetsStore = remember(context) { AssetsPortfolioStore(context) }
    var portfolioAssets by remember(currentUserId) { mutableStateOf(assetsStore.loadAssets(currentUserId)) }

    val recurringStore = remember(context) { RecurringSchedulesStore(context) }
    var recurringSchedules by remember(currentUserId) { mutableStateOf(recurringStore.loadSchedules(currentUserId)) }

    val customCategoriesStore = remember(context) { CustomCategoriesStore(context) }
    var customCategories by remember(currentUserId) {
        mutableStateOf(customCategoriesStore.loadAndSyncToCatalog(currentUserId))
    }
    var customCategoriesVersion by remember { mutableIntStateOf(0) }
    var inlineCategoryEditorType by remember { mutableStateOf<TransactionType?>(null) }

    val receiptsStore = remember(context) { TransactionReceiptsStore(context) }

    // AI Financial Advisor (Firebase AI Logic — signed-in account only)
    val aiAdvisor = remember(context) { AiFinancialAdvisor(context) }
    var aiAdviceState by remember(currentUserId, customization.language) {
        val cached = if (!isGuestMode) {
            aiAdvisor.getCachedDailyAdvice(currentUserId, customization.language)
        } else null
        mutableStateOf<AiAdviceUiState>(
            if (cached != null) AiAdviceUiState.Ready(cached) else AiAdviceUiState.Idle
        )
    }
    var showAskAiSheet by remember { mutableStateOf(false) }
    var isAiStreaming by remember { mutableStateOf(false) }
    var aiStreamAnswer by remember { mutableStateOf("") }
    var aiStreamError by remember { mutableStateOf<String?>(null) }

    // Google Drive / Device Automatic Midnight Backup (Zero OAuth 403 via Android SAF)
    var driveStatus by remember { mutableStateOf(GoogleDriveBackupManager.loadStatus(context)) }
    var isDriveBusy by remember { mutableStateOf(false) }
    var pendingDriveAction by remember { mutableStateOf(PendingDriveAction.NONE) }

    val performBackupToUri: (android.net.Uri, Boolean) -> Unit = { targetUri, enableMidnightSchedule ->
        val readyState = uiState as? FinanceUiState.Ready
        scope.launch {
            isDriveBusy = true
            GoogleDriveBackupManager.saveBackupTargetUri(context, targetUri)
            if (enableMidnightSchedule) {
                GoogleDriveBackupManager.setAutoBackupEnabled(context, true)
            }
            if (readyState != null) {
                GoogleDriveBackupManager.cacheLocalSnapshot(context, currentUserId, readyState)
                val json = GoogleDriveBackupManager.buildBackupJson(context, currentUserId, readyState)
                GoogleDriveBackupManager.writeBackupToUri(context, targetUri, json)
                    .onSuccess {
                        viewModel.showFeedback(
                            if (enableMidnightSchedule) {
                                if (customization.language == AppLanguage.EN) {
                                    "Backup saved & daily 00:15 midnight auto-backup enabled"
                                } else {
                                    "بکاپ ذخیره شد و بکاپ خودکار بامداد (۰۰:۱۵) فعال گردید"
                                }
                            } else {
                                if (customization.language == AppLanguage.EN) {
                                    "Backup file saved successfully"
                                } else {
                                    "بکاپ با موفقیت در مسیر انتخابی ذخیره شد"
                                }
                            }
                        )
                    }
                    .onFailure { err ->
                        viewModel.showFeedback(err.localizedMessage ?: "خطا در ذخیره فایل بکاپ")
                    }
            }
            driveStatus = GoogleDriveBackupManager.loadStatus(context)
            isDriveBusy = false
            pendingDriveAction = PendingDriveAction.NONE
        }
    }

    val createBackupDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        val action = pendingDriveAction
        if (uri != null) {
            performBackupToUri(uri, action == PendingDriveAction.ENABLE_AUTO_BACKUP)
        } else {
            isDriveBusy = false
            pendingDriveAction = PendingDriveAction.NONE
        }
    }

    val openBackupDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isDriveBusy = true
                GoogleDriveBackupManager.restoreBackupFromUri(
                    context = context,
                    uri = uri,
                    userId = currentUserId,
                    dataSource = dataSourceForSession
                ).onSuccess { summary ->
                    savingsGoals = savingsGoalsStore.loadGoals(currentUserId)
                    viewModel.showFeedback(
                        if (customization.language == AppLanguage.EN) {
                            "Restored ${summary.transactionsRestored} transactions & ${summary.accountsRestored} accounts"
                        } else {
                            "بازیابی انجام شد: ${summary.transactionsRestored} تراکنش و ${summary.accountsRestored} حساب"
                        }
                    )
                }.onFailure { err ->
                    viewModel.showFeedback(err.localizedMessage ?: "خطا در بازیابی فایل بکاپ")
                }
                isDriveBusy = false
                pendingDriveAction = PendingDriveAction.NONE
            }
        } else {
            isDriveBusy = false
            pendingDriveAction = PendingDriveAction.NONE
        }
    }

    val triggerDriveAction: (PendingDriveAction) -> Unit = { action ->
        pendingDriveAction = action
        when (action) {
            PendingDriveAction.BACKUP_NOW -> {
                val savedUri = GoogleDriveBackupManager.getSavedBackupUri(context)
                if (savedUri != null) {
                    val readyState = uiState as? FinanceUiState.Ready
                    scope.launch {
                        isDriveBusy = true
                        val json = readyState?.let {
                            GoogleDriveBackupManager.buildBackupJson(context, currentUserId, it)
                        }
                        val writeResult = if (json != null) {
                            GoogleDriveBackupManager.writeBackupToUri(context, savedUri, json)
                        } else {
                            Result.failure(IllegalStateException("داده‌ای آماده نیست"))
                        }
                        if (writeResult.isSuccess) {
                            driveStatus = GoogleDriveBackupManager.loadStatus(context)
                            isDriveBusy = false
                            pendingDriveAction = PendingDriveAction.NONE
                            viewModel.showFeedback(
                                if (customization.language == AppLanguage.EN) {
                                    "Backup updated successfully"
                                } else {
                                    "فایل بکاپ با موفقیت بروزرسانی شد"
                                }
                            )
                        } else {
                            // Permission expired or file moved -> ask user to pick file location again
                            isDriveBusy = false
                            createBackupDocumentLauncher.launch(GoogleDriveBackupManager.DEFAULT_BACKUP_FILE_NAME)
                        }
                    }
                } else {
                    createBackupDocumentLauncher.launch(GoogleDriveBackupManager.DEFAULT_BACKUP_FILE_NAME)
                }
            }
            PendingDriveAction.ENABLE_AUTO_BACKUP -> {
                val savedUri = GoogleDriveBackupManager.getSavedBackupUri(context)
                if (savedUri != null) {
                    performBackupToUri(savedUri, true)
                } else {
                    createBackupDocumentLauncher.launch(GoogleDriveBackupManager.DEFAULT_BACKUP_FILE_NAME)
                }
            }
            PendingDriveAction.RESTORE -> {
                openBackupDocumentLauncher.launch(arrayOf("application/json", "*/*"))
            }
            PendingDriveAction.NONE -> Unit
        }
    }

    // App Update Checker & Post-Update What's New Changelog
    val bundledReleases = remember(context) { ReleaseNotesCatalog.loadBundledReleases(context) }
    var availableUpdate by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var isCheckingUpdate by remember { mutableStateOf(false) }
    var activeWhatsNewChangelog by remember { mutableStateOf<ReleaseChangelog?>(null) }
    var isPostUpdateWhatsNew by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        BudgetAlertNotifier.ensureChannel(context)
        AppUpdateManager.ensureUpdateChannel(context)
        if (driveStatus.autoBackupEnabled) {
            GoogleDriveBackupManager.scheduleMidnightBackup(context)
        }
        // Automatically show "What's New" once right after updating to a new version
        val postUpdateChangelog = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = hadPriorInstall
        )
        if (postUpdateChangelog != null) {
            activeWhatsNewChangelog = postUpdateChangelog
            isPostUpdateWhatsNew = true
        }
        // Silently check GitHub Releases for newer version and notify if found
        AppUpdateManager.checkForUpdates(context, notifyIfAvailable = true)
            .onSuccess { info ->
                availableUpdate = info
                if (info.isUpdateAvailable) {
                    showUpdateDialog = true
                }
            }
    }

    // Schedule periodic automation checks & run due recurring/debt checks on session start
    LaunchedEffect(currentUserId) {
        FinoraAutomationEngine.ensureChannel(context)
        FinoraAutomationEngine.schedulePeriodicChecks(context)
        val summary = FinoraAutomationEngine.runDueChecksForSession(
            context = context,
            userId = currentUserId,
            dataSource = dataSourceForSession,
            currency = customization.preferredCurrency
        )
        if (summary.autoRecordedCount > 0 || summary.debtRemindersSent > 0) {
            recurringSchedules = recurringStore.loadSchedules(currentUserId)
            debtRecords = debtsStore.loadRecords(currentUserId)
        }
        if (summary.autoRecordedCount > 0) {
            val countStr = if (customization.language == AppLanguage.EN) {
                "${summary.autoRecordedCount} recurring transaction(s) recorded automatically"
            } else {
                "${PersianCalendarUtils.toPersianDigits(summary.autoRecordedCount.toString())} تراکنش تکرارشونده به‌صورت خودکار ثبت شد"
            }
            viewModel.showFeedback(countStr)
        }
    }

    // Keep local snapshot & Home Screen Widget fresh whenever balances or preferences change
    LaunchedEffect(uiState, savingsGoals, customization.language, customization.hideBalances) {
        val ready = uiState as? FinanceUiState.Ready ?: return@LaunchedEffect
        GoogleDriveBackupManager.cacheLocalSnapshot(context, currentUserId, ready)
        FinoraSummaryWidgetProvider.saveSnapshotAndRefresh(
            context = context,
            netBalance = ready.totalNetBalance,
            monthIncome = ready.monthlyReport.totalIncome,
            monthExpense = ready.monthlyReport.totalExpense,
            currency = ready.currency,
            language = customization.language,
            hideBalances = customization.hideBalances
        )
    }

    // Modal Sheet & Alert states
    var showTransactionSheet by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    var initialTxType by remember { mutableStateOf(TransactionType.EXPENSE) }

    // Handle Home Screen Widget "+ Add Expense" quick action deep link
    LaunchedEffect(pendingWidgetQuickAction, uiState is FinanceUiState.Ready) {
        if (pendingWidgetQuickAction == FinoraSummaryWidgetProvider.ACTION_QUICK_ADD_EXPENSE && uiState is FinanceUiState.Ready) {
            editingTransaction = null
            initialTxType = TransactionType.EXPENSE
            showTransactionSheet = true
            onConsumeWidgetQuickAction()
        }
    }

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

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavigationRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                AnimatedVisibility(
                    visible = !useNavigationRail && !isDetailScreen,
                    enter = fadeIn(tween(220)) + expandVertically(tween(240, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(180)) + shrinkVertically(tween(200, easing = FastOutSlowInEasing))
                ) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val tabLabel = tab.localizedLabel(strings)
                            NavigationBarItem(
                                selected = selected,
                                onClick = { navController.navigateToFinoraTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel
                                    )
                                },
                                label = {
                                    Text(
                                        text = tabLabel,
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
                AnimatedVisibility(
                    visible = useNavigationRail && !isDetailScreen,
                    enter = fadeIn(tween(220)) + expandHorizontally(tween(240, easing = FastOutSlowInEasing)),
                    exit = fadeOut(tween(180)) + shrinkHorizontally(tween(200, easing = FastOutSlowInEasing))
                ) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        Spacer(modifier = Modifier.height(12.dp))
                        MainTab.entries.forEach { tab ->
                            val selected = currentRoute == tab.route
                            val tabLabel = tab.localizedLabel(strings)
                            NavigationRailItem(
                                selected = selected,
                                onClick = { navController.navigateToFinoraTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tabLabel
                                    )
                                },
                                label = {
                                    Text(
                                        text = tabLabel,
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
                                    text = strings.loadingFinanceData,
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
                                    text = strings.dbConnectionError,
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

                            val requestDailyAiAdvice: (Boolean) -> Unit = { forceRefresh ->
                                if (!isGuestMode) {
                                    scope.launch {
                                        aiAdviceState = AiAdviceUiState.Loading
                                        aiAdvisor.fetchDailyAdvice(
                                            userId = currentUserId,
                                            state = state,
                                            language = customization.language,
                                            forceRefresh = forceRefresh
                                        ).onSuccess { advice ->
                                            aiAdviceState = AiAdviceUiState.Ready(advice)
                                        }.onFailure { err ->
                                            aiAdviceState = AiAdviceUiState.Error(
                                                err.localizedMessage
                                                    ?: if (customization.language == AppLanguage.EN) {
                                                        "Could not reach Finora AI right now."
                                                    } else {
                                                        "در حال حاضر امکان دریافت توصیه از هوش مصنوعی وجود ندارد."
                                                    }
                                            )
                                        }
                                    }
                                }
                            }

                            FinoraNavHost(
                                navController = navController,
                                state = state,
                                filterState = filterState,
                                userEmail = userEmail,
                                isGuestMode = isGuestMode,
                                guestProfile = guestProfile,
                                isConnectingGoogle = isConnectingGoogle,
                                themeMode = customization.themeMode,
                                themePalette = customization.themePalette,
                                cornerStyle = customization.cornerStyle,
                                language = customization.language,
                                hideBalances = customization.hideBalances,
                                hasNotificationPermission = hasNotificationPermission,
                                aiAdviceState = aiAdviceState,
                                savingsGoals = savingsGoals,
                                driveStatus = driveStatus,
                                isDriveBusy = isDriveBusy,
                                isCheckingUpdate = isCheckingUpdate,
                                availableUpdate = availableUpdate,
                                bankSmsAutoEnabled = bankSmsAutoEnabled,
                                hasSmsPermission = hasSmsPermission,
                                bankSmsRules = bankSmsRules,
                                bankSmsImportedCount = bankSmsImportedCount,
                                onRequestNotificationPermission = requestNotificationPermission,
                                onToggleBankSmsAutoEnabled = { enabled ->
                                    bankSmsStore.setAutoTrackingEnabled(enabled)
                                    bankSmsAutoEnabled = enabled
                                    bankSmsImportedCount = bankSmsStore.getTotalAutoImportedCount()
                                    viewModel.showFeedback(
                                        if (enabled) {
                                            if (customization.language == AppLanguage.EN) "Automatic bank SMS tracking enabled"
                                            else "ثبت خودکار پیامک بانک فعال شد"
                                        } else {
                                            if (customization.language == AppLanguage.EN) "Automatic bank SMS tracking paused"
                                            else "ثبت خودکار پیامک بانک متوقف شد"
                                        }
                                    )
                                },
                                onRequestSmsPermission = requestSmsPermission,
                                onAddBankSmsRule = {
                                    editingBankSmsRule = null
                                    showBankSmsEditor = true
                                },
                                onEditBankSmsRule = { rule ->
                                    editingBankSmsRule = rule
                                    showBankSmsEditor = true
                                },
                                onToggleBankSmsRuleEnabled = { rule, enabled ->
                                    bankSmsRules = bankSmsStore.setRuleEnabled(rule.id, enabled)
                                },
                                onDeleteBankSmsRule = { ruleId ->
                                    bankSmsRules = bankSmsStore.deleteRule(ruleId)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Bank SMS rule deleted"
                                        else "قانون پیامک بانک حذف شد"
                                    )
                                },
                                onOpenTestBankSmsSheet = { showTestBankSmsSheet = true },
                                onPreviousMonth = viewModel::goToPreviousMonth,
                                onNextMonth = viewModel::goToNextMonth,
                                onJumpToCurrentMonth = viewModel::goToCurrentMonth,
                                onRefreshAiAdvice = { requestDailyAiAdvice(true) },
                                onOpenAskAiSheet = {
                                    aiStreamError = null
                                    showAskAiSheet = true
                                },
                                onPromptSignInForAi = {
                                    if (isGuestMode) connectGoogleFromGuestMode()
                                },
                                onAddSavingsGoal = { showSavingsGoalSheet = true },
                                onContributeSavingsGoal = { goal -> depositTargetGoal = goal },
                                onDeleteSavingsGoal = { goal ->
                                    savingsGoals = savingsGoalsStore.deleteGoal(currentUserId, goal.id)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Savings goal deleted" else "هدف پس‌انداز حذف شد"
                                    )
                                },
                                onToggleMidnightAutoBackup = { enabled ->
                                    if (enabled) {
                                        triggerDriveAction(PendingDriveAction.ENABLE_AUTO_BACKUP)
                                    } else {
                                        GoogleDriveBackupManager.setAutoBackupEnabled(context, false)
                                        driveStatus = GoogleDriveBackupManager.loadStatus(context)
                                        viewModel.showFeedback(
                                            if (customization.language == AppLanguage.EN) {
                                                "Automatic midnight Drive backup disabled"
                                            } else {
                                                "بکاپ خودکار بامداد غیرفعال شد"
                                            }
                                        )
                                    }
                                },
                                onBackupNowToDrive = { triggerDriveAction(PendingDriveAction.BACKUP_NOW) },
                                onRestoreFromDrive = { triggerDriveAction(PendingDriveAction.RESTORE) },
                                onCheckForUpdates = {
                                    scope.launch {
                                        isCheckingUpdate = true
                                        AppUpdateManager.checkForUpdates(context, notifyIfAvailable = true)
                                            .onSuccess { info ->
                                                availableUpdate = info
                                                if (info.isUpdateAvailable) {
                                                    showUpdateDialog = true
                                                } else {
                                                    viewModel.showFeedback(
                                                        if (customization.language == AppLanguage.EN) {
                                                            "You're on the latest version (v${info.currentVersion})"
                                                        } else {
                                                            "شما آخرین نسخه فینورا (${info.currentVersion}) را دارید"
                                                        }
                                                    )
                                                }
                                            }
                                            .onFailure { err ->
                                                viewModel.showFeedback(
                                                    err.localizedMessage ?: "خطا در بررسی نسخه جدید"
                                                )
                                            }
                                        isCheckingUpdate = false
                                    }
                                },
                                onDownloadUpdateInBrowser = { info ->
                                    AppUpdateManager.recordDownloadInitiated(context, info)
                                    AppUpdateManager.openDownloadInBrowser(context, info.downloadUrl)
                                },
                                onOpenUpdateDetails = { info ->
                                    availableUpdate = info
                                    showUpdateDialog = true
                                },
                                onViewWhatsNew = {
                                    val currentChangelog = ReleaseNotesCatalog.getChangelogForVersion(
                                        context = context,
                                        versionName = BuildConfig.VERSION_NAME
                                    ) ?: ReleaseNotesCatalog.buildFallbackChangelog(BuildConfig.VERSION_NAME)
                                    isPostUpdateWhatsNew = false
                                    activeWhatsNewChangelog = currentChangelog
                                },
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
                                onOpenOverallBudgetEditor = { showOverallBudgetSheet = true },
                                onAccountClick = { acc ->
                                    editingAccount = acc
                                    showAccountSheet = true
                                },
                                onAddAccount = {
                                    editingAccount = null
                                    showAccountSheet = true
                                },
                                onAddBudget = {
                                    editingBudget = null
                                    showBudgetSheet = true
                                },
                                onEditBudget = { budgetItem ->
                                    editingBudget = budgetItem
                                    showBudgetSheet = true
                                },
                                onDeleteBudget = viewModel::deleteBudget,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onTypeFilterChange = viewModel::updateTypeFilter,
                                onCategoryFilterChange = viewModel::updateCategoryFilter,
                                onClearFilters = viewModel::clearFilters,
                                onExportCsvClick = { showCsvExportSheet = true },
                                onShareReport = shareMonthlyReport,
                                onCurrencySelected = viewModel::updateCurrency,
                                onLanguageSelected = onLanguageChange,
                                onThemeModeSelected = onThemeModeChange,
                                onThemePaletteSelected = onThemePaletteChange,
                                onCornerStyleSelected = onCornerStyleChange,
                                onHideBalancesChanged = onHideBalancesChange,
                                onConnectGoogleAccount = connectGoogleFromGuestMode,
                                onSignOutClick = {
                                    if (isGuestMode) {
                                        onExitGuestMode()
                                    } else {
                                        signOutUser(credentialManager, scope)
                                    }
                                },
                                lockState = lockState,
                                onToggleAppLock = onToggleAppLock,
                                onToggleAppLockBiometric = onToggleAppLockBiometric,
                                onOpenPinSetup = onOpenPinSetup,
                                debtRecords = debtRecords,
                                portfolioAssets = portfolioAssets,
                                recurringSchedules = recurringSchedules,
                                customCategories = customCategories,
                                onSaveDebtRecord = { rec ->
                                    debtRecords = debtsStore.upsertRecord(currentUserId, rec)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Record saved" else "رکورد «${rec.title}» ذخیره شد"
                                    )
                                },
                                onRecordDebtPayment = { rec, amount, alsoCreateTx ->
                                    debtRecords = debtsStore.recordPayment(currentUserId, rec.id, amount)
                                    if (alsoCreateTx) {
                                        val firstAccId = state.accountsWithBalance.firstOrNull()?.account?.id.orEmpty()
                                        if (firstAccId.isNotBlank()) {
                                            val txType = if (rec.kind.isOutgoingMoney) TransactionType.EXPENSE else TransactionType.INCOME
                                            val catId = if (txType == TransactionType.EXPENSE) "bills" else "other_income"
                                            viewModel.saveTransaction(
                                                existingId = null,
                                                title = "${rec.kind.labelFa}: ${rec.title}",
                                                amount = amount,
                                                type = txType,
                                                categoryId = catId,
                                                accountId = firstAccId,
                                                dateEpochMillis = System.currentTimeMillis(),
                                                note = rec.counterparty.takeIf { it.isNotBlank() }?.let { "طرف حساب: $it" },
                                                recurring = false
                                            ) {}
                                        }
                                    } else {
                                        viewModel.showFeedback(
                                            if (customization.language == AppLanguage.EN) "Payment recorded" else "پرداخت برای «${rec.title}» ثبت شد"
                                        )
                                    }
                                },
                                onDeleteDebtRecord = { rec ->
                                    debtRecords = debtsStore.deleteRecord(currentUserId, rec.id)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Record deleted" else "رکورد «${rec.title}» حذف شد"
                                    )
                                },
                                onSavePortfolioAsset = { asset ->
                                    portfolioAssets = assetsStore.upsertAsset(currentUserId, asset)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Asset saved" else "دارایی «${asset.title}» ذخیره شد"
                                    )
                                },
                                onUpdateAssetUnitPrice = { asset, newPrice ->
                                    portfolioAssets = assetsStore.updateUnitPrice(currentUserId, asset.id, newPrice)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Market price updated" else "نرخ روز «${asset.title}» بروزرسانی شد"
                                    )
                                },
                                onDeletePortfolioAsset = { asset ->
                                    portfolioAssets = assetsStore.deleteAsset(currentUserId, asset.id)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Asset deleted" else "دارایی «${asset.title}» حذف شد"
                                    )
                                },
                                onSaveRecurringSchedule = { sched ->
                                    recurringSchedules = recurringStore.upsertSchedule(currentUserId, sched)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Recurring rule saved" else "زمان‌بندی «${sched.title}» ذخیره شد"
                                    )
                                },
                                onToggleRecurringEnabled = { sched, enabled ->
                                    recurringSchedules = recurringStore.toggleEnabled(currentUserId, sched.id, enabled)
                                },
                                onRunRecurringNow = { sched ->
                                    val accs = state.accountsWithBalance.map { it.account }
                                    val targetAccId = sched.accountId.takeIf { id -> accs.any { it.id == id } }
                                        ?: accs.firstOrNull()?.id.orEmpty()
                                    if (targetAccId.isNotBlank()) {
                                        viewModel.saveTransaction(
                                            existingId = null,
                                            title = sched.title,
                                            amount = sched.amount,
                                            type = sched.type,
                                            categoryId = sched.categoryId,
                                            accountId = targetAccId,
                                            dateEpochMillis = System.currentTimeMillis(),
                                            note = sched.note.ifBlank { "ثبت از زمان‌بندی تکرارشونده" },
                                            recurring = true
                                        ) {
                                            recurringSchedules = recurringStore.markExecutedAndAdvance(currentUserId, sched.id)
                                        }
                                    }
                                },
                                onDeleteRecurringSchedule = { sched ->
                                    recurringSchedules = recurringStore.deleteSchedule(currentUserId, sched.id)
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Recurring rule deleted" else "زمان‌بندی «${sched.title}» حذف شد"
                                    )
                                },
                                onSaveCustomCategory = { spec ->
                                    customCategories = customCategoriesStore.upsertCategory(currentUserId, spec)
                                    customCategoriesVersion++
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Category created" else "دسته‌بندی «${spec.name}» اضافه شد"
                                    )
                                },
                                onDeleteCustomCategory = { spec ->
                                    customCategories = customCategoriesStore.deleteCategory(currentUserId, spec.id)
                                    customCategoriesVersion++
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) "Category deleted" else "دسته‌بندی «${spec.name}» حذف شد"
                                    )
                                },
                                onRecordSplitMyShare = { title, shareAmount ->
                                    val accId = state.accountsWithBalance.firstOrNull()?.account?.id.orEmpty()
                                    if (accId.isNotBlank() && shareAmount > 0L) {
                                        viewModel.saveTransaction(
                                            existingId = null,
                                            title = title,
                                            amount = shareAmount,
                                            type = TransactionType.EXPENSE,
                                            categoryId = "entertainment",
                                            accountId = accId,
                                            dateEpochMillis = System.currentTimeMillis(),
                                            note = "ثبت خودکار از ماشین‌حساب دُنگ سفر فینورا",
                                            recurring = false
                                        ) {}
                                    }
                                },
                                onRecordSplitReceivables = { transfers ->
                                    var updated = debtRecords
                                    transfers.forEach { t ->
                                        val rec = DebtRecord(
                                            kind = DebtRecordKind.RECEIVABLE,
                                            title = "دُنگ از ${t.fromParticipant.name}",
                                            counterparty = t.fromParticipant.name,
                                            totalAmount = t.amount,
                                            note = "تسویه دُنگ گروهی (پرداخت به ${t.toParticipant.name})"
                                        )
                                        updated = debtsStore.upsertRecord(currentUserId, rec)
                                    }
                                    debtRecords = updated
                                    viewModel.showFeedback(
                                        if (customization.language == AppLanguage.EN) {
                                            "Saved ${transfers.size} receivable(s) to Debts tracker"
                                        } else {
                                            "${PersianCalendarUtils.toPersianDigits(transfers.size.toString())} طلب در بخش اقساط و بدهی ثبت شد"
                                        }
                                    )
                                },
                                modifier = Modifier.fillMaxSize()
                            )

                            // Modal Bottom Sheets
                            if (showTransactionSheet) {
                                val existingReceiptPath = remember(editingTransaction?.id) {
                                    editingTransaction?.let { tx ->
                                        receiptsStore.getReceiptPath(tx.id)
                                            ?: receiptsStore.getReceiptPath(
                                                TransactionReceiptsStore.fingerprintKey(tx.dateEpochMillis, tx.amount, tx.title)
                                            )
                                    }
                                }
                                TransactionEditorSheet(
                                    existingTransaction = editingTransaction,
                                    initialType = initialTxType,
                                    accounts = state.accountsWithBalance.map { it.account },
                                    currency = state.currency,
                                    isSubmitting = isSubmitting,
                                    initialReceiptPath = existingReceiptPath,
                                    customCategoriesVersion = customCategoriesVersion,
                                    onImportReceiptUri = { uri -> receiptsStore.importFromPhotoPickerUri(uri) },
                                    onAddCustomCategoryClick = { type -> inlineCategoryEditorType = type },
                                    onReceiptFinalized = { savedPath, existingId, epoch, amount, title ->
                                        val fpKey = TransactionReceiptsStore.fingerprintKey(epoch, amount, title)
                                        if (savedPath != null) {
                                            if (!existingId.isNullOrBlank()) {
                                                receiptsStore.attachReceipt(existingId, savedPath)
                                            }
                                            receiptsStore.attachReceipt(fpKey, savedPath)
                                        } else {
                                            if (!existingId.isNullOrBlank()) {
                                                receiptsStore.removeReceipt(existingId)
                                            }
                                            receiptsStore.removeReceipt(fpKey)
                                        }
                                    },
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
                                        receiptsStore.removeReceipt(txId)
                                        viewModel.deleteTransaction(txId) {
                                            showTransactionSheet = false
                                        }
                                    }
                                )
                            }

                            inlineCategoryEditorType?.let { initialCatType ->
                                CustomCategoryEditorSheet(
                                    initialType = initialCatType,
                                    onSave = { spec ->
                                        customCategories = customCategoriesStore.upsertCategory(currentUserId, spec)
                                        customCategoriesVersion++
                                        inlineCategoryEditorType = null
                                        viewModel.showFeedback(
                                            if (customization.language == AppLanguage.EN) "Category created" else "دسته‌بندی «${spec.name}» ساخته شد"
                                        )
                                    },
                                    onDismiss = { inlineCategoryEditorType = null }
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
                                                navController.navigateToFinoraTab(FinoraRoutes.ROUTE_BUDGETS)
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

                            if (showAskAiSheet) {
                                AskAiAdvisorSheet(
                                    isStreaming = isAiStreaming,
                                    answerText = aiStreamAnswer,
                                    errorMessage = aiStreamError,
                                    onAskQuestion = { question ->
                                        scope.launch {
                                            isAiStreaming = true
                                            aiStreamAnswer = ""
                                            aiStreamError = null
                                            try {
                                                aiAdvisor.askFinancialQuestionStream(
                                                    question = question,
                                                    state = state,
                                                    language = customization.language
                                                ).collect { chunk ->
                                                    aiStreamAnswer += chunk
                                                }
                                            } catch (ce: CancellationException) {
                                                throw ce
                                            } catch (e: Exception) {
                                                aiStreamError = e.localizedMessage
                                                    ?: if (customization.language == AppLanguage.EN) {
                                                        "AI request failed. Please try again."
                                                    } else {
                                                        "پاسخ‌دهی هوش مصنوعی با خطا مواجه شد. لطفاً دوباره تلاش کنید."
                                                    }
                                            } finally {
                                                isAiStreaming = false
                                            }
                                        }
                                    },
                                    onDismiss = { showAskAiSheet = false }
                                )
                            }

                            if (showSavingsGoalSheet) {
                                SavingsGoalEditorSheet(
                                    currency = state.currency,
                                    onSave = { title, target, initialSaved, targetDate ->
                                        val newGoal = SavingsGoal(
                                            title = title,
                                            targetAmount = target,
                                            savedAmount = initialSaved,
                                            targetDateLabel = targetDate
                                        )
                                        savingsGoals = savingsGoalsStore.upsertGoal(currentUserId, newGoal)
                                        showSavingsGoalSheet = false
                                        viewModel.showFeedback(
                                            if (customization.language == AppLanguage.EN) "Savings goal created" else "هدف پس‌انداز جدید ثبت شد"
                                        )
                                    },
                                    onDismiss = { showSavingsGoalSheet = false }
                                )
                            }

                            depositTargetGoal?.let { goal ->
                                SavingsGoalDepositDialog(
                                    goal = goal,
                                    currency = state.currency,
                                    onConfirmDeposit = { delta ->
                                        savingsGoals = savingsGoalsStore.addContribution(currentUserId, goal.id, delta)
                                        depositTargetGoal = null
                                        viewModel.showFeedback(
                                            if (customization.language == AppLanguage.EN) "Deposit added to ${goal.title}" else "واریز به هدف «${goal.title}» ثبت شد"
                                        )
                                    },
                                    onDismiss = { depositTargetGoal = null }
                                )
                            }

                            if (showBankSmsEditor) {
                                BankSmsRuleEditorSheet(
                                    existingRule = editingBankSmsRule,
                                    accounts = state.accountsWithBalance.map { it.account },
                                    appCurrency = state.currency,
                                    onDismiss = {
                                        showBankSmsEditor = false
                                        editingBankSmsRule = null
                                    },
                                    onSave = { savedRule ->
                                        bankSmsRules = bankSmsStore.saveRule(savedRule)
                                        showBankSmsEditor = false
                                        editingBankSmsRule = null
                                        if (!bankSmsAutoEnabled && hasSmsPermission) {
                                            bankSmsStore.setAutoTrackingEnabled(true)
                                            bankSmsAutoEnabled = true
                                        }
                                        viewModel.showFeedback(
                                            if (customization.language == AppLanguage.EN) {
                                                "Bank rule saved for ${savedRule.bankName}"
                                            } else {
                                                "قانون پیامک «${savedRule.bankName}» ذخیره شد"
                                            }
                                        )
                                    }
                                )
                            }

                            if (showTestBankSmsSheet) {
                                TestBankSmsSheet(
                                    rules = bankSmsRules,
                                    appCurrency = state.currency,
                                    onDismiss = { showTestBankSmsSheet = false },
                                    onImportParsed = { parsed ->
                                        val accounts = state.accountsWithBalance.map { it.account }
                                        val targetAccId = parsed.rule.targetAccountId
                                            ?.takeIf { id -> accounts.any { it.id == id } }
                                            ?: accounts.firstOrNull()?.id.orEmpty()
                                        if (targetAccId.isNotBlank()) {
                                            viewModel.saveTransaction(
                                                existingId = null,
                                                title = parsed.title,
                                                amount = parsed.finalAmount,
                                                type = parsed.type,
                                                categoryId = parsed.categoryId,
                                                accountId = targetAccId,
                                                dateEpochMillis = System.currentTimeMillis(),
                                                note = parsed.note,
                                                recurring = false
                                            ) {
                                                bankSmsStore.incrementAutoImportedCount()
                                                bankSmsImportedCount = bankSmsStore.getTotalAutoImportedCount()
                                                showTestBankSmsSheet = false
                                            }
                                        }
                                    }
                                )
                            }

                            val whatsNew = activeWhatsNewChangelog
                            if (whatsNew != null) {
                                WhatsNewChangelogDialog(
                                    initialChangelog = whatsNew,
                                    allReleases = bundledReleases,
                                    isPostUpdate = isPostUpdateWhatsNew,
                                    onDismiss = {
                                        if (isPostUpdateWhatsNew) {
                                            AppUpdateManager.markCurrentVersionChangelogSeen(context)
                                        }
                                        activeWhatsNewChangelog = null
                                        isPostUpdateWhatsNew = false
                                    }
                                )
                            }

                            val updateInfo = availableUpdate
                            if (whatsNew == null && showUpdateDialog && updateInfo != null && updateInfo.isUpdateAvailable) {
                                AppUpdateAvailableDialog(
                                    updateInfo = updateInfo,
                                    onDownloadInBrowser = {
                                        showUpdateDialog = false
                                        AppUpdateManager.recordDownloadInitiated(context, updateInfo)
                                        AppUpdateManager.openDownloadInBrowser(context, updateInfo.downloadUrl)
                                    },
                                    onDismiss = { showUpdateDialog = false }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
