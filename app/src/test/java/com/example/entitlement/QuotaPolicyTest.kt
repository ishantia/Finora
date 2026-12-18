package com.example.entitlement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class QuotaPolicyTest {
    private val hash = "a".repeat(64)
    private val start = QuotaMoment(1_000L, "1405-01")
    private fun started() = QuotaPolicy.startTrial(EntitlementState(), start, hash)
    private fun allowed(result: QuotaCharge): EntitlementState = (result as QuotaCharge.Allowed).state
    private fun afterTrial(month: String = "1405-01") = QuotaMoment(1_000L + TRIAL_DURATION_MILLIS, month)

    @Test
    fun `empty state stays inactive and reads or charges never start trial`() {
        val empty = EntitlementState()
        assertEquals(QuotaView(EntitlementMode.INACTIVE), QuotaPolicy.view(empty, start))
        assertEquals(empty, allowed(QuotaPolicy.charge(empty, start)))
        assertNull(empty.trialStartedAtMillis)
    }

    @Test
    fun `explicit trial proposal is idempotent and expires at seven days`() {
        val state = started()
        assertEquals(state, QuotaPolicy.startTrial(state, afterTrial(), hash))
        assertEquals(EntitlementMode.TRIAL, QuotaPolicy.view(state, afterTrial().copy(epochMillis = afterTrial().epochMillis - 1)).mode)
        assertEquals(QuotaView(EntitlementMode.INITIAL_FREE, 100), QuotaPolicy.view(state, afterTrial()))
        assertEquals(0, allowed(QuotaPolicy.charge(state, start, 200)).initialCreditsUsed)
        assertTrue(runCatching { QuotaPolicy.startTrial(state, start, "b".repeat(64)) }.isFailure)
    }

    @Test
    fun `hundredth credit immediately grants current month without rollover`() {
        val state = allowed(QuotaPolicy.charge(started(), afterTrial(), 100))
        assertEquals(100, state.initialCreditsUsed)
        assertEquals(MonthlyQuota("1405-01", 0), state.monthlyQuota)
        assertEquals(QuotaView(EntitlementMode.MONTHLY_FREE, 30), QuotaPolicy.view(state, afterTrial()))
        val spent = allowed(QuotaPolicy.charge(state, afterTrial(), 12))
        assertEquals(18, QuotaPolicy.view(spent, afterTrial()).remainingCredits)
        val next = afterTrial("1405-02").copy(epochMillis = afterTrial().epochMillis + 1)
        assertEquals(30, QuotaPolicy.view(spent, next).remainingCredits)
        val charged = allowed(QuotaPolicy.charge(spent, next))
        assertEquals(MonthlyQuota("1405-02", 1), charged.monthlyQuota)
        assertEquals(100, charged.initialCreditsUsed)
        assertEquals(29, QuotaPolicy.view(charged, afterTrial()).remainingCredits)
    }

    @Test
    fun `bulk preflight crosses pools or rejects without changing original state`() {
        val state = allowed(QuotaPolicy.charge(started(), afterTrial(), 99))
        assertEquals(QuotaCharge.Denied, QuotaPolicy.charge(state, afterTrial(), 32))
        assertEquals(99, state.initialCreditsUsed)
        val full = allowed(QuotaPolicy.charge(state, afterTrial(), 31))
        assertEquals(MonthlyQuota("1405-01", 30), full.monthlyQuota)
        assertEquals(QuotaCharge.Denied, QuotaPolicy.charge(full, afterTrial()))
        assertTrue(runCatching { QuotaPolicy.charge(full, afterTrial(), 0) }.isFailure)
    }

    @Test
    fun `pro overrides limits and clock rollback cannot restart an expired trial`() {
        val expired = allowed(QuotaPolicy.charge(started(), afterTrial()))
        assertEquals(EntitlementMode.INITIAL_FREE, QuotaPolicy.view(expired, start).mode)
        val pro = expired.copy(ownership = ProOwnership("b".repeat(64), 1000, 1001))
        assertEquals(EntitlementMode.PRO, QuotaPolicy.view(pro, afterTrial()).mode)
        assertEquals(expired.initialCreditsUsed, allowed(QuotaPolicy.charge(pro, afterTrial(), 1000)).initialCreditsUsed)
    }

    @Test
    fun `invalid snapshots and months are rejected`() {
        assertTrue(runCatching { QuotaMoment(0, "1405-13") }.isFailure)
        assertTrue(runCatching { QuotaPolicy.view(started().copy(initialCreditsUsed = 101), start) }.isFailure)
        assertTrue(runCatching { QuotaPolicy.view(started().copy(initialCreditsUsed = 100), start) }.isFailure)
        assertTrue(runCatching { QuotaPolicy.view(started().copy(schemaVersion = 2), start) }.isFailure)
    }
}
