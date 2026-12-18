package com.example.worker

import com.example.data.FinanceDataSource
import com.example.data.LocalGuestFinanceRepository
import com.example.data.LocalTransactionDraft
import com.example.data.RecurringSchedule
import com.example.data.RecurringSchedulesStore
import com.example.util.PersianCalendarUtils
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class OccurrenceResult { RECORDED, RECOVERED, STALE }

/** Serializes worker, foreground and manual executions within the application process. */
internal object RecurringOccurrenceRunner {
    private val mutex = Mutex()

    fun operationId(schedule: RecurringSchedule): String =
        "recurring:${schedule.id}:${schedule.nextDueEpochMillis}"

    suspend fun run(
        store: RecurringSchedulesStore,
        dataSource: FinanceDataSource,
        userId: String,
        schedule: RecurringSchedule,
        accountId: String,
        nowMillis: Long,
        manual: Boolean = false
    ): Result<OccurrenceResult> = mutex.withLock {
        try {
            store.ensureWritable()
            if (!store.isCurrent(userId, schedule)) return@withLock Result.success(OccurrenceResult.STALE)
            val repository = dataSource as? LocalGuestFinanceRepository
                ?: return@withLock Result.failure(IllegalStateException("Recoverable repository required"))
            val id = operationId(schedule)
            val alreadyCommitted = repository.hasCommittedOperation(id).getOrThrow()
            if (!alreadyCommitted) {
                repository.addTransactionsAtomically(listOf(LocalTransactionDraft(
                    title = schedule.title,
                    amount = schedule.amount,
                    type = schedule.type,
                    categoryId = schedule.categoryId,
                    accountId = accountId,
                    yearMonth = PersianCalendarUtils.epochMillisToJalali(nowMillis).toYearMonthKey(),
                    dateEpochMillis = nowMillis,
                    note = schedule.note.ifBlank {
                        if (manual) "ثبت از زمان‌بندی تکرارشونده"
                        else "ثبت خودکار تراکنش تکرارشونده (${schedule.frequency.labelFa})"
                    },
                    recurring = true,
                    operationId = id
                ))).getOrThrow()
            }
            // A crash here is recovered by the committed operation marker on the next run.
            store.markExecutedAndAdvanceIfCurrent(userId, schedule, nowMillis)
            Result.success(if (alreadyCommitted) OccurrenceResult.RECOVERED else OccurrenceResult.RECORDED)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
    }
}
