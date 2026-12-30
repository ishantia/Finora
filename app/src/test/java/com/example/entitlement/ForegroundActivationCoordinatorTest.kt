package com.example.entitlement

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.GuardStorage
import com.example.data.ProtectedStorageCoordinator
import com.example.update.AppUpdateManager
import com.example.util.AppLanguage
import com.example.util.AppPreferences
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Runnable
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.IOException
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicReference
import kotlin.coroutines.CoroutineContext

/**
 * Focused unit/Robolectric tests for Phase C [ForegroundActivationCoordinator],
 * [AppUpdateManager.capturePriorInstallEvidence], and [AppPreferences] read-only helpers.
 * Uses fake cipher / in-memory guard / fake snapshot store; does NOT validate real
 * AndroidKeyStore or physical devices.
 */
@RunWith(RobolectricTestRunner::class)
class ForegroundActivationCoordinatorTest {
    private lateinit var context: Context
    private val deviceHash = "a".repeat(64)

    private var currentEpoch = 1_000_000L
    private var currentElapsed = 10_000L
    private var currentBoot: String? = "boot-1"
    private var currentMonth = "1405-09"

    private val testClock = EntitlementClock {
        ClockReading(
            epochMillis = currentEpoch,
            elapsedRealtimeMillis = currentElapsed,
            bootIdentity = currentBoot,
            monthKey = currentMonth
        )
    }

    private val fakeCipher = object : EntitlementCipher {
        override fun encrypt(plaintext: String): String = "enc:$plaintext"
        override fun decrypt(envelope: String): String = when {
            envelope == "key_gone" -> throw EntitlementKeyUnavailableException("gone")
            envelope == "corrupt_ent" -> throw EntitlementInvalidEnvelopeException("corrupt")
            envelope.startsWith("enc:") -> envelope.removePrefix("enc:")
            else -> throw EntitlementInvalidEnvelopeException("bad")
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

    private class FakeGateway(
        var quarantined: Boolean = false,
        var readHandler: () -> EntitlementRead = { EntitlementRead.Missing },
        var activateHandler: () -> TrialActivationResult = {
            error("Unexpected trial activation call")
        }
    ) : EntitlementGateway {
        constructor(
            quarantined: Boolean = false,
            readResult: EntitlementRead,
            activateHandler: () -> TrialActivationResult = {
                error("Unexpected trial activation call")
            }
        ) : this(quarantined = quarantined, readHandler = { readResult }, activateHandler = activateHandler)

        val activateCalls = AtomicInteger(0)
        override val isQuarantined: Boolean get() = quarantined
        override fun readEntitlement(): EntitlementRead = readHandler()
        override fun activateTrialExplicitly(): TrialActivationResult {
            activateCalls.incrementAndGet()
            return activateHandler()
        }
    }

    private class FakeInstallEvidenceStore(
        var snapshotRead: AppUpdateManager.SnapshotReadResult = AppUpdateManager.SnapshotReadResult.Absent,
        var lastSeenCode: Int = -1,
        var pendingTarget: String = "",
        var persistResult: Boolean = true,
        var persistError: Throwable? = null
    ) : AppUpdateManager.InstallEvidenceStore {
        var persistedSnapshot: AppUpdateManager.PersistedInstallSnapshot? = null
        var persistCalls: Int = 0

        override fun readSnapshot(): AppUpdateManager.SnapshotReadResult = snapshotRead
        override fun readLastSeenVersionCode(): Int = lastSeenCode
        override fun readPendingUpdateTarget(): String = pendingTarget
        override fun persistSnapshot(snapshot: AppUpdateManager.PersistedInstallSnapshot): Boolean {
            persistCalls++
            persistError?.let { throw it }
            if (!persistResult) return false
            persistedSnapshot = snapshot
            snapshotRead = AppUpdateManager.SnapshotReadResult.Complete(snapshot)
            return true
        }
    }

    private class RecordingDispatcher(
        private val delegate: CoroutineDispatcher
    ) : CoroutineDispatcher() {
        val dispatchCount = AtomicInteger(0)
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            dispatchCount.incrementAndGet()
            delegate.dispatch(context, block)
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("finora_app_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        currentEpoch = 1_000_000L
        currentElapsed = 10_000L
        currentBoot = "boot-1"
        currentMonth = "1405-09"
    }

    @Test
    fun freshInstallEvidenceSurvivesFirstRunWritesAndRecreation() {
        val prefs = AppPreferences(context)
        assertFalse(prefs.hasStoredPreferences())
        assertFalse(prefs.isExplicitOnboardingCompleted())

        val first = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertTrue(first.isFreshInstall)
        assertFalse(first.isUpgrade)
        assertFalse(first.hadPriorInstall)
        assertFalse(first.isUncertain)
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.PERSISTED, first.persistenceStatus)
        assertEquals(-1, first.previousVersionCode)

        prefs.setLanguage(AppLanguage.EN)
        prefs.setOnboardingCompleted(true)
        assertTrue(prefs.hasStoredPreferences())
        assertTrue(prefs.isExplicitOnboardingCompleted())
        context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE)
            .edit()
            .putString("pending_update_target_version", "1.8.0")
            .commit()

        val recreated = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.REUSED_PERSISTED, recreated.persistenceStatus)
        assertTrue(recreated.isFreshInstall)
        assertFalse(recreated.isUpgrade)
        assertFalse(recreated.hadPriorInstall)
        assertFalse(recreated.isUncertain)
    }

    @Test
    fun existingStable172UpgradeIsDetectedAndDistinguishedFromFreshInstall() {
        context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("last_seen_version_code", 12)
            .commit()

        val evidence = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertTrue(evidence.isUpgrade)
        assertTrue(evidence.hadPriorInstall)
        assertFalse(evidence.isFreshInstall)
        assertFalse(evidence.isUncertain)
        assertEquals(12, evidence.previousVersionCode)

        // Valid upgrade snapshot is reused on recreation.
        val reused = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.REUSED_PERSISTED, reused.persistenceStatus)
        assertTrue(reused.isUpgrade)
        assertEquals(12, reused.previousVersionCode)

        // Subsequent version bump (13 -> 14) recaptures fresh evidence for version 14.
        context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE)
            .edit()
            .putInt("last_seen_version_code", 13)
            .commit()
        val nextUpdate = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 14,
            currentVersionName = "1.9.0"
        )
        assertTrue(nextUpdate.isUpgrade)
        assertEquals(13, nextUpdate.previousVersionCode)
    }

    @Test
    fun preChangelogLegacyDataWithoutVersionCodeIsDetectedAsUpgrade() {
        val prefs = AppPreferences(context)
        prefs.setUserDisplayName("Sara")

        val evidence = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertTrue(evidence.isUpgrade)
        assertTrue(evidence.hadPriorInstall)
        assertFalse(evidence.isFreshInstall)
        assertEquals(-1, evidence.previousVersionCode)

        val again = AppUpdateManager.capturePriorInstallEvidence(
            context = context,
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.REUSED_PERSISTED, again.persistenceStatus)
        assertTrue(again.isUpgrade)
        assertTrue(again.hadPriorInstall)
    }

    @Test
    fun incompleteSnapshotKeysAndDowngradeAndSameVersionAreHandledSafely() {
        val updatePrefs = context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE)

        // 1. Missing previousVersionCode key with prior flag=true and NO last_seen_version_code must NOT fabricate upgrade.
        updatePrefs.edit()
            .clear()
            .putInt("prior_install_captured_for_version_code", 12)
            .putBoolean("prior_install_captured_flag", true)
            .commit()
        val missingPrev = AppUpdateManager.capturePriorInstallEvidence(context, 12, "1.7.2")
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.INCOMPLETE_SNAPSHOT_UNCERTAIN, missingPrev.persistenceStatus)
        assertTrue(missingPrev.isUncertain)
        assertFalse(missingPrev.isUpgrade)
        assertFalse(missingPrev.isFreshInstall)

        // 2. Missing previousVersionCode key WITH authoritative last_seen_version_code=12 recovers as same-version launch.
        updatePrefs.edit().putInt("last_seen_version_code", 12).commit()
        val recoveredSame = AppUpdateManager.capturePriorInstallEvidence(context, 12, "1.7.2")
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.INCOMPLETE_SNAPSHOT_RECOVERED, recoveredSame.persistenceStatus)
        assertFalse(recoveredSame.isUncertain)
        assertFalse(recoveredSame.isUpgrade)
        assertFalse(recoveredSame.isFreshInstall)
        assertTrue(recoveredSame.hadPriorInstall)
        assertEquals(12, recoveredSame.previousVersionCode)

        // 3. Missing prior-install flag key triggers incomplete handling without fabricating upgrade.
        updatePrefs.edit()
            .clear()
            .putInt("prior_install_captured_for_version_code", 13)
            .putInt("prior_install_captured_prev_version_code", 12)
            .commit()
        val missingFlag = AppUpdateManager.capturePriorInstallEvidence(context, 13, "1.8.0")
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.INCOMPLETE_SNAPSHOT_UNCERTAIN, missingFlag.persistenceStatus)
        assertTrue(missingFlag.isUncertain)
        assertFalse(missingFlag.isUpgrade)

        // 4. Inconsistent snapshot (previousVersionCode=12, hadPriorInstall=false) rejected as incomplete.
        updatePrefs.edit()
            .clear()
            .putInt("prior_install_captured_for_version_code", 13)
            .putBoolean("prior_install_captured_flag", false)
            .putInt("prior_install_captured_prev_version_code", 12)
            .putInt("last_seen_version_code", 12)
            .commit()
        val inconsistent = AppUpdateManager.capturePriorInstallEvidence(context, 13, "1.8.0")
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.INCOMPLETE_SNAPSHOT_RECOVERED, inconsistent.persistenceStatus)
        assertTrue(inconsistent.isUpgrade)
        assertEquals(12, inconsistent.previousVersionCode)

        // 5. Downgrade (last_seen_version_code=14 -> current=13) is NOT an upgrade and NOT fresh.
        updatePrefs.edit()
            .clear()
            .putInt("last_seen_version_code", 14)
            .commit()
        val downgrade = AppUpdateManager.capturePriorInstallEvidence(context, 13, "1.8.0")
        assertFalse(downgrade.isUpgrade)
        assertFalse(downgrade.isFreshInstall)
        assertTrue(downgrade.hadPriorInstall)
        assertEquals(14, downgrade.previousVersionCode)
    }

    @Test
    fun uncertainEvidencePreservesPriorInstallAndBlocksFreshBaselineWrite() {
        val updatePrefs = context.getSharedPreferences("finora_update_prefs", Context.MODE_PRIVATE)
        val appPrefs = AppPreferences(context)

        // 1. Legacy financial data + incomplete snapshot + no last_seen_version_code:
        //    use capturePriorInstallEvidenceInternal so this test does NOT initialize the
        //    process-global ProtectedStorageCoordinator singleton with non-empty Robolectric prefs.
        //    Must preserve hadPriorInstall=true AND must NOT write last_seen_version_code when uncertain.
        val legacyStore = FakeInstallEvidenceStore(
            snapshotRead = AppUpdateManager.SnapshotReadResult.Incomplete("Missing required install snapshot key(s)"),
            lastSeenCode = -1
        )
        val legacyUncertain = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = legacyStore,
            priorDataProvider = { true },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertTrue(legacyUncertain.hadPriorInstall)
        assertTrue(legacyUncertain.isUncertain)
        assertFalse(legacyUncertain.isUpgrade)
        assertFalse(legacyUncertain.isFreshInstall)
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.INCOMPLETE_SNAPSHOT_UNCERTAIN, legacyUncertain.persistenceStatus)

        val changelogSuppressed = AppUpdateManager.evaluatePostUpdateWhatsNew(
            context = context,
            hasPriorInstallEvidence = legacyUncertain.hadPriorInstall && (legacyUncertain.isUpgrade || !legacyUncertain.isUncertain),
            currentVersionCode = 13,
            currentVersionName = "1.8.0",
            allowFreshBaselineWrite = !legacyUncertain.isUncertain
        )
        assertNull(changelogSuppressed)
        assertFalse(updatePrefs.contains("last_seen_version_code"))

        // 2. Existing onboarding preferences + incomplete snapshot preserves hadPriorInstall=true.
        appPrefs.setUserDisplayName("Mina")
        val onboardUncertain = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = legacyStore,
            priorDataProvider = { appPrefs.hasStoredPreferences() },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertTrue(onboardUncertain.hadPriorInstall)
        assertTrue(onboardUncertain.isUncertain)
        assertFalse(updatePrefs.contains("last_seen_version_code"))

        // 3. Fresh install + failed snapshot persistence must NOT write fresh last_seen_version_code baseline.
        context.getSharedPreferences("finora_app_preferences", Context.MODE_PRIVATE).edit().clear().commit()
        updatePrefs.edit().clear().commit()
        val failFreshStore = FakeInstallEvidenceStore(lastSeenCode = -1, persistResult = false)
        val failedFresh = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = failFreshStore,
            priorDataProvider = { false },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertTrue(failedFresh.isUncertain)
        assertFalse(failedFresh.hadPriorInstall)
        assertFalse(failedFresh.isFreshInstall)
        assertNull(
            AppUpdateManager.evaluatePostUpdateWhatsNew(
                context = context,
                hasPriorInstallEvidence = failedFresh.hadPriorInstall,
                currentVersionCode = 13,
                currentVersionName = "1.8.0",
                allowFreshBaselineWrite = !failedFresh.isUncertain
            )
        )
        assertFalse(updatePrefs.contains("last_seen_version_code"))

        // 4. Retry on clean store succeeds and THEN allows baseline write.
        failFreshStore.persistResult = true
        val retried = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = failFreshStore,
            priorDataProvider = { false },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertFalse(retried.isUncertain)
        assertTrue(retried.isFreshInstall)
        assertNull(
            AppUpdateManager.evaluatePostUpdateWhatsNew(
                context = context,
                hasPriorInstallEvidence = retried.hadPriorInstall,
                currentVersionCode = 13,
                currentVersionName = "1.8.0",
                allowFreshBaselineWrite = !retried.isUncertain
            )
        )
        assertEquals(13, updatePrefs.getInt("last_seen_version_code", -1))

        // 5. Same-version 13 -> 13 and downgrade 14 -> 13 leave last_seen_version_code unchanged.
        val sameStore = FakeInstallEvidenceStore(lastSeenCode = 13)
        val same = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = sameStore,
            priorDataProvider = { true },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertFalse(same.isUpgrade)
        assertFalse(same.isFreshInstall)
        assertTrue(same.hadPriorInstall)
        assertEquals(13, updatePrefs.getInt("last_seen_version_code", -1))

        updatePrefs.edit().clear().putInt("last_seen_version_code", 14).commit()
        val downStore = FakeInstallEvidenceStore(lastSeenCode = 14)
        val down = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = downStore,
            priorDataProvider = { true },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertFalse(down.isUpgrade)
        assertEquals(14, down.previousVersionCode)
        assertEquals(14, updatePrefs.getInt("last_seen_version_code", -1))
    }

    @Test
    fun snapshotPersistenceFailureAndExceptionAreFailSafeAndRetryable() {
        // 1. Fresh install where commit() returns false -> FAILED & uncertain, NOT definite fresh install or upgrade.
        val failFreshStore = FakeInstallEvidenceStore(lastSeenCode = -1, persistResult = false)
        val failFresh = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = failFreshStore,
            priorDataProvider = { false },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.FAILED, failFresh.persistenceStatus)
        assertTrue(failFresh.isUncertain)
        assertFalse(failFresh.isFreshInstall)
        assertFalse(failFresh.isUpgrade)
        assertNull(failFreshStore.persistedSnapshot)

        // 2. Subsequent capture after transient failure retries and succeeds cleanly.
        failFreshStore.persistResult = true
        val retryFresh = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = failFreshStore,
            priorDataProvider = { false },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.PERSISTED, retryFresh.persistenceStatus)
        assertFalse(retryFresh.isUncertain)
        assertTrue(retryFresh.isFreshInstall)
        assertNotNull(failFreshStore.persistedSnapshot)

        // 3. Upgrade where commit() returns false preserves upgrade evidence while marking uncertain.
        val failUpgradeStore = FakeInstallEvidenceStore(lastSeenCode = 12, persistResult = false)
        val failUpgrade = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = failUpgradeStore,
            priorDataProvider = { true },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.FAILED, failUpgrade.persistenceStatus)
        assertTrue(failUpgrade.isUncertain)
        assertTrue(failUpgrade.isUpgrade)
        assertTrue(failUpgrade.hadPriorInstall)
        assertEquals(12, failUpgrade.previousVersionCode)

        // 4. Persistence throwing exception fails safely without fabricating definite fresh install.
        val throwStore = FakeInstallEvidenceStore(
            lastSeenCode = -1,
            persistError = RuntimeException("simulated disk error")
        )
        val thrown = AppUpdateManager.capturePriorInstallEvidenceInternal(
            store = throwStore,
            priorDataProvider = { false },
            currentVersionCode = 13,
            currentVersionName = "1.8.0"
        )
        assertEquals(AppUpdateManager.InstallEvidencePersistenceStatus.FAILED, thrown.persistenceStatus)
        assertTrue(thrown.isUncertain)
        assertFalse(thrown.isFreshInstall)
        assertFalse(thrown.isUpgrade)
    }

    @Test
    fun refreshStatusBeforeCaptureDoesNotPolluteCapturedEvidence() {
        val gateway = FakeGateway(readResult = EntitlementRead.Missing)
        val coordinator = ForegroundActivationCoordinator(gateway, testClock)

        // Calling refreshStatus(null) before any capture must NOT latch synthetic fresh evidence.
        val early = coordinator.refreshStatus()
        assertNull(early.installEvidence)
        assertEquals(ForegroundEntitlementStatus.Uninitialized(eligibleForFreshFreeInit = false), early.status)

        // Later real evidence must still be accepted.
        val realUpgrade = AppUpdateManager.InstallEvidence(true, 12, true, false)
        val captured = coordinator.captureInstallEvidenceOnce { realUpgrade }
        assertEquals(realUpgrade, captured)

        // Subsequent different/synthetic evidence cannot overwrite real captured evidence.
        val syntheticFresh = AppUpdateManager.InstallEvidence(false, -1, false, true)
        val repeated = coordinator.captureInstallEvidenceOnce { syntheticFresh }
        assertEquals(realUpgrade, repeated)
        assertEquals(realUpgrade, coordinator.onForegroundResumed(syntheticFresh).installEvidence)
        assertEquals(0, gateway.activateCalls.get())
    }

    @Test
    fun concurrentRefreshAndCapturePreserveRealEvidence() {
        val gateway = FakeGateway(readResult = EntitlementRead.Missing)
        val coordinator = ForegroundActivationCoordinator(gateway, testClock)
        val realEvidence = AppUpdateManager.InstallEvidence(true, 12, true, false)
        val pool = Executors.newFixedThreadPool(4)
        val start = CountDownLatch(1)
        val done = CountDownLatch(4)
        try {
            repeat(2) {
                pool.submit {
                    start.await()
                    coordinator.refreshStatus()
                    done.countDown()
                }
            }
            repeat(2) {
                pool.submit {
                    start.await()
                    coordinator.captureInstallEvidenceOnce { realEvidence }
                    done.countDown()
                }
            }
            start.countDown()
            assertTrue(done.await(5, TimeUnit.SECONDS))
            assertEquals(realEvidence, coordinator.refreshStatus().installEvidence)
            assertEquals(0, gateway.activateCalls.get())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun captureInstallEvidenceOnceIsIdempotentAcrossRecreation() {
        val coordinator = ForegroundActivationCoordinator(FakeGateway(), testClock)
        val firstEvidence = AppUpdateManager.InstallEvidence(false, -1, false, true)
        val secondEvidence = AppUpdateManager.InstallEvidence(true, 12, true, false)

        assertEquals(firstEvidence, coordinator.captureInstallEvidenceOnce { firstEvidence })
        assertEquals(firstEvidence, coordinator.captureInstallEvidenceOnce { secondEvidence })
    }

    @Test
    fun uncertainEvidenceCanBeReplacedByDefiniteButDefiniteIsImmutable() {
        val gateway = FakeGateway(readResult = EntitlementRead.Missing)
        val coordinator = ForegroundActivationCoordinator(gateway, testClock)

        val failed = AppUpdateManager.InstallEvidence(
            hadPriorInstall = false,
            previousVersionCode = -1,
            isUpgrade = false,
            isFreshInstall = false,
            persistenceStatus = AppUpdateManager.InstallEvidencePersistenceStatus.FAILED,
            isUncertain = true
        )
        val incomplete = AppUpdateManager.InstallEvidence(
            hadPriorInstall = true,
            previousVersionCode = -1,
            isUpgrade = false,
            isFreshInstall = false,
            persistenceStatus = AppUpdateManager.InstallEvidencePersistenceStatus.INCOMPLETE_SNAPSHOT_UNCERTAIN,
            isUncertain = true
        )
        val persistedFresh = AppUpdateManager.InstallEvidence(
            hadPriorInstall = false,
            previousVersionCode = -1,
            isUpgrade = false,
            isFreshInstall = true,
            persistenceStatus = AppUpdateManager.InstallEvidencePersistenceStatus.PERSISTED,
            isUncertain = false
        )
        val persistedUpgrade = AppUpdateManager.InstallEvidence(
            hadPriorInstall = true,
            previousVersionCode = 12,
            isUpgrade = true,
            isFreshInstall = false,
            persistenceStatus = AppUpdateManager.InstallEvidencePersistenceStatus.PERSISTED,
            isUncertain = false
        )

        // UNCERTAIN -> UNCERTAIN keeps the first uncertain snapshot.
        assertEquals(failed, coordinator.captureInstallEvidenceOnce { failed })
        assertEquals(failed, coordinator.captureInstallEvidenceOnce { incomplete })
        assertEquals(failed, coordinator.refreshStatus().installEvidence)

        // FAILED -> PERSISTED replaces transient uncertainty with definite evidence.
        assertEquals(persistedFresh, coordinator.captureInstallEvidenceOnce { persistedFresh })
        assertEquals(persistedFresh, coordinator.refreshStatus().installEvidence)

        // PERSISTED -> FAILED must NOT downgrade definite evidence.
        assertEquals(persistedFresh, coordinator.captureInstallEvidenceOnce { failed })
        assertEquals(persistedFresh, coordinator.refreshStatus().installEvidence)

        // INCOMPLETE_SNAPSHOT_UNCERTAIN -> PERSISTED on a fresh coordinator.
        val coord2 = ForegroundActivationCoordinator(gateway, testClock)
        assertEquals(incomplete, coord2.captureInstallEvidenceOnce { incomplete })
        assertEquals(persistedUpgrade, coord2.captureInstallEvidenceOnce { persistedUpgrade })
        assertEquals(persistedUpgrade, coord2.refreshStatus().installEvidence)

        // Concurrent uncertain and definite captures on separate threads: definite MUST win.
        val coord3 = ForegroundActivationCoordinator(gateway, testClock)
        val bothEntered = CountDownLatch(2)
        val release = CountDownLatch(1)
        val pool = Executors.newFixedThreadPool(2)
        try {
            val f1 = pool.submit {
                coord3.captureInstallEvidenceOnce {
                    bothEntered.countDown()
                    release.await(5, TimeUnit.SECONDS)
                    failed
                }
            }
            val f2 = pool.submit {
                coord3.captureInstallEvidenceOnce {
                    bothEntered.countDown()
                    release.await(5, TimeUnit.SECONDS)
                    persistedUpgrade
                }
            }
            assertTrue(bothEntered.await(5, TimeUnit.SECONDS))
            release.countDown()
            f1.get(5, TimeUnit.SECONDS)
            f2.get(5, TimeUnit.SECONDS)
            assertEquals(persistedUpgrade, coord3.refreshStatus().installEvidence)
            assertEquals(0, gateway.activateCalls.get())
        } finally {
            pool.shutdownNow()
        }
    }

    @Test
    fun foregroundEventsFreeChoiceAndDismissalNeverActivateTrial() = runTest {
        val freeState = EntitlementState(
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 25,
            lastSeenEpochMillis = currentEpoch
        )
        val gateway = FakeGateway(readResult = EntitlementRead.Available(freeState))
        val coordinator = ForegroundActivationCoordinator(gateway, testClock)
        val evidence = AppUpdateManager.InstallEvidence(false, -1, false, true)

        val s1 = coordinator.onForegroundResumed(evidence)
        val s2 = coordinator.onForegroundResumed(evidence)
        assertEquals(s1, s2)
        val ready = s2.status as ForegroundEntitlementStatus.Ready
        assertTrue(ready.presentation.trialAvailable)
        assertEquals(75, ready.presentation.view.remainingCredits)
        assertEquals(0, gateway.activateCalls.get())

        val afterFree = coordinator.continueWithFree()
        assertNotNull(afterFree)
        assertEquals(ForegroundChoice.CONTINUE_WITH_FREE, afterFree!!.lastUserChoice)
        assertTrue((afterFree.status as ForegroundEntitlementStatus.Ready).presentation.trialAvailable)
        assertEquals(0, gateway.activateCalls.get())

        val afterDismiss = coordinator.dismissTrialOffer()
        assertNotNull(afterDismiss)
        assertEquals(ForegroundChoice.DISMISSED, afterDismiss!!.lastUserChoice)
        assertTrue((afterDismiss.status as ForegroundEntitlementStatus.Ready).presentation.trialAvailable)
        assertEquals(0, gateway.activateCalls.get())

        assertEquals(TrialActivationOutcome.NotConfirmed, coordinator.acceptTrialExplicitly(userConfirmed = false))
        assertEquals(0, gateway.activateCalls.get())

        val s3 = coordinator.onForegroundResumed(evidence)
        assertEquals(ForegroundChoice.DISMISSED, s3.lastUserChoice)
        assertEquals(0, gateway.activateCalls.get())
    }

    @Test
    fun staleRefreshCannotOverwriteNewerActivationAndDispatcherIsUsed() = runTest {
        val freeState = EntitlementState(
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 10,
            lastSeenEpochMillis = currentEpoch
        )
        val trialState = freeState.copy(
            protectedRevision = 2L,
            trialStartedAtMillis = currentEpoch,
            trialEndsAtMillis = currentEpoch + TRIAL_DURATION_MILLIS
        )
        val refreshEnteredRead = CountDownLatch(1)
        val allowRefreshToFinish = CountDownLatch(1)
        val currentState = AtomicReference(freeState)
        val firstRead = AtomicInteger(0)

        val gateway = FakeGateway(
            readHandler = {
                if (firstRead.incrementAndGet() == 1) {
                    refreshEnteredRead.countDown()
                    allowRefreshToFinish.await(5, TimeUnit.SECONDS)
                }
                EntitlementRead.Available(currentState.get())
            },
            activateHandler = {
                currentState.set(trialState)
                TrialActivationResult.Activated(trialState)
            }
        )

        val recordingDispatcher = RecordingDispatcher(Dispatchers.IO)
        val coordinator = ForegroundActivationCoordinator(gateway, testClock, ioDispatcher = recordingDispatcher)
        val evidence = AppUpdateManager.InstallEvidence(true, 12, true, false)

        // Start a foreground refresh that pauses after reading Free state.
        val refreshJob = async(Dispatchers.Default) {
            coordinator.onForegroundResumedAsync(evidence)
        }
        assertTrue(refreshEnteredRead.await(5, TimeUnit.SECONDS))

        // While refresh is paused, explicit activation commits the 7-day trial.
        val activated = coordinator.acceptTrialExplicitly(userConfirmed = true)
        assertTrue(activated is TrialActivationOutcome.Activated)

        // Now allow the stale Free refresh to finish; it MUST NOT overwrite the activated Trial state.
        allowRefreshToFinish.countDown()
        val refreshResult = refreshJob.await()
        assertEquals(EntitlementMode.TRIAL, (refreshResult.status as ForegroundEntitlementStatus.Ready).presentation.view.mode)
        val finalState = coordinator.sessionState.value!!.status as ForegroundEntitlementStatus.Ready
        assertEquals(EntitlementMode.TRIAL, finalState.presentation.view.mode)
        assertEquals(trialState.trialStartedAtMillis, finalState.entitlement.trialStartedAtMillis)
        assertTrue(recordingDispatcher.dispatchCount.get() >= 2)
    }

    @Test
    fun concurrentExplicitActivationsSerializeAndPreserveOriginalTimestamps() = runTest {
        val freeState = EntitlementState(
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 25,
            lastSeenEpochMillis = currentEpoch
        )
        val activatedRef = AtomicReference<EntitlementState?>(null)
        val pool = Executors.newFixedThreadPool(2)
        val dispatcher = pool.asCoroutineDispatcher()
        val gateway = FakeGateway(
            readHandler = { EntitlementRead.Available(activatedRef.get() ?: freeState) },
            activateHandler = {
                val existing = activatedRef.get()
                if (existing != null) {
                    TrialActivationResult.AlreadyActivated(existing)
                } else {
                    val created = freeState.copy(
                        protectedRevision = 2L,
                        trialStartedAtMillis = currentEpoch,
                        trialEndsAtMillis = currentEpoch + TRIAL_DURATION_MILLIS
                    )
                    activatedRef.set(created)
                    TrialActivationResult.Activated(created)
                }
            }
        )
        try {
            val coordinator = ForegroundActivationCoordinator(gateway, testClock, ioDispatcher = dispatcher)
            val d1 = async(dispatcher) { coordinator.acceptTrialExplicitly(userConfirmed = true) }
            val d2 = async(dispatcher) { coordinator.acceptTrialExplicitly(userConfirmed = true) }
            val outcomes = listOf(d1.await(), d2.await())

            assertEquals(1, outcomes.count { it is TrialActivationOutcome.Activated })
            assertEquals(1, outcomes.count { it is TrialActivationOutcome.AlreadyActivated })
            val state = (coordinator.sessionState.value!!.status as ForegroundEntitlementStatus.Ready).entitlement
            assertEquals(currentEpoch, state.trialStartedAtMillis)
            assertEquals(currentEpoch + TRIAL_DURATION_MILLIS, state.trialEndsAtMillis)
            assertEquals(25, state.initialCreditsUsed)
        } finally {
            dispatcher.close()
            pool.shutdownNow()
        }
    }

    @Test
    fun supersededAndCancelledRefreshesCannotOverwriteNewerState() = runTest {
        val freeOld = EntitlementState(
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 10,
            lastSeenEpochMillis = currentEpoch
        )
        val freeNew = freeOld.copy(protectedRevision = 2L, initialCreditsUsed = 25)
        val trialState = freeNew.copy(
            protectedRevision = 3L,
            trialStartedAtMillis = currentEpoch,
            trialEndsAtMillis = currentEpoch + TRIAL_DURATION_MILLIS
        )
        val oldEntered = CountDownLatch(1)
        val releaseOld = CountDownLatch(1)
        val readIndex = AtomicInteger(0)
        val pool = Executors.newFixedThreadPool(3)
        val dispatcher = pool.asCoroutineDispatcher()
        try {
            val gateway = FakeGateway(
                readHandler = {
                    val idx = readIndex.incrementAndGet()
                    if (idx == 1) {
                        oldEntered.countDown()
                        releaseOld.await(5, TimeUnit.SECONDS)
                        EntitlementRead.Available(freeOld)
                    } else {
                        EntitlementRead.Available(freeNew)
                    }
                },
                activateHandler = { TrialActivationResult.Activated(trialState) }
            )
            val coordinator = ForegroundActivationCoordinator(gateway, testClock, ioDispatcher = dispatcher)
            val evidence = AppUpdateManager.InstallEvidence(true, 12, true, false)

            // 1. Old refresh reads Free(used=10), pauses; newer refresh reads Free(used=25) and completes first.
            val oldJob = async(dispatcher) { coordinator.onForegroundResumedAsync(evidence) }
            assertTrue(oldEntered.await(5, TimeUnit.SECONDS))
            val newerSnap = coordinator.onForegroundResumedAsync(evidence)
            assertEquals(75, (newerSnap.status as ForegroundEntitlementStatus.Ready).presentation.view.remainingCredits)

            // Release old refresh; it MUST NOT overwrite newer Free(used=25) snapshot.
            releaseOld.countDown()
            oldJob.await()
            val afterOld = coordinator.sessionState.value!!.status as ForegroundEntitlementStatus.Ready
            assertEquals(25, afterOld.entitlement.initialCreditsUsed)

            // 2. Cancelled in-flight refresh must NOT publish over existing state and must throw CancellationException.
            val cancelEntered = CountDownLatch(1)
            val releaseCancel = CountDownLatch(1)
            val cancelGateway = FakeGateway(
                readHandler = {
                    cancelEntered.countDown()
                    releaseCancel.await(5, TimeUnit.SECONDS)
                    EntitlementRead.Available(freeOld)
                }
            )
            val cancelCoord = ForegroundActivationCoordinator(cancelGateway, testClock, ioDispatcher = dispatcher)
            val cancelJob = async(dispatcher) { cancelCoord.onForegroundResumedAsync(evidence) }
            assertTrue(cancelEntered.await(5, TimeUnit.SECONDS))
            cancelJob.cancel()
            releaseCancel.countDown()
            var cancelledThrown = false
            try {
                cancelJob.await()
            } catch (_: CancellationException) {
                cancelledThrown = true
            }
            assertTrue(cancelledThrown)
            assertNull(cancelCoord.sessionState.value)

            // 3. Durable activation followed by caller cancellation leaves committed + published state consistent.
            val actEntered = CountDownLatch(1)
            val releaseAct = CountDownLatch(1)
            val persistedRef = AtomicReference(freeNew)
            val actGateway = FakeGateway(
                readHandler = { EntitlementRead.Available(persistedRef.get()) },
                activateHandler = {
                    actEntered.countDown()
                    releaseAct.await(5, TimeUnit.SECONDS)
                    persistedRef.set(trialState)
                    TrialActivationResult.Activated(trialState)
                }
            )
            val actCoord = ForegroundActivationCoordinator(actGateway, testClock, ioDispatcher = dispatcher)
            val actJob = async(dispatcher) { actCoord.acceptTrialExplicitly(userConfirmed = true) }
            assertTrue(actEntered.await(5, TimeUnit.SECONDS))
            actJob.cancel()
            releaseAct.countDown()
            var actCancelled = false
            try {
                actJob.await()
            } catch (_: CancellationException) {
                actCancelled = true
            }
            assertTrue(actCancelled)
            assertEquals(trialState.trialStartedAtMillis, persistedRef.get().trialStartedAtMillis)
            val published = actCoord.sessionState.value!!.status as ForegroundEntitlementStatus.Ready
            assertEquals(EntitlementMode.TRIAL, published.presentation.view.mode)
            assertEquals(trialState.trialStartedAtMillis, published.entitlement.trialStartedAtMillis)
        } finally {
            dispatcher.close()
            pool.shutdownNow()
        }
    }

    @Test
    fun unavailableAndQuarantinedEntitlementFailClosed() = runTest {
        val unavailableCases = listOf(
            EntitlementRead.UnavailableKey("missing"),
            EntitlementRead.Invalid("corrupt"),
            EntitlementRead.MissingExpected,
            EntitlementRead.DeviceMismatch,
            EntitlementRead.TemporaryStorageError("io")
        )
        for (read in unavailableCases) {
            val gateway = FakeGateway(readResult = read)
            val coordinator = ForegroundActivationCoordinator(gateway, testClock)
            val evidence = AppUpdateManager.InstallEvidence(true, 12, true, false)
            val snap = coordinator.onForegroundResumed(evidence)
            assertEquals(ForegroundEntitlementStatus.Unavailable(read), snap.status)
            assertEquals(
                TrialActivationOutcome.BlockedUnavailable(read),
                coordinator.acceptTrialExplicitly(userConfirmed = true)
            )
            assertEquals(0, gateway.activateCalls.get())
        }

        val quarantinedGateway = FakeGateway(
            quarantined = true,
            readResult = EntitlementRead.UncertainCommit("pending cold restart")
        )
        val quarantinedCoord = ForegroundActivationCoordinator(quarantinedGateway, testClock)
        val qSnap = quarantinedCoord.onForegroundResumed(AppUpdateManager.InstallEvidence(true, 12, true, false))
        assertTrue(qSnap.isQuarantined)
        assertTrue(quarantinedCoord.acceptTrialExplicitly(userConfirmed = true) is TrialActivationOutcome.StorageQuarantined)
        assertEquals(0, quarantinedGateway.activateCalls.get())
    }

    @Test
    fun cancellationDuringRefreshAndActivationIsRethrown() = runTest {
        // 1. Cancellation during refresh.
        val refreshGateway = FakeGateway(readHandler = { throw CancellationException("refresh cancelled") })
        val refreshCoord = ForegroundActivationCoordinator(refreshGateway, testClock)
        var refreshRethrown = false
        try {
            refreshCoord.refreshStatusAsync()
        } catch (_: CancellationException) {
            refreshRethrown = true
        }
        assertTrue(refreshRethrown)

        // 2. Cancellation during activation.
        val activateGateway = FakeGateway(
            readResult = EntitlementRead.Available(
                EntitlementState(deviceHash = deviceHash, lastSeenEpochMillis = currentEpoch)
            ),
            activateHandler = { throw CancellationException("activation cancelled") }
        )
        val activateCoord = ForegroundActivationCoordinator(activateGateway, testClock)
        var activateRethrown = false
        try {
            activateCoord.acceptTrialExplicitly(userConfirmed = true)
        } catch (_: CancellationException) {
            activateRethrown = true
        }
        assertTrue(activateRethrown)
    }

    @Test
    fun explicitActivationWithRealStorageCoordinatorPreservesLedgerAndQuotaAndIsIdempotent() = runTest {
        val prefsName = "finora_phase_c_${UUID.randomUUID().toString().replace("-", "")}"
        val tempDir = File(context.cacheDir, prefsName).apply { mkdirs() }
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val store = EntitlementStore(fakeCipher)

        val existingTx = """[{"id":"legacy_tx_1","title":"Rent","amount":50000,"type":"EXPENSE","categoryId":"housing","accountId":"acc1","yearMonth":"1405-09","dateEpochMillis":900000}]"""
        val freeState = EntitlementState(
            schemaVersion = 1,
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 25,
            lastSeenEpochMillis = currentEpoch
        )
        prefs.edit()
            .putString(ProtectedStorageCoordinator.KEY_TRANSACTIONS, existingTx)
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, store.encryptState(freeState))
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, "1")
            .putString(ProtectedStorageCoordinator.KEY_INITIALIZED, "1")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "1")
            .commit()

        val guard = MemoryGuard()
        fun makeStorageCoordinator() = ProtectedStorageCoordinator(
            prefs = prefs,
            backingXml = File(tempDir, "$prefsName.xml"),
            backupXml = File(tempDir, "$prefsName.xml.bak"),
            guardStorage = guard,
            entitlementStore = store,
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )

        val evidence = AppUpdateManager.InstallEvidence(true, 12, true, false)
        val storage1 = makeStorageCoordinator()
        val fg1 = ForegroundActivationCoordinator(CoordinatorEntitlementGateway(storage1), testClock)

        // Passive resume and Free choice do not mutate entitlement or guard.
        fg1.onForegroundResumedAsync(evidence)
        fg1.continueWithFree()
        val stillFree = storage1.readEntitlement() as EntitlementRead.Available
        assertNull(stillFree.state.trialStartedAtMillis)
        assertEquals(25, stillFree.state.initialCreditsUsed)
        assertFalse(guard.hasGuard())

        val activated = fg1.acceptTrialExplicitly(userConfirmed = true) as TrialActivationOutcome.Activated
        assertEquals(25, activated.state.initialCreditsUsed)
        assertEquals(currentEpoch, activated.state.trialStartedAtMillis)
        assertEquals(currentEpoch + TRIAL_DURATION_MILLIS, activated.state.trialEndsAtMillis)
        assertEquals(604_800_000L, activated.state.trialEndsAtMillis!! - activated.state.trialStartedAtMillis!!)
        assertEquals(existingTx, prefs.getString(ProtectedStorageCoordinator.KEY_TRANSACTIONS, null))

        // Simulate process recreation with new coordinator instance and later clock.
        currentEpoch += 120_000L
        currentElapsed += 120_000L
        val storage2 = makeStorageCoordinator()
        val fg2 = ForegroundActivationCoordinator(CoordinatorEntitlementGateway(storage2), testClock)
        val repeat = fg2.acceptTrialExplicitly(userConfirmed = true) as TrialActivationOutcome.AlreadyActivated
        assertEquals(activated.state.trialStartedAtMillis, repeat.state.trialStartedAtMillis)
        assertEquals(activated.state.trialEndsAtMillis, repeat.state.trialEndsAtMillis)
        assertEquals(25, repeat.state.initialCreditsUsed)
        assertEquals(existingTx, prefs.getString(ProtectedStorageCoordinator.KEY_TRANSACTIONS, null))

        val qStorage = ProtectedStorageCoordinator(
            prefs = prefs,
            backingXml = File(tempDir, "$prefsName.xml"),
            backupXml = File(tempDir, "$prefsName.xml.bak"),
            guardStorage = MemoryGuard().apply { content = "{tampered" },
            entitlementStore = store,
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        val qFg = ForegroundActivationCoordinator(CoordinatorEntitlementGateway(qStorage), testClock)
        assertTrue(qFg.acceptTrialExplicitly(userConfirmed = true) is TrialActivationOutcome.StorageQuarantined)
    }

    @Test
    fun appPreferencesDoesNotBecomeTrialOrEntitlementAuthority() {
        val prefs = AppPreferences(context)
        prefs.setOnboardingCompleted(true)
        assertTrue(prefs.isOnboardingCompleted())
        val rawKeys = context.getSharedPreferences("finora_app_preferences", Context.MODE_PRIVATE).all.keys
        assertTrue(rawKeys.none { it.contains("trial", ignoreCase = true) || it.contains("entitlement", ignoreCase = true) || it.contains("quota", ignoreCase = true) })
    }
}
