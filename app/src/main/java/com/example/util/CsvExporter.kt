package com.example.util

import android.content.Context
import android.net.Uri
import com.example.model.AccountWithBalance
import com.example.model.CategoryCatalog
import com.example.model.CurrencyUnit
import com.example.model.FinanceTransaction
import com.example.model.TransactionType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class CsvExportScope(val titleFa: String, val subtitleFa: String) {
    MONTH_EXPENSES(
        titleFa = "هزینه‌های ماه انتخاب‌شده",
        subtitleFa = "فقط هزینه‌های ثبت‌شده در ماه جاری انتخاب‌شده"
    ),
    MONTH_ALL(
        titleFa = "همه تراکنش‌های ماه انتخاب‌شده",
        subtitleFa = "تمامی هزینه‌ها و درآمدهای ماه انتخاب‌شده"
    ),
    ALL_EXPENSES(
        titleFa = "کل هزینه‌ها (همه ماه‌ها)",
        subtitleFa = "فهرست کامل هزینه‌های ثبت‌شده در تمام تاریخچه"
    ),
    ALL_TRANSACTIONS(
        titleFa = "کل تراکنش‌ها (همه ماه‌ها)",
        subtitleFa = "پشتیبان کامل از تمامی درآمدها و هزینه‌ها"
    )
}

object CsvExporter {
    private const val UTF8_BOM = "\uFEFF"

    fun filterTransactionsForScope(
        scope: CsvExportScope,
        monthTransactions: List<FinanceTransaction>,
        allTransactions: List<FinanceTransaction>
    ): List<FinanceTransaction> {
        val list = when (scope) {
            CsvExportScope.MONTH_EXPENSES ->
                monthTransactions.filter { it.parsedType() == TransactionType.EXPENSE }
            CsvExportScope.MONTH_ALL ->
                monthTransactions
            CsvExportScope.ALL_EXPENSES ->
                allTransactions.filter { it.parsedType() == TransactionType.EXPENSE }
            CsvExportScope.ALL_TRANSACTIONS ->
                allTransactions
        }
        return list.sortedByDescending { it.dateEpochMillis }
    }

    fun suggestFileName(scope: CsvExportScope, selectedYearMonth: String): String {
        val safeYm = selectedYearMonth.replace(Regex("[^0-9-]"), "")
        return when (scope) {
            CsvExportScope.MONTH_EXPENSES -> "kifhesab_expenses_$safeYm.csv"
            CsvExportScope.MONTH_ALL -> "kifhesab_transactions_$safeYm.csv"
            CsvExportScope.ALL_EXPENSES -> "kifhesab_all_expenses.csv"
            CsvExportScope.ALL_TRANSACTIONS -> "kifhesab_all_transactions.csv"
        }
    }

    fun generateCsvContent(
        transactions: List<FinanceTransaction>,
        accounts: List<AccountWithBalance>,
        currency: CurrencyUnit
    ): String {
        val accountNameMap = accounts.associate { it.account.id to it.account.name }
        val sb = StringBuilder()
        // UTF-8 BOM ensures Microsoft Excel & Google Sheets render Persian characters properly
        sb.append(UTF8_BOM)
        sb.appendLine(
            listOf(
                "تاریخ شمسی",
                "ماه",
                "نوع",
                "عنوان",
                "دسته‌بندی",
                "مبلغ",
                "واحد پول",
                "حساب",
                "تکراری",
                "یادداشت"
            ).joinToString(",") { escapeCsvField(it) }
        )

        transactions.forEach { tx ->
            val jalaliDate = PersianCalendarUtils.epochMillisToJalali(tx.dateEpochMillis)
            val dateAscii = "%04d/%02d/%02d".format(jalaliDate.year, jalaliDate.month, jalaliDate.day)
            val typeFa = tx.parsedType().labelFa
            val categoryFa = CategoryCatalog.byId(tx.categoryId).nameFa
            val accountName = accountNameMap[tx.accountId].orEmpty()
            val recurringFa = if (tx.recurring) "بله" else "خیر"
            val noteText = tx.note.orEmpty()

            sb.appendLine(
                listOf(
                    escapeCsvField(dateAscii),
                    escapeCsvField(tx.yearMonth),
                    escapeCsvField(typeFa),
                    escapeCsvField(tx.title, sanitizeFormula = true),
                    escapeCsvField(categoryFa),
                    tx.amount.toString(),
                    escapeCsvField(currency.labelFa),
                    escapeCsvField(accountName, sanitizeFormula = true),
                    escapeCsvField(recurringFa),
                    escapeCsvField(noteText, sanitizeFormula = true)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    suspend fun writeCsvToUri(
        context: Context,
        uri: Uri,
        csvContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val stream = context.contentResolver.openOutputStream(uri, "wt")
                ?: error("امکان باز کردن مسیر انتخاب‌شده برای ذخیره فایل وجود ندارد.")
            stream.use { output ->
                output.write(csvContent.toByteArray(Charsets.UTF_8))
                output.flush()
            }
        }
    }

    private fun escapeCsvField(raw: String, sanitizeFormula: Boolean = false): String {
        val cleaned = raw.replace("\r\n", " ").replace('\n', ' ').replace('\r', ' ')
        val safe = if (
            sanitizeFormula &&
            cleaned.isNotEmpty() &&
            cleaned.first() in charArrayOf('=', '+', '-', '@', '\t')
        ) {
            "'$cleaned"
        } else {
            cleaned
        }
        val needsQuotes = safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r')
        return if (needsQuotes) {
            "\"${safe.replace("\"", "\"\"")}\""
        } else {
            safe
        }
    }
}
