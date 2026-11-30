package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.roundToInt

enum class DebtRecordKind(
    val raw: String,
    val labelFa: String,
    val labelEn: String,
    val isOutgoingMoney: Boolean
) {
    DEBT("DEBT", "بدهی من", "I Owe", true),
    RECEIVABLE("RECEIVABLE", "طلب من", "Owed to Me", false),
    INSTALLMENT("INSTALLMENT", "قسط وام", "Installment", true),
    CHECK_GIVEN("CHECK_GIVEN", "چک داده‌شده", "Issued Check", true),
    CHECK_RECEIVED("CHECK_RECEIVED", "چک گرفته‌شده", "Received Check", false);

    companion object {
        fun fromRaw(raw: String?): DebtRecordKind =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: DEBT
    }
}

data class DebtRecord(
    val id: String = UUID.randomUUID().toString(),
    val kind: DebtRecordKind = DebtRecordKind.DEBT,
    val title: String,
    val counterparty: String = "",
    val totalAmount: Long,
    val paidAmount: Long = 0L,
    val installmentCount: Int = 1,
    val paidInstallments: Int = 0,
    val dueDateEpochMillis: Long = System.currentTimeMillis() + 7L * 24L * 60L * 60L * 1000L,
    val remindDaysBefore: Int = 2,
    val note: String = "",
    val isSettled: Boolean = false,
    val lastRemindedDayKey: String = ""
) {
    val remainingAmount: Long
        get() = (totalAmount - paidAmount).coerceAtLeast(0L)

    val progressRatio: Float
        get() = if (totalAmount > 0L) (paidAmount.toFloat() / totalAmount.toFloat()).coerceIn(0f, 1f) else 0f

    val percentComplete: Int
        get() = (progressRatio * 100f).roundToInt().coerceIn(0, 100)

    val suggestedSingleInstallmentAmount: Long
        get() {
            val remainingInst = (installmentCount - paidInstallments).coerceAtLeast(1)
            return if (kind == DebtRecordKind.INSTALLMENT && installmentCount > 1) {
                (remainingAmount / remainingInst).coerceAtLeast(1L)
            } else {
                remainingAmount
            }
        }
}

class DebtsAndInstallmentsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadRecords(userId: String): List<DebtRecord> {
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        return parseJson(raw)
    }

    fun saveRecords(userId: String, records: List<DebtRecord>) {
        prefs.edit().putString(keyFor(userId), serializeJson(records)).apply()
    }

    fun upsertRecord(userId: String, record: DebtRecord): List<DebtRecord> {
        val normalized = record.copy(
            paidAmount = record.paidAmount.coerceIn(0L, record.totalAmount.coerceAtLeast(0L)),
            isSettled = record.isSettled || (record.totalAmount > 0L && record.paidAmount >= record.totalAmount)
        )
        val current = loadRecords(userId).toMutableList()
        val idx = current.indexOfFirst { it.id == normalized.id }
        if (idx >= 0) {
            current[idx] = normalized
        } else {
            current.add(0, normalized)
        }
        val sorted = sortRecords(current)
        saveRecords(userId, sorted)
        return sorted
    }

    fun recordPayment(
        userId: String,
        recordId: String,
        paymentAmount: Long,
        advanceDueDateOneMonth: Boolean = true
    ): List<DebtRecord> {
        if (paymentAmount <= 0L) return loadRecords(userId)
        val updated = loadRecords(userId).map { rec ->
            if (rec.id != recordId) return@map rec
            val newPaid = (rec.paidAmount + paymentAmount).coerceAtMost(rec.totalAmount)
            val newPaidInst = if (rec.kind == DebtRecordKind.INSTALLMENT) {
                (rec.paidInstallments + 1).coerceAtMost(rec.installmentCount.coerceAtLeast(1))
            } else {
                rec.paidInstallments
            }
            val settled = newPaid >= rec.totalAmount
            val nextDue = if (!settled && advanceDueDateOneMonth && rec.kind == DebtRecordKind.INSTALLMENT) {
                rec.dueDateEpochMillis + 30L * 24L * 60L * 60L * 1000L
            } else {
                rec.dueDateEpochMillis
            }
            rec.copy(
                paidAmount = newPaid,
                paidInstallments = newPaidInst,
                dueDateEpochMillis = nextDue,
                isSettled = settled
            )
        }
        val sorted = sortRecords(updated)
        saveRecords(userId, sorted)
        return sorted
    }

    fun deleteRecord(userId: String, recordId: String): List<DebtRecord> {
        val updated = loadRecords(userId).filterNot { it.id == recordId }
        saveRecords(userId, updated)
        return updated
    }

    fun markReminded(userId: String, recordId: String, dayKey: String) {
        val updated = loadRecords(userId).map { rec ->
            if (rec.id == recordId) rec.copy(lastRemindedDayKey = dayKey) else rec
        }
        saveRecords(userId, updated)
    }

    fun findDueForReminder(userId: String, nowMillis: Long, todayKey: String): List<DebtRecord> {
        return loadRecords(userId).filter { rec ->
            if (rec.isSettled || rec.remainingAmount <= 0L) return@filter false
            if (rec.lastRemindedDayKey == todayKey) return@filter false
            val remindWindowMs = rec.remindDaysBefore.coerceAtLeast(0).toLong() * 24L * 60L * 60L * 1000L
            rec.dueDateEpochMillis - remindWindowMs <= nowMillis
        }
    }

    fun getAllStoredUserIds(): List<String> {
        return prefs.all.keys
            .filter { it.startsWith(KEY_PREFIX) }
            .map { it.removePrefix(KEY_PREFIX) }
    }

    private fun sortRecords(records: List<DebtRecord>): List<DebtRecord> =
        records.sortedWith(compareBy<DebtRecord> { it.isSettled }.thenBy { it.dueDateEpochMillis })

    private fun keyFor(userId: String): String = "$KEY_PREFIX$userId"

    companion object {
        const val PREFS_NAME = "finora_debts_installments"
        private const val KEY_PREFIX = "debts_records_"

        fun serializeJson(records: List<DebtRecord>): String {
            val arr = JSONArray()
            records.forEach { r ->
                arr.put(
                    JSONObject().apply {
                        put("id", r.id)
                        put("kind", r.kind.raw)
                        put("title", r.title)
                        put("counterparty", r.counterparty)
                        put("totalAmount", r.totalAmount)
                        put("paidAmount", r.paidAmount)
                        put("installmentCount", r.installmentCount)
                        put("paidInstallments", r.paidInstallments)
                        put("dueDateEpochMillis", r.dueDateEpochMillis)
                        put("remindDaysBefore", r.remindDaysBefore)
                        put("note", r.note)
                        put("isSettled", r.isSettled)
                        put("lastRemindedDayKey", r.lastRemindedDayKey)
                    }
                )
            }
            return arr.toString()
        }

        fun parseJson(raw: String): List<DebtRecord> {
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val title = o.optString("title").trim()
                        val total = o.optLong("totalAmount", 0L)
                        if (title.isEmpty() || total <= 0L) continue
                        add(
                            DebtRecord(
                                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                                kind = DebtRecordKind.fromRaw(o.optString("kind")),
                                title = title,
                                counterparty = o.optString("counterparty", ""),
                                totalAmount = total,
                                paidAmount = o.optLong("paidAmount", 0L).coerceAtLeast(0L),
                                installmentCount = o.optInt("installmentCount", 1).coerceAtLeast(1),
                                paidInstallments = o.optInt("paidInstallments", 0).coerceAtLeast(0),
                                dueDateEpochMillis = o.optLong("dueDateEpochMillis", System.currentTimeMillis()),
                                remindDaysBefore = o.optInt("remindDaysBefore", 2).coerceIn(0, 30),
                                note = o.optString("note", ""),
                                isSettled = o.optBoolean("isSettled", false),
                                lastRemindedDayKey = o.optString("lastRemindedDayKey", "")
                            )
                        )
                    }
                }
            }.getOrElse { emptyList() }
        }
    }
}
