package com.example.data

import com.example.entitlement.EntitlementRead
import com.example.model.TransactionType

class TransactionQuotaExceededException : Exception("Transaction quota exhausted")

class EntitlementUnavailableException(
    val state: EntitlementRead,
    message: String = "Entitlement state unavailable for chargeable operation"
) : Exception(message)

class StorageQuarantinedException(
    message: String = "Protected storage is quarantined pending cold-process recovery",
    cause: Throwable? = null
) : Exception(message, cause)

class OperationIdConflictException :
    Exception("Operation identifier was already used for a different request")

/**
 * Internal write input for single or batch transaction creation.
 * A stable [operationId] is supplied by idempotent callers (e.g., recurring/SMS in Phase D).
 */
internal data class LocalTransactionDraft(
    val title: String,
    val amount: Long,
    val type: TransactionType,
    val categoryId: String,
    val accountId: String,
    val yearMonth: String,
    val dateEpochMillis: Long,
    val note: String?,
    val recurring: Boolean,
    val operationId: String? = null
)

/**
 * Independent operation idempotency key and canonical payload fingerprint.
 * Every draft in a batch carries its own [OperationRequest] so per-operation markers survive
 * reordered batch retries and single-member retries without double charging.
 */
internal data class OperationRequest(
    val operationId: String,
    val payload: String
)

/**
 * Result of checking an operation ID against the persisted marker map.
 * Markers survive transaction deletion so deleted operations are never replayed or re-charged.
 */
internal fun checkOperationMarker(existingFingerprint: String?, proposedFingerprint: String): Boolean {
    if (existingFingerprint == null) return true
    if (existingFingerprint != proposedFingerprint) throw OperationIdConflictException()
    return false
}
