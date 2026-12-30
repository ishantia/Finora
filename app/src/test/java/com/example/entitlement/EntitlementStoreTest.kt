package com.example.entitlement

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import java.io.IOException
import java.security.InvalidKeyException
import java.security.KeyStoreException
import java.security.NoSuchAlgorithmException
import java.security.NoSuchProviderException
import java.security.ProviderException
import java.security.UnrecoverableKeyException
import javax.crypto.AEADBadTagException
import javax.crypto.BadPaddingException
import javax.crypto.IllegalBlockSizeException
import javax.crypto.NoSuchPaddingException

@RunWith(RobolectricTestRunner::class)
class EntitlementStoreTest {
    private val deviceHash = "a".repeat(64)
    private val otherDeviceHash = "b".repeat(64)

    private val fakeCipher = object : EntitlementCipher {
        override fun encrypt(plaintext: String): String = "ok:$plaintext"

        override fun decrypt(envelope: String): String = when {
            envelope == "key_missing" -> throw EntitlementKeyUnavailableException("Key missing")
            envelope == "bad_tag" -> throw EntitlementInvalidEnvelopeException("Bad GCM tag")
            envelope == "io_error" -> throw EntitlementTransientCipherException("Transient I/O")
            envelope.startsWith("ok:") -> envelope.removePrefix("ok:")
            else -> throw EntitlementInvalidEnvelopeException("Malformed envelope")
        }
    }

    private val store = EntitlementStore(fakeCipher)

    @Test
    fun roundTripsFullSchemaV1State() {
        val state = EntitlementState(
            schemaVersion = 1,
            protectedRevision = 7L,
            deviceHash = deviceHash,
            initialCreditsUsed = 100,
            monthlyQuota = MonthlyQuota("1405-09", 12),
            trialStartedAtMillis = 1_000L,
            trialEndsAtMillis = 1_000L + TRIAL_DURATION_MILLIS,
            observedExpiry = true,
            lastSeenEpochMillis = 2_000L + TRIAL_DURATION_MILLIS,
            anchorEpochMillis = 1_500L + TRIAL_DURATION_MILLIS,
            anchorElapsedRealtimeMillis = 42_000L,
            bootIdentity = "c".repeat(64),
            ownership = ProOwnership(
                packageName = PRODUCTION_PACKAGE_NAME,
                productId = PRO_LIFETIME_PRODUCT_ID,
                purchaseTokenHash = "d".repeat(64),
                purchasedAtMillis = 1_000L,
                verifiedAtMillis = 2_000L
            )
        )

        val envelope = store.encryptState(state)
        assertEquals(EntitlementRead.Available(state), store.readEnvelope(envelope, deviceHash))
    }

    @Test
    fun distinguishesMissingInvalidUnavailableTransientAndMismatch() {
        assertEquals(EntitlementRead.Missing, store.readEnvelope(null, deviceHash))
        assertTrue(store.readEnvelope("key_missing", deviceHash) is EntitlementRead.UnavailableKey)
        assertTrue(store.readEnvelope("bad_tag", deviceHash) is EntitlementRead.Invalid)
        assertTrue(store.readEnvelope("io_error", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(store.readEnvelope("garbage", deviceHash) is EntitlementRead.Invalid)
        assertTrue(store.readEnvelope("ok:{}", deviceHash) is EntitlementRead.Invalid)

        val validEnvelope = store.encryptState(EntitlementState(deviceHash = deviceHash))
        assertEquals(EntitlementRead.DeviceMismatch, store.readEnvelope(validEnvelope, otherDeviceHash))
        assertTrue(store.readEnvelope(validEnvelope, null) is EntitlementRead.TemporaryStorageError)
        assertTrue(store.readEnvelope(validEnvelope, "invalid") is EntitlementRead.Invalid)
    }

    @Test
    fun rejectsUnknownBetaOwnerFieldInPayload() {
        val state = EntitlementState(deviceHash = deviceHash)
        val raw = store.encode(state).dropLast(1) + ""","betaOwnerGrant":"PRO"}"""
        assertTrue(store.readEnvelope("ok:$raw", deviceHash) is EntitlementRead.Invalid)
    }

    @Test
    fun rejectsNonIntegerAndMissingRequiredFields() {
        val state = EntitlementState(deviceHash = deviceHash)
        val wrongType = store.encode(state).replace(""""initialCreditsUsed":0""", """"initialCreditsUsed":0.5""")
        assertTrue(store.readEnvelope("ok:$wrongType", deviceHash) is EntitlementRead.Invalid)

        val missingObservedExpiry = org.json.JSONObject(store.encode(state))
            .apply { remove("observedExpiry") }
            .toString()
        assertTrue(store.readEnvelope("ok:$missingObservedExpiry", deviceHash) is EntitlementRead.Invalid)
    }

    @Test
    fun acceptsOwnershipWithClockSkewBetweenPurchaseAndVerification() {
        val state = EntitlementState(
            deviceHash = deviceHash,
            ownership = ProOwnership(
                packageName = PRODUCTION_PACKAGE_NAME,
                productId = PRO_LIFETIME_PRODUCT_ID,
                purchaseTokenHash = "e".repeat(64),
                purchasedAtMillis = 5_000L,
                verifiedAtMillis = 4_000L
            )
        )
        val envelope = store.encryptState(state)
        assertEquals(EntitlementRead.Available(state), store.readEnvelope(envelope, deviceHash))
    }

    /**
     * Tests the exception-classification mapping logic only.
     * Does NOT validate real Android Keystore or hardware-backed cryptography behavior.
     */
    @Test
    fun classifiesKeystoreAndCipherExceptionsConservatively() {
        // Keystore load failures are treated as transient (never Missing or permanent key loss).
        assertTrue(AndroidKeystoreEntitlementCipher.classifyKeystoreLoadException(IOException("io")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyKeystoreLoadException(KeyStoreException("ks")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyKeystoreLoadException(ProviderException("ipc")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyKeystoreLoadException(RuntimeException("unknown")) is EntitlementTransientCipherException)

        // containsAlias failures are treated as transient (never Missing or permanent key loss).
        assertTrue(AndroidKeystoreEntitlementCipher.classifyContainsAliasException(KeyStoreException("lookup")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyContainsAliasException(RuntimeException("unknown")) is EntitlementTransientCipherException)

        // getKey distinguishes UnrecoverableKeyException (permanent) from KeyStoreException/NoSuchAlgorithmException/unknown (transient).
        assertTrue(AndroidKeystoreEntitlementCipher.classifyGetKeyException(UnrecoverableKeyException("gone")) is EntitlementKeyUnavailableException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyGetKeyException(NoSuchAlgorithmException("alg")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyGetKeyException(KeyStoreException("ipc")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyGetKeyException(ProviderException("binder")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyGetKeyException(RuntimeException("unknown")) is EntitlementTransientCipherException)

        // Key generation treats provider/algorithm unavailability as transient rather than permanent key loss.
        assertTrue(AndroidKeystoreEntitlementCipher.classifyKeyGenerationException(NoSuchProviderException("prov")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyKeyGenerationException(NoSuchAlgorithmException("alg")) is EntitlementTransientCipherException)

        // Cipher init distinguishes InvalidKeyException (unavailable key) from algorithm/padding/provider/runtime failures.
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(InvalidKeyException("bad key"), forDecrypt = true) is EntitlementKeyUnavailableException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(NoSuchAlgorithmException("alg"), forDecrypt = true) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(NoSuchPaddingException("pad"), forDecrypt = true) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(NoSuchAlgorithmException("alg"), forDecrypt = false) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(NoSuchPaddingException("pad"), forDecrypt = false) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(ProviderException("ipc"), forDecrypt = true) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherInitException(RuntimeException("unknown"), forDecrypt = true) is EntitlementTransientCipherException)

        // Cipher decrypt distinguishes corrupt ciphertext/tag from transient provider errors.
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(AEADBadTagException("bad tag")) is EntitlementInvalidEnvelopeException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(BadPaddingException("bad pad")) is EntitlementInvalidEnvelopeException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(IllegalBlockSizeException("len")) is EntitlementInvalidEnvelopeException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(ProviderException("ipc")) is EntitlementTransientCipherException)
        assertTrue(AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(RuntimeException("unknown")) is EntitlementTransientCipherException)

        // Verify EntitlementStore.readEnvelope maps classified exceptions without collapsing to Missing.
        val mappedCipher = object : EntitlementCipher {
            override fun encrypt(plaintext: String): String = error("unused")
            override fun decrypt(envelope: String): String = when (envelope) {
                "contains_alias_err" -> throw AndroidKeystoreEntitlementCipher.classifyContainsAliasException(KeyStoreException("ipc"))
                "get_key_ks_err" -> throw AndroidKeystoreEntitlementCipher.classifyGetKeyException(KeyStoreException("ipc"))
                "get_key_alg_err" -> throw AndroidKeystoreEntitlementCipher.classifyGetKeyException(NoSuchAlgorithmException("alg"))
                "get_key_unrec" -> throw AndroidKeystoreEntitlementCipher.classifyGetKeyException(UnrecoverableKeyException("gone"))
                "init_alg_err" -> throw AndroidKeystoreEntitlementCipher.classifyCipherInitException(NoSuchAlgorithmException("alg"), forDecrypt = true)
                "init_pad_err" -> throw AndroidKeystoreEntitlementCipher.classifyCipherInitException(NoSuchPaddingException("pad"), forDecrypt = true)
                "decrypt_tag" -> throw AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(AEADBadTagException("tag"))
                "decrypt_provider" -> throw AndroidKeystoreEntitlementCipher.classifyCipherDecryptException(ProviderException("ipc"))
                else -> throw AndroidKeystoreEntitlementCipher.classifyKeystoreLoadException(RuntimeException("unknown"))
            }
        }
        val mappedStore = EntitlementStore(mappedCipher)
        assertTrue(mappedStore.readEnvelope("contains_alias_err", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(mappedStore.readEnvelope("get_key_ks_err", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(mappedStore.readEnvelope("get_key_alg_err", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(mappedStore.readEnvelope("get_key_unrec", deviceHash) is EntitlementRead.UnavailableKey)
        assertTrue(mappedStore.readEnvelope("init_alg_err", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(mappedStore.readEnvelope("init_pad_err", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(mappedStore.readEnvelope("decrypt_tag", deviceHash) is EntitlementRead.Invalid)
        assertTrue(mappedStore.readEnvelope("decrypt_provider", deviceHash) is EntitlementRead.TemporaryStorageError)
        assertTrue(mappedStore.readEnvelope("unknown", deviceHash) is EntitlementRead.TemporaryStorageError)
    }

    /**
     * Validates direct exception mapping in readEnvelope() only.
     * Does NOT validate real Android Keystore behavior.
     */
    @Test
    fun readEnvelopeTreatsDirectKeyStoreExceptionAsTemporaryStorageError() {
        val throwingCipher = object : EntitlementCipher {
            override fun encrypt(plaintext: String): String = error("unused")
            override fun decrypt(envelope: String): String = throw KeyStoreException("transient keystore error")
        }
        val directStore = EntitlementStore(throwingCipher)
        assertTrue(directStore.readEnvelope("v1:iv:ct", deviceHash) is EntitlementRead.TemporaryStorageError)
    }
}
