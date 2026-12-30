package com.example.entitlement

import android.content.Context
import com.example.data.EntitlementUnavailableException
import com.example.data.ProtectedStorageCoordinator
import com.example.data.StorageQuarantinedException
import com.example.update.AppUpdateManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

/**
 * Non-entitlement user choice recorded during a foreground session.
 * Never grants or revokes trial eligibility (persistent intro journaling belongs to Phase F).
 */
enum class ForegroundChoice {
    CONTINUE_WITH_FREE,
    DISMISSED
}

/**
 * Read-only foreground view of entitlement state derived from [ProtectedStorageCoordinator]
 * and [QuotaPolicy]. Never fabricates credits, trial timestamps, or ownership.
 */
sealed interface ForegroundEntitlementStatus {
    data class Ready(
        val entitlement: EntitlementState,
        val presentation: QuotaPresentation
    ) : ForegroundEntitlementStatus

    data class Uninitialized(
        val eligibleForFreshFreeInit: Boolean
    ) : ForegroundEntitlementStatus

    data class Unavailable(
        val read: EntitlementRead
    ) : ForegroundEntitlementStatus
}

/** Explicit result of a foreground trial-activation attempt. */
sealed interface TrialActivationOutcome {
    data class Activated(val state: EntitlementState) : TrialActivationOutcome
    data class AlreadyActivated(val state: EntitlementState) : TrialActivationOutcome
    data object AlreadyPro : TrialActivationOutcome
    data class ClockInconsistent(
        val wallEpochMillis: Long,
        val lastSeenEpochMillis: Long
    ) : TrialActivationOutcome
    data object NotConfirmed : TrialActivationOutcome
    data class BlockedUnavailable(val read: EntitlementRead) : TrialActivationOutcome
    data class StorageQuarantined(val reason: String?) : TrialActivationOutcome
    data class Failed(val cause: Throwable) : TrialActivationOutcome
}

data class ForegroundSessionSnapshot(
    val installEvidence: AppUpdateManager.InstallEvidence?,
    val status: ForegroundEntitlementStatus,
    val lastUserChoice: ForegroundChoice? = null,
    val isQuarantined: Boolean = false
)

/**
 * Narrow boundary delegating entitlement reads and explicit trial activation strictly through
 * [ProtectedStorageCoordinator] (never bypassing the shared write boundary or quarantine).
 */
internal interface EntitlementGateway {
    val isQuarantined: Boolean
    fun readEntitlement(): EntitlementRead
    fun activateTrialExplicitly(): TrialActivationResult
}

internal class CoordinatorEntitlementGateway(
    private val coordinator: ProtectedStorageCoordinator
) : EntitlementGateway {
    override val isQuarantined: Boolean
        get() = coordinator.isQuarantined

    override fun readEntitlement(): EntitlementRead = coordinator.readEntitlement()

    override fun activateTrialExplicitly(): TrialActivationResult =
        coordinator.activateTrialExplicitly()
}

/**
 * Lifecycle-safe, idempotent foreground activation coordinator (FINAL spec §§3, 4, 5, 7).
 *
 * Guarantees:
 * - Free tier is available immediately without activating a trial.
 * - Trial activation runs ONLY via [acceptTrialExplicitly] with `userConfirmed = true`.
 * - Prior-install evidence is captured once before first-run preference or initialization writes;
 *   calling [refreshStatus] before capture never latches synthetic evidence.
 * - Expensive storage/Keystore work runs on [ioDispatcher] for async foreground refresh and
 *   explicit activation; stale refreshes cannot overwrite newer committed activation results.
 * - Repeated foreground events, Activity recreation, recomposition, Free choice, and dismissal
 *   never activate a trial or alter quota counters/eligibility.
 * - Unavailable or quarantined storage fails closed without inventing or overwriting state.
 */
internal class ForegroundActivationCoordinator internal constructor(
    private val gateway: EntitlementGateway,
    private val clock: EntitlementClock,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) {
    private val stateLock = Any()
    private val activationMutex = Mutex()

    private var capturedEvidence: AppUpdateManager.InstallEvidence? = null
    private var lastUserChoice: ForegroundChoice? = null
    private var stateEpoch: Long = 0L       // Authoritative activation/commit generation.
    private var latestRefreshSeq: Long = 0L // Foreground refresh generation (separate from stateEpoch).

    private val _sessionState = MutableStateFlow<ForegroundSessionSnapshot?>(null)
    val sessionState: StateFlow<ForegroundSessionSnapshot?> = _sessionState.asStateFlow()

    /**
     * Captures prior-install evidence for the process before any first-run preference writes.
     *
     * Rules (synchronized under [stateLock]):
     * - Definite (`!isUncertain`) captured evidence is immutable for the process lifetime.
     * - Transient uncertain (`isUncertain`) evidence may be replaced by later definite evidence,
     *   but never replaces definite evidence and is never overwritten by another uncertain result.
     */
    fun captureInstallEvidenceOnce(
        provider: () -> AppUpdateManager.InstallEvidence
    ): AppUpdateManager.InstallEvidence {
        synchronized(stateLock) {
            val existing = capturedEvidence
            if (existing != null && !existing.isUncertain) {
                return existing
            }
        }
        val candidate = provider()
        return synchronized(stateLock) {
            mergeEvidenceLocked(candidate) ?: candidate
        }
    }

    /**
     * Lifecycle-safe foreground resume executed on [ioDispatcher].
     * Supersedes any older in-flight foreground refresh via [latestRefreshSeq] and checks
     * coroutine cancellation before publishing. Never activates a trial or suppresses committed
     * explicit trial activation publication.
     */
    suspend fun onForegroundResumedAsync(
        installEvidence: AppUpdateManager.InstallEvidence
    ): ForegroundSessionSnapshot = withContext(ioDispatcher) {
        val refreshSeq = synchronized(stateLock) { ++latestRefreshSeq }
        val evidence = synchronized(stateLock) { mergeEvidenceLocked(installEvidence) }
        refreshSnapshot(
            evidence = evidence,
            refreshSeq = refreshSeq,
            isCancelled = { !coroutineContext.isActive }
        )
    }

    /**
     * Handles foreground resume events strictly read-only on the caller's thread.
     * Prefer [onForegroundResumedAsync] from UI/lifecycle callbacks to avoid main-thread I/O.
     */
    fun onForegroundResumed(
        installEvidence: AppUpdateManager.InstallEvidence
    ): ForegroundSessionSnapshot {
        val refreshSeq = synchronized(stateLock) { ++latestRefreshSeq }
        val evidence = synchronized(stateLock) { mergeEvidenceLocked(installEvidence) }
        return refreshSnapshot(evidence = evidence, refreshSeq = refreshSeq)
    }

    /**
     * Refreshes read-only entitlement presentation on [ioDispatcher].
     * Supersedes older foreground refreshes via [latestRefreshSeq], checks cancellation before
     * publishing, and never latches synthetic [AppUpdateManager.InstallEvidence].
     */
    suspend fun refreshStatusAsync(
        installEvidence: AppUpdateManager.InstallEvidence? = null
    ): ForegroundSessionSnapshot = withContext(ioDispatcher) {
        val refreshSeq = synchronized(stateLock) { ++latestRefreshSeq }
        val evidence = synchronized(stateLock) { mergeEvidenceLocked(installEvidence) }
        refreshSnapshot(
            evidence = evidence,
            refreshSeq = refreshSeq,
            isCancelled = { !coroutineContext.isActive }
        )
    }

    /**
     * Refreshes the read-only entitlement presentation using the same [QuotaPolicy] and
     * [EntitlementClock] rules as enforcement. Never writes synthetic evidence to `capturedEvidence`.
     */
    fun refreshStatus(
        installEvidence: AppUpdateManager.InstallEvidence? = null
    ): ForegroundSessionSnapshot {
        val refreshSeq = synchronized(stateLock) { ++latestRefreshSeq }
        val evidence = synchronized(stateLock) { mergeEvidenceLocked(installEvidence) }
        return refreshSnapshot(evidence = evidence, refreshSeq = refreshSeq)
    }

    /**
     * Records the user's explicit choice to continue on Free.
     * Never activates a trial and never consumes trial eligibility or quota credits.
     */
    fun continueWithFree(): ForegroundSessionSnapshot? = recordUserChoice(ForegroundChoice.CONTINUE_WITH_FREE)

    /**
     * Records dismissal of a trial offer.
     * Never activates a trial and never consumes trial eligibility or quota credits.
     */
    fun dismissTrialOffer(): ForegroundSessionSnapshot? = recordUserChoice(ForegroundChoice.DISMISSED)

    /**
     * Explicitly activates the 7-day trial (`604_800_000L` ms) ONLY when [userConfirmed] is true.
     * Runs storage/Keystore I/O internally on [ioDispatcher], serialized via [activationMutex],
     * and backed by [ProtectedStorageCoordinator.activateTrialExplicitly] so repeated calls,
     * double-taps, and process recreations remain strictly idempotent.
     */
    suspend fun acceptTrialExplicitly(userConfirmed: Boolean): TrialActivationOutcome {
        if (!userConfirmed) return TrialActivationOutcome.NotConfirmed

        return withContext(ioDispatcher) {
            activationMutex.withLock {
                if (gateway.isQuarantined) {
                    refreshSnapshot(currentCapturedEvidence())
                    return@withLock TrialActivationOutcome.StorageQuarantined(
                        reason = "Protected storage is quarantined pending cold-process recovery"
                    )
                }

                val currentRead = try {
                    gateway.readEntitlement()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    return@withLock TrialActivationOutcome.Failed(e)
                }

                when (currentRead) {
                    is EntitlementRead.Available,
                    EntitlementRead.Missing -> Unit
                    is EntitlementRead.UncertainCommit -> {
                        refreshSnapshot(currentCapturedEvidence())
                        return@withLock TrialActivationOutcome.StorageQuarantined(currentRead.reason)
                    }
                    else -> {
                        refreshSnapshot(currentCapturedEvidence())
                        return@withLock TrialActivationOutcome.BlockedUnavailable(currentRead)
                    }
                }

                val result = try {
                    gateway.activateTrialExplicitly()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: StorageQuarantinedException) {
                    refreshSnapshot(currentCapturedEvidence())
                    return@withLock TrialActivationOutcome.StorageQuarantined(e.message)
                } catch (e: EntitlementUnavailableException) {
                    refreshSnapshot(currentCapturedEvidence())
                    return@withLock TrialActivationOutcome.BlockedUnavailable(e.state)
                } catch (e: Exception) {
                    return@withLock TrialActivationOutcome.Failed(e)
                }

                when (result) {
                    is TrialActivationResult.Activated -> {
                        publishResolvedState(result.state)
                        TrialActivationOutcome.Activated(result.state)
                    }
                    is TrialActivationResult.AlreadyActivated -> {
                        publishResolvedState(result.state)
                        TrialActivationOutcome.AlreadyActivated(result.state)
                    }
                    TrialActivationResult.AlreadyPro -> {
                        publishEpochBumpRefresh()
                        TrialActivationOutcome.AlreadyPro
                    }
                    is TrialActivationResult.ClockInconsistent -> {
                        refreshSnapshot(currentCapturedEvidence())
                        TrialActivationOutcome.ClockInconsistent(
                            wallEpochMillis = result.wallEpochMillis,
                            lastSeenEpochMillis = result.lastSeenEpochMillis
                        )
                    }
                }
            }
        }
    }

    internal fun isEligibleForFreshFreeInit(evidence: AppUpdateManager.InstallEvidence): Boolean =
        evidence.isFreshInstall && !evidence.isUpgrade && !evidence.hadPriorInstall && !evidence.isUncertain

    private fun mergeEvidenceLocked(
        candidate: AppUpdateManager.InstallEvidence?
    ): AppUpdateManager.InstallEvidence? {
        val existing = capturedEvidence
        return when {
            existing != null && !existing.isUncertain -> existing
            candidate == null -> existing
            existing != null && candidate.isUncertain -> existing
            else -> candidate.also { capturedEvidence = it }
        }
    }

    private fun currentCapturedEvidence(): AppUpdateManager.InstallEvidence? =
        synchronized(stateLock) { capturedEvidence }

    private fun recordUserChoice(choice: ForegroundChoice): ForegroundSessionSnapshot? =
        synchronized(stateLock) {
            lastUserChoice = choice
            val current = _sessionState.value ?: return@synchronized null
            val updated = current.copy(lastUserChoice = choice)
            _sessionState.value = updated
            updated
        }

    private fun refreshSnapshot(
        evidence: AppUpdateManager.InstallEvidence?,
        refreshSeq: Long? = null,
        isCancelled: () -> Boolean = { false }
    ): ForegroundSessionSnapshot {
        val (mySeq, observedEpoch) = synchronized(stateLock) {
            val seq = refreshSeq ?: ++latestRefreshSeq
            seq to stateEpoch
        }
        val quarantined = gateway.isQuarantined
        val status = if (quarantined) {
            val read = try {
                gateway.readEntitlement()
            } catch (ce: CancellationException) {
                throw ce
            } catch (_: Exception) {
                EntitlementRead.UncertainCommit("Protected storage is quarantined")
            }
            ForegroundEntitlementStatus.Unavailable(read)
        } else {
            evaluateStatus(evidence)
        }

        return synchronized(stateLock) {
            val existing = _sessionState.value
            val resolvedEvidence = capturedEvidence ?: evidence
            val candidate = ForegroundSessionSnapshot(
                installEvidence = resolvedEvidence,
                status = status,
                lastUserChoice = lastUserChoice,
                isQuarantined = quarantined || (status is ForegroundEntitlementStatus.Unavailable && status.read is EntitlementRead.UncertainCommit)
            )
            // Atomically drop stale/superseded/cancelled refresh results:
            // - cancelled coroutine must never publish;
            // - superseded foreground refresh (mySeq != latestRefreshSeq) must never publish;
            // - older activation epoch (stateEpoch != observedEpoch) must never overwrite newer commit.
            if (isCancelled() || mySeq != latestRefreshSeq || (stateEpoch != observedEpoch && existing != null)) {
                return@synchronized existing ?: candidate
            }
            // Coalesce identical foreground snapshots to avoid redundant emissions.
            if (existing == candidate) {
                existing
            } else {
                _sessionState.value = candidate
                candidate
            }
        }
    }

    private fun publishEpochBumpRefresh() {
        val evidence = currentCapturedEvidence()
        val status = evaluateStatus(evidence)
        val quarantined = gateway.isQuarantined
        synchronized(stateLock) {
            stateEpoch++
            _sessionState.value = ForegroundSessionSnapshot(
                installEvidence = capturedEvidence ?: evidence,
                status = status,
                lastUserChoice = lastUserChoice,
                isQuarantined = quarantined
            )
        }
    }

    private fun evaluateStatus(evidence: AppUpdateManager.InstallEvidence?): ForegroundEntitlementStatus {
        val read = try {
            gateway.readEntitlement()
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            return ForegroundEntitlementStatus.Unavailable(
                EntitlementRead.TemporaryStorageError(e.message ?: "Entitlement read error")
            )
        }
        return when (read) {
            is EntitlementRead.Available -> {
                val presentation = try {
                    QuotaPolicy.presentation(
                        state = read.state,
                        reading = clock.now(),
                        processAnchor = null
                    )
                } catch (ce: CancellationException) {
                    throw ce
                } catch (e: Exception) {
                    return ForegroundEntitlementStatus.Unavailable(
                        EntitlementRead.TemporaryStorageError(e.message ?: "Clock evaluation error")
                    )
                }
                ForegroundEntitlementStatus.Ready(
                    entitlement = read.state,
                    presentation = presentation
                )
            }
            EntitlementRead.Missing -> {
                ForegroundEntitlementStatus.Uninitialized(
                    eligibleForFreshFreeInit = evidence != null && isEligibleForFreshFreeInit(evidence)
                )
            }
            else -> ForegroundEntitlementStatus.Unavailable(read)
        }
    }

    private fun publishResolvedState(state: EntitlementState) {
        val status = try {
            ForegroundEntitlementStatus.Ready(
                entitlement = state,
                presentation = QuotaPolicy.presentation(
                    state = state,
                    reading = clock.now(),
                    processAnchor = null
                )
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            ForegroundEntitlementStatus.Unavailable(
                EntitlementRead.TemporaryStorageError(e.message ?: "Clock evaluation error")
            )
        }
        synchronized(stateLock) {
            stateEpoch++
            _sessionState.value = ForegroundSessionSnapshot(
                installEvidence = capturedEvidence,
                status = status,
                lastUserChoice = lastUserChoice,
                isQuarantined = gateway.isQuarantined
            )
        }
    }

    companion object {
        @Volatile
        private var instance: ForegroundActivationCoordinator? = null

        fun getInstance(context: Context): ForegroundActivationCoordinator {
            return instance ?: synchronized(this) {
                instance ?: create(context.applicationContext).also { instance = it }
            }
        }

        private fun create(appContext: Context): ForegroundActivationCoordinator =
            ForegroundActivationCoordinator(
                gateway = CoordinatorEntitlementGateway(
                    ProtectedStorageCoordinator.getInstance(appContext)
                ),
                clock = AndroidEntitlementClock(appContext)
            )
    }
}
