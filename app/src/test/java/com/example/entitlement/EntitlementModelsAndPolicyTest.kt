package com.example.entitlement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class EntitlementModelsAndPolicyTest {
    private val deviceHash = "a".repeat(64)
    private val baseFree = EntitlementState(deviceHash = deviceHash)

    private fun reading(
        epoch: Long,
        elapsed: Long = 0L,
        boot: String? = "boot-1",
        month: String = "1405-09"
    ) = ClockReading(epochMillis = epoch, elapsedRealtimeMillis = elapsed, bootIdentity = boot, monthKey = month)

    private fun fixedMonth(map: Map<Long, String>, fallback: String): (Long) -> String = { epoch ->
        map[epoch] ?: fallback
    }

    @Test
    fun validatesInvariantsAndRejectsInvalidStates() {
        baseFree.validate()
        assertThrows(IllegalArgumentException::class.java) { baseFree.copy(schemaVersion = 2).validate() }
        assertThrows(IllegalArgumentException::class.java) { baseFree.copy(protectedRevision = -1L).validate() }
        assertThrows(IllegalArgumentException::class.java) { baseFree.copy(deviceHash = "SHORT").validate() }
        assertThrows(IllegalArgumentException::class.java) { baseFree.copy(initialCreditsUsed = 101).validate() }
        assertThrows(IllegalArgumentException::class.java) { baseFree.copy(initialCreditsUsed = 100).validate() }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(initialCreditsUsed = 99, monthlyQuota = MonthlyQuota("1405-09", 0)).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(initialCreditsUsed = 100, monthlyQuota = MonthlyQuota("1405-13", 0)).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(trialStartedAtMillis = 1_000L).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(
                trialStartedAtMillis = 1_000L,
                trialEndsAtMillis = 1_000L + TRIAL_DURATION_MILLIS + 1L,
                lastSeenEpochMillis = 1_000L
            ).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(
                trialStartedAtMillis = Long.MAX_VALUE - 10L,
                trialEndsAtMillis = Long.MAX_VALUE,
                lastSeenEpochMillis = Long.MAX_VALUE
            ).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(observedExpiry = true).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(
                trialStartedAtMillis = 1_000L,
                trialEndsAtMillis = 1_000L + TRIAL_DURATION_MILLIS,
                observedExpiry = true,
                lastSeenEpochMillis = 2_000L
            ).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(anchorEpochMillis = 100L).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(bootIdentity = "boot-1").validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(
                lastSeenEpochMillis = 50L,
                anchorEpochMillis = 100L,
                anchorElapsedRealtimeMillis = 10L,
                bootIdentity = "boot-1"
            ).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(
                ownership = ProOwnership("ir.other.app", PRO_LIFETIME_PRODUCT_ID, "b".repeat(64), 1L, 1L)
            ).validate()
        }
        assertThrows(IllegalArgumentException::class.java) {
            baseFree.copy(
                ownership = ProOwnership(PRODUCTION_PACKAGE_NAME, "wrong_sku", "b".repeat(64), 1L, 1L)
            ).validate()
        }
    }

    @Test
    fun freeIsUsableWithoutTrialAndPreservesUsageAcrossTrial() {
        val after25 = (QuotaPolicy.charge(
            baseFree,
            reading(10_000L, 1_000L),
            count = 25,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as QuotaCharge.Allowed).state
        assertEquals(25, after25.initialCreditsUsed)
        assertTrue(QuotaPolicy.isTrialAvailable(after25))

        val activated = QuotaPolicy.startTrial(
            after25,
            reading(20_000L, 2_000L),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated
        assertEquals(25, activated.state.initialCreditsUsed)
        assertEquals(20_000L, activated.state.trialStartedAtMillis)
        assertEquals(20_000L + TRIAL_DURATION_MILLIS, activated.state.trialEndsAtMillis)
        assertEquals(20_000L, activated.state.anchorEpochMillis)
        assertEquals(2_000L, activated.state.anchorElapsedRealtimeMillis)
        assertEquals("boot-1", activated.state.bootIdentity)

        // Repeated activation returns original immutable timestamps.
        val repeat = QuotaPolicy.startTrial(
            activated.state,
            reading(50_000L, 32_000L),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(repeat is TrialActivationResult.AlreadyActivated)
        assertEquals(activated.state, (repeat as TrialActivationResult.AlreadyActivated).state)

        // Charges during trial consume zero Free credits.
        val during = (QuotaPolicy.charge(
            activated.state,
            reading(30_000L, 12_000L),
            count = 50,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as QuotaCharge.Allowed).state
        assertEquals(25, during.initialCreditsUsed)
        assertFalse(during.observedExpiry)

        // Expiry returns to Free with 75 remaining and records irreversible observedExpiry.
        val expiryEpoch = 20_000L + TRIAL_DURATION_MILLIS
        val afterExpiry = (QuotaPolicy.charge(
            during,
            reading(expiryEpoch, 12_000L + TRIAL_DURATION_MILLIS),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as QuotaCharge.Allowed).state
        assertTrue(afterExpiry.observedExpiry)
        assertEquals(26, afterExpiry.initialCreditsUsed)
        assertFalse(QuotaPolicy.isTrialAvailable(afterExpiry))

        // Clock rollback cannot reopen an observed expired trial.
        val rolledBackView = QuotaPolicy.presentation(
            afterExpiry,
            reading(25_000L, 100L, boot = "boot-2"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertEquals(EntitlementMode.INITIAL_FREE, rolledBackView.view.mode)
        assertEquals(74, rolledBackView.view.remainingCredits)
        assertTrue(rolledBackView.observedExpiry)
    }

    @Test
    fun initialBoundaryCrossingMonthlyQuotaAndRolloverRules() {
        val nearBoundary = baseFree.copy(initialCreditsUsed = 99)
        val crossed = (QuotaPolicy.charge(
            nearBoundary,
            reading(1_000L, 100L),
            count = 13,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as QuotaCharge.Allowed).state
        assertEquals(100, crossed.initialCreditsUsed)
        assertEquals(MonthlyQuota("1405-09", 12), crossed.monthlyQuota)

        val trial = (QuotaPolicy.startTrial(
            crossed,
            reading(2_000L, 200L),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated).state
        assertEquals(MonthlyQuota("1405-09", 12), trial.monthlyQuota)

        // Same-month expiry preserves 12 used (18 remaining before charge).
        val sameMonthView = QuotaPolicy.presentation(
            trial,
            reading(2_000L + TRIAL_DURATION_MILLIS, 200L + TRIAL_DURATION_MILLIS),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertEquals(EntitlementMode.MONTHLY_FREE, sameMonthView.view.mode)
        assertEquals(18, sameMonthView.view.remainingCredits)
        assertEquals("1405-09", sameMonthView.monthKey)

        val sameMonthCharged = (QuotaPolicy.charge(
            trial,
            reading(2_000L + TRIAL_DURATION_MILLIS, 200L + TRIAL_DURATION_MILLIS),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as QuotaCharge.Allowed).state
        assertEquals(MonthlyQuota("1405-09", 13), sameMonthCharged.monthlyQuota)

        // Skipping multiple Jalali months grants only current month's 30 (no accumulation).
        val laterMonth = (QuotaPolicy.charge(
            sameMonthCharged,
            reading(10_000L + TRIAL_DURATION_MILLIS, 1_000L + TRIAL_DURATION_MILLIS),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-12")
        ) as QuotaCharge.Allowed).state
        assertEquals(MonthlyQuota("1405-12", 1), laterMonth.monthlyQuota)

        // Earlier reported month cannot reset accepted month allowance.
        val rollbackMonth = (QuotaPolicy.charge(
            laterMonth,
            reading(20_000L + TRIAL_DURATION_MILLIS, 2_000L + TRIAL_DURATION_MILLIS),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-10")
        ) as QuotaCharge.Allowed).state
        assertEquals(MonthlyQuota("1405-12", 2), rollbackMonth.monthlyQuota)

        // Batch exceeding remaining monthly credits is denied atomically while preserving time observation.
        val denied = QuotaPolicy.charge(
            rollbackMonth,
            reading(30_000L + TRIAL_DURATION_MILLIS, 3_000L + TRIAL_DURATION_MILLIS),
            count = 29,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-12")
        )
        assertTrue(denied is QuotaCharge.Denied)
        assertTrue(denied.requiresPersistence)
        assertEquals(30_000L + TRIAL_DURATION_MILLIS, denied.state.lastSeenEpochMillis)
        assertEquals(MonthlyQuota("1405-12", 2), denied.state.monthlyQuota)
    }

    @Test
    fun deniedChargePreservesTimeObservationAndFlagsPersistence() {
        val trial = (QuotaPolicy.startTrial(
            baseFree.copy(initialCreditsUsed = 100, monthlyQuota = MonthlyQuota("1405-09", 30)),
            reading(10_000L, 1_000L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated).state

        // First call at expiry is denied on exhausted monthly quota, yet must preserve observedExpiry & lastSeen.
        val expiryEpoch = 10_000L + TRIAL_DURATION_MILLIS
        val deniedAtExpiry = QuotaPolicy.charge(
            trial,
            reading(expiryEpoch, 1_000L + TRIAL_DURATION_MILLIS, boot = "boot-1"),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(deniedAtExpiry is QuotaCharge.Denied)
        assertTrue(deniedAtExpiry.requiresPersistence)
        assertTrue(deniedAtExpiry.state.observedExpiry)
        assertEquals(expiryEpoch, deniedAtExpiry.state.lastSeenEpochMillis)
        assertEquals(MonthlyQuota("1405-09", 30), deniedAtExpiry.state.monthlyQuota)

        // Repeating with identical reading after persisting observation requires no further persistence.
        val deniedNoChange = QuotaPolicy.charge(
            deniedAtExpiry.state,
            reading(expiryEpoch, 1_000L + TRIAL_DURATION_MILLIS, boot = "boot-1"),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(deniedNoChange is QuotaCharge.Denied)
        assertFalse(deniedNoChange.requiresPersistence)
        assertEquals(deniedAtExpiry.state, deniedNoChange.state)

        // Trial charge with identical reading also reports requiresPersistence = false.
        val trialNoChange = QuotaPolicy.charge(
            trial,
            reading(10_000L, 1_000L, boot = "boot-1"),
            count = 1,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(trialNoChange is QuotaCharge.Allowed)
        assertFalse(trialNoChange.requiresPersistence)
    }

    @Test
    fun deniedChargeInLaterMonthDoesNotAdvancePersistedMonthlyQuota() {
        val exhausted = baseFree.copy(
            initialCreditsUsed = 100,
            monthlyQuota = MonthlyQuota("1405-09", 30),
            lastSeenEpochMillis = 1_000L
        )
        val denied = QuotaPolicy.charge(
            exhausted,
            reading(5_000L, 500L),
            count = 31,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-10")
        )
        assertTrue(denied is QuotaCharge.Denied)
        assertTrue(denied.requiresPersistence)
        assertEquals(5_000L, denied.state.lastSeenEpochMillis)
        assertEquals(MonthlyQuota("1405-09", 30), denied.state.monthlyQuota)
    }

    @Test
    fun monotonicSameBootAnchorAndRebootFallback() {
        val trial = (QuotaPolicy.startTrial(
            baseFree,
            reading(1_000_000L, 50_000L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated).state

        // Same boot, wall clock rolled back by 10 minutes, monotonic elapsed moved forward 10 minutes.
        val sameBootEval = QuotaPolicy.evaluateTime(
            trial,
            reading(400_000L, 50_000L + 600_000L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(sameBootEval.usedSameBootAnchor)
        assertEquals(1_600_000L, sameBootEval.effectiveEpochMillis)

        // Different boot discards cross-boot elapsedRealtime and uses max(wall, lastSeen).
        val rebootEval = QuotaPolicy.evaluateTime(
            trial,
            reading(900_000L, 999_999_999L, boot = "boot-2"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertFalse(rebootEval.usedSameBootAnchor)
        assertEquals(1_000_000L, rebootEval.effectiveEpochMillis)

        // Process-local anchor helps within same process when boot identity is absent and token matches ProcessIdentity.currentToken.
        val noBootState = baseFree.copy(lastSeenEpochMillis = 1_000_000L)
        val currentProcAnchor = MonotonicAnchor(
            processToken = ProcessIdentity.currentToken,
            epochMillis = 1_000_000L,
            elapsedRealtimeMillis = 5_000L
        )
        val procEval = QuotaPolicy.evaluateTime(
            noBootState,
            reading(500_000L, 15_000L, boot = null),
            processAnchor = currentProcAnchor,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(procEval.usedProcessAnchor)
        assertEquals(1_010_000L, procEval.effectiveEpochMillis)

        // Stale process-local anchor from a previous process must be rejected across production APIs.
        val staleAnchor = MonotonicAnchor("proc-old", epochMillis = 1_000_000L, elapsedRealtimeMillis = 5_000L)
        val staleEval = QuotaPolicy.evaluateTime(
            noBootState,
            reading(500_000L, 15_000L, boot = null),
            processAnchor = staleAnchor,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertFalse(staleEval.usedProcessAnchor)
        assertEquals(1_000_000L, staleEval.effectiveEpochMillis)

        val staleCharge = QuotaPolicy.charge(
            noBootState,
            reading(500_000L, 15_000L, boot = null),
            count = 1,
            processAnchor = staleAnchor,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertEquals(1_000_000L, staleCharge.state.lastSeenEpochMillis)

        val staleView = QuotaPolicy.presentation(
            noBootState,
            reading(500_000L, 15_000L, boot = null),
            processAnchor = staleAnchor,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertEquals(1_000_000L, staleView.effectiveEpochMillis)

        // Invalid/blank process tokens cannot even construct a MonotonicAnchor.
        assertThrows(IllegalArgumentException::class.java) {
            MonotonicAnchor(" ", epochMillis = 1_000_000L, elapsedRealtimeMillis = 5_000L)
        }

        // Same bootIdentity string but lower elapsedRealtime (stuck BOOT_COUNT across reboot) falls back safely.
        val stuckBootEval = QuotaPolicy.evaluateTime(
            trial,
            reading(900_000L, 1_000L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertFalse(stuckBootEval.usedSameBootAnchor)
        assertEquals(1_000_000L, stuckBootEval.effectiveEpochMillis)

        // Overflowing anchor arithmetic fails explicitly instead of wrapping negative.
        val nearOverflow = baseFree.copy(
            lastSeenEpochMillis = Long.MAX_VALUE - 5L,
            anchorEpochMillis = Long.MAX_VALUE - 5L,
            anchorElapsedRealtimeMillis = 0L,
            bootIdentity = "boot-1"
        )
        assertThrows(IllegalArgumentException::class.java) {
            QuotaPolicy.evaluateTime(
                nearOverflow,
                reading(Long.MAX_VALUE - 5L, 100L, boot = "boot-1"),
                monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
            )
        }
    }

    @Test
    fun rejectsMaterialClockRollbackAtTrialAcceptance() {
        val state = baseFree.copy(lastSeenEpochMillis = 10_000_000L)
        val result = QuotaPolicy.startTrial(
            state,
            reading(10_000_000L - QuotaPolicy.MAX_CLOCK_ROLLBACK_TOLERANCE_MILLIS - 1L, 100L),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(result is TrialActivationResult.ClockInconsistent)
        assertNull(state.trialStartedAtMillis)

        val withinTolerance = QuotaPolicy.startTrial(
            state,
            reading(10_000_000L - 1_000L, 100L),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertTrue(withinTolerance is TrialActivationResult.Activated)
        assertNotNull((withinTolerance as TrialActivationResult.Activated).state.trialStartedAtMillis)
    }

    @Test
    fun verifiedProOwnershipSkipsCharging() {
        val pro = baseFree.copy(
            initialCreditsUsed = 25,
            ownership = ProOwnership(
                packageName = PRODUCTION_PACKAGE_NAME,
                productId = PRO_LIFETIME_PRODUCT_ID,
                purchaseTokenHash = "c".repeat(64),
                purchasedAtMillis = 1_000L,
                verifiedAtMillis = 2_000L
            )
        )
        val charged = (QuotaPolicy.charge(
            pro,
            reading(3_000L, 500L),
            count = 50,
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as QuotaCharge.Allowed).state
        assertEquals(25, charged.initialCreditsUsed)
        assertEquals(EntitlementMode.PRO, QuotaPolicy.view(pro, reading(3_000L, 500L), monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")).mode)
        assertFalse(QuotaPolicy.isTrialAvailable(pro))
    }

    @Test
    fun startTrialWithUnavailableBootIdentityPreservesExistingValidAnchor() {
        // Case 1: no prior anchor and unavailable boot identity -> anchor remains null.
        val noPrior = QuotaPolicy.startTrial(
            baseFree,
            reading(10_000L, 2_000L, boot = null),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated
        assertNull(noPrior.state.anchorEpochMillis)
        assertNull(noPrior.state.anchorElapsedRealtimeMillis)
        assertNull(noPrior.state.bootIdentity)
        assertEquals(10_000L, noPrior.state.trialStartedAtMillis)

        // Case 2: valid prior anchor exists and boot identity transiently reads null -> preserved!
        val withPriorAnchor = baseFree.copy(
            lastSeenEpochMillis = 50_000L,
            anchorEpochMillis = 40_000L,
            anchorElapsedRealtimeMillis = 5_000L,
            bootIdentity = "boot-1"
        )
        val activated = QuotaPolicy.startTrial(
            withPriorAnchor,
            reading(60_000L, 15_000L, boot = null),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated
        assertEquals(60_000L, activated.state.trialStartedAtMillis)
        assertEquals(40_000L, activated.state.anchorEpochMillis)
        assertEquals(5_000L, activated.state.anchorElapsedRealtimeMillis)
        assertEquals("boot-1", activated.state.bootIdentity)

        // Case 3: stuck BOOT_COUNT with lower elapsedRealtime does not re-anchor backward during startTrial.
        val stuckBoot = QuotaPolicy.startTrial(
            withPriorAnchor,
            reading(60_000L, 1_000L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated
        assertEquals(40_000L, stuckBoot.state.anchorEpochMillis)
        assertEquals(5_000L, stuckBoot.state.anchorElapsedRealtimeMillis)
        assertEquals("boot-1", stuckBoot.state.bootIdentity)
    }

    @Test
    fun observeTimeAdvancesHighWaterAndFreezesExpiryWithoutActivatingTrial() {
        val trial = (QuotaPolicy.startTrial(
            baseFree,
            reading(1_000L, 100L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        ) as TrialActivationResult.Activated).state

        val observed = QuotaPolicy.observeTime(
            trial,
            reading(1_000L + TRIAL_DURATION_MILLIS, 100L + TRIAL_DURATION_MILLIS, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertNotNull(observed)
        assertTrue(observed!!.observedExpiry)
        assertEquals(1_000L + TRIAL_DURATION_MILLIS, observed.lastSeenEpochMillis)

        // observeTime on Free never starts a trial.
        val observedFree = QuotaPolicy.observeTime(
            baseFree,
            reading(5_000L, 500L, boot = "boot-1"),
            monthKeyForEpoch = fixedMonth(emptyMap(), "1405-09")
        )
        assertNotNull(observedFree)
        assertNull(observedFree!!.trialStartedAtMillis)
        assertEquals(5_000L, observedFree.lastSeenEpochMillis)
    }
}
