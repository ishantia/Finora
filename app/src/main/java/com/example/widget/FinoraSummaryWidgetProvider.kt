package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.model.CurrencyUnit
import com.example.util.AppLanguage
import com.example.util.formatLocalizedAmount

class FinoraSummaryWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        appWidgetIds.forEach { appWidgetId ->
            updateSingleWidget(context, appWidgetManager, appWidgetId)
        }
    }

    companion object {
        const val PREFS_NAME = "finora_widget_snapshot"
        const val EXTRA_QUICK_ACTION = "finora_widget_quick_action"
        const val ACTION_QUICK_ADD_EXPENSE = "add_expense"

        private const val KEY_BALANCE = "balance"
        private const val KEY_MONTH_INCOME = "month_income"
        private const val KEY_MONTH_EXPENSE = "month_expense"
        private const val KEY_CURRENCY = "currency"
        private const val KEY_LANGUAGE = "language"
        private const val KEY_HIDE_BALANCES = "hide_balances"

        fun saveSnapshotAndRefresh(
            context: Context,
            netBalance: Long,
            monthIncome: Long,
            monthExpense: Long,
            currency: CurrencyUnit,
            language: AppLanguage,
            hideBalances: Boolean
        ) {
            val appCtx = context.applicationContext
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_BALANCE, netBalance)
                .putLong(KEY_MONTH_INCOME, monthIncome)
                .putLong(KEY_MONTH_EXPENSE, monthExpense)
                .putString(KEY_CURRENCY, currency.raw)
                .putString(KEY_LANGUAGE, language.code)
                .putBoolean(KEY_HIDE_BALANCES, hideBalances)
                .apply()
            refreshAllWidgets(appCtx)
        }

        fun refreshAllWidgets(context: Context) {
            val appCtx = context.applicationContext
            val manager = AppWidgetManager.getInstance(appCtx)
            val component = ComponentName(appCtx, FinoraSummaryWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            ids.forEach { id ->
                updateSingleWidget(appCtx, manager, id)
            }
        }

        private fun updateSingleWidget(
            context: Context,
            appWidgetManager: AppWidgetManager,
            appWidgetId: Int
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val balance = prefs.getLong(KEY_BALANCE, 0L)
            val income = prefs.getLong(KEY_MONTH_INCOME, 0L)
            val expense = prefs.getLong(KEY_MONTH_EXPENSE, 0L)
            val currency = CurrencyUnit.fromRaw(prefs.getString(KEY_CURRENCY, CurrencyUnit.TOMAN.raw))
            val language = AppLanguage.fromCode(prefs.getString(KEY_LANGUAGE, AppLanguage.FA.code))
            val hideBalances = prefs.getBoolean(KEY_HIDE_BALANCES, false)
            val isEn = language == AppLanguage.EN

            val views = RemoteViews(context.packageName, R.layout.widget_finora_summary)
            views.setTextViewText(
                R.id.widget_app_title,
                if (isEn) "Finora • Summary" else "فینورا • خلاصه مالی"
            )
            views.setTextViewText(
                R.id.widget_quick_add_btn,
                if (isEn) "+ Add Expense" else "+ ثبت هزینه"
            )
            views.setTextViewText(
                R.id.widget_balance_label,
                if (isEn) "Total Net Balance" else "موجودی کل"
            )
            views.setTextViewText(
                R.id.widget_income_label,
                if (isEn) "Month Income" else "درآمد ماه"
            )
            views.setTextViewText(
                R.id.widget_expense_label,
                if (isEn) "Month Expense" else "هزینه ماه"
            )

            val masked = "••••••"
            views.setTextViewText(
                R.id.widget_balance_value,
                if (hideBalances) masked else formatLocalizedAmount(balance, currency, language)
            )
            views.setTextViewText(
                R.id.widget_income_value,
                if (hideBalances) masked else formatLocalizedAmount(income, currency, language)
            )
            views.setTextViewText(
                R.id.widget_expense_value,
                if (hideBalances) masked else formatLocalizedAmount(expense, currency, language)
            )

            // Tap card -> open app
            val openAppIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPending = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 1,
                openAppIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_root, openAppPending)

            // Tap "+ Add Expense" -> open app directly into Add Expense sheet
            val quickAddIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra(EXTRA_QUICK_ACTION, ACTION_QUICK_ADD_EXPENSE)
            }
            val quickAddPending = PendingIntent.getActivity(
                context,
                appWidgetId * 10 + 2,
                quickAddIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            views.setOnClickPendingIntent(R.id.widget_quick_add_btn, quickAddPending)

            appWidgetManager.updateAppWidget(appWidgetId, views)
        }
    }
}
