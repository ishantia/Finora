package com.example.data

import android.content.Context
import android.content.SharedPreferences
import com.example.entitlement.AndroidEntitlementClock
import com.example.entitlement.ClockReading
import com.example.entitlement.DeviceIdentity
import com.example.entitlement.EntitlementClock
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementState
import com.example.entitlement.EntitlementStore
import com.example.entitlement.MonotonicAnchor
import com.example.entitlement.ProcessIdentity
import com.example.entitlement.QuotaCharge
import com.example.entitlement.QuotaPolicy
import com.example.entitlement.TrialActivationResult
import com.example.entitlement.validate
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.UUID

internal enum class MutationStatus {
    COMMITTED,
    DUPLICATE_IGNORED
}

internal data class MutationResult(
    val status: MutationStatus,
    val snapshot: Map<String, *>,
    val entitlement: EntitlementRead
)

/**
 * Single process-wide storage coordinator for `finora_guest_local_store`.
 *
 * Implements FINAL specification §§2, 4, 6, and 7:
 * - Exclusive owner of `finora_guest_local_store` (no direct edits or `apply()` calls elsewhere).
 * - Single checked `Editor.commit()` covering financial keys, encrypted entitlement,
 *   initialization marker, protected revision, entitlement revision, and operation markers.
 * - Versioned checksummed precommit guard under `noBackupFilesDir` (temp -> fsync -> rename -> dir fsync -> verify).
 * - Fail-closed quarantine on any uncertain guard write, commit result, cleanup, or corrupt protected state.
 * - Process-instance token tracking so same-process rereads / Activity recreation never clear quarantine.
 *
 * Single-process assumption: SharedPreferences does not support multiprocess coordination.
 * Recovery is conditional and best-effort, not a claim of power-loss-proof durability.
 */
internal class ProtectedStorageCoordinator internal constructor(
    private val prefs: SharedPreferences,
    private val backingXml: File,
    private val backupXml: File,
    private val guardStorage: GuardStorage,
    private val entitlementStore: EntitlementStore,
    private val clock: EntitlementClock,
    private val deviceHashProvider: () -> String?,
    private val commitEditor: (SharedPreferences.Editor) -> Boolean = { it.commit() }
) {
    private val lock = Any()

    private var openedProcessToken: String? = null
    private var quarantined: Boolean = false
    private var quarantineReason: String? = null
    private var confirmedSnapshot: Map<String, *>? = null
    private var processAnchor: MonotonicAnchor? = null

    val isQuarantined: Boolean
        get() = synchronized(lock) {
            ensureOpenLocked()
            quarantined
        }

    val directorySyncSupported: Boolean
        get() = guardStorage.directorySyncSupported

    /**
     * Read-only presence check routed through the coordinator (e.g., for `AppUpdateManager`).
     * Never creates Keystore keys, never mutates preferences, and treats backing/guard artifacts
     * as prior data even if Android returns an empty map for malformed XML.
     */
    fun hasStoredData(): Boolean = synchronized(lock) {
        if (backingXml.exists() || backupXml.exists() || guardStorage.hasGuard() || guardStorage.hasTempArtifact()) {
            return@synchronized true
        }
        try {
            prefs.all.isNotEmpty()
        } catch (_: Exception) {
            // Fail conservatively: treat unreadable storage as prior install evidence.
            true
        }
    }

    /**
     * Returns the last validated snapshot of `finora_guest_local_store`.
     * While quarantined, never returns suspect live cache; returns only the pre-quarantine
     * confirmed snapshot (if one was validated) or throws [StorageQuarantinedException].
     */
    fun snapshot(): Map<String, *> = synchronized(lock) {
        ensureOpenLocked()
        if (quarantined) {
            return@synchronized confirmedSnapshot ?: throw StorageQuarantinedException(
                quarantineReason ?: "Protected storage is quarantined pending cold-process recovery"
            )
        }
        confirmedSnapshot ?: prefs.all.toMap()
    }

    /**
     * Reads current entitlement status without creating keys or mutating preferences.
     * Quarantine always maps to [EntitlementRead.UncertainCommit].
     */
    fun readEntitlement(): EntitlementRead = synchronized(lock) {
        try {
            ensureOpenLocked()
            if (quarantined) return@synchronized EntitlementRead.UncertainCommit(quarantineReason)
            readEntitlementFromMap(prefs.all)
        } catch (e: Exception) {
            EntitlementRead.TemporaryStorageError(e.message ?: "Entitlement read error")
        }
    }

    /**
     * Returns whether an idempotent operation ID has already committed.
     * Markers survive transaction deletion so deleted items are never replayed or re-charged.
     */
    fun hasCommittedOperation(operationId: String): Result<Boolean> = synchronized(lock) {
        runCatching {
            require(operationId.isNotBlank() && operationId.length <= MAX_OPERATION_ID_LENGTH) {
                "Invalid operation identifier"
            }
            ensureOpenLocked()
            if (quarantined) throw StorageQuarantinedException(quarantineReason ?: "Storage quarantined")
            val markers = parseOperationMarkers(prefs.all)
            markers.containsKey(DeviceIdentity.sha256(operationId))
        }
    }

    /**
     * Executes a serialized, guarded, single-editor mutation against `finora_guest_local_store`.
     *
     * @param changesBuilder Computes key updates (String value to put, null to remove) from the
     *   validated `before` map. Must be pure and side-effect free (never publish UI flows here).
     * @param chargeCount Number of logical transaction credits required (0 for edits/deletes/setup/restore).
     * @param operationId Optional stable operation ID for idempotency & conflict detection.
     * @param operationPayload Optional canonical payload used to fingerprint [operationId].
     * @param allowInitFreeIfEligible If true, initializes Free state + init marker when eligible.
     * @param allowEmptyFreshInit If true (e.g. foreground fresh setup), allows initializing Free on
     *   a genuinely empty backing store (no `.xml`/`.bak`/guard/temp/init marker).
     */
    fun mutate(
        changesBuilder: (before: Map<String, *>) -> Map<String, String?>,
        chargeCount: Int = 0,
        operationId: String? = null,
        operationPayload: String? = null,
        allowInitFreeIfEligible: Boolean = false,
        allowEmptyFreshInit: Boolean = false,
        blockWhenEntitlementUnavailable: (before: Map<String, *>) -> Boolean = { false }
    ): MutationResult = synchronized(lock) {
        require(chargeCount >= 0) { "chargeCount must be non-negative" }
        ensureOpenLocked()
        ensureNotQuarantinedLocked()

        val before = prefs.all.toMap()
        validateCompleteMap(before)

        val opIdHash: String?
        val opFingerprint: String?
        val existingMarkers = parseOperationMarkers(before).toMutableMap()
        if (operationId != null) {
            require(operationId.isNotBlank() && operationId.length <= MAX_OPERATION_ID_LENGTH) {
                "Invalid operation identifier"
            }
            val idHash = DeviceIdentity.sha256(operationId)
            val payload = operationPayload ?: error("operationPayload required when operationId is set")
            val payloadHash = DeviceIdentity.sha256(payload)
            if (!checkOperationMarker(existingMarkers[idHash], payloadHash)) {
                return@synchronized MutationResult(
                    status = MutationStatus.DUPLICATE_IGNORED,
                    snapshot = confirmedSnapshot ?: before,
                    entitlement = readEntitlementFromMap(before)
                )
            }
            opIdHash = idHash
            opFingerprint = payloadHash
        } else {
            opIdHash = null
            opFingerprint = null
        }

        val currentEntitlement = readEntitlementFromMap(before)
        val blockNewEntity = chargeCount == 0 && blockWhenEntitlementUnavailable(before)
        if (blockNewEntity) {
            enforceEntitlementAvailableForCreation(before, currentEntitlement, allowInitFreeIfEligible, allowEmptyFreshInit)
        }

        val changes = changesBuilder(before)
        if (changes.keys.any { it in RESERVED_CONTROL_KEYS }) {
            throw IllegalArgumentException("Callers may not directly write reserved control keys")
        }

        val previousRev = parseRevision(before, KEY_PROTECTED_REVISION)
        val proposedRev = Math.addExact(previousRev, 1L)
        val reading = clock.now()
        val effectiveAnchor = currentProcessAnchor(reading)

        val next = before.toMutableMap()
        changes.forEach { (key, value) ->
            if (value == null) next.remove(key) else next[key] = value
        }

        var initializingEntitlement = false
        var updatedEntitlementState: EntitlementState? = null
        var resultingEntitlementRead: EntitlementRead = currentEntitlement

        if (chargeCount > 0) {
            val baseState = resolveStateForCharge(
                before = before,
                currentEntitlement = currentEntitlement,
                allowEmptyFreshInit = allowEmptyFreshInit
            )
            initializingEntitlement = currentEntitlement == EntitlementRead.Missing

            val chargeResult = QuotaPolicy.charge(
                state = baseState,
                reading = reading,
                count = chargeCount,
                processAnchor = effectiveAnchor
            )

            when (chargeResult) {
                is QuotaCharge.Denied -> {
                    // Honor Phase A contract: persist updated time observation even on denial!
                    if (chargeResult.requiresPersistence) {
                        persistObservationOnlyLocked(
                            before = before,
                            previousRev = previousRev,
                            proposedRev = proposedRev,
                            observedState = chargeResult.state,
                            initializing = initializingEntitlement,
                            reading = reading
                        )
                    }
                    throw TransactionQuotaExceededException()
                }
                is QuotaCharge.Allowed -> {
                    val nextState = chargeResult.state.copy(protectedRevision = proposedRev).validate()
                    updatedEntitlementState = nextState
                    resultingEntitlementRead = EntitlementRead.Available(nextState)
                }
            }
        } else {
            when (currentEntitlement) {
                is EntitlementRead.Available -> {
                    val observed = QuotaPolicy.observeTime(
                        state = currentEntitlement.state,
                        reading = reading,
                        processAnchor = effectiveAnchor
                    ) ?: currentEntitlement.state
                    val nextState = observed.copy(protectedRevision = proposedRev).validate()
                    updatedEntitlementState = nextState
                    resultingEntitlementRead = EntitlementRead.Available(nextState)
                }
                EntitlementRead.Missing -> {
                    if (
                        allowInitFreeIfEligible &&
                        !isRestoreContinuityUncertain(before) &&
                        hasEligibleInitEvidence(before, allowEmptyFreshInit)
                    ) {
                        val hash = deviceHashProvider()
                        if (hash != null && isHexSha256(hash)) {
                            val nextState = EntitlementState(
                                protectedRevision = proposedRev,
                                deviceHash = hash,
                                lastSeenEpochMillis = reading.epochMillis,
                                anchorEpochMillis = if (reading.bootIdentity != null) reading.epochMillis else null,
                                anchorElapsedRealtimeMillis = if (reading.bootIdentity != null) reading.elapsedRealtimeMillis else null,
                                bootIdentity = reading.bootIdentity
                            ).validate()
                            updatedEntitlementState = nextState
                            initializingEntitlement = true
                            resultingEntitlementRead = EntitlementRead.Available(nextState)
                        }
                    }
                }
                else -> {
                    // Safe non-creating edits/deletes during entitlement unavailability MUST NOT
                    // overwrite existing ciphertext, init markers, or entitlement revision!
                }
            }
        }

        val stateToPersist = updatedEntitlementState
        val hasCallerMarker = opIdHash != null && opFingerprint != null
        val entitlementContentChanged = when {
            initializingEntitlement -> true
            chargeCount > 0 -> true
            stateToPersist == null -> false
            currentEntitlement is EntitlementRead.Available -> {
                stateToPersist.copy(protectedRevision = currentEntitlement.state.protectedRevision) != currentEntitlement.state
            }
            else -> true
        }
        if (changes.isEmpty() && !hasCallerMarker && chargeCount == 0 && !entitlementContentChanged) {
            return@synchronized MutationResult(
                status = MutationStatus.DUPLICATE_IGNORED,
                snapshot = confirmedSnapshot ?: before,
                entitlement = currentEntitlement
            )
        }

        if (stateToPersist != null) {
            next[KEY_ENTITLEMENT] = entitlementStore.encryptState(stateToPersist)
            next[KEY_ENTITLEMENT_REVISION] = proposedRev.toString()
            next[KEY_INITIALIZED] = MARKER_TRUE
        }

        next[KEY_PROTECTED_REVISION] = proposedRev.toString()

        val guardOpIdHash = opIdHash ?: DeviceIdentity.sha256("internal-op-$proposedRev-${UUID.randomUUID()}")
        val guardOpFingerprint = opFingerprint ?: DeviceIdentity.sha256(computeStateFingerprint(changes))
        val expectedMarkers = if (hasCallerMarker) {
            existingMarkers[opIdHash!!] = opFingerprint!!
            next[KEY_OPERATION_MARKERS] = encodeOperationMarkers(existingMarkers)
            mapOf(opIdHash to opFingerprint)
        } else {
            emptyMap()
        }

        validateCompleteMap(next)
        commitWithGuardLocked(
            before = before,
            next = next,
            previousRev = previousRev,
            proposedRev = proposedRev,
            operationIdHash = guardOpIdHash,
            operationFingerprint = guardOpFingerprint,
            initializing = initializingEntitlement,
            expectsMarker = hasCallerMarker,
            expectedMarkers = expectedMarkers
        )

        recordProcessAnchorIfNeeded(reading, updatedEntitlementState?.lastSeenEpochMillis ?: reading.epochMillis)
        MutationResult(
            status = MutationStatus.COMMITTED,
            snapshot = next.toMap(),
            entitlement = resultingEntitlementRead
        )
    }

    /**
     * Executes an atomic batch mutation where every operation carries its own independent
     * idempotency marker (`sha256(operationId) -> sha256(payload)`).
     *
     * Semantics:
     * - Checks ALL operations against persisted markers and earlier items in the same batch before
     *   computing any mutation or charging quota.
     * - Any payload conflict raises [OperationIdConflictException] with zero writes and zero charges.
     * - Duplicates (persisted or intra-batch) are skipped; only truly new indices are passed to
     *   [changesBuilder], added to `KEY_OPERATION_MARKERS`, and charged (when [chargeable] is true).
     * - Reordered retries and single-member retries match their individual markers and never replay.
     * - If all items are duplicates, returns [MutationStatus.DUPLICATE_IGNORED] with zero mutation.
     * - Quota denial persists any updated time observation only, with zero ledger rows or new markers.
     */
    fun mutateWithOperations(
        operations: List<OperationRequest>,
        changesBuilder: (before: Map<String, *>, newIndices: List<Int>) -> Map<String, String?>,
        chargeable: Boolean,
        allowInitFreeIfEligible: Boolean = false,
        allowEmptyFreshInit: Boolean = false
    ): MutationResult = synchronized(lock) {
        require(operations.isNotEmpty()) { "operations must not be empty" }
        ensureOpenLocked()
        ensureNotQuarantinedLocked()

        val before = prefs.all.toMap()
        validateCompleteMap(before)

        val existingMarkers = parseOperationMarkers(before).toMutableMap()
        val seenInBatch = mutableMapOf<String, String>()
        val newMarkers = linkedMapOf<String, String>()
        val newIndices = mutableListOf<Int>()

        operations.forEachIndexed { index, op ->
            require(op.operationId.isNotBlank() && op.operationId.length <= MAX_OPERATION_ID_LENGTH) {
                "Invalid operation identifier"
            }
            val idHash = DeviceIdentity.sha256(op.operationId)
            val payloadHash = DeviceIdentity.sha256(op.payload)

            // Always check persisted markers first so conflicts cannot be masked by earlier duplicates.
            val persisted = existingMarkers[idHash]
            if (!checkOperationMarker(persisted, payloadHash)) {
                return@forEachIndexed
            }

            // Also deduplicate / conflict-check repeated operation IDs inside the same batch.
            val inBatch = seenInBatch[idHash]
            if (!checkOperationMarker(inBatch, payloadHash)) {
                return@forEachIndexed
            }

            seenInBatch[idHash] = payloadHash
            newMarkers[idHash] = payloadHash
            newIndices.add(index)
        }

        val currentEntitlement = readEntitlementFromMap(before)
        if (newIndices.isEmpty()) {
            return@synchronized MutationResult(
                status = MutationStatus.DUPLICATE_IGNORED,
                snapshot = confirmedSnapshot ?: before,
                entitlement = currentEntitlement
            )
        }

        val changes = changesBuilder(before, newIndices)
        if (changes.keys.any { it in RESERVED_CONTROL_KEYS }) {
            throw IllegalArgumentException("Callers may not directly write reserved control keys")
        }

        val previousRev = parseRevision(before, KEY_PROTECTED_REVISION)
        val proposedRev = Math.addExact(previousRev, 1L)
        val reading = clock.now()
        val effectiveAnchor = currentProcessAnchor(reading)

        val next = before.toMutableMap()
        changes.forEach { (key, value) ->
            if (value == null) next.remove(key) else next[key] = value
        }

        val chargeCount = if (chargeable) newIndices.size else 0
        var initializingEntitlement = false
        var updatedEntitlementState: EntitlementState? = null
        var resultingEntitlementRead: EntitlementRead = currentEntitlement

        if (chargeCount > 0) {
            val baseState = resolveStateForCharge(
                before = before,
                currentEntitlement = currentEntitlement,
                allowEmptyFreshInit = allowEmptyFreshInit
            )
            initializingEntitlement = currentEntitlement == EntitlementRead.Missing

            val chargeResult = QuotaPolicy.charge(
                state = baseState,
                reading = reading,
                count = chargeCount,
                processAnchor = effectiveAnchor
            )

            when (chargeResult) {
                is QuotaCharge.Denied -> {
                    if (chargeResult.requiresPersistence) {
                        persistObservationOnlyLocked(
                            before = before,
                            previousRev = previousRev,
                            proposedRev = proposedRev,
                            observedState = chargeResult.state,
                            initializing = initializingEntitlement,
                            reading = reading
                        )
                    }
                    throw TransactionQuotaExceededException()
                }
                is QuotaCharge.Allowed -> {
                    val nextState = chargeResult.state.copy(protectedRevision = proposedRev).validate()
                    updatedEntitlementState = nextState
                    resultingEntitlementRead = EntitlementRead.Available(nextState)
                }
            }
        } else {
            when (currentEntitlement) {
                is EntitlementRead.Available -> {
                    val observed = QuotaPolicy.observeTime(
                        state = currentEntitlement.state,
                        reading = reading,
                        processAnchor = effectiveAnchor
                    ) ?: currentEntitlement.state
                    val nextState = observed.copy(protectedRevision = proposedRev).validate()
                    updatedEntitlementState = nextState
                    resultingEntitlementRead = EntitlementRead.Available(nextState)
                }
                EntitlementRead.Missing -> {
                    if (
                        allowInitFreeIfEligible &&
                        !isRestoreContinuityUncertain(before) &&
                        hasEligibleInitEvidence(before, allowEmptyFreshInit)
                    ) {
                        val hash = deviceHashProvider()
                        if (hash != null && isHexSha256(hash)) {
                            val nextState = EntitlementState(
                                protectedRevision = proposedRev,
                                deviceHash = hash,
                                lastSeenEpochMillis = reading.epochMillis,
                                anchorEpochMillis = if (reading.bootIdentity != null) reading.epochMillis else null,
                                anchorElapsedRealtimeMillis = if (reading.bootIdentity != null) reading.elapsedRealtimeMillis else null,
                                bootIdentity = reading.bootIdentity
                            ).validate()
                            updatedEntitlementState = nextState
                            initializingEntitlement = true
                            resultingEntitlementRead = EntitlementRead.Available(nextState)
                        }
                    }
                }
                else -> Unit
            }
        }

        updatedEntitlementState?.let { stateToPersist ->
            next[KEY_ENTITLEMENT] = entitlementStore.encryptState(stateToPersist)
            next[KEY_ENTITLEMENT_REVISION] = proposedRev.toString()
            next[KEY_INITIALIZED] = MARKER_TRUE
        }

        next[KEY_PROTECTED_REVISION] = proposedRev.toString()
        existingMarkers.putAll(newMarkers)
        next[KEY_OPERATION_MARKERS] = encodeOperationMarkers(existingMarkers)

        val guardOpIdHash: String
        val guardOpFingerprint: String
        if (newMarkers.size == 1) {
            val single = newMarkers.entries.first()
            guardOpIdHash = single.key
            guardOpFingerprint = single.value
        } else {
            val canonicalBatch = newMarkers.toSortedMap().entries.joinToString(";") { "${it.key}:${it.value}" }
            guardOpIdHash = DeviceIdentity.sha256("batch-op-$proposedRev:$canonicalBatch")
            guardOpFingerprint = DeviceIdentity.sha256(canonicalBatch)
        }

        validateCompleteMap(next)
        commitWithGuardLocked(
            before = before,
            next = next,
            previousRev = previousRev,
            proposedRev = proposedRev,
            operationIdHash = guardOpIdHash,
            operationFingerprint = guardOpFingerprint,
            initializing = initializingEntitlement,
            expectsMarker = true,
            expectedMarkers = newMarkers.toMap()
        )

        recordProcessAnchorIfNeeded(reading, updatedEntitlementState?.lastSeenEpochMillis ?: reading.epochMillis)
        MutationResult(
            status = MutationStatus.COMMITTED,
            snapshot = next.toMap(),
            entitlement = resultingEntitlementRead
        )
    }

    /**
     * Explicit foreground trial activation boundary (called by Phase C only after explicit user consent).
     * Never invoked from startup, reads, background work, or setup.
     */
    fun activateTrialExplicitly(): TrialActivationResult = synchronized(lock) {
        ensureOpenLocked()
        ensureNotQuarantinedLocked()

        val before = prefs.all.toMap()
        validateCompleteMap(before)

        val currentRead = readEntitlementFromMap(before)
        val baseState = resolveStateForCharge(
            before = before,
            currentEntitlement = currentRead,
            allowEmptyFreshInit = false
        )
        val initializingEntitlement = currentRead == EntitlementRead.Missing
        val reading = clock.now()
        val effectiveAnchor = currentProcessAnchor(reading)

        val result = QuotaPolicy.startTrial(
            state = baseState,
            reading = reading,
            processAnchor = effectiveAnchor
        )
        when (result) {
            is TrialActivationResult.AlreadyActivated,
            TrialActivationResult.AlreadyPro,
            is TrialActivationResult.ClockInconsistent -> return@synchronized result
            is TrialActivationResult.Activated -> {
                val previousRev = parseRevision(before, KEY_PROTECTED_REVISION)
                val proposedRev = Math.addExact(previousRev, 1L)
                val nextState = result.state.copy(protectedRevision = proposedRev).validate()
                val next = before.toMutableMap()
                val markers = parseOperationMarkers(before).toMutableMap()
                val opIdHash = DeviceIdentity.sha256(TRIAL_ACTIVATION_OP_ID)
                val opFingerprint = DeviceIdentity.sha256("trial-activation-v1")
                if (!checkOperationMarker(markers[opIdHash], opFingerprint)) {
                    throw EntitlementUnavailableException(
                        EntitlementRead.MissingExpected,
                        "Trial activation marker present without valid persisted trial state"
                    )
                }
                markers[opIdHash] = opFingerprint
                next[KEY_ENTITLEMENT] = entitlementStore.encryptState(nextState)
                next[KEY_ENTITLEMENT_REVISION] = proposedRev.toString()
                next[KEY_INITIALIZED] = MARKER_TRUE
                next[KEY_PROTECTED_REVISION] = proposedRev.toString()
                next[KEY_OPERATION_MARKERS] = encodeOperationMarkers(markers)

                validateCompleteMap(next)
                commitWithGuardLocked(
                    before = before,
                    next = next,
                    previousRev = previousRev,
                    proposedRev = proposedRev,
                    operationIdHash = opIdHash,
                    operationFingerprint = opFingerprint,
                    initializing = initializingEntitlement,
                    expectsMarker = true
                )
                recordProcessAnchorIfNeeded(reading, nextState.lastSeenEpochMillis)
                TrialActivationResult.Activated(nextState)
            }
        }
    }

    /**
     * Marks historical financial restore when entitlement continuity cannot be established.
     * Prevents future writes from silently treating restored records as a brand-new trial/allowance.
     */
    fun markRestoreContinuityUncertain() = synchronized(lock) {
        ensureOpenLocked()
        ensureNotQuarantinedLocked()
        val before = prefs.all.toMap()
        validateCompleteMap(before)
        if (before[KEY_RESTORE_UNCERTAIN] == MARKER_TRUE) return@synchronized
        when (val read = readEntitlementFromMap(before)) {
            is EntitlementRead.Available -> return@synchronized
            EntitlementRead.Missing -> {
                val previousRev = parseRevision(before, KEY_PROTECTED_REVISION)
                val proposedRev = Math.addExact(previousRev, 1L)
                val next = before.toMutableMap()
                next[KEY_RESTORE_UNCERTAIN] = MARKER_TRUE
                next[KEY_PROTECTED_REVISION] = proposedRev.toString()
                val opIdHash = DeviceIdentity.sha256("restore-continuity-unknown-$proposedRev")
                val opFingerprint = DeviceIdentity.sha256("restore-continuity-unknown-v1")
                commitWithGuardLocked(
                    before = before,
                    next = next,
                    previousRev = previousRev,
                    proposedRev = proposedRev,
                    operationIdHash = opIdHash,
                    operationFingerprint = opFingerprint,
                    initializing = false,
                    expectsMarker = false
                )
            }
            else -> throw EntitlementUnavailableException(read)
        }
    }

    private fun enforceEntitlementAvailableForCreation(
        before: Map<String, *>,
        currentEntitlement: EntitlementRead,
        allowInitFreeIfEligible: Boolean,
        allowEmptyFreshInit: Boolean
    ) {
        when (currentEntitlement) {
            is EntitlementRead.Available -> Unit
            EntitlementRead.Missing -> {
                if (isRestoreContinuityUncertain(before)) {
                    throw EntitlementUnavailableException(
                        EntitlementRead.MissingExpected,
                        "Entitlement continuity unavailable after historical restore"
                    )
                }
                if (!allowInitFreeIfEligible || !hasEligibleInitEvidence(before, allowEmptyFreshInit)) {
                    throw EntitlementUnavailableException(
                        EntitlementRead.Missing,
                        "Insufficient evidence to create new entity while entitlement is uninitialized"
                    )
                }
            }
            else -> throw EntitlementUnavailableException(
                currentEntitlement,
                "Creating new accounts or budgets is blocked while entitlement is unavailable"
            )
        }
    }

    private fun resolveStateForCharge(
        before: Map<String, *>,
        currentEntitlement: EntitlementRead,
        allowEmptyFreshInit: Boolean
    ): EntitlementState = when (currentEntitlement) {
        is EntitlementRead.Available -> currentEntitlement.state
        EntitlementRead.Missing -> {
            if (isRestoreContinuityUncertain(before)) {
                throw EntitlementUnavailableException(
                    EntitlementRead.MissingExpected,
                    "Entitlement continuity unavailable after historical restore"
                )
            }
            if (!hasEligibleInitEvidence(before, allowEmptyFreshInit)) {
                throw EntitlementUnavailableException(
                    EntitlementRead.Missing,
                    "Insufficient evidence to initialize Free entitlement"
                )
            }
            val hash = deviceHashProvider()
                ?: throw EntitlementUnavailableException(
                    EntitlementRead.TemporaryStorageError("Device identity unavailable")
                )
            if (!isHexSha256(hash)) {
                throw EntitlementUnavailableException(
                    EntitlementRead.Invalid("Invalid device identity digest")
                )
            }
            EntitlementState(deviceHash = hash).validate()
        }
        else -> throw EntitlementUnavailableException(currentEntitlement)
    }

    private fun persistObservationOnlyLocked(
        before: Map<String, *>,
        previousRev: Long,
        proposedRev: Long,
        observedState: EntitlementState,
        initializing: Boolean,
        reading: ClockReading
    ) {
        val next = before.toMutableMap()
        val updated = observedState.copy(protectedRevision = proposedRev).validate()
        next[KEY_ENTITLEMENT] = entitlementStore.encryptState(updated)
        next[KEY_ENTITLEMENT_REVISION] = proposedRev.toString()
        next[KEY_INITIALIZED] = MARKER_TRUE
        next[KEY_PROTECTED_REVISION] = proposedRev.toString()

        val opIdHash = DeviceIdentity.sha256("time-observation-$proposedRev")
        val opFingerprint = DeviceIdentity.sha256("obs:${updated.lastSeenEpochMillis}:${updated.observedExpiry}")
        val markers = parseOperationMarkers(before).toMutableMap()
        markers[opIdHash] = opFingerprint
        next[KEY_OPERATION_MARKERS] = encodeOperationMarkers(markers)

        validateCompleteMap(next)
        commitWithGuardLocked(
            before = before,
            next = next,
            previousRev = previousRev,
            proposedRev = proposedRev,
            operationIdHash = opIdHash,
            operationFingerprint = opFingerprint,
            initializing = initializing,
            expectsMarker = true
        )
        recordProcessAnchorIfNeeded(reading, updated.lastSeenEpochMillis)
    }

    private fun commitWithGuardLocked(
        before: Map<String, *>,
        next: Map<String, *>,
        previousRev: Long,
        proposedRev: Long,
        operationIdHash: String,
        operationFingerprint: String,
        initializing: Boolean,
        expectsMarker: Boolean,
        expectedMarkers: Map<String, String> = emptyMap()
    ) {
        val beforeHash = computeStateFingerprint(before)
        val afterHash = computeStateFingerprint(next)
        val guard = CommitGuardRecord(
            version = COMMIT_GUARD_VERSION,
            operationIdHash = operationIdHash,
            operationFingerprint = operationFingerprint,
            previousRevision = previousRev,
            proposedRevision = proposedRev,
            beforeFingerprint = beforeHash,
            afterFingerprint = afterHash,
            initializing = initializing,
            expectsMarker = expectsMarker,
            expectedMarkers = expectedMarkers
        )

        try {
            guardStorage.writeGuardDurable(guard.encodeEnvelope())
        } catch (e: Exception) {
            enterQuarantine("Guard write failed: ${e.message}")
            throw StorageQuarantinedException("Commit guard persistence failed", e)
        }

        val editor = prefs.edit()
        (before.keys + next.keys).forEach { key ->
            val oldVal = before[key]
            val newVal = next[key]
            if (oldVal != newVal) {
                if (newVal == null) {
                    editor.remove(key)
                } else {
                    editor.putString(key, newVal as String)
                }
            }
        }

        val committed = try {
            commitEditor(editor)
        } catch (e: Exception) {
            enterQuarantine("Preferences commit threw: ${e.message}")
            throw StorageQuarantinedException("Uncertain preferences commit", e)
        }
        if (!committed) {
            enterQuarantine("Preferences commit returned false")
            throw StorageQuarantinedException("Uncertain preferences commit")
        }

        try {
            guardStorage.deleteGuardIdempotent()
        } catch (e: Exception) {
            enterQuarantine("Guard cleanup failed: ${e.message}")
            throw StorageQuarantinedException("Guard cleanup failed after commit", e)
        }

        confirmedSnapshot = next.toMap()
    }

    private fun ensureOpenLocked() {
        val currentToken = ProcessIdentity.currentToken
        if (openedProcessToken == currentToken) return
        openedProcessToken = currentToken
        quarantined = false
        quarantineReason = null
        confirmedSnapshot = null

        try {
            // Leftover temp artifact is ambiguous per FINAL spec §6.
            if (guardStorage.hasTempArtifact()) {
                enterQuarantine("Leftover commit guard temp file detected")
                return
            }

            val loaded = prefs.all.toMap()
            // Android may return an empty map for unreadable XML. Existing backing/.bak files with
            // an empty map are ambiguous and must never be treated as a fresh installation.
            if (loaded.isEmpty() && (backingXml.exists() || backupXml.exists())) {
                enterQuarantine("Empty preferences map with existing backing file")
                return
            }

            validateCompleteMap(loaded)

            var pendingGuardCleanup = false
            if (guardStorage.hasGuard()) {
                val guard = CommitGuardRecord.decodeEnvelope(guardStorage.readGuard())
                val currentHash = computeStateFingerprint(loaded)
                val currentRev = parseRevision(loaded, KEY_PROTECTED_REVISION)
                val decision = resolveRecoveryDecision(currentHash, currentRev, guard)
                if (decision == RecoveryDecision.AMBIGUOUS) {
                    enterQuarantine("Commit guard matches neither before-state nor after-state")
                    return
                }
                if (decision == RecoveryDecision.AFTER) {
                    val markers = parseOperationMarkers(loaded)
                    val requiredMarkers = guard.effectiveExpectedMarkers()
                    if (requiredMarkers.isNotEmpty()) {
                        for ((idHash, expectedFingerprint) in requiredMarkers) {
                            if (markers[idHash] != expectedFingerprint) {
                                enterQuarantine("Expected operation marker missing or mismatched during guard recovery")
                                return
                            }
                        }
                    } else if (markers.containsKey(guard.operationIdHash) && markers[guard.operationIdHash] != guard.operationFingerprint) {
                        enterQuarantine("Operation marker conflict during guard recovery")
                        return
                    }
                    if (guard.initializing) {
                        if (!loaded.containsKey(KEY_ENTITLEMENT) || loaded[KEY_INITIALIZED] != MARKER_TRUE) {
                            enterQuarantine("Initializing guard AFTER state missing entitlement or init marker")
                            return
                        }
                    }
                }
                // Defer guard deletion until ALL validations (including entitlement decryption and
                // revision consistency) pass so recovery evidence is never destroyed prematurely.
                pendingGuardCleanup = true
            }

            // Validate entitlement decryption, classification, and revision consistency BEFORE any guard deletion.
            if (loaded.containsKey(KEY_ENTITLEMENT)) {
                when (val ent = readEntitlementFromMap(loaded)) {
                    is EntitlementRead.Available -> {
                        val protectedRev = parseRevision(loaded, KEY_PROTECTED_REVISION)
                        val entRev = parseRevision(loaded, KEY_ENTITLEMENT_REVISION)
                        if (ent.state.protectedRevision != entRev || entRev > protectedRev) {
                            enterQuarantine("Entitlement revision mismatch against protected revision")
                            return
                        }
                    }
                    else -> {
                        // When a surviving guard is present, entitlement must be validated before cleanup;
                        // quarantine without deleting the guard so recovery evidence is preserved.
                        if (pendingGuardCleanup) {
                            enterQuarantine("Cannot validate entitlement during guard recovery: $ent")
                            return
                        }
                        // Without a surviving guard, keep financial history readable and safe non-creating
                        // edits/deletes permitted without overwriting ciphertext (FINAL spec §4).
                    }
                }
            }

            // Only delete the surviving guard after every required validation succeeded.
            if (pendingGuardCleanup) {
                guardStorage.deleteGuardIdempotent()
            }

            // Capture read-only snapshot ONLY after every validation check passes.
            confirmedSnapshot = loaded
        } catch (e: Exception) {
            enterQuarantine("Cold-start validation failed: ${e.message}")
        }
    }

    private fun enterQuarantine(reason: String) {
        quarantined = true
        quarantineReason = reason
    }

    private fun ensureNotQuarantinedLocked() {
        if (quarantined) {
            throw StorageQuarantinedException(
                quarantineReason ?: "Protected storage is quarantined pending cold-process recovery"
            )
        }
    }

    private fun readEntitlementFromMap(values: Map<String, *>): EntitlementRead {
        val raw = values[KEY_ENTITLEMENT]
        if (raw == null) {
            return if (values[KEY_INITIALIZED] == MARKER_TRUE) {
                EntitlementRead.MissingExpected
            } else {
                EntitlementRead.Missing
            }
        }
        if (raw !is String) {
            return EntitlementRead.Invalid("Entitlement value is not a String")
        }
        return entitlementStore.readEnvelope(raw, deviceHashProvider())
    }

    private fun hasEligibleInitEvidence(before: Map<String, *>, allowEmptyFreshInit: Boolean): Boolean {
        val hasLegacyData = FINANCIAL_KEYS.any { before.containsKey(it) }
        if (hasLegacyData) return true
        return allowEmptyFreshInit &&
            before.isEmpty() &&
            !backingXml.exists() &&
            !backupXml.exists() &&
            !guardStorage.hasGuard() &&
            !guardStorage.hasTempArtifact()
    }

    private fun isRestoreContinuityUncertain(values: Map<String, *>): Boolean =
        values[KEY_RESTORE_UNCERTAIN] == MARKER_TRUE

    private fun currentProcessAnchor(reading: ClockReading): MonotonicAnchor? {
        if (reading.bootIdentity != null) return null
        val anchor = processAnchor ?: return null
        return if (anchor.processToken == ProcessIdentity.currentToken) anchor else null
    }

    private fun recordProcessAnchorIfNeeded(reading: ClockReading, effectiveEpochMillis: Long) {
        if (reading.bootIdentity != null) {
            processAnchor = null
            return
        }
        val existing = processAnchor
        if (
            existing == null ||
            existing.processToken != ProcessIdentity.currentToken ||
            (effectiveEpochMillis >= existing.epochMillis && reading.elapsedRealtimeMillis >= existing.elapsedRealtimeMillis)
        ) {
            processAnchor = MonotonicAnchor(
                processToken = ProcessIdentity.currentToken,
                epochMillis = effectiveEpochMillis,
                elapsedRealtimeMillis = reading.elapsedRealtimeMillis
            )
        }
    }

    private fun validateCompleteMap(values: Map<String, *>) {
        // Every value in finora_guest_local_store must be a String.
        for ((key, value) in values) {
            require(value is String) { "Unexpected non-String preference value for key '$key'" }
        }
        validateFinancialKeys(values)
        parseRevision(values, KEY_PROTECTED_REVISION)
        if (values.containsKey(KEY_ENTITLEMENT_REVISION)) {
            val entRev = parseRevision(values, KEY_ENTITLEMENT_REVISION)
            val protectedRev = parseRevision(values, KEY_PROTECTED_REVISION)
            require(entRev <= protectedRev) { "entitlementRevision exceeds protectedRevision" }
        }
        if (values.containsKey(KEY_INITIALIZED)) {
            require(values[KEY_INITIALIZED] == MARKER_TRUE) { "Malformed initialization marker" }
        }
        if (values.containsKey(KEY_RESTORE_UNCERTAIN)) {
            require(values[KEY_RESTORE_UNCERTAIN] == MARKER_TRUE) { "Malformed restore continuity marker" }
        }
        parseOperationMarkers(values)
    }

    private fun validateFinancialKeys(values: Map<String, *>) {
        val profileRaw = values[KEY_PROFILE]
        if (profileRaw != null) {
            JSONObject(profileRaw as String)
        }
        for (arrayKey in listOf(KEY_ACCOUNTS, KEY_TRANSACTIONS, KEY_BUDGETS)) {
            val raw = values[arrayKey] ?: continue
            val arr = JSONArray(raw as String)
            val ids = mutableSetOf<String>()
            for (i in 0 until arr.length()) {
                val item = arr.getJSONObject(i)
                val id = item.get("id") as? String
                    ?: throw IllegalArgumentException("Missing string 'id' in $arrayKey[$i]")
                require(id.isNotBlank()) { "Blank 'id' in $arrayKey[$i]" }
                require(ids.add(id)) { "Duplicate id '$id' in $arrayKey" }
            }
        }
    }

    private fun parseRevision(values: Map<String, *>, key: String): Long {
        val raw = values[key] ?: return 0L
        val str = raw as? String ?: throw IllegalArgumentException("Revision '$key' must be a String")
        val value = str.toLongOrNull() ?: throw IllegalArgumentException("Revision '$key' is not a valid Long")
        require(value >= 0L) { "Revision '$key' must be non-negative" }
        return value
    }

    private fun parseOperationMarkers(values: Map<String, *>): Map<String, String> {
        val raw = values[KEY_OPERATION_MARKERS] ?: return emptyMap()
        val json = JSONObject(raw as String)
        val result = mutableMapOf<String, String>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.get(key) as? String
                ?: throw IllegalArgumentException("Invalid operation marker value")
            require(isHexSha256(key) && isHexSha256(value)) { "Invalid operation marker digest" }
            result[key] = value
        }
        return result
    }

    private fun encodeOperationMarkers(markers: Map<String, String>): String {
        val obj = JSONObject()
        markers.toSortedMap().forEach { (key, value) -> obj.put(key, value) }
        return obj.toString()
    }

    companion object {
        const val PREFS_NAME = EntitlementStore.LEDGER_PREFERENCES
        const val KEY_PROFILE = "guest_profile"
        const val KEY_ACCOUNTS = "guest_accounts"
        const val KEY_TRANSACTIONS = "guest_transactions"
        const val KEY_BUDGETS = "guest_budgets"

        const val KEY_ENTITLEMENT = EntitlementStore.ENTITLEMENT_KEY
        const val KEY_INITIALIZED = "finora_entitlement_initialized_v1"
        const val KEY_PROTECTED_REVISION = "finora_protected_revision_v1"
        const val KEY_ENTITLEMENT_REVISION = "finora_entitlement_revision_v1"
        const val KEY_OPERATION_MARKERS = "finora_ledger_operation_markers_v1"
        const val KEY_RESTORE_UNCERTAIN = "finora_restore_continuity_unknown_v1"

        private const val MARKER_TRUE = "1"
        private const val TRIAL_ACTIVATION_OP_ID = "trial-activation-v1"
        private const val MAX_OPERATION_ID_LENGTH = 256

        private val FINANCIAL_KEYS = setOf(KEY_PROFILE, KEY_ACCOUNTS, KEY_TRANSACTIONS, KEY_BUDGETS)
        private val RESERVED_CONTROL_KEYS = setOf(
            KEY_ENTITLEMENT,
            KEY_INITIALIZED,
            KEY_PROTECTED_REVISION,
            KEY_ENTITLEMENT_REVISION,
            KEY_OPERATION_MARKERS,
            KEY_RESTORE_UNCERTAIN
        )

        @Volatile
        private var instance: ProtectedStorageCoordinator? = null

        fun getInstance(context: Context): ProtectedStorageCoordinator {
            return instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }
        }

        /** Read-only presence check safe for startup/update checks without bypassing the coordinator. */
        fun hasStoredData(context: Context): Boolean = getInstance(context).hasStoredData()

        private fun create(appContext: Context): ProtectedStorageCoordinator {
            val prefsDir = File(appContext.applicationInfo.dataDir, "shared_prefs")
            return ProtectedStorageCoordinator(
                prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
                backingXml = File(prefsDir, "$PREFS_NAME.xml"),
                backupXml = File(prefsDir, "$PREFS_NAME.xml.bak"),
                guardStorage = AndroidGuardStorage(appContext.noBackupFilesDir),
                entitlementStore = EntitlementStore(),
                clock = AndroidEntitlementClock(appContext),
                deviceHashProvider = { DeviceIdentity.readHash(appContext) }
            )
        }
    }
}
