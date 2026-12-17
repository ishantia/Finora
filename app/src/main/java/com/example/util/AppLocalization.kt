package com.example.util

import androidx.compose.runtime.staticCompositionLocalOf
import com.example.model.AccountType
import com.example.model.CurrencyUnit
import com.example.model.FinanceCategory
import com.example.model.TransactionType
import com.example.ui.theme.AppThemePalette
import com.example.ui.theme.CornerStyle
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.abs

enum class AppLanguage(
    val code: String,
    val nativeLabel: String,
    val isRtl: Boolean
) {
    FA("fa", "فارسی", true),
    EN("en", "English", false);

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: FA
    }
}

data class AppStrings(
    val brandName: String,
    val authSubtitle: String,
    val authFeatureCharts: String,
    val authFeatureBudget: String,
    val authFeatureSync: String,
    val authSetupHeader: String,
    val signInWithGoogle: String,
    val signingIn: String,
    val continueAsGuest: String,
    val authFooterNote: String,
    val navDashboard: String,
    val navTransactions: String,
    val navReports: String,
    val navBudgets: String,
    val greetingPrefix: String,
    val defaultUserName: String,
    val guestUserName: String,
    val guestModeBadge: String,
    val savingsBadgePrefix: String,
    val totalBalanceLabel: String,
    val monthIncomeLabel: String,
    val monthExpenseLabel: String,
    val addExpense: String,
    val addIncome: String,
    val transferAction: String,
    val accountsSection: String,
    val recentTransactionsSection: String,
    val viewAll: String,
    val budgetsSection: String,
    val addBudget: String,
    val addAccount: String,
    val settingsSection: String,
    val personalizationSection: String,
    val languageLabel: String,
    val currencyLabel: String,
    val themeModeLabel: String,
    val themeSystem: String,
    val themeLight: String,
    val themeDark: String,
    val accentPaletteLabel: String,
    val cornerStyleLabel: String,
    val privacyModeTitle: String,
    val privacyModeSubtitle: String,
    val exportCsvButton: String,
    val signOut: String,
    val exitGuestMode: String,
    val enableNotificationsTitle: String,
    val enableButton: String,
    val hideBalancesCd: String,
    val showBalancesCd: String,
    val loadingFinanceData: String,
    val dbConnectionError: String,
    val noBudgetsTitle: String,
    val noBudgetsSubtitle: String,
    val overBudgetTag: String,
    val nearBudgetTag: String,
    val remainingPrefix: String,
    val overspentPrefix: String,
    val capPrefix: String,
    val visualPieTitle: String,
    val editAccountCd: String,
    val deleteCd: String
)

val PersianAppStrings = AppStrings(
    brandName = "فینورا",
    authSubtitle = "مدیریت هوشمند دخل‌وخرج، بودجه‌بندی ماهانه و گزارش‌های مالی",
    authFeatureCharts = "نمودارهای تحلیلی و گزارش ماهانه هوشمند",
    authFeatureBudget = "تعیین سقف بودجه و هشدارهای هوشمند هزینه",
    authFeatureSync = "همگام‌سازی ابری امن با حساب گوگل",
    authSetupHeader = "تنظیمات اولیه پیش از ورود",
    signInWithGoogle = "ورود با حساب گوگل",
    signingIn = "در حال ورود...",
    continueAsGuest = "ورود به عنوان مهمان",
    authFooterNote = "با ورود گوگل داده‌ها در فضای ابری همگام می‌شوند؛ در حالت مهمان داده‌ها به‌صورت محلی روی دستگاه ذخیره می‌شوند.",
    navDashboard = "داشبورد",
    navTransactions = "تراکنش‌ها",
    navReports = "گزارش‌ها",
    navBudgets = "بودجه و تنظیمات",
    greetingPrefix = "سلام،",
    defaultUserName = "کاربر گرامی",
    guestUserName = "کاربر مهمان",
    guestModeBadge = "حالت مهمان (ذخیره محلی روی دستگاه)",
    savingsBadgePrefix = "پس‌انداز",
    totalBalanceLabel = "موجودی کل دارایی‌ها",
    monthIncomeLabel = "درآمد ماه",
    monthExpenseLabel = "هزینه ماه",
    addExpense = "ثبت هزینه",
    addIncome = "ثبت درآمد",
    transferAction = "انتقال وجه",
    accountsSection = "حساب‌ها و کیف‌پول‌ها",
    recentTransactionsSection = "آخرین تراکنش‌ها",
    viewAll = "مشاهده همه",
    budgetsSection = "بودجه دسته‌بندی‌ها",
    addBudget = "افزودن بودجه",
    addAccount = "افزودن حساب",
    settingsSection = "شخصی‌سازی و تنظیمات",
    personalizationSection = "ظاهر و شخصی‌سازی",
    languageLabel = "زبان برنامه",
    currencyLabel = "واحد پول",
    themeModeLabel = "حالت نمایش",
    themeSystem = "سیستم",
    themeLight = "روشن",
    themeDark = "تیره",
    accentPaletteLabel = "تم رنگی برنامه",
    cornerStyleLabel = "سبک گوشه کارت‌ها",
    privacyModeTitle = "حالت حریم خصوصی (مخفی‌سازی موجودی)",
    privacyModeSubtitle = "نمایش مبالغ اصلی به‌صورت •••••• در داشبورد و حساب‌ها",
    exportCsvButton = "خروجی CSV از تراکنش‌ها",
    signOut = "خروج از حساب کاربری",
    exitGuestMode = "خروج از حالت مهمان",
    enableNotificationsTitle = "اعلان هشدار سقف بودجه غیرفعال است",
    enableButton = "فعال‌سازی",
    hideBalancesCd = "مخفی‌کردن مبالغ",
    showBalancesCd = "نمایش مبالغ",
    loadingFinanceData = "در حال بارگذاری اطلاعات مالی...",
    dbConnectionError = "خطا در اتصال به پایگاه داده",
    noBudgetsTitle = "برای این ماه بودجه‌ای تعریف نشده است",
    noBudgetsSubtitle = "با تعیین سقف بودجه برای هر دسته‌بندی (مثل خوراک یا خرید)، از هزینه‌های اضافی جلوگیری کنید.",
    overBudgetTag = "بیش از سقف",
    nearBudgetTag = "نزدیک سقف",
    remainingPrefix = "باقی‌مانده:",
    overspentPrefix = "اضافه‌خرج:",
    capPrefix = "سقف:",
    visualPieTitle = "گزارش تصویری هزینه‌ها",
    editAccountCd = "ویرایش حساب",
    deleteCd = "حذف"
)

val EnglishAppStrings = AppStrings(
    brandName = "Finora",
    authSubtitle = "Smart personal finance, monthly budget caps, and visual spending insights",
    authFeatureCharts = "Interactive visual charts & monthly analytics",
    authFeatureBudget = "Monthly budget goals & smart spending alerts",
    authFeatureSync = "Secure cloud sync with your Google account",
    authSetupHeader = "Initial Setup",
    signInWithGoogle = "Sign in with Google",
    signingIn = "Signing in...",
    continueAsGuest = "Continue as Guest",
    authFooterNote = "Google Sign-In syncs your data to the cloud; Guest mode stores everything privately on this device.",
    navDashboard = "Dashboard",
    navTransactions = "Transactions",
    navReports = "Reports",
    navBudgets = "Budgets & Settings",
    greetingPrefix = "Hello,",
    defaultUserName = "Welcome",
    guestUserName = "Guest User",
    guestModeBadge = "Guest Mode (Local device storage)",
    savingsBadgePrefix = "Saved",
    totalBalanceLabel = "Total Net Balance",
    monthIncomeLabel = "Monthly Income",
    monthExpenseLabel = "Monthly Expense",
    addExpense = "Expense",
    addIncome = "Income",
    transferAction = "Transfer",
    accountsSection = "Accounts & Wallets",
    recentTransactionsSection = "Recent Transactions",
    viewAll = "View all",
    budgetsSection = "Category Budgets",
    addBudget = "Add Budget",
    addAccount = "Add Account",
    settingsSection = "Customization & Settings",
    personalizationSection = "Appearance & Personalization",
    languageLabel = "App Language",
    currencyLabel = "Currency",
    themeModeLabel = "Appearance",
    themeSystem = "System",
    themeLight = "Light",
    themeDark = "Dark",
    accentPaletteLabel = "Color Theme",
    cornerStyleLabel = "Card Corner Style",
    privacyModeTitle = "Privacy Mode (Hide Balances)",
    privacyModeSubtitle = "Mask balance figures as •••••• across Dashboard and Accounts",
    exportCsvButton = "Export Transactions to CSV",
    signOut = "Sign Out",
    exitGuestMode = "Exit Guest Mode",
    enableNotificationsTitle = "Budget alert notifications are disabled",
    enableButton = "Enable",
    hideBalancesCd = "Hide balances",
    showBalancesCd = "Show balances",
    loadingFinanceData = "Loading your financial data...",
    dbConnectionError = "Database connection error",
    noBudgetsTitle = "No category budgets set for this month",
    noBudgetsSubtitle = "Set monthly limits for categories like Food or Shopping to stay on track.",
    overBudgetTag = "Over limit",
    nearBudgetTag = "Near limit",
    remainingPrefix = "Remaining:",
    overspentPrefix = "Overspent:",
    capPrefix = "Limit:",
    visualPieTitle = "Visual Expense Report",
    editAccountCd = "Edit account",
    deleteCd = "Delete"
)

val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.FA }
val LocalAppStrings = staticCompositionLocalOf { PersianAppStrings }
val LocalHideBalances = staticCompositionLocalOf { false }

fun appStringsFor(language: AppLanguage): AppStrings =
    if (language == AppLanguage.EN) EnglishAppStrings else PersianAppStrings

fun CurrencyUnit.localizedLabel(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> labelFa
    AppLanguage.EN -> when (this) {
        CurrencyUnit.TOMAN -> "Toman"
        CurrencyUnit.RIAL -> "Rial"
        CurrencyUnit.USD -> "USD ($)"
        CurrencyUnit.EUR -> "EUR (€)"
    }
}

fun CurrencyUnit.localizedSymbol(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> symbolFa
    AppLanguage.EN -> when (this) {
        CurrencyUnit.TOMAN -> "Toman"
        CurrencyUnit.RIAL -> "Rial"
        CurrencyUnit.USD -> "$"
        CurrencyUnit.EUR -> "€"
    }
}

fun AccountType.localizedLabel(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> labelFa
    AppLanguage.EN -> when (this) {
        AccountType.BANK -> "Bank Card"
        AccountType.CASH -> "Cash Wallet"
        AccountType.SAVINGS -> "Savings"
        AccountType.CREDIT -> "Credit Card"
    }
}

fun TransactionType.localizedLabel(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> labelFa
    AppLanguage.EN -> if (this == TransactionType.EXPENSE) "Expense" else "Income"
}

fun FinanceCategory.localizedName(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> nameFa
    AppLanguage.EN -> when (id) {
        "food" -> "Food & Dining"
        "groceries" -> "Groceries"
        "transport" -> "Transport"
        "housing" -> "Housing & Rent"
        "bills" -> "Bills & Internet"
        "shopping" -> "Shopping"
        "health" -> "Health"
        "entertainment" -> "Entertainment"
        "education" -> "Education"
        "loans" -> "Loans & EMI"
        "gift_expense" -> "Gifts & Charity"
        "other_expense" -> "Other Expenses"
        "salary" -> "Salary"
        "freelance" -> "Freelance"
        "business" -> "Business"
        "investment" -> "Investments"
        "gift_income" -> "Gifts & Bonus"
        "other_income" -> "Other Income"
        else -> nameFa
    }
}

fun AppThemePalette.localizedName(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> when (this) {
        AppThemePalette.FINORA_EMERALD -> "زمرد فینورا"
        AppThemePalette.OCEAN_SAPPHIRE -> "اقیانوسی"
        AppThemePalette.ROYAL_AMETHYST -> "یاقوت بنفش"
        AppThemePalette.SUNSET_AMBER -> "کهربایی"
        AppThemePalette.ROSE_RUBY -> "یاقوت سرخ"
    }
    AppLanguage.EN -> when (this) {
        AppThemePalette.FINORA_EMERALD -> "Finora Emerald"
        AppThemePalette.OCEAN_SAPPHIRE -> "Ocean Sapphire"
        AppThemePalette.ROYAL_AMETHYST -> "Royal Amethyst"
        AppThemePalette.SUNSET_AMBER -> "Sunset Amber"
        AppThemePalette.ROSE_RUBY -> "Rose Ruby"
    }
}

fun CornerStyle.localizedName(language: AppLanguage): String = when (language) {
    AppLanguage.FA -> when (this) {
        CornerStyle.ROUNDED -> "گرد مدرن"
        CornerStyle.SOFT -> "نرم و کپسولی"
        CornerStyle.SHARP -> "کلاسیک تیز"
    }
    AppLanguage.EN -> when (this) {
        CornerStyle.ROUNDED -> "Modern"
        CornerStyle.SOFT -> "Soft"
        CornerStyle.SHARP -> "Crisp"
    }
}

fun formatLocalizedDigits(input: String, language: AppLanguage): String =
    if (language == AppLanguage.FA) PersianCalendarUtils.toPersianDigits(input) else input

fun formatLocalizedAmount(
    amount: Long,
    currency: CurrencyUnit,
    language: AppLanguage,
    includeSign: Boolean = false,
    masked: Boolean = false
): String {
    if (masked) {
        val sym = currency.localizedSymbol(language)
        return if (language == AppLanguage.EN && (currency == CurrencyUnit.USD || currency == CurrencyUnit.EUR)) {
            "$sym ••••••"
        } else {
            "•••••• $sym"
        }
    }
    if (language == AppLanguage.FA) {
        return PersianCalendarUtils.formatAmount(amount, currency.symbolFa, includeSign)
    }
    val symbols = DecimalFormatSymbols(Locale.US).apply { groupingSeparator = ',' }
    val formatter = DecimalFormat("#,###", symbols)
    val formattedAbs = formatter.format(abs(amount))
    val prefix = when {
        amount < 0 -> "−"
        includeSign && amount > 0 -> "+"
        else -> ""
    }
    val sym = currency.localizedSymbol(AppLanguage.EN)
    return if (currency == CurrencyUnit.USD || currency == CurrencyUnit.EUR) {
        "$prefix$sym$formattedAbs"
    } else {
        "$prefix$formattedAbs $sym"
    }
}

private val JALALI_MONTH_NAMES_EN = listOf(
    "Farvardin", "Ordibehesht", "Khordad",
    "Tir", "Mordad", "Shahrivar",
    "Mehr", "Aban", "Azar",
    "Dey", "Bahman", "Esfand"
)

fun localizedYearMonthTitle(yearMonth: String, language: AppLanguage): String {
    if (language != AppLanguage.EN) return PersianCalendarUtils.formatYearMonthTitle(yearMonth)
    val parts = yearMonth.split("-")
    if (parts.size != 2) return yearMonth
    val year = parts[0].toIntOrNull() ?: return yearMonth
    val month = parts[1].toIntOrNull() ?: return yearMonth
    val monthName = JALALI_MONTH_NAMES_EN.getOrElse(month - 1) { JALALI_MONTH_NAMES_EN[0] }
    return "$monthName $year"
}

fun localizedShortJalaliDate(epochMillis: Long, language: AppLanguage): String {
    val date = PersianCalendarUtils.epochMillisToJalali(epochMillis)
    if (language != AppLanguage.EN) return date.formatShort()
    val monthName = JALALI_MONTH_NAMES_EN.getOrElse(date.month - 1) { JALALI_MONTH_NAMES_EN[0] }
    return "${date.day} $monthName"
}

fun localizedRelativeDayHeader(epochMillis: Long, language: AppLanguage): String {
    if (language != AppLanguage.EN) return PersianCalendarUtils.relativeDayHeader(epochMillis)
    val nowMillis = System.currentTimeMillis()
    val target = PersianCalendarUtils.epochMillisToJalali(epochMillis)
    val today = PersianCalendarUtils.epochMillisToJalali(nowMillis)
    val yesterday = PersianCalendarUtils.epochMillisToJalali(nowMillis - 24L * 60L * 60L * 1000L)
    val monthName = JALALI_MONTH_NAMES_EN.getOrElse(target.month - 1) { JALALI_MONTH_NAMES_EN[0] }
    return when (target) {
        today -> "Today • ${target.day} $monthName"
        yesterday -> "Yesterday • ${target.day} $monthName"
        else -> "${target.day} $monthName ${target.year}"
    }
}
