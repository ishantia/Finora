package com.example.entitlement

/** Pure calculations only. No clock reads, persistence, startup hooks or transaction mutations. */
object QuotaPolicy {
    fun presentation(state: EntitlementState, moment: QuotaMoment): QuotaPresentation {
        val view = view(state, moment)
        val effectiveTime = maxOf(moment.epochMillis, state.lastSeenEpochMillis ?: 0L)
        val month = state.monthlyQuota?.let {
            if (canAdvanceMonth(state, moment, it)) moment.monthKey else it.monthKey
        }
        return QuotaPresentation(
            view = view,
            trialRemainingMillis = if (view.mode == EntitlementMode.TRIAL)
                state.trialEndsAtMillis!! - effectiveTime else null,
            monthKey = if (view.mode == EntitlementMode.MONTHLY_FREE) month else null,
            trialEnded = state.trialEndsAtMillis != null && effectiveTime >= state.trialEndsAtMillis
        )
    }

    /** Returns a proposed state. Only a future explicit activation flow may persist it. */
    fun startTrial(state: EntitlementState, moment: QuotaMoment, deviceHash: String): EntitlementState {
        state.validate()
        if (state.betaOwnerGrant != null) return state
        require(isSha256(deviceHash))
        require(state.deviceHash == null || state.deviceHash == deviceHash)
        if (state.trialStartedAtMillis != null) return state
        require(moment.epochMillis <= Long.MAX_VALUE - TRIAL_DURATION_MILLIS)
        return state.copy(
            deviceHash = deviceHash,
            trialStartedAtMillis = moment.epochMillis,
            trialEndsAtMillis = moment.epochMillis + TRIAL_DURATION_MILLIS,
            lastSeenEpochMillis = maxOf(state.lastSeenEpochMillis ?: 0L, moment.epochMillis)
        ).validate()
    }

    fun view(state: EntitlementState, moment: QuotaMoment): QuotaView {
        state.validate()
        if (state.ownership != null || state.betaOwnerGrant == BetaOwnerGrant.PRO) return QuotaView(EntitlementMode.PRO)
        val effectiveTime = maxOf(moment.epochMillis, state.lastSeenEpochMillis ?: 0L)
        if (state.betaOwnerGrant != BetaOwnerGrant.FREE) {
            val end = state.trialEndsAtMillis ?: return QuotaView(EntitlementMode.INACTIVE)
            if (effectiveTime < end) return QuotaView(EntitlementMode.TRIAL)
        }
        if (state.initialCreditsUsed < INITIAL_CREDITS) {
            return QuotaView(EntitlementMode.INITIAL_FREE, INITIAL_CREDITS - state.initialCreditsUsed)
        }
        val quota = checkNotNull(state.monthlyQuota)
        val used = if (canAdvanceMonth(state, moment, quota)) 0 else quota.creditsUsed
        return QuotaView(EntitlementMode.MONTHLY_FREE, MONTHLY_CREDITS - used)
    }

    /** Preflights the whole operation, including a batch crossing the initial-pool boundary. */
    fun charge(state: EntitlementState, moment: QuotaMoment, count: Int = 1): QuotaCharge {
        require(count > 0)
        val view = view(state, moment)
        if (view.mode == EntitlementMode.INACTIVE) return QuotaCharge.Allowed(state)
        val seen = maxOf(state.lastSeenEpochMillis ?: 0L, moment.epochMillis)
        if (view.mode == EntitlementMode.TRIAL || view.mode == EntitlementMode.PRO) {
            return QuotaCharge.Allowed(state.copy(lastSeenEpochMillis = seen))
        }
        val initial = minOf(count, INITIAL_CREDITS - state.initialCreditsUsed)
        val newInitialUsed = state.initialCreditsUsed + initial
        val monthlyCharge = count - initial
        if (newInitialUsed < INITIAL_CREDITS) {
            return QuotaCharge.Allowed(state.copy(initialCreditsUsed = newInitialUsed, lastSeenEpochMillis = seen))
        }
        val previous = state.monthlyQuota
        val quota = when {
            previous == null -> MonthlyQuota(moment.monthKey)
            canAdvanceMonth(state, moment, previous) -> MonthlyQuota(moment.monthKey)
            else -> previous
        }
        if (monthlyCharge > MONTHLY_CREDITS - quota.creditsUsed) return QuotaCharge.Denied
        return QuotaCharge.Allowed(state.copy(
            initialCreditsUsed = newInitialUsed,
            monthlyQuota = quota.copy(creditsUsed = quota.creditsUsed + monthlyCharge),
            lastSeenEpochMillis = seen
        ).validate())
    }

    private fun canAdvanceMonth(state: EntitlementState, moment: QuotaMoment, quota: MonthlyQuota): Boolean =
        moment.monthKey > quota.monthKey && moment.epochMillis >= (state.lastSeenEpochMillis ?: 0L)
}
