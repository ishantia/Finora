package com.example.entitlement

import com.example.util.PersianCalendarUtils

/**
 * Pure quota and offline time calculations per FINAL specification §7.
 * No storage writes, Keystore calls, automatic trial activation, or hidden clock reads.
 */
object QuotaPolicy {
    /**
     * Tolerance for minor wall-clock jitter during explicit trial acceptance.
     * Larger rollbacks relative to `lastSeenEpochMillis` return [TrialActivationResult.ClockInconsistent].
     *
     * Approved product decision: 5 minutes (`300_000L` ms). Applies exclusively to explicit trial
     * activation in [startTrial] before a trial has started; it never backdates acceptance, extends
     * an active trial, prevents expiration, or weakens ongoing clock rollback protection.
     */
    internal const val MAX_CLOCK_ROLLBACK_TOLERANCE_MILLIS = 5L * 60L * 1000L

    /**
     * Evaluates effective accepted time using wall time, high-water mark, and (when valid for the
     * same boot) monotonic elapsed time. Never compares elapsedRealtime directly with epoch time.
     *
     * A [processAnchor] is honored ONLY when its [MonotonicAnchor.processToken] matches
     * [ProcessIdentity.currentToken] and elapsed time has not moved backward. Stale anchors from
     * a previous process are ignored. Production callers cannot override the expected process token.
     */
    fun evaluateTime(
        state: EntitlementState,
        reading: ClockReading,
        processAnchor: MonotonicAnchor? = null,
        monthKeyForEpoch: (Long) -> String = PersianCalendarUtils::currentYearMonthKey
    ): TimeEvaluation = evaluateTimeWithProcessToken(
        state = state,
        reading = reading,
        processAnchor = processAnchor,
        expectedProcessToken = ProcessIdentity.currentToken,
        monthKeyForEpoch = monthKeyForEpoch
    )

    private fun evaluateTimeWithProcessToken(
        state: EntitlementState,
        reading: ClockReading,
        processAnchor: MonotonicAnchor?,
        expectedProcessToken: String,
        monthKeyForEpoch: (Long) -> String
    ): TimeEvaluation {
        state.validate()
        require(isValidProcessToken(expectedProcessToken)) { "Invalid expectedProcessToken" }
        var effectiveNow = maxOf(reading.epochMillis, state.lastSeenEpochMillis)
        var usedSameBootAnchor = false
        var usedProcessAnchor = false

        val anchorEpoch = state.anchorEpochMillis
        val anchorElapsed = state.anchorElapsedRealtimeMillis
        val persistedBoot = state.bootIdentity
        if (
            anchorEpoch != null &&
            anchorElapsed != null &&
            persistedBoot != null &&
            reading.bootIdentity != null &&
            persistedBoot == reading.bootIdentity &&
            reading.elapsedRealtimeMillis >= anchorElapsed
        ) {
            val delta = checkedSubNonNegative(reading.elapsedRealtimeMillis, anchorElapsed)
            val estimatedEpoch = checkedAddNonNegative(anchorEpoch, delta)
            if (estimatedEpoch > effectiveNow) {
                effectiveNow = estimatedEpoch
            }
            usedSameBootAnchor = true
        } else if (
            processAnchor != null &&
            processAnchor.processToken == expectedProcessToken &&
            reading.elapsedRealtimeMillis >= processAnchor.elapsedRealtimeMillis
        ) {
            val delta = checkedSubNonNegative(reading.elapsedRealtimeMillis, processAnchor.elapsedRealtimeMillis)
            val estimatedEpoch = checkedAddNonNegative(processAnchor.epochMillis, delta)
            if (estimatedEpoch > effectiveNow) {
                effectiveNow = estimatedEpoch
            }
            usedProcessAnchor = true
        }

        val resolvedMonth = monthKeyForEpoch(effectiveNow)
        require(isValidMonthKey(resolvedMonth)) { "Resolved Jalali monthKey is invalid" }

        val observedExpiry = state.observedExpiry ||
            (state.trialEndsAtMillis != null && effectiveNow >= state.trialEndsAtMillis)

        return TimeEvaluation(
            effectiveEpochMillis = effectiveNow,
            monthKey = resolvedMonth,
            usedSameBootAnchor = usedSameBootAnchor,
            usedProcessAnchor = usedProcessAnchor,
            observedExpiry = observedExpiry,
            advancedHighWater = effectiveNow > state.lastSeenEpochMillis
        )
    }

    /** True only when no verified ownership exists and no trial has ever been started. */
    fun isTrialAvailable(state: EntitlementState): Boolean {
        state.validate()
        return state.ownership == null && state.trialStartedAtMillis == null && !state.observedExpiry
    }

    /**
     * Proposes explicit foreground trial activation without persisting it.
     * Preserves all Free counters (`initialCreditsUsed`, `monthlyQuota`). Repeated requests return
     * [TrialActivationResult.AlreadyActivated] with the original immutable timestamps.
     *
     * Uses [applyTimeObservation] so that a transient missing `bootIdentity` preserves any valid
     * previously persisted anchor instead of erasing it, and never re-anchors backward.
     */
    fun startTrial(
        state: EntitlementState,
        reading: ClockReading,
        processAnchor: MonotonicAnchor? = null,
        monthKeyForEpoch: (Long) -> String = PersianCalendarUtils::currentYearMonthKey
    ): TrialActivationResult {
        state.validate()
        if (state.ownership != null) return TrialActivationResult.AlreadyPro
        if (state.trialStartedAtMillis != null) {
            return TrialActivationResult.AlreadyActivated(state)
        }

        if (isWallClockMateriallyBehind(reading.epochMillis, state.lastSeenEpochMillis)) {
            return TrialActivationResult.ClockInconsistent(
                wallEpochMillis = reading.epochMillis,
                lastSeenEpochMillis = state.lastSeenEpochMillis
            )
        }

        val time = evaluateTime(state, reading, processAnchor, monthKeyForEpoch)
        val start = time.effectiveEpochMillis
        val end = checkedAddNonNegative(start, TRIAL_DURATION_MILLIS)
        val observed = applyTimeObservation(state, reading, time)

        val activated = observed.copy(
            trialStartedAtMillis = start,
            trialEndsAtMillis = end,
            observedExpiry = false
        ).validate()

        return TrialActivationResult.Activated(activated)
    }

    /**
     * Returns an updated state if high-water time, observed expiry, or boot anchor should advance;
     * returns null when no metadata change is needed. Never activates a trial or re-anchors backward.
     */
    fun observeTime(
        state: EntitlementState,
        reading: ClockReading,
        processAnchor: MonotonicAnchor? = null,
        monthKeyForEpoch: (Long) -> String = PersianCalendarUtils::currentYearMonthKey
    ): EntitlementState? {
        val time = evaluateTime(state, reading, processAnchor, monthKeyForEpoch)
        val next = applyTimeObservation(state, reading, time)
        return if (next == state) null else next
    }

    /** Read-only view matching enforcement semantics; never issues credits or mutates state. */
    fun view(
        state: EntitlementState,
        reading: ClockReading,
        processAnchor: MonotonicAnchor? = null,
        monthKeyForEpoch: (Long) -> String = PersianCalendarUtils::currentYearMonthKey
    ): QuotaView = presentation(state, reading, processAnchor, monthKeyForEpoch).view

    /** Read-only presentation metadata produced by the exact same time and quota rules. */
    fun presentation(
        state: EntitlementState,
        reading: ClockReading,
        processAnchor: MonotonicAnchor? = null,
        monthKeyForEpoch: (Long) -> String = PersianCalendarUtils::currentYearMonthKey
    ): QuotaPresentation {
        val time = evaluateTime(state, reading, processAnchor, monthKeyForEpoch)
        val modeView: QuotaView
        val trialRemainingMillis: Long?
        val displayMonthKey: String?

        when {
            state.ownership != null -> {
                modeView = QuotaView(EntitlementMode.PRO)
                trialRemainingMillis = null
                displayMonthKey = null
            }
            !time.observedExpiry &&
                state.trialEndsAtMillis != null &&
                time.effectiveEpochMillis < state.trialEndsAtMillis -> {
                modeView = QuotaView(EntitlementMode.TRIAL)
                trialRemainingMillis = state.trialEndsAtMillis - time.effectiveEpochMillis
                displayMonthKey = null
            }
            state.initialCreditsUsed < INITIAL_CREDITS -> {
                modeView = QuotaView(
                    EntitlementMode.INITIAL_FREE,
                    INITIAL_CREDITS - state.initialCreditsUsed
                )
                trialRemainingMillis = null
                displayMonthKey = null
            }
            else -> {
                val quota = checkNotNull(state.monthlyQuota)
                val advancesMonth = time.monthKey > quota.monthKey
                val effectiveUsed = if (advancesMonth) 0 else quota.creditsUsed
                val effectiveMonth = if (advancesMonth) time.monthKey else quota.monthKey
                modeView = QuotaView(
                    EntitlementMode.MONTHLY_FREE,
                    MONTHLY_CREDITS - effectiveUsed
                )
                trialRemainingMillis = null
                displayMonthKey = effectiveMonth
            }
        }

        return QuotaPresentation(
            view = modeView,
            effectiveEpochMillis = time.effectiveEpochMillis,
            trialAvailable = isTrialAvailable(state),
            trialRemainingMillis = trialRemainingMillis,
            trialEndsAtMillis = state.trialEndsAtMillis,
            observedExpiry = time.observedExpiry,
            monthKey = displayMonthKey
        )
    }

    /**
     * Preflights an entire logical batch atomically.
     *
     * Contract:
     * - Trial and verified Pro leave Free counters untouched.
     * - Historical restores, edits, deletes, and duplicate operation IDs must be handled by the
     *   caller without invoking [charge].
     * - On [QuotaCharge.Denied], no credits are deducted and `monthlyQuota` is NOT advanced,
     *   but [QuotaCharge.state] contains any updated time observation (`lastSeenEpochMillis`,
     *   `observedExpiry`, boot anchor).
     * - Whenever [QuotaCharge.requiresPersistence] is `true` (on either [QuotaCharge.Allowed] or
     *   [QuotaCharge.Denied]), callers MUST durably persist [QuotaCharge.state] via the storage
     *   coordinator before acting on the decision, and quarantine on persistence failure.
     */
    fun charge(
        state: EntitlementState,
        reading: ClockReading,
        count: Int = 1,
        processAnchor: MonotonicAnchor? = null,
        monthKeyForEpoch: (Long) -> String = PersianCalendarUtils::currentYearMonthKey
    ): QuotaCharge {
        require(count > 0) { "charge count must be positive" }
        val time = evaluateTime(state, reading, processAnchor, monthKeyForEpoch)
        val observed = applyTimeObservation(state, reading, time)
        val observedChanged = observed != state

        if (observed.ownership != null) {
            return QuotaCharge.Allowed(observed, requiresPersistence = observedChanged)
        }
        val trialEnds = observed.trialEndsAtMillis
        if (!observed.observedExpiry && trialEnds != null && observed.lastSeenEpochMillis < trialEnds) {
            return QuotaCharge.Allowed(observed, requiresPersistence = observedChanged)
        }

        val initialRemaining = INITIAL_CREDITS - observed.initialCreditsUsed
        val initialTake = minOf(count, initialRemaining)
        val newInitialUsed = observed.initialCreditsUsed + initialTake
        val monthlyTake = count - initialTake

        if (newInitialUsed < INITIAL_CREDITS) {
            val next = observed.copy(initialCreditsUsed = newInitialUsed).validate()
            return QuotaCharge.Allowed(next, requiresPersistence = next != state)
        }

        val previous = observed.monthlyQuota
        val effectiveQuota = when {
            previous == null -> MonthlyQuota(time.monthKey, 0)
            time.monthKey > previous.monthKey -> MonthlyQuota(time.monthKey, 0)
            else -> previous
        }

        if (monthlyTake > MONTHLY_CREDITS - effectiveQuota.creditsUsed) {
            return QuotaCharge.Denied(observed, requiresPersistence = observedChanged)
        }

        val next = observed.copy(
            initialCreditsUsed = newInitialUsed,
            monthlyQuota = effectiveQuota.copy(creditsUsed = effectiveQuota.creditsUsed + monthlyTake)
        ).validate()
        return QuotaCharge.Allowed(next, requiresPersistence = next != state)
    }

    private fun applyTimeObservation(
        state: EntitlementState,
        reading: ClockReading,
        time: TimeEvaluation
    ): EntitlementState {
        val nextLastSeen = maxOf(state.lastSeenEpochMillis, time.effectiveEpochMillis)
        val nextObservedExpiry = state.observedExpiry || time.observedExpiry

        var nextAnchorEpoch = state.anchorEpochMillis
        var nextAnchorElapsed = state.anchorElapsedRealtimeMillis
        var nextBoot = state.bootIdentity

        val incomingBoot = reading.bootIdentity
        if (incomingBoot != null) {
            val sameBoot = nextBoot == incomingBoot && nextAnchorEpoch != null && nextAnchorElapsed != null
            val shouldSetAnchor = if (sameBoot) {
                nextLastSeen >= nextAnchorEpoch && reading.elapsedRealtimeMillis >= nextAnchorElapsed
            } else {
                true
            }
            if (shouldSetAnchor) {
                nextAnchorEpoch = nextLastSeen
                nextAnchorElapsed = reading.elapsedRealtimeMillis
                nextBoot = incomingBoot
            }
        }

        return state.copy(
            lastSeenEpochMillis = nextLastSeen,
            observedExpiry = nextObservedExpiry,
            anchorEpochMillis = nextAnchorEpoch,
            anchorElapsedRealtimeMillis = nextAnchorElapsed,
            bootIdentity = nextBoot
        ).validate()
    }

    private fun isWallClockMateriallyBehind(wallEpochMillis: Long, lastSeenEpochMillis: Long): Boolean {
        if (wallEpochMillis >= lastSeenEpochMillis) return false
        return (lastSeenEpochMillis - wallEpochMillis) > MAX_CLOCK_ROLLBACK_TOLERANCE_MILLIS
    }
}
