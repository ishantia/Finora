package com.example.data

import android.content.Context
import com.example.model.TransactionType
import com.example.viewmodel.FinanceUiState
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

data class SavingsGoal(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val targetAmount: Long,
    val savedAmount: Long,
    val colorHex: String = "#16B374",
    val targetDateLabel: String = ""
) {
    val progressRatio: Float
        get() = if (targetAmount > 0L) (savedAmount.toFloat() / targetAmount.toFloat()).coerceIn(0f, 1f) else 0f

    val percentComplete: Int
        get() = if (targetAmount > 0L) ((savedAmount.toFloat() / targetAmount.toFloat()) * 100f).roundToInt().coerceIn(0, 100) else 0

    val remainingAmount: Long
        get() = (targetAmount - savedAmount).coerceAtLeast(0L)
}

data class FinancialHealthMetrics(
    val hasData: Boolean,
    val score: Int,
    val savingsComponent: Int,
    val budgetComponent: Int,
    val liquidityComponent: Int,
    val trackingComponent: Int
)

class SavingsGoalsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadGoals(userId: String): List<SavingsGoal> {
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        return parseGoalsJson(raw)
    }

    fun saveGoals(userId: String, goals: List<SavingsGoal>) {
        prefs.edit().putString(keyFor(userId), serializeGoalsJson(goals)).apply()
    }

    fun upsertGoal(userId: String, goal: SavingsGoal): List<SavingsGoal> {
        val current = loadGoals(userId).toMutableList()
        val idx = current.indexOfFirst { it.id == goal.id }
        if (idx >= 0) {
            current[idx] = goal
        } else {
            current.add(0, goal)
        }
        saveGoals(userId, current)
        return current
    }

    fun addContribution(userId: String, goalId: String, amountDelta: Long): List<SavingsGoal> {
        val updated = loadGoals(userId).map { goal ->
            if (goal.id == goalId) {
                goal.copy(savedAmount = (goal.savedAmount + amountDelta).coerceAtLeast(0L))
            } else {
                goal
            }
        }
        saveGoals(userId, updated)
        return updated
    }

    fun deleteGoal(userId: String, goalId: String): List<SavingsGoal> {
        val updated = loadGoals(userId).filterNot { it.id == goalId }
        saveGoals(userId, updated)
        return updated
    }

    fun exportJsonArray(userId: String): JSONArray = toJsonArray(loadGoals(userId))

    fun importJsonArray(userId: String, array: JSONArray): List<SavingsGoal> {
        val imported = parseGoalsArray(array)
        if (imported.isNotEmpty()) {
            saveGoals(userId, imported)
        }
        return loadGoals(userId)
    }

    private fun keyFor(userId: String): String = "savings_goals_$userId"

    companion object {
        private const val PREFS_NAME = "finora_savings_goals"

        fun toJsonArray(goals: List<SavingsGoal>): JSONArray {
            val arr = JSONArray()
            goals.forEach { g ->
                arr.put(
                    JSONObject().apply {
                        put("id", g.id)
                        put("title", g.title)
                        put("targetAmount", g.targetAmount)
                        put("savedAmount", g.savedAmount)
                        put("colorHex", g.colorHex)
                        put("targetDateLabel", g.targetDateLabel)
                    }
                )
            }
            return arr
        }

        fun serializeGoalsJson(goals: List<SavingsGoal>): String = toJsonArray(goals).toString()

        fun parseGoalsJson(raw: String): List<SavingsGoal> {
            return try {
                parseGoalsArray(JSONArray(raw))
            } catch (_: Exception) {
                emptyList()
            }
        }

        fun parseGoalsArray(arr: JSONArray): List<SavingsGoal> {
            return buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title").trim()
                    val target = obj.optLong("targetAmount", 0L)
                    if (title.isEmpty() || target <= 0L) continue
                    add(
                        SavingsGoal(
                            id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                            title = title,
                            targetAmount = target,
                            savedAmount = obj.optLong("savedAmount", 0L).coerceAtLeast(0L),
                            colorHex = obj.optString("colorHex", "#16B374").ifBlank { "#16B374" },
                            targetDateLabel = obj.optString("targetDateLabel", "")
                        )
                    )
                }
            }
        }

        fun computeFinancialHealth(state: FinanceUiState.Ready): FinancialHealthMetrics {
            val report = state.monthlyReport
            val hasMonthData = report.transactionCount > 0 ||
                report.totalIncome > 0L ||
                report.totalExpense > 0L

            if (!hasMonthData) {
                return FinancialHealthMetrics(
                    hasData = false,
                    score = 0,
                    savingsComponent = 0,
                    budgetComponent = 0,
                    liquidityComponent = 0,
                    trackingComponent = 0
                )
            }

            // 1. Savings Rate component (0..35)
            val savingsScore = when {
                report.totalIncome <= 0L -> 0
                report.savingsRatePercent >= 30 -> 35
                report.savingsRatePercent >= 20 -> 30
                report.savingsRatePercent >= 10 -> 22
                report.savingsRatePercent > 0 -> 14
                else -> 4
            }

            // 2. Budget Discipline component (0..30)
            val overallBudget = state.overallBudgetStatus.budget
            val budgetScore = when {
                overallBudget == null && state.budgetProgressList.isEmpty() -> 15
                state.activeBudgetAlerts.isEmpty() -> 30
                state.activeBudgetAlerts.none { it.percentUsed >= 100 } -> 20
                else -> 10
            }

            // 3. Liquidity / Positive Balance component (0..20)
            val liquidityScore = when {
                state.totalNetBalance <= 0L -> 0
                report.totalExpense > 0L && state.totalNetBalance >= report.totalExpense * 3 -> 20
                report.totalExpense > 0L && state.totalNetBalance >= report.totalExpense -> 15
                else -> 10
            }

            // 4. Consistency & Tracking component (0..15)
            val trackingScore = when {
                report.transactionCount >= 10 -> 15
                report.transactionCount >= 4 -> 12
                else -> 8
            }

            val total = (savingsScore + budgetScore + liquidityScore + trackingScore).coerceIn(0, 100)
            return FinancialHealthMetrics(
                hasData = true,
                score = total,
                savingsComponent = savingsScore,
                budgetComponent = budgetScore,
                liquidityComponent = liquidityScore,
                trackingComponent = trackingScore
            )
        }

        fun computeMonthlyRecurringExpense(state: FinanceUiState.Ready): Long {
            return state.allTransactions
                .filter { it.recurring && it.parsedType() == TransactionType.EXPENSE }
                .distinctBy { "${it.title.trim().lowercase()}_${it.categoryId}_${it.amount}" }
                .sumOf { it.amount }
        }
    }
}
