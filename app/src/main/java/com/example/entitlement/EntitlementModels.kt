package com.example.entitlement

internal const val ENTITLEMENT_SCHEMA_VERSION = 1
internal const val TRIAL_DURATION_MILLIS = 604_800_000L // Exactly 7 days in milliseconds.
internal const val INITIAL_CREDITS = 100
internal const val MONTHLY_CREDITS = 30
internal const val MAX_BOOT_IDENTITY_LENGTH = 128
internal const val PRODUCTION_PACKAGE_NAME = "ir.ishantia.finora"
internal const val PRO_LIFETIME_PRODUCT_ID = "finora_pro_lifetime"

/**
 * Production entitlement state (schema v1).
 *
 * Free tier access is valid immediately without a trial. Trial timestamps are immutable once
 * accepted. Beta owner fields and grants are intentionally excluded from production.
 */
data class EntitlementState(
    val schemaVersion: Int = ENTITLEMENT_SCHEMA_VERSION,
    val protectedRevision: Long = 0L,
    val deviceHash: String,
    val initialCreditsUsed: Int = 0,
    val monthlyQuota: MonthlyQuota? = null,
    val trialStartedAtMillis: Long? = null,
    val trialEndsAtMillis: Long? = null,
    val observedExpiry: Boolean = false,
    val lastSeenEpochMillis: Long = 0L,
    val anchorEpochMillis: Long? = null,
    val anchorElapsedRealtimeMillis: Long? = null,
    val bootIdentity: String? = null,
    val ownership: ProOwnership? = null
)

/** Authoritative Jalali calendar month quota once the initial pool is exhausted. */
data class MonthlyQuota(
    val monthKey: String,
    val creditsUsed: Int = 0
)

/**
 * Reserved for future verified Myket billing integration. Never stores raw purchase tokens.
 *
 * Note: `verifiedAtMillis >= purchasedAtMillis` is intentionally NOT enforced because the FINAL
 * specification does not mandate that ordering and minor clock skew between purchase and
 * verification must not falsely reject valid ownership.
 */
data class ProOwnership(
    val packageName: String,
    val productId: String,
    val purchaseTokenHash: String,
    val purchasedAtMillis: Long,
    val verifiedAtMillis: Long
)

/** Point-in-time clock reading using both wall epoch time and monotonic elapsed time. */
data class ClockReading(
    val epochMillis: Long,
    val elapsedRealtimeMillis: Long,
    val bootIdentity: String? = null,
    val monthKey: String
) {
    init {
        require(epochMillis >= 0L) { "epochMillis must be non-negative" }
        require(elapsedRealtimeMillis >= 0L) { "elapsedRealtimeMillis must be non-negative" }
        require(bootIdentity == null || isValidBootIdentity(bootIdentity)) { "Invalid bootIdentity" }
        require(isValidMonthKey(monthKey)) { "Invalid Jalali monthKey" }
    }
}

/**
 * Process-local monotonic anchor used only within a single process lifetime when no reliable
 * persisted boot identity is available. Never persisted across restarts.
 *
 * Callers evaluating time must match [processToken] against the current process identity
 * ([ProcessIdentity.currentToken]) so stale anchors from a prior process are always rejected.
 */
data class MonotonicAnchor(
    val processToken: String,
    val epochMillis: Long,
    val elapsedRealtimeMillis: Long
) {
    init {
        require(isValidProcessToken(processToken)) { "Invalid processToken" }
        require(epochMillis >= 0L) { "epochMillis must be non-negative" }
        require(elapsedRealtimeMillis >= 0L) { "elapsedRealtimeMillis must be non-negative" }
    }
}

enum class EntitlementMode {
    TRIAL,
    INITIAL_FREE,
    MONTHLY_FREE,
    PRO
}

data class QuotaView(
    val mode: EntitlementMode,
    val remainingCredits: Int? = null
)

/** Read-only display metadata computed by the same policy as enforcement. */
data class QuotaPresentation(
    val view: QuotaView,
    val effectiveEpochMillis: Long,
    val trialAvailable: Boolean,
    val trialRemainingMillis: Long? = null,
    val trialEndsAtMillis: Long? = null,
    val observedExpiry: Boolean,
    val monthKey: String? = null
)

data class TimeEvaluation(
    val effectiveEpochMillis: Long,
    val monthKey: String,
    val usedSameBootAnchor: Boolean,
    val usedProcessAnchor: Boolean,
    val observedExpiry: Boolean,
    val advancedHighWater: Boolean
)

/**
 * Structured result of [QuotaPolicy.charge].
 *
 * Both [Allowed] and [Denied] carry the observed [state] (`lastSeenEpochMillis`, `observedExpiry`,
 * and validated boot anchor). When [requiresPersistence] is `true`, callers MUST durably persist
 * [state] through the storage coordinator even when the charge is [Denied] (FINAL spec §7).
 */
sealed interface QuotaCharge {
    val state: EntitlementState
    val requiresPersistence: Boolean

    data class Allowed(
        override val state: EntitlementState,
        override val requiresPersistence: Boolean = true
    ) : QuotaCharge

    data class Denied(
        override val state: EntitlementState,
        override val requiresPersistence: Boolean
    ) : QuotaCharge
}

sealed interface TrialActivationResult {
    data class Activated(val state: EntitlementState) : TrialActivationResult
    data class AlreadyActivated(val state: EntitlementState) : TrialActivationResult
    data object AlreadyPro : TrialActivationResult
    data class ClockInconsistent(
        val wallEpochMillis: Long,
        val lastSeenEpochMillis: Long
    ) : TrialActivationResult
}

/**
 * Explicit entitlement read classification per FINAL specification §4.
 * A decryption or storage error must never be collapsed into [Missing].
 */
sealed interface EntitlementRead {
    data class Available(val state: EntitlementState) : EntitlementRead
    data object Missing : EntitlementRead
    data object MissingExpected : EntitlementRead
    data class Invalid(val reason: String? = null) : EntitlementRead
    data class UnavailableKey(val reason: String? = null) : EntitlementRead
    data object DeviceMismatch : EntitlementRead
    data class TemporaryStorageError(val reason: String? = null) : EntitlementRead
    data class UncertainCommit(val reason: String? = null) : EntitlementRead
}

private val MONTH_KEY_REGEX = Regex("[0-9]{4}-(0[1-9]|1[0-2])")
private val SHA256_REGEX = Regex("[0-9a-f]{64}")

internal fun isValidMonthKey(key: String): Boolean =
    MONTH_KEY_REGEX.matches(key) && key.take(4).toInt() > 0

internal fun isSha256(value: String): Boolean =
    SHA256_REGEX.matches(value)

internal fun isValidBootIdentity(value: String): Boolean =
    value.isNotEmpty() &&
        value.length <= MAX_BOOT_IDENTITY_LENGTH &&
        value == value.trim() &&
        value.none { it.isISOControl() }

internal fun isValidProcessToken(value: String): Boolean =
    value.isNotEmpty() &&
        value.length <= MAX_BOOT_IDENTITY_LENGTH &&
        value == value.trim() &&
        value.none { it.isISOControl() }

internal fun checkedAddNonNegative(a: Long, b: Long): Long {
    require(a >= 0L && b >= 0L) { "Operands must be non-negative" }
    require(a <= Long.MAX_VALUE - b) { "Timestamp addition overflow" }
    return a + b
}

internal fun checkedSubNonNegative(a: Long, b: Long): Long {
    require(a >= 0L && b >= 0L) { "Operands must be non-negative" }
    require(a >= b) { "Timestamp subtraction underflow" }
    return a - b
}

internal fun EntitlementState.validate(): EntitlementState {
    require(schemaVersion == ENTITLEMENT_SCHEMA_VERSION) { "Unsupported entitlement schema version" }
    require(protectedRevision >= 0L) { "protectedRevision must be non-negative" }
    require(isSha256(deviceHash)) { "deviceHash must be a lowercase SHA-256 hex digest" }

    require(initialCreditsUsed in 0..INITIAL_CREDITS) { "initialCreditsUsed out of range" }
    require((initialCreditsUsed == INITIAL_CREDITS) == (monthlyQuota != null)) {
        "monthlyQuota must be present if and only if initial pool is exhausted"
    }
    monthlyQuota?.let { quota ->
        require(isValidMonthKey(quota.monthKey)) { "Invalid monthlyQuota.monthKey" }
        require(quota.creditsUsed in 0..MONTHLY_CREDITS) { "monthlyQuota.creditsUsed out of range" }
    }

    require(lastSeenEpochMillis >= 0L) { "lastSeenEpochMillis must be non-negative" }

    require((trialStartedAtMillis == null) == (trialEndsAtMillis == null)) {
        "trialStartedAtMillis and trialEndsAtMillis must be persisted as a pair"
    }
    if (trialStartedAtMillis != null && trialEndsAtMillis != null) {
        require(trialStartedAtMillis >= 0L) { "trialStartedAtMillis must be non-negative" }
        val expectedEnd = checkedAddNonNegative(trialStartedAtMillis, TRIAL_DURATION_MILLIS)
        require(trialEndsAtMillis == expectedEnd) {
            "trialEndsAtMillis must equal trialStartedAtMillis + $TRIAL_DURATION_MILLIS"
        }
        require(lastSeenEpochMillis >= trialStartedAtMillis) {
            "lastSeenEpochMillis must not precede trialStartedAtMillis"
        }
    }

    if (observedExpiry) {
        val end = requireNotNull(trialEndsAtMillis) {
            "observedExpiry requires persisted trial timestamps"
        }
        require(lastSeenEpochMillis >= end) {
            "observedExpiry requires lastSeenEpochMillis >= trialEndsAtMillis"
        }
    }

    require((anchorEpochMillis == null) == (anchorElapsedRealtimeMillis == null)) {
        "anchorEpochMillis and anchorElapsedRealtimeMillis must be persisted as a pair"
    }
    if (anchorEpochMillis != null && anchorElapsedRealtimeMillis != null) {
        require(anchorEpochMillis >= 0L) { "anchorEpochMillis must be non-negative" }
        require(anchorElapsedRealtimeMillis >= 0L) { "anchorElapsedRealtimeMillis must be non-negative" }
        require(anchorEpochMillis <= lastSeenEpochMillis) {
            "anchorEpochMillis must not exceed lastSeenEpochMillis"
        }
    } else {
        require(bootIdentity == null) {
            "bootIdentity requires persisted anchorEpochMillis and anchorElapsedRealtimeMillis"
        }
    }
    bootIdentity?.let {
        require(isValidBootIdentity(it)) { "Invalid bootIdentity" }
    }

    ownership?.let { own ->
        require(own.packageName == PRODUCTION_PACKAGE_NAME) { "Invalid ownership packageName" }
        require(own.productId == PRO_LIFETIME_PRODUCT_ID) { "Invalid ownership productId" }
        require(isSha256(own.purchaseTokenHash)) { "Invalid ownership purchaseTokenHash" }
        require(own.purchasedAtMillis >= 0L) { "Invalid ownership purchasedAtMillis" }
        require(own.verifiedAtMillis >= 0L) { "Invalid ownership verifiedAtMillis" }
    }

    return this
}
