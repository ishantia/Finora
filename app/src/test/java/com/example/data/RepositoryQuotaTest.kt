package com.example.data

import android.content.Context
import android.content.SharedPreferences
import androidx.test.core.app.ApplicationProvider
import com.example.entitlement.EntitlementCipher
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementState
import com.example.entitlement.EntitlementStore
import com.example.entitlement.QuotaCharge
import com.example.entitlement.QuotaMoment
import com.example.entitlement.QuotaPolicy
import com.example.entitlement.TRIAL_DURATION_MILLIS
import com.example.model.FinanceAccount
import com.example.model.TransactionType
import com.example.util.PersianCalendarUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RepositoryQuotaTest {
    private val cipher = object : EntitlementCipher {
        override fun encrypt(plaintext: String) = "test:$plaintext"
        override fun decrypt(envelope: String): String {
            require(envelope.startsWith("test:"))
            return envelope.removePrefix("test:")
        }
    }

    private class Fixture(val prefs: SharedPreferences, val store: EntitlementStore) {
        var moment = QuotaMoment(1000 + TRIAL_DURATION_MILLIS, "1405-01")
        val quota = RepositoryQuota(store) { moment }
        fun repository(commit: (SharedPreferences.Editor) -> Boolean = { it.commit() }) =
            LocalGuestFinanceRepository(prefs, quota, commit)

        fun seed(used: Int = 0): EntitlementState {
            val trial = QuotaPolicy.startTrial(EntitlementState(), QuotaMoment(1000, "1405-01"), "a".repeat(64))
            val state = if (used == 0) trial else (QuotaPolicy.charge(trial, moment, used) as QuotaCharge.Allowed).state
            assertTrue(store.prepareWrite(prefs.edit(), state).commit())
            return state
        }

        fun state() = (store.read() as EntitlementRead.Available).state
    }

    private fun fixture(): Fixture {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefs = context.getSharedPreferences("quota_test_${UUID.randomUUID()}", Context.MODE_PRIVATE)
        return Fixture(prefs, EntitlementStore(prefs, cipher))
    }

    private fun draft(id: String? = null, title: String = "Test") = LocalTransactionDraft(
        title, 100, TransactionType.EXPENSE, "other_expense", "account", "1405-01", 1000, null, false, id
    )

    @Test
    fun `successful add edit delete and transfer have correct costs`() = runBlocking {
        val f = fixture()
        f.seed()
        val repo = f.repository()
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).isSuccess)
        assertEquals(1, f.state().initialCreditsUsed)
        val tx = repo.observeTransactions("guest").first().single()
        assertTrue(repo.updateTransaction("guest", tx.id, "Edited", 200, TransactionType.INCOME,
            "other_income", "account", "1405-01", 1000, null, false).isSuccess)
        assertTrue(repo.deleteTransaction("guest", tx.id).isSuccess)
        assertEquals(1, f.state().initialCreditsUsed)
        val from = FinanceAccount(id = "a", name = "A")
        val to = FinanceAccount(id = "b", name = "B")
        assertTrue(repo.transferBetweenAccounts("guest", from, to, 100, "1405-01", 1000, null).isSuccess)
        assertEquals(2, repo.observeTransactions("guest").first().size)
        assertEquals(2, f.state().initialCreditsUsed)
        assertEquals(f.state(), f.quota.state.value)
    }

    @Test
    fun `concurrent writers cannot both take the final credit`() = runBlocking {
        val f = fixture()
        f.seed(129)
        val repo = f.repository()
        val results = (1..2).map { n -> async(Dispatchers.Default) {
            repo.addTransactionsAtomically(listOf(draft("operation-$n")))
        } }.awaitAll()
        assertEquals(1, results.count { it.isSuccess })
        assertTrue(results.single { it.isFailure }.exceptionOrNull() is TransactionQuotaExceeded)
        assertEquals(1, repo.observeTransactions("guest").first().size)
        assertEquals(30, f.state().monthlyQuota?.creditsUsed)
    }

    @Test
    fun `bulk rejection changes neither ledger nor quota and restore is exempt`() = runBlocking {
        val f = fixture()
        val before = f.seed(99)
        val repo = f.repository()
        val rejected = repo.addTransactionsAtomically((1..32).map { draft("batch-$it") })
        assertTrue(rejected.exceptionOrNull() is TransactionQuotaExceeded)
        assertEquals(before, f.state())
        assertTrue(repo.observeTransactions("guest").first().isEmpty())
        assertTrue(repo.restoreTransactionsAtomically(listOf(draft("restore-1"), draft("restore-2"))).isSuccess)
        assertEquals(2, repo.observeTransactions("guest").first().size)
        assertEquals(before, f.state())
    }

    @Test
    fun `failed commit publishes nothing and blocks further writes`() = runBlocking {
        val f = fixture()
        val before = f.seed()
        val commits = AtomicInteger()
        val repo = f.repository { commits.incrementAndGet(); false }
        val result = repo.addTransactionsAtomically(listOf(draft("first")))
        assertTrue(result.exceptionOrNull() is LedgerPersistenceUncertain)
        assertTrue(repo.observeTransactions("guest").first().isEmpty())
        assertNull(f.quota.state.value)
        assertEquals(before, f.state())
        assertTrue(repo.addTransactionsAtomically(listOf(draft("second"))).exceptionOrNull() is LedgerPersistenceUncertain)
        assertTrue(repo.saveAccount("guest", null, "Account", com.example.model.AccountType.BANK, 0, "#123456")
            .exceptionOrNull() is LedgerPersistenceUncertain)
        assertEquals(1, commits.get())
    }

    @Test
    fun `uncertain committed write is recovered by stable id without a second charge`() = runBlocking {
        val f = fixture()
        f.seed()
        val repo = f.repository { editor -> editor.commit(); false }
        assertTrue(repo.addTransactionsAtomically(listOf(draft("occurrence"))).exceptionOrNull() is LedgerPersistenceUncertain)
        assertTrue(repo.observeTransactions("guest").first().isEmpty())
        assertNull(f.quota.state.value)
        // Simulates a fresh repository reading the committed snapshot after process restart.
        val reloaded = f.repository()
        assertEquals(1, reloaded.observeTransactions("guest").first().size)
        assertTrue(reloaded.addTransactionsAtomically(listOf(draft("occurrence"))).isSuccess)
        assertEquals(1, f.state().initialCreditsUsed)
        assertTrue(reloaded.addTransactionsAtomically(listOf(draft("occurrence", "Different")))
            .exceptionOrNull() is OperationIdConflict)
        val id = reloaded.observeTransactions("guest").first().single().id
        assertTrue(reloaded.deleteTransaction("guest", id).isSuccess)
        assertTrue(reloaded.addTransactionsAtomically(listOf(draft("occurrence"))).isSuccess)
        assertTrue(reloaded.observeTransactions("guest").first().isEmpty())
    }

    @Test
    fun `corrupt entitlement blocks charges without resetting it`() = runBlocking {
        val f = fixture()
        f.prefs.edit().putString(EntitlementStore.ENTITLEMENT_KEY, "broken").commit()
        val repo = f.repository()
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).exceptionOrNull() is EntitlementUnavailable)
        assertEquals(EntitlementRead.Unavailable, f.store.read())
        assertTrue(repo.observeTransactions("guest").first().isEmpty())
    }

    @Test
    fun `month end grant expires and backward clock cannot grant again`() = runBlocking {
        val f = fixture()
        f.seed(99)
        val repo = f.repository()
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).isSuccess)
        assertEquals("1405-01", f.state().monthlyQuota?.monthKey)
        assertTrue(repo.addTransactionsAtomically((1..5).map { draft() }).isSuccess)
        f.moment = f.moment.copy(epochMillis = f.moment.epochMillis + 1, monthKey = "1405-02")
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).isSuccess)
        assertEquals(1, f.state().monthlyQuota?.creditsUsed)
        f.moment = f.moment.copy(epochMillis = f.moment.epochMillis - 2, monthKey = "1405-01")
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).isSuccess)
        assertEquals("1405-02", f.state().monthlyQuota?.monthKey)
        assertEquals(2, f.state().monthlyQuota?.creditsUsed)
        f.moment = f.moment.copy(monthKey = "1405-03")
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).isSuccess)
        assertEquals("1405-02", f.state().monthlyQuota?.monthKey)
        assertEquals(3, f.state().monthlyQuota?.creditsUsed)
    }

    @Test
    fun `last day exhaustion grants immediately and next Jalali month replaces allowance`() = runBlocking {
        val f = fixture()
        val lastDay = PersianCalendarUtils.jalaliToEpochMillis(1405, 1, 31)
        val nextMonth = PersianCalendarUtils.jalaliToEpochMillis(1405, 2, 1)
        f.moment = QuotaMoment(lastDay, PersianCalendarUtils.currentYearMonthKey(lastDay))
        f.seed(99)
        val repo = f.repository()
        assertTrue(repo.addTransaction("guest", "Income", 100, TransactionType.INCOME, "other_income",
            "account", "1405-01", lastDay, null, false).isSuccess)
        assertEquals(0, f.state().monthlyQuota?.creditsUsed)
        assertEquals("1405-01", f.state().monthlyQuota?.monthKey)
        assertTrue(repo.addTransactionsAtomically(listOf(draft(), draft())).isSuccess)
        f.moment = QuotaMoment(nextMonth, PersianCalendarUtils.currentYearMonthKey(nextMonth))
        assertTrue(repo.addTransactionsAtomically(listOf(draft())).isSuccess)
        assertEquals("1405-02", f.state().monthlyQuota?.monthKey)
        assertEquals(1, f.state().monthlyQuota?.creditsUsed)
        assertEquals(100, f.state().initialCreditsUsed)
    }

    @Test
    fun `conflicting identifiers within a batch reject the whole batch`() = runBlocking {
        val f = fixture()
        val before = f.seed()
        val repo = f.repository()
        val result = repo.addTransactionsAtomically(listOf(draft("same"), draft("same", "Different")))
        assertTrue(result.exceptionOrNull() is OperationIdConflict)
        assertEquals(before, f.state())
        assertTrue(repo.observeTransactions("guest").first().isEmpty())
    }

    @Test
    fun `transfer retry uses one credit and preserves its paired entries`() = runBlocking {
        val f = fixture()
        f.seed()
        val repo = f.repository()
        val from = FinanceAccount(id = "a", name = "A")
        val to = FinanceAccount(id = "b", name = "B")
        repeat(2) {
            assertTrue(repo.transferWithOperationId(from, to, 100, "1405-01", 1000, null, "transfer-1").isSuccess)
        }
        assertEquals(2, repo.observeTransactions("guest").first().size)
        assertEquals(1, f.state().initialCreditsUsed)
    }

    @Test
    fun `default repository remains unlimited and does not initialize entitlement`() = runBlocking {
        val f = fixture()
        val repo = LocalGuestFinanceRepository(f.prefs, null)
        assertTrue(repo.addTransactionsAtomically((1..150).map { draft() }).isSuccess)
        assertEquals(150, repo.observeTransactions("guest").first().size)
        assertEquals(EntitlementRead.Missing, f.store.read())
    }
}
