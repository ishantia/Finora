package com.example.sms

import android.Manifest
import android.content.Context
import android.content.SharedPreferences
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.util.UUID

enum class BankSmsCurrencyMode(val raw: String, val labelFa: String, val labelEn: String) {
    AUTO("AUTO", "تشخیص خودکار (تبدیل به واحد برنامه)", "Auto-detect & convert"),
    RIAL("RIAL", "ریال (تبدیل خودکار به تومان)", "Rial (auto-convert)"),
    TOMAN("TOMAN", "تومان", "Toman"),
    EXACT("EXACT", "بدون تبدیل عدد", "Exact amount (no conversion)");

    companion object {
        fun fromRaw(raw: String?): BankSmsCurrencyMode =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: AUTO
    }
}

data class BankSmsRule(
    val id: String = "bank_${UUID.randomUUID().toString().replace("-", "").take(12)}",
    val bankName: String,
    val senderNumbers: List<String>,
    val depositSample: String,
    val withdrawalSample: String,
    val currencyMode: BankSmsCurrencyMode = BankSmsCurrencyMode.AUTO,
    val targetAccountId: String? = null,
    val enabled: Boolean = true
)

data class ParsedBankSms(
    val rule: BankSmsRule,
    val type: TransactionType,
    val rawAmount: Long,
    val detectedSmsUnit: CurrencyUnit?,
    val finalAmount: Long,
    val appCurrency: CurrencyUnit,
    val title: String,
    val categoryId: String,
    val note: String,
    val balanceAmount: Long? = null
)

class BankSmsStore internal constructor(
    private val prefs: SharedPreferences,
    private val commit: (SharedPreferences.Editor) -> Boolean = { it.commit() }
) {
    constructor(context: Context) : this(context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    ))

    fun isAutoTrackingEnabled(): Boolean = prefs.getBoolean(KEY_AUTO_ENABLED, false)

    fun setAutoTrackingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AUTO_ENABLED, enabled).commit()
    }

    fun getTotalAutoImportedCount(): Int = prefs.getInt(KEY_IMPORTED_COUNT, 0)

    fun incrementAutoImportedCount() {
        val next = getTotalAutoImportedCount() + 1
        prefs.edit().putInt(KEY_IMPORTED_COUNT, next).commit()
    }

    internal fun fingerprint(sender: String, type: TransactionType, rawAmount: Long, body: String): String {
        val normalized = BankSmsParser.normalizeText(body).replace(Regex("\\s+"), " ").trim()
        val bodyHash = sha256(normalized)
        // Keep the legacy representation for matching the existing two-minute deduplication window.
        return "${BankSmsParser.normalizeSender(sender)}_${type.raw}_${rawAmount}_$bodyHash"
    }

    private fun recentEntries(nowMillis: Long): MutableList<Pair<String, Long>> {
        val entries = mutableListOf<Pair<String, Long>>()
        val raw = prefs.getString(KEY_RECENT_FINGERPRINTS, null) ?: return entries
        val arr = JSONArray(raw)
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val key = obj.optString("k")
            val ts = obj.optLong("t", 0L)
            if (key.isNotEmpty() && ts <= nowMillis && nowMillis - ts < DEDUP_WINDOW_MS) {
                entries.add(key to ts)
            }
        }
        return entries
    }

    internal fun isDuplicate(fingerprint: String, nowMillis: Long): Boolean = synchronized(lock) {
        check(!writeBlocked) { "SMS persistence requires a fresh process reload" }
        recentEntries(nowMillis).any { it.first == fingerprint || it.first == sha256(fingerprint) }
    }

    /** Called only after the ledger commit. Count and deduplication state share one write. */
    internal fun markImported(operationId: String, fingerprint: String, nowMillis: Long) = synchronized(lock) {
        check(!writeBlocked) { "SMS persistence requires a fresh process reload" }
        val operationHash = sha256(operationId)
        val operations = prefs.getStringSet(KEY_IMPORTED_OPERATIONS, emptySet()).orEmpty().toMutableSet()
        if (operationHash in operations) return@synchronized
        operations.add(operationHash)
        val entries = recentEntries(nowMillis).filterNot {
            it.first == fingerprint || it.first == sha256(fingerprint)
        } + (sha256(fingerprint) to nowMillis)
        val out = JSONArray()
        entries.takeLast(40).forEach { (key, time) ->
            out.put(JSONObject().put("k", key).put("t", time))
        }
        try {
            check(commit(prefs.edit()
                .putString(KEY_RECENT_FINGERPRINTS, out.toString())
                .putStringSet(KEY_IMPORTED_OPERATIONS, operations)
                .putInt(KEY_IMPORTED_COUNT, getTotalAutoImportedCount() + 1))) {
                "SMS persistence requires a fresh process reload"
            }
        } catch (e: Exception) {
            writeBlocked = true
            throw e
        }
    }

    fun loadRules(): List<BankSmsRule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { idx ->
                val obj = arr.optJSONObject(idx) ?: return@mapNotNull null
                val sendersArr = obj.optJSONArray("senderNumbers")
                val senders = buildList {
                    if (sendersArr != null) {
                        for (i in 0 until sendersArr.length()) {
                            val s = sendersArr.optString(i).trim()
                            if (s.isNotEmpty()) add(s)
                        }
                    }
                }
                val bankName = obj.optString("bankName").trim()
                if (bankName.isEmpty()) return@mapNotNull null
                BankSmsRule(
                    id = obj.optString("id").ifBlank {
                        "bank_${UUID.randomUUID().toString().replace("-", "").take(12)}"
                    },
                    bankName = bankName,
                    senderNumbers = senders,
                    depositSample = obj.optString("depositSample", ""),
                    withdrawalSample = obj.optString("withdrawalSample", ""),
                    currencyMode = BankSmsCurrencyMode.fromRaw(obj.optString("currencyMode")),
                    targetAccountId = obj.optString("targetAccountId").takeIf { it.isNotBlank() },
                    enabled = obj.optBoolean("enabled", true)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveRule(rule: BankSmsRule): List<BankSmsRule> {
        val current = loadRules()
        val exists = current.any { it.id == rule.id }
        val updated = if (exists) {
            current.map { if (it.id == rule.id) rule else it }
        } else {
            current + rule
        }
        persistRules(updated)
        return updated
    }

    fun deleteRule(ruleId: String): List<BankSmsRule> {
        val updated = loadRules().filterNot { it.id == ruleId }
        persistRules(updated)
        return updated
    }

    fun setRuleEnabled(ruleId: String, enabled: Boolean): List<BankSmsRule> {
        val updated = loadRules().map { if (it.id == ruleId) it.copy(enabled = enabled) else it }
        persistRules(updated)
        return updated
    }

    /**
     * Prevents duplicate recording when carriers redeliver the same SMS within 2 minutes, without
     * dropping distinct transactions that happen to have the same sender, type, and amount.
     */
    fun isDuplicateAndRecord(
        sender: String,
        type: TransactionType,
        rawAmount: Long,
        messageBody: String,
        nowMillis: Long = System.currentTimeMillis()
    ): Boolean {
        val normalizedBody = BankSmsParser.normalizeText(messageBody)
            .replace(Regex("\\s+"), " ")
            .trim()
        val bodyHash = MessageDigest.getInstance("SHA-256")
            .digest(normalizedBody.toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> (byte.toInt() and 0xff).toString(16).padStart(2, '0') }
        val fingerprint = "${BankSmsParser.normalizeSender(sender)}_${type.raw}_${rawAmount}_$bodyHash"

        val raw = prefs.getString(KEY_RECENT_FINGERPRINTS, null)
        val entries = mutableListOf<Pair<String, Long>>()
        if (raw != null) {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val key = obj.optString("k")
                    val ts = obj.optLong("t", 0L)
                    if (key.isNotEmpty() && ts <= nowMillis && nowMillis - ts < DEDUP_WINDOW_MS) {
                        entries.add(key to ts)
                    }
                }
            }
        }
        if (entries.any { it.first == fingerprint }) {
            return true
        }
        entries.add(fingerprint to nowMillis)
        val trimmed = entries.takeLast(40)
        val out = JSONArray()
        trimmed.forEach { (k, t) ->
            out.put(JSONObject().apply {
                put("k", k)
                put("t", t)
            })
        }
        prefs.edit().putString(KEY_RECENT_FINGERPRINTS, out.toString()).commit()
        return false
    }

    private fun persistRules(rules: List<BankSmsRule>) {
        val arr = JSONArray()
        rules.forEach { rule ->
            arr.put(
                JSONObject().apply {
                    put("id", rule.id)
                    put("bankName", rule.bankName)
                    put("senderNumbers", JSONArray(rule.senderNumbers))
                    put("depositSample", rule.depositSample)
                    put("withdrawalSample", rule.withdrawalSample)
                    put("currencyMode", rule.currencyMode.raw)
                    if (!rule.targetAccountId.isNullOrBlank()) {
                        put("targetAccountId", rule.targetAccountId)
                    }
                    put("enabled", rule.enabled)
                }
            )
        }
        prefs.edit().putString(KEY_RULES, arr.toString()).commit()
    }

    companion object {
        private val lock = Any()
        private var writeBlocked = false
        private const val KEY_IMPORTED_OPERATIONS = "imported_operation_hashes_v1"
        private const val PREFS_NAME = "finora_bank_sms_rules_store"
        private const val KEY_AUTO_ENABLED = "auto_tracking_enabled"
        private const val KEY_RULES = "bank_sms_rules_json"
        private const val KEY_IMPORTED_COUNT = "auto_imported_count"
        private const val KEY_RECENT_FINGERPRINTS = "recent_sms_fingerprints"
        private const val DEDUP_WINDOW_MS = 2L * 60L * 1000L

        internal fun sha256(value: String): String = MessageDigest.getInstance("SHA-256")
            .digest(value.toByteArray(Charsets.UTF_8))
            .joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }

        fun hasReceiveSmsPermission(context: Context): Boolean {
            return ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECEIVE_SMS
            ) == PackageManager.PERMISSION_GRANTED
        }

        fun parseSenderInput(raw: String): List<String> {
            return raw.split(',', '،', '\n', ';')
                .map { it.trim() }
                .filter { it.isNotEmpty() }
                .distinct()
        }
    }
}
