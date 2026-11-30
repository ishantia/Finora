package com.example.model

import androidx.annotation.Keep
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BusinessCenter
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Checkroom
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Restaurant
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.School
import androidx.compose.material.icons.rounded.ShoppingCart
import androidx.compose.material.icons.rounded.SportsEsports
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Work
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.ChartColor1
import com.example.ui.theme.ChartColor10
import com.example.ui.theme.ChartColor11
import com.example.ui.theme.ChartColor12
import com.example.ui.theme.ChartColor2
import com.example.ui.theme.ChartColor3
import com.example.ui.theme.ChartColor4
import com.example.ui.theme.ChartColor5
import com.example.ui.theme.ChartColor6
import com.example.ui.theme.ChartColor7
import com.example.ui.theme.ChartColor8
import com.example.ui.theme.ChartColor9
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class TransactionType(val raw: String, val labelFa: String) {
    EXPENSE("EXPENSE", "هزینه"),
    INCOME("INCOME", "درآمد");

    companion object {
        fun fromRaw(raw: String?): TransactionType =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: EXPENSE
    }
}

enum class AccountType(val raw: String, val labelFa: String, val icon: ImageVector) {
    BANK("BANK", "کارت بانکی", Icons.Rounded.AccountBalance),
    CASH("CASH", "کیف پول نقدی", Icons.Rounded.AccountBalanceWallet),
    SAVINGS("SAVINGS", "حساب پس‌انداز", Icons.Rounded.Savings),
    CREDIT("CREDIT", "کارت اعتباری", Icons.Rounded.CreditCard);

    companion object {
        fun fromRaw(raw: String?): AccountType =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: BANK
    }
}

enum class CurrencyUnit(val raw: String, val labelFa: String, val symbolFa: String) {
    TOMAN("TOMAN", "تومان", "تومان"),
    RIAL("RIAL", "ریال", "ریال"),
    USD("USD", "دلار", "دلار"),
    EUR("EUR", "یورو", "یورو");

    companion object {
        fun fromRaw(raw: String?): CurrencyUnit =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: TOMAN
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val currency: String = CurrencyUnit.TOMAN.raw,
    val monthlySavingsGoal: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun currencyUnit(): CurrencyUnit = CurrencyUnit.fromRaw(currency)
}

@Keep
@IgnoreExtraProperties
data class FinanceAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = AccountType.BANK.raw,
    val initialBalance: Long = 0L,
    val colorHex: String = "#0D5C4D",
    val iconKey: String = "bank",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedType(): AccountType = AccountType.fromRaw(accountType)
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amount: Long = 0L,
    val type: String = TransactionType.EXPENSE.raw,
    val categoryId: String = "other_expense",
    val accountId: String = "",
    val yearMonth: String = "",
    val dateEpochMillis: Long = 0L,
    val note: String? = null,
    val recurring: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun parsedType(): TransactionType = TransactionType.fromRaw(type)
}

@Keep
@IgnoreExtraProperties
data class CategoryBudget(
    @DocumentId val id: String = "",
    val userId: String = "",
    val categoryId: String = "",
    val yearMonth: String = "",
    val limitAmount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class FinanceCategory(
    val id: String,
    val nameFa: String,
    val type: TransactionType,
    val icon: ImageVector,
    val color: Color
)

object CategoryCatalog {
    val builtInExpenseCategories: List<FinanceCategory> = listOf(
        FinanceCategory("food", "خوراک و رستوران", TransactionType.EXPENSE, Icons.Rounded.Restaurant, ChartColor2),
        FinanceCategory("groceries", "سوپرمارکت", TransactionType.EXPENSE, Icons.Rounded.ShoppingCart, ChartColor3),
        FinanceCategory("transport", "حمل‌ونقل", TransactionType.EXPENSE, Icons.Rounded.DirectionsCar, ChartColor4),
        FinanceCategory("housing", "مسکن و اجاره", TransactionType.EXPENSE, Icons.Rounded.Home, ChartColor1),
        FinanceCategory("bills", "قبوض و اینترنت", TransactionType.EXPENSE, Icons.Rounded.ReceiptLong, ChartColor8),
        FinanceCategory("shopping", "خرید و پوشاک", TransactionType.EXPENSE, Icons.Rounded.Checkroom, ChartColor5),
        FinanceCategory("health", "سلامت و درمان", TransactionType.EXPENSE, Icons.Rounded.LocalHospital, ChartColor9),
        FinanceCategory("entertainment", "تفریح و سرگرمی", TransactionType.EXPENSE, Icons.Rounded.SportsEsports, ChartColor7),
        FinanceCategory("education", "آموزش و کتاب", TransactionType.EXPENSE, Icons.Rounded.School, ChartColor11),
        FinanceCategory("loans", "قسط و وام", TransactionType.EXPENSE, Icons.Rounded.Payments, ChartColor10),
        FinanceCategory("gift_expense", "هدیه و کمک", TransactionType.EXPENSE, Icons.Rounded.CardGiftcard, ChartColor6),
        FinanceCategory("other_expense", "سایر هزینه‌ها", TransactionType.EXPENSE, Icons.Rounded.MoreHoriz, ChartColor12)
    )

    val builtInIncomeCategories: List<FinanceCategory> = listOf(
        FinanceCategory("salary", "حقوق و دستمزد", TransactionType.INCOME, Icons.Rounded.Work, ChartColor1),
        FinanceCategory("freelance", "کار آزاد و پروژه", TransactionType.INCOME, Icons.Rounded.AutoAwesome, ChartColor6),
        FinanceCategory("business", "کسب‌وکار", TransactionType.INCOME, Icons.Rounded.BusinessCenter, ChartColor4),
        FinanceCategory("investment", "سود و سرمایه‌گذاری", TransactionType.INCOME, Icons.Rounded.TrendingUp, ChartColor3),
        FinanceCategory("gift_income", "هدیه و پاداش", TransactionType.INCOME, Icons.Rounded.CardGiftcard, ChartColor5),
        FinanceCategory("other_income", "سایر درآمدها", TransactionType.INCOME, Icons.Rounded.MoreHoriz, ChartColor12)
    )

    @Volatile
    private var customCategories: List<FinanceCategory> = emptyList()

    fun setCustomCategories(categories: List<FinanceCategory>) {
        customCategories = categories
    }

    val expenseCategories: List<FinanceCategory>
        get() = builtInExpenseCategories + customCategories.filter { it.type == TransactionType.EXPENSE }

    val incomeCategories: List<FinanceCategory>
        get() = builtInIncomeCategories + customCategories.filter { it.type == TransactionType.INCOME }

    val allCategories: List<FinanceCategory>
        get() = expenseCategories + incomeCategories

    fun byId(id: String): FinanceCategory =
        allCategories.firstOrNull { it.id == id } ?: builtInExpenseCategories.last()

    fun forType(type: TransactionType): List<FinanceCategory> =
        if (type == TransactionType.EXPENSE) expenseCategories else incomeCategories
}

// Computed UI Analytics Models
data class AccountWithBalance(
    val account: FinanceAccount,
    val currentBalance: Long,
    val monthIncome: Long,
    val monthExpense: Long
)

data class CategoryBreakdownItem(
    val category: FinanceCategory,
    val totalAmount: Long,
    val percentage: Float,
    val transactionCount: Int
)

data class MonthlyTrendPoint(
    val yearMonth: String,
    val shortLabel: String,
    val income: Long,
    val expense: Long
)

data class DailySpendPoint(
    val day: Int,
    val expense: Long,
    val income: Long
)

const val OVERALL_BUDGET_CATEGORY_ID = "__OVERALL__"

enum class BudgetAlertSeverity { SAFE, WARNING, EXCEEDED }

data class BudgetAlertItem(
    val id: String,
    val title: String,
    val message: String,
    val severity: BudgetAlertSeverity,
    val percentUsed: Int
)

data class OverallBudgetStatus(
    val budget: CategoryBudget?,
    val spentAmount: Long,
    val remainingAmount: Long,
    val progressRatio: Float,
    val percentUsed: Int,
    val severity: BudgetAlertSeverity,
    val dailySafeAllowance: Long,
    val remainingDays: Int
)

data class BudgetProgressItem(
    val budget: CategoryBudget,
    val category: FinanceCategory,
    val spentAmount: Long,
    val remainingAmount: Long,
    val progressRatio: Float,
    val severity: BudgetAlertSeverity = BudgetAlertSeverity.SAFE
)

data class MonthlyReportSummary(
    val yearMonth: String,
    val totalIncome: Long,
    val totalExpense: Long,
    val netBalance: Long,
    val savingsRatePercent: Int,
    val transactionCount: Int,
    val dailyAverageExpense: Long,
    val topExpenseCategory: CategoryBreakdownItem?,
    val largestExpense: FinanceTransaction?,
    val momExpenseChangePercent: Int?,
    val momIncomeChangePercent: Int?
)
