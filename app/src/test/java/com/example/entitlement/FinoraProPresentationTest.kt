package com.example.entitlement

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.LedgerPersistenceUncertain
import com.example.data.LocalGuestFinanceRepository
import com.example.data.LocalTransactionDraft
import com.example.model.TransactionType
import com.example.util.AppLanguage
import com.example.util.ProText
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinoraProPresentationTest {
    private val start = QuotaMoment(1000, "1405-01")
    private val trial = QuotaPolicy.startTrial(EntitlementState(), start, "a".repeat(64))
    private val end = start.copy(epochMillis = 1000 + TRIAL_DURATION_MILLIS)
    private fun present(state: EntitlementState, moment: QuotaMoment = end) =
        FinoraProPresenter.present(EntitlementRead.Available(state), moment)

    @Test fun statesUsePolicyAndNeverFabricateCredits() {
        assertEquals(ProStatus.INACTIVE, FinoraProPresenter.present(EntitlementRead.Missing, start).status)
        val active = present(trial, start.copy(epochMillis = 2000))
        assertEquals(ProStatus.TRIAL, active.status)
        assertEquals(TRIAL_DURATION_MILLIS - 1000, active.trialRemainingMillis)
        assertNull(active.remainingCredits)
        val initial = present((QuotaPolicy.charge(trial, end, 17) as QuotaCharge.Allowed).state)
        assertEquals(ProStatus.INITIAL, initial.status)
        assertEquals(83, initial.remainingCredits)
        assertTrue(initial.trialEnded)
        val monthly = (QuotaPolicy.charge(trial, end, 112) as QuotaCharge.Allowed).state
        assertEquals(18, present(monthly).remainingCredits)
        assertEquals("1405-01", present(monthly).monthKey)
        val next = present(monthly, end.copy(epochMillis = end.epochMillis + 1, monthKey = "1405-02"))
        assertEquals(30, next.remainingCredits)
        assertEquals("1405-02", next.monthKey)
        val rollback = present(monthly, start)
        assertEquals("1405-01", rollback.monthKey)
        assertEquals(18, rollback.remainingCredits)
    }

    @Test fun ownershipRequiresVerifiedRecordAndErrorsHideCounts() {
        val ownership = ProOwnership("b".repeat(64), 1000, 2000)
        assertEquals(ProStatus.OWNED, present(trial.copy(ownership = ownership)).status)
        assertEquals(ProStatus.RECOVERY, present(trial.copy(ownership = ownership.copy(verifiedAtMillis = 0))).status)
        assertEquals(ProStatus.RECOVERY, present(trial.copy(schemaVersion = 2)).status)
        val unavailable = FinoraProPresenter.present(EntitlementRead.Unavailable, end)
        assertEquals(ProStatus.RECOVERY, unavailable.status)
        assertNull(unavailable.remainingCredits)
        assertNull(unavailable.monthKey)
    }

    @Test fun localizedTimeAndNotices() {
        assertEquals("30 minutes", FinoraProPresenter.trialTime(30 * 60_000L, AppLanguage.EN))
        assertEquals("۲ روز و ۳ ساعت", FinoraProPresenter.trialTime(51 * 3_600_000L, AppLanguage.FA))
        val exhausted = (QuotaPolicy.charge(trial, end, 130) as QuotaCharge.Allowed).state
        assertEquals(ProText.MONTHLY_END, FinoraProPresenter.noticeText(ProNotice.QUOTA, present(exhausted)))
        assertEquals(ProText.INITIAL_DENIED, FinoraProPresenter.noticeText(ProNotice.QUOTA, present(trial)))
        assertEquals(ProText.RECOVERY_NOTICE, FinoraProPresenter.noticeText(ProNotice.RECOVERY, present(trial)))
        assertEquals("299,000 Toman", ProText.PRICE.localized(AppLanguage.EN))
        assertEquals("۲۹۹٬۰۰۰ تومان", ProText.PRICE.localized(AppLanguage.FA))
    }

    @Test fun uncertainLedgerNeverPublishesCachedEntitlement() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
        val cipher = object : EntitlementCipher {
            override fun encrypt(plaintext: String) = plaintext
            override fun decrypt(envelope: String) = envelope
        }
        val store = EntitlementStore(prefs, cipher)
        assertTrue(store.prepareWrite(prefs.edit(), trial).commit())
        val repo = LocalGuestFinanceRepository(prefs, null) { editor -> editor.commit(); false }
        val result = repo.addTransactionsAtomically(listOf(LocalTransactionDraft(
            "Test", 1, TransactionType.EXPENSE, "bills", "account", "1405-01", 1000, null, false
        )))
        assertTrue(result.exceptionOrNull() is LedgerPersistenceUncertain)
        assertEquals(EntitlementRead.Unavailable, repo.readEntitlementForPresentation(store))
    }
}
