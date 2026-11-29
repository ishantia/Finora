package com.example.ai

import android.content.Context
import android.util.Log
import com.example.util.AppLanguage
import com.example.util.PersianCalendarUtils
import com.example.util.localizedLabel
import com.example.util.localizedName
import com.example.viewmodel.FinanceUiState
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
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

    private val adviceSchema by lazy {
        Schema.obj(
            properties = mapOf(
                "headline" to Schema.string("Short, encouraging title for today's financial insight"),
                "summary" to Schema.string("One concise sentence summarizing the user's current month financial pulse"),
                "recommendations" to Schema.array(
                    Schema.string("Specific, practical, personalized financial recommendation based on the user's numbers")
                ),
                "dailyChallenge" to Schema.string("One small, achievable money-saving challenge for today")
            )
        )
    }

    private fun createStructuredModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = adviceSchema
                temperature = 0.6f
                maxOutputTokens = 900
            },
            systemInstruction = content {
                text(
                    "You are Finora AI, a warm, concise, practical personal finance coach. " +
                        "Always respond strictly in the language requested by the prompt (Persian or English). " +
                        "Base every tip on the user's actual numbers provided in the prompt. Never fabricate balances or categories."
                )
            }
        )

    private fun createChatModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                temperature = 0.7f
                maxOutputTokens = 900
            },
            systemInstruction = content {
                text(
                    "You are Finora AI, a friendly, trustworthy personal financial advisor inside the Finora app. " +
                        "Give clear, actionable, concise answers (under 140 words) tailored to the user's real monthly financial snapshot. " +
                        "Respond in the exact language of the user's question (Persian or English)."
                )
            }
        )

    private val primaryStructuredModel by lazy { createStructuredModel(PRIMARY_MODEL_NAME) }
    private val fallbackStructuredModel by lazy { createStructuredModel(FALLBACK_MODEL_NAME) }

    private val primaryChatModel by lazy { createChatModel(PRIMARY_MODEL_NAME) }
    private val fallbackChatModel by lazy { createChatModel(FALLBACK_MODEL_NAME) }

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

        val prompt = buildDailyAdvicePrompt(state, language)
        val attempts = listOf(
            PRIMARY_MODEL_NAME to primaryStructuredModel,
            FALLBACK_MODEL_NAME to fallbackStructuredModel,
            FALLBACK_MODEL_NAME to fallbackStructuredModel
        )

        var lastError: Exception? = null
        for ((index, entry) in attempts.withIndex()) {
            val (modelName, model) = entry
            if (index > 0) {
                delay(if (index == 1) 600L else 1_400L)
            }
            try {
                val response = withTimeout(TIMEOUT_MS) {
                    model.generateContent(prompt)
                }
                val rawText = response.text?.trim()
                    ?: throw IllegalStateException("پاسخی از سرویس هوش مصنوعی دریافت نشد.")

                val advice = parseAdviceJson(rawText, today)
                    ?: throw IllegalStateException("قالب پاسخ هوش مصنوعی نامعتبر بود.")

                prefs.edit().putString(key, serializeAdvice(advice)).apply()
                return@withContext Result.success(advice)
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "AI advice timed out on $modelName (attempt ${index + 1})", e)
                lastError = e
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "AI advice failed on $modelName (attempt ${index + 1}): ${e.localizedMessage}", e)
                lastError = e
                if (!isTransientOverloadError(e)) {
                    break
                }
            }
        }

        val failure = lastError ?: IllegalStateException("خطا در دریافت توصیه هوش مصنوعی")
        Log.e(TAG, "Failed to generate daily AI financial advice after fallbacks", failure)
        Result.failure(Exception(formatUserFacingError(failure, language), failure))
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

        val attempts = listOf(
            PRIMARY_MODEL_NAME to primaryChatModel,
            FALLBACK_MODEL_NAME to fallbackChatModel,
            FALLBACK_MODEL_NAME to fallbackChatModel
        )

        var lastError: Exception? = null
        for ((index, entry) in attempts.withIndex()) {
            val (modelName, model) = entry
            if (index > 0) {
                delay(if (index == 1) 600L else 1_400L)
            }
            var emittedAnyChunk = false
            try {
                withTimeout(TIMEOUT_MS) {
                    model.generateContentStream(fullPrompt).collect { chunk ->
                        val text = chunk.text
                        if (!text.isNullOrEmpty()) {
                            emittedAnyChunk = true
                            emit(text)
                        }
                    }
                }
                if (emittedAnyChunk) return@flow
                lastError = IllegalStateException("Empty AI response")
            } catch (e: TimeoutCancellationException) {
                Log.w(TAG, "AI Q&A timed out on $modelName (attempt ${index + 1})", e)
                lastError = e
                if (emittedAnyChunk) break
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "AI Q&A failed on $modelName (attempt ${index + 1}): ${e.localizedMessage}", e)
                lastError = e
                if (emittedAnyChunk || !isTransientOverloadError(e)) {
                    break
                }
            }
        }

        val failure = lastError ?: IllegalStateException("Failed to stream AI financial Q&A response")
        Log.e(TAG, "Failed to stream AI financial Q&A response after fallbacks", failure)
        throw Exception(formatUserFacingError(failure, language), failure)
    }

    private fun isTransientOverloadError(e: Exception): Boolean {
        if (e is TimeoutCancellationException) return true
        val msg = buildString {
            append(e.message.orEmpty())
            append(' ')
            append(e.cause?.message.orEmpty())
        }.lowercase(Locale.US)
        return msg.contains("high demand") ||
            msg.contains("overloaded") ||
            msg.contains("unavailable") ||
            msg.contains("503") ||
            msg.contains("429") ||
            msg.contains("resource exhausted") ||
            msg.contains("quota") ||
            msg.contains("try again") ||
            msg.contains("temporarily")
    }

    private fun formatUserFacingError(e: Exception, language: AppLanguage): String {
        val raw = e.localizedMessage ?: e.message.orEmpty()
        return if (isTransientOverloadError(e)) {
            if (language == AppLanguage.FA) {
                "سرور هوش مصنوعی الان شلوغ است (درخواست بالا). لطفاً چند ثانیه دیگر دوباره تلاش کنید.\n($raw)"
            } else {
                "The AI service is temporarily experiencing high demand. Please try again in a few seconds.\n($raw)"
            }
        } else {
            raw.ifBlank {
                if (language == AppLanguage.FA) "خطا در ارتباط با سرویس هوش مصنوعی." else "AI service request failed."
            }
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
        private const val PRIMARY_MODEL_NAME = "gemini-3.8-flash"
        private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
        private const val TIMEOUT_MS = 60_000L
    }
}
