package com.example.data

import android.content.Context
import com.example.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject
import java.util.Calendar
import java.util.UUID

enum class RecurrenceFrequency(
    val raw: String,
    val labelFa: String,
    val labelEn: String
) {
    WEEKLY("WEEKLY", "هفتگی", "Weekly"),
    MONTHLY("MONTHLY", "ماهانه", "Monthly"),
    YEARLY("YEARLY", "سالانه", "Yearly");

    fun nextDueMillis(fromMillis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = fromMillis }
        when (this) {
            WEEKLY -> cal.add(Calendar.DAY_OF_YEAR, 7)
            MONTHLY -> cal.add(Calendar.MONTH, 1)
            YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }

    companion object {
        fun fromRaw(raw: String?): RecurrenceFrequency =
            entries.firstOrNull { it.raw.equals(raw, ignoreCase = true) } ?: MONTHLY
    }
}

data class RecurringSchedule(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val amount: Long,
    val type: TransactionType = TransactionType.EXPENSE,
    val categoryId: String = "bills",
    val accountId: String = "",
    val frequency: RecurrenceFrequency = RecurrenceFrequency.MONTHLY,
    val nextDueEpochMillis: Long = RecurrenceFrequency.MONTHLY.nextDueMillis(System.currentTimeMillis()),
    val autoRecord: Boolean = true,
    val enabled: Boolean = true,
    val note: String = "",
    val lastRunEpochMillis: Long = 0L
)

class RecurringSchedulesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSchedules(userId: String): List<RecurringSchedule> {
        val raw = prefs.getString(keyFor(userId), null) ?: return emptyList()
        return parseJson(raw)
    }

    fun saveSchedules(userId: String, schedules: List<RecurringSchedule>) = synchronized(lock) {
        check(!writeBlocked) { "Schedule persistence requires a fresh process reload" }
        prefs.edit().putString(keyFor(userId), serializeJson(schedules)).apply()
    }

    fun upsertSchedule(userId: String, schedule: RecurringSchedule): List<RecurringSchedule> = synchronized(lock) {
        val current = loadSchedules(userId).toMutableList()
        val idx = current.indexOfFirst { it.id == schedule.id }
        if (idx >= 0) {
            current[idx] = schedule
        } else {
            current.add(0, schedule)
        }
        val sorted = current.sortedBy { it.nextDueEpochMillis }
        saveSchedules(userId, sorted)
        sorted
    }

    fun toggleEnabled(userId: String, scheduleId: String, enabled: Boolean): List<RecurringSchedule> = synchronized(lock) {
        val updated = loadSchedules(userId).map { s ->
            if (s.id == scheduleId) s.copy(enabled = enabled) else s
        }
        saveSchedules(userId, updated)
        updated
    }

    fun deleteSchedule(userId: String, scheduleId: String): List<RecurringSchedule> = synchronized(lock) {
        val updated = loadSchedules(userId).filterNot { it.id == scheduleId }
        saveSchedules(userId, updated)
        updated
    }

    fun findDueSchedules(userId: String, nowMillis: Long = System.currentTimeMillis()): List<RecurringSchedule> {
        return loadSchedules(userId).filter { s ->
            s.enabled && s.amount > 0L && s.nextDueEpochMillis <= nowMillis
        }
    }

    /** Compare the full schedule so edits or another execution cannot advance a newer occurrence. */
    fun markExecutedAndAdvanceIfCurrent(
        userId: String,
        expected: RecurringSchedule,
        executedAtMillis: Long = System.currentTimeMillis()
    ): Boolean = synchronized(lock) {
        check(!writeBlocked) { "Schedule persistence requires a fresh process reload" }
        val current = loadSchedules(userId)
        if (current.none { it == expected }) return@synchronized false
        val updated = current.map { s ->
            if (s != expected) return@map s
            var next = s.frequency.nextDueMillis(s.nextDueEpochMillis)
            // Guard against catching up infinitely if device was offline for months
            var guard = 0
            while (next <= executedAtMillis && guard < 24) {
                next = s.frequency.nextDueMillis(next)
                guard++
            }
            s.copy(
                nextDueEpochMillis = next,
                lastRunEpochMillis = executedAtMillis
            )
        }.sortedBy { it.nextDueEpochMillis }
        try {
            check(prefs.edit().putString(keyFor(userId), serializeJson(updated)).commit()) {
                "Schedule persistence requires a fresh process reload"
            }
        } catch (e: Exception) {
            writeBlocked = true
            throw e
        }
        true
    }

    fun ensureWritable() = synchronized(lock) {
        check(!writeBlocked) { "Schedule persistence requires a fresh process reload" }
    }

    fun isCurrent(userId: String, expected: RecurringSchedule): Boolean = synchronized(lock) {
        !writeBlocked && loadSchedules(userId).any { it == expected }
    }

    fun getAllStoredUserIds(): List<String> {
        return prefs.all.keys
            .filter { it.startsWith(KEY_PREFIX) }
            .map { it.removePrefix(KEY_PREFIX) }
    }

    private fun keyFor(userId: String): String = "$KEY_PREFIX$userId"

    companion object {
        private val lock = Any()
        private var writeBlocked = false
        const val PREFS_NAME = "finora_recurring_schedules"
        private const val KEY_PREFIX = "recurring_schedules_"

        fun serializeJson(schedules: List<RecurringSchedule>): String {
            val arr = JSONArray()
            schedules.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("title", s.title)
                        put("amount", s.amount)
                        put("type", s.type.raw)
                        put("categoryId", s.categoryId)
                        put("accountId", s.accountId)
                        put("frequency", s.frequency.raw)
                        put("nextDueEpochMillis", s.nextDueEpochMillis)
                        put("autoRecord", s.autoRecord)
                        put("enabled", s.enabled)
                        put("note", s.note)
                        put("lastRunEpochMillis", s.lastRunEpochMillis)
                    }
                )
            }
            return arr.toString()
        }

        fun parseJson(raw: String): List<RecurringSchedule> {
            return runCatching {
                val arr = JSONArray(raw)
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.optJSONObject(i) ?: continue
                        val title = o.optString("title").trim()
                        val amount = o.optLong("amount", 0L)
                        if (title.isEmpty() || amount <= 0L) continue
                        add(
                            RecurringSchedule(
                                id = o.optString("id").ifBlank { UUID.randomUUID().toString() },
                                title = title,
                                amount = amount,
                                type = TransactionType.fromRaw(o.optString("type")),
                                categoryId = o.optString("categoryId", "bills").ifBlank { "bills" },
                                accountId = o.optString("accountId", ""),
                                frequency = RecurrenceFrequency.fromRaw(o.optString("frequency")),
                                nextDueEpochMillis = o.optLong("nextDueEpochMillis", System.currentTimeMillis()),
                                autoRecord = o.optBoolean("autoRecord", true),
                                enabled = o.optBoolean("enabled", true),
                                note = o.optString("note", ""),
                                lastRunEpochMillis = o.optLong("lastRunEpochMillis", 0L)
                            )
                        )
                    }
                }
            }.getOrElse { emptyList() }
        }
    }
}
