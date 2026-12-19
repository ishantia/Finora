package com.example.entitlement

internal const val ENTITLEMENT_SCHEMA_VERSION = 1
internal const val TRIAL_DURATION_MILLIS = 7L * 24 * 60 * 60 * 1000
internal const val INITIAL_CREDITS = 100
internal const val MONTHLY_CREDITS = 30

/** An empty state has never started a trial. Constructing it has no storage side effects. */
data class EntitlementState(
    val schemaVersion: Int = ENTITLEMENT_SCHEMA_VERSION,
    val deviceHash: String? = null,
    val trialStartedAtMillis: Long? = null,
    val trialEndsAtMillis: Long? = null,
    val initialCreditsUsed: Int = 0,
    val monthlyQuota: MonthlyQuota? = null,
    val ownership: ProOwnership? = null,
    val lastSeenEpochMillis: Long? = null,
    val betaOwnerGrant: BetaOwnerGrant? = null
)

enum class BetaOwnerGrant { PRO, FREE }

data class MonthlyQuota(val monthKey: String, val creditsUsed: Int = 0)

/** Store only a token digest in the entitlement snapshot. Billing verification comes later. */
data class ProOwnership(
    val purchaseTokenHash: String,
    val purchasedAtMillis: Long,
    val verifiedAtMillis: Long
)

data class QuotaMoment(val epochMillis: Long, val monthKey: String) {
    init {
        require(epochMillis >= 0)
        require(isValidMonthKey(monthKey))
    }
}

enum class EntitlementMode { INACTIVE, TRIAL, INITIAL_FREE, MONTHLY_FREE, PRO }

data class QuotaView(val mode: EntitlementMode, val remainingCredits: Int? = null)

/** Read-only display metadata produced by the same policy as quota enforcement. */
data class QuotaPresentation(
    val view: QuotaView,
    val trialRemainingMillis: Long? = null,
    val monthKey: String? = null,
    val trialEnded: Boolean = false
)

sealed interface QuotaCharge {
    data class Allowed(val state: EntitlementState) : QuotaCharge
    data object Denied : QuotaCharge
}

internal fun isValidMonthKey(key: String): Boolean =
    Regex("[0-9]{4}-(0[1-9]|1[0-2])").matches(key) && key.take(4).toInt() > 0

internal fun isSha256(value: String): Boolean = Regex("[0-9a-f]{64}").matches(value)

internal fun EntitlementState.validate(): EntitlementState {
    require(schemaVersion == ENTITLEMENT_SCHEMA_VERSION) { "Unsupported entitlement schema" }
    if (betaOwnerGrant != null) {
        require(BetaOwnerAccess.supported && ownership == null && trialStartedAtMillis == null)
        if (betaOwnerGrant == BetaOwnerGrant.PRO) require(initialCreditsUsed == 0 && monthlyQuota == null)
    }
    require(deviceHash == null || isSha256(deviceHash))
    require((trialStartedAtMillis == null) == (trialEndsAtMillis == null))
    if (trialStartedAtMillis != null && trialEndsAtMillis != null) {
        require(deviceHash != null && trialStartedAtMillis >= 0)
        require(trialStartedAtMillis <= Long.MAX_VALUE - TRIAL_DURATION_MILLIS)
        require(trialEndsAtMillis == trialStartedAtMillis + TRIAL_DURATION_MILLIS)
    }
    require(initialCreditsUsed in 0..INITIAL_CREDITS)
    require(trialStartedAtMillis != null || betaOwnerGrant == BetaOwnerGrant.FREE || initialCreditsUsed == 0)
    require((initialCreditsUsed == INITIAL_CREDITS) == (monthlyQuota != null))
    monthlyQuota?.let {
        require(isValidMonthKey(it.monthKey) && it.creditsUsed in 0..MONTHLY_CREDITS)
    }
    ownership?.let {
        require(isSha256(it.purchaseTokenHash) && it.purchasedAtMillis >= 0 && it.verifiedAtMillis >= 0)
    }
    require(lastSeenEpochMillis == null || lastSeenEpochMillis >= 0)
    return this
}
