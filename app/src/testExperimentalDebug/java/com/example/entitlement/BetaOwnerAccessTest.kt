package com.example.entitlement

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.BuildConfig
import com.example.data.LocalGuestFinanceRepository
import com.example.data.LocalTransactionDraft
import com.example.data.RepositoryQuota
import com.example.data.TransactionQuotaExceeded
import com.example.model.CurrencyUnit
import com.example.model.TransactionType
import com.example.util.AppLanguage
import com.example.util.AppPreferences
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BetaOwnerAccessTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val moment = QuotaMoment(1_800_000_000_000, "1405-01")
    private val proHash = DeviceIdentity.sha256("test-only-pro")
    private val freeHash = DeviceIdentity.sha256("test-only-free")
    private val recognize: (String) -> BetaOwnerGrant? = { BetaOwnerAccess.match(it, proHash, freeHash) }
    private val draft = LocalTransactionDraft("Test", 1, TransactionType.EXPENSE, "bills",
        "account", "1405-01", moment.epochMillis, null, false)

    private class Fixture(context: Context, var moment: QuotaMoment) {
        val prefs = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
        private val cipher = object : EntitlementCipher {
            override fun encrypt(plaintext: String) = plaintext
            override fun decrypt(envelope: String) = envelope
        }
        val store = EntitlementStore(prefs, cipher)
        val repo = LocalGuestFinanceRepository(prefs, RepositoryQuota(store, ownerOnly = true) { moment })
        fun state() = (store.read() as EntitlementRead.Available).state
    }

    @Test fun generatedBuildHasDistinctHashesAndEncryptedEnvelope() {
        assertTrue(BuildConfig.BETA_OWNER_PRO_HASH.matches(Regex("[0-9a-f]{64}")))
        assertTrue(BuildConfig.BETA_OWNER_FREE_HASH.matches(Regex("[0-9a-f]{64}")))
        assertFalse(BuildConfig.BETA_OWNER_PRO_HASH == BuildConfig.BETA_OWNER_FREE_HASH)
        assertTrue(BetaOwnerAccess.recoveryEnvelope.matches(Regex("FINORA_OWNER_V1:[A-Za-z0-9+/]{512}")))
    }

    @Test fun setupRecognizesOnlyExactFirstRunNamesAndNeverPersistsThem() {
        val prefs = AppPreferences(context)
        prefs.setLanguage(AppLanguage.EN)
        prefs.setPreferredCurrency(CurrencyUnit.USD, fromOnboarding = true)
        val pro = initialSetupName(" test-only-pro ", true, AppLanguage.EN, recognize)
        val free = initialSetupName("test-only-free", true, AppLanguage.FA, recognize)
        assertEquals(BetaOwnerGrant.PRO, pro.ownerGrant)
        assertEquals(BetaOwnerGrant.FREE, free.ownerGrant)
        assertEquals("Finora User", pro.displayName)
        assertEquals("کاربر فینورا", free.displayName)
        prefs.setUserDisplayName(pro.displayName)
        assertEquals("Finora User", prefs.getUserDisplayName())
        assertEquals(AppLanguage.EN, prefs.load().language)
        assertEquals(CurrencyUnit.USD, prefs.load().preferredCurrency)
        val normal = initialSetupName("  Sam  ", true, AppLanguage.EN, recognize)
        assertEquals("Sam", normal.displayName)
        assertNull(normal.ownerGrant)
        assertNull(initialSetupName("test-only-pro", false, AppLanguage.EN, recognize).ownerGrant)
        assertNull(recognize("TEST-ONLY-PRO"))
    }

    @Test fun ownerProIsNotAPurchaseAndHasUnlimitedAccess() = runBlocking {
        val f = Fixture(context, moment)
        assertEquals(EntitlementRead.Missing, f.store.read())
        assertTrue(f.repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.PRO, f.store).getOrThrow())
        val state = f.state()
        assertEquals(BetaOwnerGrant.PRO, state.betaOwnerGrant)
        assertNull(state.ownership)
        assertNull(state.trialStartedAtMillis)
        assertEquals(ProStatus.OWNER_PRO, FinoraProPresenter.present(f.store.read(), moment).status)
        assertTrue(f.repo.addTransactionsAtomically(List(150) { draft }).isSuccess)
        assertEquals(150, f.repo.observeTransactions("guest").first().size)
        assertNull(f.state().ownership)
    }

    @Test fun ownerFreeBypassesTrialAndUsesInitialThenMonthlyCredits() = runBlocking {
        val f = Fixture(context, moment)
        assertTrue(f.repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.FREE, f.store).getOrThrow())
        assertNull(f.state().trialStartedAtMillis)
        assertNull(f.state().trialEndsAtMillis)
        assertEquals(EntitlementMode.INITIAL_FREE, QuotaPolicy.view(f.state(), moment).mode)
        assertEquals(f.state(), QuotaPolicy.startTrial(f.state(), moment, "a".repeat(64)))
        assertTrue(f.repo.addTransactionsAtomically(List(100) { draft }).isSuccess)
        assertTrue(f.repo.addTransactionsAtomically(List(30) { draft }).isSuccess)
        assertTrue(f.repo.addTransactionsAtomically(listOf(draft)).exceptionOrNull() is TransactionQuotaExceeded)
        f.moment = moment.copy(epochMillis = moment.epochMillis + 1, monthKey = "1405-02")
        assertTrue(f.repo.addTransactionsAtomically(listOf(draft)).isSuccess)
        assertEquals(1, f.state().monthlyQuota?.creditsUsed)
        assertEquals(100, f.state().initialCreditsUsed)
        assertNull(f.state().ownership)
    }

    @Test fun introductionAndRepeatedSetupNeverResetHistory() = runBlocking {
        val f = Fixture(context, moment)
        initialSetupName("ordinary", true, AppLanguage.EN, recognize)
        com.example.util.ProText.TRIAL_INTRO_ACCESS.localized(AppLanguage.EN)
        com.example.util.ProText.TRIAL_INTRO_PAYMENT.localized(AppLanguage.FA)
        assertEquals(EntitlementRead.Missing, f.store.read())
        val trial = QuotaPolicy.startTrial(EntitlementState(), moment, "a".repeat(64))
        assertTrue(f.store.prepareWrite(f.prefs.edit(), trial).commit())
        assertFalse(f.repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.FREE, f.store).getOrThrow())
        assertEquals(trial, f.state())
        val fresh = Fixture(context, moment)
        // A persisted grant must not be switched by a second setup attempt.
        assertTrue(fresh.repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.FREE, fresh.store).getOrThrow())
        val before = fresh.state()
        assertFalse(fresh.repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.PRO, fresh.store).getOrThrow())
        assertEquals(before, fresh.state())
    }

    @Test fun existingLedgerAndFailedWritesCannotBeReplaced() = runBlocking {
        val existing = Fixture(context, moment)
        assertTrue(existing.repo.addTransactionsAtomically(listOf(draft)).isSuccess)
        assertFalse(existing.repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.PRO, existing.store).getOrThrow())
        assertEquals(EntitlementRead.Missing, existing.store.read())
        val failing = Fixture(context, moment)
        val repo = LocalGuestFinanceRepository(failing.prefs, null) { false }
        assertTrue(repo.grantBetaOwnerDuringSetup(BetaOwnerGrant.FREE, failing.store).isFailure)
        assertEquals(EntitlementRead.Missing, failing.store.read())
    }
}
