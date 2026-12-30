package com.example.data

import android.content.Context
import android.system.ErrnoException
import android.system.OsConstants
import androidx.test.core.app.ApplicationProvider
import com.example.entitlement.ClockReading
import com.example.entitlement.DeviceIdentity
import com.example.entitlement.EntitlementCipher
import com.example.entitlement.EntitlementClock
import com.example.entitlement.EntitlementRead
import com.example.entitlement.EntitlementState
import com.example.entitlement.EntitlementStore
import com.example.entitlement.MonthlyQuota
import com.example.entitlement.TRIAL_DURATION_MILLIS
import com.example.entitlement.TrialActivationResult
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.File
import java.io.FileDescriptor
import java.io.IOException
import java.util.UUID

/**
 * Focused unit/Robolectric tests for Phase B commit guard and storage coordinator.
 * Uses a fake [EntitlementCipher] and in-memory [GuardStorage]; does NOT validate real
 * AndroidKeyStore behavior or power-loss durability on physical filesystems.
 */
@RunWith(RobolectricTestRunner::class)
class CommitGuardAndCoordinatorTest {
    private lateinit var context: Context
    private lateinit var tempDir: File
    private lateinit var prefsName: String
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
            envelope == "key_gone" -> throw com.example.entitlement.EntitlementKeyUnavailableException("gone")
            envelope == "corrupt_ent" -> throw com.example.entitlement.EntitlementInvalidEnvelopeException("corrupt")
            envelope.startsWith("enc:") -> envelope.removePrefix("enc:")
            else -> throw com.example.entitlement.EntitlementInvalidEnvelopeException("bad")
        }
    }

    private class FakeGuardStorage : GuardStorage {
        override var directorySyncSupported: Boolean = true
        var guardContent: String? = null
        var tempPresent: Boolean = false
        var failWrite: Boolean = false
        var failDelete: Boolean = false
        var deleteCalls: Int = 0

        override fun hasGuard(): Boolean = guardContent != null
        override fun hasTempArtifact(): Boolean = tempPresent
        override fun readGuard(): String = guardContent ?: throw IOException("No guard")
        override fun writeGuardDurable(content: String) {
            if (failWrite) throw IOException("Simulated guard write failure")
            guardContent = content
        }
        override fun deleteGuardIdempotent() {
            deleteCalls++
            if (failDelete) throw IOException("Simulated guard delete failure")
            guardContent = null
        }
    }

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        prefsName = "finora_coord_test_${UUID.randomUUID().toString().replace("-", "")}"
        tempDir = File(context.cacheDir, prefsName).apply { mkdirs() }
        currentEpoch = 1_000_000L
        currentElapsed = 10_000L
        currentBoot = "boot-1"
        currentMonth = "1405-09"
    }

    private fun newCoordinator(
        guard: GuardStorage = FakeGuardStorage(),
        backingXml: File = File(tempDir, "$prefsName.xml"),
        backupXml: File = File(tempDir, "$prefsName.xml.bak"),
        commitEditor: (android.content.SharedPreferences.Editor) -> Boolean = { it.commit() },
        deviceHashProvider: () -> String? = { deviceHash }
    ): ProtectedStorageCoordinator = ProtectedStorageCoordinator(
        prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE),
        backingXml = backingXml,
        backupXml = backupXml,
        guardStorage = guard,
        entitlementStore = EntitlementStore(fakeCipher),
        clock = testClock,
        deviceHashProvider = deviceHashProvider,
        commitEditor = commitEditor
    )

    @Test
    fun guardRecordRoundTripsAndRejectsTampering() {
        val markerId = "5".repeat(64)
        val markerPayload = "6".repeat(64)
        val record = CommitGuardRecord(
            operationIdHash = "1".repeat(64),
            operationFingerprint = "2".repeat(64),
            previousRevision = 3L,
            proposedRevision = 4L,
            beforeFingerprint = "3".repeat(64),
            afterFingerprint = "4".repeat(64),
            initializing = true,
            expectsMarker = true,
            expectedMarkers = mapOf(markerId to markerPayload)
        )
        val encoded = record.encodeEnvelope()
        assertEquals(record, CommitGuardRecord.decodeEnvelope(encoded))
        val envelopeJson = JSONObject(encoded)
        val originalPayload = envelopeJson.getString("payload")
        val tamperedPayload = JSONObject(originalPayload).apply {
            put("initializing", false)
        }.toString()
        assertNotEquals(originalPayload, tamperedPayload)
        val tamperedEnvelope = envelopeJson.put("payload", tamperedPayload).toString()
        assertThrows(IllegalArgumentException::class.java) {
            CommitGuardRecord.decodeEnvelope(tamperedEnvelope)
        }
        assertThrows(IllegalArgumentException::class.java) {
            CommitGuardRecord.decodeEnvelope("{}")
        }
    }

    @Test
    fun canonicalFingerprintAndRecoveryDecisionsAreStrict() {
        val m1 = mapOf("a" to "1", "b" to "2")
        val m2 = mapOf("b" to "2", "a" to "1")
        assertEquals(computeStateFingerprint(m1), computeStateFingerprint(m2))
        assertNotEquals(computeStateFingerprint(mapOf("a" to "12")), computeStateFingerprint(mapOf("a" to "1", "b" to "2")))

        val guard = CommitGuardRecord(
            operationIdHash = "1".repeat(64),
            operationFingerprint = "2".repeat(64),
            previousRevision = 3L,
            proposedRevision = 4L,
            beforeFingerprint = "a".repeat(64),
            afterFingerprint = "b".repeat(64),
            initializing = false,
            expectsMarker = true
        )
        assertEquals(RecoveryDecision.BEFORE, resolveRecoveryDecision("a".repeat(64), 3L, guard))
        assertEquals(RecoveryDecision.AFTER, resolveRecoveryDecision("b".repeat(64), 4L, guard))
        assertEquals(RecoveryDecision.AMBIGUOUS, resolveRecoveryDecision("b".repeat(64), 3L, guard))
        assertEquals(RecoveryDecision.AMBIGUOUS, resolveRecoveryDecision("c".repeat(64), 4L, guard))
    }

    @Test
    fun emptyPrefsWithExistingBackingFileQuarantines() {
        val backing = File(tempDir, "$prefsName.xml").apply { writeText("<corrupt/>") }
        val coord = newCoordinator(backingXml = backing)
        assertTrue(coord.isQuarantined)
        assertTrue(coord.hasStoredData())
        assertTrue(coord.readEntitlement() is EntitlementRead.UncertainCommit)
        assertThrows(StorageQuarantinedException::class.java) {
            coord.mutate(changesBuilder = { mapOf("guest_profile" to "{}") }, allowInitFreeIfEligible = true, allowEmptyFreshInit = true)
        }
    }

    @Test
    fun leftoverTempGuardFileQuarantines() {
        val guard = FakeGuardStorage().apply { tempPresent = true }
        val coord = newCoordinator(guard = guard)
        assertTrue(coord.isQuarantined)
        assertThrows(StorageQuarantinedException::class.java) {
            coord.mutate(changesBuilder = { mapOf("guest_profile" to "{}") }, allowInitFreeIfEligible = true, allowEmptyFreshInit = true)
        }
    }

    @Test
    fun failedCommitAndFailedGuardCleanupQuarantineSameProcess() {
        var shouldFailCommit = false
        val guard = FakeGuardStorage()
        val coord = newCoordinator(guard = guard, commitEditor = { ed ->
            if (shouldFailCommit) false else ed.commit()
        })

        // Initial commit succeeds and deletes guard.
        coord.mutate(
            changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"A"}""") },
            allowInitFreeIfEligible = true,
            allowEmptyFreshInit = true
        )
        assertFalse(coord.isQuarantined)
        assertFalse(guard.hasGuard())

        // Failed commit quarantines and blocks further writes in this process.
        shouldFailCommit = true
        assertThrows(StorageQuarantinedException::class.java) {
            coord.mutate(changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"B"}""") })
        }
        assertTrue(coord.isQuarantined)
        assertTrue(guard.hasGuard())

        shouldFailCommit = false
        assertThrows(StorageQuarantinedException::class.java) {
            coord.mutate(changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"C"}""") })
        }

        // Cleanup failure also quarantines.
        val cleanupGuard = FakeGuardStorage().apply { failDelete = true }
        val cleanupName = "finora_coord_cleanup_${UUID.randomUUID().toString().replace("-", "")}"
        val cleanupCoord = ProtectedStorageCoordinator(
            prefs = context.getSharedPreferences(cleanupName, Context.MODE_PRIVATE),
            backingXml = File(tempDir, "$cleanupName.xml"),
            backupXml = File(tempDir, "$cleanupName.xml.bak"),
            guardStorage = cleanupGuard,
            entitlementStore = EntitlementStore(fakeCipher),
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertThrows(StorageQuarantinedException::class.java) {
            cleanupCoord.mutate(
                changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"X"}""") },
                allowInitFreeIfEligible = true,
                allowEmptyFreshInit = true
            )
        }
        assertTrue(cleanupCoord.isQuarantined)
    }

    @Test
    fun initMarkerPromotesMissingEntitlementToMissingExpected() {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(ProtectedStorageCoordinator.KEY_INITIALIZED, "1")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "2")
            .commit()

        val coord = newCoordinator()
        assertFalse(coord.isQuarantined)
        assertEquals(EntitlementRead.MissingExpected, coord.readEntitlement())
        assertThrows(EntitlementUnavailableException::class.java) {
            coord.mutate(changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_TRANSACTIONS to "[]") }, chargeCount = 1)
        }
    }

    @Test
    fun deniedChargePersistsObservedExpiryAndHighWaterTime() {
        val store = EntitlementStore(fakeCipher)
        val exhausted = EntitlementState(
            schemaVersion = 1,
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 100,
            monthlyQuota = MonthlyQuota("1405-09", 30),
            trialStartedAtMillis = 1_000_000L,
            trialEndsAtMillis = 1_000_000L + TRIAL_DURATION_MILLIS,
            observedExpiry = false,
            lastSeenEpochMillis = 1_000_000L,
            anchorEpochMillis = 1_000_000L,
            anchorElapsedRealtimeMillis = 10_000L,
            bootIdentity = "boot-1"
        )
        context.getSharedPreferences(prefsName, Context.MODE_PRIVATE).edit()
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, store.encryptState(exhausted))
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, "1")
            .putString(ProtectedStorageCoordinator.KEY_INITIALIZED, "1")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "1")
            .commit()

        currentEpoch = 1_000_000L + TRIAL_DURATION_MILLIS
        currentElapsed = 10_000L + TRIAL_DURATION_MILLIS

        val coord = newCoordinator()
        assertThrows(TransactionQuotaExceededException::class.java) {
            coord.mutate(
                changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_TRANSACTIONS to """[{"id":"tx1"}]""") },
                chargeCount = 1
            )
        }

        val after = coord.readEntitlement() as EntitlementRead.Available
        assertTrue(after.state.observedExpiry)
        assertEquals(currentEpoch, after.state.lastSeenEpochMillis)
        assertEquals(MonthlyQuota("1405-09", 30), after.state.monthlyQuota)
        assertFalse(coord.snapshot().containsKey(ProtectedStorageCoordinator.KEY_TRANSACTIONS))
    }

    @Test
    fun safeEditDuringUnavailableKeyPreservesCiphertextAndRevisionInvariant() {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(ProtectedStorageCoordinator.KEY_PROFILE, """{"displayName":"Old"}""")
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, "key_gone")
            .putString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, "1")
            .putString(ProtectedStorageCoordinator.KEY_INITIALIZED, "1")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "1")
            .commit()

        val coord = newCoordinator()
        assertFalse(coord.isQuarantined)
        assertTrue(coord.readEntitlement() is EntitlementRead.UnavailableKey)

        // Chargeable write is blocked.
        assertThrows(EntitlementUnavailableException::class.java) {
            coord.mutate(changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_TRANSACTIONS to """[{"id":"tx1"}]""") }, chargeCount = 1)
        }

        // Safe non-creating edit succeeds without overwriting ciphertext or entitlement revision.
        coord.mutate(
            changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"New"}""") },
            chargeCount = 0
        )
        assertEquals("key_gone", prefs.getString(ProtectedStorageCoordinator.KEY_ENTITLEMENT, null))
        assertEquals("1", prefs.getString(ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION, null))
        assertEquals("2", prefs.getString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, null))
    }

    @Test
    fun explicitTrialActivationIsIdempotentAndPreservesFreeCounters() {
        val coord = newCoordinator()
        coord.mutate(
            changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"User"}""") },
            chargeCount = 5,
            allowInitFreeIfEligible = true,
            allowEmptyFreshInit = true
        )
        val first = coord.activateTrialExplicitly()
        assertTrue(first is TrialActivationResult.Activated)
        val activated = (first as TrialActivationResult.Activated).state
        assertEquals(5, activated.initialCreditsUsed)

        currentEpoch += 60_000L
        currentElapsed += 60_000L
        val repeat = coord.activateTrialExplicitly()
        assertTrue(repeat is TrialActivationResult.AlreadyActivated)
        assertEquals(activated.trialStartedAtMillis, (repeat as TrialActivationResult.AlreadyActivated).state.trialStartedAtMillis)
    }

    @Test
    fun survivingAfterGuardRecoversWithoutReplayAndQuarantinesMissingMarker() {
        val prefs = context.getSharedPreferences(prefsName, Context.MODE_PRIVATE)
        val beforeMap = mapOf(
            ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"Old"}"""
        )
        val opIdHash = DeviceIdentity.sha256("sms-op-1")
        val opPayloadHash = DeviceIdentity.sha256("payload-1")
        val markersJson = """{"$opIdHash":"$opPayloadHash"}"""
        val afterMap = mapOf(
            ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"New"}""",
            ProtectedStorageCoordinator.KEY_PROTECTED_REVISION to "1",
            ProtectedStorageCoordinator.KEY_OPERATION_MARKERS to markersJson
        )
        val guardRecord = CommitGuardRecord(
            operationIdHash = opIdHash,
            operationFingerprint = opPayloadHash,
            previousRevision = 0L,
            proposedRevision = 1L,
            beforeFingerprint = computeStateFingerprint(beforeMap),
            afterFingerprint = computeStateFingerprint(afterMap),
            initializing = false,
            expectsMarker = true
        )
        val ed = prefs.edit()
        afterMap.forEach { (k, v) -> ed.putString(k, v) }
        ed.commit()

        val guard = FakeGuardStorage().apply { guardContent = guardRecord.encodeEnvelope() }
        val coord = newCoordinator(guard = guard)
        assertFalse(coord.isQuarantined)
        assertFalse(guard.hasGuard())
        assertTrue(coord.hasCommittedOperation("sms-op-1").getOrThrow())

        // Missing expected marker in AFTER state quarantines.
        val badName = "finora_coord_bad_${UUID.randomUUID().toString().replace("-", "")}"
        val badPrefs = context.getSharedPreferences(badName, Context.MODE_PRIVATE)
        val badAfterMap = mapOf(
            ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"New"}""",
            ProtectedStorageCoordinator.KEY_PROTECTED_REVISION to "1"
        )
        badPrefs.edit().putString(ProtectedStorageCoordinator.KEY_PROFILE, """{"displayName":"New"}""")
            .putString(ProtectedStorageCoordinator.KEY_PROTECTED_REVISION, "1").commit()
        val badGuard = FakeGuardStorage().apply {
            guardContent = guardRecord.copy(afterFingerprint = computeStateFingerprint(badAfterMap)).encodeEnvelope()
        }
        val badCoord = ProtectedStorageCoordinator(
            prefs = badPrefs,
            backingXml = File(tempDir, "$badName.xml"),
            backupXml = File(tempDir, "$badName.xml.bak"),
            guardStorage = badGuard,
            entitlementStore = EntitlementStore(fakeCipher),
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertTrue(badCoord.isQuarantined)
        assertTrue(badGuard.hasGuard())
    }

    @Test
    fun afterRecoveryValidatesEntitlementBeforeDeletingGuard() {
        val store = EntitlementStore(fakeCipher)
        val opIdHash = DeviceIdentity.sha256("tx-rev-check")
        val opPayloadHash = DeviceIdentity.sha256("payload-rev-check")
        val markersJson = """{"$opIdHash":"$opPayloadHash"}"""

        // Case 1: valid AFTER state with matching entitlement revision deletes guard.
        val validName = "finora_guard_ok_${UUID.randomUUID().toString().replace("-", "")}"
        val validEnt = EntitlementState(
            schemaVersion = 1,
            protectedRevision = 1L,
            deviceHash = deviceHash,
            initialCreditsUsed = 1,
            lastSeenEpochMillis = currentEpoch
        )
        val validAfter = mapOf(
            ProtectedStorageCoordinator.KEY_ENTITLEMENT to store.encryptState(validEnt),
            ProtectedStorageCoordinator.KEY_ENTITLEMENT_REVISION to "1",
            ProtectedStorageCoordinator.KEY_INITIALIZED to "1",
            ProtectedStorageCoordinator.KEY_PROTECTED_REVISION to "1",
            ProtectedStorageCoordinator.KEY_OPERATION_MARKERS to markersJson
        )
        val validPrefs = context.getSharedPreferences(validName, Context.MODE_PRIVATE)
        validPrefs.edit().apply { validAfter.forEach { (k, v) -> putString(k, v) } }.commit()
        val validGuardRecord = CommitGuardRecord(
            operationIdHash = opIdHash,
            operationFingerprint = opPayloadHash,
            previousRevision = 0L,
            proposedRevision = 1L,
            beforeFingerprint = computeStateFingerprint(emptyMap<String, String>()),
            afterFingerprint = computeStateFingerprint(validAfter),
            initializing = true,
            expectsMarker = true,
            expectedMarkers = mapOf(opIdHash to opPayloadHash)
        )
        val validGuard = FakeGuardStorage().apply { guardContent = validGuardRecord.encodeEnvelope() }
        val validCoord = ProtectedStorageCoordinator(
            prefs = validPrefs,
            backingXml = File(tempDir, "$validName.xml"),
            backupXml = File(tempDir, "$validName.xml.bak"),
            guardStorage = validGuard,
            entitlementStore = store,
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertFalse(validCoord.isQuarantined)
        assertFalse(validGuard.hasGuard())

        // Case 2: mismatched decrypted entitlement revision quarantines WITHOUT deleting guard.
        val mismatchName = "finora_guard_rev_${UUID.randomUUID().toString().replace("-", "")}"
        val mismatchEnt = validEnt.copy(protectedRevision = 99L)
        val mismatchAfter = validAfter + (ProtectedStorageCoordinator.KEY_ENTITLEMENT to store.encryptState(mismatchEnt))
        val mismatchPrefs = context.getSharedPreferences(mismatchName, Context.MODE_PRIVATE)
        mismatchPrefs.edit().apply { mismatchAfter.forEach { (k, v) -> putString(k, v) } }.commit()
        val mismatchGuard = FakeGuardStorage().apply {
            guardContent = validGuardRecord.copy(afterFingerprint = computeStateFingerprint(mismatchAfter)).encodeEnvelope()
        }
        val mismatchCoord = ProtectedStorageCoordinator(
            prefs = mismatchPrefs,
            backingXml = File(tempDir, "$mismatchName.xml"),
            backupXml = File(tempDir, "$mismatchName.xml.bak"),
            guardStorage = mismatchGuard,
            entitlementStore = store,
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertTrue(mismatchCoord.isQuarantined)
        assertTrue(mismatchGuard.hasGuard())

        // Case 3: invalid entitlement data during AFTER recovery quarantines WITHOUT deleting guard.
        val invalidName = "finora_guard_inv_${UUID.randomUUID().toString().replace("-", "")}"
        val invalidAfter = validAfter + (ProtectedStorageCoordinator.KEY_ENTITLEMENT to "corrupt_ent")
        val invalidPrefs = context.getSharedPreferences(invalidName, Context.MODE_PRIVATE)
        invalidPrefs.edit().apply { invalidAfter.forEach { (k, v) -> putString(k, v) } }.commit()
        val invalidGuard = FakeGuardStorage().apply {
            guardContent = validGuardRecord.copy(afterFingerprint = computeStateFingerprint(invalidAfter)).encodeEnvelope()
        }
        val invalidCoord = ProtectedStorageCoordinator(
            prefs = invalidPrefs,
            backingXml = File(tempDir, "$invalidName.xml"),
            backupXml = File(tempDir, "$invalidName.xml.bak"),
            guardStorage = invalidGuard,
            entitlementStore = store,
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertTrue(invalidCoord.isQuarantined)
        assertTrue(invalidGuard.hasGuard())
    }

    @Test
    fun beforeAndAmbiguousGuardRecoveryBehaveCorrectly() {
        val beforeMap = mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"Before"}""")
        val afterMap = mapOf(
            ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"After"}""",
            ProtectedStorageCoordinator.KEY_PROTECTED_REVISION to "1"
        )
        val guardRecord = CommitGuardRecord(
            operationIdHash = "1".repeat(64),
            operationFingerprint = "2".repeat(64),
            previousRevision = 0L,
            proposedRevision = 1L,
            beforeFingerprint = computeStateFingerprint(beforeMap),
            afterFingerprint = computeStateFingerprint(afterMap),
            initializing = false,
            expectsMarker = false
        )

        // BEFORE state clears guard and allows retry.
        val beforeName = "finora_guard_before_${UUID.randomUUID().toString().replace("-", "")}"
        val beforePrefs = context.getSharedPreferences(beforeName, Context.MODE_PRIVATE)
        beforePrefs.edit().putString(ProtectedStorageCoordinator.KEY_PROFILE, """{"displayName":"Before"}""").commit()
        val beforeGuard = FakeGuardStorage().apply { guardContent = guardRecord.encodeEnvelope() }
        val beforeCoord = ProtectedStorageCoordinator(
            prefs = beforePrefs,
            backingXml = File(tempDir, "$beforeName.xml"),
            backupXml = File(tempDir, "$beforeName.xml.bak"),
            guardStorage = beforeGuard,
            entitlementStore = EntitlementStore(fakeCipher),
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertFalse(beforeCoord.isQuarantined)
        assertFalse(beforeGuard.hasGuard())

        // AMBIGUOUS state quarantines and preserves guard.
        val ambName = "finora_guard_amb_${UUID.randomUUID().toString().replace("-", "")}"
        val ambPrefs = context.getSharedPreferences(ambName, Context.MODE_PRIVATE)
        ambPrefs.edit().putString(ProtectedStorageCoordinator.KEY_PROFILE, """{"displayName":"Unexpected"}""").commit()
        val ambGuard = FakeGuardStorage().apply { guardContent = guardRecord.encodeEnvelope() }
        val ambCoord = ProtectedStorageCoordinator(
            prefs = ambPrefs,
            backingXml = File(tempDir, "$ambName.xml"),
            backupXml = File(tempDir, "$ambName.xml.bak"),
            guardStorage = ambGuard,
            entitlementStore = EntitlementStore(fakeCipher),
            clock = testClock,
            deviceHashProvider = { deviceHash }
        )
        assertTrue(ambCoord.isQuarantined)
        assertTrue(ambGuard.hasGuard())
    }

    @Test
    fun directorySyncVerifiesDirectoryPropagatesErrorsAndAlwaysClosesFd() {
        val guardDir = File(tempDir, "dirsync").apply { mkdirs() }
        val payload = CommitGuardRecord(
            operationIdHash = "1".repeat(64),
            operationFingerprint = "2".repeat(64),
            previousRevision = 0L,
            proposedRevision = 1L,
            beforeFingerprint = "3".repeat(64),
            afterFingerprint = "4".repeat(64),
            initializing = false,
            expectsMarker = false
        ).encodeEnvelope()

        fun fakeOps(
            isDir: Boolean = true,
            fsyncError: ErrnoException? = null,
            openError: ErrnoException? = null
        ): Triple<DirectorySyncOps, MutableList<String>, FileDescriptor> {
            val events = mutableListOf<String>()
            val fd = FileDescriptor()
            val ops = object : DirectorySyncOps {
                override fun rename(oldPath: String, newPath: String) {
                    if (!File(oldPath).renameTo(File(newPath))) {
                        throw IOException("Host rename failed: $oldPath -> $newPath")
                    }
                }

                override fun openReadOnly(path: String): FileDescriptor {
                    events += "open"
                    if (openError != null) throw openError
                    return fd
                }

                override fun isDirectory(fd: FileDescriptor): Boolean {
                    events += "isDirectory"
                    return isDir
                }

                override fun fsync(fd: FileDescriptor) {
                    events += "fsync"
                    if (fsyncError != null) throw fsyncError
                }

                override fun close(fd: FileDescriptor) {
                    events += "close"
                }
            }
            return Triple(ops, events, fd)
        }

        // 1. Success verifies directory, fsyncs, and closes fd.
        val (okOps, okEvents, _) = fakeOps()
        val okStorage = AndroidGuardStorage(guardDir, okOps)
        okStorage.writeGuardDurable(payload)
        assertTrue(okStorage.hasGuard())
        assertFalse(okStorage.hasTempArtifact())
        assertTrue(okStorage.directorySyncSupported)
        assertEquals(listOf("open", "isDirectory", "fsync", "close"), okEvents)

        // 2. Non-directory fd fails closed before fsync and still closes fd.
        val (notDirOps, notDirEvents, _) = fakeOps(isDir = false)
        val notDirStorage = AndroidGuardStorage(guardDir, notDirOps)
        assertThrows(IOException::class.java) { notDirStorage.writeGuardDurable(payload) }
        assertEquals(listOf("open", "isDirectory", "close"), notDirEvents)

        // 3. Real fsync failure (EIO) propagates as IOException and closes fd in finally.
        val (ioOps, ioEvents, _) = fakeOps(fsyncError = ErrnoException("fsync", OsConstants.EIO))
        val ioStorage = AndroidGuardStorage(guardDir, ioOps)
        assertThrows(IOException::class.java) { ioStorage.writeGuardDurable(payload) }
        assertEquals(listOf("open", "isDirectory", "fsync", "close"), ioEvents)

        // 4. Unsupported fsync errno (EINVAL) records weaker durability and closes fd in finally.
        val (unsupOps, unsupEvents, _) = fakeOps(fsyncError = ErrnoException("fsync", OsConstants.EINVAL))
        val unsupStorage = AndroidGuardStorage(guardDir, unsupOps)
        unsupStorage.writeGuardDurable(payload)
        assertFalse(unsupStorage.directorySyncSupported)
        assertEquals(listOf("open", "isDirectory", "fsync", "close"), unsupEvents)

        // 5. Open failure (EINVAL) is NOT swallowed as unsupported dir sync.
        val (openFailOps, openFailEvents, _) = fakeOps(openError = ErrnoException("open", OsConstants.EINVAL))
        val openFailStorage = AndroidGuardStorage(guardDir, openFailOps)
        assertThrows(IOException::class.java) { openFailStorage.writeGuardDurable(payload) }
        assertEquals(listOf("open"), openFailEvents)

        // 6. Real fsync failure during writeGuardDurable quarantines the coordinator.
        val (coordFailOps, _, _) = fakeOps(fsyncError = ErrnoException("fsync", OsConstants.EIO))
        val coordGuard = AndroidGuardStorage(File(tempDir, "dirsync-coord").apply { mkdirs() }, coordFailOps)
        val coord = newCoordinator(guard = coordGuard)
        assertThrows(StorageQuarantinedException::class.java) {
            coord.mutate(
                changesBuilder = { mapOf(ProtectedStorageCoordinator.KEY_PROFILE to """{"displayName":"Ali"}""") },
                allowInitFreeIfEligible = true,
                allowEmptyFreshInit = true
            )
        }
        assertTrue(coord.isQuarantined)
    }
}
