package com.example.ai

import android.content.Context
import android.util.Log
import com.example.util.AppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.localizedLabel
import com.example.util.localizedName
import com.example.viewmodel.FinanceUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class DailyAiAdvice(
    val dateKey: String,
    val headline: String,
    val summary: String,
    val recommendations: List<String>,
    val dailyChallenge: String
)

sealed interface AiAdviceUiState {
    data object Idle : AiAdviceUiState
    data object Loading : AiAdviceUiState
    data class Ready(val advice: DailyAiAdvice) : AiAdviceUiState
    data class Error(val message: String) : AiAdviceUiState
}

class AiFinancialAdvisor(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val structuredModel by lazy {
        val adviceSchema = Schema.obj(
            properties = mapOf(
                "headline" to Schema.string("Short, encouraging title for today's financial insight"),
                "summary" to Schema.string("One concise sentence summarizing the user's current month financial pulse"),
                "recommendations" to Schema.array(
                    Schema.string("Specific, practical, personalized financial recommendation based on the user's numbers")
                ),
                "dailyChallenge" to Schema.string("One small, achievable money-saving challenge for today")
            )
        )
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = adviceSchema
                temperature = 0.6f
                maxOutputTokens = 700
            },
            systemInstruction = content {
                text(
                    "You are Finora AI, a warm, concise, practical personal finance coach. " +
                        "Always respond strictly in the language requested by the prompt (Persian or English). " +
                        "Base every tip on the user's actual numbers provided in the prompt. Never fabricate balances or categories."
                )
            }
        )
    }

    private val chatModel by lazy {
        Firebase.ai.generativeModel(
            modelName = MODEL_NAME,
            generationConfig = generationConfig {
                temperature = 0.7f
                maxOutputTokens = 800
            },
            systemInstruction = content {
                text(
                    "You are Finora AI, a friendly, trustworthy personal financial advisor inside the Finora app. " +
                        "Give clear, actionable, concise answers (under 140 words) tailored to the user's real monthly financial snapshot. " +
                        "Respond in the exact language of the user's question (Persian or English)."
                )
            }
        )
    }

    fun getCachedDailyAdvice(userId: String, language: AppLanguage): DailyAiAdvice? {
        val today = todayDateKey()
        val key = cacheKey(userId, language, today)
        val raw = prefs.getString(key, null) ?: return null
        return parseAdviceJson(raw, today)
    }

    suspend fun fetchDailyAdvice(
        userId: String,
        state: FinanceUiState.Ready,
        language: AppLanguage,
        forceRefresh: Boolean = false
    ): Result<DailyAiAdvice> = withContext(Dispatchers.IO) {
        val today = todayDateKey()
        val key = cacheKey(userId, language, today)
        if (!forceRefresh) {
            prefs.getString(key, null)?.let { cached ->
                parseAdviceJson(cached, today)?.let { return@withContext Result.success(it) }
            }
        }

        try {
            val prompt = buildDailyAdvicePrompt(state, language)
            val response = withTimeout(TIMEOUT_MS) {
                structuredModel.generateContent(prompt)
            }
            val rawText = response.text?.trim()
                ?: return@withContext Result.failure(IllegalStateException("پاسخی از سرویس هوش مصنوعی دریافت نشد."))

            val advice = parseAdviceJson(rawText, today)
                ?: return@withContext Result.failure(IllegalStateException("قالب پاسخ هوش مصنوعی نامعتبر بود."))

            prefs.edit().putString(key, serializeAdvice(advice)).apply()
            Result.success(advice)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate daily AI financial advice", e)
            Result.failure(e)
        }
    }

    fun askFinancialQuestionStream(
        question: String,
        state: FinanceUiState.Ready,
        language: AppLanguage
    ): Flow<String> = flow {
        val snapshot = buildFinancialSnapshot(state, language)
        val langInstruction = if (language == AppLanguage.FA) {
            "لطفاً پاسخ را به زبان فارسی روان، کوتاه و کاربردی بنویس."
        } else {
            "Please reply in clear, concise, practical English."
        }
        val fullPrompt = """
            $langInstruction
            
            User financial context:
            $snapshot
            
            User question:
            $question
        """.trimIndent()

        try {
            withTimeout(TIMEOUT_MS) {
                chatModel.generateContentStream(fullPrompt).collect { chunk ->
                    chunk.text?.let { if (it.isNotEmpty()) emit(it) }
                }
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.e(TAG, "Failed to stream AI financial Q&A response", e)
            throw e
        }
    }

    private fun buildDailyAdvicePrompt(
        state: FinanceUiState.Ready,
        language: AppLanguage
    ): String {
        val snapshot = buildFinancialSnapshot(state, language)
        val langRule = if (language == AppLanguage.FA) {
            "همه فیلدهای JSON (headline, summary, recommendations, dailyChallenge) را فقط به زبان فارسی روان و دوستانه بنویس و دقیقا ۳ توصیه کاربردی در recommendations قرار بده."
        } else {
            "Write all JSON fields (headline, summary, recommendations, dailyChallenge) in clear, friendly English, with exactly 3 practical tips in recommendations."
        }
        return """
            $langRule
            
            Analyze this user's real monthly financial snapshot and craft today's personalized financial briefing:
            $snapshot
        """.trimIndent()
    }

    private fun buildFinancialSnapshot(
        state: FinanceUiState.Ready,
        language: AppLanguage
    ): String {
        val report = state.monthlyReport
        val currencyLabel = state.currency.localizedLabel(language)
        val monthTitle = PersianCalendarUtils.formatYearMonthTitle(state.selectedYearMonth)
        val topCategories = state.expenseBreakdown.take(4).joinToString("; ") { item ->
            "${item.category.localizedName(language)}: ${item.totalAmount} $currencyLabel (${item.percentage.roundToInt()}%)"
        }.ifBlank { "None recorded yet" }
        val overallBudgetLine = state.overallBudgetStatus.budget?.let {
            "Monthly budget cap: ${it.limitAmount} $currencyLabel (${state.overallBudgetStatus.percentUsed}% used, ${state.overallBudgetStatus.remainingDays} days left)"
        } ?: "No monthly overall budget cap set"
        val recurringCount = state.allTransactions.count { it.recurring }

        return """
            - Month: $monthTitle (${state.selectedYearMonth})
            - Currency: $currencyLabel
            - Total Net Balance across ${state.accountsWithBalance.size} accounts: ${state.totalNetBalance} $currencyLabel
            - Monthly Income: ${report.totalIncome} $currencyLabel
            - Monthly Expense: ${report.totalExpense} $currencyLabel
            - Net Monthly Cashflow: ${report.netBalance} $currencyLabel
            - Savings Rate: ${report.savingsRatePercent}%
            - Daily Average Expense: ${report.dailyAverageExpense} $currencyLabel
            - Transaction Count This Month: ${report.transactionCount}
            - $overallBudgetLine
            - Active Budget Alerts: ${state.activeBudgetAlerts.size}
            - Top Spending Categories: $topCategories
            - Recurring Transactions Tracked: $recurringCount
        """.trimIndent()
    }

    private fun parseAdviceJson(raw: String, dateKey: String): DailyAiAdvice? {
        return try {
            val cleaned = raw
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val obj = JSONObject(cleaned)
            val headline = obj.optString("headline").trim()
            val summary = obj.optString("summary").trim()
            val dailyChallenge = obj.optString("dailyChallenge").trim()
            val recsArr = obj.optJSONArray("recommendations") ?: JSONArray()
            val recs = buildList {
                for (i in 0 until recsArr.length()) {
                    val item = recsArr.optString(i).trim()
                    if (item.isNotEmpty()) add(item)
                }
            }
            if (headline.isEmpty() || recs.isEmpty()) return null
            DailyAiAdvice(
                dateKey = dateKey,
                headline = headline,
                summary = summary,
                recommendations = recs,
                dailyChallenge = dailyChallenge
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to parse AI advice JSON", e)
            null
        }
    }

    private fun serializeAdvice(advice: DailyAiAdvice): String {
        val obj = JSONObject()
        obj.put("headline", advice.headline)
        obj.put("summary", advice.summary)
        obj.put("dailyChallenge", advice.dailyChallenge)
        val arr = JSONArray()
        advice.recommendations.forEach { arr.put(it) }
        obj.put("recommendations", arr)
        return obj.toString()
    }

    private fun todayDateKey(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun cacheKey(userId: String, language: AppLanguage, dateKey: String): String =
        "daily_advice_${userId}_${language.code}_$dateKey"

    companion object {
        private const val TAG = "AiFinancialAdvisor"
        private const val PREFS_NAME = "finora_ai_advisor_cache"
        private const val MODEL_NAME = "gemini-3.8-flash"
        private const val TIMEOUT_MS = 60_000L
    }
}
