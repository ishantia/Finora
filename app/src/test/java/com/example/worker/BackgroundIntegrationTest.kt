package com.example.worker

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.data.LocalGuestFinanceRepository
import com.example.data.LocalTransactionDraft
import com.example.data.RecurringSchedule
import com.example.data.RecurringSchedulesStore
import com.example.data.RepositoryQuota
import com.example.data.TransactionQuotaExceeded
import com.example.entitlement.EntitlementCipher
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementState
import com.example.entitlement.EntitlementStore
import com.example.entitlement.QuotaCharge
import com.example.entitlement.QuotaMoment
import com.example.entitlement.QuotaPolicy
import com.example.entitlement.TRIAL_DURATION_MILLIS
import com.example.model.TransactionType
import com.example.sms.BankSmsImportCoordinator
import com.example.sms.BankSmsStore
import com.example.sms.SmsImportResult
import com.example.util.PersianCalendarUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLog
import java.util.UUID

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class BackgroundIntegrationTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private fun prefs() = context.getSharedPreferences(UUID.randomUUID().toString(), Context.MODE_PRIVATE)
    private val cipher = object : EntitlementCipher {
        override fun encrypt(plaintext: String) = "test:$plaintext"
        override fun decrypt(envelope: String) = envelope.removePrefix("test:")
    }

    private class Fixture(val prefs: SharedPreferences, val store: EntitlementStore) {
        var moment = QuotaMoment(1000 + TRIAL_DURATION_MILLIS, "1405-01")
        private val quota = RepositoryQuota(store) { moment }
        fun repo(commit: (SharedPreferences.Editor) -> Boolean = { it.commit() }) =
            LocalGuestFinanceRepository(prefs, quota, commit)
        fun seedExhausted() {
            val trial = QuotaPolicy.startTrial(EntitlementState(), QuotaMoment(1000, "1405-01"), "a".repeat(64))
            val exhausted = (QuotaPolicy.charge(trial, moment, 130) as QuotaCharge.Allowed).state
            assertTrue(store.prepareWrite(prefs.edit(), exhausted).commit())
        }
        fun nextMonth() {
            moment = moment.copy(epochMillis = moment.epochMillis + 1, monthKey = "1405-02")
        }
        fun used() = (store.read() as EntitlementRead.Available).state.monthlyQuota?.creditsUsed
    }

    private fun fixture(): Fixture {
        val p = prefs()
        return Fixture(p, EntitlementStore(p, cipher))
    }
    private val now = 1_800_000_000_000L
    private val draft get() = LocalTransactionDraft(
        "Test", 100, TransactionType.EXPENSE, "bills", "account",
        PersianCalendarUtils.epochMillisToJalali(now).toYearMonthKey(), now, null, false
    )
    private fun schedule(store: RecurringSchedulesStore, user: String): RecurringSchedule {
        val s = RecurringSchedule(title = "Rent", amount = 100, accountId = "account", nextDueEpochMillis = now - 1000)
        store.upsertSchedule(user, s)
        return s
    }
    private suspend fun count(repo: LocalGuestFinanceRepository) = repo.observeTransactions("guest").first().size

    @Test fun recurringSuccessAndConcurrentWorkers() = runBlocking {
        val f = fixture()
        val repo = LocalGuestFinanceRepository(f.prefs, null)
        val store = RecurringSchedulesStore(context)
        val user = UUID.randomUUID().toString()
        val s = schedule(store, user)
        val results = (1..4).map { async(Dispatchers.Default) {
            RecurringOccurrenceRunner.run(store, repo, user, s, "account", now)
        } }.awaitAll()
        assertEquals(1, results.count { it.getOrNull() == OccurrenceResult.RECORDED })
        assertEquals(3, results.count { it.getOrNull() == OccurrenceResult.STALE })
        assertEquals(1, count(repo))
        assertTrue(store.loadSchedules(user).single().nextDueEpochMillis > now)
        assertEquals(EntitlementRead.Missing, f.store.read())
    }

    @Test fun recurringDenialThenRetry() = runBlocking {
        val f = fixture()
        f.seedExhausted()
        val repo = f.repo()
        val store = RecurringSchedulesStore(context)
        val user = UUID.randomUUID().toString()
        val s = schedule(store, user)
        val denied = RecurringOccurrenceRunner.run(store, repo, user, s, "account", now)
        assertTrue(denied.exceptionOrNull() is TransactionQuotaExceeded)
        assertEquals(s, store.loadSchedules(user).single())
        assertEquals(0, count(repo))
        f.nextMonth()
        assertEquals(OccurrenceResult.RECORDED, RecurringOccurrenceRunner.run(store, repo, user, s, "account", now).getOrThrow())
        assertEquals(1, count(repo))
        assertEquals(1, f.used())
    }

    @Test fun recurringRecoversAfterLedgerCommit() = runBlocking {
        val f = fixture()
        f.seedExhausted()
        f.nextMonth()
        val repo = f.repo()
        val store = RecurringSchedulesStore(context)
        val user = UUID.randomUUID().toString()
        val s = schedule(store, user)
        repo.addTransactionsAtomically(listOf(draft.copy(operationId = RecurringOccurrenceRunner.operationId(s)))).getOrThrow()
        assertEquals(OccurrenceResult.RECOVERED, RecurringOccurrenceRunner.run(store, repo, user, s, "account", now).getOrThrow())
        assertEquals(1, count(repo))
        assertEquals(1, f.used())
        assertTrue(store.loadSchedules(user).single().nextDueEpochMillis > now)
    }

    @Test fun recurringPersistenceFailureLeavesScheduleForFreshRepository() = runBlocking {
        val f = fixture()
        val failed = LocalGuestFinanceRepository(f.prefs, null) { false }
        val store = RecurringSchedulesStore(context)
        val user = UUID.randomUUID().toString()
        val s = schedule(store, user)
        assertTrue(RecurringOccurrenceRunner.run(store, failed, user, s, "account", now).isFailure)
        assertEquals(s, store.loadSchedules(user).single())
        assertTrue(RecurringOccurrenceRunner.run(store, failed, user, s, "account", now).isFailure)
        val fresh = LocalGuestFinanceRepository(f.prefs, null)
        assertEquals(OccurrenceResult.RECORDED, RecurringOccurrenceRunner.run(store, fresh, user, s, "account", now).getOrThrow())
        assertEquals(1, count(fresh))
    }

    @Test fun smsSuccessDuplicateAndCrashRecovery() = runBlocking {
        val f = fixture()
        f.seedExhausted()
        f.nextMonth()
        val repo = f.repo()
        val p = prefs()
        val store = BankSmsStore(p)
        val fingerprint = store.fingerprint("sender", TransactionType.EXPENSE, 100, "private message")
        val id = BankSmsImportCoordinator.operationId(fingerprint, "timestamp:1")
        repo.addTransactionsAtomically(listOf(draft.copy(operationId = id))).getOrThrow()
        assertFalse(store.isDuplicate(fingerprint, now))
        assertEquals(SmsImportResult.RECOVERED, BankSmsImportCoordinator.run(store, repo, fingerprint, "timestamp:1", draft, now).getOrThrow())
        assertEquals(SmsImportResult.RECOVERED, BankSmsImportCoordinator.run(store, repo, fingerprint, "timestamp:1", draft, now).getOrThrow())
        assertEquals(SmsImportResult.DUPLICATE, BankSmsImportCoordinator.run(store, repo, fingerprint, "timestamp:2", draft, now).getOrThrow())
        assertEquals(1, store.getTotalAutoImportedCount())
        assertEquals(1, count(repo))
        assertEquals(1, f.used())
        val other = store.fingerprint("sender", TransactionType.EXPENSE, 200, "another message")
        assertEquals(SmsImportResult.RECORDED, BankSmsImportCoordinator.run(store, repo, other, "timestamp:3", draft, now).getOrThrow())
        assertEquals(2, count(repo))
        assertEquals(2, f.used())
    }

    @Test fun smsDenialAndPersistenceFailureDoNotMarkImportedOrLogSensitiveData() = runBlocking {
        ShadowLog.clear()
        val f = fixture()
        f.seedExhausted()
        val store = BankSmsStore(prefs())
        val fingerprint = store.fingerprint("PRIVATE_ACCOUNT", TransactionType.EXPENSE, 987654, "PRIVATE_SMS")
        val repo = f.repo()
        val denied = BankSmsImportCoordinator.run(store, repo, fingerprint, "timestamp:1", draft, now)
        assertTrue(denied.exceptionOrNull() is TransactionQuotaExceeded)
        assertFalse(store.isDuplicate(fingerprint, now))
        assertEquals(0, store.getTotalAutoImportedCount())
        f.nextMonth()
        val failed = f.repo { false }
        assertTrue(BankSmsImportCoordinator.run(store, failed, fingerprint, "timestamp:1", draft, now).isFailure)
        assertFalse(store.isDuplicate(fingerprint, now))
        val fresh = f.repo()
        assertEquals(SmsImportResult.RECORDED, BankSmsImportCoordinator.run(store, fresh, fingerprint, "timestamp:1", draft, now).getOrThrow())
        assertEquals(1, count(fresh))
        val logs = listOf("BankSmsReceiver", "FinoraAutomationWorker").flatMap { ShadowLog.getLogsForTag(it).orEmpty() }
        assertTrue(logs.none { entry -> listOf("PRIVATE_ACCOUNT", "PRIVATE_SMS", "987654").any { entry.msg.contains(it) } })
    }
}
