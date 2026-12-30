package com.example.data

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.entitlement.ClockReading
import com.example.entitlement.EntitlementCipher
import com.example.entitlement.EntitlementClock
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementStore
import com.example.model.AccountType
import com.example.model.CurrencyUnit
import com.example.model.FinanceAccount
import com.example.model.TransactionType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.util.UUID

/**
 * Focused Robolectric tests for [LocalGuestFinanceRepository] on top of [ProtectedStorageCoordinator].
 * Uses a fake cipher and in-memory guard storage; NOT executed locally.
 */
@RunWith(RobolectricTestRunner::class)
class LocalGuestFinanceRepositoryQuotaTest {
    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var prefsName: String
    private val deviceHash = "a".repeat(64)

    private val testClock = EntitlementClock {
        ClockReading(
            epochMillis = 1_000_000L,
            elapsedRealtimeMillis = 5_000L,
            bootIdentity = "boot-1",
            monthKey = "1405-09"
        )
    }

    private val fakeCipher = object : EntitlementCipher {
        override fun encrypt(plaintext: String): String = "enc:$plaintext"
        override fun decrypt(envelope: String): String = when {
            envelope == "key_gone" -> throw com.example.entitlement.EntitlementKeyUnavailableException("gone")
            envelope.startsWith("enc:") -> envelope.removePrefix("enc:")
            else -> throw com.example.entitlement.EntitlementInvalidEnvelopeException("bad")
        }
    }

    private class MemoryGuard : GuardStorage {
        override val directorySyncSupported: Boolean = true
        var content: String? = null
        override fun hasGuard(): Boolean = content != null
        override fun hasTempArtifact(): Boolean = false
        override fun readGuard(): String = content ?: throw IOException("empty")
        override fun writeGuardDurable(content: String) { this.content = content }
        override fun deleteGuardIdempotent() { this.content = null }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefsName = "finora_repo_test_${UUID.randomUUID().toString().replace("-", "")}"
        tempDir = File(context.cacheDir, prefsName).apply { mkdirs() }
    }

    private fun newRepo(
        commitEditor: (android.content.SharedPreferences.Editor) -> Boolean = { it.commit() }
    ): Pair<LocalGuestFinanceRepository, ProtectedStorageCoordinator> {
        val coord = ProtectedStorageCoordinator(
            prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
            backingXml = File(tempDir, "$prefsName.xml"),
            backupXml = File(tempDir, "$prefsName.xml.bak"),
            guardStorage = MemoryGuard(),
            entitlementStore = EntitlementStore(fakeCipher),
            clock = testClock,
            deviceHashProvider = { deviceHash },
            commitEditor = commitEditor
        )
        return LocalGuestFinanceRepository(coord) to coord
    }

    @Test
    fun legacyUpgradePreservesTransactionsWithoutChargingHistoricalData() = runTest {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(
                LocalGuestFinanceRepository.KEY_TRANSACTIONS,
                """[{"id":"legacy_1","title":"Old Rent","amount":50000,"type":"EXPENSE","categoryId":"housing","accountId":"guest_acc_bank","yearMonth":"1405-08","dateEpochMillis":900000}]"""
            )
            .commit()

        val (repo, coord) = newRepo()
        assertEquals(1, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(EntitlementRead.Missing, coord.readEntitlement())

        // Adding one new transaction initializes Free and charges only 1 (historical tx costs 0).
        val addRes = repo.addTransaction(
            LocalGuestFinanceRepository.GUEST_UID,
            "Coffee", 10_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_000L, null, false
        )
        assertTrue(addRes.isSuccess)
        val ent = coord.readEntitlement() as EntitlementRead.Available
        assertEquals(1, ent.state.initialCreditsUsed)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
    }

    @Test
    fun transferConsumesOneLogicalCreditAndEnforcesIdempotencyAndConflict() = runTest {
        val (repo, coord) = newRepo()
        assertTrue(repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN).isSuccess)

        val acc1 = FinanceAccount("acc1", LocalGuestFinanceRepository.GUEST_UID, "Bank", AccountType.BANK.raw, 0L, "#0D5C4D", "bank")
        val acc2 = FinanceAccount("acc2", LocalGuestFinanceRepository.GUEST_UID, "Cash", AccountType.CASH.raw, 0L, "#C68B2C", "wallet")

        assertTrue(repo.transferWithOperationId(acc1, acc2, 50_000L, "1405-09", 1_000_000L, "note", "tr-1").isSuccess)
        val ent = coord.readEntitlement() as EntitlementRead.Available
        assertEquals(1, ent.state.initialCreditsUsed)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)

        // Duplicate opId is ignored with zero extra credit charge.
        assertTrue(repo.transferWithOperationId(acc1, acc2, 50_000L, "1405-09", 1_000_000L, "note", "tr-1").isSuccess)
        assertEquals(1, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)

        // Conflicting payload for same opId is rejected.
        val conflict = repo.transferWithOperationId(acc1, acc2, 99_000L, "1405-09", 1_000_000L, "note", "tr-1")
        assertTrue(conflict.exceptionOrNull() is OperationIdConflictException)
    }

    @Test
    fun failedCommitBlocksSubsequentWritesAndDoesNotPublishFlows() = runTest {
        var fail = false
        val (repo, _) = newRepo { ed -> if (fail) false else ed.commit() }
        assertTrue(repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN).isSuccess)

        fail = true
        val res = repo.addTransaction(
            LocalGuestFinanceRepository.GUEST_UID,
            "Lunch", 20_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_000L, null, false
        )
        assertTrue(res.exceptionOrNull() is StorageQuarantinedException)
        assertTrue(repo.isStorageQuarantined)
        assertEquals(0, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)

        // Even after underlying storage recovers, same process remains quarantined.
        fail = false
        val retry = repo.addTransaction(
            LocalGuestFinanceRepository.GUEST_UID,
            "Lunch", 20_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_000L, null, false
        )
        assertTrue(retry.exceptionOrNull() is StorageQuarantinedException)
    }

    @Test
    fun malformedAccountsJsonFailsClosedWithoutOverwritingData() = runTest {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        prefs.edit().putString(LocalGuestFinanceRepository.KEY_ACCOUNTS, "{broken-json").commit()

        val (repo, _) = newRepo()
        assertTrue(repo.isStorageQuarantined)

        val setup = repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN)
        assertTrue(setup.exceptionOrNull() is StorageQuarantinedException)
        assertEquals("{broken-json", prefs.getString(LocalGuestFinanceRepository.KEY_ACCOUNTS, null))
    }

    @Test
    fun repeatedInitialUserSetupIsNoOpAndDoesNotBumpRevision() = runTest {
        val (repo, coord) = newRepo()
        assertTrue(repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN).isSuccess)
        val rev1 = coord.snapshot()[ProtectedStorageCoordinator.KEY_PROTECTED_REVISION]
        assertTrue(repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN).isSuccess)
        val rev2 = coord.snapshot()[ProtectedStorageCoordinator.KEY_PROTECTED_REVISION]
        assertEquals(rev1, rev2)
        assertFalse(repo.isStorageQuarantined)
    }

    @Test
    fun batchOperationMarkersHandleRetriesReorderingOverlapAndConflicts() = runTest {
        val (repo, coord) = newRepo()
        assertTrue(repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN).isSuccess)

        val d1 = LocalTransactionDraft("Item 1", 10_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_000L, null, false, operationId = "sms:1")
        val d2 = LocalTransactionDraft("Item 2", 20_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_100L, null, false, operationId = "sms:2")
        val d3 = LocalTransactionDraft("Item 3", 30_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_200L, null, false, operationId = "sms:3")

        // 1. Original batch commits 2 items, charges 2, and writes independent per-op markers.
        assertTrue(repo.addTransactionsAtomically(listOf(d1, d2)).isSuccess)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(2, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)
        assertTrue(repo.hasCommittedOperation("sms:1").getOrThrow())
        assertTrue(repo.hasCommittedOperation("sms:2").getOrThrow())

        // 2. Identical batch retry is a no-op.
        assertTrue(repo.addTransactionsAtomically(listOf(d1, d2)).isSuccess)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(2, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)

        // 3. Reordered retry is a no-op.
        assertTrue(repo.addTransactionsAtomically(listOf(d2, d1)).isSuccess)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(2, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)

        // 4. Individual retry of one member is a no-op.
        assertTrue(repo.addTransactionsAtomically(listOf(d1)).isSuccess)
        assertEquals(2, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(2, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)

        // 5. Partially overlapping batch commits only the new member and charges only 1.
        assertTrue(repo.addTransactionsAtomically(listOf(d2, d3)).isSuccess)
        assertEquals(3, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(3, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)
        assertTrue(repo.hasCommittedOperation("sms:3").getOrThrow())

        // 6. Conflicting payload under an existing opId fails with zero writes/charges.
        val d4 = LocalTransactionDraft("Item 4", 40_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_300L, null, false, operationId = "sms:4")
        val conflict = repo.addTransactionsAtomically(listOf(d4, d1.copy(amount = 99_999L)))
        assertTrue(conflict.exceptionOrNull() is OperationIdConflictException)
        assertEquals(3, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(3, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)
        assertFalse(repo.hasCommittedOperation("sms:4").getOrThrow())

        // 7. Restore batch consumes zero quota while preserving independent markers.
        val r1 = LocalTransactionDraft("Restore 1", 5_000L, TransactionType.INCOME, "other_income", "guest_acc_bank", "1405-08", 900_000L, null, false, operationId = "restore:1")
        assertTrue(repo.restoreTransactionsAtomically(listOf(r1)).isSuccess)
        assertEquals(4, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(3, (coord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)
        assertTrue(repo.hasCommittedOperation("restore:1").getOrThrow())
    }

    @Test
    fun failedBatchCommitLeavesNoPartialRowsOrQuotaAndRetrySucceeds() = runTest {
        var fail = true
        val (repo, coord) = newRepo { ed -> if (fail) false else ed.commit() }
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val store = EntitlementStore(fakeCipher)
        val initial = com.example.entitlement.EntitlementState(
            schemaVersion = 1,
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 0,
            lastSeenEpochMillis = 1_000_000L
        )
        prefs.edit()
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, store.encryptState(initial))
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, "1")
            .putString(ProtectedStorageCoordinator.KEY_INITIALIZED, "1")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "1")
            .commit()

        val d1 = LocalTransactionDraft("B1", 10_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_000L, null, false, operationId = "batch:1")
        val d2 = LocalTransactionDraft("B2", 20_000L, TransactionType.EXPENSE, "food", "guest_acc_bank", "1405-09", 1_000_100L, null, false, operationId = "batch:2")

        // Simulated commit failure returns false without mutating disk (matches Robolectric/failed commit BEFORE).
        val failRes = repo.addTransactionsAtomically(listOf(d1, d2))
        assertTrue(failRes.exceptionOrNull() is StorageQuarantinedException)
        assertEquals(0, repo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertFalse(prefs.contains(ProtectedStorageCoordinator.KEY_TRANSACTIONS))

        // On a clean coordinator with working commit, retrying the batch commits both rows and charges 2.
        fail = false
        val retryName = "finora_repo_retry_${UUID.randomUUID().toString().replace("-", "")}"
        val retryCoord = ProtectedStorageCoordinator(
            prefs = context.getSharedPreferences(retryName, Context.MODE_PRIVATE),
            backingXml = File(tempDir, "$retryName.xml"),
            backupXml = File(tempDir, "$retryName.xml.bak"),
            guardStorage = MemoryGuard(),
            entitlementStore = store,
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        val retryRepo = LocalGuestFinanceRepository(retryCoord)
        assertTrue(retryRepo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN).isSuccess)
        assertTrue(retryRepo.addTransactionsAtomically(listOf(d1, d2)).isSuccess)
        assertEquals(2, retryRepo.observeTransactions(LocalGuestFinanceRepository.GUEST_UID).first().size)
        assertEquals(2, (retryCoord.readEntitlement() as EntitlementRead.Available).state.initialCreditsUsed)
    }

    @Test
    fun entitlementUnavailableBlocksNewAccountsAndBudgetsButAllowsEditsAndDeletes() = runTest {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(
                LocalGuestFinanceRepository.KEY_ACCOUNTS,
                """[{"id":"acc_existing","name":"Main","accountType":"BANK","initialBalance":0,"colorHex":"#0D5C4D","iconKey":"bank"}]"""
            )
            .putString(
                LocalGuestFinanceRepository.KEY_BUDGETS,
                """[{"id":"1405-09_food","categoryId":"food","yearMonth":"1405-09","limitAmount":100000}]"""
            )
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, "key_gone")
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, "1")
            .putString(ProtectedStorageCoordinator.KEY_INITIALIZED, "1")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "1")
            .commit()

        val (repo, coord) = newRepo()
        assertTrue(coord.readEntitlement() is EntitlementRead.UnavailableKey)

        // New account & new budget creation are blocked.
        val newAcc = repo.saveAccount(LocalGuestFinanceRepository.GUEST_UID, null, "New", AccountType.CASH, 0L, "#C68B2C")
        assertTrue(newAcc.exceptionOrNull() is EntitlementUnavailableException)
        val newBudget = repo.upsertBudget(LocalGuestFinanceRepository.GUEST_UID, "housing", "1405-09", 500_000L)
        assertTrue(newBudget.exceptionOrNull() is EntitlementUnavailableException)
        assertEquals("key_gone", prefs.getString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, null))

        // Editing existing account & budget succeeds without overwriting unavailable ciphertext.
        assertTrue(repo.saveAccount(LocalGuestFinanceRepository.GUEST_UID, "acc_existing", "Updated", AccountType.BANK, 100L, "#0D5C4D").isSuccess)
        assertTrue(repo.upsertBudget(LocalGuestFinanceRepository.GUEST_UID, "food", "1405-09", 200_000L).isSuccess)
        assertEquals("key_gone", prefs.getString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, null))
        assertEquals("1", prefs.getString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, null))

        // Deleting existing account & budget succeeds.
        assertTrue(repo.deleteAccount(LocalGuestFinanceRepository.GUEST_UID, "acc_existing").isSuccess)
        assertTrue(repo.deleteBudget(LocalGuestFinanceRepository.GUEST_UID, "1405-09_food").isSuccess)
        assertEquals("key_gone", prefs.getString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, null))
    }

    @Test
    fun cancellationExceptionIsRethrownRatherThanWrappedInResult() = runTest {
        val cancellingCoord = ProtectedStorageCoordinator(
            prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
            backingXml = File(tempDir, "$prefsName.xml"),
            backupXml = File(tempDir, "$prefsName.xml.bak"),
            guardStorage = MemoryGuard(),
            entitlementStore = EntitlementStore(fakeCipher),
            clock = { throw CancellationException("cancelled") },
            deviceHashProvider = { deviceHash }
        )
        val repo = LocalGuestFinanceRepository(cancellingCoord)
        var caughtCancellation = false
        try {
            repo.ensureInitialUserSetup(LocalGuestFinanceRepository.GUEST_UID, "Ali", CurrencyUnit.TOMAN)
        } catch (_: CancellationException) {
            caughtCancellation = true
        }
        assertTrue(caughtCancellation)
    }
}
