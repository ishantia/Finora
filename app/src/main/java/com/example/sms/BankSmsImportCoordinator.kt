package com.example.sms

import com.example.data.LocalGuestFinanceRepository
import com.example.data.LocalTransactionDraft
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal enum class SmsImportResult { RECORDED, RECOVERED, DUPLICATE }

/** The ledger marker is authoritative; the SMS store is updated only after a durable write. */
internal object BankSmsImportCoordinator {
    private val mutex = Mutex()

    fun operationId(fingerprint: String, sourceToken: String): String =
        "bank-sms:" + BankSmsStore.sha256("$fingerprint:$sourceToken")

    suspend fun run(
        store: BankSmsStore,
        repository: LocalGuestFinanceRepository,
        fingerprint: String,
        sourceToken: String,
        draft: LocalTransactionDraft,
        nowMillis: Long
    ): Result<SmsImportResult> = mutex.withLock {
        try {
            val id = operationId(fingerprint, sourceToken)
            val committed = repository.hasCommittedOperation(id).getOrThrow()
            if (!committed && store.isDuplicate(fingerprint, nowMillis)) {
                return@withLock Result.success(SmsImportResult.DUPLICATE)
            }
            if (!committed) {
                repository.addTransactionsAtomically(listOf(draft.copy(operationId = id))).getOrThrow()
            }
            // If this write fails, redelivery can repair it using the ledger marker.
            store.markImported(id, fingerprint, nowMillis)
            Result.success(if (committed) SmsImportResult.RECOVERED else SmsImportResult.RECORDED)
        } catch (e: Exception) {
            if (e is kotlinx.coroutines.CancellationException) throw e
            Result.failure(e)
        }
    }
}
