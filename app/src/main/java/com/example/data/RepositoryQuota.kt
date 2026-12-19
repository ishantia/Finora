package com.example.data

import com.example.entitlement.EntitlementClock
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementState
import com.example.entitlement.EntitlementStore
import com.example.entitlement.QuotaCharge
import com.example.entitlement.EntitlementMode
import com.example.entitlement.QuotaPolicy
import com.example.model.TransactionType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class TransactionQuotaExceeded : Exception("Transaction quota exhausted")
class EntitlementUnavailable : Exception("Entitlement state unavailable")
class LedgerPersistenceUncertain(cause: Throwable? = null) : Exception("Ledger persistence requires a fresh process reload", cause)
class OperationIdConflict : Exception("Operation identifier was already used for a different request")

/** Internal write input. A stable operation ID is supplied by recoverable background callers. */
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

/** Used only inside the local repository's write lock. No initialization or activation occurs here. */
internal class RepositoryQuota(
    private val store: EntitlementStore,
    private val ownerOnly: Boolean = false,
    private val clock: EntitlementClock
) {
    private val published = MutableStateFlow<EntitlementState?>(null)
    val state = published.asStateFlow()

    fun propose(count: Int): EntitlementState? {
        val read = store.read()
        if (ownerOnly && read == EntitlementRead.Missing) return null
        val current = (read as? EntitlementRead.Available)?.state ?: throw EntitlementUnavailable()
        // The preview stays inactive for ordinary installations.
        if (ownerOnly && current.betaOwnerGrant == null) return null
        val moment = clock.now()
        if (QuotaPolicy.view(current, moment).mode == EntitlementMode.INACTIVE) return null
        return when (val charge = QuotaPolicy.charge(current, moment, count)) {
            is QuotaCharge.Allowed -> charge.state
            QuotaCharge.Denied -> throw TransactionQuotaExceeded()
        }
    }

    fun prepare(editor: android.content.SharedPreferences.Editor, state: EntitlementState) {
        store.prepareWrite(editor, state)
    }

    fun publish(state: EntitlementState) {
        published.value = state
    }
}
